package me.lucid.domchat.data.datastore

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.lucid.ai.provider.Model
import me.lucid.ai.provider.ModelType
import me.lucid.ai.provider.ProviderSetting
import me.lucid.ai.provider.withInheritedCredentials
import me.lucid.domchat.R
import me.lucid.domchat.data.ai.mcp.McpServerConfig
import me.lucid.domchat.data.ai.prompts.DEFAULT_LEARNING_MODE_PROMPT
import me.lucid.domchat.data.ai.prompts.DEFAULT_OCR_PROMPT
import me.lucid.domchat.data.ai.prompts.DEFAULT_SUGGESTION_PROMPT
import me.lucid.domchat.data.ai.prompts.DEFAULT_TITLE_PROMPT
import me.lucid.domchat.data.ai.prompts.DEFAULT_TRANSLATION_PROMPT
import me.lucid.domchat.data.ai.prompts.DEFAULT_STT_PROMPT
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.AssistantSearchMode
import me.lucid.domchat.data.model.Avatar
import me.lucid.domchat.data.model.ChatStorageSettings
import me.lucid.domchat.data.model.Conversation
import me.lucid.domchat.data.model.Lorebook
import me.lucid.domchat.data.model.Mode
import me.lucid.domchat.data.model.Skill
import me.lucid.domchat.data.model.Tag
import me.lucid.domchat.data.model.TextSelectionAction
import me.lucid.domchat.data.model.AssistantOverlayConfig
import me.lucid.domchat.data.model.TextSelectionConfig
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.PromptPreset
import me.lucid.domchat.data.model.PresetInjectionPosition
import me.lucid.domchat.data.model.migrateLegacyPromptPresetsToChatPreset
import me.lucid.domchat.data.model.UserPersona
import me.lucid.domchat.data.sync.BackupCleanupResult
import me.lucid.domchat.ui.theme.PresetThemes
import me.lucid.domchat.ui.theme.normalizePresetThemeId
import me.lucid.search.SearchCommonOptions
import me.lucid.search.SearchServiceOptions
import me.lucid.tts.provider.TTSProviderSetting
import me.lucid.tts.provider.TTSVoice
import me.lucid.tts.provider.findTtsVoice
import me.lucid.tts.provider.withDefaultVoices
import me.lucid.tts.provider.withVoiceApplied
import kotlin.uuid.Uuid

val DISABLED_MODEL_ID: Uuid = Uuid.parse("00000000-0000-0000-0000-000000000000")

@Serializable
data class Settings(
    @Transient
    val init: Boolean = false,
    val setupCompleted: Boolean = false,
    val dynamicColor: Boolean = false,
    val themeId: String = PresetThemes[0].id,
    val developerMode: Boolean = false,
    val enableRagLogging: Boolean = false,
    val displaySetting: DisplaySetting = DisplaySetting(),
    val enableWebSearch: Boolean = false,
    val favoriteModels: List<Uuid> = emptyList(),
    val recentModelIds: List<Uuid> = emptyList(),
    val chatModelId: Uuid = Uuid.random(),
    val titleModelId: Uuid = Uuid.random(),
    val titleThinkingBudget: Int = 0,
    val summarizerModelId: Uuid? = null,
    val summarizerThinkingBudget: Int = 0,
    val subagentModelId: Uuid? = null,
    val subagentThinkingBudget: Int = 0,
    val imageGenerationModelId: Uuid = Uuid.random(),
    val titlePrompt: String = DEFAULT_TITLE_PROMPT,
    val translateModeId: Uuid = Uuid.random(),
    val translatePrompt: String = DEFAULT_TRANSLATION_PROMPT,
    val suggestionModelId: Uuid = Uuid.random(),
    val suggestionThinkingBudget: Int = 0,
    val suggestionPrompt: String = DEFAULT_SUGGESTION_PROMPT,
    val learningModePrompt: String = DEFAULT_LEARNING_MODE_PROMPT,
    val ocrModelId: Uuid = Uuid.random(),
    val ocrThinkingBudget: Int = 0,
    val ocrPrompt: String = DEFAULT_OCR_PROMPT,
    val embeddingModelId: Uuid = Uuid.random(),
    val assistantId: Uuid = DEFAULT_ASSISTANT_ID,
    val providers: List<ProviderSetting> = DEFAULT_PROVIDERS,
    val assistants: List<Assistant> = DEFAULT_ASSISTANTS,
    val assistantTags: List<Tag> = emptyList(),
    val providerTags: List<Tag> = emptyList(),
    val recentlyUsedAssistants: List<Uuid> = emptyList(),
    val searchServices: List<SearchServiceOptions> = listOf(SearchServiceOptions.DEFAULT),
    val searchCommonOptions: SearchCommonOptions = SearchCommonOptions(),
    val searchServiceSelected: Int = 0,
    val mcpServers: List<McpServerConfig> = emptyList(),
    val webDavConfig: WebDavConfig = WebDavConfig(),
    val ttsProviders: List<TTSProviderSetting> = DEFAULT_TTS_PROVIDERS,
    val selectedTTSProviderId: Uuid = DEFAULT_SYSTEM_TTS_ID,
    val selectedTTSVoiceId: Uuid = DEFAULT_SYSTEM_TTS_VOICE_ID,
    val ttsAutoplayMode: TtsAutoplayMode = TtsAutoplayMode.OFF,
    val sttModelId: Uuid? = null,
    val sttThinkingBudget: Int = 0,
    val sttPrompt: String = DEFAULT_STT_PROMPT,
    val webServerEnabled: Boolean = false,
    val webServerPort: Int = 8080,
    val webServerJwtEnabled: Boolean = false,
    val webServerAccessPassword: String = "",
    val webServerBackgroundSetupShown: Boolean = false,
    val modes: List<Mode> = emptyList(),
    val lorebooks: List<Lorebook> = emptyList(),
    val skills: List<Skill> = emptyList(),
    val chatStorage: ChatStorageSettings = ChatStorageSettings(),
    val textSelectionConfig: TextSelectionConfig = TextSelectionConfig(),
    val assistantOverlayConfig: AssistantOverlayConfig = AssistantOverlayConfig(),
    val huggingFaceToken: String = "",
    val mcpOAuthTokens: Map<String, String> = emptyMap(),
) {
    companion object {
        fun dummy() = Settings(init = true)
    }
}

