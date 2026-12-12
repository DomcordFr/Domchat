package me.lucid.domchat.ui.modifier

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

private const val DEFAULT_FADE_HEIGHT = 72f

/**
 * Applies a vertical alpha/scrim fade on the top and/or bottom edges of a composable.
 * - When [edgeColor] is specified (e.g. pure `#000000` Settings pages), draws bit-identical
 *   SrcOver gradient strips strictly over the top/bottom [fadeHeight] bands with ZERO offscreen FBO.
 * - When [edgeColor] is [Color.Unspecified] (translucent surfaces), uses `CompositingStrategy.Offscreen`
 *   and draws `BlendMode.DstIn` strictly over the top/bottom [fadeHeight] strips (~85% less fillrate).
 */
fun Modifier.fadeEdges(
    topProgress: Float = 0f,
    bottomProgress: Float = 0f,
    fadeHeight: Float = DEFAULT_FADE_HEIGHT,
    edgeColor: Color = Color.Unspecified,
): Modifier {
    val clampedTop = topProgress.coerceIn(0f, 1f)
    val clampedBottom = bottomProgress.coerceIn(0f, 1f)

    if (clampedTop <= 0f && clampedBottom <= 0f) {
        return this
    }

    if (edgeColor != Color.Unspecified) {
        return drawWithCache {
            val fadePx = fadeHeight.coerceAtMost(size.height * 0.45f).coerceAtLeast(1f)
            val topBrush = if (clampedTop > 0f) {
                Brush.verticalGradient(
                    0f to edgeColor.copy(alpha = clampedTop),
                    0.35f to edgeColor.copy(alpha = (clampedTop * 0.75f).coerceIn(0f, 1f)),
                    0.7f to edgeColor.copy(alpha = (clampedTop * 0.3f).coerceIn(0f, 1f)),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = fadePx,
                )
            } else null
            val bottomBrush = if (clampedBottom > 0f) {
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.3f to edgeColor.copy(alpha = (clampedBottom * 0.3f).coerceIn(0f, 1f)),
                    0.65f to edgeColor.copy(alpha = (clampedBottom * 0.75f).coerceIn(0f, 1f)),
                    1f to edgeColor.copy(alpha = clampedBottom),
                    startY = size.height - fadePx,
                    endY = size.height,
                )
            } else null
            onDrawWithContent {
                drawContent()
                if (topBrush != null) {
                    drawRect(brush = topBrush, topLeft = Offset.Zero, size = Size(size.width, fadePx))
                }
                if (bottomBrush != null) {
                    drawRect(
                        brush = bottomBrush,
                        topLeft = Offset(0f, size.height - fadePx),
                        size = Size(size.width, fadePx),
                    )
                }
            }
        }
    }

    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val fadePx = fadeHeight.coerceAtMost(size.height * 0.45f).coerceAtLeast(1f)
        val topBrush = if (clampedTop > 0f) {
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 1f - clampedTop),
                0.35f to Color.Black.copy(alpha = (1f - clampedTop * 0.75f).coerceIn(0f, 1f)),
                0.7f to Color.Black.copy(alpha = (1f - clampedTop * 0.3f).coerceIn(0f, 1f)),
                1f to Color.Black,
                startY = 0f,
                endY = fadePx,
            )
        } else null
        val bottomBrush = if (clampedBottom > 0f) {
            Brush.verticalGradient(
                0f to Color.Black,
                0.3f to Color.Black.copy(alpha = (1f - clampedBottom * 0.3f).coerceIn(0f, 1f)),
                0.65f to Color.Black.copy(alpha = (1f - clampedBottom * 0.75f).coerceIn(0f, 1f)),
                1f to Color.Black.copy(alpha = 1f - clampedBottom),
                startY = size.height - fadePx,
                endY = size.height,
            )
        } else null

        onDrawWithContent {
            drawContent()
            if (topBrush != null) {
                drawRect(
                    brush = topBrush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, fadePx),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (bottomBrush != null) {
                drawRect(
                    brush = bottomBrush,
                    topLeft = Offset(0f, size.height - fadePx),
                    size = Size(size.width, fadePx),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

/**
 * Draw-phase lambda overload of [fadeEdges]: reads animated progress exclusively in draw phase
 * so scrolling lists never recompose while top/bottom edge fades animate.
 */
fun Modifier.fadeEdges(
    topProgress: () -> Float,
    bottomProgress: () -> Float = { 0f },
    fadeHeight: Float = DEFAULT_FADE_HEIGHT,
    edgeColor: Color = Color.Unspecified,
): Modifier {
    if (edgeColor != Color.Unspecified) {
        return drawWithCache {
            val fadePx = fadeHeight.coerceAtMost(size.height * 0.45f).coerceAtLeast(1f)
            val topFullBrush = Brush.verticalGradient(
                0f to edgeColor,
                0.35f to edgeColor.copy(alpha = 0.75f),
                0.7f to edgeColor.copy(alpha = 0.3f),
                1f to Color.Transparent,
                startY = 0f,
                endY = fadePx,
            )
            val bottomFullBrush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.3f to edgeColor.copy(alpha = 0.3f),
                0.65f to edgeColor.copy(alpha = 0.75f),
                1f to edgeColor,
                startY = size.height - fadePx,
                endY = size.height,
            )
            onDrawWithContent {
                drawContent()
                val t = topProgress().coerceIn(0f, 1f)
                val b = bottomProgress().coerceIn(0f, 1f)
                if (t > 0.005f) {
                    drawRect(brush = topFullBrush, topLeft = Offset.Zero, size = Size(size.width, fadePx), alpha = t)
                }
                if (b > 0.005f) {
                    drawRect(
                        brush = bottomFullBrush,
                        topLeft = Offset(0f, size.height - fadePx),
                        size = Size(size.width, fadePx),
                        alpha = b,
                    )
                }
            }
        }
    }

    return graphicsLayer {
        val active = topProgress() > 0.005f || bottomProgress() > 0.005f
        compositingStrategy = if (active) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val t = topProgress().coerceIn(0f, 1f)
        val b = bottomProgress().coerceIn(0f, 1f)
        if (t <= 0.005f && b <= 0.005f) return@drawWithContent
        val fadePx = fadeHeight.coerceAtMost(size.height * 0.45f).coerceAtLeast(1f)
        if (t > 0.005f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 1f - t),
                    0.35f to Color.Black.copy(alpha = (1f - t * 0.75f).coerceIn(0f, 1f)),
                    0.7f to Color.Black.copy(alpha = (1f - t * 0.3f).coerceIn(0f, 1f)),
                    1f to Color.Black,
                    startY = 0f,
                    endY = fadePx,
                ),
                topLeft = Offset.Zero,
                size = Size(size.width, fadePx),
                blendMode = BlendMode.DstIn,
            )
        }
        if (b > 0.005f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black,
                    0.3f to Color.Black.copy(alpha = (1f - b * 0.3f).coerceIn(0f, 1f)),
                    0.65f to Color.Black.copy(alpha = (1f - b * 0.75f).coerceIn(0f, 1f)),
                    1f to Color.Black.copy(alpha = 1f - b),
                    startY = size.height - fadePx,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - fadePx),
                size = Size(size.width, fadePx),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

/**
 * Convenience overload accepting boolean flags for top and bottom fade.
 */
fun Modifier.fadeEdges(
    fadeTop: Boolean,
    fadeBottom: Boolean,
    fadeHeight: Float = DEFAULT_FADE_HEIGHT,
    edgeColor: Color = Color.Unspecified,
): Modifier = fadeEdges(
    topProgress = if (fadeTop) 1f else 0f,
    bottomProgress = if (fadeBottom) 1f else 0f,
    fadeHeight = fadeHeight,
    edgeColor = edgeColor,
)

/**
 * Applies a smooth horizontal alpha fade (DstIn) on the left and/or right edges of a
 * horizontally scrollable row so tags/chips blend cleanly over Liquid Glass without harsh
 * cut-offs, and automatically unfade when scrolled to the edge.
 */
fun Modifier.fadeHorizontalEdges(
    leftProgress: () -> Float = { 0f },
    rightProgress: () -> Float = { 0f },
    fadeWidthDp: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp(40f),
): Modifier = graphicsLayer {
    val needsOffscreen = leftProgress() > 0.005f || rightProgress() > 0.005f
    compositingStrategy = if (needsOffscreen) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}.drawWithContent {
    drawContent()
    val l = leftProgress().coerceIn(0f, 1f)
    val r = rightProgress().coerceIn(0f, 1f)
    if (l <= 0.005f && r <= 0.005f) return@drawWithContent
    val fadePx = fadeWidthDp.toPx().coerceAtMost(size.width * 0.45f).coerceAtLeast(1f)
    if (l > 0.005f) {
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 1f - l),
                0.35f to Color.Black.copy(alpha = (1f - l * 0.72f).coerceIn(0f, 1f)),
                0.7f to Color.Black.copy(alpha = (1f - l * 0.28f).coerceIn(0f, 1f)),
                1f to Color.Black,
                startX = 0f,
                endX = fadePx,
            ),
            topLeft = Offset.Zero,
            size = Size(fadePx, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
    if (r > 0.005f) {
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black,
                0.3f to Color.Black.copy(alpha = (1f - r * 0.28f).coerceIn(0f, 1f)),
                0.65f to Color.Black.copy(alpha = (1f - r * 0.72f).coerceIn(0f, 1f)),
                1f to Color.Black.copy(alpha = 1f - r),
                startX = size.width - fadePx,
                endX = size.width,
            ),
            topLeft = Offset(size.width - fadePx, 0f),
            size = Size(fadePx, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
}
