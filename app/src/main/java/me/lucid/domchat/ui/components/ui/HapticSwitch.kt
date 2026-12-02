package me.lucid.domchat.ui.components.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.theme.LiquidGlassTokens

/**
 * Wide pure-black AMOLED Liquid Glass Settings Toggle (`HapticSwitch`):
 * - Wide 56dp x 28dp pure-black capsule with glassy hairline border (bright specular sheen when ON)
 * - Crisp pure-white sliding pill thumb with mid-travel liquid horizontal stretch (`sin(pi * t)`)
 * - Full Compose Switch semantics so accessibility and UI tests work seamlessly.
 */
@Composable
fun HapticSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors()
) {
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()

    val trackWidthDp = 56.dp
    val trackHeightDp = 28.dp
    val thumbWidthDp = 30.dp
    val thumbHeightDp = 22.dp
    val paddingDp = 3.dp
    val travelPx = with(density) { (trackWidthDp - thumbWidthDp - paddingDp * 2).toPx() }
    val padPx = with(density) { paddingDp.toPx() }

    val fractionAnim = remember { Animatable(if (checked) 1f else 0f) }
    val pressAnim = remember { Animatable(0f) }

    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (fractionAnim.targetValue != target) {
            fractionAnim.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 230f),
            )
        }
    }

    Box(
        modifier = modifier
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (!enabled) disabled()
                onClick {
                    if (enabled && onCheckedChange != null) {
                        haptics.perform(HapticPattern.Pop)
                        onCheckedChange(!checked)
                        true
                    } else false
                }
            }
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.pointerInput(enabled) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            scope.launch {
                                pressAnim.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 460f))
                            }
                            val up = try {
                                waitForUpOrCancellation()
                            } finally {
                                scope.launch {
                                    pressAnim.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = 360f))
                                }
                            }
                            if (up != null) {
                                up.consume()
                                haptics.perform(HapticPattern.Pop)
                                currentOnCheckedChange?.invoke(!currentChecked)
                            }
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Pure-black glassy track both OFF and ON with enhanced elastic recoil
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val fClamped = fractionAnim.value.coerceIn(0f, 1f)
                    val press = pressAnim.value.coerceIn(0f, 1f)
                    val midTravel = kotlin.math.sin(fClamped * kotlin.math.PI).toFloat()
                    scaleX = 1f + 0.055f * press + 0.04f * midTravel
                    scaleY = 1f - 0.032f * midTravel + 0.025f * press
                }
                .size(trackWidthDp, trackHeightDp)
                .clip(CircleShape)
                .background(Color(0xFF000000))
                .border(
                    width = if (checked) 0.9.dp else 0.6.dp,
                    brush = if (checked) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                    shape = CircleShape,
                )
        )

        // Wide pure-white thumb with enhanced Cupertino liquid stretch, spring overshoot & landing squash
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val rawF = fractionAnim.value
                    val fClamped = rawF.coerceIn(0f, 1f)
                    val overshoot = kotlin.math.abs(rawF - fClamped)
                    val press = pressAnim.value.coerceIn(0f, 1f)
                    val midTravel = kotlin.math.sin(fClamped * kotlin.math.PI).toFloat()
                    val dir = if (isLtr) 1f else -1f
                    translationX = dir * (padPx + travelPx * rawF.coerceIn(-0.10f, 1.10f))
                    scaleX = (1f + 0.44f * midTravel + 0.28f * press - 0.26f * overshoot).coerceIn(0.84f, 1.54f)
                    scaleY = (1f - 0.17f * midTravel + 0.09f * press + 0.22f * overshoot).coerceIn(0.78f, 1.22f)
                    alpha = if (enabled) (0.76f + 0.24f * fClamped) else 0.35f
                }
                .size(thumbWidthDp, thumbHeightDp)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .border(0.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            thumbContent?.invoke()
        }
    }
}
