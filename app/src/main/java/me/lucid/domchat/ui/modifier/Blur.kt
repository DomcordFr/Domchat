package me.lucid.domchat.ui.modifier

import android.os.Build
import android.view.ViewParent
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.blurEffect
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import me.lucid.domchat.ui.theme.AppSurface
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.ui.theme.liquidGlassSurfaceColor
import me.lucid.domchat.data.datastore.isUiFrosted
import me.lucid.domchat.data.datastore.isUiLiquidGlass
import me.lucid.domchat.data.datastore.isUiOled
import me.lucid.domchat.ui.context.LocalDisplaySetting

data class DomChatBlur(
    val enabled: Boolean = false,
    val hazeState: HazeState? = null,
)

val LocalDomChatBlur = staticCompositionLocalOf { DomChatBlur() }

@Composable
fun Modifier.domChatBlurSource(): Modifier {
    val blur = LocalDomChatBlur.current
    val hazeState = blur.hazeState
    val hostAttached = rememberHazeHostAttached()
    return if (blur.enabled && hazeState != null && hostAttached) {
        this.hazeSource(state = hazeState, zIndex = -1f)
    } else {
        this
    }
}

/**
 * Applies native hardware window blur behind Dialogs and ModalBottomSheets on Android 12+ (API 31+).
 * Safe, zero-overhead, and immune to cross-window composition detachments.
 */