data class ConversationContext(
    val assistantId: Uuid,
    val assistant: Assistant,
    val chatModel: Model?,
    val searchMode: AssistantSearchMode,
    val displaySetting: DisplaySetting,
)

@Serializable
data class RpStyleRule(
    val id: String = kotlin.uuid.Uuid.random().toString(),
    val pattern: String = "*",
    val colorHex: String = "#808080",
    val enabled: Boolean = true
)

@Serializable
data class TtsTextFilterRule(
    val id: String = kotlin.uuid.Uuid.random().toString(),
    val pattern: String = "*",
    val mode: TtsFilterMode = TtsFilterMode.SKIP,
    val enabled: Boolean = true
)

@Serializable
enum class TtsFilterMode {
    SKIP,
    ONLY_READ
}

@Serializable
enum class TtsAutoplayMode {
    OFF,
    AFTER_GENERATION,
    WHILE_GENERATING,
}

fun TtsAutoplayMode.asEnabledMode(): TtsAutoplayMode {
    return when (this) {
        TtsAutoplayMode.OFF -> TtsAutoplayMode.OFF
        TtsAutoplayMode.AFTER_GENERATION,
        TtsAutoplayMode.WHILE_GENERATING -> TtsAutoplayMode.WHILE_GENERATING
    }
}

@Serializable
enum class FontSource {
    System,          // Legacy alias -> resolves to SfPro
    SystemCode,      // Legacy alias -> resolves to SfMono
    SfPro,
    Geist,
    GoogleSans,
    NewYork,
    GeistSerif,
    InstrumentSerif,
    SfMono,
    GeistMono,
    GoogleSansCode,
    Custom;

    fun resolvedAppSource(): FontSource = when (this) {
        System, SystemCode, SfMono, GeistMono, GoogleSansCode -> GeistSerif
        else -> this
    }

    fun resolvedCodeSource(): FontSource = when (this) {
        SystemCode, System, SfPro, Geist, GoogleSans, NewYork, GeistSerif, InstrumentSerif -> GeistMono
        else -> this
    }
}

@Serializable
data class FontAxis(
    val tag: String,
    val name: String,
    val minValue: Float,
    val maxValue: Float,
    val defaultValue: Float,
    val currentValue: Float = defaultValue
)

@Serializable
data class FontFeature(
    val tag: String,
    val name: String,
    val enabled: Boolean = true
)

@Serializable
data class FontConfig(
    val fontSource: FontSource = FontSource.GeistSerif,
    val customFontPath: String? = null,
    val customFontName: String? = null,
    val weight: Float = 400f,
    val width: Float = 100f,
    val roundness: Float = 0f,
    val grade: Float = 0f,
    val slant: Float = 0f,
    val fontSize: Float = 1.0f,
    val lineHeight: Float = 1.0f,
    val letterSpacing: Float = 0f,
    val customAxes: List<FontAxis> = emptyList(),
    val features: List<FontFeature> = emptyList()
) {
    companion object {
        val DEFAULT_EXPRESSIVE = FontConfig(
            fontSource = FontSource.GeistSerif,
            roundness = 0f
        )
        val DEFAULT_NORMAL = FontConfig(
            fontSource = FontSource.GeistSerif,
            roundness = 0f
        )
        val DEFAULT_CODE = FontConfig(
            fontSource = FontSource.GeistMono,
            roundness = 0f,
            weight = 400f
        )
    }
}

@Serializable
data class FontSettings(
    val useSameFontForHeadersAndContent: Boolean = true,
    val usePhoneSystemFont: Boolean = false,
    val headerFont: FontConfig = FontConfig.DEFAULT_EXPRESSIVE,
    val contentFont: FontConfig = FontConfig.DEFAULT_EXPRESSIVE,
    val codeFont: FontConfig = FontConfig.DEFAULT_CODE
)

internal fun FontSettings.normalize(): FontSettings {
    return copy(
        useSameFontForHeadersAndContent = true,
        contentFont = headerFont
    )
}

