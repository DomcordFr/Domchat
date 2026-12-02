package me.lucid.domchat.ui.components.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.lucid.domchat.R
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.motion.specularSweepOnTrigger
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import me.lucid.domchat.ui.theme.LocalDarkMode
import kotlin.uuid.Uuid

/**
 * Toast types with associated colors and icons
 */
enum class ToastType {
    Normal,
    Success,
    Info,
    Warning,
    Error
}

data class ToastAction(
    val label: String,
    val onClick: () -> Unit
)

/**
 * A single toast data class
 */
data class Toast(
    val id: Any = Uuid.random(),
    val message: String,
    val type: ToastType = ToastType.Normal,
    val duration: Long = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
    val action: ToastAction? = null
)

/**
 * State holder for the app toaster
 */
@Stable
class AppToasterState {
    private val _toasts = mutableStateListOf<Toast>()
    val toasts: List<Toast> get() = _toasts
    
    companion object {
        private const val MAX_VISIBLE_TOASTS = 4
    }
    
    private fun trimOldestIfNeeded() {
        while (_toasts.size > MAX_VISIBLE_TOASTS) {
            _toasts.removeAt(0)
        }
    }

    fun show(
        message: String,
        type: ToastType = ToastType.Normal,
        duration: Long = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
        action: ToastAction? = null
    ): Toast {
        val toast = Toast(message = message, type = type, duration = duration, action = action)
        _toasts.add(toast)
        trimOldestIfNeeded()
        return toast
    }

    fun show(
        message: String,
        type: ToastType = ToastType.Normal,
        duration: kotlin.time.Duration,
        action: ToastAction? = null
    ): Toast {
        return show(message = message, type = type, duration = duration.inWholeMilliseconds, action = action)
    }

    fun show(toast: Toast) {
        _toasts.add(toast)
        trimOldestIfNeeded()
    }

    fun dismiss(toast: Toast) {
        _toasts.remove(toast)
    }

    fun dismiss(id: Any) {
        _toasts.removeAll { it.id == id }
    }

    fun dismissAll() {
        _toasts.clear()
    }
}

@Composable
fun rememberAppToasterState(): AppToasterState {
    return remember { AppToasterState() }
}

/**
 * Host composable that displays toasts
 */
@Composable
fun AppToasterHost(
    state: AppToasterState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(
                items = state.toasts,
                key = { it.id }
            ) { toast ->
                AppToastItem(
                    toast = toast,
                    onDismiss = { state.dismiss(toast) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        fadeOutSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                )
            }
        }
    }
}

@Composable
private fun AppToastItem(
    toast: Toast,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    val density = LocalDensity.current
    
    // Physics parameters
    val dragFriction = 0.7f
    val unlockThresholdPx = with(density) { 80.dp.toPx() }
    val screenWidthPx = with(density) { 800.dp.toPx() }
    
    // Dynamic Island pill animation state
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(-120f) } // Start tucked cleanly above status bar
    val scaleXAnim = remember { Animatable(0.72f) }
    val scaleYAnim = remember { Animatable(0.84f) }
    val alpha = remember { Animatable(0f) }
    var isUnlocked by remember { mutableStateOf(false) }
    var isFlying by remember { mutableStateOf(false) }
    var isDismissed by remember { mutableStateOf(false) }

    // Entry animation: Slow, silky Dynamic Island horizontal bloom + vertical spring settle
    LaunchedEffect(Unit) {
        launch { offsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 200f)) }
        launch { scaleXAnim.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 190f)) }
        launch { scaleYAnim.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 210f)) }
        launch { alpha.animateTo(1f, spring(dampingRatio = 0.92f, stiffness = 240f)) }
    }

    val dismissWithAnimation = {
        if (!isFlying && !isDismissed) {
            scope.launch {
                launch { offsetY.animateTo(-120f, spring(dampingRatio = 0.92f, stiffness = 260f)) }
                launch { scaleXAnim.animateTo(0.74f, spring(dampingRatio = 0.92f, stiffness = 260f)) }
                launch { scaleYAnim.animateTo(0.84f, spring(dampingRatio = 0.92f, stiffness = 260f)) }
                launch { alpha.animateTo(0f, spring(dampingRatio = 1f, stiffness = 280f)) }
                delay(320)
                isDismissed = true
                onDismiss()
            }
        }
        Unit
    }

    // Auto-dismiss after duration
    LaunchedEffect(toast) {
        if (toast.duration > 0) {
            delay(toast.duration)
            dismissWithAnimation()
        }
    }
    
    // Handle swipe dismissal - fly off to the side
    fun swipeOff(direction: Float) {
        if (isFlying || isDismissed) return
        isFlying = true
        haptics.perform(HapticPattern.Pop)
        scope.launch {
            // Fly horizontally off screen - fast
            launch { 
                offsetX.animateTo(
                    direction * screenWidthPx,
                    spring(dampingRatio = 0.8f, stiffness = 400f)
                )
            }
            launch { alpha.animateTo(0f, spring(dampingRatio = 1f, stiffness = 300f)) }
            delay(250)
            isDismissed = true
            onDismiss()
        }
    }

    if (!isDismissed) {
        Box(
            modifier = modifier
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .graphicsLayer {
                    scaleX = scaleXAnim.value
                    scaleY = scaleYAnim.value
                    this.alpha = alpha.value
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { },
                        onDragEnd = {
                            scope.launch {
                                if (offsetX.value.absoluteValue > unlockThresholdPx) {
                                    val direction = if (offsetX.value > 0) 1f else -1f
                                    swipeOff(direction)
                                } else {
                                    if (isUnlocked) {
                                        haptics.perform(HapticPattern.Thud)
                                        isUnlocked = false
                                    }
                                    offsetX.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.55f, stiffness = 200f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.6f))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val currentOffset = offsetX.value
                            val newOffset = (currentOffset + dragAmount * dragFriction)
                                .coerceIn(-screenWidthPx * 0.5f, screenWidthPx * 0.5f)
                            
                            scope.launch { offsetX.snapTo(newOffset) }
                            
                            val wasUnderThreshold = currentOffset.absoluteValue < unlockThresholdPx
                            val isOverThreshold = newOffset.absoluteValue >= unlockThresholdPx
                            
                            if (wasUnderThreshold && isOverThreshold && !isUnlocked) {
                                haptics.perform(HapticPattern.Pop)
                                isUnlocked = true
                            } else if (!wasUnderThreshold && !isOverThreshold && isUnlocked) {
                                haptics.perform(HapticPattern.Tick)
                                isUnlocked = false
                            }
                        }
                    )
                }
        ) {
            ToastContent(
                toast = toast,
                onDismiss = dismissWithAnimation
            )
        }
    }
}