@Composable
fun ApplyDialogWindowBlur(
    blurRadius: Dp? = null,
) {
    val view = LocalView.current
    val display = LocalDisplaySetting.current
    if (display.isUiOled) {
        return
    }
    val glassAlpha = display.glassAlpha.coerceIn(0f, 1f)
    if (glassAlpha <= 0.02f) {
        return
    }
    val effectiveRadius = blurRadius ?: display.glassBlur.dp
    val blurActive = display.isUiLiquidGlass || (display.enableBlurEffect && display.isUiFrosted)

    DisposableEffect(view, effectiveRadius, blurActive) {
        var resolvedWindow: android.view.Window? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurActive) {
            var current: ViewParent? = view.parent
            while (current != null) {
                if (current is DialogWindowProvider) {
                    resolvedWindow = current.window
                    break
                }
                current = current.parent
            }
            if (resolvedWindow == null) {
                var ctx = view.context
                while (ctx is android.content.ContextWrapper) {
                    if (ctx is android.app.Dialog) {
                        resolvedWindow = ctx.window
                        break
                    }
                    if (ctx is android.app.Activity) {
                        break
                    }
                    ctx = ctx.baseContext
                }
            }
            if (resolvedWindow == null) {
                try {
                    val root = view.rootView
                    var clazz: Class<*>? = root.javaClass
                    while (clazz != null && resolvedWindow == null) {
                        try {
                            val f = clazz.getDeclaredField("mWindow").apply { isAccessible = true }
                            resolvedWindow = f.get(root) as? android.view.Window
                        } catch (_: Throwable) {}
                        clazz = clazz.superclass
                    }
                } catch (_: Throwable) {}
            }
            resolvedWindow?.let { win ->
                win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val density = view.resources.displayMetrics.density
                val radiusPx = (effectiveRadius.value * density).toInt().coerceAtLeast(1)
                try {
                    win.setBackgroundBlurRadius(radiusPx)
                } catch (_: Throwable) {}
                try {
                    val lp = win.attributes
                    lp.blurBehindRadius = radiusPx
                    win.attributes = lp
                } catch (_: Throwable) {}
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurActive) {
                resolvedWindow?.let { win ->
                    try {
                        win.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        win.setBackgroundBlurRadius(0)
                        val lp = win.attributes
                        lp.blurBehindRadius = 0
                        win.attributes = lp
                    } catch (_: Throwable) {}
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalHazeApi::class)
fun Modifier.domChatBlurEffect(
    containerColor: Color = domChatSheetContainerColor(),
    shape: Shape? = null,
    blurRadius: Dp? = null,
): Modifier {
    val blur = LocalDomChatBlur.current
    val hazeState = blur.hazeState
    val display = LocalDisplaySetting.current
    if (display.isUiOled) {
        val base = if (shape != null) this.clip(shape) else this
        return if (containerColor != Color.Unspecified && containerColor != Color.Transparent && containerColor.alpha > 0.02f) {
            base.background(Color(0xFF000000), shape ?: androidx.compose.ui.graphics.RectangleShape)
        } else {
            base
        }
    }
    val glassAlpha = display.glassAlpha.coerceIn(0f, 1f)
    val effectiveRadius = blurRadius ?: display.glassBlur.dp
    val isEffectivelyTransparent = containerColor == Color.Transparent || containerColor.alpha <= 0.02f
    val isEffectivelyNoBlur = effectiveRadius <= 0.5.dp

    if (isEffectivelyNoBlur && isEffectivelyTransparent) {
        return if (shape != null) this.clip(shape) else this
    }

    val style = HazeMaterials.ultraThin(containerColor = if (isEffectivelyTransparent) Color.Transparent else containerColor)
    val hostAttached = rememberHazeHostAttached()
    
    val view = LocalView.current
    val isAttachedToSeparateWindow = remember(view) {
        val activity = view.context as? android.app.Activity
        val decorView = activity?.window?.decorView
        decorView != null && view.rootView != decorView
    }

    if (isAttachedToSeparateWindow) {
        ApplyDialogWindowBlur(blurRadius = effectiveRadius)
        val base = if (shape != null) this.clip(shape) else this
        val resolvedSeparateColor = if (
            isEffectivelyTransparent &&
            display.liquidGlassMode == me.lucid.domchat.data.model.LiquidGlassMode.SOFT_FROSTED
        ) {
            Color(0xFF000000).copy(alpha = 0.85f)
        } else {
            containerColor
        }
        return if (resolvedSeparateColor != Color.Unspecified && resolvedSeparateColor != Color.Transparent) {
            base.background(resolvedSeparateColor, shape ?: androidx.compose.ui.graphics.RectangleShape)
        } else {
            base
        }
    }

    return if (blur.enabled && hazeState != null && hostAttached) {
        val clippedModifier = if (shape != null) this.clip(shape) else this
        val effectModifier = clippedModifier.hazeEffect(state = hazeState) {
            clipToAreasBounds = true
            expandLayerBounds = false
            forceInvalidateOnPreDraw = false
            blurEffect {
                if (!isEffectivelyTransparent) {
                    this.style = style
                }
                this.blurRadius = effectiveRadius
            }
        }
        if (shape != null) {
            effectModifier.clip(shape)
        } else {
            effectModifier
        }
    } else {
        if (shape != null && containerColor != Color.Unspecified && containerColor != Color.Transparent) {
            this.clip(shape).background(containerColor, shape)
        } else {
            this
        }
    }
}

@Composable
fun domChatBaseToneColor(): Color {
    val display = LocalDisplaySetting.current
    val luminance = display.glassBaseLuminance.coerceIn(0f, 1f)
    return androidx.compose.ui.graphics.lerp(Color.Black, Color.White, luminance)
}

/**
 * Charcoal chrome surface for the side drawer/menu.
 * Follows the [DisplaySetting.linkChromeToGlass] toggle: when linked it tracks
 * glassAlpha + glassBaseLuminance (fully transparent at 0%), otherwise keeps the
 * legacy fixed charcoal glass.
 */
@Composable
fun domChatChromeSurfaceColor(): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    if (!display.linkChromeToGlass) {
        val alpha = display.glassAlpha.coerceIn(0f, 1f)
        if (alpha <= 0.001f) return Color.Transparent
        val base = Color(0xFF141520)
        return base.copy(alpha = alpha)
    }
    return liquidGlassSurfaceColor()
}

/** Charcoal glass floor for chrome fills so chrome never outshines the content behind it. */
const val DOMCHAT_CHROME_FLOOR_ALPHA = 0.45f

/**
 * True when the drawer/menu surfaces sit on a nearly transparent glass (linked chrome + low
 * glassAlpha). Callers use it to add text shadows so labels stay readable with no backdrop.
 */
@Composable
fun domChatNeedsLegibilityShadow(): Boolean {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return false
    return display.linkChromeToGlass && display.glassAlpha.coerceIn(0f, 1f) < 0.25f
}

/** Subtle dark halo for text rendered over transparent chrome surfaces. */
@Composable
fun domChatChromeTextShadow(softText: Boolean = false): androidx.compose.ui.graphics.Shadow? {
    if (!domChatNeedsLegibilityShadow()) return null
    return androidx.compose.ui.graphics.Shadow(
        color = Color.Black.copy(alpha = if (softText) 0.8f else 0.65f),
        offset = androidx.compose.ui.geometry.Offset(0f, 1f),
        blurRadius = 4f,
    )
}

/**
 * Icon pill backgrounds (hamburger / toolbar actions / floating chrome buttons).
 * When linked, tracks glassAlpha exactly (fully transparent at 0%) — same behavior
 * as the chat bar. Falls back to fixed charcoal glass when unlinked.
 */
@Composable
fun domChatIconPillContainerColor(): Color {
    val display = LocalDisplaySetting.current
    if (!display.linkChromeToGlass) {
        if (display.isUiOled) return Color(0xFF000000)
        val alpha = display.glassAlpha.coerceIn(0f, 1f)
        if (alpha <= 0.001f) return Color.Transparent
        val base = Color(0xFF141520)
        return base.copy(alpha = alpha)
    }
    // Match bottom bar: clean clear floating control fill
    return Color.Transparent
}

/**
 * Charcoal floating fill. Glass alpha and base luminance are dynamically derived from settings.
 */
@Composable
fun domChatFloatingSurfaceColor(
    charcoal: Color = AppSurface.fill(MaterialTheme.colorScheme),
): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    if (!display.linkChromeToGlass) {
        val alpha = display.glassAlpha.coerceIn(0f, 1f)
        if (alpha <= 0.001f) return Color.Transparent
        val base = Color(0xFF141520)
        return base.copy(alpha = alpha)
    }
    return liquidGlassSurfaceColor()
}

@Composable
fun blurredContainerColor(
    fallback: Color,
): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    val alpha = display.glassAlpha.coerceIn(0f, 1f)
    if (alpha <= 0.001f) return Color.Transparent
    return liquidGlassSurfaceColor()
}

