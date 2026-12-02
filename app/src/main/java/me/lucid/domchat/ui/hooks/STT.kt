package me.lucid.domchat.ui.hooks

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.lucid.asr.ASRController
import me.lucid.ai.provider.ProviderSetting
import me.lucid.ai.provider.Model
import me.lucid.asr.ASRState
import me.lucid.asr.providers.OpenAICompatibleASRController
import me.lucid.asr.local.SherpaModelStore
import me.lucid.asr.local.SherpaSttRuntime
import me.lucid.asr.providers.SherpaASRController
import me.lucid.common.inference.LocalInferenceManager
import me.lucid.domchat.data.datastore.SettingsStore
import okhttp3.OkHttpClient
import org.koin.compose.koinInject
import me.lucid.ai.provider.ModelType

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@Composable
fun rememberCustomSttState(): CustomSttState {
    val context = LocalContext.current
    val settingsStore = koinInject<SettingsStore>()
    val initialSttPair = remember(settingsStore) {
        val s = settingsStore.settingsFlow.value
        val id = s.sttModelId
        val p = if (id != null) s.providers.firstOrNull { it.models.any { m -> m.id == id } } else null
        val m = p?.models?.firstOrNull { it.id == id }
        p to m
    }
    val sttPairFlow = remember(settingsStore) {
        settingsStore.settingsFlow
            .map { s ->
                val id = s.sttModelId
                val p = if (id != null) s.providers.firstOrNull { it.models.any { m -> m.id == id } } else null
                val m = p?.models?.firstOrNull { it.id == id }
                p to m
            }
            .distinctUntilChanged()
    }
    val sttPair by sttPairFlow.collectAsStateWithLifecycle(initialValue = initialSttPair)
    val (provider, model) = sttPair

    val sttState = remember {
        CustomSttStateImpl(context.applicationContext)
    }

    DisposableEffect(provider, model) {
        sttState.updateProvider(provider, model)
        onDispose { }
    }

    DisposableEffect(sttState) {
        onDispose {
            sttState.cleanup()
        }
    }

    return sttState
}

interface CustomSttState {
    val state: StateFlow<ASRState>
    fun start(onTranscriptChange: (String) -> Unit)
    fun stop()
    fun clearError()
    fun cleanup()
}

private class CustomSttStateImpl(
    private val context: Context,
) : CustomSttState, KoinComponent {
    private val httpClient: OkHttpClient by inject()
    private val sherpaStore: SherpaModelStore by inject()
    private val sherpaRuntime: SherpaSttRuntime by inject()
    private val inferenceManager: LocalInferenceManager by inject()
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate)
    private var controller: ASRController? = null
    private var controllerJob: kotlinx.coroutines.Job? = null
    
    private val _state = MutableStateFlow(ASRState())
    override val state: StateFlow<ASRState> = _state.asStateFlow()

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setAcceptsDelayedFocusGain(false)
        .build()

    fun updateProvider(provider: ProviderSetting?, model: Model?) {
        controllerJob?.cancel()
        controller?.dispose()
        
        val newController = if (provider != null && model != null) {
            createController(provider, model)
        } else null
        controller = newController
        
        if (newController == null) {
            _state.value = ASRState()
        } else {
            controllerJob = scope.launch {
                newController.state.collect { 
                    _state.value = it 
                }
            }
        }
    }

    override fun start(onTranscriptChange: (String) -> Unit) {
        val controller = controller
        if (controller != null && controller.needsAudioFocus) {
            val result = audioManager.requestAudioFocus(audioFocusRequest)
            if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        }
        controller?.start(onTranscriptChange)
    }

    override fun stop() {
        controller?.stop()
        if (controller?.needsAudioFocus == true) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
        }
    }

    override fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    override fun cleanup() {
        controllerJob?.cancel()
        controller?.dispose()
        controller = null
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
        scope.cancel()
    }

    private fun createController(provider: ProviderSetting, model: Model): ASRController? {
        if (model.type == ModelType.STT) {
            return when (provider) {
                is ProviderSetting.OpenAI -> OpenAICompatibleASRController(context, httpClient, provider, model)
                is ProviderSetting.LiteRtLocal -> SherpaASRController(
                    context = context,
                    modelId = model.modelId,
                    store = sherpaStore,
                    runtime = sherpaRuntime,
                    inferenceManager = inferenceManager,
                )
                else -> null
            }
        }
        return null
    }
}
