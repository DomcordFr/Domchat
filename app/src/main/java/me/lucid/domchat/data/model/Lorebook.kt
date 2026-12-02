package me.lucid.domchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

/**
 * Activation type for lorebook entries.
 * Determines how an entry is triggered during chat.
 */
@Serializable
enum class LorebookActivationType {
    @SerialName("always")
    ALWAYS,      // Always inject this entry
    
    @SerialName("keywords")
    KEYWORDS,    // Inject when keywords are found in messages
    
    @SerialName("rag")
    RAG          // Inject based on semantic similarity (requires embedding)
}

@Serializable
enum class LorebookSelectiveLogic {
    @SerialName("and_any")
    AND_ANY,     // ST 0: Primary + at least one secondary key
    @SerialName("not_all")
    NOT_ALL,     // ST 1: Primary + NOT all secondary keys present
    @SerialName("not_any")
    NOT_ANY,     // ST 2: Primary + NONE of the secondary keys present
    @SerialName("and_all")
    AND_ALL,     // ST 3: Primary + ALL secondary keys present
}

@Serializable
enum class LorebookEntryRole {
    @SerialName("system")
    SYSTEM,
    @SerialName("user")
    USER,
    @SerialName("assistant")
    ASSISTANT,
}

/**
 * A single entry in a lorebook.
 * Each entry has its own activation rules and injection settings.
 */
@Serializable
data class LorebookEntry(
    val id: Uuid = Uuid.random(),
    val name: String = "",
    val prompt: String = "",
    val enabled: Boolean = true,
    val injectionPosition: InjectionPosition = InjectionPosition.AFTER_SYSTEM,
    val depth: Int = 4,  // Used when injectionPosition is AT_DEPTH
    val role: LorebookEntryRole = LorebookEntryRole.SYSTEM,
    val insertionOrder: Int = 100,
    
    // Activation settings
    val activationType: LorebookActivationType = LorebookActivationType.KEYWORDS,
    val keywords: List<String> = emptyList(),  // Primary keywords that trigger this entry
    val secondaryKeywords: List<String> = emptyList(),  // Secondary filter keywords
    val selectiveLogic: LorebookSelectiveLogic = LorebookSelectiveLogic.AND_ANY,
    val caseSensitive: Boolean = false,
    val matchWholeWords: Boolean = false,
    val useRegex: Boolean = false,
    val scanDepth: Int = 10,  // How many recent messages to scan for keywords/RAG
    val tokenBudget: Int = 1000, // Maximum tokens allocated for this entry (0 = unlimited)

    // SillyTavern timing, probability, and recursion controls
    val probability: Int = 100, // 0..100 trigger chance
    val sticky: Int = 0,        // Keep active for N turns after triggering
    val cooldown: Int = 0,      // Prevent re-triggering for N turns
    val delay: Int = 0,         // Minimum message count before entry can trigger
    val excludeRecursion: Boolean = false,
    val preventRecursion: Boolean = false,
    val delayUntilRecursion: Boolean = false,
    
    // Multimedia attachments (images, files, etc.)
    val attachments: List<ModeAttachment> = emptyList(),
    
    // Legacy: For multimodal models - can inject images (deprecated, use attachments instead)
    val imageContent: String? = null,  // Base64 encoded image or file path
    
    // RAG settings (when activationType is RAG)
    val embedding: List<Float>? = null,  // The embedding vector
    val hasEmbedding: Boolean = false,
    val embeddingModelId: String? = null
)

/**
 * A lorebook is a collection of entries that can be injected based on context.
 * Lorebooks can have covers and be shared with other users.
 */