/** Sheets use dynamic base luminance tone layered with glass alpha. Directly follows glassAlpha setting. */
@Composable
fun domChatSheetContainerColor(): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    val alpha = display.glassAlpha.coerceIn(0f, 1f)
    if (alpha <= 0.001f) return Color.Transparent
    return liquidGlassSurfaceColor()
}

@Composable
fun domChatSheetContentColor(): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFFF2F2F7)
    val isDark = LocalDarkMode.current
    val luminance = display.glassBaseLuminance.coerceIn(0f, 1f)
    return when {
        luminance >= 0.55f -> Color(0xFF000000)
        isDark -> Color(0xFFF2F2F7)
        else -> Color.White
    }
}

/** Glassy cards throughout the app follow user glass transparency and base luminance tone. */
@Composable
fun domChatCardContainerColor(): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    return liquidGlassSurfaceColor()
}

/**
 * Frosted surface color for chat bubbles: gentle tinted base over [base].
 * When [DisplaySetting.glassTintColor] is non-clear, the tint wash is layered over [base]
 * using the tint color's alpha as wash strength.
 */
@Composable
fun domChatFrostedContainerColor(base: Color): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFF000000)
    val tintColor = Color(display.glassTintColor)
    val strength = tintColor.alpha.coerceIn(0f, 1f)
    return if (strength > 0.02f) {
        lerp(base, tintColor, strength)
    } else {
        base
    }
}

@Composable
fun domChatCardContentColor(): Color {
    val display = LocalDisplaySetting.current
    if (display.isUiOled) return Color(0xFFF2F2F7)
    val isDark = LocalDarkMode.current
    val luminance = display.glassBaseLuminance.coerceIn(0f, 1f)
    return when {
        luminance >= 0.55f -> Color(0xFF000000)
        isDark -> Color(0xFFF2F2F7)
        else -> Color.White
    }
}

