package me.lucid.domchat.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.lucid.domchat.data.model.LiquidGlassMode
import me.lucid.domchat.ui.context.LocalDisplaySetting
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.domChatBlurEffect
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.frostedGlassSurface
import me.lucid.domchat.ui.theme.liquidGlassSurface

private val MotionPureBlack = Color(0xFF000000)

private val OpticalFadeFromTopBrush = Brush.verticalGradient(
    colors = listOf(
        MotionPureBlack,
        MotionPureBlack.copy(alpha = 0.78f),
        MotionPureBlack.copy(alpha = 0.36f),
        Color.Transparent,
    )
)

private val OpticalFadeFromBottomBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        MotionPureBlack.copy(alpha = 0.36f),
        MotionPureBlack.copy(alpha = 0.78f),
        MotionPureBlack,
    )
)

/**
 * Shared optical gradient fade chin for Settings headers, footers, and popovers.
 * Uses a pure black-to-transparent gradient scrim (without Haze backdrop fallback) so
 * dialogs and pop-overs never show a white frosted bar when scrolling.
 */
@Composable
fun SettingsOpticalFadeEdge(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    fromTop: Boolean = false,
    alpha: Float = 1f,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return
    val brush = if (fromTop) OpticalFadeFromTopBrush else OpticalFadeFromBottomBrush
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { this.alpha = clamped }
            .background(brush)
    )
}

/**
 * Continuous sliding Liquid Glass segmented tab bar: a single specular-bordered glass pill
 * glides smoothly from tab to tab using spring physics instead of snapping borders on/off.
 */
@Composable
fun LiquidGlassSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    fontSize: TextUnit = 12.5.sp,
    containerCornerRadius: Dp = 14.dp,
    thumbCornerRadius: Dp = 11.dp,
    containerColor: Color = MotionPureBlack,
    thumbColor: Color = MotionPureBlack,
    useSubtleHighlightFill: Boolean = false,
    useRealLiquidGlass: Boolean = false,
) {
    if (tabs.isEmpty()) return
    val haptics = rememberPremiumHaptics()
    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val railShape = RoundedCornerShape(containerCornerRadius)
    val pillShape = RoundedCornerShape(thumbCornerRadius)
    val isFrosted = if (useRealLiquidGlass) {
        LocalDisplaySetting.current.liquidGlassMode == LiquidGlassMode.SOFT_FROSTED
    } else {
        false
    }

    val railModifier = if (useRealLiquidGlass) {
        if (isFrosted) {
            modifier
                .fillMaxWidth()
                .frostedGlassSurface(
                    shape = railShape,
                    borderWidth = 0.5.dp,
                    specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                    fillColor = Color.Transparent,
                )
        } else {
            modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = railShape,
                    borderWidth = 0.5.dp,
                    specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                    fillColor = Color.Transparent,
                    glassMode = LiquidGlassMode.BALANCED_BLEND,
                )
        }
    } else {
        modifier
            .fillMaxWidth()
            .clip(railShape)
            .background(containerColor)
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, railShape)
    }

    Box(modifier = railModifier) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(3.dp),
        ) {
            val tabWidth = maxWidth / tabs.size
            val thumbOffsetState = animateDpAsState(
                targetValue = tabWidth * safeIndex,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 190f),
                label = "liquid_glass_tab_thumb_x",
            )

            // Gliding glass pill thumb: placement-phase offset avoids relayout AND keeps
            // real Liquid Glass backdrop coordinates accurate while gliding across tabs.
            val thumbModifier = if (useRealLiquidGlass) {
                val positioned = Modifier
                    .offset { IntOffset(thumbOffsetState.value.roundToPx(), 0) }
                    .width(tabWidth)
                    .fillMaxHeight()
                if (isFrosted) {
                    positioned.frostedGlassSurface(
                        shape = pillShape,
                        borderWidth = 1.dp,
                        specularBrush = LiquidGlassTokens.SpecularBorderBrush,
                        fillColor = Color.Transparent,
                    )
                } else {
                    positioned.liquidGlassSurface(
                        shape = pillShape,
                        borderWidth = 1.dp,
                        specularBrush = LiquidGlassTokens.SpecularBorderBrush,
                        fillColor = Color.Transparent,
                        glassMode = LiquidGlassMode.BALANCED_BLEND,
                    )
                }
            } else {
                Modifier
                    .graphicsLayer { translationX = thumbOffsetState.value.toPx() }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(
                        if (useSubtleHighlightFill) Color.White.copy(alpha = 0.14f) else thumbColor
                    )
                    .border(
                        width = 0.9.dp,
                        brush = LiquidGlassTokens.SpecularBorderBrush,
                        shape = pillShape,
                    )
            }
            Box(modifier = thumbModifier)

            // Tab labels layered cleanly above the gliding thumb
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, label ->
                    val isSelected = idx == safeIndex
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                        animationSpec = tween(320),
                        label = "tab_label_color_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!isSelected) {
                                    haptics.perform(HapticPattern.Pop)
                                    onSelect(idx)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = fontSize,
                            lineHeight = (fontSize.value + 2f).sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vertical odometer counter: smoothly slides digits up when increasing and down when decreasing.
 */
