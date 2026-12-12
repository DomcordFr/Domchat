package me.lucid.domchat.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PresetFormattingConfig
import me.lucid.domchat.data.model.PresetPromptBlock
import me.lucid.domchat.data.model.PresetSamplers
import me.lucid.domchat.data.model.PromptPostProcessingMode
import me.lucid.domchat.data.model.StandardPresetMarkers
import me.lucid.domchat.data.model.defaultChatPresetBlocks
import java.util.UUID

data class PresetImportPreview(
    val preset: ChatPreset,
    val sourceFileName: String?,
    val totalBlockCount: Int,
    val enabledBlockCount: Int,
    val markerCount: Int,
    val depthInjectionCount: Int,
    val matchedPromptOrder: Boolean,
    val warnings: List<String> = emptyList(),
)

/**
 * Lossless SillyTavern Chat Completion Preset JSON importer and exporter.
 *
 * Handles:
 * - `prompts[]` and `prompt_order[]` (preferring `character_id == 100001`, falling back to `100000`)
 * - Unassigned prompts preserved as disabled blocks so round-trip export is lossless
 * - Standard ST markers (`worldInfoBefore`, `charDescription`, `chatHistory`, etc.)
 * - Sampler sentinel mapping (`top_k == 0`, `min_p == 0`, `repetition_penalty == 1.0`)
 * - Both string and legacy numeric `prompt_post_processing` values + `squash_system_messages`
 * - Preserving unrecognized root JSON keys in [ChatPreset.preservedExtraJson]
 */
object SillyTavernPresetCodec {