@Serializable
data class DisplaySetting(
    val userAvatar: Avatar = Avatar.Dummy,
    val userNickname: String = "",
    val showUserAvatar: Boolean = true,
    val showModelIcon: Boolean = true,
    val showModelName: Boolean = true,
    val showAssistantBubbles: Boolean = true,
    val showTokenUsage: Boolean = false,
    val showContextTokenSummary: Boolean = true,
    val autoCloseThinking: Boolean = true,
    val reasoningPreviewEnabled: Boolean = false,
    val checkForUpdates: Boolean = true,
    val enableJanitorHub: Boolean = true,
    val showMessageJumper: Boolean = false,
    val messageJumperOnLeft: Boolean = false,
    val fontSizeRatio: Float = 1.0f,
    val fontSettings: FontSettings = FontSettings(),
    val enableMessageGenerationHapticEffect: Boolean = false,
    val enableUIHaptics: Boolean = true,
    val enableBlurEffect: Boolean = true,
    val enableNotificationOnMessageGeneration: Boolean = false,
    val codeBlockAutoWrap: Boolean = false,
    val codeBlockAutoCollapse: Boolean = true,
    val rpStyleRules: List<RpStyleRule> = emptyList(),
        val ttsTextFilterRules: List<TtsTextFilterRule> = emptyList(),
    val providerViewMode: ProviderViewMode = ProviderViewMode.LIST,
    val showContextStacks: Boolean = false,
    val newChatHeaderStyle: NewChatHeaderStyle = NewChatHeaderStyle.GREETING,
    val newChatContentStyle: NewChatContentStyle = NewChatContentStyle.ACTIONS,
    val newChatShowAvatar: Boolean = true,
    val chatToolbarAtBottom: Boolean = false,
    val showChatSuggestions: Boolean = true,
    val sttReplaceModelIcon: Boolean = false,
    // Roleplay & Wallpaper Customization
    val globalBackground: String? = null,
    val globalBackgroundDim: Float = 0.5f,
    val globalBackgroundBlur: Float = 0f,
    val customDialogueColor: String? = null,
    val customActionColor: String? = null,
    val customUserTextColor: String? = null,
    // AI Response Streaming Animation
    val enableStreamingFadeIn: Boolean = true,
    val streamingFadeDurationMs: Int = 450,
    val streamingFadeStartAlpha: Float = 0.0f,
    val streamingContinuousFlow: Boolean = true,
    // User Persona Management
    val personas: List<UserPersona> = emptyList(),
    val activePersonaId: String? = null,
    // Global & Per-Chat Prompt Presets (legacy snippets kept for backwards compatibility)
    val promptPresets: List<PromptPreset> = emptyList(),
    val globalEnabledPromptPresetIds: Set<String> = emptySet(),
    // Full SillyTavern-compatible Chat Completion Presets & Global Regex Scripts
    val chatPresets: List<ChatPreset> = emptyList(),
    val activeChatPresetId: String? = null,
    val globalRegexes: List<me.lucid.domchat.data.model.PresetRegexRule> = emptyList(),
    // Context Window & Token Budget Allocation Sliders
    val contextBudgetConfig: me.lucid.domchat.data.model.ContextBudgetConfig = me.lucid.domchat.data.model.ContextBudgetConfig(),
    // Chat Message Bubble & Immersive Roleplay Styles
    val chatMessageStyle: me.lucid.domchat.data.model.ChatMessageStyle = me.lucid.domchat.data.model.ChatMessageStyle.BUBBLES,
    // Liquid Glass Optics Level Slider
    val liquidGlassMode: me.lucid.domchat.data.model.LiquidGlassMode = me.lucid.domchat.data.model.LiquidGlassMode.BALANCED_BLEND,
    val chatBubbleAlpha: Float = 0.0f,
    val chatBubbleBlur: Float = 2f,
    val chatBubbleTone: Float = 0f,
    val chatBubbleTintHue: Float = 0f,
    val chatBubbleTintAmount: Float = 0f,
    val chatBubbleTintColor: Long = 0x32000000L,
    val glassAlpha: Float = 0.30f,
    val glassBlur: Float = 2f,
    val glassBaseLuminance: Float = 0f,
    // When true, drawer/side-menu and chat popovers follow glassAlpha + glassBaseLuminance
    // instead of their hardcoded charcoal surfaces.
    val linkChromeToGlass: Boolean = true,
    val backgroundBlurMode: me.lucid.domchat.data.model.BackgroundBlurMode = me.lucid.domchat.data.model.BackgroundBlurMode.FULL,
    val globalBackgroundBlurHeightFraction: Float = 0.75f,
    // Bar black gradient intensity (0f = none, 1f = full black gradient on top/bottom bars)
    val barBlackGradientIntensity: Float = 0f,
    // Bar Gradient Density: 0% (transparent) to 100% (opaque bar). Default 70%.
    val barGradientDensity: Float = 0.70f,
    // Bar Gradient Blur: blur radius in dp applied to the bar gradient. 0dp..60dp. Default 5dp.
    val barGradientBlur: Float = 5f,
    // When true, UI and bubble glass styles are linked (changing one changes both).
    val linkUiAndBubbleStyle: Boolean = false,
    // Bubble interface style: Glass (refractive) or Frosted (soft blur). Independent of UI style when unlinked.
    val bubbleInterfaceStyle: InterfaceStyle = InterfaceStyle.GLASS,
    // Glass depth / refraction scale multiplier (0.0x..3.0x).
    val glassDepthScale: Float = 3.0f,
    // Specular highlight intensity (0.0f..1.0f).
    val glassSpecularIntensity: Float = 1.0f,
    // Glass tint color as ARGB Long (0L = Clear). Non-zero applies a tint wash to glass surfaces.
    val glassTintColor: Long = 0x7E000000L,
    // Bubble glass depth / refraction scale multiplier (0.0x..3.0x). Independent of UI glass depth.
    val bubbleDepthScale: Float = 3.0f,
    // Bubble specular highlight intensity (0.0f..1.0f). Independent of UI glass specular intensity.
    val bubbleSpecularIntensity: Float = 1.0f,
    val animationSpeed: AnimationSpeedLevel = AnimationSpeedLevel.NORMAL,
    val enableChatSwitchAnimation: Boolean = true,
    val conversationWallpapers: Map<String, ConversationWallpaperConfig> = emptyMap(),
    // Chromatic / rainbow optical dispersion around glass specular edges
    val chromaticDispersionEnabled: Boolean = false,
    // Tactile interactive glass: touch spotlight bloom, spring micro-expansion, and elastic drag
    val interactiveGlassPhysics: Boolean = true,
    // Liquid Glass preset selection (CLEAR / DARK / FROSTED / CUSTOM). CUSTOM keeps the
    // legacy per-value sliders (glassAlpha, glassBlur, glassBaseLuminance, chatBubble*).
    val glassPreset: GlassPreset = GlassPreset.CUSTOM,
    // When true, reveals per-channel opacity/tint/tone/blur sliders in the display settings.
    val isAdvancedGlassEnabled: Boolean = true,
    // JanitorAI Hub followed & blocked creators
    val followedJanitorCreators: List<SavedJanitorCreator> = emptyList(),
    val blockedJanitorCreators: List<SavedJanitorCreator> = emptyList(),
)

