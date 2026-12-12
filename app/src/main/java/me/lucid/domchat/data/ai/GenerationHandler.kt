package me.lucid.domchat.data.ai

import android.content.Context
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.lucid.ai.core.InputSchema
import me.lucid.ai.core.MessageRole
import me.lucid.ai.core.Tool
import me.lucid.ai.core.ToolApprovalMode
import me.lucid.ai.core.merge
import me.lucid.ai.context.ContextTokenEstimator
import me.lucid.ai.context.ContextUsageBreakdown
import me.lucid.ai.context.adaptiveImageLimit
import me.lucid.ai.context.compactToTokenBudget
import me.lucid.ai.context.limitImagesForModel
import me.lucid.ai.context.smartInputBudget
import me.lucid.ai.context.smartOutputTokenBudget
import me.lucid.ai.context.smartFitContext
import me.lucid.ai.context.smartPrepareHistory
import me.lucid.ai.context.effectiveHistoryForContext
import me.lucid.ai.provider.CustomBody
import me.lucid.ai.provider.Modality
import me.lucid.ai.provider.Model
import me.lucid.ai.provider.contextCapacityTokens
import me.lucid.ai.provider.ModelAbility
import me.lucid.ai.provider.Provider
import me.lucid.ai.provider.ProviderManager
import me.lucid.ai.provider.ProviderSetting
import me.lucid.ai.provider.TextGenerationParams
import me.lucid.ai.registry.ModelRegistry
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessageAnnotation
import me.lucid.ai.ui.ToolApprovalState
import me.lucid.ai.ui.UIMessagePart
import me.lucid.ai.ui.handleMessageChunk
import me.lucid.ai.ui.limitContext
import me.lucid.ai.ui.toTurnGroups
import me.lucid.ai.ui.truncate
import me.lucid.ai.ui.stripEphemeralToolImagePayloads
import me.lucid.domchat.data.ai.prompts.DEFAULT_LEARNING_MODE_PROMPT
import me.lucid.domchat.data.ai.tools.parseJsonElementWithRecovery
import me.lucid.domchat.data.ai.tools.recoverInlineAskUserToolCall
import me.lucid.domchat.data.ai.transformers.InputMessageTransformer
import me.lucid.domchat.data.ai.transformers.MessageTransformer
import me.lucid.domchat.data.ai.transformers.OutputMessageTransformer
import me.lucid.domchat.data.ai.transformers.onGenerationFinish
import me.lucid.domchat.data.ai.transformers.transformInput
import me.lucid.domchat.data.ai.transformers.transforms
import me.lucid.domchat.data.ai.transformers.visualTransforms
import me.lucid.domchat.data.datastore.SecretKeyManager
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.datastore.findModelById
import me.lucid.domchat.data.datastore.findProvider
import me.lucid.domchat.data.datastore.getActiveChatPreset
import me.lucid.domchat.data.datastore.getActivePersona
import me.lucid.domchat.data.datastore.getActiveRegexRules
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.AssistantMemory
import me.lucid.domchat.data.model.InjectionPosition
import me.lucid.domchat.data.model.Lorebook
import me.lucid.domchat.data.model.LorebookActivationType
import me.lucid.domchat.data.model.LorebookEntry
import me.lucid.domchat.data.model.ModeAttachmentType
import me.lucid.domchat.data.model.hasManualSkillSelectionOverride
import me.lucid.domchat.data.model.withoutSkillSelectionOverride
import me.lucid.domchat.data.repository.ChatAttachmentRepository
import me.lucid.domchat.data.repository.ConversationRepository
import me.lucid.domchat.data.repository.MemoryRepository
import me.lucid.domchat.utils.applyPlaceholders
import me.lucid.domchat.utils.SkillExportImport
import java.io.File
import java.util.Locale
import kotlin.uuid.Uuid

private const val TAG = "GenerationHandler"
private const val SKILL_MANAGEMENT_TOOL_NAME = "manage_skills"
internal const val MEMORY_SEARCH_TOOL_NAME = "search_memory"
private val lorebookRegexCache = LruCache<String, Regex>(256)

private fun getCachedLorebookRegex(keyword: String, caseSensitive: Boolean): Regex {
    val key = "${if (caseSensitive) '1' else '0'}:$keyword"
    lorebookRegexCache[key]?.let { return it }
    val compiled = if (caseSensitive) {
        Regex(keyword)
    } else {
        Regex(keyword, RegexOption.IGNORE_CASE)
    }
    lorebookRegexCache.put(key, compiled)
    return compiled
}

private fun UIMessage.hasAnyNonEmptyResponsePart(): Boolean = parts.any { part ->
    when (part) {
        is UIMessagePart.Text -> part.text.isNotBlank()
        is UIMessagePart.Reasoning -> part.reasoning.isNotBlank()
        is UIMessagePart.Thinking -> part.thinking.isNotBlank()
        is UIMessagePart.Image -> part.url.isNotBlank()
        is UIMessagePart.Audio -> part.url.isNotBlank()
        is UIMessagePart.Video -> part.url.isNotBlank()
        is UIMessagePart.Document -> part.url.isNotBlank()
        is UIMessagePart.ToolCall -> part.toolName.isNotBlank() || part.arguments.isNotBlank()
        is UIMessagePart.ToolResult -> true
        else -> false
    }
}

private val SMART_CONTEXT_PROTECTED_BODY_KEYS = setOf(
    "messages",
    "input",
    "contents",
    "system",
    "system_instruction",
    "systemInstruction",
    "tools",
    "max_tokens",
    "max_completion_tokens",
    "max_output_tokens",
)

/** Prevent advanced body overrides from silently bypassing the smart manager's hard contract. */
internal fun smartContextSafeCustomBodies(bodies: List<CustomBody>): List<CustomBody> =
    bodies.mapNotNull { body ->
        if (body.key in SMART_CONTEXT_PROTECTED_BODY_KEYS) return@mapNotNull null
        if (body.key == "generationConfig" || body.key == "generation_config") {
            val value = body.value as? JsonObject ?: return@mapNotNull body
            val safeValue = JsonObject(
                value.filterKeys { key ->
                    key !in setOf("maxOutputTokens", "max_output_tokens", "maxTokens", "max_tokens")
                }
            )
            if (safeValue.isEmpty()) null else body.copy(value = safeValue)
        } else {
            body
        }
    }

/**
 * Reserved key a tool may put in its (JSON object) result to hand the model one or more
 * images that providers can't carry inside a tool result. The value is a JSON array of
 * image URLs / data-URLs. [extractInjectedImageParts] strips the key from the tool result
 * (so the raw base64 never reaches the provider — which would 400) and re-delivers the
 * images as a synthetic USER message right after the tool results, where every provider
 * accepts them. Used by the assistant-overlay `look_at_screen` tool.
 */
internal const val TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY = "__inject_user_image_parts"
internal const val TOOL_RESULT_INJECT_USER_IMAGE_PROMPT_KEY = "__inject_user_image_prompt"

/**
 * Pull any [TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY] and [TOOL_RESULT_INJECT_USER_IMAGE_PROMPT_KEY]
 * payloads out of [results], returning the sanitized tool results with `inspected_images` metadata
 * in `content` and structured [me.lucid.ai.ui.ToolResultImage] attached directly to `ToolResult.inspectedImages`
 * when [supportsVision] is true.
 */