/**
 * Pop-up surface for settings and persona editors (per design charter):
 * near-black glass plate with a fixed, readable tone — never transparent,
 * always behind the specular border dialogs carry.
 */
@Composable
fun domChatDialogContainerColor(): Color = Color(0xFF000000)

@Composable
fun domChatSoftEdgeBorder(): BorderStroke = BorderStroke(
    AppSurface.SoftEdgeWidth,
    AppSurface.softEdgeColor(MaterialTheme.colorScheme),
)

@Composable
fun domChatSheetTonalElevation(): Dp = AppSurface.TonalElevation

@Composable
private fun rememberHazeHostAttached(): Boolean {
    var attached by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        attached = true
        onDispose { attached = false }
    }
    return attached
}

internal fun isDetachedLayoutCoordinate(error: Throwable): Boolean {
    return error is IllegalStateException &&
        error.message?.contains("isAttached") == true
}

internal fun isHazeDetachedCoordinateCrash(error: Throwable): Boolean {
    if (!isDetachedLayoutCoordinate(error)) return false
    return generateSequence(error) { it.cause }
        .any { throwable ->
            throwable.stackTrace.any { frame ->
                frame.className.startsWith("dev.chrisbanes.haze")
            }
        }
}

internal inline fun <T> runCatchingDetachedLayout(block: () -> T): T? {
    return try {
        block()
    } catch (error: IllegalStateException) {
        if (isDetachedLayoutCoordinate(error)) null else throw error
    }
}

private const val PROGRESSIVE_EDGE_BLUR_AGSL = """
    uniform shader content;
    uniform float2 direction;
    uniform float maxRadius;
    uniform float topInset;
    uniform float topHeight;
    uniform float bottomHeight;
    uniform float height;
    uniform float width;

    half4 main(float2 coord) {
        float t = 0.0;
        if (topHeight > 0.5 && coord.y < topInset + topHeight) {
            float u = clamp(1.0 - (coord.y - topInset) / topHeight, 0.0, 1.0);
            t = max(t, u * u * (3.0 - 2.0 * u));
        }
        if (bottomHeight > 0.5 && coord.y > height - bottomHeight) {
            float u = clamp((coord.y - (height - bottomHeight)) / bottomHeight, 0.0, 1.0);
            t = max(t, u * u * (3.0 - 2.0 * u));
        }
        float radius = maxRadius * t;
        if (radius < 0.35) {
            return content.eval(coord);
        }

        float stepPx = radius / 8.0;
        float2 minC = float2(0.5, 0.5);
        float2 maxC = float2(max(width - 0.5, 0.5), max(height - 0.5, 0.5));

        half4 acc = content.eval(coord) * 0.12564;
        acc += (content.eval(clamp(coord + direction * (stepPx * 1.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 1.0), minC, maxC))) * 0.11964;
        acc += (content.eval(clamp(coord + direction * (stepPx * 2.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 2.0), minC, maxC))) * 0.10334;
        acc += (content.eval(clamp(coord + direction * (stepPx * 3.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 3.0), minC, maxC))) * 0.08096;
        acc += (content.eval(clamp(coord + direction * (stepPx * 4.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 4.0), minC, maxC))) * 0.05752;
        acc += (content.eval(clamp(coord + direction * (stepPx * 5.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 5.0), minC, maxC))) * 0.03706;
        acc += (content.eval(clamp(coord + direction * (stepPx * 6.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 6.0), minC, maxC))) * 0.02166;
        acc += (content.eval(clamp(coord + direction * (stepPx * 7.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 7.0), minC, maxC))) * 0.01148;
        acc += (content.eval(clamp(coord + direction * (stepPx * 8.0), minC, maxC)) +
                content.eval(clamp(coord - direction * (stepPx * 8.0), minC, maxC))) * 0.00552;
        return acc;
    }
"""

/**
 * Direct 2-pass separable AGSL progressive edge blur (Android 13+ / API 33+).
 * Scales the Gaussian blur radius smoothly from [blurDp] at the top/bottom edges down to 0px
 * into the content area, with an instant 1-fetch pass-through in the middle of the screen.
 * [topInsetDp] shifts the top feather ramp to start cleanly right below a collapsible header bar.
 */
