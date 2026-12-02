package me.lucid.domchat.ui.components.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.lucid.domchat.R
import me.lucid.domchat.ui.motion.LocalMotionPolicy
import me.lucid.domchat.ui.theme.LiquidGlassTokens

/**
 * Pure-black AMOLED Specular Glass Ignition splash reveal:
 * - Emblem settles into a crisp dark-glass aperture with spring physics
 * - A thin diagonal white specular beam sweeps across the glass rim
 * - A subtle radial halo ring expands outward while the DOMCHAT wordmark glides up
 * - Dissolves forward smoothly into the already-hydrated wallpaper and Liquid Glass chat UI
 *   (no jarring fake chat skeletons).
 */
@Composable
fun SplashRevealOverlay(
    allowColdStartReveal: Boolean = true,
    readyToReveal: Boolean = true,
    suppressForOnboarding: Boolean = false,
) {
    val motionPolicy = LocalMotionPolicy.current
    var visible by remember {
        mutableStateOf(
            allowColdStartReveal &&
                !suppressForOnboarding &&
                !motionPolicy.reduceMotion &&
                !SplashShown.once
        )
    }

    val overlayAlpha = remember { Animatable(1f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.88f) }
    val logoDriftY = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.76f) }
    val ringAlpha = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.6f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetY = remember { Animatable(14f) }

    LaunchedEffect(allowColdStartReveal, readyToReveal, suppressForOnboarding) {
        if (!allowColdStartReveal || suppressForOnboarding) {
            SplashShown.once = true
            visible = false
            return@LaunchedEffect
        }
        if (motionPolicy.reduceMotion || SplashShown.once) {
            visible = false
            return@LaunchedEffect
        }
        if (!readyToReveal) {
            return@LaunchedEffect
        }
        SplashShown.once = true

        // Wait briefly so Android's system splash hands off cleanly before our ignition begins
        delay(motionPolicy.duration(180).toLong())

        // Phase 1: Slow, deliberate emblem spring settle + extended diagonal specular shimmer + halo bloom
        launch {
            logoAlpha.animateTo(
                1f,
                animationSpec = tween(durationMillis = motionPolicy.duration(580), easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoScale.animateTo(
                1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = motionPolicy.pressStiffness(140f))
            )
        }
        launch {
            delay(motionPolicy.duration(220).toLong())
            sheenProgress.animateTo(
                1.85f,
                animationSpec = tween(durationMillis = motionPolicy.duration(1250), easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(motionPolicy.duration(180).toLong())
            ringAlpha.animateTo(0.52f, tween(motionPolicy.duration(440), easing = FastOutSlowInEasing))
            ringAlpha.animateTo(0f, tween(motionPolicy.duration(920), easing = FastOutSlowInEasing))
        }
        launch {
            delay(motionPolicy.duration(180).toLong())
            ringScale.animateTo(
                1.66f,
                animationSpec = tween(durationMillis = motionPolicy.duration(1350), easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(motionPolicy.duration(420).toLong())
            launch { wordmarkAlpha.animateTo(0.88f, tween(motionPolicy.duration(560), easing = FastOutSlowInEasing)) }
            wordmarkOffsetY.animateTo(
                0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 150f)
            )
        }

        // Hold generously after the slow specular shimmer finishes so the logo & wordmark linger clearly
        delay(motionPolicy.duration(2050).toLong())

        // Phase 2: Slow, silky depth release directly into the real UI
        launch {
            logoScale.animateTo(
                1.06f,
                animationSpec = tween(durationMillis = motionPolicy.duration(680), easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoDriftY.animateTo(
                -22f,
                animationSpec = tween(durationMillis = motionPolicy.duration(680), easing = FastOutSlowInEasing)
            )
        }
        overlayAlpha.animateTo(
            0f,
            animationSpec = tween(durationMillis = motionPolicy.duration(680), easing = FastOutSlowInEasing)
        )
        visible = false
    }

    if (!visible) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = overlayAlpha.value }
            .background(Color(0xFF000000)),
        contentAlignment = Alignment.Center
    ) {
        // Perfectly concentric center anchor for both the expanding ripple ring and circular emblem
        Box(
            modifier = Modifier.graphicsLayer {
                translationY = logoDriftY.value
            },
            contentAlignment = Alignment.Center,
        ) {
            // Subtle expanding dark-glass specular halo ring (dead-center on logo)
            Canvas(
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        scaleX = ringScale.value
                        scaleY = ringScale.value
                        alpha = ringAlpha.value
                    }
            ) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.15f),
                            Color.White.copy(alpha = 0.65f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.85f),
                        )
                    ),
                    style = Stroke(width = 1.25.dp.toPx()),
                )
            }

            // Circular dark-glass aperture with diagonal specular beam (exact same center as ring)
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .graphicsLayer {
                        alpha = logoAlpha.value
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                    }
                    .clip(CircleShape)
                    .background(Color(0xFF000000))
                    .border(0.75.dp, LiquidGlassTokens.SpecularBorderBrush, CircleShape)
                    .drawWithContent {
                        drawContent()
                        val p = sheenProgress.value
                        if (p in -0.55f..1.75f) {
                            val cx = p * size.width
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.08f),
                                        Color.White.copy(alpha = 0.34f),
                                        Color.White.copy(alpha = 0.08f),
                                        Color.Transparent,
                                    ),
                                    start = Offset(cx - size.width * 0.34f, 0f),
                                    end = Offset(cx + size.width * 0.34f, size.height),
                                )
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.domchat_setup_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(94.dp)
                )
            }
        }

        // Wordmark centered horizontally below the emblem without shifting the emblem off-center
        Text(
            text = "DOMCHAT",
            fontSize = 12.5.sp,
            letterSpacing = 5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            modifier = Modifier.graphicsLayer {
                alpha = wordmarkAlpha.value
                translationY = 88.dp.toPx() + logoDriftY.value + wordmarkOffsetY.value
            }
        )
    }
}

private object SplashShown {
    var once = false
}
