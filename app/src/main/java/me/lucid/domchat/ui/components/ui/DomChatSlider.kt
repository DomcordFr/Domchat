package me.lucid.domchat.ui.components.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import me.lucid.domchat.data.model.LiquidGlassMode
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.liquidGlassSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * When true, [DomChatSlider] and [LivingLiquidBudgetBar] render their unfilled vessel with
 * translucent Liquid Glass refraction/sheen instead of a solid AMOLED black container.
 */
val LocalLiquidGlassSlider = compositionLocalOf { false }

private data class LiquidParticle(
    var x: Float,
    var y: Float,
    val radiusDp: Float,
    val vy: Float,
    val vx: Float,
    val alpha: Float,
    val phase: Float,
)

private fun createLiquidParticles(count: Int): Array<LiquidParticle> =
    Array(count) { i ->
        // Deterministic pseudo-random spread so particles start balanced with zero Random object churn
        val seed1 = ((i * 73 + 19) % 100) / 100f
        val seed2 = ((i * 41 + 53) % 100) / 100f
        val seed3 = ((i * 29 + 11) % 100) / 100f
        LiquidParticle(
            x = seed1,
            y = seed2,
            radiusDp = 0.6f + seed3 * 0.85f,
            vy = 0.045f + seed2 * 0.085f,
            vx = (seed1 - 0.5f) * 0.032f,
            alpha = 0.30f + seed3 * 0.50f,
            phase = seed1 * (2f * PI.toFloat()),
        )
    }

private fun traceGushyWavePath(
    path: Path,
    leftX: Float,
    frontX: Float,
    width: Float,
    height: Float,
    phase: Float,
    totalAmpPx: Float,
    sloshTiltPx: Float,
    bellyLagPx: Float,
    phaseShift: Float,
    ampScale: Float,
    tiltScale: Float,
    strokePathOut: Path? = null,
) {
    path.reset()
    strokePathOut?.reset()
    val steps = 20
    path.moveTo(leftX, 0f)
    for (i in 0..steps) {
        val t = i.toFloat() / steps.toFloat()
        val y = t * height
        val wallGrip = sin(t * PI.toFloat())
        val meniscusCurl = (1f - wallGrip) * (totalAmpPx * 0.85f).coerceAtMost(5.5f)
        val bellySurge = wallGrip * bellyLagPx
        val swell1 = sin(t * PI.toFloat() * 1.65f + phase + phaseShift) * totalAmpPx * ampScale * (0.25f + 0.75f * wallGrip)
        val swell2 = cos(t * PI.toFloat() * 2.6f - phase * 0.55f + phaseShift) * totalAmpPx * 0.28f * wallGrip
        val x = (frontX + sloshTiltPx * (t - 0.5f) * tiltScale + bellySurge + meniscusCurl + swell1 + swell2)
            .coerceIn(leftX, width)
        path.lineTo(x, y)
        if (strokePathOut != null) {
            if (i == 0) strokePathOut.moveTo(x, y) else strokePathOut.lineTo(x, y)
        }
    }
    path.lineTo(leftX, height)
    path.close()
}

/**
 * The app-wide Liquid Tank Slider (v4):
 * - Deep AMOLED obsidian glass container that smoothly lifts and expands while dragging
 * - Thick, syrupy grey-to-white (or tinted) liquid fill with wall-clinging meniscus physics
 * - Sweeping diagonal shimmer, drifting caustic glow, and tiny suspended micro-particles
 * - Optional internal [label] and [valueText] that smoothly feather between soft white on empty
 *   glass and non-harsh charcoal over the liquid
 * - Throttled (~30fps) ambient rest motion that boosts immediately to display refresh rate on drag
 */