@Composable
fun Modifier.progressiveEdgeBlur(
    blurDp: Float,
    topHeightDp: Dp,
    bottomHeightDp: Dp,
    topInsetDp: Dp = 0.dp,
): Modifier {
    if (LocalDisplaySetting.current.isUiOled) {
        return this
    }
    if (blurDp <= 0.1f || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return this
    }
    if (topHeightDp <= 0.dp && bottomHeightDp <= 0.dp) return this

    val density = LocalDensity.current
    val maxRadiusPx = with(density) { blurDp.coerceIn(0f, 60f).dp.toPx() * 1.4f }
    val topPx = with(density) { topHeightDp.coerceAtLeast(0.dp).toPx() }
    val bottomPx = with(density) { bottomHeightDp.coerceAtLeast(0.dp).toPx() }
    val effectiveTopInsetPx = if (topPx > 0.5f) {
        with(density) { topInsetDp.coerceAtLeast(0.dp).toPx() }
    } else {
        0f
    }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var containerHeightPx by remember { mutableIntStateOf(0) }

    val effect = remember(maxRadiusPx, effectiveTopInsetPx, topPx, bottomPx, containerWidthPx, containerHeightPx) {
        val w = containerWidthPx.toFloat()
        val h = containerHeightPx.toFloat()
        if (w <= 1f || h <= 1f || maxRadiusPx <= 0.5f) {
            null
        } else {
            val horizShader = android.graphics.RuntimeShader(PROGRESSIVE_EDGE_BLUR_AGSL).apply {
                setFloatUniform("direction", 1f, 0f)
                setFloatUniform("maxRadius", maxRadiusPx)
                setFloatUniform("topInset", effectiveTopInsetPx)
                setFloatUniform("topHeight", topPx)
                setFloatUniform("bottomHeight", bottomPx)
                setFloatUniform("height", h)
                setFloatUniform("width", w)
            }
            val vertShader = android.graphics.RuntimeShader(PROGRESSIVE_EDGE_BLUR_AGSL).apply {
                setFloatUniform("direction", 0f, 1f)
                setFloatUniform("maxRadius", maxRadiusPx)
                setFloatUniform("topInset", effectiveTopInsetPx)
                setFloatUniform("topHeight", topPx)
                setFloatUniform("bottomHeight", bottomPx)
                setFloatUniform("height", h)
                setFloatUniform("width", w)
            }
            val horizEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(horizShader, "content")
            val vertEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(vertShader, "content")
            android.graphics.RenderEffect.createChainEffect(vertEffect, horizEffect).asComposeRenderEffect()
        }
    }

    return this
        .onSizeChanged { size ->
            if (size.width != containerWidthPx) {
                containerWidthPx = size.width
            }
            if (size.height != containerHeightPx) {
                containerHeightPx = size.height
            }
        }
        .graphicsLayer {
            renderEffect = effect
        }
}

/**
 * Convenience progressive optical edge blur for Settings subpages and pop-overs.
 * Uses a gentle ~3.2dp frost spread across a generous feather ramp so scrolling
 * content softens naturally under headers/footers without a harsh compressed band.
 */
@Composable
fun Modifier.settingsEdgeBlur(
    canScrollBack: Boolean,
    canScrollForward: Boolean = false,
    topInsetDp: Dp = 0.dp,
    topHeightDp: Dp = 84.dp,
    bottomHeightDp: Dp = 88.dp,
    blurDp: Float = 3.2f,
): Modifier {
    val topProgress by animateFloatAsState(
        targetValue = if (canScrollBack) 1f else 0f,
        animationSpec = tween(200),
        label = "settings_edge_blur_top",
    )
    val bottomProgress by animateFloatAsState(
        targetValue = if (canScrollForward) 1f else 0f,
        animationSpec = tween(200),
        label = "settings_edge_blur_bottom",
    )
    val softTopHeight = if (topHeightDp > 0.dp) maxOf(topHeightDp, 64.dp) else 0.dp
    val softBottomHeight = if (bottomHeightDp > 0.dp) maxOf(bottomHeightDp, 64.dp) else 0.dp
    return this.progressiveEdgeBlur(
        blurDp = blurDp,
        topHeightDp = (softTopHeight.value * topProgress).dp,
        bottomHeightDp = (softBottomHeight.value * bottomProgress).dp,
        topInsetDp = topInsetDp,
    )
}

