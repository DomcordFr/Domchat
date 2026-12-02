package me.lucid.domchat.ui.hooks

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.lucid.tts.model.PlaybackState
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.datastore.getEffectiveTTSProvider
import me.lucid.domchat.utils.stripMarkdown
import me.lucid.tts.model.TTSResponse
import me.lucid.tts.provider.TTSProviderSetting
import me.lucid.tts.provider.android.TTSManager
import me.lucid.tts.controller.TtsController
import me.lucid.tts.controller.AudioPlayer
import org.koin.compose.koinInject
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val TAG = "TTS"

/**
 * Composable function to remember and manage custom TTS state.
 * Uses user-configured TTS providers instead of system TTS.
 */
@Composable
fun rememberCustomTtsState(): CustomTtsState {
    val context = LocalContext.current
    val settingsStore = koinInject<SettingsStore>()
    val initialProvider = remember(settingsStore) {
        settingsStore.settingsFlow.value.getEffectiveTTSProvider()
    }
    val providerFlow = remember(settingsStore) {
        settingsStore.settingsFlow
            .map { it.getEffectiveTTSProvider() }
            .distinctUntilChanged()
    }
    val effectiveProvider by providerFlow.collectAsStateWithLifecycle(initialValue = initialProvider)

    // Remember the CustomTtsState instance across recompositions
    val ttsState = remember {
        CustomTtsStateImpl(
            context = context.applicationContext,
            settingsStore = settingsStore
        )
    }

    // Update the provider when settings change (deferred without initializing ExoPlayer/OkHttp on Frame 1)
    DisposableEffect(effectiveProvider) {
        ttsState.updateProvider(effectiveProvider)
        onDispose { }
    }

    // Cleanup resources when the state is disposed
    DisposableEffect(ttsState) {
        onDispose {
            ttsState.cleanup()
        }
    }

    return ttsState
}

/**
 * Interface defining the public API of our custom TTS state holder.
 */
interface CustomTtsState {
    /** Flow indicating if the TTS provider is available and ready. */
    val isAvailable: StateFlow<Boolean>

    /** Flow indicating if the TTS is currently speaking. */
    val isSpeaking: StateFlow<Boolean>

    /** Flow holding any error message. */
    val error: StateFlow<String?>

    /** Flow indicating current chunk being processed (index) */
    val currentChunk: StateFlow<Int>

    /** Flow indicating total chunks in queue */
    val totalChunks: StateFlow<Int>

    /** Unified playback state (status, position, duration, speed, etc.) */
    val playbackState: StateFlow<PlaybackState>

    /**
     * Speaks the given text using the selected TTS provider.
     * Long texts will be automatically chunked and queued.
     */
    fun speak(text: String, flushCalled: Boolean = true, overrideSetting: TTSProviderSetting? = null)

    /** Stops the current speech and clears the queue. */
    fun stop()

    /** Pauses the current playback. */
    fun pause()

    /** Resumes the paused playback. */
    fun resume()

    /** Skips to the next chunk in the queue. */
    fun skipNext()

    /** Fast forward current playback by [ms]. */
    fun fastForward(ms: Long = 5_000)

    /** Set playback [speed]. */
    fun setSpeed(speed: Float)

    /** Cleanup resources. */
    fun cleanup()
}

/**
 * Internal implementation of CustomTtsState.
 */