@Composable
private fun ToastContent(
    toast: Toast,
    onDismiss: () -> Unit
) {
    val isRestartToast = toast.message.contains("restart", ignoreCase = true) ||
                         toast.action?.label?.contains("restart", ignoreCase = true) == true
    val (containerColor, defaultContentColor, icon) = getToastColors(toast.type)
    val contentColor = if (isRestartToast) Color(0xFF34C759) else defaultContentColor
    var isExpanded by remember { mutableStateOf(false) }
    val isLongMessage = toast.message.length > 80

    var sweepTrigger by remember(toast.id) { mutableStateOf(false) }
    LaunchedEffect(toast.id) {
        delay(90)
        sweepTrigger = true
    }

    val pillShape = if (isExpanded) RoundedCornerShape(22.dp) else RoundedCornerShape(26.dp)
    Surface(
        shape = pillShape,
        color = Color(0xFF000000),
        contentColor = contentColor,
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 0.5.dp,
            brush = me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 340f
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .specularSweepOnTrigger(
                    triggerKey = sweepTrigger,
                    tint = Color.White,
                    peakAlpha = 0.12f,
                    durationMs = 520,
                )
        ) {
        Row(
            modifier = Modifier.padding(
                start = 18.dp,
                end = if (isLongMessage && !isExpanded) 10.dp else 18.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
            verticalAlignment = if (isExpanded) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // Animated checkmark draw for Success, crisp icon otherwise
            if (toast.type == ToastType.Success) {
                me.lucid.domchat.ui.motion.AnimatedCheckmarkPath(
                    modifier = Modifier.size(18.dp),
                    color = contentColor,
                    strokeWidth = 2.2.dp,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = contentColor
                )
            }

            // Message
            Text(
                text = toast.message,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                modifier = Modifier.weight(1f),
                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )

            // Action Button
            if (toast.action != null) {
                TextButton(
                    onClick = {
                        toast.action.onClick()
                        onDismiss()
                    },
                    modifier = Modifier.height(32.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        text = toast.action.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor
                    )
                }
            }
            
            // Expand button for long messages
            if (isLongMessage && !isExpanded) {
                Surface(
                    onClick = { isExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    color = contentColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = stringResource(R.string.a11y_show_more),
                            modifier = Modifier.size(18.dp),
                            tint = contentColor
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun getToastColors(type: ToastType): Triple<Color, Color, ImageVector?> {
    // Dark glassy toast plates: near-black solid-ish fill + colored accents on top.
    val base = Color(0xFF000000)
    return when (type) {
        ToastType.Normal -> if(LocalDarkMode.current) {
            Triple(
                base,
                Color(0xFFF2F2F7),
                null
            )
        } else {
            Triple(
                base,
                Color(0xFFF2F2F7),
                null
            )
        }
        ToastType.Success -> Triple(
            base,
            Color(0xFF34D399),
            Icons.Default.CheckCircle
        )
        ToastType.Info -> Triple(
            base,
            Color(0xFF93C5FD),
            Icons.Default.Info
        )
        ToastType.Warning -> Triple(
            base,
            Color(0xFFFFD479),
            Icons.Default.Warning
        )
        ToastType.Error -> Triple(
            base,
            Color(0xFFFF6B6B),
            Icons.Default.Error
        )
    }
}

