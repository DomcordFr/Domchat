package me.lucid.domchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.util.UUID

/**
 * Standard SillyTavern Prompt Manager marker and built-in slot identifiers.
 */
object StandardPresetMarkers {
    const val MAIN = "main"
    const val NSFW = "nsfw"
    const val JAILBREAK = "jailbreak"
    const val ENHANCE_DEFINITIONS = "enhanceDefinitions"
    const val WORLD_INFO_BEFORE = "worldInfoBefore"
    const val WORLD_INFO_AFTER = "worldInfoAfter"
    const val PERSONA_DESCRIPTION = "personaDescription"
    const val CHAR_DESCRIPTION = "charDescription"
    const val CHAR_PERSONALITY = "charPersonality"
    const val SCENARIO = "scenario"
    const val DIALOGUE_EXAMPLES = "dialogueExamples"
    const val CHAT_HISTORY = "chatHistory"

    val ALL_MARKERS: Set<String> = setOf(
        WORLD_INFO_BEFORE,
        WORLD_INFO_AFTER,
        PERSONA_DESCRIPTION,
        CHAR_DESCRIPTION,
        CHAR_PERSONALITY,
        SCENARIO,
        DIALOGUE_EXAMPLES,
        CHAT_HISTORY,
    )

    val BUILT_IN_SYSTEM_SLOTS: Set<String> = setOf(
        MAIN,
        NSFW,
        JAILBREAK,
        ENHANCE_DEFINITIONS,
    )

    fun displayNameFor(identifier: String): String = when (identifier) {
        MAIN -> "Main Prompt"
        NSFW -> "Auxiliary Prompt"
        JAILBREAK -> "Post-History Instructions"
        ENHANCE_DEFINITIONS -> "Enhance Definitions"
        WORLD_INFO_BEFORE -> "World Info (Before)"
        WORLD_INFO_AFTER -> "World Info (After)"
        PERSONA_DESCRIPTION -> "Persona Description"
        CHAR_DESCRIPTION -> "Character Description"
        CHAR_PERSONALITY -> "Character Personality"
        SCENARIO -> "Scenario"
        DIALOGUE_EXAMPLES -> "Example Dialogues"
        CHAT_HISTORY -> "Chat History"
        else -> identifier
    }

    fun subtitleForMarker(identifier: String): String = when (identifier) {
        WORLD_INFO_BEFORE -> "Lorebook entries triggered before character info"
        WORLD_INFO_AFTER -> "Lorebook entries triggered after character info"
        PERSONA_DESCRIPTION -> "Your active persona name, pronouns, and lore"
        CHAR_DESCRIPTION -> "Character's system prompt and core definition"
        CHAR_PERSONALITY -> "Character personality traits"
        SCENARIO -> "Current scene setup and circumstances"
        DIALOGUE_EXAMPLES -> "Character's sample conversation lines"
        CHAT_HISTORY -> "Conversation messages (core slot)"
        else -> "Dynamic content slot"
    }
}

@Serializable
enum class PresetBlockRole {
    @SerialName("system")
    SYSTEM,
    @SerialName("user")
    USER,
    @SerialName("assistant")
    ASSISTANT,
}

@Serializable
enum class PresetBlockPosition {
    /** Placed directly where it appears in the prompt stack (ST injection_position = 0). */
    @SerialName("relative")
    RELATIVE,

    /** Injected inside chat history at injectionDepth messages from the end (ST injection_position = 1). */
    @SerialName("depth")
    IN_CHAT_DEPTH,
}

@Serializable
enum class PromptPostProcessingMode {
    @SerialName("none")
    NONE,

    @SerialName("merge")
    MERGE_CONSECUTIVE,

    @SerialName("semi")
    SEMI_STRICT,

    @SerialName("strict")
    STRICT,

    @SerialName("single")
    SINGLE_USER,
}

@Serializable
data class PresetPromptBlock(
    val identifier: String = UUID.randomUUID().toString(),
    val name: String,
    val role: PresetBlockRole = PresetBlockRole.SYSTEM,
    val content: String = "",
    val enabled: Boolean = true,
    val marker: Boolean = false,
    val systemPrompt: Boolean = false,
    val injectionPosition: PresetBlockPosition = PresetBlockPosition.RELATIVE,
    val injectionDepth: Int = 4,
    val injectionOrder: Int = 100,
    val injectionTriggers: List<String> = emptyList(),
    val forbidOverrides: Boolean = false,
)