private class CustomTtsStateImpl(
    private val context: Context,
    private val settingsStore: SettingsStore
) : CustomTtsState, KoinComponent {

    private val ttsManager by inject<TTSManager>()
    private var pendingProvider: TTSProviderSetting? = null
    private val controllerLazy = lazy {
        TtsController(ttsManager, AudioPlayer(context)).also { ctrl ->
            ctrl.setProvider(pendingProvider)
        }
    }
    private val controller: TtsController get() = controllerLazy.value

    private val idleAvailable = MutableStateFlow(false)
    private val idleSpeaking = MutableStateFlow(false)
    private val idleError = MutableStateFlow<String?>(null)
    private val idleInt = MutableStateFlow(0)
    private val idlePlayback = MutableStateFlow(PlaybackState())
    private val filterRegexCache = android.util.LruCache<String, Regex>(32)

    override val isAvailable: StateFlow<Boolean>
        get() = if (controllerLazy.isInitialized()) controller.isAvailable else idleAvailable
    override val isSpeaking: StateFlow<Boolean>
        get() = if (controllerLazy.isInitialized()) controller.isSpeaking else idleSpeaking
    override val error: StateFlow<String?>
        get() = if (controllerLazy.isInitialized()) controller.error else idleError
    override val currentChunk: StateFlow<Int>
        get() = if (controllerLazy.isInitialized()) controller.currentChunk else idleInt
    override val totalChunks: StateFlow<Int>
        get() = if (controllerLazy.isInitialized()) controller.totalChunks else idleInt
    override val playbackState: StateFlow<PlaybackState>
        get() = if (controllerLazy.isInitialized()) controller.playbackState else idlePlayback

    fun updateProvider(provider: TTSProviderSetting?) {
        pendingProvider = provider
        idleAvailable.value = provider != null
        if (controllerLazy.isInitialized()) {
            controller.setProvider(provider)
        }
    }

    override fun speak(text: String, flushCalled: Boolean, overrideSetting: TTSProviderSetting?) {
        // Apply TTS filters FIRST (before markdown stripping), so patterns like * can match
        val filtered = applyTtsTextFilters(text)
        val processed = filtered.stripMarkdown()
        
        if (processed.isBlank()) {
            Log.d(TAG, "Text fully filtered, nothing to speak")
            return
        }
        
        if (overrideSetting != null) {
            controller.speakWithProvider(processed, overrideSetting, flushCalled)
        } else {
            controller.speak(processed, flushCalled)
        }
    }
    
    /**
     * Apply TTS text filter rules to the text.
     * - SKIP rules: Remove text matching the pattern
     * - ONLY_READ rules: Extract only text matching the pattern
     */
    private fun applyTtsTextFilters(text: String): String {
        val settings = settingsStore.settingsFlow.value
        val rules = settings.displaySetting.ttsTextFilterRules.filter { it.enabled }
        
        if (rules.isEmpty()) return text
        
        var result = text
        
        // Check for ONLY_READ rules first (they take precedence)
        val onlyReadRules = rules.filter { it.mode == me.lucid.domchat.data.datastore.TtsFilterMode.ONLY_READ }
        if (onlyReadRules.isNotEmpty()) {
            // Extract only matched content from ONLY_READ rules
            val extracted = StringBuilder()
            for (rule in onlyReadRules) {
                val cacheKey = "only:${rule.pattern}"
                val regex = filterRegexCache.get(cacheKey) ?: Regex("${Regex.escape(rule.pattern)}(.+?)${Regex.escape(rule.pattern)}").also {
                    filterRegexCache.put(cacheKey, it)
                }
                val matches = regex.findAll(result)
                for (match in matches) {
                    if (extracted.isNotEmpty()) extracted.append(" ")
                    extracted.append(match.groupValues[1])
                }
            }
            result = extracted.toString()
        }
        
        // Apply SKIP rules
        val skipRules = rules.filter { it.mode == me.lucid.domchat.data.datastore.TtsFilterMode.SKIP }
        for (rule in skipRules) {
            val cacheKey = "skip:${rule.pattern}"
            val regex = filterRegexCache.get(cacheKey) ?: Regex("${Regex.escape(rule.pattern)}.+?${Regex.escape(rule.pattern)}").also {
                filterRegexCache.put(cacheKey, it)
            }
            result = result.replace(regex, "")
        }
        
        return result.trim()
    }

    override fun stop() {
        if (controllerLazy.isInitialized()) controller.stop()
    }

    override fun pause() {
        if (controllerLazy.isInitialized()) {
            controller.pause()
            Log.d("CustomTtsState", "TTS paused")
        }
    }

    override fun resume() {
        if (controllerLazy.isInitialized()) {
            controller.resume()
            Log.d("CustomTtsState", "TTS resumed")
        }
    }

    override fun skipNext() {
        if (controllerLazy.isInitialized()) controller.skipNext()
    }

    override fun fastForward(ms: Long) {
        if (controllerLazy.isInitialized()) controller.fastForward(ms)
    }

    override fun setSpeed(speed: Float) {
        if (controllerLazy.isInitialized()) controller.setSpeed(speed)
    }

    override fun cleanup() {
        if (controllerLazy.isInitialized()) controller.dispose()
    }
}