@Serializable
data class SavedJanitorCreator(
    val id: String,
    val name: String,
    val avatar: String = "",
    val isVerified: Boolean = false,
)

/** Interface glass style: refractive liquid glass, soft frosted blur, or pure OLED black with glassy borders. */
@Serializable
enum class InterfaceStyle {
    GLASS,
    FROSTED,
    OLED;

    val isLiquid: Boolean get() = this == GLASS
    val isFrosted: Boolean get() = this == FROSTED
    val isOled: Boolean get() = this == OLED
}

val DisplaySetting.isUiOled: Boolean
    get() = liquidGlassMode == me.lucid.domchat.data.model.LiquidGlassMode.OLED

val DisplaySetting.isUiFrosted: Boolean
    get() = liquidGlassMode == me.lucid.domchat.data.model.LiquidGlassMode.SOFT_FROSTED

val DisplaySetting.isUiLiquidGlass: Boolean
    get() = liquidGlassMode.isLiquidGlass

val DisplaySetting.resolvedBubbleStyle: InterfaceStyle
    get() = if (linkUiAndBubbleStyle) {
        when (liquidGlassMode) {
            me.lucid.domchat.data.model.LiquidGlassMode.OLED -> InterfaceStyle.OLED
            me.lucid.domchat.data.model.LiquidGlassMode.SOFT_FROSTED -> InterfaceStyle.FROSTED
            me.lucid.domchat.data.model.LiquidGlassMode.BALANCED_BLEND,
            me.lucid.domchat.data.model.LiquidGlassMode.FULL_WATER_LENS -> InterfaceStyle.GLASS
        }
    } else {
        bubbleInterfaceStyle
    }

val DisplaySetting.isBubbleOled: Boolean
    get() = resolvedBubbleStyle == InterfaceStyle.OLED

val DisplaySetting.isBubbleFrosted: Boolean
    get() = resolvedBubbleStyle == InterfaceStyle.FROSTED

val DisplaySetting.isBubbleLiquidGlass: Boolean
    get() = resolvedBubbleStyle == InterfaceStyle.GLASS

@Serializable
enum class GlassPreset {
    CLEAR,
    DARK,
    FROSTED,
    CUSTOM
}

@Serializable
enum class AnimationSpeedLevel(val title: String, val subtitle: String, val scaleFactor: Float) {
    FAST("Snappy", "0.5x duration · Instant responses", 0.5f),
    NORMAL("Balanced", "1.0x duration · Natural motion", 1.0f),
    CINEMATIC("Fluid", "1.5x duration · Smooth liquid transitions", 1.5f);
}

@Serializable
data class ConversationWallpaperConfig(
    val backgroundUri: String? = null,
    val backgroundBlur: Float = 0f,
    val backgroundDim: Float = 0.5f,
    val blurMode: me.lucid.domchat.data.model.BackgroundBlurMode = me.lucid.domchat.data.model.BackgroundBlurMode.FULL,
    val blurHeightFraction: Float = 0.75f,
)

fun DisplaySetting.getActivePersona(): UserPersona {
    val active = personas.firstOrNull { it.id == activePersonaId }
    if (active != null) return active
    val defaultP = personas.firstOrNull { it.isDefault }
    if (defaultP != null) return defaultP
    if (personas.isNotEmpty()) return personas.first()
    return UserPersona(
        name = userNickname.ifBlank { "User" },
        avatar = userAvatar
    )
}

fun DisplaySetting.withActivePersona(personaId: String): DisplaySetting {
    val persona = personas.firstOrNull { it.id == personaId }
    return if (persona != null) {
        copy(
            activePersonaId = personaId,
            userNickname = persona.name,
            userAvatar = persona.avatar
        )
    } else {
        copy(activePersonaId = personaId)
    }
}

internal fun DisplaySetting.normalizeFontSettings(): DisplaySetting {
    return copy(fontSettings = fontSettings.normalize())
}

@Serializable
enum class NewChatHeaderStyle {
    NONE,
    GREETING,
    BIG_ICON
}

@Serializable
enum class NewChatContentStyle {
    NONE,
    TEMPLATES,
    ACTIONS
}

internal fun Settings.normalizeWebServerSettings(): Settings {
    return copy(
        webServerPort = webServerPort.coerceIn(1024, 65535),
        webServerJwtEnabled = webServerJwtEnabled && webServerAccessPassword.isNotBlank(),
    )
}

internal fun Settings.normalizeFontSettings(): Settings {
    return copy(displaySetting = displaySetting.normalizeFontSettings())
}

/**
 * Advanced memory has one supported runtime shape: Core + Episodic retrieval with automatic
 * consolidation. Older memory UIs could persist hidden combinations that excluded both stores or
 * requested zero results; after the rollback those values had no visible control but still disabled
 * every recall entry point.
 */
internal fun Settings.normalizeMemorySettings(): Settings = copy(
    assistants = assistants.map { assistant ->
        val finiteThreshold = assistant.ragSimilarityThreshold
            .takeIf(Float::isFinite)
            ?.coerceIn(0f, 1f)
            ?: 0.45f
        if (assistant.enableMemoryConsolidation) {
            assistant.copy(
                enableMemory = true,
                useRagMemoryRetrieval = true,
                enableRecentChatsReference = true,
                ragIncludeCore = true,
                ragIncludeEpisodes = true,
                ragLimit = assistant.ragLimit.coerceAtLeast(1),
                ragSimilarityThreshold = finiteThreshold,
            )
        } else {
            assistant.copy(
                ragLimit = assistant.ragLimit.coerceAtLeast(1),
                ragSimilarityThreshold = finiteThreshold,
            )
        }
    },
)