@Serializable
data class Lorebook(
    val id: Uuid = Uuid.random(),
    val name: String = "",
    val description: String = "",
    val cover: Avatar? = null,  // Cover image for the book visualization
    val entries: List<LorebookEntry> = emptyList(),
    val enabled: Boolean = true,
    val tokenBudget: Int = 2048, // Overall token budget cap (0 = unlimited)
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun Lorebook.collectMediaFileRefs(): List<String> {
    return buildList {
        (cover as? Avatar.Image)?.url?.let(::add)
        entries.forEach { entry ->
            addAll(entry.collectAttachmentFileRefs())
        }
    }
}

fun LorebookEntry.collectAttachmentFileRefs(): List<String> {
    return attachments.map { attachment -> attachment.url }
}

/**
 * Export format for lorebooks to share between DomChat users.
 */
@Serializable
data class LorebookExport(
    val version: Int = 1,
    val format: String = "domchat",
    val lorebook: Lorebook
)

/**
 * Chub.ai / Tavern V2 character format which may contain an embedded lorebook.
 * This is used when downloading a character card with its lorebook from Chub.ai.
 */
@Serializable
data class ChubCharacterV2(
    val spec: String = "",
    val spec_version: String = "",
    val data: ChubCharacterData? = null,
    // Direct fields (for older V1 format)
    val name: String = "",
    val description: String = "",
    val character_book: TavernCharacterBook? = null
)

@Serializable
data class ChubCharacterData(
    val name: String = "",
    val description: String = "",
    val character_book: TavernCharacterBook? = null
)

/**
 * Tavern-compatible lorebook format for import/export.
 * Note: Image content is lost when exporting to Tavern format.
 */
@Serializable
data class TavernCharacterBook(
    val name: String = "",
    val description: String = "",
    val entries: List<TavernCharacterBookEntry> = emptyList()
)

@Serializable
data class TavernCharacterBookEntry(
    val keys: List<String> = emptyList(),
    val content: String = "",
    val enabled: Boolean = true,
    val insertion_order: Int? = 0,
    val case_sensitive: Boolean = false,
    val priority: Int? = 10,
    val position: String? = "after_char",  // "before_char" or "after_char", can be null in cards
    val extensions: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()
) {
    /**
     * Convert Tavern entry to LastChat LorebookEntry
     */
    fun toLorebookEntry(): LorebookEntry {
        return LorebookEntry(
            name = keys.firstOrNull() ?: "",
            prompt = content,
            enabled = enabled,
            injectionPosition = if (position == "before_char") InjectionPosition.BEFORE_SYSTEM else InjectionPosition.AFTER_SYSTEM,
            activationType = LorebookActivationType.KEYWORDS,
            keywords = keys,
            caseSensitive = case_sensitive
        )
    }
}

/**
 * Convert a Lorebook to Tavern CharacterBook format.
 * Warning: Image content will be lost in conversion.
 */
fun Lorebook.toTavernCharacterBook(): TavernCharacterBook {
    return TavernCharacterBook(
        name = name,
        description = description,
        entries = entries.mapIndexed { index, entry ->
            TavernCharacterBookEntry(
                keys = entry.keywords.ifEmpty { listOf(entry.name) },
                content = entry.prompt,
                enabled = entry.enabled,
                insertion_order = index,
                case_sensitive = entry.caseSensitive,
                priority = 10,
                position = when (entry.injectionPosition) {
                    InjectionPosition.BEFORE_SYSTEM -> "before_char"
                    else -> "after_char"
                }
            )
        }
    )
}

/**
 * Convert a Tavern CharacterBook to LastChat Lorebook.
 */
fun TavernCharacterBook.toLorebook(): Lorebook {
    return Lorebook(
        name = name,
        description = description,
        entries = entries.sortedBy { it.insertion_order ?: 0 }.map { it.toLorebookEntry() }
    )
}

// ============================================
// SillyTavern World Info Format
// ============================================

/**
 * SillyTavern World Info entry format.
 * Entries in SillyTavern are stored as an object with numeric string keys.
 */
@Serializable
data class SillyTavernWorldInfoEntry(
    val uid: Int = 0,
    val key: List<String> = emptyList(),
    val keysecondary: List<String> = emptyList(),
    val comment: String = "",
    val content: String = "",
    val constant: Boolean = false,
    val selective: Boolean = true,
    val selectiveLogic: Int = 0, // 0=AND_ANY, 1=NOT_ALL, 2=NOT_ANY, 3=AND_ALL
    val order: Int = 100,
    val position: Int = 0,  // 0 = before_char, 1 = after_char, 4 = at_depth
    val disable: Boolean = false,
    val excludeRecursion: Boolean = false,
    val preventRecursion: Boolean = false,
    val delayUntilRecursion: Boolean = false,
    val probability: Int = 100,
    val useProbability: Boolean = true,
    val depth: Int = 4,
    val sticky: Int = 0,
    val cooldown: Int = 0,
    val delay: Int = 0,
    val group: String = "",
    val groupOverride: Boolean = false,
    val groupWeight: Int = 100,
    val scanDepth: Int? = null,
    val caseSensitive: Boolean? = null,
    val matchWholeWords: Boolean? = null,
    val automationId: String = "",
    val role: Int? = null, // 0=system, 1=user, 2=assistant
    val vectorized: Boolean = false,
    val displayIndex: Int = 0
) {
    fun toLorebookEntry(): LorebookEntry {
        val mappedLogic = when (selectiveLogic) {
            1 -> LorebookSelectiveLogic.NOT_ALL
            2 -> LorebookSelectiveLogic.NOT_ANY
            3 -> LorebookSelectiveLogic.AND_ALL
            else -> LorebookSelectiveLogic.AND_ANY
        }
        val mappedRole = when (role) {
            1 -> LorebookEntryRole.USER
            2 -> LorebookEntryRole.ASSISTANT
            else -> LorebookEntryRole.SYSTEM
        }
        return LorebookEntry(
            name = comment.ifEmpty { key.firstOrNull() ?: "" },
            prompt = content,
            enabled = !disable,
            injectionPosition = when (position) {
                0 -> InjectionPosition.BEFORE_SYSTEM
                1 -> InjectionPosition.AFTER_SYSTEM
                4 -> InjectionPosition.AT_DEPTH
                else -> InjectionPosition.AFTER_SYSTEM
            },
            depth = depth.coerceAtLeast(0),
            role = mappedRole,
            insertionOrder = order,
            activationType = if (constant) LorebookActivationType.ALWAYS else LorebookActivationType.KEYWORDS,
            keywords = key.map { it.trim() }.filter { it.isNotEmpty() },
            secondaryKeywords = if (selective) keysecondary.map { it.trim() }.filter { it.isNotEmpty() } else emptyList(),
            selectiveLogic = mappedLogic,
            caseSensitive = caseSensitive ?: false,
            matchWholeWords = matchWholeWords ?: false,
            scanDepth = (scanDepth ?: 10).coerceAtLeast(1),
            probability = if (useProbability) probability.coerceIn(0, 100) else 100,
            sticky = sticky.coerceAtLeast(0),
            cooldown = cooldown.coerceAtLeast(0),
            delay = delay.coerceAtLeast(0),
            excludeRecursion = excludeRecursion,
            preventRecursion = preventRecursion,
            delayUntilRecursion = delayUntilRecursion,
        )
    }
}

/**
 * SillyTavern World Info format.
 * The entries field is a map with string keys (e.g., "0", "1", "2").
 */
@Serializable
data class SillyTavernWorldInfo(
    val name: String = "",
    val description: String = "",
    val entries: Map<String, SillyTavernWorldInfoEntry> = emptyMap(),
    @kotlinx.serialization.SerialName("originalData")
    val originalData: SillyTavernOriginalData? = null
)

@Serializable
data class SillyTavernOriginalData(
    val name: String = "",
    val description: String = ""
)

/**
 * Convert a Lorebook to SillyTavern World Info format.
 */
fun Lorebook.toSillyTavernWorldInfo(): SillyTavernWorldInfo {
    return SillyTavernWorldInfo(
        name = name,
        description = description,
        entries = entries.mapIndexed { index, entry ->
            index.toString() to SillyTavernWorldInfoEntry(
                uid = index,
                key = entry.keywords.ifEmpty { listOf(entry.name).filter { it.isNotBlank() } },
                keysecondary = entry.secondaryKeywords,
                comment = entry.name,
                content = entry.prompt,
                constant = entry.activationType == LorebookActivationType.ALWAYS,
                selective = entry.secondaryKeywords.isNotEmpty() || entry.activationType == LorebookActivationType.KEYWORDS,
                selectiveLogic = when (entry.selectiveLogic) {
                    LorebookSelectiveLogic.AND_ANY -> 0
                    LorebookSelectiveLogic.NOT_ALL -> 1
                    LorebookSelectiveLogic.NOT_ANY -> 2
                    LorebookSelectiveLogic.AND_ALL -> 3
                },
                order = entry.insertionOrder,
                position = when (entry.injectionPosition) {
                    InjectionPosition.BEFORE_SYSTEM -> 0
                    InjectionPosition.AT_DEPTH -> 4
                    else -> 1
                },
                disable = !entry.enabled,
                excludeRecursion = entry.excludeRecursion,
                preventRecursion = entry.preventRecursion,
                delayUntilRecursion = entry.delayUntilRecursion,
                probability = entry.probability.coerceIn(0, 100),
                useProbability = entry.probability < 100,
                depth = entry.depth,
                sticky = entry.sticky,
                cooldown = entry.cooldown,
                delay = entry.delay,
                scanDepth = entry.scanDepth,
                caseSensitive = entry.caseSensitive,
                matchWholeWords = entry.matchWholeWords,
                role = when (entry.role) {
                    LorebookEntryRole.SYSTEM -> 0
                    LorebookEntryRole.USER -> 1
                    LorebookEntryRole.ASSISTANT -> 2
                },
                displayIndex = index
            )
        }.toMap()
    )
}

/**
 * Convert a SillyTavern World Info to LastChat Lorebook.
 */
fun SillyTavernWorldInfo.toLorebook(): Lorebook {
    return Lorebook(
        name = name.ifEmpty { originalData?.name ?: "" },
        description = description.ifEmpty { originalData?.description ?: "" },
        entries = entries.values
            .sortedBy { it.displayIndex }
            .map { it.toLorebookEntry() }
    )
}