@Composable
fun RollingCounterText(
    count: Int,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { it.toString() },
    style: TextStyle = androidx.compose.material3.LocalTextStyle.current.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = Color.White,
    ),
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            val increasing = targetState >= initialState
            (slideInVertically(spring(dampingRatio = 0.86f, stiffness = 220f)) { if (increasing) it / 2 else -it / 2 } +
                fadeIn(tween(280))) togetherWith
                (slideOutVertically(spring(dampingRatio = 0.88f, stiffness = 240f)) { if (increasing) -it / 2 else it / 2 } +
                    fadeOut(tween(220)))
        },
        label = "rolling_counter_text",
        modifier = modifier,
    ) { target ->
        Text(
            text = formatter(target),
            style = style,
            maxLines = 1,
        )
    }
}

/**
 * Smoothly draws a crisp rounded checkmark path from 0% to 100% stroke trim.
 */
@Composable
fun AnimatedCheckmarkPath(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    strokeWidth: Dp = 2.2.dp,
    durationMs: Int = 520,
) {
    val progress = remember { Animatable(0f) }
    val reusablePath = remember { Path() }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
    }
    Canvas(modifier = modifier) {
        val p = progress.value
        if (p <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val start = Offset(w * 0.18f, h * 0.54f)
        val mid = Offset(w * 0.41f, h * 0.76f)
        val end = Offset(w * 0.84f, h * 0.26f)

        val firstSeg = (p / 0.42f).coerceIn(0f, 1f)
        val secondSeg = ((p - 0.42f) / 0.58f).coerceIn(0f, 1f)

        reusablePath.rewind()
        reusablePath.moveTo(start.x, start.y)
        reusablePath.lineTo(
            start.x + (mid.x - start.x) * firstSeg,
            start.y + (mid.y - start.y) * firstSeg,
        )
        if (secondSeg > 0f) {
            reusablePath.lineTo(
                mid.x + (end.x - mid.x) * secondSeg,
                mid.y + (end.y - mid.y) * secondSeg,
            )
        }
        drawPath(
            path = reusablePath,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/**
 * Thin rotating specular ring ideal for Send->Stop generation border, thinking halos, and sync icons.
 * Zero recompositions and zero Brush allocations at 60/120Hz (angle read exclusively in graphicsLayer).
 */
@Composable
fun OrbitalStatusRing(
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 1.5.dp,
    color: Color = Color.White,
    durationMs: Int = 1650,
) {
    val infinite = rememberInfiniteTransition(label = "orbital_status_ring")
    val angleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbital_ring_angle",
    )
    val sweepBrush = remember(color) {
        Brush.sweepGradient(
            colors = listOf(
                color.copy(alpha = 0.95f),
                color.copy(alpha = 0.35f),
                Color.Transparent,
                Color.Transparent,
                color.copy(alpha = 0.70f),
            )
        )
    }
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = angleState.value }
            .border(
                width = strokeWidth,
                brush = sweepBrush,
                shape = CircleShape,
            )
    )
}

/**
 * One-shot diagonal specular white light sweep drawn on top of any card/pill whenever [triggerKey] changes.
 */
fun Modifier.specularSweepOnTrigger(
    triggerKey: Any?,
    tint: Color = Color.White,
    peakAlpha: Float = 0.16f,
    durationMs: Int = 780,
): Modifier = composed {
    val progress = remember { Animatable(2f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(triggerKey) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (triggerKey != null && triggerKey != false) {
            progress.snapTo(-0.55f)
            progress.animateTo(
                targetValue = 1.75f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            )
        }
    }
    this.drawWithContent {
        drawContent()
        val p = progress.value
        if (p in -0.5f..1.7f) {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val cx = p * w
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = peakAlpha * 0.28f),
                        tint.copy(alpha = peakAlpha),
                        tint.copy(alpha = peakAlpha * 0.28f),
                        Color.Transparent,
                    ),
                    start = Offset(cx - w * 0.32f, 0f),
                    end = Offset(cx + w * 0.32f, h),
                )
            )
        }
    }
}