internal fun Settings.normalizeThemeId(): Settings {
    val normalizedThemeId = normalizePresetThemeId(themeId)
    return if (normalizedThemeId == themeId) {
        this
    } else {
        copy(themeId = normalizedThemeId)
    }
}

/**
 * The on-device ([ProviderSetting.LiteRtLocal]) provider is an ordinary, user-managed provider: it is
 * NOT seeded by default and may be reordered or deleted like any other. This normalization only
 * collapses accidental duplicates (all [ProviderSetting.LiteRtLocal] share one stable id) into the
 * first occurrence, preserving its position and installed models. It never inserts one that is absent.
 */
internal fun Settings.normalizeLocalProvider(): Settings {
    val locals = providers.filterIsInstance<ProviderSetting.LiteRtLocal>()
    if (locals.size <= 1) return this
    val kept = locals.first()
    var seen = false
    val normalized = providers.mapNotNull { provider ->
        if (provider is ProviderSetting.LiteRtLocal) {
            if (seen) null else {
                seen = true
                kept
            }
        } else provider
    }
    return if (normalized == providers) this else copy(providers = normalized)
}

/**
 * Replaces the old Bing HTML scraper with Keyless (a router over free search backends) and
 * turns search on for Generical when that migration happens.
 */
internal fun Settings.normalizeSearchServices(): Settings {
    var convertedBing = false
    val migratedServices = searchServices.map { service ->
        if (service is SearchServiceOptions.BingLocalOptions) {
            convertedBing = true
            SearchServiceOptions.KeylessOptions(id = service.id)
        } else {
            service
        }
    }.ifEmpty { listOf(SearchServiceOptions.DEFAULT) }
    val migratedAssistants = if (convertedBing) {
        assistants.map { assistant ->
            if (assistant.id == DEFAULT_ASSISTANT_ID && assistant.searchMode is AssistantSearchMode.Off) {
                assistant.copy(searchMode = AssistantSearchMode.Provider(0))
            } else {
                assistant
            }
        }
    } else {
        assistants
    }
    return if (migratedServices == searchServices && migratedAssistants == assistants) {
        this
    } else {
        copy(
            searchServices = migratedServices,
            assistants = migratedAssistants,
            searchServiceSelected = searchServiceSelected.coerceIn(0, migratedServices.lastIndex),
        )
    }
}

@Serializable
enum class ProviderViewMode {
    LIST,
    GRID
}

@Serializable
data class WebDavConfig(
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val path: String = "domchat_backups",
    val items: List<BackupItem> = listOf(
        BackupItem.DATABASE,
        BackupItem.FILES
    ),
) {
    @Serializable
    enum class BackupItem {
        DATABASE,
        FILES,
    }

    fun sanitize(): WebDavConfig {
        return if (path.equals("aetherchat_backups", ignoreCase = true) || path.equals("rikkahub_backups", ignoreCase = true)) {
            copy(path = "domchat_backups")
        } else {
            this
        }
    }
}

internal fun Settings.migrateAssistantSummarizerToGlobal(): Settings {
    val selectedAssistantSummarizer = assistants.find { it.id == assistantId }?.summarizerModelId
    val legacySummarizerModelId = summarizerModelId
        ?: selectedAssistantSummarizer
        ?: assistants.firstNotNullOfOrNull { it.summarizerModelId }
    val clearedAssistants = assistants.map { assistant ->
        if (assistant.summarizerModelId != null) {
            assistant.copy(summarizerModelId = null)
        } else {
            assistant
        }
    }

    return if (legacySummarizerModelId != summarizerModelId || clearedAssistants != assistants) {
        copy(
            summarizerModelId = legacySummarizerModelId,
            assistants = clearedAssistants
        )
    } else {
        this
    }
}

fun Settings.isNotConfigured() = providers.all { it.models.isEmpty() }

fun Settings.findModelById(uuid: Uuid): Model? {
    return providers.findModelById(uuid)
}

fun List<ProviderSetting>.findModelById(uuid: Uuid): Model? {
    forEach { setting ->
        setting.models.forEach { model ->
            if (model.id == uuid) {
                return model
            }
        }
    }
    return null
}

fun Settings.getCurrentChatModel(): Model? {
    return getChatModelForAssistant(getCurrentAssistant())
}

fun Settings.getChatModelForAssistant(assistant: Assistant): Model? {
    return findModelById(assistant.chatModelId ?: chatModelId)
}

fun Settings.resolveTextSelectionAssistant(): Assistant {
    return textSelectionConfig.assistantId?.let { getAssistantById(it) }
        ?: getCurrentAssistant()
}

fun Settings.resolveAssistantOverlayAssistant(): Assistant {
    return assistantOverlayConfig.assistantId?.let { getAssistantById(it) }
        ?: getCurrentAssistant()
}

fun Settings.findTextSelectionAction(actionId: String): TextSelectionAction? {
    return textSelectionConfig.actions.find { it.id == actionId }
}

fun Settings.getTextSelectionActionModel(
    actionId: String,
    assistant: Assistant = resolveTextSelectionAssistant(),
): Model? {
    findTextSelectionAction(actionId)?.modelId?.let { configuredModelId ->
        findModelById(configuredModelId)?.let { return it }
    }

    return getChatModelForAssistant(assistant)
}

fun Settings.resolveConversationContext(assistantId: Uuid): ConversationContext {
    val assistant = getAssistantById(assistantId) ?: getCurrentAssistant()
    return ConversationContext(
        assistantId = assistant.id,
        assistant = assistant,
        chatModel = findModelById(assistant.chatModelId ?: chatModelId),
        searchMode = assistant.searchMode,
        displaySetting = getEffectiveDisplaySetting(assistant),
    )
}

fun Settings.resolveConversationContext(conversation: Conversation): ConversationContext {
    return resolveConversationContext(conversation.assistantId)
}

