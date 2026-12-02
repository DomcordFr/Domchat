package me.lucid.domchat.ui.motion

import android.animation.ValueAnimator
import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry
import me.lucid.domchat.Screen

internal const val TOP_LEVEL_FADE_IN_DURATION_MS = 220
internal const val TOP_LEVEL_FADE_OUT_DURATION_MS = 170
private const val FORWARD_BACK_SLIDE_DURATION_MS = 400
private const val BACK_POP_SLIDE_DURATION_MS = 460
private const val BACK_POP_FADE_DURATION_MS = 400
private const val FORWARD_BACK_FADE_IN_DURATION_MS = 350
private const val FORWARD_BACK_FADE_OUT_DURATION_MS = 320
// Balanced ease-out with zero harsh initial whip: smooth, visible mid-flight glide and feather-soft landing
private val LushGlideEasing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

internal val CHAT_ROUTE_BASE: String = Screen.Chat.serializer().descriptor.serialName
internal val MENU_ROUTE: String = Screen.Menu.serializer().descriptor.serialName
internal val SETTING_ROUTE: String = Screen.Setting.serializer().descriptor.serialName
internal val SETTING_DISPLAY_ROUTE: String = Screen.SettingDisplay.serializer().descriptor.serialName

@Stable
data class MotionPolicy(
    val reduceMotion: Boolean,
    val speedFactor: Float = 1.0f
) {
    fun duration(baseMs: Int): Int = (baseMs * speedFactor).toInt().coerceAtLeast(1)

    /** Spring stiffness for press feedback, slowed down for slower system animation scale. */
    fun pressStiffness(base: Float): Float = (base / speedFactor).coerceAtLeast(50f)
}