@Serializable
data class PresetSamplers(
    val enabled: Boolean = true,
    val temperature: Float? = null,
    val topP: Float? = null,
    val topK: Int? = null,
    val minP: Float? = null,
    val topA: Float? = null,
    val frequencyPenalty: Float? = null,
    val presencePenalty: Float? = null,
    val repetitionPenalty: Float? = null,
    val maxResponseTokens: Int? = null,
    val maxContextTokens: Int? = null,
    val stopSequences: List<String> = emptyList(),
) {
    fun hasAnyActiveValue(): Boolean =
        temperature != null ||
            topP != null ||
            (topK != null && topK > 0) ||
            (minP != null && minP > 0f) ||
            (topA != null && topA > 0f) ||
            frequencyPenalty != null ||
            presencePenalty != null ||
            repetitionPenalty != null ||
            (maxResponseTokens != null && maxResponseTokens > 0) ||
            stopSequences.isNotEmpty()
}

@Serializable
data class PresetFormattingConfig(
    val wiFormat: String = "{0}",
    val scenarioFormat: String = "<Scenario>\n{{scenario}}\n</Scenario>",
    val personalityFormat: String = "{{personality}}",
    val assistantPrefill: String = "",
    val postProcessing: PromptPostProcessingMode = PromptPostProcessingMode.SEMI_STRICT,
    val squashSystemMessages: Boolean = false,
)

@Serializable
data class PresetRegexRule(
    val id: String = UUID.randomUUID().toString(),
    val scriptName: String = "",
    val enabled: Boolean = true,
    val findRegex: String = "",
    val replaceString: String = "",
    val trimStrings: List<String> = emptyList(),
    /** SillyTavern placement codes: 1 (or legacy 0) = User Input, 2 = AI Output, 5 = World Info, 6 = Reasoning */
    val placement: List<Int> = listOf(2),
    val markdownOnly: Boolean = true,
    val promptOnly: Boolean = false,
    val runOnEdit: Boolean = false,
    /** 0 = don't substitute macros in findRegex, 1 = raw substitute, 2 = regex-escaped substitute */
    val substituteRegex: Int = 0,
    val minDepth: Int? = null,
    val maxDepth: Int? = null,
) {
    companion object {
        const val PLACEMENT_USER_INPUT = 1
        const val PLACEMENT_AI_OUTPUT = 2
        const val PLACEMENT_SLASH_COMMAND = 3
        const val PLACEMENT_WORLD_INFO = 5
        const val PLACEMENT_REASONING = 6
    }
}