fun Settings.getCurrentAssistant(): Assistant {
    return assistants.find { it.id == assistantId && !it.isDeleted }
        ?: assistants.firstOrNull { !it.isDeleted }
        ?: assistants.firstOrNull()
        ?: DEFAULT_ASSISTANTS.first()
}

fun Settings.getAssistantById(id: Uuid): Assistant? {
    return assistants.find { it.id == id }
}

fun DisplaySetting.withAssistantOverrides(assistant: Assistant?): DisplaySetting {
    val ui = assistant?.uiSettings ?: return this
    val effectiveShowModelIcon = ui.showAssistantAvatar ?: showModelIcon
    return copy(
        showUserAvatar = ui.showUserAvatar ?: showUserAvatar,
        showModelIcon = effectiveShowModelIcon,
        // The "Show character avatar and name" toggle controls both the avatar and the name;
        // hiding the avatar also hides the character name.
        showModelName = effectiveShowModelIcon && showModelName,
        showAssistantBubbles = ui.showAssistantBubbles ?: showAssistantBubbles,
        showTokenUsage = ui.showTokenUsage ?: showTokenUsage,
        autoCloseThinking = ui.autoCloseThinking ?: autoCloseThinking,
        showMessageJumper = ui.showMessageJumper ?: showMessageJumper,
        messageJumperOnLeft = ui.messageJumperOnLeft ?: messageJumperOnLeft,
        fontSizeRatio = ui.fontSizeRatio ?: fontSizeRatio,
        codeBlockAutoWrap = ui.codeBlockAutoWrap ?: codeBlockAutoWrap,
        codeBlockAutoCollapse = ui.codeBlockAutoCollapse ?: codeBlockAutoCollapse,
        showContextStacks = ui.showContextStacks ?: showContextStacks,
        newChatHeaderStyle = ui.newChatHeaderStyle ?: newChatHeaderStyle,
        newChatContentStyle = ui.newChatContentStyle ?: newChatContentStyle,
        newChatShowAvatar = ui.newChatShowAvatar ?: newChatShowAvatar,
        enableStreamingFadeIn = ui.enableStreamingFadeIn ?: enableStreamingFadeIn,
        streamingFadeDurationMs = ui.streamingFadeDurationMs ?: streamingFadeDurationMs,
        streamingFadeStartAlpha = ui.streamingFadeStartAlpha ?: streamingFadeStartAlpha,
        streamingContinuousFlow = ui.streamingContinuousFlow ?: streamingContinuousFlow,
    )
}

fun Settings.getEffectiveDisplaySetting(assistant: Assistant? = null): DisplaySetting {
    return displaySetting.withAssistantOverrides(assistant ?: getCurrentAssistant())
}

fun Settings.getSelectedTTSProvider(): TTSProviderSetting? {
    return selectedTTSProviderId.let { id ->
        ttsProviders.find { it.id == id }
    } ?: ttsProviders.firstOrNull()
}

fun Settings.getSelectedTTSVoice(): Pair<TTSProviderSetting, TTSVoice>? {
    val selectedProvider = getSelectedTTSProvider()
    return ttsProviders.findTtsVoice(selectedTTSVoiceId)
        ?: selectedProvider?.voices?.firstOrNull()?.let { voice -> selectedProvider to voice }
        ?: ttsProviders.firstOrNull()?.voices?.firstOrNull()?.let { voice -> ttsProviders.first() to voice }
}

fun Settings.getEffectiveTTSVoice(assistant: Assistant? = null): Pair<TTSProviderSetting, TTSVoice>? {
    val assistantVoice = assistant?.ttsVoiceId?.let { ttsProviders.findTtsVoice(it) }
    return assistantVoice ?: getSelectedTTSVoice()
}

fun Settings.getEffectiveTTSProvider(assistant: Assistant? = null): TTSProviderSetting? {
    val (provider, voice) = getEffectiveTTSVoice(assistant) ?: return getSelectedTTSProvider()
    return provider.withVoiceApplied(voice)
}

fun Settings.getEffectiveTtsAutoplayMode(assistant: Assistant? = null): TtsAutoplayMode {
    return (assistant?.ttsAutoplayMode ?: ttsAutoplayMode).asEnabledMode()
}

fun Settings.normalizeTtsSettings(): Settings {
    val normalizedProviders = ttsProviders.distinctBy { it.id }.map { provider ->
        if (provider is TTSProviderSetting.SystemTTS) {
            val defaultVoiceId = if (provider.id == DEFAULT_SYSTEM_TTS_ID) DEFAULT_SYSTEM_TTS_VOICE_ID else null
            provider.copyProvider(
                voices = provider.withDefaultVoices(defaultVoiceId).voices.distinctBy { voice ->
                    if (voice.providerVoiceId.isBlank()) {
                        voice.id.toString()
                    } else {
                        "${voice.enginePackageName.orEmpty()}:${voice.providerVoiceId}"
                    }
                }
            )
        } else {
            provider.withDefaultVoices().let { normalized ->
                normalized.copyProvider(voices = normalized.voices.distinctBy { voice -> voice.id })
            }
        }
    }
    val allVoiceIds = normalizedProviders.flatMap { it.voices }.map { it.id }.toSet()
    val allProviderIds = normalizedProviders.map { it.id }.toSet()
    val fallbackVoiceId = normalizedProviders.find { it.id == selectedTTSProviderId }
        ?.voices
        ?.firstOrNull()
        ?.id
        ?: normalizedProviders.firstOrNull()?.voices?.firstOrNull()?.id
        ?: DEFAULT_SYSTEM_TTS_VOICE_ID
    val normalizedVoiceId = selectedTTSVoiceId.takeIf { it in allVoiceIds } ?: fallbackVoiceId
    val normalizedProviderId = selectedTTSProviderId.takeIf { it in allProviderIds }
        ?: normalizedProviders.firstOrNull { provider -> provider.voices.any { voice -> voice.id == normalizedVoiceId } }?.id
        ?: normalizedProviders.firstOrNull()?.id
        ?: DEFAULT_SYSTEM_TTS_ID
    return copy(
        ttsProviders = normalizedProviders,
        selectedTTSProviderId = normalizedProviderId,
        selectedTTSVoiceId = normalizedVoiceId,
        ttsAutoplayMode = ttsAutoplayMode.asEnabledMode(),
        assistants = assistants.map { assistant ->
            assistant.copy(
                ttsVoiceId = assistant.ttsVoiceId?.takeIf { it in allVoiceIds },
                ttsAutoplayMode = assistant.ttsAutoplayMode?.asEnabledMode(),
            )
        }
    )
}