@Composable
fun Modifier.settingsEdgeBlur(
    listState: LazyListState,
    topInsetDp: Dp = 0.dp,
    enableBottom: Boolean = true,
    topHeightDp: Dp = 84.dp,
    bottomHeightDp: Dp = 88.dp,
    blurDp: Float = 3.2f,
): Modifier {
    val canBack by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val canFwd by remember(listState, enableBottom) { derivedStateOf { enableBottom && listState.canScrollForward } }
    return this.settingsEdgeBlur(
        canScrollBack = canBack,
        canScrollForward = canFwd,
        topInsetDp = topInsetDp,
        topHeightDp = topHeightDp,
        bottomHeightDp = bottomHeightDp,
        blurDp = blurDp,
    )
}

@Composable
fun Modifier.settingsEdgeBlur(
    gridState: LazyGridState,
    topInsetDp: Dp = 0.dp,
    enableBottom: Boolean = true,
    topHeightDp: Dp = 84.dp,
    bottomHeightDp: Dp = 88.dp,
    blurDp: Float = 3.2f,
): Modifier {
    val canBack by remember(gridState) { derivedStateOf { gridState.canScrollBackward } }
    val canFwd by remember(gridState, enableBottom) { derivedStateOf { enableBottom && gridState.canScrollForward } }
    return this.settingsEdgeBlur(
        canScrollBack = canBack,
        canScrollForward = canFwd,
        topInsetDp = topInsetDp,
        topHeightDp = topHeightDp,
        bottomHeightDp = bottomHeightDp,
        blurDp = blurDp,
    )
}

@Composable
fun Modifier.settingsEdgeBlur(
    scrollState: ScrollState,
    topInsetDp: Dp = 0.dp,
    enableBottom: Boolean = true,
    topHeightDp: Dp = 84.dp,
    bottomHeightDp: Dp = 88.dp,
    blurDp: Float = 3.2f,
): Modifier {
    val canBack by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val canFwd by remember(scrollState, enableBottom) { derivedStateOf { enableBottom && scrollState.canScrollForward } }
    return this.settingsEdgeBlur(
        canScrollBack = canBack,
        canScrollForward = canFwd,
        topInsetDp = topInsetDp,
        topHeightDp = topHeightDp,
        bottomHeightDp = bottomHeightDp,
        blurDp = blurDp,
    )
}

// Backward compatibility aliases
typealias LastChatBlur = DomChatBlur
val LocalLastChatBlur get() = LocalDomChatBlur
@Composable fun Modifier.lastChatBlurSource() = this.domChatBlurSource()
@Composable fun Modifier.lastChatBlurEffect(containerColor: Color = domChatSheetContainerColor(), shape: Shape? = null, blurRadius: Dp? = null) = this.domChatBlurEffect(containerColor, shape, blurRadius)
@Composable fun lastChatBaseToneColor() = domChatBaseToneColor()
@Composable fun lastChatFloatingSurfaceColor(charcoal: Color = AppSurface.fill(MaterialTheme.colorScheme)) = domChatFloatingSurfaceColor(charcoal)
@Composable fun lastChatSheetContainerColor() = domChatSheetContainerColor()
@Composable fun lastChatSheetContentColor() = domChatSheetContentColor()
@Composable fun lastChatCardContainerColor() = domChatCardContainerColor()
@Composable fun lastChatCardContentColor() = domChatCardContentColor()
@Composable fun lastChatDialogContainerColor() = domChatDialogContainerColor()
@Composable fun lastChatSoftEdgeBorder() = domChatSoftEdgeBorder()
@Composable fun lastChatSheetTonalElevation() = domChatSheetTonalElevation()
