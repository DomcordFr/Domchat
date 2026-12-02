package me.lucid.domchat.ui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntSize

/**
 * Liquid Curtain Unfold: clean top-anchored vertical expansion with gentle scale depth settle
 * and soft fade. Eliminates diagonal/top-right corner slides across all settings & disclosure areas.
 */
internal fun MotionPolicy.sectionExpandEnter(): EnterTransition {
    return if (reduceMotion) {
        fadeIn(animationSpec = tween(durationMillis = TOP_LEVEL_FADE_IN_DURATION_MS))
    } else {
        expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = sectionVerticalSpring(),
        ) + scaleIn(
            initialScale = 0.96f,
            transformOrigin = TransformOrigin(0.5f, 0f),
            animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing),
        ) + fadeIn(
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        )
    }
}

internal fun MotionPolicy.sectionExpandExit(): ExitTransition {
    return if (reduceMotion) {
        fadeOut(animationSpec = tween(durationMillis = TOP_LEVEL_FADE_OUT_DURATION_MS))
    } else {
        shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = sectionVerticalCollapseSpring(),
        ) + scaleOut(
            targetScale = 0.96f,
            transformOrigin = TransformOrigin(0.5f, 0f),
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        ) + fadeOut(
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        )
    }
}

@Composable
fun ExpandableContent(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val motionPolicy = LocalMotionPolicy.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = motionPolicy.sectionExpandEnter(),
        exit = motionPolicy.sectionExpandExit(),
        content = content,
    )
}

private fun sectionVerticalSpring() = spring<IntSize>(
    dampingRatio = 0.92f,
    stiffness = 140f,
)

private fun sectionVerticalCollapseSpring() = spring<IntSize>(
    dampingRatio = 0.92f,
    stiffness = 175f,
)