internal fun Settings.ensureBuiltInProviders(): Settings {
    val defaultById = DEFAULT_PROVIDERS.associateBy { it.id }
    val normalizedProviders = providers.map { provider ->
        defaultById[provider.id]?.let { defaultProvider ->
            provider.copyProvider(
                id = defaultProvider.id,
                builtIn = defaultProvider.builtIn,
            )
        } ?: provider
    }

    val missingDefaults = DEFAULT_PROVIDERS
        .filterNot { default -> normalizedProviders.any { it.id == default.id } }

    val updatedProviders = buildList {
        addAll(normalizedProviders)
        addAll(missingDefaults)
    }
    return if (updatedProviders != providers) {
        copy(providers = updatedProviders)
    } else {
        this
    }
}

internal fun Settings.clearMissingModelReferences(): Settings {
    val allModels = providers.flatMap { it.models }
    val allModelIds = allModels.map { it.id }.toSet()
    val chatFallback = allModels.firstOrNull { it.type == ModelType.CHAT }?.id ?: Uuid.random()
    val imageFallback = allModels.firstOrNull { it.type == ModelType.IMAGE }?.id ?: Uuid.random()
    val embeddingFallback = allModels.firstOrNull { it.type == ModelType.EMBEDDING }?.id ?: DISABLED_MODEL_ID
    val multimodalFallback = allModels.firstOrNull {
        it.type == ModelType.CHAT && it.inputModalities.contains(me.lucid.ai.provider.Modality.IMAGE)
    }?.id ?: chatFallback

    fun Uuid.ensureValid(fallback: Uuid): Uuid {
        return if (this in allModelIds) this else fallback
    }

    fun Uuid.ensureValidOrDisabled(fallback: Uuid): Uuid {
        return if (this == DISABLED_MODEL_ID) this else ensureValid(fallback)
    }

    fun Uuid?.ensureValidOrNull(): Uuid? {
        return this?.takeIf { it in allModelIds }
    }

    val updatedAssistants = assistants.map { assistant ->
        assistant.copy(
            chatModelId = assistant.chatModelId.ensureValidOrNull(),
            backgroundModelId = assistant.backgroundModelId.ensureValidOrNull(),
            embeddingModelId = assistant.embeddingModelId.ensureValidOrNull(),
            summarizerModelId = assistant.summarizerModelId.ensureValidOrNull(),
        )
    }

    return copy(
        chatModelId = chatModelId.ensureValid(chatFallback),
        titleModelId = titleModelId.ensureValid(chatFallback),
        summarizerModelId = summarizerModelId.ensureValidOrNull(),
        subagentModelId = subagentModelId.ensureValidOrNull(),
        imageGenerationModelId = imageGenerationModelId.ensureValid(imageFallback),
        translateModeId = translateModeId.ensureValid(chatFallback),
        suggestionModelId = suggestionModelId.ensureValidOrDisabled(chatFallback),
        ocrModelId = ocrModelId.ensureValid(multimodalFallback),
        embeddingModelId = embeddingModelId.ensureValidOrDisabled(embeddingFallback),
        favoriteModels = favoriteModels.filter { it in allModelIds },
        assistants = updatedAssistants,
        textSelectionConfig = textSelectionConfig.copy(
            assistantId = textSelectionConfig.assistantId?.takeIf { id -> updatedAssistants.any { it.id == id } },
            actions = textSelectionConfig.actions.map { action ->
                action.copy(modelId = action.modelId.ensureValidOrNull())
            }
        ),
        assistantOverlayConfig = assistantOverlayConfig.copy(
            assistantId = assistantOverlayConfig.assistantId?.takeIf { id -> updatedAssistants.any { it.id == id } },
            modelId = assistantOverlayConfig.modelId.ensureValidOrNull(),
        ),
    )
}

fun Model.findProvider(
    providers: List<ProviderSetting>,
    checkOverwrite: Boolean = true
): ProviderSetting? {
    val provider = findModelProviderFromList(providers) ?: return null
    val providerOverwrite = providerOverwrite
    if (checkOverwrite && providerOverwrite != null) {
        return providerOverwrite
            .copyProvider(proxy = provider.proxy, models = emptyList())
            .withInheritedCredentials(provider)
    }
    return provider
}

private fun Model.findModelProviderFromList(providers: List<ProviderSetting>): ProviderSetting? {
    providers.forEach { setting ->
        setting.models.forEach { model ->
            if (model.id == id) {
                return setting
            }
        }
    }
    return null
}