    private val codecJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        prettyPrint = true
        encodeDefaults = true
    }

    private const val ST_DEFAULT_CHAR_ID = 100000
    private const val ST_ACTIVE_CHAR_ID = 100001

    private val KNOWN_ROOT_KEYS: Set<String> = setOf(
        "name",
        "description",
        "prompts",
        "prompt_order",
        "temperature",
        "top_p",
        "top_k",
        "min_p",
        "top_a",
        "frequency_penalty",
        "presence_penalty",
        "repetition_penalty",
        "openai_max_tokens",
        "openai_max_context",
        "max_tokens",
        "wi_format",
        "scenario_format",
        "personality_format",
        "assistant_prefill",
        "squash_system_messages",
        "prompt_post_processing",
        "stop",
        "custom_stopping_strings",
    )

    fun parseSillyTavernPreset(
        rawJson: String,
        fileName: String? = null,
    ): Result<PresetImportPreview> = runCatching {
        val rootElement = codecJson.parseToJsonElement(rawJson.removePrefix("\uFEFF"))
        val root = rootElement as? JsonObject
            ?: error("Preset file must be a JSON object.")

        // Guard against accidentally importing a Character Card or Lorebook JSON
        if (root.containsKey("spec") && root["spec"]?.asStringOrNull()?.startsWith("chara_card") == true) {
            error("This file looks like a Character Card, not a SillyTavern preset.")
        }
        if (root.containsKey("entries") && !root.containsKey("prompts") && !root.containsKey("temperature")) {
            error("This file looks like a Lorebook / World Info file, not a Chat Completion preset.")
        }

        val hasPrompts = root["prompts"] is JsonArray
        val hasPromptOrder = root["prompt_order"] is JsonArray
        val hasAnySampler = listOf("temperature", "top_p", "openai_max_tokens", "max_tokens")
            .any { root.containsKey(it) }
        if (!hasPrompts && !hasPromptOrder && !hasAnySampler) {
            error("Unrecognized JSON format. Expected SillyTavern Chat Completion preset fields.")
        }

        val warnings = mutableListOf<String>()

        // 1. Parse preset name
        val cleanFileName = fileName
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val resolvedName = root["name"]?.asStringOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: cleanFileName
            ?: "Imported Preset"
        val resolvedDescription = root["description"]?.asStringOrNull()?.trim().orEmpty()

        // 2. Parse prompts[] into ordered map keyed by identifier
        val parsedPrompts = LinkedHashMap<String, PresetPromptBlock>()
        val rawPromptsArray = root["prompts"] as? JsonArray
        rawPromptsArray?.forEachIndexed { idx, elem ->
            val obj = elem as? JsonObject ?: return@forEachIndexed
            val block = parsePromptBlock(obj, fallbackIndex = idx)
            parsedPrompts[block.identifier] = block
        }

        // 3. Parse prompt_order[] (prefer character_id == 100001, then 100000, then last non-empty)
        val selectedOrder = selectPromptOrder(root["prompt_order"] as? JsonArray)
        val matchedPromptOrder = selectedOrder != null && selectedOrder.isNotEmpty()

        val finalBlocks = mutableListOf<PresetPromptBlock>()
        val seenIds = mutableSetOf<String>()

        if (selectedOrder != null && selectedOrder.isNotEmpty()) {
            selectedOrder.forEach { entry ->
                val id = entry.identifier
                if (!seenIds.add(id)) return@forEach
                val existing = parsedPrompts[id]
                if (existing != null) {
                    finalBlocks += existing.copy(enabled = entry.enabled)
                } else if (id in StandardPresetMarkers.ALL_MARKERS) {
                    finalBlocks += PresetPromptBlock(
                        identifier = id,
                        name = StandardPresetMarkers.displayNameFor(id),
                        marker = true,
                        systemPrompt = true,
                        enabled = entry.enabled,
                    )
                } else if (id in StandardPresetMarkers.BUILT_IN_SYSTEM_SLOTS) {
                    finalBlocks += PresetPromptBlock(
                        identifier = id,
                        name = StandardPresetMarkers.displayNameFor(id),
                        role = PresetBlockRole.SYSTEM,
                        systemPrompt = true,
                        enabled = entry.enabled,
                    )
                }
            }
            // Append any prompts[] items not listed in prompt_order as disabled (unassigned pool)
            parsedPrompts.values.forEach { block ->
                if (seenIds.add(block.identifier)) {
                    finalBlocks += block.copy(enabled = false)
                }
            }
        } else if (parsedPrompts.isNotEmpty()) {
            finalBlocks.addAll(parsedPrompts.values)
        } else {
            // Sampler-only preset: provide standard marker stack so chats still work cleanly
            finalBlocks.addAll(defaultChatPresetBlocks())
            warnings += "Preset had samplers only; added default character and chat markers."
        }

        // Ensure chatHistory marker exists so conversations never accidentally omit history
        if (finalBlocks.none { it.identifier == StandardPresetMarkers.CHAT_HISTORY }) {
            finalBlocks += PresetPromptBlock(
                identifier = StandardPresetMarkers.CHAT_HISTORY,
                name = StandardPresetMarkers.displayNameFor(StandardPresetMarkers.CHAT_HISTORY),
                marker = true,
                systemPrompt = true,
                enabled = true,
            )
            warnings += "Added missing Chat History marker."
        }

        // 4. Parse samplers (ignoring ST disabled sentinel values)
        val temperature = root["temperature"]?.asFloatOrNull()
        val topP = root["top_p"]?.asFloatOrNull()
        val topK = root["top_k"]?.asIntOrNull()?.takeIf { it > 0 }
        val minP = root["min_p"]?.asFloatOrNull()?.takeIf { it > 0f }
        val topA = root["top_a"]?.asFloatOrNull()?.takeIf { it > 0f }
        val frequencyPenalty = root["frequency_penalty"]?.asFloatOrNull()?.takeIf { it != 0f }
        val presencePenalty = root["presence_penalty"]?.asFloatOrNull()?.takeIf { it != 0f }
        val repetitionPenalty = root["repetition_penalty"]?.asFloatOrNull()?.takeIf { it != 1f && it > 0f }
        val maxResponseTokens = (root["openai_max_tokens"]?.asIntOrNull() ?: root["max_tokens"]?.asIntOrNull())
            ?.takeIf { it > 0 }
        val maxContextTokens = root["openai_max_context"]?.asIntOrNull()?.takeIf { it > 0 }
        val stopSequences = parseStopSequences(root["stop"] ?: root["custom_stopping_strings"])

        val samplers = PresetSamplers(
            enabled = true,
            temperature = temperature,
            topP = topP,
            topK = topK,
            minP = minP,
            topA = topA,
            frequencyPenalty = frequencyPenalty,
            presencePenalty = presencePenalty,
            repetitionPenalty = repetitionPenalty,
            maxResponseTokens = maxResponseTokens,
            maxContextTokens = maxContextTokens,
            stopSequences = stopSequences,
        )

        // 5. Parse formatting & post-processing
        val squashSystem = root["squash_system_messages"]?.asBooleanOrNull() ?: false
        val postProcessing = parsePostProcessingMode(
            raw = root["prompt_post_processing"],
            squashFallback = squashSystem,
        )
        val formatting = PresetFormattingConfig(
            wiFormat = root["wi_format"]?.asStringOrNull() ?: "{0}",
            scenarioFormat = root["scenario_format"]?.asStringOrNull() ?: "<Scenario>\n{{scenario}}\n</Scenario>",
            personalityFormat = root["personality_format"]?.asStringOrNull() ?: "{{personality}}",
            assistantPrefill = root["assistant_prefill"]?.asStringOrNull().orEmpty(),
            postProcessing = postProcessing,
            squashSystemMessages = squashSystem,
        )

        // 6. Extract any embedded SillyTavern regex scripts (`extensions.regex_scripts` or `regex_scripts`)
        val embeddedRegexes = SillyTavernRegexCodec.extractEmbeddedRegexes(root)

        // 7. Preserve unrecognized root keys for lossless round-trip export, stripping
        //    `regex_scripts` (already extracted into `preset.regexes` and reconstructed on export)
        //    so large regex packs like Vexa (~485 KB) are never stored twice in DataStore.
        val preservedExtras = buildMap<String, JsonElement> {
            root.forEach { (key, value) ->
                if (key in KNOWN_ROOT_KEYS || key == "regex_scripts") return@forEach
                if (key == "extensions" && value is JsonObject) {
                    val withoutRegex = buildJsonObject {
                        value.forEach { (extKey, extVal) ->
                            if (extKey != "regex_scripts") put(extKey, extVal)
                        }
                    }
                    if (withoutRegex.isNotEmpty()) {
                        put(key, withoutRegex)
                    }
                } else {
                    put(key, value)
                }
            }
        }

        val preset = ChatPreset(
            id = UUID.randomUUID().toString(),
            name = resolvedName,
            description = resolvedDescription,
            isImportedFromST = true,
            prompts = finalBlocks,
            samplers = samplers,
            formatting = formatting,
            regexes = embeddedRegexes,
            preservedExtraJson = preservedExtras,
            updatedAt = System.currentTimeMillis(),
        )

        PresetImportPreview(
            preset = preset,
            sourceFileName = fileName,
            totalBlockCount = finalBlocks.size,
            enabledBlockCount = finalBlocks.count { it.enabled },
            markerCount = finalBlocks.count { it.marker },
            depthInjectionCount = finalBlocks.count { it.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH && it.enabled },
            matchedPromptOrder = matchedPromptOrder,
            warnings = warnings,
        )
    }

    fun exportToSillyTavernJson(preset: ChatPreset): String {
        val rootObject = buildJsonObject {
            // Preserve unknown keys from original ST import first
            preset.preservedExtraJson.forEach { (key, value) ->
                if (key !in KNOWN_ROOT_KEYS && !(key == "extensions" && preset.regexes.isNotEmpty())) {
                    put(key, value)
                }
            }
            if (preset.regexes.isNotEmpty()) {
                val existingExtensions = preset.preservedExtraJson["extensions"] as? JsonObject
                put("extensions", buildJsonObject {
                    existingExtensions?.forEach { (k, v) ->
                        if (k != "regex_scripts") put(k, v)
                    }
                    put("regex_scripts", buildJsonArray {
                        preset.regexes.forEach { rule ->
                            add(SillyTavernRegexCodec.toJsonObject(rule))
                        }
                    })
                })
            }

            // Samplers (write ST-compatible sentinel defaults when unset)
            put("temperature", preset.samplers.temperature ?: 1.0f)
            put("frequency_penalty", preset.samplers.frequencyPenalty ?: 0f)
            put("presence_penalty", preset.samplers.presencePenalty ?: 0f)
            put("top_p", preset.samplers.topP ?: 1.0f)
            put("top_k", preset.samplers.topK ?: 0)
            put("top_a", preset.samplers.topA ?: 0f)
            put("min_p", preset.samplers.minP ?: 0f)
            put("repetition_penalty", preset.samplers.repetitionPenalty ?: 1.0f)
            if (preset.samplers.maxContextTokens != null) {
                put("openai_max_context", preset.samplers.maxContextTokens)
            }
            if (preset.samplers.maxResponseTokens != null) {
                put("openai_max_tokens", preset.samplers.maxResponseTokens)
            }
            if (preset.samplers.stopSequences.isNotEmpty()) {
                put("stop", buildJsonArray {
                    preset.samplers.stopSequences.forEach { add(JsonPrimitive(it)) }
                })
            }

            // Formatting & Post-Processing
            put("wi_format", preset.formatting.wiFormat)
            put("scenario_format", preset.formatting.scenarioFormat)
            put("personality_format", preset.formatting.personalityFormat)
            put("assistant_prefill", preset.formatting.assistantPrefill)
            put("squash_system_messages", preset.formatting.squashSystemMessages)
            put("prompt_post_processing", encodePostProcessingMode(preset.formatting.postProcessing))

            // Prompts array
            put("prompts", buildJsonArray {
                preset.prompts.forEach { block ->
                    add(buildJsonObject {
                        put("identifier", block.identifier)
                        put("name", block.name)
                        put("system_prompt", block.systemPrompt || block.marker)
                        put("enabled", block.enabled)
                        put("marker", block.marker)
                        if (!block.marker) {
                            put("role", encodeRole(block.role))
                            put("content", block.content)
                            put("injection_position", if (block.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH) 1 else 0)
                            put("injection_depth", block.injectionDepth)
                            put("injection_order", block.injectionOrder)
                            put("forbid_overrides", block.forbidOverrides)
                            put("injection_trigger", buildJsonArray {
                                block.injectionTriggers.forEach { add(JsonPrimitive(it)) }
                            })
                        }
                    })
                }
            })

            // Prompt order array (emit both 100000 and 100001 so all SillyTavern versions load exact order)
            val orderArray = buildJsonArray {
                preset.prompts.forEach { block ->
                    add(buildJsonObject {
                        put("identifier", block.identifier)
                        put("enabled", block.enabled)
                    })
                }
            }
            put("prompt_order", buildJsonArray {
                add(buildJsonObject {
                    put("character_id", ST_DEFAULT_CHAR_ID)
                    put("order", orderArray)
                })
                add(buildJsonObject {
                    put("character_id", ST_ACTIVE_CHAR_ID)
                    put("order", orderArray)
                })
            })
        }

        return codecJson.encodeToString(JsonObject.serializer(), rootObject)
    }

    private data class RawOrderItem(
        val identifier: String,
        val enabled: Boolean,
    )

    private fun selectPromptOrder(promptOrderArray: JsonArray?): List<RawOrderItem>? {
        if (promptOrderArray == null || promptOrderArray.isEmpty()) return null
        val groups = promptOrderArray.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val charId = obj["character_id"]?.asIntOrNull()
            val orderArr = obj["order"] as? JsonArray ?: return@mapNotNull null
            val items = orderArr.mapNotNull { itemElem ->
                val itemObj = itemElem as? JsonObject ?: return@mapNotNull null
                val id = itemObj["identifier"]?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val enabled = itemObj["enabled"]?.asBooleanOrNull() ?: true
                RawOrderItem(identifier = id, enabled = enabled)
            }
            if (items.isEmpty()) null else Pair(charId, items)
        }
        if (groups.isEmpty()) return null

        return groups.lastOrNull { it.first == ST_ACTIVE_CHAR_ID }?.second
            ?: groups.lastOrNull { it.first == ST_DEFAULT_CHAR_ID }?.second
            ?: groups.last().second
    }

    private fun parsePromptBlock(obj: JsonObject, fallbackIndex: Int): PresetPromptBlock {
        val identifier = obj["identifier"]?.asStringOrNull()?.takeIf { it.isNotBlank() }
            ?: "prompt_$fallbackIndex"
        val isMarker = (obj["marker"]?.asBooleanOrNull() == true) || (identifier in StandardPresetMarkers.ALL_MARKERS)
        val isSystemPrompt = (obj["system_prompt"]?.asBooleanOrNull() == true) ||
            (identifier in StandardPresetMarkers.BUILT_IN_SYSTEM_SLOTS) ||
            isMarker
        val name = obj["name"]?.asStringOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: StandardPresetMarkers.displayNameFor(identifier)
        val role = when (obj["role"]?.asStringOrNull()?.lowercase()) {
            "user" -> PresetBlockRole.USER
            "assistant" -> PresetBlockRole.ASSISTANT
            else -> PresetBlockRole.SYSTEM
        }
        val content = obj["content"]?.asStringOrNull().orEmpty()
        val enabled = obj["enabled"]?.asBooleanOrNull() ?: true
        val injectionPosInt = obj["injection_position"]?.asIntOrNull() ?: 0
        val injectionPosition = if (injectionPosInt == 1 && !isMarker) {
            PresetBlockPosition.IN_CHAT_DEPTH
        } else {
            PresetBlockPosition.RELATIVE
        }
        val injectionDepth = (obj["injection_depth"]?.asIntOrNull() ?: 4).coerceAtLeast(0)
        val injectionOrder = obj["injection_order"]?.asIntOrNull() ?: 100
        val forbidOverrides = obj["forbid_overrides"]?.asBooleanOrNull() ?: false
        val triggers = (obj["injection_trigger"] as? JsonArray)?.mapNotNull {
            it.asStringOrNull()?.trim()?.lowercase()?.takeIf { s -> s.isNotBlank() }
        }.orEmpty()

        return PresetPromptBlock(
            identifier = identifier,
            name = name,
            role = role,
            content = content,
            enabled = enabled,
            marker = isMarker,
            systemPrompt = isSystemPrompt,
            injectionPosition = injectionPosition,
            injectionDepth = injectionDepth,
            injectionOrder = injectionOrder,
            injectionTriggers = triggers,
            forbidOverrides = forbidOverrides,
        )
    }

    private fun parseStopSequences(element: JsonElement?): List<String> = when (element) {
        is JsonArray -> element.mapNotNull { it.asStringOrNull()?.takeIf { s -> s.isNotEmpty() } }
        is JsonPrimitive -> {
            val raw = element.contentOrNull.orEmpty().trim()
            if (raw.startsWith("[")) {
                runCatching {
                    codecJson.parseToJsonElement(raw).jsonArray
                        .mapNotNull { it.asStringOrNull()?.takeIf { s -> s.isNotEmpty() } }
                }.getOrDefault(emptyList())
            } else if (raw.isNotEmpty()) {
                listOf(raw)
            } else {
                emptyList()
            }
        }
        else -> emptyList()
    }

    private fun parsePostProcessingMode(
        raw: JsonElement?,
        squashFallback: Boolean,
    ): PromptPostProcessingMode {
        val str = raw?.asStringOrNull()?.trim()?.lowercase()
        val intVal = raw?.asIntOrNull()
        return when {
            str == "merge" || str == "merge_tools" || intVal == 1 -> PromptPostProcessingMode.MERGE_CONSECUTIVE
            str == "semi" || str == "semi_tools" || intVal == 2 -> PromptPostProcessingMode.SEMI_STRICT
            str == "strict" || str == "strict_tools" || intVal == 3 -> PromptPostProcessingMode.STRICT
            str == "single" || intVal == 4 -> PromptPostProcessingMode.SINGLE_USER
            str == "none" || str == "" || intVal == 0 -> {
                if (squashFallback) PromptPostProcessingMode.MERGE_CONSECUTIVE else PromptPostProcessingMode.NONE
            }
            squashFallback -> PromptPostProcessingMode.MERGE_CONSECUTIVE
            else -> PromptPostProcessingMode.SEMI_STRICT
        }
    }

    private fun encodePostProcessingMode(mode: PromptPostProcessingMode): String = when (mode) {
        PromptPostProcessingMode.NONE -> ""
        PromptPostProcessingMode.MERGE_CONSECUTIVE -> "merge"
        PromptPostProcessingMode.SEMI_STRICT -> "semi"
        PromptPostProcessingMode.STRICT -> "strict"
        PromptPostProcessingMode.SINGLE_USER -> "single"
    }

    private fun encodeRole(role: PresetBlockRole): String = when (role) {
        PresetBlockRole.SYSTEM -> "system"
        PresetBlockRole.USER -> "user"
        PresetBlockRole.ASSISTANT -> "assistant"
    }

    private fun JsonElement.asStringOrNull(): String? =
        (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun JsonElement.asBooleanOrNull(): Boolean? =
        (this as? JsonPrimitive)?.booleanOrNull

    private fun JsonElement.asIntOrNull(): Int? =
        (this as? JsonPrimitive)?.intOrNull
            ?: (this as? JsonPrimitive)?.floatOrNull?.toInt()

    private fun JsonElement.asFloatOrNull(): Float? =
        (this as? JsonPrimitive)?.floatOrNull
}