@Serializable
data class ChatPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val isImportedFromST: Boolean = false,
    val prompts: List<PresetPromptBlock> = defaultChatPresetBlocks(),
    val samplers: PresetSamplers = PresetSamplers(),
    val formatting: PresetFormattingConfig = PresetFormattingConfig(),
    /** Optional regex scripts bundled directly with this preset (e.g. Vexa, Sola, FF). */
    val regexes: List<PresetRegexRule> = emptyList(),
    /** Preserves unknown root SillyTavern JSON fields for lossless round-trip export. */
    val preservedExtraJson: Map<String, JsonElement> = emptyMap(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Clean starter stack for creating a new custom preset from scratch.
 * Keeps character markers in SillyTavern's standard order so beginners can simply
 * edit "Main Prompt" or add a custom instruction block without understanding ST internals.
 */
fun defaultChatPresetBlocks(
    mainPromptContent: String = "",
    postHistoryContent: String = "",
): List<PresetPromptBlock> = listOf(
    PresetPromptBlock(
        identifier = StandardPresetMarkers.MAIN,
        name = "Main Prompt",
        role = PresetBlockRole.SYSTEM,
        content = mainPromptContent,
        enabled = mainPromptContent.isNotBlank(),
        systemPrompt = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.WORLD_INFO_BEFORE,
        name = "World Info (Before)",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.PERSONA_DESCRIPTION,
        name = "Persona Description",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.CHAR_DESCRIPTION,
        name = "Character Description",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.SCENARIO,
        name = "Scenario",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.WORLD_INFO_AFTER,
        name = "World Info (After)",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.DIALOGUE_EXAMPLES,
        name = "Example Dialogues",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.CHAT_HISTORY,
        name = "Chat History",
        marker = true,
        systemPrompt = true,
        enabled = true,
    ),
    PresetPromptBlock(
        identifier = StandardPresetMarkers.JAILBREAK,
        name = "Post-History Instructions",
        role = PresetBlockRole.SYSTEM,
        content = postHistoryContent,
        enabled = postHistoryContent.isNotBlank(),
        systemPrompt = true,
    ),
)

/**
 * Migrates legacy flat [PromptPreset] snippets into a full [ChatPreset] stack without data loss.
 */
fun migrateLegacyPromptPresetsToChatPreset(
    legacyPresets: List<PromptPreset>,
    enabledLegacyIds: Set<String>,
): ChatPreset? {
    if (legacyPresets.isEmpty()) return null
    val systemBlocks = mutableListOf<PresetPromptBlock>()
    val depthBlocks = mutableListOf<PresetPromptBlock>()
    val postHistoryBlocks = mutableListOf<PresetPromptBlock>()

    legacyPresets.forEachIndexed { idx, legacy ->
        val isEnabled = legacy.id in enabledLegacyIds
        when (legacy.injectionPosition) {
            PresetInjectionPosition.SYSTEM_PROMPT -> {
                systemBlocks += PresetPromptBlock(
                    identifier = "legacy_${legacy.id}",
                    name = legacy.name.ifBlank { "Custom Prompt ${idx + 1}" },
                    role = PresetBlockRole.SYSTEM,
                    content = legacy.content,
                    enabled = isEnabled,
                    injectionPosition = PresetBlockPosition.RELATIVE,
                )
            }
            PresetInjectionPosition.AT_DEPTH -> {
                depthBlocks += PresetPromptBlock(
                    identifier = "legacy_${legacy.id}",
                    name = legacy.name.ifBlank { "Depth Prompt ${idx + 1}" },
                    role = PresetBlockRole.SYSTEM,
                    content = legacy.content,
                    enabled = isEnabled,
                    injectionPosition = PresetBlockPosition.IN_CHAT_DEPTH,
                    injectionDepth = legacy.depth.coerceAtLeast(0),
                    injectionOrder = 100 + idx,
                )
            }
            PresetInjectionPosition.BEFORE_LAST_USER -> {
                depthBlocks += PresetPromptBlock(
                    identifier = "legacy_${legacy.id}",
                    name = legacy.name.ifBlank { "Before User ${idx + 1}" },
                    role = PresetBlockRole.SYSTEM,
                    content = legacy.content,
                    enabled = isEnabled,
                    injectionPosition = PresetBlockPosition.IN_CHAT_DEPTH,
                    injectionDepth = 1,
                    injectionOrder = 100 + idx,
                )
            }
            PresetInjectionPosition.POST_HISTORY_INSTRUCTIONS -> {
                postHistoryBlocks += PresetPromptBlock(
                    identifier = "legacy_${legacy.id}",
                    name = legacy.name.ifBlank { "Post-History ${idx + 1}" },
                    role = PresetBlockRole.SYSTEM,
                    content = legacy.content,
                    enabled = isEnabled,
                    injectionPosition = PresetBlockPosition.RELATIVE,
                )
            }
        }
    }

    val base = defaultChatPresetBlocks()
    val historyIdx = base.indexOfFirst { it.identifier == StandardPresetMarkers.CHAT_HISTORY }
    val beforeHistory = base.take(historyIdx)
    val historyAndAfter = base.drop(historyIdx)

    val mergedBlocks = buildList {
        addAll(beforeHistory)
        addAll(systemBlocks)
        addAll(historyAndAfter)
        addAll(depthBlocks)
        addAll(postHistoryBlocks)
    }

    return ChatPreset(
        id = "migrated_legacy_presets",
        name = "Custom Prompts",
        description = "Migrated from your previous prompt presets",
        prompts = mergedBlocks,
        samplers = PresetSamplers(enabled = false),
    )
}