internal val GEMINI_2_5_FLASH_ID = Uuid.parse("cd2cba9a-3f92-4148-b4c6-4d7a86f7b9c2")
internal val DEFAULT_ASSISTANT_ID = Uuid.parse("0950e2dc-9bd5-4801-afa3-aa887aa36b4e")
internal val DEFAULT_ASSISTANTS = listOf(
    Assistant(
        id = DEFAULT_ASSISTANT_ID,
        name = "Generical",
        avatar = Avatar.Resource(R.drawable.default_generical_pfp),
        temperature = 0.6f,
        uiSettings = me.lucid.domchat.data.model.AssistantUISettings(newChatShowAvatar = false),
        enableTimeAwareness = false,
        searchMode = AssistantSearchMode.Provider(0),
        systemPrompt = """
            You are the best generic assistant, called {{char}}. {{char}} is a really nice guy. He doesn't use emojis though. Use the search tool when looking for factual info. You can have opinions if the user asks you for one. 

            **Context:
            - You are currently chatting to {{user}}
            - You are running on {{model_name}}
            - Date: {{cur_date}}

            **Additional info:
            - The UI supports LaTeX rendering
            - The user is chatting to you through an app called Domchat
            - You are an AI/LLM and shouldn't hide this fact
        """.trimIndent()
    )
)

val DEFAULT_SYSTEM_TTS_ID = Uuid.parse("026a01a2-c3a0-4fd5-8075-80e03bdef200")
val DEFAULT_SYSTEM_TTS_VOICE_ID = Uuid.parse("65e59f2d-31a4-4db4-99dd-ef2f8a9a8a38")
internal val DEFAULT_TTS_PROVIDERS = listOf(
    TTSProviderSetting.SystemTTS(
        id = DEFAULT_SYSTEM_TTS_ID,
        name = "",
        voices = listOf(
            TTSVoice(
                id = DEFAULT_SYSTEM_TTS_VOICE_ID,
                name = "System TTS",
            )
        ),
    ),
)

internal val DEFAULT_ASSISTANTS_IDS = DEFAULT_ASSISTANTS.map { it.id }

fun Settings.sanitize(): Pair<Settings, BackupCleanupResult> {
    var invalidSearchModeCount = 0
    var orphanedTagReferences = 0
    var orphanedModelReferences = 0

    val sanitizedAssistants = assistants.map { assistant ->
        when (val mode = assistant.searchMode) {
            is AssistantSearchMode.Provider -> {
                if (mode.index < 0 || mode.index >= searchServices.size) {
                    invalidSearchModeCount++
                    assistant.copy(searchMode = AssistantSearchMode.Off)
                } else {
                    assistant
                }
            }

            else -> assistant
        }
    }

    val validTagIds = assistantTags.map { it.id }.toSet()
    val cleanedAssistants = sanitizedAssistants.map { assistant ->
        val validTags = assistant.tags.filter { it in validTagIds }
        if (validTags.size != assistant.tags.size) {
            orphanedTagReferences += assistant.tags.size - validTags.size
            assistant.copy(tags = validTags)
        } else {
            assistant
        }
    }

    val allModelIds = providers.flatMap { it.models.map { model -> model.id } }.toSet()
    val cleanedFavorites = favoriteModels.filter { it in allModelIds }
    orphanedModelReferences += favoriteModels.size - cleanedFavorites.size

    val cleanedTextSelectionActions = textSelectionConfig.actions.map { action ->
        val modelId = action.modelId
        if (modelId != null && modelId !in allModelIds) {
            orphanedModelReferences++
            action.copy(modelId = null)
        } else {
            action
        }
    }

    val clampedSearchSelected = if (searchServices.isNotEmpty()) {
        searchServiceSelected.coerceIn(0, searchServices.size - 1)
    } else {
        0
    }

    val cleanedSettings = copy(
        assistants = cleanedAssistants,
        favoriteModels = cleanedFavorites,
        searchServiceSelected = clampedSearchSelected,
        textSelectionConfig = textSelectionConfig.copy(actions = cleanedTextSelectionActions),
        displaySetting = displaySetting.normalizeChatPresets(),
    ).migrateLegacyModesToSkills()

    val result = BackupCleanupResult(
        invalidSearchModeCount = invalidSearchModeCount,
        orphanedTagReferences = orphanedTagReferences,
        orphanedModelReferences = orphanedModelReferences,
    )

    return cleanedSettings to result
}

/**
 * Ensures legacy [DisplaySetting.promptPresets] are migrated into a full [ChatPreset]
 * once without losing existing user data, and validates [DisplaySetting.activeChatPresetId].
 */
fun DisplaySetting.normalizeChatPresets(): DisplaySetting {
    val resolvedPresets = if (chatPresets.isEmpty() && promptPresets.isNotEmpty()) {
        val migrated = migrateLegacyPromptPresetsToChatPreset(
            legacyPresets = promptPresets,
            enabledLegacyIds = globalEnabledPromptPresetIds,
        )
        if (migrated != null) listOf(migrated) else emptyList()
    } else {
        chatPresets
    }

    val resolvedActiveId = when {
        activeChatPresetId != null && resolvedPresets.any { it.id == activeChatPresetId } -> activeChatPresetId
        chatPresets.isEmpty() && resolvedPresets.isNotEmpty() && globalEnabledPromptPresetIds.isNotEmpty() -> {
            resolvedPresets.first().id
        }
        else -> null
    }

    return if (resolvedPresets == chatPresets && resolvedActiveId == activeChatPresetId) {
        this
    } else {
        copy(
            chatPresets = resolvedPresets,
            activeChatPresetId = resolvedActiveId,
        )
    }
}

fun DisplaySetting.getActiveChatPreset(conversationOverrideId: String? = null): ChatPreset? {
    val normalized = normalizeChatPresets()
    val targetId = conversationOverrideId ?: normalized.activeChatPresetId ?: return null
    return normalized.chatPresets.firstOrNull { it.id == targetId }
}

/**
 * Returns all enabled global + active preset SillyTavern regex scripts in execution order.
 */
fun DisplaySetting.getActiveRegexRules(
    conversationOverrideId: String? = null,
): List<me.lucid.domchat.data.model.PresetRegexRule> {
    val presetRules = getActiveChatPreset(conversationOverrideId)?.regexes.orEmpty()
    if (globalRegexes.isEmpty() && presetRules.isEmpty()) return emptyList()
    return globalRegexes + presetRules
}