/**
 * Shared press feedback for tappable cards, rows and actions: one spring
 * across the app so touch-down reads as a single consistent motion.
 * Transform-only (graphicsLayer scale → no layout/draw work), skipped
 * entirely under reduce motion.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = motionPolicy.pressStiffness(400f)
        ),
        label = "pressScale",
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

val LocalMotionPolicy = compositionLocalOf { MotionPolicy(reduceMotion = false) }

@Composable
fun rememberSystemMotionPolicy(speedFactor: Float = 1.0f): MotionPolicy {
    val context = LocalContext.current
    val resolver = context.contentResolver
    var scales by remember(resolver) { mutableStateOf(readSystemAnimationScales(resolver)) }

    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scales = readSystemAnimationScales(resolver)
            }
        }

        listOf(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE),
            Settings.Global.getUriFor(Settings.Global.WINDOW_ANIMATION_SCALE)
        ).forEach { uri ->
            resolver.registerContentObserver(uri, false, observer)
        }

        onDispose {
            resolver.unregisterContentObserver(observer)
        }
    }

    val reduceMotion = remember(scales) {
        !ValueAnimator.areAnimatorsEnabled() ||
            scales.animatorScale <= 0f ||
            scales.transitionScale <= 0f ||
            scales.windowScale <= 0f
    }

    return remember(reduceMotion, speedFactor) { MotionPolicy(reduceMotion = reduceMotion, speedFactor = speedFactor) }
}

internal fun shouldUseTopLevelFade(initialRoute: String?, targetRoute: String?): Boolean {
    return isTopLevelRootRoute(initialRoute) && isTopLevelRootRoute(targetRoute)
}

internal fun isTopLevelRootRoute(route: String?): Boolean {
    if (route == null) return false
    return isChatRoute(route)
}

internal fun isChatRoute(route: String?): Boolean {
    if (route == null) return false
    return route == CHAT_ROUTE_BASE || route.startsWith("$CHAT_ROUTE_BASE/")
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.rootEnterTransition(
    motionPolicy: MotionPolicy
): EnterTransition {
    val initialRoute = initialState.destination.route
    val targetRoute = targetState.destination.route
    return if (
        motionPolicy.reduceMotion ||
        shouldUseTopLevelFade(initialRoute, targetRoute)
    ) {
        fadeIn(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_IN_DURATION_MS)))
    } else if (isChatRoute(targetRoute) && !isChatRoute(initialRoute)) {
        // Returning to Chat from Settings, Character Hub, JAI Hub, or Stats (e.g. Start Chat)
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { -(it * 0.24f).toInt() } + scaleIn(
            initialScale = 0.955f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) + fadeIn(
            initialAlpha = 0.65f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_FADE_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    } else {
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { (it * 0.35f).toInt() } + fadeIn(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_FADE_IN_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.rootExitTransition(
    motionPolicy: MotionPolicy
): ExitTransition {
    val initialRoute = initialState.destination.route
    val targetRoute = targetState.destination.route
    return if (
        motionPolicy.reduceMotion ||
        shouldUseTopLevelFade(initialRoute, targetRoute)
    ) {
        fadeOut(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_OUT_DURATION_MS)))
    } else if (isChatRoute(targetRoute) && !isChatRoute(initialRoute)) {
        // Departing Settings, Character Hub, JAI Hub, or Stats back into Chat
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { it } + scaleOut(
            targetScale = 0.985f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) + fadeOut(
            targetAlpha = 0.22f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_FADE_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    } else {
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { -it / 5 } + scaleOut(
            targetScale = 0.968f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_FADE_OUT_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.rootPopEnterTransition(
    motionPolicy: MotionPolicy
): EnterTransition {
    return if (
        motionPolicy.reduceMotion ||
        shouldUseTopLevelFade(initialState.destination.route, targetState.destination.route)
    ) {
        fadeIn(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_IN_DURATION_MS)))
    } else {
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { -(it * 0.26f).toInt() } + scaleIn(
            initialScale = 0.955f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) + fadeIn(
            initialAlpha = 0.68f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_FADE_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.rootPopExitTransition(
    motionPolicy: MotionPolicy
): ExitTransition {
    return if (
        motionPolicy.reduceMotion ||
        shouldUseTopLevelFade(initialState.destination.route, targetState.destination.route)
    ) {
        fadeOut(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_OUT_DURATION_MS)))
    } else {
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) { it } + scaleOut(
            targetScale = 0.985f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_SLIDE_DURATION_MS),
                easing = LushGlideEasing
            )
        ) + fadeOut(
            targetAlpha = 0.22f,
            animationSpec = tween(
                durationMillis = motionPolicy.duration(BACK_POP_FADE_DURATION_MS),
                easing = LushGlideEasing
            )
        )
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.hierarchicalEnterTransition(
    direction: AnimatedContentTransitionScope.SlideDirection,
    motionPolicy: MotionPolicy
): EnterTransition {
    return if (motionPolicy.reduceMotion) {
        fadeIn(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_IN_DURATION_MS)))
    } else {
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = FastOutSlowInEasing
            ),
            initialOffsetX = { fullWidth ->
                if (direction == AnimatedContentTransitionScope.SlideDirection.Left) {
                    fullWidth
                } else {
                    -fullWidth
                }
            }
        ) + fadeIn(animationSpec = tween(motionPolicy.duration(FORWARD_BACK_FADE_IN_DURATION_MS)))
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.hierarchicalExitTransition(
    direction: AnimatedContentTransitionScope.SlideDirection,
    motionPolicy: MotionPolicy
): ExitTransition {
    return if (motionPolicy.reduceMotion) {
        fadeOut(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_OUT_DURATION_MS)))
    } else {
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = FastOutSlowInEasing
            ),
            targetOffsetX = { fullWidth ->
                if (direction == AnimatedContentTransitionScope.SlideDirection.Left) {
                    -fullWidth
                } else {
                    fullWidth
                }
            }
        ) + fadeOut(animationSpec = tween(motionPolicy.duration(FORWARD_BACK_FADE_OUT_DURATION_MS)))
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.lateralEnterTransition(
    offset: (fullWidth: Int) -> Int,
    motionPolicy: MotionPolicy
): EnterTransition {
    return if (motionPolicy.reduceMotion) {
        fadeIn(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_IN_DURATION_MS)))
    } else {
        slideInHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = FastOutSlowInEasing
            ),
            initialOffsetX = offset
        )
    }
}

internal fun AnimatedContentTransitionScope<NavBackStackEntry>.lateralExitTransition(
    offset: (fullWidth: Int) -> Int,
    motionPolicy: MotionPolicy
): ExitTransition {
    return if (motionPolicy.reduceMotion) {
        fadeOut(animationSpec = tween(motionPolicy.duration(TOP_LEVEL_FADE_OUT_DURATION_MS)))
    } else {
        slideOutHorizontally(
            animationSpec = tween(
                durationMillis = motionPolicy.duration(FORWARD_BACK_SLIDE_DURATION_MS),
                easing = FastOutSlowInEasing
            ),
            targetOffsetX = offset
        )
    }
}

private fun readSystemAnimationScales(resolver: ContentResolver): SystemAnimationScales {
    return SystemAnimationScales(
        animatorScale = readGlobalFloatSetting(
            resolver = resolver,
            name = Settings.Global.ANIMATOR_DURATION_SCALE
        ),
        transitionScale = readGlobalFloatSetting(
            resolver = resolver,
            name = Settings.Global.TRANSITION_ANIMATION_SCALE
        ),
        windowScale = readGlobalFloatSetting(
            resolver = resolver,
            name = Settings.Global.WINDOW_ANIMATION_SCALE
        )
    )
}

private fun readGlobalFloatSetting(
    resolver: ContentResolver,
    name: String
): Float {
    return runCatching { Settings.Global.getFloat(resolver, name, 1f) }
        .getOrDefault(1f)
}

private data class SystemAnimationScales(
    val animatorScale: Float,
    val transitionScale: Float,
    val windowScale: Float
)