internal fun extractInjectedImagePayloads(
    results: List<UIMessagePart.ToolResult>,
    supportsVision: Boolean = true,
): List<UIMessagePart.ToolResult> {
    return results.map { result ->
        val content = result.content
        if (content is JsonObject && (content.containsKey(TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY) || content.containsKey(TOOL_RESULT_INJECT_USER_IMAGE_PROMPT_KEY))) {
            val rawArray = content[TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY] as? JsonArray
            val toolResultImages = mutableListOf<me.lucid.ai.ui.ToolResultImage>()
            val inspectedMetadata = mutableListOf<JsonObject>()

            rawArray?.forEachIndexed { index, element ->
                when (element) {
                    is JsonObject -> {
                        val dataUrl = element["data_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val mimeType = element["mime_type"]?.jsonPrimitive?.contentOrNull
                            ?: me.lucid.ai.ui.extractMimeTypeFromDataUrl(dataUrl, "image/jpeg")
                        val title = element["title"]?.jsonPrimitive?.contentOrNull
                        val sourceUrl = element["source_url"]?.jsonPrimitive?.contentOrNull
                        val markdownImage = element["markdown_image"]?.jsonPrimitive?.contentOrNull
                        val originTool = element["origin_tool"]?.jsonPrimitive?.contentOrNull ?: result.toolName
                        if (dataUrl.isNotBlank()) {
                            toolResultImages.add(
                                me.lucid.ai.ui.ToolResultImage(
                                    url = dataUrl,
                                    mimeType = mimeType,
                                    title = title,
                                    sourceUrl = sourceUrl,
                                    markdownImage = markdownImage,
                                    originTool = originTool,
                                )
                            )
                        }
                        inspectedMetadata.add(
                            buildJsonObject {
                                put("index", JsonPrimitive(index + 1))
                                title?.let { put("title", JsonPrimitive(it)) }
                                sourceUrl?.let { put("source_url", JsonPrimitive(it)) }
                                markdownImage?.let { put("markdown_image", JsonPrimitive(it)) }
                                originTool?.let { put("origin_tool", JsonPrimitive(it)) }
                            }
                        )
                    }
                    is JsonPrimitive -> {
                        val dataUrl = element.contentOrNull.orEmpty()
                        if (dataUrl.isNotBlank()) {
                            val mimeType = me.lucid.ai.ui.extractMimeTypeFromDataUrl(dataUrl, "image/jpeg")
                            val originTool = result.toolName.ifBlank { "look_at_screen" }
                            toolResultImages.add(
                                me.lucid.ai.ui.ToolResultImage(
                                    url = dataUrl,
                                    mimeType = mimeType,
                                    originTool = originTool,
                                )
                            )
                            inspectedMetadata.add(
                                buildJsonObject {
                                    put("index", JsonPrimitive(index + 1))
                                    put("origin_tool", JsonPrimitive(originTool))
                                }
                            )
                        }
                    }
                    else -> {}
                }
            }

            val sanitizedMap = content.toMutableMap()
            sanitizedMap.remove(TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY)
            sanitizedMap.remove(TOOL_RESULT_INJECT_USER_IMAGE_PROMPT_KEY)
            if (inspectedMetadata.isNotEmpty()) {
                sanitizedMap["inspected_images"] = JsonArray(inspectedMetadata)
                sanitizedMap["_notice_to_assistant"] = JsonPrimitive(
                    "These images were fetched by tool execution for your private visual inspection only. The user CANNOT see them. The user DID NOT upload them. If the user should see an image, you MUST output its markdown syntax (e.g. ![title](url)) in your reply."
                )
            }
            result.copy(
                content = JsonObject(sanitizedMap),
                inspectedImages = if (supportsVision) toolResultImages else emptyList(),
            )
        } else {
            result
        }
    }
}

internal fun extractInjectedImageParts(
    results: List<UIMessagePart.ToolResult>,
    supportsVision: Boolean = true,
): Pair<List<UIMessagePart.ToolResult>, List<UIMessagePart.Image>> {
    val sanitized = extractInjectedImagePayloads(results, supportsVision = supportsVision)
    val images = sanitized.flatMap { result ->
        result.inspectedImages.filter { it.url.isNotBlank() }.map { UIMessagePart.Image(url = it.url) }
    }
    return sanitized to images
}

internal fun shouldRegisterMemorySearchTool(assistant: Assistant): Boolean {
    return assistant.enableMemory && assistant.enableMemorySearchTool
}
private const val SKILL_REASON_ASSISTANT = "Enabled for assistant"
private const val SKILL_REASON_CONVERSATION = "Enabled for chat"
private const val SKILL_REASON_TURN = "Activated for this turn"
private const val SKILL_REASON_ALWAYS = "Always enabled"

/**
 * Result of building messages, includes both the messages and info about activated context sources.
 */
data class BuildMessagesResult(
    val messages: List<UIMessage>,
    val activatedLorebookEntries: List<me.lucid.ai.ui.UsedLorebookEntry>,
    val usedModes: List<me.lucid.ai.ui.UsedMode> = emptyList(),
    val usedMemories: List<me.lucid.ai.ui.UsedMemory> = emptyList(),
    val contextUsage: ContextUsageBreakdown? = null,
    val effectiveTools: List<Tool> = emptyList(),
    val messageBudgetTokens: Int? = null,
    /** Inclusive prompt budget before tool definitions are allocated out of message history. */
    val effectiveInputBudgetTokens: Int? = null,
)

internal data class SkillToolState(
    val activeSkills: List<me.lucid.domchat.data.model.Skill>,
    val availableSkills: List<me.lucid.domchat.data.model.Skill>,
    val blockedSkills: List<me.lucid.domchat.data.model.Skill>,
    val activeSkillIds: Set<Uuid>,
)

internal fun selectSmartTools(
    tools: List<Tool>,
    messages: List<UIMessage>,
    model: Model,
    inputBudgetTokens: Int,
): List<Tool> {
    if (tools.isEmpty()) return tools
    val recentMessages = messages.takeLast(12)
    val recentlyUsedNames = recentMessages.flatMap { message ->
        message.getToolCalls().map { it.toolName }
    }.toSet()
    val queryTerms = recentMessages.lastOrNull { it.role == MessageRole.USER }
        ?.toText()
        .orEmpty()
        .lowercase()
        .split(Regex("[^a-z0-9_]+"))
        .filter { it.length >= 3 }
        .toSet()
    data class RankedTool(val index: Int, val tool: Tool, val tokens: Int, val score: Int)
    val ranked = tools.mapIndexed { index, tool ->
        val systemPromptTokens = runCatching { tool.systemPrompt(model, messages) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { ContextTokenEstimator.textTokens(it, model) }
            ?: 0
        val searchable = "${tool.name} ${tool.description}".lowercase()
        val semanticHits = queryTerms.count { term -> searchable.contains(term) }
        val score = when {
            tool.name in recentlyUsedNames -> 10_000
            tool.name == "look_at_screen" -> 8_000
            tool.name == SKILL_MANAGEMENT_TOOL_NAME || tool.name == "ask_user" -> 2_000
            else -> semanticHits * 100 - index
        }
        RankedTool(
            index = index,
            tool = tool,
            tokens = (ContextTokenEstimator.toolDefinitionTokens(tool, model).toLong() + systemPromptTokens)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt(),
            score = score,
        )
    }
    val total = ranked.sumOf { it.tokens }
    val allocation = (inputBudgetTokens * 0.22).toInt()
        .coerceAtLeast(128)
        .coerceAtMost((inputBudgetTokens - 128).coerceAtLeast(0))
    if (total <= allocation) return tools

    var remaining = allocation
    val selected = mutableSetOf<Int>()
    ranked.sortedByDescending { it.score }.forEach { candidate ->
        if (candidate.tokens <= remaining) {
            selected += candidate.index
            remaining = (remaining - candidate.tokens).coerceAtLeast(0)
        }
    }
    return ranked.filter { it.index in selected }.map { it.tool }
}

internal data class SkillActivationOutcome(
    val activatedSkills: List<me.lucid.domchat.data.model.Skill>,
    val alreadyActiveSkills: List<me.lucid.domchat.data.model.Skill>,
    val blockedSkills: List<me.lucid.domchat.data.model.Skill>,
    val unmatchedTargets: List<String>,
    val updatedTurnScopedSkillIds: Set<Uuid>,
    val activeSkillIds: Set<Uuid>,
)

internal fun resolveManualSkillIds(
    assistantDefaultSkillIds: Set<Uuid>,
    conversationSkillIds: Set<Uuid>,
    allSkillIds: Set<Uuid>,
): Set<Uuid> {
    val baseSkillIds = if (conversationSkillIds.hasManualSkillSelectionOverride() || conversationSkillIds.isNotEmpty()) {
        conversationSkillIds.withoutSkillSelectionOverride()
    } else {
        assistantDefaultSkillIds
    }
    return baseSkillIds.intersect(allSkillIds)
}

internal fun resolveActiveSkillIds(
    assistantDefaultSkillIds: Set<Uuid>,
    conversationSkillIds: Set<Uuid>,
    turnScopedSkillIds: Set<Uuid>,
    allSkillIds: Set<Uuid>,
    alwaysEnabledSkillIds: Set<Uuid> = emptySet(),
): Set<Uuid> {
    val defaultEnabledSkillIds = if (conversationSkillIds.hasManualSkillSelectionOverride()) {
        emptySet()
    } else {
        alwaysEnabledSkillIds
    }
    return (
        resolveManualSkillIds(
            assistantDefaultSkillIds = assistantDefaultSkillIds,
            conversationSkillIds = conversationSkillIds,
            allSkillIds = allSkillIds,
        ) + turnScopedSkillIds + defaultEnabledSkillIds
        ).intersect(allSkillIds)
}

internal fun buildSkillToolState(
    skills: List<me.lucid.domchat.data.model.Skill>,
    assistantId: Uuid,
    assistantDefaultSkillIds: Set<Uuid>,
    conversationSkillIds: Set<Uuid>,
    turnScopedSkillIds: Set<Uuid>,
): SkillToolState {
    val usableSkills = skills.filter { skill ->
        skill.instructions.isNotBlank() && skill.isAvailableForAssistant(assistantId)
    }
    val allSkillIds = usableSkills.map { it.id }.toSet()
    val alwaysEnabledSkillIds = usableSkills.filter { it.alwaysEnabled }.map { it.id }.toSet()
    val activeSkillIds = resolveActiveSkillIds(
        assistantDefaultSkillIds = assistantDefaultSkillIds,
        conversationSkillIds = conversationSkillIds,
        turnScopedSkillIds = turnScopedSkillIds,
        allSkillIds = allSkillIds,
        alwaysEnabledSkillIds = alwaysEnabledSkillIds,
    )
    // Always-enabled skills are invisible to the manage_skills tool:
    // they cannot be toggled by the AI so they don't appear in any tool list.
    // A skill may be enabled by the user but opt out of model-driven discovery.
    // Keep it active when selected, while preventing the model from activating it.
    val toggleableSkills = usableSkills.filterNot { it.disableModelInvocation }
    val autonomousSkills = toggleableSkills.filter { skill ->
        skill.canAssistantAutonomouslyToggle(assistantId)
    }

    return SkillToolState(
        activeSkills = autonomousSkills.filter { skill -> activeSkillIds.contains(skill.id) },
        availableSkills = autonomousSkills.filterNot { skill -> activeSkillIds.contains(skill.id) },
        blockedSkills = toggleableSkills.filterNot { skill -> skill.canAssistantAutonomouslyToggle(assistantId) },
        activeSkillIds = activeSkillIds,
    )
}

private fun normalizeSkillKey(value: String): String {
    return value.trim().lowercase(Locale.ROOT)
}

private fun buildSkillLookup(
    skills: List<me.lucid.domchat.data.model.Skill>,
): Map<String, me.lucid.domchat.data.model.Skill> {
    return buildMap {
        skills.forEach { skill ->
            put(skill.id.toString().lowercase(Locale.ROOT), skill)
            val normalizedName = skill.name.trim().lowercase(Locale.ROOT)
            if (normalizedName.isNotBlank()) {
                put(normalizedName, skill)
            }
        }
    }
}

internal fun activateSkillsForTurn(
    targets: List<String>,
    availableSkills: List<me.lucid.domchat.data.model.Skill>,
    activeSkills: List<me.lucid.domchat.data.model.Skill>,
    blockedSkills: List<me.lucid.domchat.data.model.Skill>,
    currentTurnScopedSkillIds: Set<Uuid>,
): SkillActivationOutcome {
    val availableByKey = buildSkillLookup(availableSkills)
    val activeByKey = buildSkillLookup(activeSkills)
    val blockedByKey = buildSkillLookup(blockedSkills)

    val activated = linkedSetOf<me.lucid.domchat.data.model.Skill>()
    val alreadyActive = linkedSetOf<me.lucid.domchat.data.model.Skill>()
    val blocked = linkedSetOf<me.lucid.domchat.data.model.Skill>()
    val unmatched = mutableListOf<String>()

    targets.forEach { rawTarget ->
        val targetKey = normalizeSkillKey(rawTarget)
        when {
            availableByKey.containsKey(targetKey) -> activated += availableByKey.getValue(targetKey)
            activeByKey.containsKey(targetKey) -> alreadyActive += activeByKey.getValue(targetKey)
            blockedByKey.containsKey(targetKey) -> blocked += blockedByKey.getValue(targetKey)
            else -> unmatched += rawTarget
        }
    }

    return SkillActivationOutcome(
        activatedSkills = activated.toList(),
        alreadyActiveSkills = alreadyActive.toList(),
        blockedSkills = blocked.toList(),
        unmatchedTargets = unmatched,
        updatedTurnScopedSkillIds = currentTurnScopedSkillIds + activated.map { it.id },
        activeSkillIds = activeSkills.map { it.id }.toSet() + activated.map { it.id },
    )
}

internal fun buildUsedModes(
    availableSkills: List<me.lucid.domchat.data.model.Skill>,
    assistantDefaultSkillIds: Set<Uuid>,
    conversationSkillIds: Set<Uuid>,
    turnScopedSkillIds: Set<Uuid>,
    alwaysEnabledSkillIds: Set<Uuid> = availableSkills.filter { it.alwaysEnabled }.map { it.id }.toSet(),
): List<me.lucid.ai.ui.UsedMode> {
    val allSkillIds = availableSkills.map { it.id }.toSet()
    val activeSkillIds = resolveActiveSkillIds(
        assistantDefaultSkillIds = assistantDefaultSkillIds,
        conversationSkillIds = conversationSkillIds,
        turnScopedSkillIds = turnScopedSkillIds,
        allSkillIds = allSkillIds,
        alwaysEnabledSkillIds = alwaysEnabledSkillIds,
    )
    val enabledSkills = availableSkills.filter { skill ->
        activeSkillIds.contains(skill.id)
    }

    return enabledSkills.mapIndexed { index, skill ->
        val reason = when {
            skill.alwaysEnabled -> SKILL_REASON_ALWAYS
            turnScopedSkillIds.contains(skill.id) -> SKILL_REASON_TURN
            conversationSkillIds.contains(skill.id) -> SKILL_REASON_CONVERSATION
            else -> SKILL_REASON_ASSISTANT
        }
        me.lucid.ai.ui.UsedMode(
            modeId = skill.id.toString(),
            modeName = skill.name,
            modeIcon = skill.icon,
            priority = enabledSkills.size - index,
            activationReason = reason,
        )
    }
}

internal fun createSkillManagementTool(
    state: SkillToolState,
    currentTurnScopedSkillIds: Set<Uuid>,
    automaticInvocationEnabled: Boolean = true,
    onUpdateTurnScopedSkillIds: suspend (Set<Uuid>) -> Unit,
): Tool? {
    if (!automaticInvocationEnabled || state.availableSkills.isEmpty()) {
        return null
    }

    fun parseTargets(args: kotlinx.serialization.json.JsonElement): List<String> {
        val params = args.jsonObject
        val targetsFromList = (params["skills"] as? JsonArray)
            ?.mapNotNull { item ->
                (item as? JsonPrimitive)?.contentOrNull
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            }
            ?: emptyList()
        val targetFromSingle = (params["skill"] as? JsonPrimitive)
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        return (targetsFromList + listOfNotNull(targetFromSingle))
            .flatMap { raw ->
                raw.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
            }
            .distinct()
    }

    fun summarizeSkill(skill: me.lucid.domchat.data.model.Skill): String {
        val description = skill.description
            .ifBlank { "No description provided." }
            .replace('\n', ' ')
            .trim()
            .take(120)
        return skill.compatibility
            ?.takeIf { it.isNotBlank() }
            ?.let { "$description (Requires: ${it.replace('\n', ' ').take(64)})" }
            ?: description
    }

    val availableSkillSummary = state.availableSkills.joinToString("; ") { skill ->
        val label = skill.name.ifBlank { skill.id.toString() }
        "$label: ${summarizeSkill(skill)}"
    }

    return Tool(
        name = SKILL_MANAGEMENT_TOOL_NAME,
        description = "Activate relevant skills for this turn; their full instructions load on the next step. Available: $availableSkillSummary",
        parameters = {
            InputSchema.Obj(
                properties = buildJsonObject {
                    put("skills", buildJsonObject {
                        put("type", "array")
                        put("description", "Skills to activate for this turn, referenced by exact id or exact skill name.")
                        put("items", buildJsonObject {
                            put("type", "string")
                        })
                    })
                },
                required = listOf("skills"),
            )
        },
        execute = { args ->
            val targets = parseTargets(args)
            if (targets.isEmpty()) {
                error("Provide at least one skill target in `skills` or `skill`.")
            }

            val outcome = activateSkillsForTurn(
                targets = targets,
                availableSkills = state.availableSkills,
                activeSkills = state.activeSkills,
                blockedSkills = state.blockedSkills,
                currentTurnScopedSkillIds = currentTurnScopedSkillIds,
            )

            if (outcome.updatedTurnScopedSkillIds != currentTurnScopedSkillIds) {
                onUpdateTurnScopedSkillIds(outcome.updatedTurnScopedSkillIds)
            }

            buildJsonObject {
                put("updated", JsonPrimitive(outcome.updatedTurnScopedSkillIds != currentTurnScopedSkillIds))
                put(
                    "activated",
                    JsonArray(
                        outcome.activatedSkills.map { skill ->
                            buildJsonObject {
                                put("id", JsonPrimitive(skill.id.toString()))
                                put("name", JsonPrimitive(skill.name))
                            }
                        }
                    )
                )
                put(
                    "already_active",
                    JsonArray(
                        outcome.alreadyActiveSkills.map { skill ->
                            buildJsonObject {
                                put("id", JsonPrimitive(skill.id.toString()))
                                put("name", JsonPrimitive(skill.name))
                            }
                        }
                    )
                )
                put(
                    "blocked",
                    JsonArray(
                        outcome.blockedSkills.map { skill ->
                            buildJsonObject {
                                put("id", JsonPrimitive(skill.id.toString()))
                                put("name", JsonPrimitive(skill.name))
                            }
                        }
                    )
                )
                put(
                    "unmatched",
                    JsonArray(outcome.unmatchedTargets.map { JsonPrimitive(it) })
                )
                put(
                    "enabled_skill_ids",
                    JsonArray(outcome.activeSkillIds.map { JsonPrimitive(it.toString()) })
                )
            }
        }
    )
}

@Serializable
sealed interface GenerationChunk {
    data class Messages(
        val messages: List<UIMessage>
    ) : GenerationChunk
}

class GenerationHandler(
    private val context: Context,
    private val providerManager: ProviderManager,
    private val json: Json,
    private val memoryRepo: MemoryRepository,
    private val chatAttachmentRepository: ChatAttachmentRepository,
    private val conversationRepo: ConversationRepository,
    private val aiLoggingManager: AILoggingManager,
    private val embeddingService: me.lucid.domchat.data.ai.rag.EmbeddingService,
    private val memorySearchService: MemorySearchService,
    private val secretKeyManager: SecretKeyManager,
    private val runtimeInfo: GenerationRuntimeInfo = AndroidGenerationRuntimeInfo(),
) {
    fun generateText(
        settings: Settings,
        model: Model,
        messages: List<UIMessage>,
        inputTransformers: List<InputMessageTransformer> = emptyList(),
        outputTransformers: List<OutputMessageTransformer> = emptyList(),
        assistant: Assistant,
        memories: List<AssistantMemory>? = null,
        tools: List<Tool> = emptyList(),
        truncateIndex: Int = -1,
        maxSteps: Int = 256,
        enabledModeIds: Set<Uuid> = emptySet(),
        enabledLorebookIds: Set<Uuid>? = null,
        enabledPromptPresetIds: Set<String>? = null,
        activeChatPresetId: String? = null,
        activeConversationId: Uuid? = null,
        contextSummary: String? = null,
        contextSummaryUpToIndex: Int = -1,
        onContextUsage: suspend (ContextUsageBreakdown) -> Unit = {},
        contextUsageSourceKey: Int? = null,
        contextBudgetScale: Double = 1.0,
    ): Flow<GenerationChunk> = channelFlow {
        // Older app-created skills predate package storage. Materialize their
        // canonical SKILL.md before a workspace starts so resource paths in the
        // prompt always point to a real package.
        settings.skills.forEach { skill ->
            runCatching { SkillExportImport.ensureManagedSkillPackage(context, skill) }
                .onFailure { Log.w(TAG, "Could not sync skill package ${skill.name}", it) }
        }
        val model = if (me.lucid.ai.provider.isVisionSupportedModel(model.modelId, model.canonicalModelId) &&
            !model.inputModalities.contains(Modality.IMAGE)) {
            model.copy(inputModalities = model.inputModalities + Modality.IMAGE)
        } else {
            model
        }
        val provider = secretKeyManager.populateProviderSecrets(
            model.findProvider(settings.providers) ?: error("Provider not found")
        )
        val providerImpl = providerManager.getProviderByType(provider)

        var messages: List<UIMessage> = messages
        val allSkillIds = settings.skills
            .filter { it.instructions.isNotBlank() }
            .map { it.id }
            .toSet()
        val assistantDefaultSkillIds = settings.skills
            .filter { it.instructions.isNotBlank() && it.isAvailableForAssistant(assistant.id) }
            .map { it.id }
            .toSet()
            .let { assistant.enabledSkillIds.intersect(it) }
        val conversationSkillIds = enabledModeIds
        var currentTurnScopedSkillIds = emptySet<Uuid>()

        for (stepIndex in 0 until maxSteps) {
            Log.i(TAG, "streamText: start step #$stepIndex (${model.id})")

            val toolsInternal = buildList {
                Log.i(TAG, "generateInternal: build tools($assistant)")
                // Add memory tools if memory is enabled for this assistant
                if (assistant.enableMemory) {
                    buildMemoryTools(
                        onCreation = { content ->
                            memoryRepo.addMemory(assistant.id.toString(), content)
                        },
                        onUpdate = { id, content ->
                            memoryRepo.updateContent(id, content)
                        },
                        onDelete = { id ->
                            memoryRepo.deleteMemory(id)
                        },
                        onSearch = if (shouldRegisterMemorySearchTool(assistant)) {
                            { query, limit, timeRange ->
                                memorySearchService.searchMemory(
                                    assistant = assistant,
                                    activeConversationId = activeConversationId,
                                    query = query,
                                    limit = limit,
                                    timeRange = timeRange,
                                )
                            }
                        } else {
                            null
                        }
                    ).let(this::addAll)
                }
                createSkillManagementTool(
                    state = buildSkillToolState(
                        skills = settings.skills,
                        assistantId = assistant.id,
                        assistantDefaultSkillIds = assistantDefaultSkillIds,
                        conversationSkillIds = conversationSkillIds,
                        turnScopedSkillIds = currentTurnScopedSkillIds,
                    ),
                    currentTurnScopedSkillIds = currentTurnScopedSkillIds,
                    automaticInvocationEnabled = assistant.enableAutomaticSkillInvocation &&
                        model.abilities.contains(ModelAbility.TOOL),
                    onUpdateTurnScopedSkillIds = { updatedIds ->
                        currentTurnScopedSkillIds = updatedIds.intersect(allSkillIds)
                    },
                )?.let(this::add)
                addAll(tools)
            }

            generateInternal(
                assistant = assistant,
                settings = settings,
                messages = messages,
                onUpdateMessages = {
                    messages = it
                    send(
                        GenerationChunk.Messages(
                            messages.visualTransforms(
                                transformers = outputTransformers,
                                context = context,
                                model = model,
                                assistant = assistant,
                                onlyLatest = true,
                                conversationActiveChatPresetId = activeChatPresetId,
                            )
                        )
                    )
                },
                transformers = inputTransformers,
                model = model,
                providerImpl = providerImpl,
                provider = provider,
                tools = toolsInternal,
                memories = memories ?: emptyList(),
                truncateIndex = truncateIndex,
                stream = assistant.streamOutput,
                conversationEnabledModeIds = conversationSkillIds,
                turnScopedEnabledModeIds = currentTurnScopedSkillIds,
                conversationEnabledLorebookIds = enabledLorebookIds,
                conversationEnabledPromptPresetIds = enabledPromptPresetIds,
                conversationActiveChatPresetId = activeChatPresetId,
                activeConversationId = activeConversationId,
                contextSummary = contextSummary,
                contextSummaryUpToIndex = contextSummaryUpToIndex,
                onContextUsage = onContextUsage,
                contextUsageSourceKey = contextUsageSourceKey,
                contextBudgetScale = contextBudgetScale,
            )
            messages = messages.visualTransforms(
                transformers = outputTransformers,
                context = context,
                model = model,
                assistant = assistant,
                conversationActiveChatPresetId = activeChatPresetId,
            )
            messages = messages.onGenerationFinish(
                transformers = outputTransformers,
                context = context,
                model = model,
                assistant = assistant,
                conversationActiveChatPresetId = activeChatPresetId,
            )
            messages = messages.recoverInlineAskUserToolCall(json)
            send(GenerationChunk.Messages(messages))

            val toolCalls = messages.lastOrNull()?.getToolCalls().orEmpty()
            if (toolCalls.isEmpty()) {
                val stripped = messages.stripEphemeralToolImagePayloads()
                if (stripped !== messages) {
                    messages = stripped
                    send(GenerationChunk.Messages(messages))
                }
                // no tool calls, break
                break
            }
            // handle tool calls
            val results = arrayListOf<UIMessagePart.ToolResult>()
            val pendingToolCallIds = mutableSetOf<String>()
            toolCalls.forEach { toolCall ->
                runCatching {
                    val tool = toolsInternal.find { tool -> tool.name == toolCall.toolName }
                        ?: error("Tool ${toolCall.toolName} not found")
                    val args = parseToolCallArguments(toolCall.arguments)
                    if (tool.approvalMode == ToolApprovalMode.RequiresApproval) {
                        pendingToolCallIds += toolCall.toolCallId
                        return@runCatching
                    }
                    Log.i(TAG, "generateText: executing tool ${tool.name} with args: $args")
                    val result = tool.execute(args)
                    results += UIMessagePart.ToolResult(
                        toolName = toolCall.toolName,
                        toolCallId = toolCall.toolCallId,
                        content = result,
                        arguments = args,
                        metadata = toolCall.metadata
                    )
                }.onFailure {
                    Log.e(TAG, "Tool execution failed: ${toolCall.toolName}", it)
                    results += UIMessagePart.ToolResult(
                        toolName = toolCall.toolName,
                        toolCallId = toolCall.toolCallId,
                        metadata = toolCall.metadata,
                        content = buildJsonObject {
                            put(
                                "error",
                                JsonPrimitive(formatToolExecutionError(it))
                            )
                        },
                        arguments = runCatching {
                            parseToolCallArguments(toolCall.arguments)
                        }.getOrElse { JsonObject(emptyMap()) }
                    )
                }
            }
            if (pendingToolCallIds.isNotEmpty()) {
                messages = messages.markPendingToolCalls(pendingToolCallIds)
                send(GenerationChunk.Messages(messages))
                if (results.isNotEmpty()) {
                    messages = appendToolResultsAndInjectedImages(messages, results, model)
                    send(
                        GenerationChunk.Messages(
                            messages.transforms(
                                transformers = outputTransformers,
                                context = context,
                                model = model,
                                assistant = assistant
                            )
                        )
                    )
                }
                break
            }
            messages = appendToolResultsAndInjectedImages(messages, results, model)
            send(
                GenerationChunk.Messages(
                    messages.transforms(
                        transformers = outputTransformers,
                        context = context,
                        model = model,
                        assistant = assistant
                    )
                )
            )
        }
        val stripped = messages.stripEphemeralToolImagePayloads()
        if (stripped !== messages) {
            messages = stripped
            send(GenerationChunk.Messages(messages))
        }
    }.flowOn(Dispatchers.IO)

    private fun appendToolResultsAndInjectedImages(
        messages: List<UIMessage>,
        results: List<UIMessagePart.ToolResult>,
        model: Model,
    ): List<UIMessage> {
        val supportsVision = model.inputModalities.contains(Modality.IMAGE)
        val sanitizedResults = extractInjectedImagePayloads(results, supportsVision = supportsVision)
        return messages + UIMessage(
            role = MessageRole.TOOL,
            parts = sanitizedResults
        )
    }

    suspend fun buildMessages(
        assistant: Assistant,
        settings: Settings,
        messages: List<UIMessage>,
        model: Model,
        tools: List<Tool>,
        memories: List<AssistantMemory>,
        truncateIndex: Int,
        conversationEnabledModeIds: Set<Uuid> = emptySet(),
        turnScopedEnabledModeIds: Set<Uuid> = emptySet(),
        conversationEnabledLorebookIds: Set<Uuid>? = null,
        conversationEnabledPromptPresetIds: Set<String>? = null,
        conversationActiveChatPresetId: String? = null,
        activeConversationId: Uuid? = null,
        contextSummary: String? = null,
        contextSummaryUpToIndex: Int = -1,
        contextUsageSourceKey: Int? = null,
        contextBudgetScale: Double = 1.0,
    ): BuildMessagesResult {
        val model = if (me.lucid.ai.provider.isVisionSupportedModel(model.modelId, model.canonicalModelId) &&
            !model.inputModalities.contains(Modality.IMAGE)) {
            model.copy(inputModalities = model.inputModalities + Modality.IMAGE)
        } else {
            model
        }
        fun estimateTokens(text: String) = ContextTokenEstimator.textTokens(text, model)
        fun estimateTokens(message: UIMessage) = ContextTokenEstimator.messageTokens(message, model)

        val smartEnabled = assistant.smartContextManagement &&
            model.contextCapacityTokens?.let { it > 0 } == true
        val maxTokens = if (smartEnabled) {
            smartInputBudget(model, assistant.maxTokens) ?: assistant.maxTokenUsage
        } else {
            assistant.maxTokenUsage
        }.let { budget ->
            if (smartEnabled) {
                (budget * contextBudgetScale.coerceIn(0.08, 1.0)).toInt().coerceAtLeast(1)
            } else budget
        }
        val smartPlan = if (smartEnabled) {
            me.lucid.ai.context.ContextPlanner.plan(
                messages = messages,
                model = model,
                customBudgetTokens = maxTokens,
                systemPromptTokens = estimateTokens(assistant.systemPrompt),
                toolDefinitionTokens = tools.sumOf { ContextTokenEstimator.toolDefinitionTokens(it, model) },
            )
        } else null

        val effectiveTools = when {
            ModelAbility.TOOL !in model.abilities -> emptyList()
            smartEnabled && smartPlan?.allowToolDistillation == true -> selectSmartTools(tools, messages, model, maxTokens)
            else -> tools
        }
        var currentTokens = 0

        // Cosine similarity for RAG matching
        fun cosineSimilarity(a: List<Float>, b: List<Float>): Float {
            if (a.size != b.size) return 0f
            var dotProduct = 0f
            var normA = 0f
            var normB = 0f
            for (i in a.indices) {
                dotProduct += a[i] * b[i]
                normA += a[i] * a[i]
                normB += b[i] * b[i]
            }
            val denominator = kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB)
            return if (denominator == 0f) 0f else dotProduct / denominator
        }
        
        // Helper to match a single keyword against searchText, skipping blanks and respecting whole-word / regex / case
        fun matchesLorebookKeyword(searchText: String, rawKeyword: String, entry: LorebookEntry): Boolean {
            val keyword = rawKeyword.trim()
            if (keyword.isEmpty()) return false
            return if (entry.useRegex) {
                try {
                    getCachedLorebookRegex(keyword, entry.caseSensitive).containsMatchIn(searchText)
                } catch (e: Exception) {
                    Log.w(TAG, "Invalid regex in lorebook entry: $keyword", e)
                    false
                }
            } else if (entry.matchWholeWords) {
                try {
                    val wholeWordPattern = "\\b${Regex.escape(keyword)}\\b"
                    getCachedLorebookRegex(wholeWordPattern, entry.caseSensitive).containsMatchIn(searchText)
                } catch (e: Exception) {
                    if (entry.caseSensitive) searchText.contains(keyword) else searchText.contains(keyword, ignoreCase = true)
                }
            } else {
                if (entry.caseSensitive) {
                    searchText.contains(keyword)
                } else {
                    searchText.contains(keyword, ignoreCase = true)
                }
            }
        }

        // Helper to check if and why lorebook entry activated, respecting entry.scanDepth,
        // whole-word matching, secondary selective logic, delay, sticky, cooldown, and probability.
        val allMessageTexts = messages.map { it.toText() }
        val scanTextByDepth = hashMapOf<Int, String>()
        val assistantTurns = messages.filter { it.role == me.lucid.ai.core.MessageRole.ASSISTANT }

        fun turnsSinceEntryLastTriggered(entryIdStr: String): Int? {
            for (offset in 0 until assistantTurns.size) {
                val turn = assistantTurns[assistantTurns.size - 1 - offset]
                if (turn.usedLorebookEntries.orEmpty().any { it.entryId == entryIdStr }) {
                    return offset + 1
                }
            }
            return null
        }

        fun getLorebookEntryActivationReason(
            entry: LorebookEntry,
            queryEmbedding: List<Float>? = null,
            overrideScanText: String? = null,
            isRecursionPass: Boolean = false,
        ): String? {
            if (!entry.enabled) return null
            if (!isRecursionPass && entry.delayUntilRecursion) return null
            if (isRecursionPass && entry.excludeRecursion) return null
            if (entry.delay > 0 && allMessageTexts.size < entry.delay) return null

            val entryIdStr = entry.id.toString()
            val turnsSinceLast = if (!isRecursionPass && (entry.sticky > 0 || entry.cooldown > 0)) {
                turnsSinceEntryLastTriggered(entryIdStr)
            } else null

            // Sticky: stays active for N assistant turns after last activation
            if (turnsSinceLast != null && entry.sticky > 0 && turnsSinceLast <= entry.sticky) {
                return "Sticky ($turnsSinceLast/${entry.sticky})"
            }
            // Cooldown: blocked for N turns after activation (or after sticky finishes)
            if (turnsSinceLast != null && entry.cooldown > 0 && turnsSinceLast <= (entry.sticky + entry.cooldown)) {
                return null
            }

            val baseReason = when (entry.activationType) {
                LorebookActivationType.ALWAYS -> if (isRecursionPass) null else "Always Active"
                LorebookActivationType.KEYWORDS -> {
                    val primaryKeys = entry.keywords.map { it.trim() }.filter { it.isNotEmpty() }
                    if (primaryKeys.isEmpty()) return null
                    val scanDepth = entry.scanDepth.coerceAtLeast(1)
                    val searchText = overrideScanText ?: scanTextByDepth.getOrPut(scanDepth) {
                        allMessageTexts.takeLast(scanDepth).joinToString(" ")
                    }
                    val matchingKeyword = primaryKeys.firstOrNull { keyword ->
                        matchesLorebookKeyword(searchText, keyword, entry)
                    } ?: return null

                    val secondaryKeys = entry.secondaryKeywords.map { it.trim() }.filter { it.isNotEmpty() }
                    if (secondaryKeys.isNotEmpty()) {
                        val secondaryPassed = when (entry.selectiveLogic) {
                            me.lucid.domchat.data.model.LorebookSelectiveLogic.AND_ANY ->
                                secondaryKeys.any { matchesLorebookKeyword(searchText, it, entry) }
                            me.lucid.domchat.data.model.LorebookSelectiveLogic.NOT_ALL ->
                                !secondaryKeys.all { matchesLorebookKeyword(searchText, it, entry) }
                            me.lucid.domchat.data.model.LorebookSelectiveLogic.NOT_ANY ->
                                secondaryKeys.none { matchesLorebookKeyword(searchText, it, entry) }
                            me.lucid.domchat.data.model.LorebookSelectiveLogic.AND_ALL ->
                                secondaryKeys.all { matchesLorebookKeyword(searchText, it, entry) }
                        }
                        if (!secondaryPassed) return null
                    }
                    if (isRecursionPass) "Recursion: $matchingKeyword" else "Keyword: $matchingKeyword"
                }
                LorebookActivationType.RAG -> {
                    if (isRecursionPass) return null
                    if (entry.embedding == null || entry.embedding.isEmpty()) {
                        Log.d(TAG, "RAG entry '${entry.name}' has no embedding, skipping")
                        null
                    } else if (queryEmbedding == null) {
                        Log.d(TAG, "No query embedding available for RAG matching")
                        null
                    } else {
                        val similarity = cosineSimilarity(entry.embedding, queryEmbedding)
                        val threshold = 0.7f
                        val activated = similarity >= threshold
                        if (activated) {
                            val scoreStr = try {
                                "%.2f".format(similarity)
                            } catch (e: Exception) {
                                similarity.toString().take(4)
                            }
                            Log.d(TAG, "RAG entry '${entry.name}' activated with similarity $similarity")
                            "RAG Match ($scoreStr)"
                        } else null
                    }
                }
            } ?: return null

            val prob = entry.probability.coerceIn(0, 100)
            if (prob <= 0) return null
            if (prob < 100 && kotlin.random.Random.nextInt(100) >= prob) {
                return null
            }
            return baseReason
        }

        // Get recent message text for query embedding
        val recentMessagesForScan = allMessageTexts.takeLast(10)

        val availableSkills = settings.skills.filter { skill ->
            skill.enabled && skill.instructions.isNotBlank()
        }
        val allSkillIds = availableSkills.map { it.id }.toSet()
        val assistantAvailableSkillIds = settings.skills
            .filter { it.enabled && it.instructions.isNotBlank() && it.isAvailableForAssistant(assistant.id) }
            .map { it.id }
            .toSet()
        val alwaysEnabledSkillIds = availableSkills
            .filter { it.alwaysEnabled && assistantAvailableSkillIds.contains(it.id) }
            .map { it.id }
            .toSet()
        val assistantDefaultSkillIds = settings.skills
            .filter { it.enabled && it.instructions.isNotBlank() && it.isAvailableForAssistant(assistant.id) }
            .map { it.id }
            .toSet()
            .let { assistant.enabledSkillIds.intersect(it) }
        val activeSkillIds = resolveActiveSkillIds(
            assistantDefaultSkillIds = assistantDefaultSkillIds,
            conversationSkillIds = conversationEnabledModeIds,
            turnScopedSkillIds = turnScopedEnabledModeIds,
            allSkillIds = allSkillIds,
            alwaysEnabledSkillIds = alwaysEnabledSkillIds,
        )
        val enabledSkills = availableSkills.filter { activeSkillIds.contains(it.id) }
        val usedModes = buildUsedModes(
            availableSkills = availableSkills,
            assistantDefaultSkillIds = assistantDefaultSkillIds,
            conversationSkillIds = conversationEnabledModeIds,
            turnScopedSkillIds = turnScopedEnabledModeIds,
            alwaysEnabledSkillIds = alwaysEnabledSkillIds,
        )

        // Merge lorebooks enabled on the active User Persona with conversation / assistant lorebooks
        val personaLorebookIds = settings.displaySetting
            .getActivePersona()
            .enabledLorebookIds
            .mapNotNull { rawId -> runCatching { kotlin.uuid.Uuid.parse(rawId) }.getOrNull() }
            .toSet()
        val activeLorebookIds = (conversationEnabledLorebookIds ?: assistant.enabledLorebookIds) + personaLorebookIds
        val lorebooksForAssistant = settings.lorebooks
            .filter { it.enabled && activeLorebookIds.contains(it.id) }
        val hasRagEntries = lorebooksForAssistant.any { lorebook ->
            lorebook.entries.any { it.activationType == LorebookActivationType.RAG && it.enabled }
        }
        
        // Compute query embedding only if there are RAG entries
        val queryEmbedding: List<Float>? = if (hasRagEntries) {
            try {
                val queryText = recentMessagesForScan.takeLast(3).joinToString("\n")
                if (queryText.isNotBlank()) {
                    embeddingService.embed(queryText)
                } else null
            } catch (e: Exception) {
                Log.w(TAG, "Failed to compute query embedding for RAG", e)
                null
            }
        } else null

        // Collect activated lorebook entries from enabled lorebooks assigned to this assistant / persona
        // Respecting insertionOrder, token budgets, and 1-pass recursion
        data class ActivatedEntryWithLorebook(val lorebook: Lorebook, val entry: LorebookEntry, val entryIndex: Int, val reason: String)
        val activatedEntriesWithLorebook = mutableListOf<ActivatedEntryWithLorebook>()
        val activatedEntryIds = mutableSetOf<kotlin.uuid.Uuid>()
        val lorebookUsedTokens = mutableMapOf<kotlin.uuid.Uuid, Int>()

        fun tryAddActivatedEntry(lorebook: Lorebook, entry: LorebookEntry, index: Int, reason: String) {
            if (!activatedEntryIds.add(entry.id)) return
            val maxLorebookBudget = if (lorebook.tokenBudget > 0) lorebook.tokenBudget else Int.MAX_VALUE
            val entryTokens = estimateTokens(entry.prompt)
            val maxEntryBudget = if (entry.tokenBudget > 0) entry.tokenBudget else Int.MAX_VALUE
            if (entryTokens <= maxEntryBudget) {
                val currentLorebookTokens = lorebookUsedTokens.getOrDefault(lorebook.id, 0)
                if (currentLorebookTokens + entryTokens <= maxLorebookBudget) {
                    activatedEntriesWithLorebook.add(ActivatedEntryWithLorebook(lorebook, entry, index, reason))
                    lorebookUsedTokens[lorebook.id] = currentLorebookTokens + entryTokens
                } else {
                    activatedEntryIds.remove(entry.id)
                    Log.d(TAG, "Skipping lorebook entry ${entry.name}: lorebook budget reached ($currentLorebookTokens/$maxLorebookBudget)")
                }
            } else {
                activatedEntryIds.remove(entry.id)
                Log.d(TAG, "Skipping lorebook entry ${entry.name}: entry token budget exceeded ($entryTokens/$maxEntryBudget)")
            }
        }

        for (lorebook in lorebooksForAssistant) {
            val orderedEntries = lorebook.entries.withIndex()
                .sortedWith(compareBy<IndexedValue<LorebookEntry>> { it.value.insertionOrder }.thenBy { it.index })
            for ((index, entry) in orderedEntries) {
                val reason = getLorebookEntryActivationReason(entry, queryEmbedding)
                if (reason != null) {
                    tryAddActivatedEntry(lorebook, entry, index, reason)
                }
            }
        }

        // Single-pass recursion: scan text of activated entries that do not preventRecursion
        val recursionSourceText = activatedEntriesWithLorebook
            .filter { !it.entry.preventRecursion }
            .joinToString("\n") { it.entry.prompt }
        if (recursionSourceText.isNotBlank()) {
            for (lorebook in lorebooksForAssistant) {
                val orderedEntries = lorebook.entries.withIndex()
                    .sortedWith(compareBy<IndexedValue<LorebookEntry>> { it.value.insertionOrder }.thenBy { it.index })
                for ((index, entry) in orderedEntries) {
                    if (entry.id in activatedEntryIds) continue
                    val reason = getLorebookEntryActivationReason(
                        entry = entry,
                        queryEmbedding = null,
                        overrideScanText = recursionSourceText,
                        isRecursionPass = true,
                    )
                    if (reason != null) {
                        tryAddActivatedEntry(lorebook, entry, index, reason)
                    }
                }
            }
        }
        val activatedEntries = activatedEntriesWithLorebook.map { it.entry }
        
        // Build UsedLorebookEntry list for UI display
        val usedLorebookEntries = activatedEntriesWithLorebook.mapIndexed { priority, activated ->
            // Serialize cover Avatar to JSON string for UI display
            val coverJson = activated.lorebook.cover?.let { cover ->
                try {
                    json.encodeToString(me.lucid.domchat.data.model.Avatar.serializer(), cover)
                } catch (e: Exception) {
                    null
                }
            }
            me.lucid.ai.ui.UsedLorebookEntry(
                lorebookId = activated.lorebook.id.toString(),
                lorebookName = activated.lorebook.name,
                lorebookCover = coverJson,
                entryId = activated.entry.id.toString(),
                entryName = activated.entry.name,
                entryIndex = activated.entryIndex,
                priority = activatedEntriesWithLorebook.size - priority, // Higher priority for first entries
                activationReason = activated.reason,
                contextTokenCount = estimateTokens(activated.entry.prompt),
            )
        }

        // Group injections by position
        val beforeSystemSkills = enabledSkills.filter { it.injectionPosition == InjectionPosition.BEFORE_SYSTEM }
        val afterSystemSkills = enabledSkills.filter { it.injectionPosition == InjectionPosition.AFTER_SYSTEM }
        val topOfChatSkills = enabledSkills.filter { it.injectionPosition == InjectionPosition.TOP_OF_CHAT }
        val beforeLatestSkills = enabledSkills.filter { it.injectionPosition == InjectionPosition.BEFORE_LATEST }
        val depthSkills = enabledSkills.filter { it.injectionPosition == InjectionPosition.AT_DEPTH }
        val beforeSystemEntries = activatedEntries.filter { it.injectionPosition == InjectionPosition.BEFORE_SYSTEM }
        val afterSystemEntries = activatedEntries.filter { it.injectionPosition == InjectionPosition.AFTER_SYSTEM }
        val topOfChatEntries = activatedEntries.filter { it.injectionPosition == InjectionPosition.TOP_OF_CHAT }
        val beforeLatestEntries = activatedEntries.filter { it.injectionPosition == InjectionPosition.BEFORE_LATEST }
        val depthEntries = activatedEntries.filter { it.injectionPosition == InjectionPosition.AT_DEPTH }

        // 1. Base System Prompt (BEFORE_SYSTEM skills/entries + System + Learning + AFTER_SYSTEM skills/entries + Tools)
        val baseSystemPromptBuilder = StringBuilder()

        fun appendSkillPrompt(skill: me.lucid.domchat.data.model.Skill) {
            if (skill.name.isNotBlank()) {
                baseSystemPromptBuilder.append("[Skill: ${skill.name}]")
                baseSystemPromptBuilder.appendLine()
            }
            baseSystemPromptBuilder.append(skill.instructions)
            val skillsRoot = File(context.filesDir, "skills")
            val resources = File(skillsRoot, skill.workspaceDirectory().removePrefix("/skills/"))
                .takeIf { it.isDirectory }
                ?.walkTopDown()
                ?.filter { it.isFile && it.name != "SKILL.md" }
                ?.map { it.relativeTo(skillsRoot).invariantSeparatorsPath }
                ?.take(64)
                ?.toList()
                .orEmpty()
            if (resources.isNotEmpty()) {
                baseSystemPromptBuilder.appendLine()
                baseSystemPromptBuilder.appendLine("Skill package: ${skill.workspaceDirectory()}")
                baseSystemPromptBuilder.appendLine("Bundled resources (load only when needed):")
                resources.forEach { baseSystemPromptBuilder.appendLine("- /skills/$it") }
            }
        }
        
        val activePersona = settings.displaySetting.getActivePersona()
        val userName = activePersona.name.ifBlank { "User" }
        val charName = assistant.name.ifBlank { "Character" }
        val effectiveModelName = model.displayName.ifBlank { model.modelId }

        // BEFORE_SYSTEM injections
        beforeSystemSkills.forEach { skill ->
            appendSkillPrompt(skill)
            baseSystemPromptBuilder.appendLine()
        }
        beforeSystemEntries.forEach { entry ->
            val evaluated = RoleplayPromptAssembler.evaluateMacros(
                text = entry.prompt,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.append(evaluated)
            baseSystemPromptBuilder.appendLine()
        }
        
        // Evaluated System Prompt with SillyTavern Macros ({{char}}, {{user}}, {{time}}, {{date}}, etc.)
        if (assistant.systemPrompt.isNotBlank()) {
            val evaluated = RoleplayPromptAssembler.evaluateMacros(
                text = assistant.systemPrompt,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.append(evaluated)
        }

        // Evaluated Scenario injection (scene setup and world situation)
        if (!assistant.scenario.isNullOrBlank()) {
            val evaluatedScenario = RoleplayPromptAssembler.evaluateMacros(
                text = assistant.scenario,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.appendLine("<Scenario>")
            baseSystemPromptBuilder.appendLine(evaluatedScenario)
            baseSystemPromptBuilder.appendLine("</Scenario>")
        }

        // Evaluated Example Dialogues injection
        if (!assistant.exampleDialogue.isNullOrBlank()) {
            val evaluatedExamples = RoleplayPromptAssembler.evaluateMacros(
                text = assistant.exampleDialogue,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.appendLine("<Example_Dialogues>")
            baseSystemPromptBuilder.appendLine(evaluatedExamples)
            baseSystemPromptBuilder.appendLine("</Example_Dialogues>")
        }

        // SillyTavern User Persona lore & description injection
        if (activePersona.description.isNotBlank() || activePersona.pronouns.isNotBlank()) {
            val evaluatedPersona = RoleplayPromptAssembler.evaluateMacros(
                text = activePersona.description,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName,
                userPronouns = activePersona.pronouns
            )
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.appendLine("<UserPersona>")
            baseSystemPromptBuilder.appendLine("Name: $userName")
            if (activePersona.pronouns.isNotBlank()) {
                baseSystemPromptBuilder.appendLine("Pronouns: ${activePersona.pronouns}")
            }
            if (evaluatedPersona.isNotBlank()) {
                baseSystemPromptBuilder.appendLine(evaluatedPersona)
            }
            baseSystemPromptBuilder.appendLine("</UserPersona>")
        }

        // Prompt Presets injection (Global + Per-Chat overrides with full macro evaluation)
        val effectivePresetIds = conversationEnabledPromptPresetIds ?: settings.displaySetting.globalEnabledPromptPresetIds
        val activePresets = settings.displaySetting.promptPresets.filter {
            effectivePresetIds.contains(it.id) && it.content.isNotBlank()
        }
        val systemPresets = activePresets.filter {
            it.injectionPosition == me.lucid.domchat.data.model.PresetInjectionPosition.SYSTEM_PROMPT
        }
        systemPresets.forEach { preset ->
            val evaluated = RoleplayPromptAssembler.evaluateMacros(
                text = preset.content,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.appendLine("<!-- Prompt Preset: ${preset.name} -->")
            baseSystemPromptBuilder.append(evaluated)
            baseSystemPromptBuilder.appendLine()
        }
        
        // Learning mode (legacy - still supported)
        if (assistant.learningMode) {
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.append(settings.learningModePrompt.ifEmpty { DEFAULT_LEARNING_MODE_PROMPT })
            baseSystemPromptBuilder.appendLine()
        }
        
        // AFTER_SYSTEM injections
        afterSystemSkills.forEach { skill ->
            baseSystemPromptBuilder.appendLine()
            appendSkillPrompt(skill)
        }
        afterSystemEntries.forEach { entry ->
            val evaluated = RoleplayPromptAssembler.evaluateMacros(
                text = entry.prompt,
                charName = charName,
                userName = userName,
                modelName = effectiveModelName
            )
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.append(evaluated)
        }
        
        val toolSystemPromptText = effectiveTools.joinToString("\n") { tool -> tool.systemPrompt(model, messages) }
        if (toolSystemPromptText.isNotBlank()) {
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.append(toolSystemPromptText)
        }

        val visualToolNames = setOf("search_web", "workspace_view_image", "workspace_read_file", "look_at_screen")
        val hasVisualToolResults = messages.any { msg ->
            msg.role == MessageRole.TOOL && msg.parts.any { it is UIMessagePart.ToolResult && it.inspectedImages.isNotEmpty() }
        }
        if (model.inputModalities.contains(Modality.IMAGE) && (effectiveTools.any { it.name in visualToolNames } || hasVisualToolResults)) {
            baseSystemPromptBuilder.appendLine()
            baseSystemPromptBuilder.append(
                """
                ## Tool Visual Inspection & User Privacy Guidelines
                - Tool-inspected images (from web search, workspace files, screenshots, etc.) are private behind-the-scenes visual inspection data delivered for your eyes only. The user CANNOT see them.
                - The user DID NOT upload, provide, or see these tool images. Do NOT refer to them as "the images you sent", "the images you uploaded", or "the images you provided".
                - If the user asks for images, or if an image from search or workspace is useful or relevant to show, you MUST explicitly output the markdown image link `![title](url)` in your final response to the user. Otherwise, the user will see nothing.
                """.trimIndent()
            )
        }
        val toolDefinitionText = effectiveTools.joinToString("\n") { tool ->
            ContextTokenEstimator.toolDefinitionText(tool)
        }
        val toolDefinitionTokens = effectiveTools
            .sumOf { tool -> ContextTokenEstimator.toolDefinitionTokens(tool, model).toLong() }
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        val baseSystemPrompt = baseSystemPromptBuilder.toString()
        currentTokens = (currentTokens.toLong() + estimateTokens(baseSystemPrompt) + toolDefinitionTokens)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()

        // 2. Prepare Candidates. Smart mode is authoritative: an existing summary replaces the
        // turns it covers, and manual history/search/media limits no longer constrain allocation.
        val historyLimitedMessages = effectiveHistoryForContext(
            messages = messages,
            smartManagement = smartEnabled,
            summaryUpToIndex = contextSummaryUpToIndex.takeIf {
                !contextSummary.isNullOrBlank()
            } ?: -1,
            truncateIndex = truncateIndex,
            manualHistoryLimit = assistant.maxHistoryMessages,
        )
        
        val historyWithPreservedOcr = if (smartEnabled) {
            preserveOcrForImagesBeyondSmartLimit(
                messages = historyLimitedMessages,
                model = model,
                inputBudgetTokens = (maxTokens - currentTokens).coerceAtLeast(1),
            )
        } else {
            historyLimitedMessages
        }

        // Prune search results if configured
        val searchPrunedMessages = if (smartEnabled) {
            smartPrepareHistory(
                messages = historyWithPreservedOcr,
                model = model,
                availableBudgetTokens = (maxTokens - currentTokens).coerceAtLeast(1),
            )
        } else assistant.maxSearchResultsRetained?.let { maxSearches ->
            if (maxSearches > 0) {
                // Find all messages that contain search tool results
                val searchResultIndices = historyLimitedMessages.mapIndexedNotNull { index, msg ->
                    val hasSearchResult = msg.parts.any { part ->
                        part is UIMessagePart.ToolResult && part.toolName == "search_web"
                    }
                    if (hasSearchResult) index else null
                }
                
                // Keep only the last N search results
                val indicesToPrune = searchResultIndices.dropLast(maxSearches).toSet()
                
                if (indicesToPrune.isNotEmpty()) {
                    historyLimitedMessages.mapIndexed { index, msg ->
                        if (index in indicesToPrune) {
                            // Replace search result content with a minimal placeholder and clear any active inspectedImages
                            msg.copy(parts = msg.parts.map { part ->
                                if (part is UIMessagePart.ToolResult && part.toolName == "search_web") {
                                    part.copy(
                                        content = kotlinx.serialization.json.buildJsonObject {
                                            put("note", kotlinx.serialization.json.JsonPrimitive("Earlier search results pruned to save context"))
                                        },
                                        inspectedImages = part.inspectedImages.map { it.copy(url = "") },
                                    )
                                } else part
                            })
                        } else msg
                    }
                } else historyLimitedMessages
            } else historyLimitedMessages
        } ?: historyLimitedMessages
        val imageArchivedMessages = if (smartEnabled) {
            searchPrunedMessages
        } else {
            archiveOldImageMessages(
                messages = searchPrunedMessages,
                assistant = assistant,
            ).limitImagesForModel(model)
        }
        
        // Chat History (reverse order to prioritize recent)
        val chatHistoryCandidates = imageArchivedMessages.reversed()
        
        // Memories (Prepare effective memories including recent chats if enabled)
        val effectiveMemoriesCandidates = if (assistant.enableMemory) {
            val recentChatMemories = if (assistant.enableRecentChatsReference && messages.size <= 2) {
                val recentConversations = conversationRepo.getRecentConversations(
                    assistantId = assistant.id,
                    // The active conversation is normally the newest result, so fetch one
                    // extra before excluding it to retain up to three prior conversations.
                    limit = 4,
                ).filter { conversation ->
                    conversation.id != activeConversationId &&
                        conversation.title.isNotBlank() &&
                        runtimeInfo.isToday(conversation.updateAt)
                }.take(3)
                recentConversations.map { conversation ->
                    AssistantMemory(
                        id = -1,
                        content = "Participated in conversation: ${conversation.title}",
                        type = 1,
                        timestamp = conversation.updateAt.toEpochMilli()
                    )
                }
            } else {
                emptyList()
            }
            (memories + recentChatMemories).distinctBy { it.content } // Avoid duplicates
        } else {
            emptyList()
        }

        // 3. Allocation Logic
        val selectedMessages = mutableListOf<UIMessage>()
        val selectedMemories = mutableListOf<AssistantMemory>()
        var selectedMemoryPromptText = ""
        
        val remainingTokens = maxTokens - currentTokens
        if (remainingTokens <= 0) {
            // Edge case: System prompt too large. Just return minimums.
            Log.w(TAG, "buildMessages: System prompt exceeds max tokens!")
        }

        if (smartEnabled) {
            // Start with all summarized/recent history; the final manager compacts low-value
            // payloads and removes complete old turn groups only when the real budget requires it.
            selectedMessages.addAll(imageArchivedMessages)
            if (assistant.enableMemory) {
                val memorySelection = selectSmartMemoryContext(
                    candidates = effectiveMemoriesCandidates,
                    model = model,
                    inputBudgetTokens = maxTokens,
                    requiredContextTokens = currentTokens,
                    historyMessages = imageArchivedMessages,
                    contextPriority = assistant.contextPriority,
                    episodeGroup = runtimeInfo::episodicMemoryGroup,
                )
                selectedMemories.addAll(memorySelection.memories)
                selectedMemoryPromptText = memorySelection.promptText
            }
        } else {
        // Minimums
        val minChatHistory = 2.coerceAtMost(chatHistoryCandidates.size)
        val minMemories = if (assistant.enableMemory) 2.coerceAtMost(effectiveMemoriesCandidates.size) else 0

        // Add minimums first
        var usedTokens = 0
        
        // Add min chat history
        chatHistoryCandidates.take(minChatHistory).forEach {
            selectedMessages.add(it)
            usedTokens += estimateTokens(it)
        }
        
        // Add min memories
        effectiveMemoriesCandidates.take(minMemories).forEach {
            selectedMemories.add(it)
            usedTokens += estimateTokens(it.content)
        }

        // Distribute remaining tokens
        var availableTokens = remainingTokens - usedTokens
        if (availableTokens > 0) {
            val remainingChatHistory = chatHistoryCandidates.drop(minChatHistory)
            val remainingMemories = effectiveMemoriesCandidates.drop(minMemories)
            
            when (assistant.contextPriority) {
                me.lucid.domchat.data.model.ContextPriority.CHAT_HISTORY -> {
                    // Prioritize Chat History
                    for (msg in remainingChatHistory) {
                        val cost = estimateTokens(msg)
                        if (availableTokens >= cost) {
                            selectedMessages.add(msg)
                            availableTokens -= cost
                        } else break
                    }
                    for (mem in remainingMemories) {
                        val cost = estimateTokens(mem.content)
                        if (availableTokens >= cost) {
                            selectedMemories.add(mem)
                            availableTokens -= cost
                        }
                    }
                }
                me.lucid.domchat.data.model.ContextPriority.MEMORIES -> {
                    // Prioritize Memories
                    for (mem in remainingMemories) {
                        val cost = estimateTokens(mem.content)
                        if (availableTokens >= cost) {
                            selectedMemories.add(mem)
                            availableTokens -= cost
                        }
                    }
                    for (msg in remainingChatHistory) {
                        val cost = estimateTokens(msg)
                        if (availableTokens >= cost) {
                            selectedMessages.add(msg)
                            availableTokens -= cost
                        } else break
                    }
                }
                me.lucid.domchat.data.model.ContextPriority.BALANCED -> {
                    // Balanced (e.g. 50/50 split of remaining, or round-robin)
                    // Simple round-robin approach
                    var msgIndex = 0
                    var memIndex = 0
                    var addedSomething = true
                    while (addedSomething && availableTokens > 0) {
                        addedSomething = false
                        // Try add message
                        if (msgIndex < remainingChatHistory.size) {
                            val msg = remainingChatHistory[msgIndex]
                            val cost = estimateTokens(msg)
                            if (availableTokens >= cost) {
                                selectedMessages.add(msg)
                                availableTokens -= cost
                                msgIndex++
                                addedSomething = true
                            }
                        }
                        // Try add memory
                        if (memIndex < remainingMemories.size) {
                            val mem = remainingMemories[memIndex]
                            val cost = estimateTokens(mem.content)
                            if (availableTokens >= cost) {
                                selectedMemories.add(mem)
                                availableTokens -= cost
                                memIndex++
                                addedSomething = true
                            }
                        }
                    }
                }
            }
        }

        if (assistant.enableMemory && selectedMemoryPromptText.isBlank()) {
            if (selectedMemories.isNotEmpty() || ModelAbility.TOOL in model.abilities) {
                selectedMemoryPromptText = renderMemoryContextPrompt(
                    model = model,
                    memories = selectedMemories,
                    episodeGroup = runtimeInfo::episodicMemoryGroup,
                )
            }
        }
        }

        // 4. Construct Final List
        // Collect all attachments from enabled skills
        val skillAttachmentParts = enabledSkills.flatMap { skill ->
            skill.attachments.map { attachment ->
                when (attachment.type) {
                    ModeAttachmentType.IMAGE -> UIMessagePart.Image(url = attachment.url)
                    ModeAttachmentType.VIDEO -> UIMessagePart.Video(url = attachment.url)
                    ModeAttachmentType.AUDIO -> UIMessagePart.Audio(url = attachment.url)
                    ModeAttachmentType.DOCUMENT -> UIMessagePart.Document(
                        url = attachment.url,
                        fileName = attachment.fileName,
                        mime = attachment.mime
                    )
                }
            }
        }
        
        // Collect attachments from activated lorebook entries
        val lorebookAttachmentParts = activatedEntries.flatMap { entry ->
            entry.attachments.map { attachment ->
                when (attachment.type) {
                    ModeAttachmentType.IMAGE -> UIMessagePart.Image(url = attachment.url)
                    ModeAttachmentType.VIDEO -> UIMessagePart.Video(url = attachment.url)
                    ModeAttachmentType.AUDIO -> UIMessagePart.Audio(url = attachment.url)
                    ModeAttachmentType.DOCUMENT -> UIMessagePart.Document(
                        url = attachment.url,
                        fileName = attachment.fileName,
                        mime = attachment.mime
                    )
                }
            }
        }
        
        // Combine all context attachments
        val allContextAttachments = skillAttachmentParts + lorebookAttachmentParts
        
        val baseOrderedMessages = if (smartEnabled) {
            // Smart preparation creates message copies (OCR/media/tool compaction), so looking
            // them up in the original list can return -1 and reverse history. They are already
            // chronological here.
            selectedMessages.toList()
        } else {
            selectedMessages.sortedBy { messages.indexOf(it) }
        }
        val activePromptRegexRules = settings.displaySetting
            .getActiveRegexRules(conversationActiveChatPresetId)
            .filter { it.enabled && it.promptOnly }
        val orderedSelectedMessages = if (activePromptRegexRules.isEmpty()) {
            baseOrderedMessages
        } else {
            val totalMsgs = baseOrderedMessages.size
            baseOrderedMessages.mapIndexed { idx, msg ->
                val targetPlacement = when (msg.role) {
                    MessageRole.USER -> me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_USER_INPUT
                    MessageRole.ASSISTANT -> me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_AI_OUTPUT
                    else -> null
                }
                if (targetPlacement == null) {
                    msg
                } else {
                    val depth = (totalMsgs - 1 - idx).coerceAtLeast(0)
                    msg.copy(
                        parts = msg.parts.map { part ->
                            if (part is UIMessagePart.Text) {
                                part.copy(
                                    text = me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                                        text = part.text,
                                        rules = activePromptRegexRules,
                                        targetPlacement = targetPlacement,
                                        stage = me.lucid.domchat.utils.RegexApplyStage.PROMPT,
                                        depth = depth,
                                        charName = charName,
                                        userName = userName,
                                    )
                                )
                            } else {
                                part
                            }
                        }
                    )
                }
            }
        }
        val timeAwarenessPrompt = buildTimeAwarenessBlock(
            enabled = assistant.enableTimeAwareness,
            fullMessages = messages,
            retainedMessages = orderedSelectedMessages
        )
        val activeChatPreset = settings.displaySetting.getActiveChatPreset(conversationActiveChatPresetId)
        if (activeChatPreset != null) {
            RoleplayPromptAssembler.seedGlobalVariablesFromPreset(activeChatPreset)
        }
        val rawBuiltMessages = if (activeChatPreset != null) {
            val worldInfoBeforeText = beforeSystemEntries.joinToString("\n\n") { entry ->
                RoleplayPromptAssembler.evaluateMacros(
                    text = entry.prompt,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            }.let { wiText ->
                me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                    text = wiText,
                    rules = activePromptRegexRules,
                    targetPlacement = me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_WORLD_INFO,
                    stage = me.lucid.domchat.utils.RegexApplyStage.PROMPT,
                    charName = charName,
                    userName = userName,
                )
            }
            val worldInfoAfterText = afterSystemEntries.joinToString("\n\n") { entry ->
                RoleplayPromptAssembler.evaluateMacros(
                    text = entry.prompt,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            }.let { wiText ->
                me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                    text = wiText,
                    rules = activePromptRegexRules,
                    targetPlacement = me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_WORLD_INFO,
                    stage = me.lucid.domchat.utils.RegexApplyStage.PROMPT,
                    charName = charName,
                    userName = userName,
                )
            }
            val evaluatedCharDesc = if (assistant.systemPrompt.isNotBlank()) {
                RoleplayPromptAssembler.evaluateMacros(
                    text = assistant.systemPrompt,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            } else ""
            val assistantScenario = assistant.scenario
            val evaluatedScenarioText = if (!assistantScenario.isNullOrBlank()) {
                RoleplayPromptAssembler.evaluateMacros(
                    text = assistantScenario,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            } else ""
            val assistantExamples = assistant.exampleDialogue
            val evaluatedExamplesText = if (!assistantExamples.isNullOrBlank()) {
                RoleplayPromptAssembler.evaluateMacros(
                    text = assistantExamples,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            } else ""
            val evaluatedPersonaDesc = if (activePersona.description.isNotBlank()) {
                RoleplayPromptAssembler.evaluateMacros(
                    text = activePersona.description,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName,
                    userPronouns = activePersona.pronouns,
                )
            } else ""
            val personaBlockText = if (evaluatedPersonaDesc.isNotBlank() || activePersona.pronouns.isNotBlank()) {
                buildString {
                    appendLine("<UserPersona>")
                    appendLine("Name: $userName")
                    if (activePersona.pronouns.isNotBlank()) {
                        appendLine("Pronouns: ${activePersona.pronouns}")
                    }
                    if (evaluatedPersonaDesc.isNotBlank()) {
                        appendLine(evaluatedPersonaDesc)
                    }
                    append("</UserPersona>")
                }
            } else ""
            val preambleText = buildString {
                beforeSystemSkills.forEach { skill ->
                    appendLine("[Skill: ${skill.name}]")
                    appendLine(skill.instructions)
                    appendLine()
                }
            }.trim()
            val postambleText = buildString {
                if (assistant.learningMode) {
                    appendLine(settings.learningModePrompt.ifEmpty { DEFAULT_LEARNING_MODE_PROMPT })
                    appendLine()
                }
                afterSystemSkills.forEach { skill ->
                    appendLine("[Skill: ${skill.name}]")
                    appendLine(skill.instructions)
                    appendLine()
                }
                if (toolSystemPromptText.isNotBlank()) {
                    appendLine(toolSystemPromptText)
                    appendLine()
                }
                if (model.inputModalities.contains(Modality.IMAGE) && (effectiveTools.any { it.name in visualToolNames } || hasVisualToolResults)) {
                    appendLine(
                        """
                        ## Tool Visual Inspection & User Privacy Guidelines
                        - Tool-inspected images (from web search, workspace files, screenshots, etc.) are private behind-the-scenes visual inspection data delivered for your eyes only. The user CANNOT see them.
                        - The user DID NOT upload, provide, or see these tool images. Do NOT refer to them as "the images you sent", "the images you uploaded", or "the images you provided".
                        - If the user asks for images, or if an image from search or workspace is useful or relevant to show, you MUST explicitly output the markdown image link `![title](url)` in your final response to the user. Otherwise, the user will see nothing.
                        """.trimIndent()
                    )
                }
            }.trim()

            val historyMessagesForPreset = buildList {
                fun skillMessage(skill: me.lucid.domchat.data.model.Skill): UIMessage = UIMessage.user(
                    "<system>\n[Skill: ${skill.name}]\n${skill.instructions}\nSkill directory: ${skill.workspaceDirectory()}\n</system>"
                )
                fun lorebookMessage(entry: LorebookEntry): UIMessage {
                    val evaluated = RoleplayPromptAssembler.evaluateMacros(
                        text = entry.prompt,
                        charName = charName,
                        userName = userName,
                        modelName = effectiveModelName,
                        userPronouns = activePersona.pronouns,
                    )
                    return UIMessage.user("<system>\n$evaluated\n</system>")
                }
                topOfChatSkills.forEach { add(skillMessage(it)) }
                topOfChatEntries.forEach { add(lorebookMessage(it)) }

                val dynamicContext = buildList {
                    if (!contextSummary.isNullOrBlank()) {
                        add("[Conversation Summary (Earlier context)]:\n$contextSummary")
                    }
                    if (selectedMemoryPromptText.isNotBlank()) {
                        add(selectedMemoryPromptText)
                    }
                    if (!timeAwarenessPrompt.isNullOrBlank()) {
                        add(timeAwarenessPrompt)
                    }
                }.joinToString(separator = "\n")

                if (orderedSelectedMessages.isNotEmpty()) {
                    val turnGroups = orderedSelectedMessages.toTurnGroups()
                    val latestTurnGroup = turnGroups.last()
                    val historicalTurnGroups = turnGroups.dropLast(1)
                    val depthByGroupIndex = depthSkills.groupBy { skill ->
                        (historicalTurnGroups.size - skill.depth.coerceAtLeast(0)).coerceIn(0, historicalTurnGroups.size)
                    }
                    val lorebookDepthByGroupIndex = depthEntries.groupBy { entry ->
                        (historicalTurnGroups.size - entry.depth.coerceAtLeast(0)).coerceIn(0, historicalTurnGroups.size)
                    }
                    for (groupIndex in 0..historicalTurnGroups.size) {
                        depthByGroupIndex[groupIndex].orEmpty().forEach { add(skillMessage(it)) }
                        lorebookDepthByGroupIndex[groupIndex].orEmpty().forEach { add(lorebookMessage(it)) }
                        if (groupIndex < historicalTurnGroups.size) {
                            addAll(historicalTurnGroups[groupIndex].messages)
                        }
                    }
                    beforeLatestSkills.forEach { add(skillMessage(it)) }
                    beforeLatestEntries.forEach { add(lorebookMessage(it)) }

                    val latestMessages = latestTurnGroup.messages
                    val initiatingUserIndex = latestMessages.indexOfFirst { it.role == MessageRole.USER }
                    if (initiatingUserIndex != -1) {
                        latestMessages.forEachIndexed { idx, msg ->
                            if (idx == initiatingUserIndex) {
                                var userParts = msg.parts
                                if (allContextAttachments.isNotEmpty()) {
                                    userParts = allContextAttachments + userParts
                                }
                                if (dynamicContext.isNotBlank()) {
                                    userParts = listOf(UIMessagePart.Text("<system>\n$dynamicContext\n</system>\n\n")) + userParts
                                }
                                add(msg.copy(parts = userParts))
                            } else {
                                add(msg)
                            }
                        }
                    } else {
                        if (dynamicContext.isNotBlank()) add(UIMessage.system(dynamicContext))
                        if (allContextAttachments.isNotEmpty()) {
                            add(UIMessage(role = MessageRole.USER, parts = allContextAttachments))
                        }
                        addAll(latestMessages)
                    }
                } else {
                    depthSkills.forEach { add(skillMessage(it)) }
                    depthEntries.forEach { add(lorebookMessage(it)) }
                    beforeLatestSkills.forEach { add(skillMessage(it)) }
                    beforeLatestEntries.forEach { add(lorebookMessage(it)) }
                    if (dynamicContext.isNotBlank()) add(UIMessage.system(dynamicContext))
                    if (allContextAttachments.isNotEmpty()) {
                        add(UIMessage(role = MessageRole.USER, parts = allContextAttachments))
                    }
                }
            }

            val lastMsgText = orderedSelectedMessages.lastOrNull()?.toContentText().orEmpty()
            val lastUserText = orderedSelectedMessages.lastOrNull { it.role == MessageRole.USER }?.toContentText().orEmpty()
            val lastCharText = orderedSelectedMessages.lastOrNull { it.role == MessageRole.ASSISTANT }?.toContentText().orEmpty()

            RoleplayPromptAssembler.compilePresetMessages(
                RoleplayPromptAssembler.PresetCompilationInput(
                    preset = activeChatPreset,
                    macroContext = RoleplayPromptAssembler.PresetMacroContext(
                        charName = charName,
                        userName = userName,
                        modelName = effectiveModelName,
                        lastMessage = lastMsgText,
                        lastUserMessage = lastUserText,
                        lastCharMessage = lastCharText,
                        userPronouns = activePersona.pronouns,
                        personaDescription = evaluatedPersonaDesc,
                        charDescription = evaluatedCharDesc,
                        charPersonality = evaluatedCharDesc,
                        scenario = evaluatedScenarioText,
                    ),
                    worldInfoBefore = worldInfoBeforeText,
                    worldInfoAfter = worldInfoAfterText,
                    personaBlock = personaBlockText,
                    charDescriptionBlock = evaluatedCharDesc,
                    charPersonalityBlock = "",
                    scenarioBlock = evaluatedScenarioText,
                    exampleDialogueBlock = evaluatedExamplesText,
                    extraSystemPreamble = preambleText,
                    extraSystemPostamble = postambleText,
                    historyMessages = historyMessagesForPreset,
                )
            ).limitImagesForModel(model)
        } else buildList {
            if (baseSystemPrompt.isNotBlank()) {
                add(UIMessage.system(baseSystemPrompt))
            }

            fun skillMessage(skill: me.lucid.domchat.data.model.Skill): UIMessage = UIMessage.user(
                "<system>\n[Skill: ${skill.name}]\n${skill.instructions}\nSkill directory: ${skill.workspaceDirectory()}\n</system>"
            )
            fun lorebookMessage(entry: LorebookEntry): UIMessage {
                val evaluated = RoleplayPromptAssembler.evaluateMacros(
                    text = entry.prompt,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName
                )
                return UIMessage.user("<system>\n$evaluated\n</system>")
            }
            fun presetMessage(preset: me.lucid.domchat.data.model.PromptPreset): UIMessage {
                val evaluated = RoleplayPromptAssembler.evaluateMacros(
                    text = preset.content,
                    charName = charName,
                    userName = userName,
                    modelName = effectiveModelName
                )
                return UIMessage.system(evaluated)
            }
            val depthPresets = activePresets.filter {
                it.injectionPosition == me.lucid.domchat.data.model.PresetInjectionPosition.AT_DEPTH
            }
            val beforeLatestPresets = activePresets.filter {
                it.injectionPosition == me.lucid.domchat.data.model.PresetInjectionPosition.BEFORE_LAST_USER
            }
            val postHistoryPresets = activePresets.filter {
                it.injectionPosition == me.lucid.domchat.data.model.PresetInjectionPosition.POST_HISTORY_INSTRUCTIONS
            }

            // These positions intentionally become in-context messages rather than
            // system-prompt text. That makes TOP_OF_CHAT, BEFORE_LATEST and AT_DEPTH
            // materially distinct and preserves their documented ordering.
            topOfChatSkills.forEach { add(skillMessage(it)) }
            topOfChatEntries.forEach { add(lorebookMessage(it)) }
            
            val dynamicContext = buildList {
                if (!contextSummary.isNullOrBlank()) {
                    add("[Conversation Summary (Earlier context)]:\n$contextSummary")
                }
                if (selectedMemoryPromptText.isNotBlank()) {
                    add(selectedMemoryPromptText)
                }
                if (!timeAwarenessPrompt.isNullOrBlank()) {
                    add(timeAwarenessPrompt)
                }
            }.joinToString(separator = "\n")

            if (orderedSelectedMessages.isNotEmpty()) {
                val turnGroups = orderedSelectedMessages.toTurnGroups()
                val latestTurnGroup = turnGroups.last()
                val historicalTurnGroups = turnGroups.dropLast(1)

                // Depth injections are aligned to atomic TurnGroup boundaries to prevent interleaving inside tool exchanges
                val depthByGroupIndex = depthSkills.groupBy { skill ->
                    (historicalTurnGroups.size - skill.depth.coerceAtLeast(0)).coerceIn(0, historicalTurnGroups.size)
                }
                val lorebookDepthByGroupIndex = depthEntries.groupBy { entry ->
                    (historicalTurnGroups.size - entry.depth.coerceAtLeast(0)).coerceIn(0, historicalTurnGroups.size)
                }
                val presetDepthByGroupIndex = depthPresets.groupBy { preset ->
                    (historicalTurnGroups.size - preset.depth.coerceAtLeast(0)).coerceIn(0, historicalTurnGroups.size)
                }

                for (groupIndex in 0..historicalTurnGroups.size) {
                    depthByGroupIndex[groupIndex].orEmpty().forEach { add(skillMessage(it)) }
                    lorebookDepthByGroupIndex[groupIndex].orEmpty().forEach { add(lorebookMessage(it)) }
                    presetDepthByGroupIndex[groupIndex].orEmpty().forEach { add(presetMessage(it)) }
                    if (groupIndex < historicalTurnGroups.size) {
                        addAll(historicalTurnGroups[groupIndex].messages)
                    }
                }

                // Injections BEFORE the latest turn sit strictly outside the active TurnGroup
                beforeLatestSkills.forEach { add(skillMessage(it)) }
                beforeLatestEntries.forEach { add(lorebookMessage(it)) }
                beforeLatestPresets.forEach { add(presetMessage(it)) }

                // Attach dynamic context (summary, memories, time) strictly to the initiating USER message.
                // In multi-step tool turns, attaching text to TOOL messages triggers Gemini 400 INVALID_ARGUMENT
                // and causes OpenAI/Claude to drop/blackout memory and summary context.
                val latestMessages = latestTurnGroup.messages
                val initiatingUserIndex = latestMessages.indexOfFirst { it.role == MessageRole.USER }

                if (initiatingUserIndex != -1) {
                    latestMessages.forEachIndexed { idx, msg ->
                        if (idx == initiatingUserIndex) {
                            var userParts = msg.parts
                            if (allContextAttachments.isNotEmpty()) {
                                userParts = allContextAttachments + userParts
                            }
                            if (dynamicContext.isNotBlank()) {
                                userParts = listOf(UIMessagePart.Text("<system>\n$dynamicContext\n</system>\n\n")) + userParts
                            }
                            add(msg.copy(parts = userParts))
                        } else {
                            add(msg)
                        }
                    }

                    // Post-history instructions: injected at the bottom of context, right before the assistant response
                    postHistoryPresets.forEach { add(presetMessage(it)) }
                } else {
                    // If the active turn has no USER message (e.g. initial assistant greeting),
                    // prepend dynamic context as system/user before the turn messages.
                    if (dynamicContext.isNotBlank()) {
                        add(UIMessage.system(dynamicContext))
                    }
                    if (allContextAttachments.isNotEmpty()) {
                        add(UIMessage(role = MessageRole.USER, parts = allContextAttachments))
                    }
                    addAll(latestMessages)
                }
            } else {
                depthSkills.forEach { add(skillMessage(it)) }
                depthEntries.forEach { add(lorebookMessage(it)) }
                depthPresets.forEach { add(presetMessage(it)) }
                beforeLatestSkills.forEach { add(skillMessage(it)) }
                beforeLatestEntries.forEach { add(lorebookMessage(it)) }
                beforeLatestPresets.forEach { add(presetMessage(it)) }
                if (dynamicContext.isNotBlank()) {
                    add(UIMessage.system(dynamicContext))
                }
                
                if (allContextAttachments.isNotEmpty()) {
                    add(UIMessage(
                        role = me.lucid.ai.core.MessageRole.USER,
                        parts = allContextAttachments
                    ))
                }

                // Post-history instructions: injected at the bottom of context, right before the assistant response
                postHistoryPresets.forEach { add(presetMessage(it)) }
            }
        }.limitImagesForModel(model)
        val smartMessageBudget = if (smartEnabled) {
            (maxTokens - toolDefinitionTokens).coerceAtLeast(1)
        } else {
            null
        }
        val builtMessages = if (smartMessageBudget != null) {
            smartFitContext(
                messages = rawBuiltMessages,
                model = model,
                messageBudgetTokens = smartMessageBudget,
            )
        } else {
            rawBuiltMessages
        }
        // Build UsedMemory list for UI display
        val usedMemories = selectedMemories.mapIndexed { index, memory ->
            val reason = when {
                memory.id == -1 -> "Recent episode boost"  // Recent chat reference
                assistant.useRagMemoryRetrieval -> "Contextually relevant"  // RAG mode
                else -> "Always included"  // Basic mode
            }
            me.lucid.ai.ui.UsedMemory(
                memoryId = memory.id,
                memoryContent = memory.content.take(50) + if (memory.content.length > 50) "..." else "",
                memoryType = memory.type,
                priority = selectedMemories.size - index,  // Higher priority for earlier memories
                activationReason = reason,
                contextTokenCount = estimateTokens(memory.content),
            )
        }
        
        return BuildMessagesResult(
            messages = builtMessages,
            activatedLorebookEntries = usedLorebookEntries,
            usedModes = usedModes,
            usedMemories = usedMemories,
            effectiveTools = effectiveTools,
            messageBudgetTokens = smartMessageBudget,
            effectiveInputBudgetTokens = maxTokens.takeIf { smartEnabled },
            contextUsage = model.contextCapacityTokens?.let {
                val skillText = buildString {
                    enabledSkills.forEach { skill ->
                        appendLine(skill.name)
                        appendLine(skill.instructions)
                    }
                }
                val lorebookText = activatedEntries.joinToString("\n") { entry -> entry.prompt }
                val systemPromptText = ContextBudgetCalculator.buildAccountingSystemPromptText(
                    assistant = assistant,
                    settings = settings,
                    model = model,
                    enabledPromptPresetIds = conversationEnabledPromptPresetIds,
                    activeChatPresetId = conversationActiveChatPresetId,
                    includeChatPresetBlocks = false,
                    includeAuthorsNote = false,
                )
                ContextTokenEstimator.breakdown(
                    messages = builtMessages,
                    model = model,
                    systemPromptText = systemPromptText,
                    summaryText = contextSummary.orEmpty(),
                    memoryText = selectedMemoryPromptText,
                    skillText = skillText,
                    lorebookText = lorebookText,
                    toolDefinitionText = toolDefinitionText,
                    toolDefinitionTokensOverride = toolDefinitionTokens,
                    embeddedToolText = toolSystemPromptText,
                    namedContextEmbeddedInMessages = true,
                    usableInputTokens = if (smartEnabled) maxTokens else null,
                    sourceKey = contextUsageSourceKey,
                )
            },
        )
    }

    private suspend fun archiveOldImageMessages(
        messages: List<UIMessage>,
        assistant: Assistant,
    ): List<UIMessage> {
        val threshold = assistant.archiveImagesAfterMessageAge?.takeIf { it > 0 } ?: return messages
        val archiveBeforeIndex = (messages.size - threshold).coerceAtLeast(0)
        if (archiveBeforeIndex <= 0) {
            return messages
        }

        return messages.mapIndexed { index, message ->
            if (index >= archiveBeforeIndex) {
                return@mapIndexed message
            }

            var changed = false
            val updatedParts = buildList {
                message.parts.forEach { part ->
                    when {
                        part is UIMessagePart.Image -> {
                            val ocrText = chatAttachmentRepository.resolveAttachmentOcrText(
                                part = part,
                                ensureAvailable = true,
                            )
                            if (!ocrText.isNullOrBlank()) {
                                changed = true
                                add(
                                    UIMessagePart.Text(
                                        """
                                        [Archived image OCR]
                                        $ocrText
                                        """.trimIndent()
                                    )
                                )
                            } else {
                                changed = true
                                add(UIMessagePart.Text("[Archived image omitted due to message age limit]"))
                            }
                        }
                        part is UIMessagePart.ToolResult && part.inspectedImages.any { it.url.isNotBlank() } -> {
                            changed = true
                            add(part.copy(inspectedImages = part.inspectedImages.map { it.copy(url = "") }))
                        }
                        else -> add(part)
                    }
                }
            }

            if (changed) {
                message.copy(parts = updatedParts)
            } else {
                message
            }
        }
    }

    private suspend fun preserveOcrForImagesBeyondSmartLimit(
        messages: List<UIMessage>,
        model: Model,
        inputBudgetTokens: Int,
    ): List<UIMessage> {
        val imageLimit = adaptiveImageLimit(model, inputBudgetTokens)
        var retainedImages = 0
        return messages.asReversed().map { message ->
            val reversedParts = message.parts.asReversed().map { part ->
                when (part) {
                    is UIMessagePart.ToolResult -> {
                        if (part.inspectedImages.any { it.url.isNotBlank() }) {
                            val updatedImages = part.inspectedImages.asReversed().map { img ->
                                if (img.url.isNotBlank()) {
                                    if (retainedImages < imageLimit) {
                                        retainedImages++
                                        img
                                    } else {
                                        img.copy(url = "")
                                    }
                                } else img
                            }.asReversed()
                            part.copy(inspectedImages = updatedImages)
                        } else part
                    }
                    is UIMessagePart.Image -> {
                        if (retainedImages < imageLimit) {
                            retainedImages++
                            part
                        } else {
                            val ocrText = chatAttachmentRepository.resolveAttachmentOcrText(
                                part = part,
                                ensureAvailable = true,
                            )
                            if (ocrText.isNullOrBlank()) {
                                part
                            } else {
                                UIMessagePart.Text("[Earlier image OCR]\n$ocrText")
                            }
                        }
                    }
                    else -> part
                }
            }.asReversed()
            message.copy(parts = reversedParts)
        }.asReversed()
    }

    private suspend fun generateInternal(
        assistant: Assistant,
        settings: Settings,
        messages: List<UIMessage>,
        onUpdateMessages: suspend (List<UIMessage>) -> Unit,
        transformers: List<MessageTransformer>,
        model: Model,
        providerImpl: Provider<ProviderSetting>,
        provider: ProviderSetting,
        tools: List<Tool>,
        memories: List<AssistantMemory>,
        truncateIndex: Int,
        stream: Boolean,
        conversationEnabledModeIds: Set<Uuid> = emptySet(),
        turnScopedEnabledModeIds: Set<Uuid> = emptySet(),
        conversationEnabledLorebookIds: Set<Uuid>? = null,
        conversationEnabledPromptPresetIds: Set<String>? = null,
        conversationActiveChatPresetId: String? = null,
        activeConversationId: Uuid? = null,
        contextSummary: String? = null,
        contextSummaryUpToIndex: Int = -1,
        onContextUsage: suspend (ContextUsageBreakdown) -> Unit = {},
        contextUsageSourceKey: Int? = null,
        contextBudgetScale: Double = 1.0,
    ) {
        val buildResult = buildMessages(
            assistant = assistant,
            settings = settings,
            messages = messages,
            model = model,
            tools = tools,
            memories = memories,
            truncateIndex = truncateIndex,
            conversationEnabledModeIds = conversationEnabledModeIds,
            turnScopedEnabledModeIds = turnScopedEnabledModeIds,
            conversationEnabledLorebookIds = conversationEnabledLorebookIds,
            conversationEnabledPromptPresetIds = conversationEnabledPromptPresetIds,
            conversationActiveChatPresetId = conversationActiveChatPresetId,
            activeConversationId = activeConversationId,
            contextSummary = contextSummary,
            contextSummaryUpToIndex = contextSummaryUpToIndex,
            contextUsageSourceKey = contextUsageSourceKey,
            contextBudgetScale = contextBudgetScale,
        )
        var uiMessages = messages
        val transformedInput = buildResult.messages.transformInput(
            transformers = transformers,
            context = context,
            model = model,
            assistant = assistant,
            onProgressAnnotationsChanged = { annotations ->
                val updatedMessages = uiMessages.upsertOcrPlaceholder(annotations)
                if (updatedMessages != uiMessages) {
                    uiMessages = updatedMessages
                    onUpdateMessages(uiMessages)
                }
            },
        )
        val transformedMessages = transformedInput.messages.limitImagesForModel(model)
        var internalMessages = buildResult.messageBudgetTokens?.let { budget ->
            smartFitContext(
                messages = transformedMessages,
                model = model,
                messageBudgetTokens = budget,
            )
        } ?: transformedMessages
        var transformedUsage = buildResult.contextUsage?.let { usage ->
            val before = ContextTokenEstimator.messagesTokens(buildResult.messages, model)
            val after = ContextTokenEstimator.messagesTokens(internalMessages, model)
            val delta = after - before
            usage.copy(
                conversationTokens = (usage.conversationTokens + delta).coerceAtLeast(0),
                usedTokens = (usage.usedTokens + delta).coerceAtLeast(0),
                imageCount = internalMessages.sumOf { message ->
                    message.parts.count { it is UIMessagePart.Image }
                },
            )
        }
        transformedUsage?.let { onContextUsage(it) }
        val usedLorebookEntries = buildResult.activatedLorebookEntries
        val usedModes = buildResult.usedModes
        val usedMemories = buildResult.usedMemories
        val hasContextSources = usedLorebookEntries.isNotEmpty() || usedModes.isNotEmpty() || usedMemories.isNotEmpty()

        var messages: List<UIMessage> = uiMessages
        if (transformedInput.annotations.isNotEmpty()) {
            val updatedMessages = messages.upsertOcrPlaceholder(transformedInput.annotations)
            if (updatedMessages != messages) {
                messages = updatedMessages
                onUpdateMessages(messages)
            }
        } else {
            val updatedMessages = messages.dropTrailingOcrPlaceholder()
            if (updatedMessages != messages) {
                messages = updatedMessages
                onUpdateMessages(messages)
            }
        }
        
        if (assistant.authorsNote?.isNotBlank() == true) {
            val noteModelName = model.displayName.ifBlank { model.modelId }
            val evaluatedNote = RoleplayPromptAssembler.evaluateMacros(
                text = assistant.authorsNote!!,
                charName = assistant.name.ifBlank { "Character" },
                userName = settings.displaySetting.getActivePersona().name.ifBlank { "User" },
                modelName = noteModelName
            )
            internalMessages = RoleplayPromptAssembler.injectAuthorsNote(
                messages = internalMessages,
                authorsNote = evaluatedNote,
                depth = assistant.authorsNoteDepth,
                role = if (noteModelName.contains("claude", ignoreCase = true) || noteModelName.contains("gemini", ignoreCase = true)) {
                    me.lucid.ai.core.MessageRole.USER
                } else {
                    me.lucid.ai.core.MessageRole.SYSTEM
                }
            )
        }

        val activeChatPreset = settings.displaySetting.getActiveChatPreset(conversationActiveChatPresetId)
        val presetSamplers = activeChatPreset?.samplers?.takeIf { it.enabled }
        val resolvedMaxTokensBase = presetSamplers?.maxResponseTokens ?: assistant.maxTokens

        var params = TextGenerationParams(
            model = model,
            temperature = presetSamplers?.temperature ?: assistant.temperature,
            topP = presetSamplers?.topP ?: assistant.topP,
            minP = presetSamplers?.minP ?: assistant.minP,
            frequencyPenalty = presetSamplers?.frequencyPenalty ?: assistant.frequencyPenalty,
            presencePenalty = presetSamplers?.presencePenalty ?: assistant.presencePenalty,
            repetitionPenalty = presetSamplers?.repetitionPenalty ?: assistant.repetitionPenalty,
            topK = presetSamplers?.topK ?: assistant.topK,
            stopSequences = presetSamplers?.stopSequences.orEmpty(),
            maxTokens = if (buildResult.messageBudgetTokens != null) {
                smartOutputTokenBudget(model, resolvedMaxTokensBase) ?: resolvedMaxTokensBase
            } else {
                resolvedMaxTokensBase
            },
            tools = buildResult.effectiveTools,
            builtInTools = resolveActiveBuiltInTools(model, assistant),
            thinkingBudget = assistant.thinkingBudget,
            sessionId = activeConversationId?.toString(),
            customHeaders = buildList {
                addAll(assistant.customHeaders)
                addAll(model.customHeaders)
            },
            customBody = buildList {
                addAll(assistant.customBodies)
                addAll(model.customBodies)
            }.let { bodies ->
                if (buildResult.messageBudgetTokens != null) {
                    smartContextSafeCustomBodies(bodies)
                } else {
                    bodies
                }
            },
        )
        if ((model.contextCapacityTokens ?: 0) > 0) {
            val inputBudget = buildResult.effectiveInputBudgetTokens
            if (inputBudget != null || buildResult.messageBudgetTokens == null) {
                var lastCountedTokens: Int? = null
                for (attempt in 0 until 8) {
                    val countedTokens = runCatching {
                        providerImpl.countInputTokens(provider, internalMessages, params)
                    }.getOrNull()?.takeIf { it > 0 } ?: break
                    lastCountedTokens = countedTokens
                    transformedUsage?.let { estimate ->
                        val counted = ContextTokenEstimator.reconcileProviderCount(
                            breakdown = estimate,
                            promptTokens = countedTokens,
                            model = model,
                        )
                        transformedUsage = counted
                        onContextUsage(counted)
                    }
                    if (inputBudget == null || countedTokens <= inputBudget) break

                    val oldMessageTokens = ContextTokenEstimator.messagesTokens(internalMessages, model)
                    val reduction = (inputBudget.toDouble() / countedTokens * 0.94).coerceIn(0.1, 0.94)
                    val reducedBudget = (oldMessageTokens * reduction).toInt().coerceAtLeast(1)
                    val reducedMessages = smartFitContext(
                        messages = internalMessages,
                        model = model,
                        messageBudgetTokens = reducedBudget,
                    )
                    val newMessageTokens = ContextTokenEstimator.messagesTokens(reducedMessages, model)
                    if (newMessageTokens < oldMessageTokens) {
                        internalMessages = reducedMessages
                    } else if (params.tools.isNotEmpty()) {
                        val reducedTools = selectSmartTools(
                            tools = params.tools,
                            messages = internalMessages,
                            model = model,
                            inputBudgetTokens = (inputBudget * 0.55).toInt().coerceAtLeast(1),
                        ).let { selected ->
                            if (selected.size < params.tools.size) selected else params.tools.dropLast(1)
                        }
                        params = params.copy(tools = reducedTools)
                    } else if (params.builtInTools.isNotEmpty()) {
                        params = params.copy(builtInTools = emptySet())
                    } else {
                        internalMessages = listOfNotNull(
                            listOfNotNull(internalMessages.lastOrNull { it.role == MessageRole.USER })
                                .compactToTokenBudget(model, inputBudget)
                                .firstOrNull()
                        )
                    }
                    transformedUsage = transformedUsage?.let { usage ->
                        val delta = newMessageTokens - oldMessageTokens
                        usage.copy(
                            conversationTokens = (usage.conversationTokens + delta).coerceAtLeast(0),
                            usedTokens = (usage.usedTokens + delta).coerceAtLeast(0),
                            confidence = me.lucid.ai.context.ContextCountConfidence.ESTIMATED,
                        )
                    }
                }
                if (inputBudget != null && lastCountedTokens != null && lastCountedTokens > inputBudget) {
                    val finalCount = runCatching {
                        providerImpl.countInputTokens(provider, internalMessages, params)
                    }.getOrNull()?.takeIf { it > 0 }
                    if (finalCount == null || finalCount > inputBudget) {
                        throw IllegalStateException(
                            "Smart context management could not create a request within the model's context window"
                        )
                    }
                    transformedUsage?.let { estimate ->
                        val counted = ContextTokenEstimator.reconcileProviderCount(
                            breakdown = estimate,
                            promptTokens = finalCount,
                            model = model,
                        )
                        transformedUsage = counted
                        onContextUsage(counted)
                    }
                }
            }
        }
        val initialMessagesSize = messages.size
        val initialLastMessageId = messages.lastOrNull()?.id
        if (stream) {
            if (settings.developerMode) {
                aiLoggingManager.addLog(AILogging.Generation(
                    params = params,
                    messages = messages,
                    providerSetting = provider,
                    stream = true
                ))
            }
            var lastEmitTime = 0L
            providerImpl.streamText(
                providerSetting = provider,
                messages = internalMessages,
                params = params
            ).collect {
                messages = messages.handleMessageChunk(chunk = it, model = model)
                it.usage?.let { usage ->
                    transformedUsage?.let { estimate ->
                        onContextUsage(
                            ContextTokenEstimator.reconcileProviderCount(
                                breakdown = estimate,
                                promptTokens = usage.promptTokens,
                                model = model,
                                confidence = if (provider is ProviderSetting.LiteRtLocal) {
                                    me.lucid.ai.context.ContextCountConfidence.EXACT
                                } else {
                                    me.lucid.ai.context.ContextCountConfidence.PROVIDER_COUNTED
                                },
                            )
                        )
                    }
                    messages = messages.mapIndexed { index, message ->
                        if (index == messages.lastIndex) {
                            message.copy(usage = message.usage.merge(usage))
                        } else {
                            message
                        }
                    }
                }
                val now = System.currentTimeMillis()
                if (now - lastEmitTime >= 75L || it.usage != null) {
                    lastEmitTime = now
                    onUpdateMessages(messages)
                }
            }
            onUpdateMessages(messages)
            // Attach all context sources to the last assistant message after streaming completes
            if (hasContextSources) {
                messages = messages.mapIndexed { index, message ->
                    if (index == messages.lastIndex && message.role == me.lucid.ai.core.MessageRole.ASSISTANT) {
                        message.copy(
                            usedLorebookEntries = usedLorebookEntries.ifEmpty { null },
                            usedModes = usedModes.ifEmpty { null },
                            usedMemories = usedMemories.ifEmpty { null }
                        )
                    } else {
                        message
                    }
                }
                onUpdateMessages(messages)
            }
        } else {
            if (settings.developerMode) {
                aiLoggingManager.addLog(AILogging.Generation(
                    params = params,
                    messages = messages,
                    providerSetting = provider,
                    stream = false
                ))
            }
            val chunk = providerImpl.generateText(
                providerSetting = provider,
                messages = internalMessages,
                params = params,
            )
            messages = messages.handleMessageChunk(chunk = chunk, model = model)
            chunk.usage?.let { usage ->
                transformedUsage?.let { estimate ->
                    onContextUsage(
                        ContextTokenEstimator.reconcileProviderCount(
                            breakdown = estimate,
                            promptTokens = usage.promptTokens,
                            model = model,
                            confidence = if (provider is ProviderSetting.LiteRtLocal) {
                                me.lucid.ai.context.ContextCountConfidence.EXACT
                            } else {
                                me.lucid.ai.context.ContextCountConfidence.PROVIDER_COUNTED
                            },
                        )
                    )
                }
                messages = messages.mapIndexed { index, message ->
                    if (index == messages.lastIndex) {
                        message.copy(
                            usage = message.usage.merge(usage)
                        )
                    } else {
                        message
                    }
                }
            }
            // Attach all context sources to the last assistant message
            if (hasContextSources) {
                messages = messages.mapIndexed { index, message ->
                    if (index == messages.lastIndex && message.role == me.lucid.ai.core.MessageRole.ASSISTANT) {
                        message.copy(
                            usedLorebookEntries = usedLorebookEntries.ifEmpty { null },
                            usedModes = usedModes.ifEmpty { null },
                            usedMemories = usedMemories.ifEmpty { null }
                        )
                    } else {
                        message
                    }
                }
            }
            onUpdateMessages(messages)
        }
        currentCoroutineContext().ensureActive()
        val lastGeneratedMsg = messages.lastOrNull()
        val noNewAssistantReply = messages.size <= initialMessagesSize && lastGeneratedMsg?.id == initialLastMessageId
        val isEmptyAssistantReply = lastGeneratedMsg?.role != MessageRole.ASSISTANT || !lastGeneratedMsg.hasAnyNonEmptyResponsePart()
        if (noNewAssistantReply || isEmptyAssistantReply) {
            throw IllegalStateException("Model returned an empty response. Please try again.")
        }

        // Persist token usage to cumulative stats
        messages.lastOrNull()?.usage?.let { usage ->
            if (usage.promptTokens > 0 || usage.completionTokens > 0) {
                try {
                    conversationRepo.addTokenUsage(
                        inputTokens = usage.promptTokens.toLong(),
                        outputTokens = usage.completionTokens.toLong(),
                        cachedTokens = usage.cachedTokens.toLong()
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to persist token usage", e)
                }
            }
        }
    }

    private fun buildMemoryTools(
        onCreation: suspend (String) -> AssistantMemory,
        onUpdate: suspend (Int, String) -> AssistantMemory,
        onDelete: suspend (Int) -> Unit,
        onSearch: (suspend (String, Int, String?) -> JsonElement)? = null,
    ) = buildList {
        add(Tool(
            name = "create_memory",
            description = "Create a new memory record.",
            parameters = {
                InputSchema.Obj(
                    properties = buildJsonObject {
                        put("content", buildJsonObject {
                            put("type", "string")
                            put("description", "Content of the memory.")
                        })
                    },
                    required = listOf("content")
                )
            },
            execute = {
                val params = it.jsonObject
                val content =
                    params["content"]?.jsonPrimitive?.contentOrNull ?: error("content is required")
                json.encodeToJsonElement(AssistantMemory.serializer(), onCreation(content))
            }
        ))
        add(Tool(
            name = "edit_memory",
            description = "Update an existing memory record.",
            parameters = {
                InputSchema.Obj(
                    properties = buildJsonObject {
                        put("id", buildJsonObject {
                            put("type", "integer")
                            put("description", "ID of the memory to update.")
                        })
                        put("content", buildJsonObject {
                            put("type", "string")
                            put("description", "New content for the memory.")
                        })
                    },
                    required = listOf("id", "content"),
                )
            },
            execute = {
                val params = it.jsonObject
                val id = params["id"]?.jsonPrimitive?.intOrNull ?: error("id is required")
                val content =
                    params["content"]?.jsonPrimitive?.contentOrNull ?: error("content is required")
                val before = memoryRepo.getMemoryById(id)
                val updated = onUpdate(id, content)
                buildJsonObject {
                    put("id", JsonPrimitive(updated.id))
                    put("content", JsonPrimitive(updated.content))
                    put("type", JsonPrimitive(updated.type))
                    put("hasEmbedding", JsonPrimitive(updated.hasEmbedding))
                    updated.embeddingModelId?.let { put("embeddingModelId", JsonPrimitive(it)) }
                    put("timestamp", JsonPrimitive(updated.timestamp))
                    updated.significance?.let { put("significance", JsonPrimitive(it)) }
                    before?.let { previous ->
                        put("before_content", JsonPrimitive(previous.content))
                        put("before_timestamp", JsonPrimitive(previous.timestamp))
                    }
                }
            }
        ))
        add(Tool(
            name = "delete_memory",
            description = "Delete a memory record.",
            parameters = {
                InputSchema.Obj(
                    properties = buildJsonObject {
                        put("id", buildJsonObject {
                            put("type", "integer")
                            put("description", "ID of the memory to delete.")
                        })
                    },
                    required = listOf("id")
                )
            },
            execute = {
                val params = it.jsonObject
                val id = params["id"]?.jsonPrimitive?.intOrNull ?: error("id is required")
                val before = memoryRepo.getMemoryById(id)
                onDelete(id)
                buildJsonObject {
                    put("deleted", JsonPrimitive(true))
                    before?.let { memory ->
                        put("id", JsonPrimitive(memory.id))
                        put("content", JsonPrimitive(memory.content))
                        put("type", JsonPrimitive(memory.type))
                        put("hasEmbedding", JsonPrimitive(memory.hasEmbedding))
                        memory.embeddingModelId?.let { put("embeddingModelId", JsonPrimitive(it)) }
                        put("timestamp", JsonPrimitive(memory.timestamp))
                        memory.significance?.let { put("significance", JsonPrimitive(it)) }
                    }
                }
            }
        ))
        if (onSearch != null) {
            add(Tool(
                name = MEMORY_SEARCH_TOOL_NAME,
                description = "Search this character's core memories and actually used past chat messages for a remembered topic, scene, person, feeling, or detail. The memory subagent expands the query internally and searches multiple variants.",
                parameters = {
                    InputSchema.Obj(
                        properties = buildJsonObject {
                            put("query", buildJsonObject {
                                put("type", "string")
                                put("description", "The remembered topic, keyword, person, preference, event, or question to search for.")
                            })
                            put("limit", buildJsonObject {
                                put("type", "integer")
                                put("description", "Maximum number of memory results to return. Defaults to 5.")
                            })
                            put("time_range", buildJsonObject {
                                put("type", "string")
                                put("description", "Optional rough time span to filter recall, such as last week, this month, last month, 4 months ago, or yesterday.")
                            })
                        },
                        required = listOf("query")
                    )
                },
                systemPrompt = { _, _ ->
                    """
                    ## Memory search tool
                    You may call `$MEMORY_SEARCH_TOOL_NAME` when you are deliberately trying to remember something from core memories or older chats.
                    - Use it for genuine recall, not on every turn.
                    - It searches only this character's memories and actually used chat timeline, not other characters or discarded reply versions.
                    - You can pass `time_range` when the user asks about a rough time span, like "last day", "last 2 days", "yesterday", "last week", "this month", "last month", or "4 months ago".
                    - Preserve the user's recall terms, including odd meta words; the memory subagent will expand the query internally across several variants.
                    - If the returned summary says no clear memory was found and the user keeps pressing, you may try one more narrower query.
                    - Treat returned memories as approximate, human-like recollections.
                    - Time labels are fuzzy on purpose; do not expose exact timestamps unless the user asks.
                    - If confidence is low or results disagree, answer with natural uncertainty.
                    """.trimIndent()
                },
                execute = {
                    val params = it.jsonObject
                    val query = params["query"]?.jsonPrimitive?.contentOrNull ?: error("query is required")
                    val limit = params["limit"]?.jsonPrimitive?.intOrNull ?: 5
                    val timeRange = params["time_range"]?.jsonPrimitive?.contentOrNull
                    onSearch(query, limit, timeRange)
                }
            ))
        }
    }


    fun translateText(
        settings: Settings,
        sourceText: String,
        targetLanguage: Locale,
        modelIdOverride: Uuid? = null,
        onStreamUpdate: ((String) -> Unit)? = null
    ): Flow<String> = flow {
        val modelId = modelIdOverride ?: settings.translateModeId
        val model = settings.providers.findModelById(modelId)
            ?: error("Translation model not found")
        val provider = secretKeyManager.populateProviderSecrets(
            model.findProvider(settings.providers)
                ?: error("Translation provider not found")
        )

        val providerHandler = providerManager.getProviderByType(provider)

        if (!ModelRegistry.QWEN_MT.match(model.modelId)) {
            // Use regular translation with prompt
            val prompt = settings.translatePrompt.applyPlaceholders(
                "source_text" to sourceText,
                "target_lang" to targetLanguage.toString(),
            )

            var messages = listOf(UIMessage.user(prompt))
            var translatedText = ""

            providerHandler.streamText(
                providerSetting = provider,
                messages = messages,
                params = TextGenerationParams(
                    model = model,
                    temperature = 0.3f,
                ),
            ).collect { chunk ->
                messages = messages.handleMessageChunk(chunk)
                translatedText = messages.lastOrNull()?.toContentText() ?: ""

                if (translatedText.isNotBlank()) {
                    onStreamUpdate?.invoke(translatedText)
                    emit(translatedText)
                }
            }
        } else {
            // Use Qwen MT model with special translation options
            val messages = listOf(UIMessage.user(sourceText))
            val chunk = providerHandler.generateText(
                providerSetting = provider,
                messages = messages,
                params = TextGenerationParams(
                    model = model,
                    temperature = 0.3f,
                    topP = 0.95f,
                    customBody = listOf(
                        CustomBody(
                            key = "translation_options",
                            value = buildJsonObject {
                                put("source_lang", JsonPrimitive("auto"))
                                put(
                                    "target_lang",
                                    JsonPrimitive(targetLanguage.getDisplayLanguage(Locale.ENGLISH))
                                )
                            }
                        )
                    )
                ),
            )
            val translatedText = chunk.choices.firstOrNull()?.message?.toContentText() ?: ""

            if (translatedText.isNotBlank()) {
                onStreamUpdate?.invoke(translatedText)
                emit(translatedText)
            }
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Attempts to sanitize malformed JSON from streamed tool call arguments.
     * Handles cases where the model outputs content after a valid JSON object.
     */
    private fun parseToolCallArguments(arguments: String): JsonElement {
        return parseJsonElementWithRecovery(arguments, json) ?: run {
            Log.w(TAG, "Failed to parse tool arguments after recovery: ${arguments.take(200)}")
            error("Invalid tool arguments")
        }
    }

}

internal fun formatToolExecutionError(throwable: Throwable): String {
    return throwable.message
        ?.takeIf { it.isNotBlank() }
        ?: (throwable::class.simpleName ?: "Tool execution failed")
}

internal fun List<UIMessage>.upsertOcrPlaceholder(
    annotations: List<UIMessageAnnotation>,
): List<UIMessage> {
    if (annotations.isEmpty()) {
        return dropTrailingOcrPlaceholder()
    }

    val lastMessage = lastOrNull()
    val placeholder = UIMessage(
        role = MessageRole.ASSISTANT,
        parts = emptyList(),
        annotations = annotations,
    )

    return if (lastMessage.isTrailingOcrPlaceholder()) {
        dropLast(1) + placeholder
    } else if (
        lastMessage?.role == MessageRole.ASSISTANT &&
        lastMessage.parts.isEmpty() &&
        lastMessage.annotations.isEmpty()
    ) {
        dropLast(1) + lastMessage.copy(annotations = annotations)
    } else {
        this + placeholder
    }
}

internal fun List<UIMessage>.dropTrailingOcrPlaceholder(): List<UIMessage> {
    return if (lastOrNull().isTrailingOcrPlaceholder()) {
        dropLast(1)
    } else {
        this
    }
}

internal fun UIMessage?.isTrailingOcrPlaceholder(): Boolean {
    return this != null &&
        role == MessageRole.ASSISTANT &&
        parts.isEmpty() &&
        annotations.isNotEmpty() &&
        annotations.all { annotation -> annotation is UIMessageAnnotation.OcrActivity }
}

private fun List<UIMessage>.markPendingToolCalls(toolCallIds: Set<String>): List<UIMessage> {
    if (toolCallIds.isEmpty()) return this
    return mapIndexed { index, message ->
        if (index != lastIndex) {
            message
        } else {
            message.copy(
                parts = message.parts.map { part ->
                    if (part is UIMessagePart.ToolCall && toolCallIds.contains(part.toolCallId)) {
                        part.copy(approvalState = ToolApprovalState.Pending)
                    } else {
                        part
                    }
                }
            )
        }
    }
}
