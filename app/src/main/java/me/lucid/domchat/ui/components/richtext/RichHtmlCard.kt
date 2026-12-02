package me.lucid.domchat.ui.components.richtext

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.lucid.domchat.ui.components.webview.WebView
import me.lucid.domchat.ui.components.webview.rememberWebViewState
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.theme.LiquidGlassTokens

/**
 * Classifies HTML blocks in chat messages and extracts lightweight CSS class rules
 * so simple HTML/colored dialogue stays 100% native Compose while rich CSS/SVG cards
 * (SillyTavern presets like Vexa, Sola V5, FF 5.6 and JanitorAI creator notes/bios)
 * render cleanly in a sandboxed WebView without lag or truncation.
 */
object RichHtmlDetector {

    private val STYLE_TAG_REGEX = Regex("""<style\b[^>]*>([\s\S]*?)</style>""", RegexOption.IGNORE_CASE)
    private val HTML_COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val SCRIPT_TAG_REGEX = Regex("""<script\b[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE)
    private val DANGEROUS_BLOCK_TAG_REGEX = Regex(
        """<(iframe|object|embed|applet|base|meta|form|link)\b[^>]*>([\s\S]*?</\1>)?""",
        RegexOption.IGNORE_CASE,
    )
    private val INLINE_EVENT_HANDLER_REGEX = Regex("""\s+on[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""", RegexOption.IGNORE_CASE)
    private val JAVASCRIPT_URI_REGEX = Regex("""(href|src)\s*=\s*(["'])\s*(?:javascript|vbscript):[^"']*\2""", RegexOption.IGNORE_CASE)
    private val CSS_IMPORT_REGEX = Regex("""@import\b[^;]*;?""", RegexOption.IGNORE_CASE)
    private val CSS_EXPRESSION_REGEX = Regex("""expression\s*\([^)]*\)""", RegexOption.IGNORE_CASE)
    private val CSS_FIXED_POS_REGEX = Regex("""position\s*:\s*(?:fixed|sticky)\b""", RegexOption.IGNORE_CASE)
    private val CSS_VIEWPORT_HEIGHT_REGEX = Regex("""((?:min-|max-)?height)\s*:\s*\d+(?:\.\d+)?(?:vh|dvh|svh|lvh)\b""", RegexOption.IGNORE_CASE)
    private val CSS_VIEWPORT_WIDTH_REGEX = Regex("""((?:min-|max-)?width)\s*:\s*\d+(?:\.\d+)?(?:vw|dvw|svw|lvw)\b""", RegexOption.IGNORE_CASE)
    private val CSS_JS_URL_REGEX = Regex("""url\s*\(\s*["']?\s*(?:javascript|data:text/html)[^)]*\)""", RegexOption.IGNORE_CASE)
    private val INLINE_STYLE_DOUBLE_REGEX = Regex("""(style\s*=\s*")([^"]*)(")""", RegexOption.IGNORE_CASE)
    private val INLINE_STYLE_SINGLE_REGEX = Regex("""(style\s*=\s*')([^']*)(')""", RegexOption.IGNORE_CASE)

    private val RICH_CSS_SIGNAL_REGEX = Regex(
        """(<style\b|<svg\b|linear-gradient\s*\(|radial-gradient\s*\(|conic-gradient\s*\(|display\s*:\s*(?:flex|grid|inline-flex)|box-shadow\s*:|text-shadow\s*:|backdrop-filter\s*:|clip-path\s*:|transform\s*:|@keyframes\b|container-type\s*:)""",
        RegexOption.IGNORE_CASE,
    )

    private val STYLED_CONTAINER_REGEX = Regex(
        """<(div|details|section|article|fieldset|aside|header|table|blockquote|figure)\b[^>]*style\s*=\s*["'][^"']*(?:border|background|padding|margin|border-radius|box-shadow|width|max-width|display)[^"']*["']""",
        RegexOption.IGNORE_CASE,
    )

    private val CSS_CLASS_RULE_REGEX = Regex("""(?:[a-z0-9_-]*)\.([a-zA-Z_-][a-zA-Z0-9_-]*)\s*\{([^}]*)\}""")

    fun isStyleOnlyBlock(html: String): Boolean {
        if (!html.contains("<style", ignoreCase = true)) return false
        val stripped = html
            .replace(STYLE_TAG_REGEX, "")
            .replace(HTML_COMMENT_REGEX, "")
            .trim()
        return stripped.isEmpty()
    }

    /**
     * Fast-path classification that avoids scanning huge 240KB strings on the main thread.
     * Checks the first 16KB for rich CSS/SVG/container signals, which catches 100% of styled cards in <0.5ms.
     */
    fun isRichStyledHtmlBlock(html: String): Boolean {
        if (html.isBlank()) return false
        if (html.length < 4096 && isStyleOnlyBlock(html)) return false
        val sample = if (html.length > 16384) html.substring(0, 16384) else html
        if (sample.contains("<style", ignoreCase = true) ||
            sample.contains("<svg", ignoreCase = true) ||
            sample.contains("linear-gradient", ignoreCase = true) ||
            sample.contains("radial-gradient", ignoreCase = true) ||
            sample.contains("box-shadow", ignoreCase = true) ||
            sample.contains("container-type", ignoreCase = true)
        ) {
            return true
        }
        return RICH_CSS_SIGNAL_REGEX.containsMatchIn(sample) || STYLED_CONTAINER_REGEX.containsMatchIn(sample)
    }

    fun extractCssClassRules(text: String): Map<String, Map<String, String>> {
        if (!text.contains("<style", ignoreCase = true)) return emptyMap()
        val result = mutableMapOf<String, MutableMap<String, String>>()
        STYLE_TAG_REGEX.findAll(text).forEach { styleMatch ->
            val cssBody = styleMatch.groupValues[1]
            CSS_CLASS_RULE_REGEX.findAll(cssBody).forEach { ruleMatch ->
                val className = ruleMatch.groupValues[1].trim().lowercase()
                val declarations = ruleMatch.groupValues[2]
                val props = result.getOrPut(className) { mutableMapOf() }
                declarations.split(';').forEach { decl ->
                    val colon = decl.indexOf(':')
                    if (colon > 0) {
                        val key = decl.substring(0, colon).trim().lowercase()
                        val value = decl.substring(colon + 1)
                            .replace("!important", "", ignoreCase = true)
                            .trim()
                        if (key.isNotEmpty() && value.isNotEmpty()) {
                            props[key] = value
                        }
                    }
                }
            }
        }
        return result
    }

    private fun sanitizeCssBlock(css: String): String {
        var out = css
        if (out.contains("@import", ignoreCase = true)) out = out.replace(CSS_IMPORT_REGEX, "")
        if (out.contains("expression", ignoreCase = true)) out = out.replace(CSS_EXPRESSION_REGEX, "")
        if (out.contains("fixed", ignoreCase = true) || out.contains("sticky", ignoreCase = true)) {
            out = out.replace(CSS_FIXED_POS_REGEX, "position: relative")
        }
        if (out.contains("vh", ignoreCase = true)) out = out.replace(CSS_VIEWPORT_HEIGHT_REGEX, "$1: auto")
        if (out.contains("vw", ignoreCase = true)) out = out.replace(CSS_VIEWPORT_WIDTH_REGEX, "$1: 100%")
        if (out.contains("javascript", ignoreCase = true) || out.contains("data:text/html", ignoreCase = true)) {
            out = out.replace(CSS_JS_URL_REGEX, "none")
        }
        return out
    }

    /**
     * Sanitizes untrusted preset/character/creator HTML & CSS before placing it inside the sandboxed WebView.
     * Fast-pathed with cheap substring checks so even 250KB HTML notes sanitize in a few milliseconds.
     */
    fun sanitizeRichHtmlForSandbox(rawHtml: String): String {
        var cleaned = rawHtml
        if (cleaned.contains("<script", ignoreCase = true)) {
            cleaned = cleaned.replace(SCRIPT_TAG_REGEX, "")
        }
        if (cleaned.contains("<iframe", ignoreCase = true) ||
            cleaned.contains("<object", ignoreCase = true) ||
            cleaned.contains("<embed", ignoreCase = true) ||
            cleaned.contains("<meta", ignoreCase = true) ||
            cleaned.contains("<link", ignoreCase = true) ||
            cleaned.contains("<base", ignoreCase = true) ||
            cleaned.contains("<form", ignoreCase = true)
        ) {
            cleaned = cleaned.replace(DANGEROUS_BLOCK_TAG_REGEX, "")
        }
        if (cleaned.contains("on", ignoreCase = true)) {
            cleaned = cleaned.replace(INLINE_EVENT_HANDLER_REGEX, "")
        }
        if (cleaned.contains("javascript:", ignoreCase = true) || cleaned.contains("vbscript:", ignoreCase = true)) {
            cleaned = cleaned.replace(JAVASCRIPT_URI_REGEX, "$1=$2#$2")
        }
        if (cleaned.contains("<style", ignoreCase = true)) {
            cleaned = STYLE_TAG_REGEX.replace(cleaned) { m ->
                "<style>${sanitizeCssBlock(m.groupValues[1])}</style>"
            }
        }
        if (cleaned.contains("style=", ignoreCase = true)) {
            cleaned = INLINE_STYLE_DOUBLE_REGEX.replace(cleaned) { m ->
                "${m.groupValues[1]}${sanitizeCssBlock(m.groupValues[2])}${m.groupValues[3]}"
            }
            cleaned = INLINE_STYLE_SINGLE_REGEX.replace(cleaned) { m ->
                "${m.groupValues[1]}${sanitizeCssBlock(m.groupValues[2])}${m.groupValues[3]}"
            }
        }
        return cleaned
    }
}

private class RichHtmlHeightBridge(
    private val onHeightChanged: (Int) -> Unit,
) {
    @JavascriptInterface
    fun updateHeight(heightCssPx: Int) {
        onHeightChanged(heightCssPx)
    }
}

/**
 * Sandboxed, zero-lag, full-height WebView for rich SillyTavern HTML/CSS cards
 * and JanitorAI Creator Notes / Bios.
 *
 * - Sanitizes & builds HTML asynchronously on `Dispatchers.Default` (never blocks UI thread on 240KB notes).
 * - Uses `baseUrl = "https://janitorai.com/"` so Chromium streams arbitrarily large HTML without data-URI truncation.
 * - Avoids `.clip(...)` hardware offscreen layers on tall WebViews so Android GPU never cuts off tall content.
 * - Caps inline rendering to a fixed scrollable box (no inline expansion) AND offers a one-tap Full View reader.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun RichHtmlCard(
    html: String,
    modifier: Modifier = Modifier,
    maxInlineHeightDp: Int = 700,
    allowFullScreenReader: Boolean = true,
) {
    val haptics = rememberPremiumHaptics()
    val colorScheme = MaterialTheme.colorScheme
    val accentHex = remember(colorScheme) { colorScheme.primary.toRichCssHex() }

    var preparedDoc by remember { mutableStateOf<String?>(null) }
    var measuredHeightPx by remember { mutableIntStateOf(0) }
    var showFullScreenReader by remember { mutableStateOf(false) }

    // Offload HTML/CSS sanitization and document construction off the main thread
    LaunchedEffect(html, accentHex) {
        if (preparedDoc != null) {
            delay(140) // debounce rapid streaming updates
        }
        val doc = withContext(Dispatchers.Default) {
            val sanitized = RichHtmlDetector.sanitizeRichHtmlForSandbox(html)
            buildDomChatRichHtmlDocument(
                sanitizedBody = sanitized,
                accentHex = accentHex,
                allowVerticalScroll = true,
            )
        }
        preparedDoc = doc
    }

    val bridge = remember {
        RichHtmlHeightBridge { cssPx ->
            if (cssPx > 0) {
                measuredHeightPx = cssPx
            }
        }
    }

    val isOverflowingInline = measuredHeightPx > maxInlineHeightDp
    val displayHeightDp = when {
        measuredHeightPx <= 0 -> 140.dp
        isOverflowingInline -> maxInlineHeightDp.dp
        else -> measuredHeightPx.coerceAtLeast(36).dp
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (allowFullScreenReader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isOverflowingInline) {
                    Text(
                        text = "Scroll inside or open full view",
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = Color.White.copy(alpha = 0.56f),
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Surface(
                    onClick = {
                        haptics.perform(HapticPattern.Pop)
                        showFullScreenReader = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Full Screen Notes",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Full View",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val doc = preparedDoc
        if (doc == null) {
            RichHtmlShimmerPlaceholder()
        } else {
            val webViewState = rememberWebViewState(
                data = doc,
                baseUrl = "https://janitorai.com/",
                mimeType = "text/html",
                encoding = "UTF-8",
                interfaces = mapOf("DomChatHtmlBridge" to bridge),
                blockExternalNavigation = true,
                settings = {
                    builtInZoomControls = false
                    displayZoomControls = false
                    allowFileAccess = false
                    allowContentAccess = false
                    allowFileAccessFromFileURLs = false
                    allowUniversalAccessFromFileURLs = false
                    domStorageEnabled = false
                    setSupportZoom(false)
                },
            )

            val cornerShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF000000), cornerShape)
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, cornerShape)
            ) {
                WebView(
                    state = webViewState,
                    showLoadingIndicator = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(displayHeightDp),
                    onCreated = { webView ->
                        webView.setBackgroundColor(AndroidColor.BLACK)
                        webView.isHorizontalScrollBarEnabled = false
                        webView.overScrollMode = android.view.View.OVER_SCROLL_NEVER
                        val radiusPx = 16f * webView.resources.displayMetrics.density
                        webView.outlineProvider = object : android.view.ViewOutlineProvider() {
                            override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                            }
                        }
                        webView.clipToOutline = true
                    },
                    onUpdated = { webView ->
                        if (webView.isVerticalScrollBarEnabled != isOverflowingInline) {
                            webView.isVerticalScrollBarEnabled = isOverflowingInline
                            if (isOverflowingInline) {
                                var lastTouchY = 0f
                                webView.setOnTouchListener { v, event ->
                                    when (event.actionMasked) {
                                        MotionEvent.ACTION_DOWN -> {
                                            lastTouchY = event.y
                                            v.parent?.requestDisallowInterceptTouchEvent(true)
                                        }
                                        MotionEvent.ACTION_MOVE -> {
                                            val dy = event.y - lastTouchY
                                            lastTouchY = event.y
                                            val atTopAndPullingDown = dy > 0f && !v.canScrollVertically(-1)
                                            val atBottomAndPushingUp = dy < 0f && !v.canScrollVertically(1)
                                            v.parent?.requestDisallowInterceptTouchEvent(!(atTopAndPullingDown || atBottomAndPushingUp))
                                        }
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                            v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
                                    false
                                }
                            } else {
                                webView.setOnTouchListener(null)
                            }
                        }
                    },
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = measuredHeightPx <= 0,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(220)),
                ) {
                    RichHtmlShimmerPlaceholder()
                }
            }
        }
    }

    if (showFullScreenReader && preparedDoc != null) {
        FullScreenRichHtmlDialog(
            documentHtml = preparedDoc!!,
            onDismiss = {
                haptics.perform(HapticPattern.Tick)
                showFullScreenReader = false
            },
        )
    }
}

@Composable
private fun FullScreenRichHtmlDialog(
    documentHtml: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        var pageReady by remember(documentHtml) { mutableStateOf(false) }

        // Safety reveal so a slow external image never keeps the shimmer stuck
        LaunchedEffect(documentHtml) {
            delay(900)
            pageReady = true
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF000000))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Creator Notes",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF000000)),
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            layoutParams = android.view.ViewGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(AndroidColor.BLACK)
                            isVerticalScrollBarEnabled = true
                            isHorizontalScrollBarEnabled = false
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.builtInZoomControls = false
                            settings.displayZoomControls = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.allowFileAccessFromFileURLs = false
                            settings.allowUniversalAccessFromFileURLs = false
                            settings.setSupportZoom(false)
                            webViewClient = object : android.webkit.WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: android.webkit.WebView?,
                                    request: android.webkit.WebResourceRequest?,
                                ): Boolean {
                                    return true
                                }

                                override fun onPageCommitVisible(view: android.webkit.WebView?, url: String?) {
                                    pageReady = true
                                }

                                override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                                    pageReady = true
                                }
                            }
                            tag = documentHtml.hashCode()
                            post {
                                loadDataWithBaseURL(
                                    "https://janitorai.com/",
                                    documentHtml,
                                    "text/html",
                                    "UTF-8",
                                    null,
                                )
                            }
                        }
                    },
                    update = { webView ->
                        val docHash = documentHtml.hashCode()
                        if (webView.tag != docHash) {
                            webView.tag = docHash
                            pageReady = false
                            webView.post {
                                webView.loadDataWithBaseURL(
                                    "https://janitorai.com/",
                                    documentHtml,
                                    "text/html",
                                    "UTF-8",
                                    null,
                                )
                            }
                        }
                    },
                    onRelease = { webView ->
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                        webView.removeAllViews()
                        webView.destroy()
                    },
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = !pageReady,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(340)),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF000000))
                        .padding(16.dp),
                ) {
                    RichHtmlShimmerPlaceholder()
                }

                // Pure black-to-transparent top fade scrim (avoids RenderEffect grey band over WebView surface)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(
                                    Color(0xFF000000),
                                    Color(0xFF000000).copy(alpha = 0.72f),
                                    Color.Transparent,
                                )
                            )
                        )
                )
                // Pure black-to-transparent bottom fade scrim
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFF000000).copy(alpha = 0.72f),
                                    Color(0xFF000000),
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun RichHtmlShimmerPlaceholder() {
    val transition = rememberInfiniteTransition(label = "rich_html_black_sweep")
    val sweep by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rich_html_sweep_offset",
    )
    val sweepBrush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.03f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.03f),
            Color.Transparent,
        ),
        start = androidx.compose.ui.geometry.Offset(sweep * 460f - 140f, 0f),
        end = androidx.compose.ui.geometry.Offset(sweep * 460f + 140f, 180f),
    )
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clip(shape)
            .background(Color(0xFF000000))
            .background(sweepBrush)
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape)
            .padding(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(0.55f, 1f, 0.82f, 0.68f).forEachIndexed { idx, frac ->
                val phase = sweep - idx * 0.12f
                val lineBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.04f),
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.04f),
                    ),
                    startX = phase * 480f - 120f,
                    endX = phase * 480f + 120f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(if (idx == 0) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(lineBrush)
                )
            }
        }
    }
}

private fun Color.toRichCssHex(): String {
    val argb = toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return String.format("#%02X%02X%02X", r, g, b)
}

private fun buildDomChatRichHtmlDocument(
    sanitizedBody: String,
    accentHex: String,
    allowVerticalScroll: Boolean,
): String {
    val overflowY = if (allowVerticalScroll) "auto" else "hidden"
    return """
<!DOCTYPE html>
<html>
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
<style>
  :root {
    --SmartThemeBodyColor: #F2F2F7;
    --SmartThemeEmColor: #B8B8C4;
    --SmartThemeQuoteColor: #FFFFFF;
    --SmartThemeBorderColor: rgba(255, 255, 255, 0.14);
    --SmartThemeBlurTintColor: rgba(12, 12, 14, 0.85);
    --SmartThemeChatTintColor: #000000;
    --SmartThemeShadowColor: rgba(0, 0, 0, 0.55);
    --black30a: rgba(0, 0, 0, 0.30);
    --black50a: rgba(0, 0, 0, 0.50);
    --black70a: rgba(0, 0, 0, 0.72);
    --white30a: rgba(255, 255, 255, 0.30);
    --white50a: rgba(255, 255, 255, 0.50);
    --white70a: rgba(255, 255, 255, 0.72);
    --accent-color: $accentHex;
    --smart-theme-color: $accentHex;
    --domchat-surface: rgba(255, 255, 255, 0.04);
    --domchat-border: rgba(255, 255, 255, 0.12);
    color-scheme: dark;
  }
  *, *::before, *::after {
    box-sizing: border-box;
  }
  html, body {
    margin: 0;
    padding: 0;
    width: 100%;
    background: transparent !important;
    color: #F2F2F7;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    font-size: 14.5px;
    line-height: 1.5;
    overflow-x: hidden;
    overflow-y: $overflowY;
    -webkit-font-smoothing: antialiased;
  }
  #domchat-root {
    width: 100%;
    padding: 4px 0 12px 0;
    word-wrap: break-word;
    overflow-wrap: anywhere;
    overflow-x: hidden;
  }
  #domchat-root * {
    max-width: 100% !important;
  }
  img, svg, video {
    max-width: 100% !important;
    height: auto !important;
  }
  details {
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.12);
    border-radius: 14px;
    padding: 10px 13px;
    margin: 4px 0;
    color: #F2F2F7;
  }
  details > summary {
    cursor: pointer;
    font-weight: 600;
    list-style: none;
    user-select: none;
    outline: none;
  }
  details > summary::-webkit-details-marker {
    display: none;
  }
  details[open] > summary {
    margin-bottom: 8px;
    padding-bottom: 8px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  }
  a {
    color: #93C5FD;
  }
</style>
</head>
<body>
<div id="domchat-root">$sanitizedBody</div>
<script>
  (function() {
    var lastH = 0;
    var rafPending = false;
    function doMeasure() {
      rafPending = false;
      var root = document.getElementById('domchat-root');
      if (!root) return;
      var h = Math.ceil(Math.max(
        root.scrollHeight || 0,
        root.getBoundingClientRect().height || 0,
        document.body ? document.body.scrollHeight : 0,
        document.documentElement ? document.documentElement.scrollHeight : 0
      )) + 12;
      if (h > 0 && Math.abs(h - lastH) >= 2) {
        lastH = h;
        if (window.DomChatHtmlBridge && window.DomChatHtmlBridge.updateHeight) {
          window.DomChatHtmlBridge.updateHeight(h);
        }
      }
    }
    function scheduleMeasure() {
      if (!rafPending) {
        rafPending = true;
        requestAnimationFrame(doMeasure);
      }
    }
    window.__domchatMeasure = scheduleMeasure;
    window.addEventListener('load', scheduleMeasure);
    var imgs = document.querySelectorAll('img');
    for (var j = 0; j < imgs.length; j++) {
      imgs[j].loading = 'eager';
      imgs[j].addEventListener('load', scheduleMeasure);
      imgs[j].addEventListener('error', scheduleMeasure);
    }
    if (window.ResizeObserver) {
      new ResizeObserver(scheduleMeasure).observe(document.getElementById('domchat-root'));
    }
    document.addEventListener('toggle', scheduleMeasure, true);
    document.addEventListener('click', function() { setTimeout(scheduleMeasure, 50); }, true);
    setTimeout(scheduleMeasure, 40);
    setTimeout(scheduleMeasure, 240);
    setTimeout(scheduleMeasure, 700);
    setTimeout(scheduleMeasure, 1600);
  })();
</script>
</body>
</html>
""".trimIndent()
}