@Composable
fun DomChatSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    stickyPoints: List<Float> = emptyList(),
    onValueChangeFinished: (() -> Unit)? = null,
    activeTrackColorOverride: Color? = null,
    thumbColorOverride: Color? = null,
    label: String? = null,
    valueText: String? = null,
    glassSurface: Boolean = LocalLiquidGlassSlider.current,
) {
    val haptics = rememberPremiumHaptics()
    val displaySetting = me.lucid.domchat.ui.context.LocalDisplaySetting.current

    val rangeSpan = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val snapThreshold = rangeSpan * 0.032f
    val stepCount = if (steps > 0) steps + 1 else 20
    val stepSize = rangeSpan / stepCount.toFloat()

    val targetFraction = ((value - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
    val latestTargetFraction by rememberUpdatedState(targetFraction)

    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var badgeSizePx by remember { mutableStateOf(IntSize.Zero) }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)
    val latestSteps by rememberUpdatedState(steps)
    val latestSticky by rememberUpdatedState(stickyPoints)

    var lastHapticBucket by remember(valueRange, steps) {
        val initialBucket = if (stepSize > 0f) {
            ((value - valueRange.start) / stepSize).roundToInt().toFloat()
        } else 0f
        mutableFloatStateOf(initialBucket)
    }
    var wasSnappedToSticky by remember { mutableStateOf(false) }

    // Physics state
    var springFraction by remember { mutableFloatStateOf(targetFraction) }
    var springVel by remember { mutableFloatStateOf(0f) }
    var lastSpringFraction by remember { mutableFloatStateOf(targetFraction) }
    var sloshAngle by remember { mutableFloatStateOf(0f) }
    var sloshVel by remember { mutableFloatStateOf(0f) }
    var badgeTiltDeg by remember { mutableFloatStateOf(0f) }
    var wavePhase by remember { mutableFloatStateOf(1.2f) }
    var ambientPhase by remember { mutableFloatStateOf(0.4f) }
    var shimmerPhase by remember { mutableFloatStateOf(0.2f) }
    var waveAmp by remember { mutableFloatStateOf(0f) }
    var snapFlash by remember { mutableFloatStateOf(0f) }

    val particles = remember { createLiquidParticles(40) }
    val backPath = remember { Path() }
    val mainPath = remember { Path() }
    val rimPath = remember { Path() }

    val liftProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 210f),
        label = "liquid_slider_lift",
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
        label = "liquid_slider_badge_alpha",
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "liquid_slider_badge_scale",
    )

    // Throttled calm ambient clock (~30fps at rest, full refresh rate during interaction)
    var frameTick by remember { mutableLongStateOf(0L) }
    var lastGoalFraction by remember { mutableFloatStateOf(targetFraction) }
    LaunchedEffect(Unit) {
        var lastNs = 0L
        var lastAmbientDrawNs = 0L
        while (isActive) {
            withFrameMillis { nowMs ->
                val nowNs = nowMs * 1_000_000L
                val goalFraction = latestTargetFraction
                if (abs(goalFraction - lastGoalFraction) > 0.015f) {
                    val jump = abs(goalFraction - lastGoalFraction)
                    waveAmp = maxOf(waveAmp, (jump * 2.2f).coerceIn(0.25f, 1.0f))
                    lastGoalFraction = goalFraction
                }
                val activeMotion = isDragging ||
                    abs(goalFraction - springFraction) > 0.002f ||
                    abs(springVel) > 0.004f ||
                    waveAmp > 0.04f ||
                    abs(sloshAngle) > 0.01f ||
                    abs(badgeTiltDeg) > 0.1f ||
                    snapFlash > 0.03f

                if (lastNs == 0L) {
                    lastNs = nowNs
                    lastAmbientDrawNs = nowNs
                    return@withFrameMillis
                }
                val elapsedNs = nowNs - lastNs
                // Throttle calm idle loop to ~30fps (32ms) to preserve battery & GPU headroom
                if (!activeMotion && (nowNs - lastAmbientDrawNs) < 32_000_000L) {
                    return@withFrameMillis
                }
                lastAmbientDrawNs = nowNs
                lastNs = nowNs

                val dt = (elapsedNs / 1_000_000_000f).coerceIn(0.004f, 0.045f)

                val stiffness = if (isDragging) 310f else 170f
                val damping = if (isDragging) 25f else 17f
                val force = (goalFraction - springFraction) * stiffness
                springVel += (force - springVel * damping) * dt
                springFraction = (springFraction + springVel * dt).coerceIn(0f, 1f)

                val delta = springFraction - lastSpringFraction
                lastSpringFraction = springFraction
                sloshVel += (delta * 72f).coerceIn(-5.5f, 5.5f)
                sloshVel += (-sloshAngle * 34f - sloshVel * 4.2f) * dt
                sloshAngle = (sloshAngle + sloshVel * dt).coerceIn(-1.2f, 1.2f)

                val targetTilt = if (isDragging) (-springVel * 6.5f).coerceIn(-18f, 18f) else 0f
                badgeTiltDeg += (targetTilt - badgeTiltDeg) * (1f - kotlin.math.exp(-18f * dt))

                wavePhase += dt * (if (isDragging) 3.8f else 1.4f)
                ambientPhase += dt * 0.92f
                shimmerPhase = (shimmerPhase + dt * 0.24f) % 1.55f
                waveAmp = ((waveAmp + abs(delta) * 9f).coerceAtMost(1.3f)) *
                    kotlin.math.exp(-1.25f * dt)
                snapFlash *= kotlin.math.exp(-3.8f * dt)

                val bubbleSpeed = if (isDragging) 1.5f else 0.45f
                for (i in particles.indices) {
                    val p = particles[i]
                    p.y -= p.vy * bubbleSpeed * dt
                    p.x += (p.vx + delta * 0.25f) * dt
                    if (p.y < -0.08f) p.y = 1.08f
                    if (p.x < 0f) p.x += 1f else if (p.x > 1f) p.x -= 1f
                }

                frameTick = nowMs
            }
        }
    }

    fun emitValueForFraction(rawFraction: Float) {
        val span = (latestRange.endInclusive - latestRange.start).coerceAtLeast(0.0001f)
        val thresh = span * 0.032f
        val sCount = if (latestSteps > 0) latestSteps + 1 else 20
        val sSize = span / sCount.toFloat()

        val rawVal = (latestRange.start + rawFraction.coerceIn(0f, 1f) * span)
        val nearSticky = latestSticky.firstOrNull { abs(rawVal - it) <= thresh }
        val (resolvedVal, isStickySnap) = if (nearSticky != null) {
            nearSticky to true
        } else if (latestSteps > 0 && sSize > 0f) {
            val bucket = ((rawVal - latestRange.start) / sSize).roundToInt()
            (latestRange.start + bucket * sSize).coerceIn(latestRange.start, latestRange.endInclusive) to false
        } else {
            rawVal.coerceIn(latestRange.start, latestRange.endInclusive) to false
        }

        if (isStickySnap) {
            if (!wasSnappedToSticky) {
                haptics.perform(HapticPattern.Pop)
                snapFlash = 1f
                wasSnappedToSticky = true
            }
        } else {
            wasSnappedToSticky = false
            val currentBucket = if (sSize > 0f) {
                ((resolvedVal - latestRange.start) / sSize).roundToInt().toFloat()
            } else 0f
            if (currentBucket != lastHapticBucket) {
                lastHapticBucket = currentBucket
                haptics.perform(HapticPattern.Tick)
            }
        }
        latestOnValueChange(resolvedVal)
    }

    val tankShape = RoundedCornerShape(16.dp)
    val tintAccent = activeTrackColorOverride ?: thumbColorOverride
    val hasInternalText = !label.isNullOrBlank() || !valueText.isNullOrBlank()
    val containerHeight = if (hasInternalText) 46.dp else 36.dp
    val density = LocalDensity.current
    val badgeDisplayText = remember(valueText, value, valueRange, steps) {
        if (!valueText.isNullOrBlank()) {
            valueText
        } else if (rangeSpan >= 20f && steps == 0) {
            "${value.roundToInt()}"
        } else if (abs(value - value.roundToInt()) < 0.005f && rangeSpan >= 5f) {
            "${value.roundToInt()}"
        } else {
            String.format(java.util.Locale.US, "%.2f", value)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value,
                    range = valueRange,
                    steps = steps,
                )
                if (enabled) {
                    setProgress { targetVal ->
                        latestOnValueChange(targetVal.coerceIn(valueRange.start, valueRange.endInclusive))
                        latestOnValueChangeFinished?.invoke()
                        true
                    }
                }
            },
    ) {
        val containerModifier = if (glassSurface) {
            Modifier.liquidGlassSurface(
                shape = tankShape,
                borderWidth = if (isDragging) 1.0.dp else 0.65.dp,
                specularBrush = if (isDragging) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                fillColor = Color.White.copy(alpha = 0.06f),
                glassMode = displaySetting.liquidGlassMode,
                isFloatingControl = true,
            )
        } else {
            Modifier
                .background(Color(0xFF000000).copy(alpha = 0.78f))
                .border(
                    width = if (isDragging) 0.9.dp else 0.5.dp,
                    brush = if (isDragging) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                    shape = tankShape,
                )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = -2.dp.toPx() * liftProgress
                    scaleX = 1f + 0.018f * liftProgress
                    scaleY = 1f + 0.12f * liftProgress
                }
                .clip(tankShape)
                .then(containerModifier)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        var pointerId = down.id
                        val startPos = down.position
                        var horizontalLocked = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                    ?: event.changes.firstOrNull { it.pressed }
                                    ?: break
                                pointerId = change.id

                                if (!change.pressed) {
                                    if (!horizontalLocked) {
                                        waveAmp = maxOf(waveAmp, 0.55f)
                                        emitValueForFraction(change.position.x / w)
                                    }
                                    latestOnValueChangeFinished?.invoke()
                                    break
                                }

                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y

                                if (!horizontalLocked) {
                                    if (abs(dx) > touchSlop * 0.35f || abs(dy) > touchSlop * 0.65f) {
                                        if (abs(dx) >= abs(dy) * 0.75f) {
                                            horizontalLocked = true
                                            isDragging = true
                                            change.consume()
                                            emitValueForFraction(change.position.x / w)
                                        } else {
                                            // Vertical gesture: let parent LazyColumn/sheet scroll without hijacking
                                            break
                                        }
                                    }
                                } else {
                                    change.consume()
                                    emitValueForFraction(change.position.x / w)
                                }
                            }
                        } finally {
                            isDragging = false
                        }
                    }
                },
        ) {
        // 1. Living glowing liquid canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick inside draw lambda to re-draw Canvas cleanly without recomposing parent UI
            @Suppress("UNUSED_EXPRESSION")
            frameTick

            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val fillX = (springFraction * w).coerceIn(0f, w)
            val calmAmp = 4.2.dp.toPx()
            val totalAmp = calmAmp + waveAmp * 4.5.dp.toPx()
            val clampedTilt = (sloshAngle * 11.dp.toPx()).coerceIn(-9.dp.toPx(), 9.dp.toPx())
            val bellyLag = (springVel * 14.dp.toPx()).coerceIn(-20.dp.toPx(), 20.dp.toPx())
            val phase = wavePhase + ambientPhase

            if (fillX > 1f || abs(clampedTilt) > 0.5f) {
                // Soft translucent back wave
                traceGushyWavePath(
                    path = backPath,
                    leftX = 0f,
                    frontX = (fillX + 4.dp.toPx()).coerceAtMost(w),
                    width = w,
                    height = h,
                    phase = phase,
                    totalAmpPx = totalAmp,
                    sloshTiltPx = clampedTilt,
                    bellyLagPx = bellyLag * 0.7f,
                    phaseShift = 1.9f,
                    ampScale = 0.95f,
                    tiltScale = -0.7f,
                )
                val backWaveColor = (tintAccent ?: Color.White).copy(alpha = 0.22f)
                drawPath(path = backPath, color = backWaveColor)

                // Front thick liquid wave
                traceGushyWavePath(
                    path = mainPath,
                    leftX = 0f,
                    frontX = fillX,
                    width = w,
                    height = h,
                    phase = phase,
                    totalAmpPx = totalAmp,
                    sloshTiltPx = clampedTilt,
                    bellyLagPx = bellyLag,
                    phaseShift = 0f,
                    ampScale = 1.0f,
                    tiltScale = 1.0f,
                    strokePathOut = rimPath,
                )

                val gradEndX = fillX.coerceAtLeast(36f)
                val fillBrush = if (tintAccent == null) {
                    Brush.horizontalGradient(
                        0.0f to Color(0xFFB6BCC8).copy(alpha = 0.78f),
                        0.32f to Color(0xFFDAE0EA).copy(alpha = 0.88f),
                        0.68f to Color(0xFFF2F5FA).copy(alpha = 0.95f),
                        1.0f to Color(0xFFFCFDFF).copy(alpha = 0.99f),
                        startX = 0f,
                        endX = gradEndX,
                    )
                } else {
                    Brush.horizontalGradient(
                        0.0f to tintAccent.copy(alpha = 0.45f),
                        0.45f to tintAccent.copy(alpha = 0.76f),
                        0.85f to tintAccent.copy(alpha = 0.92f),
                        1.0f to Color.White.copy(alpha = 0.95f),
                        startX = 0f,
                        endX = gradEndX,
                    )
                }
                drawPath(path = mainPath, brush = fillBrush)

                // Clipped shimmer, caustic glow, glossy rim & tiny suspended particles
                clipPath(mainPath) {
                    // Drifting radial caustic glow
                    val causticY = h * 0.5f + sin(phase * 0.45f) * h * 0.16f
                    val causticR = (fillX * 0.72f).coerceAtLeast(56.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                (tintAccent ?: Color.White).copy(alpha = 0.12f),
                                Color.Transparent,
                            ),
                            center = Offset(fillX * 0.58f, causticY),
                            radius = causticR,
                        ),
                        radius = causticR,
                        center = Offset(fillX * 0.58f, causticY),
                    )

                    // Diagonal pearlescent shimmer ribbon
                    val sweepNorm = (shimmerPhase % 1.55f) / 1.55f
                    val sweepX = (sweepNorm * 1.45f - 0.22f) * maxOf(w * 0.5f, fillX)
                    val sweepW = 68.dp.toPx()
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.38f to Color.White.copy(alpha = 0.20f),
                            0.50f to Color.White.copy(alpha = 0.52f),
                            0.62f to Color.White.copy(alpha = 0.20f),
                            1.0f to Color.Transparent,
                            start = Offset(sweepX - sweepW, 0f),
                            end = Offset(sweepX + sweepW, h * 0.9f),
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                    )

                    // Glossy top & bottom depth inside liquid
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.34f),
                            0.24f to Color.White.copy(alpha = 0.04f),
                            0.78f to Color.Black.copy(alpha = 0.08f),
                            1.0f to Color.White.copy(alpha = 0.20f),
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, h),
                    )

                    // 40 tiny suspended micro-particles
                    for (i in particles.indices) {
                        val p = particles[i]
                        val driftX = sin(phase * 0.7f + p.phase) * 3.dp.toPx()
                        val bx = p.x * fillX + driftX
                        val by = p.y * h
                        val twinkle = 0.70f + 0.30f * sin(phase * 1.3f + p.phase)
                        val isBrightSide = p.x > 0.48f && tintAccent == null
                        val particleColor = if (isBrightSide) {
                            Color(0xFF141822).copy(alpha = (p.alpha * 0.32f * twinkle).coerceIn(0f, 1f))
                        } else {
                            Color.White.copy(alpha = (p.alpha * 0.88f * twinkle).coerceIn(0f, 1f))
                        }
                        drawCircle(
                            color = particleColor,
                            radius = p.radiusDp.dp.toPx(),
                            center = Offset(bx, by),
                        )
                    }
                }

                // Luminous wave meniscus rim
                drawPath(
                    path = rimPath,
                    color = Color.White.copy(alpha = (0.78f + snapFlash * 0.22f).coerceIn(0f, 1f)),
                    style = Stroke(width = (1.8f + snapFlash * 1.1f).dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Sticky snap mark dots along bottom edge
            for (pt in latestSticky) {
                val frac = ((pt - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
                val dotX = frac * w
                val hit = abs(value - pt) <= snapThreshold * 0.6f
                drawCircle(
                    color = if (dotX < fillX) {
                        Color(0xFF1D2029).copy(alpha = if (hit) 0.75f else 0.32f)
                    } else {
                        Color.White.copy(alpha = if (hit) 0.90f else 0.35f)
                    },
                    radius = if (hit) 2.2.dp.toPx() else 1.3.dp.toPx(),
                    center = Offset(dotX, h - 5.dp.toPx()),
                )
            }
        }

        // 2. Top glass specular gloss
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .height(9.dp)
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )

        // 3. Feathered soft-white <-> non-harsh-charcoal labels inside the tank (v4)
        if (hasInternalText) {
            val useDarkOnFill = tintAccent == null || (tintAccent.red * 0.299f + tintAccent.green * 0.587f + tintAccent.blue * 0.114f) > 0.55f
            val fillInkColor = if (useDarkOnFill) Color(0xFF1D2029) else Color(0xFFECEDF2)

            // Base layer (empty glass -> soft white) feathered smoothly away behind the liquid
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawMaskFade(
                        splitFraction = {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            springFraction
                        },
                        keepLeft = false,
                        featherDp = 22.dp,
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label.orEmpty(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFECEDF2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!valueText.isNullOrBlank()) {
                    Text(
                        text = valueText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFECEDF2),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }

            // Fill layer (behind liquid -> non-harsh charcoal) feathered cleanly to match liquid edge
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawMaskFade(
                        splitFraction = {
                            @Suppress("UNUSED_EXPRESSION")
                            frameTick
                            springFraction
                        },
                        keepLeft = true,
                        featherDp = 22.dp,
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label.orEmpty(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fillInkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!valueText.isNullOrBlank()) {
                    Text(
                        text = valueText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = fillInkColor,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
        }

        // 4. Floating velocity-tilting pill badge (pure black + Liquid Glass border)
        if (badgeAlpha > 0.01f) {
            val popupHeightDp = 46.dp
            val popupGapPx = with(density) { (popupHeightDp + 6.dp).roundToPx() }
            val sliderWidthDp = with(density) { trackWidthPx.toDp() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, -popupGapPx),
                properties = PopupProperties(
                    focusable = false,
                    clippingEnabled = false,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .width(sliderWidthDp)
                        .height(popupHeightDp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    val badgeShape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .widthIn(min = 42.dp)
                            .onSizeChanged { badgeSizePx = it }
                            .graphicsLayer {
                                @Suppress("UNUSED_EXPRESSION")
                                frameTick
                                val bw = if (badgeSizePx.width > 0) badgeSizePx.width.toFloat() else 52.dp.toPx()
                                val centerX = springFraction * trackWidthPx
                                val minX = 2.dp.toPx()
                                val maxX = (trackWidthPx - bw - 2.dp.toPx()).coerceAtLeast(minX)
                                translationX = (centerX - bw * 0.5f).coerceIn(minX, maxX)
                                translationY = -4.dp.toPx() * badgeScale
                                transformOrigin = TransformOrigin(0.5f, 0.92f)
                                rotationZ = badgeTiltDeg
                                scaleX = badgeScale
                                scaleY = badgeScale
                                alpha = badgeAlpha
                            }
                            .shadow(10.dp, badgeShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(badgeShape)
                            .background(Color(0xFF000000))
                            .border(0.85.dp, LiquidGlassTokens.SpecularBorderBrush, badgeShape)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = badgeDisplayText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFECEDF2),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.drawMaskFade(
    splitFraction: () -> Float,
    keepLeft: Boolean,
    featherDp: Dp,
): Modifier = this.drawWithContent {
    drawContent()
    val w = size.width.coerceAtLeast(1f)
    val h = size.height
    val splitX = (splitFraction().coerceIn(0f, 1f) * w)
    val halfFeather = (featherDp.toPx() * 0.5f).coerceAtLeast(1f)
    val startX = (splitX - halfFeather).coerceIn(0f, w)
    val endX = (splitX + halfFeather).coerceIn(0f, w)
    val startFrac = (startX / w).coerceIn(0f, 1f)
    val endFrac = (endX / w).coerceIn(startFrac + 0.001f, 1.001f).coerceAtMost(1f)

    val brush = if (keepLeft) {
        if (splitX <= 1f) {
            Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Transparent)
        } else if (splitX >= w - 1f) {
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black)
        } else {
            Brush.horizontalGradient(
                0f to Color.Black,
                startFrac to Color.Black,
                endFrac to Color.Transparent,
                1f to Color.Transparent,
            )
        }
    } else {
        if (splitX <= 1f) {
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black)
        } else if (splitX >= w - 1f) {
            Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Transparent)
        } else {
            Brush.horizontalGradient(
                0f to Color.Transparent,
                startFrac to Color.Transparent,
                endFrac to Color.Black,
                1f to Color.Black,
            )
        }
    }
    drawRect(brush = brush, size = Size(w, h), blendMode = BlendMode.DstIn)
}

/**
 * Multi-segment Living Liquid Budget Graph for Context Settings & Context Bottom Sheet.
 * Renders [segments] (color + weight) as thick, syrupy colored liquids inside one pure black
 * Liquid Glass vessel with living wave interfaces, sweeping pearlescent shimmer, and tiny particles.
 */
@Composable
fun LivingLiquidBudgetBar(
    segments: List<Pair<Color, Float>>,
    triggerKey: Any? = null,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
    glassSurface: Boolean = LocalLiquidGlassSlider.current,
) {
    val totalWeight = segments.sumOf { it.second.toDouble() }.toFloat().coerceAtLeast(1f)
    val fracs = remember(segments) {
        var acc = 0f
        segments.map { (color, w) ->
            acc += w / totalWeight
            color to acc.coerceIn(0f, 1f)
        }
    }

    var wavePhase by remember { mutableFloatStateOf(0.8f) }
    var shimmerPhase by remember { mutableFloatStateOf(0.1f) }
    var sloshBoost by remember { mutableFloatStateOf(0f) }
    var sloshInitialized by remember { mutableStateOf(false) }
    var frameTick by remember { mutableLongStateOf(0L) }
    val particles = remember { createLiquidParticles(32) }
    val segPath = remember { Path() }
    val seamPath = remember { Path() }

    LaunchedEffect(triggerKey) {
        if (sloshInitialized) {
            sloshBoost = 1f
        } else {
            sloshInitialized = true
        }
    }

    val budgetDisplay = me.lucid.domchat.ui.context.LocalDisplaySetting.current

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (isActive) {
            withFrameMillis { nowMs ->
                val nowNs = nowMs * 1_000_000L
                val highSpeed = sloshBoost > 0.04f
                if (lastNs == 0L) {
                    lastNs = nowNs
                    return@withFrameMillis
                }
                val intervalMs = if (highSpeed) 0L else 32_000_000L
                if (nowNs - lastNs < intervalMs) return@withFrameMillis
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs

                wavePhase += dt * (if (highSpeed) 3.6f else 1.5f)
                shimmerPhase = (shimmerPhase + dt * 0.26f) % 1.55f
                sloshBoost *= kotlin.math.exp(-2.2f * dt)

                for (i in particles.indices) {
                    val p = particles[i]
                    p.y -= p.vy * 0.55f * dt
                    p.x += p.vx * dt
                    if (p.y < -0.08f) p.y = 1.08f
                    if (p.x < 0f) p.x += 1f else if (p.x > 1f) p.x -= 1f
                }

                frameTick = nowMs
            }
        }
    }

    val shape = RoundedCornerShape(15.dp)
    val barContainerModifier = if (glassSurface) {
        Modifier.liquidGlassSurface(
            shape = shape,
            borderWidth = 0.65.dp,
            specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
            fillColor = Color.White.copy(alpha = 0.06f),
            glassMode = budgetDisplay.liquidGlassMode,
            isFloatingControl = true,
        )
    } else {
        Modifier
            .background(Color(0xFF000000))
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .then(barContainerModifier),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val waveAmp = (2.6.dp.toPx() + sloshBoost * 3.5.dp.toPx())

            // Draw back-to-front from 0..segEnd so adjacent wavy interfaces nest with zero seams
            for (idx in fracs.indices.reversed()) {
                val (color, cumFrac) = fracs[idx]
                val segEnd = (cumFrac * w).coerceIn(0f, w)
                val isLast = idx == fracs.lastIndex

                if (isLast) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to color.copy(alpha = 0.94f),
                            0.55f to color.copy(alpha = 0.80f),
                            1.0f to color.copy(alpha = 0.68f),
                        ),
                        size = Size(w, h),
                    )
                } else {
                    traceGushyWavePath(
                        path = segPath,
                        leftX = 0f,
                        frontX = segEnd,
                        width = w,
                        height = h,
                        phase = wavePhase + idx * 1.7f,
                        totalAmpPx = waveAmp,
                        sloshTiltPx = sin(wavePhase * 0.7f + idx) * sloshBoost * 6.dp.toPx(),
                        bellyLagPx = 0f,
                        phaseShift = 0f,
                        ampScale = 1f,
                        tiltScale = 1f,
                        strokePathOut = seamPath,
                    )
                    drawPath(
                        path = segPath,
                        brush = Brush.verticalGradient(
                            0.0f to color.copy(alpha = 0.94f),
                            0.55f to color.copy(alpha = 0.80f),
                            1.0f to color.copy(alpha = 0.68f),
                        ),
                    )
                    drawPath(
                        path = seamPath,
                        color = Color.White.copy(alpha = 0.46f),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            // Sweeping shimmer + tiny particles across the whole liquid graph
            val sweepNorm = (shimmerPhase % 1.55f) / 1.55f
            val sweepX = (sweepNorm * 1.45f - 0.22f) * w
            val sweepW = 64.dp.toPx()
            drawRect(
                brush = Brush.linearGradient(
                    0.0f to Color.Transparent,
                    0.40f to Color.White.copy(alpha = 0.16f),
                    0.50f to Color.White.copy(alpha = 0.42f),
                    0.60f to Color.White.copy(alpha = 0.16f),
                    1.0f to Color.Transparent,
                    start = Offset(sweepX - sweepW, 0f),
                    end = Offset(sweepX + sweepW, h * 0.9f),
                ),
            )

            // Subtle top glass sheen
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.24f),
                    0.35f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.14f),
                ),
            )

            for (i in particles.indices) {
                val p = particles[i]
                val bx = p.x * w + sin(wavePhase * 0.7f + p.phase) * 2.5.dp.toPx()
                val by = p.y * h
                val twinkle = 0.65f + 0.35f * sin(wavePhase * 1.4f + p.phase)
                drawCircle(
                    color = Color.White.copy(alpha = (p.alpha * 0.62f * twinkle).coerceIn(0f, 1f)),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(bx, by),
                )
            }
        }
    }
}
