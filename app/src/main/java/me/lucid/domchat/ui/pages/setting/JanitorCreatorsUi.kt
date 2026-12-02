package me.lucid.domchat.ui.pages.setting

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import me.lucid.common.http.urlEncode
import me.lucid.common.platform.PlatformHttpClient
import me.lucid.common.platform.PlatformHttpRequest
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.SavedJanitorCreator
import me.lucid.domchat.ui.components.chat.formatRoleplayTextWithCdnImages
import me.lucid.domchat.ui.components.richtext.MarkdownBlock
import me.lucid.domchat.ui.components.richtext.RichHtmlCard
import me.lucid.domchat.ui.components.richtext.RichHtmlDetector
import me.lucid.domchat.ui.components.richtext.SimpleHtmlBlock
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.motion.specularSweepOnTrigger
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.appFieldColors
import me.lucid.domchat.utils.JsonInstant
import java.util.Locale

private val JaiPureBlack = Color(0xFF000000)
private val JaiSolidRed = Color(0xFFE53935)
private val JaiLimitedBg = Color(0xFF0E2C23)
private val JaiLimitedBorder = Color(0xFF2DD4BF)
private val JaiLimitedText = Color(0xFF6EE7B7)
private val JaiActionBtnShape = RoundedCornerShape(12.dp)
private val JaiCardBorder = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.20f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f),
    )
)

@Serializable
data class JanitorCreatorSummary(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "Creator",
    @SerialName("avatar") val avatar: String = "",
    @SerialName("aboutMe") val aboutMe: String = "",
    @SerialName("cleanBio") val cleanBio: String = "",
    @SerialName("followersCount") val followersCount: Long = 0L,
    @SerialName("isVerified") val isVerified: Boolean = false,
    @SerialName("createdAt") val createdAt: String = "",
    @SerialName("botCount") val botCount: Int = 0,
    @SerialName("totalChats") val totalChats: Long = 0L,
    @SerialName("totalMessages") val totalMessages: Long = 0L,
    @SerialName("recentBots") val recentBots: List<JanitorCharacter> = emptyList(),
)

@Serializable
data class JanitorCreatorsResponse(
    @SerialName("creators") val creators: List<JanitorCreatorSummary> = emptyList(),
)

@Serializable
data class JanitorCreatorProfileResponse(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "Creator",
    @SerialName("avatar") val avatar: String = "",
    @SerialName("aboutMe") val aboutMe: String = "",
    @SerialName("cleanBio") val cleanBio: String = "",
    @SerialName("followersCount") val followersCount: Long = 0L,
    @SerialName("isVerified") val isVerified: Boolean = false,
    @SerialName("createdAt") val createdAt: String = "",
    @SerialName("botCount") val botCount: Int = 0,
    @SerialName("totalChats") val totalChats: Long = 0L,
    @SerialName("totalMessages") val totalMessages: Long = 0L,
    @SerialName("bots") val bots: List<JanitorCharacter> = emptyList(),
)

@Serializable
private data class JanitorFollowingCreatorRef(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
)

@Serializable
private data class JanitorFollowingRequest(
    @SerialName("creators") val creators: List<JanitorFollowingCreatorRef>,
    @SerialName("page") val page: Int = 1,
    @SerialName("botsPerCreator") val botsPerCreator: Int = 12,
)

@Serializable
private data class JanitorFollowingResponse(
    @SerialName("page") val page: Int = 1,
    @SerialName("hasMore") val hasMore: Boolean = false,
    @SerialName("creators") val creators: List<JanitorCreatorSummary> = emptyList(),
    @SerialName("latestFeed") val latestFeed: List<JanitorCharacter> = emptyList(),
)

data class JanitorProfileTarget(
    val id: String = "",
    val name: String = "",
    val avatar: String = "",
    val isVerified: Boolean = false,
)

private val CREATOR_MARKDOWN_LINK_REGEX = Regex("""^\[([^\]]+)\]\((https?://[^)]+)\)$""")
private val JAI_PROFILE_URL_REGEX = Regex("""https?://(?:www\.)?janitorai\.com/profiles/([0-9a-fA-F-]+)(?:_profile-of-([^/?#]+))?""")
private val JAI_CHARACTER_URL_REGEX = Regex("""https?://(?:www\.)?janitorai\.com/characters/([0-9a-fA-F-]+)""")

internal fun parseCreatorReference(raw: String): JanitorProfileTarget {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return JanitorProfileTarget()

    val mdMatch = CREATOR_MARKDOWN_LINK_REGEX.matchEntire(trimmed)
    val labelFromMd = mdMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
    val urlOrText = mdMatch?.groupValues?.getOrNull(2)?.trim() ?: trimmed

    val jaiMatch = JAI_PROFILE_URL_REGEX.find(urlOrText)
    if (jaiMatch != null) {
        val profileId = jaiMatch.groupValues.getOrNull(1)?.trim().orEmpty()
        val rawSlug = jaiMatch.groupValues.getOrNull(2)?.trim().orEmpty()
        val decodedSlug = runCatching {
            java.net.URLDecoder.decode(rawSlug, "UTF-8")
        }.getOrDefault(rawSlug).trim().removePrefix("@")
        val resolvedName = labelFromMd.ifBlank { decodedSlug.ifBlank { "Creator" } }
        return JanitorProfileTarget(id = profileId, name = resolvedName)
    }

    if (urlOrText.startsWith("http://", ignoreCase = true) || urlOrText.startsWith("https://", ignoreCase = true)) {
        val cleaned = urlOrText.substringBefore("?").substringBefore("#").trimEnd('/')
        val lastSegment = cleaned.substringAfterLast('/', "").trim()
        val decodedSegment = runCatching {
            java.net.URLDecoder.decode(lastSegment, "UTF-8")
        }.getOrDefault(lastSegment).trim().removePrefix("@")
        val resolvedName = labelFromMd.ifBlank { decodedSegment.ifBlank { "Creator" } }
        return JanitorProfileTarget(id = "", name = resolvedName)
    }

    return JanitorProfileTarget(id = "", name = trimmed.removePrefix("@").ifBlank { trimmed })
}

internal sealed interface CreatorBackendResolution {
    data class Resolved(val target: JanitorProfileTarget) : CreatorBackendResolution
    data object Deleted : CreatorBackendResolution
    data object Unavailable : CreatorBackendResolution
}

internal object CreatorResolutionCache {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, CreatorBackendResolution>()

    fun get(rawCreator: String): CreatorBackendResolution? = cache[rawCreator.trim()]

    fun put(rawCreator: String, resolution: CreatorBackendResolution) {
        val key = rawCreator.trim()
        if (key.isNotEmpty() && resolution !is CreatorBackendResolution.Unavailable) {
            cache[key] = resolution
        }
    }
}

/**
 * Resolves a DataCat / JanitorAI creator or character link against the DomChat backend
 * so imported cards get the real creator username (or Deleted state) automatically.
 */
internal suspend fun resolveJanitorCreatorStatus(
    rawCreator: String,
    httpClient: PlatformHttpClient,
    baseUrl: String = "https://yuki.domcord.org",
): CreatorBackendResolution {
    val trimmed = rawCreator.trim()
    if (trimmed.isEmpty()) return CreatorBackendResolution.Unavailable
    CreatorResolutionCache.get(trimmed)?.let { return it }

    val mdMatch = CREATOR_MARKDOWN_LINK_REGEX.matchEntire(trimmed)
    val urlOrText = mdMatch?.groupValues?.getOrNull(2)?.trim() ?: trimmed

    val jaiProfile = JAI_PROFILE_URL_REGEX.find(urlOrText)
    if (jaiProfile != null) {
        val profileId = jaiProfile.groupValues.getOrNull(1)?.trim().orEmpty()
        if (profileId.isNotEmpty()) {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resp = httpClient.execute(
                        PlatformHttpRequest(
                            method = "GET",
                            url = "$baseUrl/api/creator?id=${profileId.urlEncode()}&sort=latest&page=1",
                        )
                    )
                    when (resp.statusCode) {
                        in 200..299 -> {
                            val decoded = JsonInstant.decodeFromString<JanitorCreatorProfileResponse>(
                                String(resp.body, charset = Charsets.UTF_8)
                            )
                            val realName = decoded.name.trim().takeIf { it.isNotBlank() && it != "Creator" }
                            if (realName != null) {
                                CreatorBackendResolution.Resolved(
                                    JanitorProfileTarget(
                                        id = decoded.id.ifBlank { profileId },
                                        name = realName,
                                        avatar = decoded.avatar,
                                        isVerified = decoded.isVerified,
                                    )
                                )
                            } else {
                                CreatorBackendResolution.Deleted
                            }
                        }
                        404, 410 -> CreatorBackendResolution.Deleted
                        else -> CreatorBackendResolution.Unavailable
                    }
                }.getOrDefault(CreatorBackendResolution.Unavailable)
            }
            CreatorResolutionCache.put(trimmed, result)
            return result
        }
    }

    val jaiChar = JAI_CHARACTER_URL_REGEX.find(urlOrText)
    if (jaiChar != null) {
        val charId = jaiChar.groupValues.getOrNull(1)?.trim().orEmpty()
        if (charId.isNotEmpty()) {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val body = """{"bot_id":"$charId","character_id":"$charId"}""".toByteArray()
                    val resp = httpClient.execute(
                        PlatformHttpRequest(
                            method = "POST",
                            url = "$baseUrl/api/extract",
                            body = body,
                            mediaType = "application/json",
                        )
                    )
                    when (resp.statusCode) {
                        in 200..299 -> {
                            val root = JsonInstant.parseToJsonElement(String(resp.body, charset = Charsets.UTF_8)) as? kotlinx.serialization.json.JsonObject
                            val creatorName = (root?.get("creator") as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?: (root?.get("creatorName") as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()
                                    ?.takeIf { it.isNotBlank() }
                            val creatorId = (root?.get("creatorId") as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim().orEmpty()
                            if (creatorName != null) {
                                CreatorBackendResolution.Resolved(JanitorProfileTarget(id = creatorId, name = creatorName))
                            } else {
                                CreatorBackendResolution.Deleted
                            }
                        }
                        404, 410 -> CreatorBackendResolution.Deleted
                        else -> CreatorBackendResolution.Unavailable
                    }
                }.getOrDefault(CreatorBackendResolution.Unavailable)
            }
            CreatorResolutionCache.put(trimmed, result)
            return result
        }
    }

    return CreatorBackendResolution.Unavailable
}

internal suspend fun resolveJanitorCreatorFromBackend(
    rawCreator: String,
    httpClient: PlatformHttpClient,
    baseUrl: String = "https://yuki.domcord.org",
): JanitorProfileTarget? {
    return (resolveJanitorCreatorStatus(rawCreator, httpClient, baseUrl) as? CreatorBackendResolution.Resolved)?.target
}

internal fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

internal fun isCreatorMatch(saved: SavedJanitorCreator, id: String, name: String): Boolean {
    if (id.isNotBlank() && saved.id.isNotBlank() && saved.id.equals(id, ignoreCase = true)) return true
    if (name.isNotBlank() && saved.name.isNotBlank() && saved.name.equals(name, ignoreCase = true)) return true
    return false
}

/**
 * Shared non-sticky 3-tab segmented bar (Bots | Creators | Following) placed as the first
 * scrollable item inside each JanitorAI Hub tab so it scrolls away cleanly with content.
 */
@Composable
internal fun JanitorHubMainTabBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mainHubTabs = remember { listOf("Bots", "Creators", "Following") }
    me.lucid.domchat.ui.motion.LiquidGlassSegmentedTabs(
        tabs = mainHubTabs,
        selectedIndex = selectedTab,
        onSelect = onSelectTab,
        modifier = modifier,
        height = 42.dp,
        fontSize = 13.sp,
        containerCornerRadius = 14.dp,
        thumbCornerRadius = 10.dp,
    )
}

/**
 * Draws a smooth edge-to-edge specular light sweep using the composable's real pixel width
 * and height so the shimmer always enters from off the left edge, travels cleanly past the
 * right edge, and restarts without cutting off midway on wide high-DPI cards or popovers.
 */
private fun Modifier.janitorSpecularSweep(
    progress: () -> Float,
    peakAlpha: Float,
    edgeAlpha: Float = peakAlpha * 0.28f,
    bandWidthFraction: Float = 0.34f,
    minBandHalfPx: Float = 56f,
    diagonal: Boolean = true,
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@drawBehind
    val p = progress().coerceIn(0f, 1f)
    val bandHalf = maxOf(w * bandWidthFraction, minBandHalfPx)
    val dy = if (diagonal) minOf(h * 0.35f, bandHalf * 0.45f) else 0f
    val startCx = -bandHalf - (dy * dy) / (2f * bandHalf) - 4f
    val endCx = w + bandHalf + (h * dy) / (2f * bandHalf) + 4f
    val cx = startCx + p * (endCx - startCx)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = edgeAlpha),
                Color.White.copy(alpha = peakAlpha),
                Color.White.copy(alpha = edgeAlpha),
                Color.Transparent,
            ),
            start = Offset(cx - bandHalf, 0f),
            end = Offset(cx + bandHalf, dy),
        )
    )
}

/**
 * Pure-black AMOLED liquid-glass light-sweep pill for loading badge/stat slots in popovers
 * without dull flat grey blocks.
 */
@Composable
internal fun JanitorGlassSweepPill(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val transition = rememberInfiniteTransition(label = "jai_glass_pill_sweep")
    val progressState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "jai_glass_pill_offset",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(JaiPureBlack)
            .janitorSpecularSweep(
                progress = { progressState.value },
                peakAlpha = 0.16f,
                edgeAlpha = 0.04f,
                bandWidthFraction = 0.36f,
                minBandHalfPx = 48f,
            )
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape),
    )
}

/**
 * Refined AMOLED liquid-glass content loader for popovers and bio/detail panels:
 * combines the rotating orbital beacon with a travelling specular glass sweep and delicate light filaments.
 */
@Composable
internal fun JanitorGlassContentLoader(
    title: String,
    subtitle: String = "Fetching details...",
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "jai_glass_content_sweep")
    val sweepState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "jai_glass_content_offset",
    )
    val dotPulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "jai_glass_dot_pulse",
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JaiPureBlack)
            .janitorSpecularSweep(
                progress = { sweepState.value },
                peakAlpha = 0.09f,
                edgeAlpha = 0.03f,
                bandWidthFraction = 0.32f,
                minBandHalfPx = 72f,
            )
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape)
            .padding(horizontal = 18.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JanitorOrbitalLoader(modifier = Modifier.size(30.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.45f + 0.2f * dotPulse),
                    )
                }
            }
            // Delicate specular filament lines sweeping cleanly edge-to-edge across pure black
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(1f, 0.86f, 0.62f).forEachIndexed { idx, frac ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.045f))
                            .janitorSpecularSweep(
                                progress = {
                                    val phase = sweepState.value - idx * 0.10f
                                    if (phase < 0f) phase + 1f else phase
                                },
                                peakAlpha = 0.26f,
                                edgeAlpha = 0.08f,
                                bandWidthFraction = 0.28f,
                                minBandHalfPx = 48f,
                                diagonal = false,
                            )
                    )
                }
            }
        }
    }
}

/**
 * Pure-black AMOLED specular light-sweep shimmer block used across cards, skeletons, and loaders.
 */
@Composable
internal fun JanitorShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
) {
    val transition = rememberInfiniteTransition(label = "jai_black_shimmer")
    val sweepState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1550, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "jai_black_shimmer_offset",
    )
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(JaiPureBlack)
            .janitorSpecularSweep(
                progress = { sweepState.value },
                peakAlpha = 0.14f,
                edgeAlpha = 0.03f,
                bandWidthFraction = 0.34f,
                minBandHalfPx = 48f,
            )
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape)
    )
}

@Composable
internal fun JanitorBotCardSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "jai_bot_card_sweep")
    val sweepState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "jai_bot_card_sweep_offset",
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = JaiPureBlack,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .janitorSpecularSweep(
                    progress = { sweepState.value },
                    peakAlpha = 0.085f,
                    edgeAlpha = 0.025f,
                    bandWidthFraction = 0.34f,
                    minBandHalfPx = 64f,
                )
                .padding(11.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.78f).height(13.dp), cornerRadius = 6.dp)
                JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.50f).height(9.dp), cornerRadius = 5.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JanitorShimmerBox(modifier = Modifier.width(44.dp).height(15.dp), cornerRadius = 8.dp)
                    JanitorShimmerBox(modifier = Modifier.width(52.dp).height(15.dp), cornerRadius = 8.dp)
                }
            }
        }
    }
}

@Composable
internal fun JanitorCreatorCardSkeleton() {
    val transition = rememberInfiniteTransition(label = "jai_creator_card_sweep")
    val sweepState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "jai_creator_card_sweep_offset",
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = JaiPureBlack,
        border = BorderStroke(0.5.dp, JaiCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .janitorSpecularSweep(
                    progress = { sweepState.value },
                    peakAlpha = 0.08f,
                    edgeAlpha = 0.025f,
                    bandWidthFraction = 0.32f,
                    minBandHalfPx = 68f,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JanitorShimmerBox(modifier = Modifier.size(46.dp), cornerRadius = 23.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.55f).height(13.dp), cornerRadius = 6.dp)
                    JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.40f).height(10.dp), cornerRadius = 5.dp)
                }
                JanitorShimmerBox(modifier = Modifier.width(74.dp).height(30.dp), cornerRadius = 11.dp)
            }
            JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.88f).height(10.dp), cornerRadius = 5.dp)
        }
    }
}

/**
 * Smooth morphing Load More pill shared across Bots, Creator Profiles, and Latest Feed.
 */
@Composable
internal fun JanitorAnimatedLoadMoreButton(
    isLoading: Boolean,
    label: String = "Load More",
    loadingLabel: String = "Loading more...",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPremiumHaptics()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = {
                if (!isLoading) {
                    haptics.perform(HapticPattern.Pop)
                    onClick()
                }
            },
            shape = JaiActionBtnShape,
            color = JaiPureBlack,
            border = BorderStroke(
                width = if (isLoading) 1.dp else 0.75.dp,
                brush = if (isLoading) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
            ),
            modifier = Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
            ),
        ) {
            AnimatedContent(
                targetState = isLoading,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { if (targetState) it / 5 else -it / 5 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { if (targetState) -it / 5 else it / 5 })
                },
                label = "jai_load_more_morph",
            ) { loading ->
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    if (loading) {
                        JanitorOrbitalLoader(modifier = Modifier.size(18.dp))
                        Text(
                            text = loadingLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    } else {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun JanitorBottomFadeChin(modifier: Modifier = Modifier) {
    me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge(
        modifier = modifier,
        height = 96.dp,
        fromTop = false,
    )
}

/**
 * Crisp NSFW (solid red background + pure white text) or Limited badge.
 */
@Composable
internal fun NsfwOrLimitedPill(
    isNsfw: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (isNsfw) JaiSolidRed else JaiLimitedBg
    val borderColor = if (isNsfw) Color.White.copy(alpha = 0.22f) else JaiLimitedBorder.copy(alpha = 0.65f)
    val textColor = if (isNsfw) Color.White else JaiLimitedText
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(0.6.dp, borderColor, RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isNsfw) "NSFW" else "Limited",
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
        )
    }
}

/**
 * Agency-grade animated Follow / Following button:
 * - Diagonal specular wipe on state inversion (solid white <-> pure-black glass)
 * - Stroke-drawn checkmark on Follow -> Following + spring bounce
 */
@Composable
internal fun AnimatedFollowButton(
    isFollowing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()
    var visualFollowing by remember { mutableStateOf(isFollowing) }
    var pendingTarget by remember { mutableStateOf<Boolean?>(null) }
    var sweepTick by remember { mutableIntStateOf(0) }
    val scaleAnim = remember { Animatable(1f) }

    LaunchedEffect(isFollowing) {
        val pending = pendingTarget
        if (pending == null) {
            visualFollowing = isFollowing
        } else if (isFollowing == pending) {
            pendingTarget = null
            visualFollowing = isFollowing
        }
    }
    LaunchedEffect(pendingTarget) {
        if (pendingTarget != null) {
            delay(900)
            pendingTarget = null
            visualFollowing = isFollowing
        }
    }

    val bgColor by animateColorAsState(
        targetValue = if (visualFollowing) JaiPureBlack else Color.White,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "follow_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (visualFollowing) Color.White else JaiPureBlack,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "follow_fg",
    )

    Surface(
        onClick = {
            val nextFollowing = !visualFollowing
            visualFollowing = nextFollowing
            pendingTarget = nextFollowing
            sweepTick++
            haptics.perform(if (nextFollowing) HapticPattern.Success else HapticPattern.Tick)
            scope.launch {
                scaleAnim.stop()
                scaleAnim.animateTo(0.93f, tween(80, easing = FastOutSlowInEasing))
                scaleAnim.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 280f))
            }
            onClick()
        },
        shape = JaiActionBtnShape,
        color = bgColor,
        border = BorderStroke(
            width = if (visualFollowing) 0.85.dp else 0.5.dp,
            brush = if (visualFollowing) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        ),
        modifier = modifier.graphicsLayer {
            val s = scaleAnim.value
            scaleX = s
            scaleY = s
        },
    ) {
        // Inner Box ensures specularSweepOnTrigger draws strictly inside the visible pill bounds
        // (never bleeding into Surface's outer 48dp minimumInteractiveComponentSize touch padding).
        Box(
            modifier = Modifier
                .clip(JaiActionBtnShape)
                .specularSweepOnTrigger(
                    triggerKey = sweepTick,
                    tint = if (visualFollowing) Color.White else Color.Black,
                    peakAlpha = 0.20f,
                    durationMs = 740,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = visualFollowing,
                transitionSpec = {
                    (fadeIn(tween(240, delayMillis = 50, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(150, easing = FastOutSlowInEasing)))
                },
                label = "follow_btn_content",
            ) { following ->
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 11.dp else 14.dp,
                        vertical = if (compact) 7.dp else 10.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (following) {
                        me.lucid.domchat.ui.motion.AnimatedCheckmarkPath(
                            modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                            color = contentColor,
                            strokeWidth = 2.dp,
                            durationMs = 520,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (following) "Following" else "Follow",
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Agency-grade animated Block / Blocked button:
 * - Optimistic visual state + Animatable bounce eliminates rapid-tap stutters & async DataStore repeats
 * - Specular sheen is clipped strictly inside the visible pill bounds
 */
@Composable
internal fun AnimatedBlockButton(
    isBlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()
    var visualBlocked by remember { mutableStateOf(isBlocked) }
    var pendingTarget by remember { mutableStateOf<Boolean?>(null) }
    var sweepTick by remember { mutableIntStateOf(0) }
    val scaleAnim = remember { Animatable(1f) }

    LaunchedEffect(isBlocked) {
        val pending = pendingTarget
        if (pending == null) {
            visualBlocked = isBlocked
        } else if (isBlocked == pending) {
            pendingTarget = null
            visualBlocked = isBlocked
        }
    }
    LaunchedEffect(pendingTarget) {
        if (pendingTarget != null) {
            delay(900)
            pendingTarget = null
            visualBlocked = isBlocked
        }
    }

    val bgColor by animateColorAsState(
        targetValue = if (visualBlocked) Color(0xFF8C1111) else JaiSolidRed,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "block_bg",
    )

    Surface(
        onClick = {
            val nextBlocked = !visualBlocked
            visualBlocked = nextBlocked
            pendingTarget = nextBlocked
            sweepTick++
            haptics.perform(if (nextBlocked) HapticPattern.Thud else HapticPattern.Tick)
            scope.launch {
                scaleAnim.stop()
                scaleAnim.animateTo(0.93f, tween(80, easing = FastOutSlowInEasing))
                scaleAnim.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 280f))
            }
            onClick()
        },
        shape = JaiActionBtnShape,
        color = bgColor,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        modifier = modifier.graphicsLayer {
            val s = scaleAnim.value
            scaleX = s
            scaleY = s
        },
    ) {
        Box(
            modifier = Modifier
                .clip(JaiActionBtnShape)
                .specularSweepOnTrigger(
                    triggerKey = sweepTick,
                    tint = Color.White,
                    peakAlpha = 0.22f,
                    durationMs = 740,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = visualBlocked,
                transitionSpec = {
                    (fadeIn(tween(240, delayMillis = 50, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(150, easing = FastOutSlowInEasing)))
                },
                label = "block_btn_content",
            ) { blocked ->
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 11.dp else 14.dp,
                        vertical = if (compact) 7.dp else 10.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (blocked) "Blocked" else "Block",
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Tab 1: Creators (unified non-sticky layout: 3 main tabs -> Search bar -> Browse | Blocked sub-tabs -> list).
 */
@Composable
internal fun JanitorCreatorsTab(
    hubTab: Int,
    onSelectHubTab: (Int) -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    httpClient: PlatformHttpClient,
    baseUrl: String,
    followedCreators: List<SavedJanitorCreator>,
    blockedCreators: List<SavedJanitorCreator>,
    onToggleFollow: (SavedJanitorCreator) -> Unit,
    onUnblockCreator: (SavedJanitorCreator) -> Unit,
    onOpenCreatorProfile: (JanitorProfileTarget) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()
    var subTab by remember { mutableIntStateOf(0) } // 0 = Browse, 1 = Blocked
    var creatorSearch by remember { mutableStateOf("") }
    var creators by remember { mutableStateOf<List<JanitorCreatorSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var unblockingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    suspend fun fetchCreators(query: String) {
        isLoading = true
        loadError = null
        var lastError: String? = null
        try {
            val qParam = if (query.isNotBlank()) "&q=${query.trim().urlEncode()}" else ""
            for (attempt in 0 until 3) {
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        val resp = httpClient.execute(
                            PlatformHttpRequest(
                                method = "GET",
                                url = "$baseUrl/api/creators?sort=popular&page=1$qParam",
                            )
                        )
                        if (resp.statusCode in 200..299) {
                            JsonInstant.decodeFromString<JanitorCreatorsResponse>(String(resp.body, Charsets.UTF_8))
                        } else {
                            lastError = "Failed to load creators (HTTP ${resp.statusCode})"
                            null
                        }
                    }
                    if (parsed != null) {
                        creators = parsed.creators
                        lastError = null
                        break
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.message ?: "Failed to load creators"
                }
                if (attempt < 2) {
                    delay(550L * (attempt + 1))
                }
            }
            loadError = lastError
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(creatorSearch) {
        if (creatorSearch.isNotBlank()) delay(350)
        fetchCreators(creatorSearch)
    }

    val canScrollBack by remember { derivedStateOf { listState.canScrollBackward } }
    val topFade by animateFloatAsState(if (canScrollBack) 1f else 0f, tween(200), label = "creators_top_fade")

    val visibleCreators = remember(creators, blockedCreators) {
        creators.filterNot { c -> blockedCreators.any { isCreatorMatch(it, c.id, c.name) } }
    }
    val visibleBlocked = remember(blockedCreators, creatorSearch) {
        val q = creatorSearch.trim()
        if (q.isBlank()) blockedCreators
        else blockedCreators.filter { it.name.contains(q, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = listState, topInsetDp = 0.dp)
                .fadeEdges(topProgress = topFade, fadeHeight = 96f, edgeColor = Color(0xFF000000)),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding + 120.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Search Bar -> Browse | Blocked sub-tabs
            item(key = "creators_unified_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = creatorSearch,
                        onValueChange = { creatorSearch = it },
                        placeholder = { Text("Search creators...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF8A8A96)) },
                        trailingIcon = if (creatorSearch.isNotEmpty()) {
                            {
                                IconButton(onClick = { creatorSearch = "" }) {
                                    Icon(Icons.Rounded.Clear, "Clear", tint = Color(0xFF8A8A96))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = AppShapes.SearchField,
                        colors = appFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.SearchField)
                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, AppShapes.SearchField),
                    )

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val subTabs = listOf(
                            "Browse",
                            "Blocked",
                        )
                        subTabs.forEachIndexed { idx, label ->
                            val selected = subTab == idx
                            val pillShape = RoundedCornerShape(12.dp)
                            Surface(
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    subTab = idx
                                },
                                shape = pillShape,
                                color = JaiPureBlack,
                                border = BorderStroke(
                                    width = if (selected) 0.9.dp else 0.5.dp,
                                    brush = if (selected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }

            item(key = "creators_subtab_animated_content") {
                AnimatedContent(
                    targetState = subTab,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 210f)) { if (forward) it / 3 else -it / 3 } +
                            fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(spring(dampingRatio = 0.88f, stiffness = 230f)) { if (forward) -it / 3 else it / 3 } +
                                fadeOut(tween(220)))
                    },
                    label = "jai_creators_browse_blocked_slide",
                ) { activeSubTab ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = 320f)),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (activeSubTab == 0) {
                            if (isLoading && visibleCreators.isEmpty()) {
                                repeat(5) {
                                    JanitorCreatorCardSkeleton()
                                }
                            } else if (loadError != null && visibleCreators.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = JaiPureBlack,
                                    border = BorderStroke(0.5.dp, JaiCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(loadError.orEmpty(), color = Color(0xFFFF6B6B), fontSize = 13.sp, textAlign = TextAlign.Center)
                                        Surface(
                                            onClick = { scope.launch { fetchCreators(creatorSearch) } },
                                            shape = JaiActionBtnShape,
                                            color = JaiPureBlack,
                                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                        ) {
                                            Text("Retry", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                                        }
                                    }
                                }
                            } else if (visibleCreators.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("No creators found", color = Color.White.copy(alpha = 0.56f), fontSize = 13.5.sp)
                                }
                            } else {
                                visibleCreators.forEach { creator ->
                                    androidx.compose.runtime.key("browse_${creator.id.ifBlank { creator.name }}") {
                                        val isFollowing = followedCreators.any { isCreatorMatch(it, creator.id, creator.name) }
                                        Surface(
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                onOpenCreatorProfile(
                                                    JanitorProfileTarget(
                                                        id = creator.id,
                                                        name = creator.name,
                                                        avatar = creator.avatar,
                                                        isVerified = creator.isVerified,
                                                    )
                                                )
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            color = JaiPureBlack,
                                            border = BorderStroke(0.5.dp, JaiCardBorder),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    CreatorAvatarCircle(avatarUrl = creator.avatar, name = creator.name, sizeDp = 46)
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Text(
                                                                text = creator.name,
                                                                fontSize = 14.5.sp,
                                                                lineHeight = 18.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false),
                                                            )
                                                            if (creator.isVerified) {
                                                                Icon(Icons.Rounded.Verified, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(15.dp))
                                                            }
                                                        }
                                                        Text(
                                                            text = buildString {
                                                                append("${formatCompactCount(creator.followersCount)} followers")
                                                                if (creator.totalChats > 0) append(" · ${formatCompactCount(creator.totalChats)} chats")
                                                            },
                                                            fontSize = 11.5.sp,
                                                            lineHeight = 14.sp,
                                                            color = Color.White.copy(alpha = 0.56f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    AnimatedFollowButton(
                                                        isFollowing = isFollowing,
                                                        compact = true,
                                                        onClick = {
                                                            onToggleFollow(
                                                                SavedJanitorCreator(
                                                                    id = creator.id,
                                                                    name = creator.name,
                                                                    avatar = creator.avatar,
                                                                    isVerified = creator.isVerified,
                                                                )
                                                            )
                                                        },
                                                    )
                                                }
                                                if (creator.cleanBio.isNotBlank()) {
                                                    Text(
                                                        text = creator.cleanBio.replace('\n', ' ').trim(),
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = Color.White.copy(alpha = 0.68f),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // BLOCKED CREATORS with silky slide-out + shrink animation on Unblock
                            if (visibleBlocked.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = JaiPureBlack,
                                    border = BorderStroke(0.5.dp, JaiCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = JaiPureBlack,
                                            border = BorderStroke(0.75.dp, LiquidGlassTokens.SpecularBorderBrush),
                                            modifier = Modifier.size(56.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Block,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.88f),
                                                    modifier = Modifier.size(26.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (creatorSearch.isNotBlank()) "No blocked creators match \"$creatorSearch\"" else "No blocked creators",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Bots from creators you block will automatically be hidden from your browse and search feeds.",
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            color = Color.White.copy(alpha = 0.56f),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            } else {
                                visibleBlocked.forEach { blocked ->
                                    val blockedKey = blocked.id.ifBlank { blocked.name }
                                    androidx.compose.runtime.key("blocked_$blockedKey") {
                                        val isUnblocking = blockedKey in unblockingKeys
                                        AnimatedVisibility(
                                            visible = !isUnblocking,
                                            exit = androidx.compose.animation.shrinkVertically(
                                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
                                            ) + slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)),
                                        ) {
                                            Surface(
                                                onClick = {
                                                    haptics.perform(HapticPattern.Pop)
                                                    onOpenCreatorProfile(
                                                        JanitorProfileTarget(
                                                            id = blocked.id,
                                                            name = blocked.name,
                                                            avatar = blocked.avatar,
                                                            isVerified = blocked.isVerified,
                                                        )
                                                    )
                                                },
                                                shape = RoundedCornerShape(18.dp),
                                                color = JaiPureBlack,
                                                border = BorderStroke(0.5.dp, JaiCardBorder),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    CreatorAvatarCircle(avatarUrl = blocked.avatar, name = blocked.name, sizeDp = 42)
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Text(
                                                            text = blocked.name,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "Hidden from Bots & Browse",
                                                            fontSize = 11.5.sp,
                                                            color = Color.White.copy(alpha = 0.52f),
                                                        )
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            if (!isUnblocking) {
                                                                haptics.perform(HapticPattern.Pop)
                                                                unblockingKeys = unblockingKeys + blockedKey
                                                                scope.launch {
                                                                    delay(240)
                                                                    onUnblockCreator(blocked)
                                                                    unblockingKeys = unblockingKeys - blockedKey
                                                                }
                                                            }
                                                        },
                                                        shape = JaiActionBtnShape,
                                                        color = JaiPureBlack,
                                                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                                    ) {
                                                        Text(
                                                            text = "Unblock",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color.White,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        JanitorBottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Tab 2: Following feed (unified non-sticky layout: 3 main tabs -> Search bar -> Followed count badge -> Latest Feed -> Creators).
 */
@Composable
internal fun JanitorFollowingTab(
    hubTab: Int,
    onSelectHubTab: (Int) -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    httpClient: PlatformHttpClient,
    baseUrl: String,
    followedCreators: List<SavedJanitorCreator>,
    onToggleFollow: (SavedJanitorCreator) -> Unit,
    onOpenCreatorProfile: (JanitorProfileTarget) -> Unit,
    onOpenLatestFeed: (List<JanitorCharacter>, Boolean) -> Unit,
    onSelectBot: (JanitorCharacter) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val haptics = rememberPremiumHaptics()
    var bundles by remember { mutableStateOf<List<JanitorCreatorSummary>>(emptyList()) }
    var latestFeed by remember { mutableStateOf<List<JanitorCharacter>>(emptyList()) }
    var latestFeedHasMore by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val followedKey = remember(followedCreators) {
        followedCreators.joinToString("|") { "${it.id}:${it.name}" }
    }

    LaunchedEffect(followedKey) {
        if (followedCreators.isEmpty()) {
            bundles = emptyList()
            latestFeed = emptyList()
            latestFeedHasMore = false
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        try {
            val result = withContext(Dispatchers.IO) {
                val reqBody = JsonInstant.encodeToString(
                    JanitorFollowingRequest(
                        creators = followedCreators.map { JanitorFollowingCreatorRef(id = it.id, name = it.name) },
                        page = 1,
                        botsPerCreator = 12,
                    )
                ).toByteArray()
                val resp = httpClient.execute(
                    PlatformHttpRequest(
                        method = "POST",
                        url = "$baseUrl/api/following",
                        body = reqBody,
                        mediaType = "application/json",
                    )
                )
                if (resp.statusCode in 200..299) {
                    val parsed = JsonInstant.decodeFromString<JanitorFollowingResponse>(String(resp.body, Charsets.UTF_8))
                    val feed = parsed.latestFeed.ifEmpty {
                        parsed.creators.flatMap { it.recentBots }
                            .distinctBy { it.id }
                            .sortedByDescending { it.createdAt.orEmpty() }
                    }
                    Triple(parsed.creators, feed, parsed.hasMore)
                } else null
            }
            if (result != null) {
                bundles = result.first
                latestFeed = result.second
                latestFeedHasMore = result.third
            }
        } catch (_: Exception) {
        } finally {
            isLoading = false
        }
    }

    val canScrollBack by remember { derivedStateOf { listState.canScrollBackward } }
    val topFade by animateFloatAsState(if (canScrollBack) 1f else 0f, tween(200), label = "following_top_fade")

    val allCreatorRows = remember(bundles, followedCreators) {
        if (bundles.isNotEmpty()) {
            bundles
        } else {
            followedCreators.map {
                JanitorCreatorSummary(id = it.id, name = it.name, avatar = it.avatar, isVerified = it.isVerified)
            }
        }
    }

    val filteredCreatorRows = remember(allCreatorRows, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) allCreatorRows
        else allCreatorRows.filter { creator ->
            creator.name.contains(q, ignoreCase = true) ||
                creator.recentBots.any { it.name.contains(q, ignoreCase = true) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = listState, topInsetDp = 0.dp)
                .fadeEdges(topProgress = topFade, fadeHeight = 96f, edgeColor = Color(0xFF000000)),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding + 120.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Search Bar -> Followed count badge
            item(key = "following_unified_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search followed creators or bots...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF8A8A96)) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, "Clear", tint = Color(0xFF8A8A96))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = AppShapes.SearchField,
                        colors = appFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.SearchField)
                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, AppShapes.SearchField),
                    )

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JaiPureBlack,
                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        ) {
                            Text(
                                text = "${followedCreators.size} Followed Creator${if (followedCreators.size == 1) "" else "s"}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        if (latestFeed.isNotEmpty()) {
                            Text(
                                text = "${latestFeed.size} recent releases",
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.52f),
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                }
            }

            if (followedCreators.isEmpty()) {
                item(key = "following_empty") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = JaiPureBlack,
                        border = BorderStroke(0.5.dp, JaiCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = JaiPureBlack,
                                border = BorderStroke(0.75.dp, LiquidGlassTokens.SpecularBorderBrush),
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Text("Not following anyone yet", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Text(
                                text = "Follow creators from the Creators tab or any bot card to see their newest releases right here.",
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = Color.White.copy(alpha = 0.56f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                // LATEST FEED CARD ABOVE THE CREATORS
                if (searchQuery.isBlank()) {
                    item(key = "following_latest_feed_card") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = JaiPureBlack,
                            border = BorderStroke(0.75.dp, LiquidGlassTokens.SpecularBorderBrush),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.perform(HapticPattern.Pop)
                                            onOpenLatestFeed(latestFeed, latestFeedHasMore)
                                        }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Latest Feed",
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Newest bots from everyone you follow",
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.56f),
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            onOpenLatestFeed(latestFeed, latestFeedHasMore)
                                        },
                                        shape = CircleShape,
                                        color = JaiPureBlack,
                                        border = BorderStroke(0.75.dp, LiquidGlassTokens.SpecularBorderBrush),
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = "Open Latest Feed",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                if (isLoading && latestFeed.isEmpty()) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(4, key = { "lf_skel_$it" }) {
                                            JanitorBotCardSkeleton(modifier = Modifier.width(154.dp))
                                        }
                                    }
                                } else if (latestFeed.isEmpty()) {
                                    Text(
                                        text = "No recent bots found yet",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.5f),
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(latestFeed.take(12), key = { "lf_${it.id}" }) { bot ->
                                            CharacterCard(
                                                character = bot,
                                                onClick = {
                                                    onSelectBot(bot)
                                                },
                                                modifier = Modifier.width(154.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading && bundles.isEmpty()) {
                    items(3, key = { "fol_skel_$it" }) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = JaiPureBlack,
                            border = BorderStroke(0.5.dp, JaiCardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    JanitorShimmerBox(modifier = Modifier.size(44.dp), cornerRadius = 22.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(14.dp), cornerRadius = 6.dp)
                                        JanitorShimmerBox(modifier = Modifier.fillMaxWidth(0.35f).height(11.dp), cornerRadius = 5.dp)
                                    }
                                    JanitorShimmerBox(modifier = Modifier.width(84.dp).height(30.dp), cornerRadius = 11.dp)
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(3, key = { "fol_bot_skel_$it" }) {
                                        JanitorBotCardSkeleton(modifier = Modifier.width(154.dp))
                                    }
                                }
                            }
                        }
                    }
                } else if (filteredCreatorRows.isEmpty()) {
                    item(key = "following_no_match") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No followed creators match \"$searchQuery\"",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.56f),
                            )
                        }
                    }
                } else {
                    items(filteredCreatorRows, key = { it.id.ifBlank { it.name } }) { creator ->
                        val stillFollowing = followedCreators.any { isCreatorMatch(it, creator.id, creator.name) }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = JaiPureBlack,
                            border = BorderStroke(0.5.dp, JaiCardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Creator header row: PFP, Name, Following button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.perform(HapticPattern.Pop)
                                            onOpenCreatorProfile(
                                                JanitorProfileTarget(
                                                    id = creator.id,
                                                    name = creator.name,
                                                    avatar = creator.avatar,
                                                    isVerified = creator.isVerified,
                                                )
                                            )
                                        }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CreatorAvatarCircle(avatarUrl = creator.avatar, name = creator.name, sizeDp = 44)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = creator.name,
                                                fontSize = 14.5.sp,
                                                lineHeight = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (creator.isVerified) {
                                                Icon(Icons.Rounded.Verified, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Text(
                                            text = "${formatCompactCount(creator.followersCount)} followers · ${creator.botCount} bots",
                                            fontSize = 11.5.sp,
                                            lineHeight = 14.sp,
                                            color = Color.White.copy(alpha = 0.54f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    AnimatedFollowButton(
                                        isFollowing = stillFollowing,
                                        compact = true,
                                        onClick = {
                                            onToggleFollow(
                                                SavedJanitorCreator(
                                                    id = creator.id,
                                                    name = creator.name,
                                                    avatar = creator.avatar,
                                                    isVerified = creator.isVerified,
                                                )
                                            )
                                        },
                                    )
                                }

                                // Horizontal row using EXACT normal CharacterCard style
                                if (creator.recentBots.isEmpty()) {
                                    Text(
                                        text = if (isLoading) "Loading recent bots..." else "No recent bots yet",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.48f),
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    )
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(creator.recentBots, key = { it.id }) { bot ->
                                            CharacterCard(
                                                character = bot,
                                                onClick = {
                                                    onSelectBot(bot)
                                                },
                                                modifier = Modifier.width(154.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        JanitorBottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Full-screen sliding Latest Feed view (opened from Following -> Latest Feed card).
 * Includes title, search bar, sorting, 2-column normal CharacterCard grid, and smooth Load More pagination.
 */
@Composable
internal fun JanitorLatestFeedOverlay(
    visible: Boolean,
    initialBots: List<JanitorCharacter>,
    initialHasMore: Boolean,
    followedCreators: List<SavedJanitorCreator>,
    httpClient: PlatformHttpClient,
    baseUrl: String,
    onSelectBot: (JanitorCharacter) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = visible) {
        onClose()
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 360f)) { it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 400f)) { it } + fadeOut(tween(160)),
    ) {
        val haptics = rememberPremiumHaptics()
        val scope = rememberCoroutineScope()
        var bots by remember(initialBots) { mutableStateOf(initialBots) }
        var pageNum by remember { mutableIntStateOf(1) }
        var hasMore by remember(initialHasMore) { mutableStateOf(initialHasMore) }
        var isLoadingMore by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var sortKey by remember { mutableStateOf("latest") }

        val displayedBots = remember(bots, searchQuery, sortKey) {
            val q = searchQuery.trim()
            val filtered = if (q.isBlank()) bots else bots.filter { b ->
                b.name.contains(q, ignoreCase = true) ||
                    b.resolvedCreatorName().contains(q, ignoreCase = true) ||
                    b.tags.any { it.contains(q, ignoreCase = true) }
            }
            when (sortKey) {
                "popular" -> filtered.sortedByDescending { it.chatCount }
                "messages" -> filtered.sortedByDescending { it.messageCount }
                "az" -> filtered.sortedBy { it.name.lowercase() }
                else -> filtered.sortedByDescending { it.createdAt.orEmpty() }
            }
        }

        val gridState = rememberLazyGridState()
        val canScrollBack by remember { derivedStateOf { gridState.canScrollBackward } }
        val topFade by animateFloatAsState(if (canScrollBack) 1f else 0f, tween(200), label = "latest_feed_top_fade")

        Surface(modifier = Modifier.fillMaxSize(), color = JaiPureBlack) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            onClose()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Latest Feed",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "${displayedBots.size} bots from ${followedCreators.size} creators",
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.56f),
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .settingsEdgeBlur(gridState = gridState)
                            .fadeEdges(topProgress = topFade, fadeHeight = 96f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "lf_search_sort") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search latest bots or creators...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF8A8A96)) },
                                    trailingIcon = if (searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Rounded.Clear, "Clear", tint = Color(0xFF8A8A96))
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = AppShapes.SearchField,
                                    colors = appFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.SearchField)
                                        .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, AppShapes.SearchField),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "latest" to "Latest",
                                        "popular" to "Most Chats",
                                        "messages" to "Most Msgs",
                                        "az" to "A-Z",
                                    ).forEach { (key, title) ->
                                        val sel = sortKey == key
                                        val shape = RoundedCornerShape(11.dp)
                                        Surface(
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                sortKey = key
                                            },
                                            shape = shape,
                                            color = JaiPureBlack,
                                            border = BorderStroke(
                                                width = if (sel) 1.dp else 0.5.dp,
                                                brush = if (sel) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                            ),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = title,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.58f),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (displayedBots.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "lf_empty") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "No bots match \"$searchQuery\"" else "No bots loaded yet",
                                        fontSize = 13.5.sp,
                                        color = Color.White.copy(alpha = 0.56f),
                                    )
                                }
                            }
                        } else {
                            items(displayedBots, key = { it.id }) { bot ->
                                CharacterCard(
                                    character = bot,
                                    onClick = {
                                        onSelectBot(bot)
                                    },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }

                        if (hasMore && followedCreators.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "lf_load_more") {
                                JanitorAnimatedLoadMoreButton(
                                    isLoading = isLoadingMore,
                                    onClick = {
                                        scope.launch {
                                            isLoadingMore = true
                                            try {
                                                val nextPage = pageNum + 1
                                                val currentBots = bots
                                                val pageResult = withContext(Dispatchers.IO) {
                                                    val reqBody = JsonInstant.encodeToString(
                                                        JanitorFollowingRequest(
                                                            creators = followedCreators.map { JanitorFollowingCreatorRef(id = it.id, name = it.name) },
                                                            page = nextPage,
                                                            botsPerCreator = 12,
                                                        )
                                                    ).toByteArray()
                                                    val resp = httpClient.execute(
                                                        PlatformHttpRequest(
                                                            method = "POST",
                                                            url = "$baseUrl/api/following",
                                                            body = reqBody,
                                                            mediaType = "application/json",
                                                        )
                                                    )
                                                    if (resp.statusCode in 200..299) {
                                                        val parsed = JsonInstant.decodeFromString<JanitorFollowingResponse>(String(resp.body, Charsets.UTF_8))
                                                        val newOnes = parsed.latestFeed.ifEmpty {
                                                            parsed.creators.flatMap { it.recentBots }
                                                        }
                                                        val merged = if (newOnes.isEmpty()) null else (currentBots + newOnes).distinctBy { it.id }
                                                        Pair(merged, parsed.hasMore)
                                                    } else null
                                                }
                                                if (pageResult != null) {
                                                    val (merged, more) = pageResult
                                                    if (merged == null) {
                                                        hasMore = false
                                                    } else {
                                                        bots = merged
                                                        pageNum = nextPage
                                                        hasMore = more
                                                    }
                                                }
                                            } catch (_: Exception) {
                                            } finally {
                                                isLoadingMore = false
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                    JanitorBottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

/**
 * Full-screen bannerless Creator Profile that slides smoothly horizontally over JanitorAI Hub.
 * Features: PFP, display name, handle, shimmer-animated stats row, side-by-side animated Follow & Block buttons,
 * silky animated Bio preview + Expand button with sanitized bio CSS, character search bar, sortable bot grid,
 * and smooth animated Load More button.
 */
@Composable
internal fun JanitorCreatorProfileOverlay(
    target: JanitorProfileTarget?,
    httpClient: PlatformHttpClient,
    baseUrl: String,
    followedCreators: List<SavedJanitorCreator>,
    blockedCreators: List<SavedJanitorCreator>,
    onToggleFollow: (SavedJanitorCreator) -> Unit,
    onToggleBlock: (SavedJanitorCreator) -> Unit,
    onSelectBot: (JanitorCharacter) -> Unit,
    onClose: () -> Unit,
) {
    var lastTarget by remember { mutableStateOf<JanitorProfileTarget?>(null) }
    if (target != null) {
        lastTarget = target
    }

    BackHandler(enabled = target != null) {
        onClose()
    }

    AnimatedVisibility(
        visible = target != null,
        enter = slideInHorizontally(spring(dampingRatio = 0.88f, stiffness = 220f)) { it } + fadeIn(tween(300)),
        exit = slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 260f)) { it } + fadeOut(tween(240)),
    ) {
        val activeTarget = target ?: lastTarget ?: return@AnimatedVisibility
        JanitorCreatorProfileScreen(
            target = activeTarget,
            httpClient = httpClient,
            baseUrl = baseUrl,
            followedCreators = followedCreators,
            blockedCreators = blockedCreators,
            onToggleFollow = onToggleFollow,
            onToggleBlock = onToggleBlock,
            onSelectBot = onSelectBot,
            onClose = onClose,
        )
    }
}

@Composable
private fun JanitorCreatorProfileScreen(
    target: JanitorProfileTarget,
    httpClient: PlatformHttpClient,
    baseUrl: String,
    followedCreators: List<SavedJanitorCreator>,
    blockedCreators: List<SavedJanitorCreator>,
    onToggleFollow: (SavedJanitorCreator) -> Unit,
    onToggleBlock: (SavedJanitorCreator) -> Unit,
    onSelectBot: (JanitorCharacter) -> Unit,
    onClose: () -> Unit,
) {
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()

    var profile by remember(target.id, target.name) { mutableStateOf<JanitorCreatorProfileResponse?>(null) }
    var bots by remember(target.id, target.name) { mutableStateOf<List<JanitorCharacter>>(emptyList()) }
    var isLoading by remember(target.id, target.name) { mutableStateOf(true) }
    var isLoadingMore by remember(target.id, target.name) { mutableStateOf(false) }
    var errorMsg by remember(target.id, target.name) { mutableStateOf<String?>(null) }
    var botSort by remember(target.id, target.name) { mutableStateOf("latest") }
    var botPage by remember(target.id, target.name) { mutableIntStateOf(1) }
    var botSearch by remember(target.id, target.name) { mutableStateOf("") }
    var bioExpanded by remember(target.id, target.name) { mutableStateOf(false) }

    suspend fun loadProfile(sort: String, pageNum: Int, append: Boolean) {
        if (append) isLoadingMore = true else {
            isLoading = true
            errorMsg = null
        }
        try {
            val queryPart = if (target.id.isNotBlank()) {
                "id=${target.id.urlEncode()}"
            } else {
                "name=${target.name.urlEncode()}"
            }
            val currentBots = if (append) bots else emptyList()
            val loadResult = withContext(Dispatchers.IO) {
                val resp = httpClient.execute(
                    PlatformHttpRequest(
                        method = "GET",
                        url = "$baseUrl/api/creator?$queryPart&sort=$sort&page=$pageNum",
                    )
                )
                if (resp.statusCode in 200..299) {
                    val parsed = JsonInstant.decodeFromString<JanitorCreatorProfileResponse>(String(resp.body, Charsets.UTF_8))
                    val mergedBots = if (append) (currentBots + parsed.bots).distinctBy { it.id } else parsed.bots
                    Triple(parsed, mergedBots, null as String?)
                } else {
                    Triple(null, null, "Could not load creator profile (HTTP ${resp.statusCode})")
                }
            }
            if (loadResult.first != null && loadResult.second != null) {
                profile = loadResult.first
                bots = loadResult.second!!
            } else if (!append && loadResult.third != null) {
                errorMsg = loadResult.third
            }
        } catch (e: Exception) {
            if (!append) errorMsg = e.message ?: "Failed to load creator profile"
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(target.id, target.name, botSort) {
        botPage = 1
        loadProfile(botSort, 1, append = false)
    }

    val resolvedId = profile?.id?.ifBlank { target.id } ?: target.id
    val resolvedName = profile?.name?.ifBlank { target.name } ?: target.name.ifBlank { "Creator" }
    val resolvedAvatar = profile?.avatar?.ifBlank { target.avatar } ?: target.avatar
    val resolvedVerified = profile?.isVerified ?: target.isVerified
    val savedRef = SavedJanitorCreator(
        id = resolvedId,
        name = resolvedName,
        avatar = resolvedAvatar,
        isVerified = resolvedVerified,
    )
    val isFollowing = followedCreators.any { isCreatorMatch(it, resolvedId, resolvedName) }
    val isBlocked = blockedCreators.any { isCreatorMatch(it, resolvedId, resolvedName) }

    val filteredBots = remember(bots, botSearch) {
        val q = botSearch.trim()
        if (q.isBlank()) bots
        else bots.filter { b ->
            b.name.contains(q, ignoreCase = true) ||
                b.tags.any { it.contains(q, ignoreCase = true) } ||
                b.description.orEmpty().take(1500).contains(q, ignoreCase = true)
        }
    }

    val gridState = rememberLazyGridState()
    val canScrollBack by remember { derivedStateOf { gridState.canScrollBackward } }
    val topFade by animateFloatAsState(if (canScrollBack) 1f else 0f, tween(200), label = "creator_profile_top_fade")

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = JaiPureBlack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = {
                        haptics.perform(HapticPattern.Pop)
                        onClose()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = resolvedName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .settingsEdgeBlur(gridState = gridState)
                        .fadeEdges(topProgress = topFade, fadeHeight = 96f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Bannerless Profile Hero Card
                    item(span = { GridItemSpan(maxLineSpan) }, key = "profile_hero") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = JaiPureBlack,
                            border = BorderStroke(0.5.dp, JaiCardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    CreatorAvatarCircle(avatarUrl = resolvedAvatar, name = resolvedName, sizeDp = 68)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = resolvedName,
                                                fontSize = 18.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (resolvedVerified) {
                                                Icon(Icons.Rounded.Verified, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        val handle = "@${resolvedName.lowercase().replace(Regex("\\s+"), "")}"
                                        val joinedYear = profile?.createdAt?.take(4)?.takeIf { it.length == 4 }
                                        Text(
                                            text = if (joinedYear != null) "$handle · Joined $joinedYear" else handle,
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.56f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                // Stats Row with smooth shimmer skeleton while profile is loading
                                val statsLoading = isLoading && profile == null
                                val initialFollowing = remember(target.id, target.name) { isFollowing }
                                val followerDelta = (if (isFollowing) 1L else 0L) - (if (initialFollowing) 1L else 0L)
                                val displayFollowers = ((profile?.followersCount ?: 0L) + followerDelta).coerceAtLeast(0L)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ProfileStatChip(
                                        label = "Followers",
                                        value = formatCompactCount(displayFollowers),
                                        isLoading = statsLoading,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ProfileStatChip(
                                        label = "Bots",
                                        value = (profile?.botCount ?: bots.size).toString(),
                                        isLoading = statsLoading,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ProfileStatChip(
                                        label = "Chats",
                                        value = formatCompactCount(profile?.totalChats ?: 0L),
                                        isLoading = statsLoading,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ProfileStatChip(
                                        label = "Msgs",
                                        value = formatCompactCount(profile?.totalMessages ?: 0L),
                                        isLoading = statsLoading,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                // Side-by-side animated Follow & Block buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AnimatedFollowButton(
                                        isFollowing = isFollowing,
                                        onClick = { onToggleFollow(savedRef) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    AnimatedBlockButton(
                                        isBlocked = isBlocked,
                                        onClick = { onToggleBlock(savedRef) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Bio Card (liquid-glass loader while loading, silky animated preview + expand/collapse once loaded)
                    val rawBioHtml = profile?.aboutMe.orEmpty().trim()
                    val cleanBioText = profile?.cleanBio.orEmpty().trim()
                    if (isLoading && profile == null) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "profile_bio_skel") {
                            JanitorGlassContentLoader(
                                title = "Loading creator bio",
                                subtitle = "Preparing profile notes...",
                            )
                        }
                    } else if (rawBioHtml.isNotBlank() || cleanBioText.isNotBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "profile_bio") {
                            val hasRichCss = remember(rawBioHtml) {
                                RichHtmlDetector.isRichStyledHtmlBlock(rawBioHtml) ||
                                    rawBioHtml.contains("<style", ignoreCase = true)
                            }
                            val hasHtml = remember(rawBioHtml) {
                                hasRichCss ||
                                    rawBioHtml.contains("<p", ignoreCase = true) ||
                                    rawBioHtml.contains("<div", ignoreCase = true) ||
                                    rawBioHtml.contains("<img", ignoreCase = true) ||
                                    rawBioHtml.contains("<br", ignoreCase = true)
                            }
                            val isLongBio = cleanBioText.length > 150 || rawBioHtml.length > 240
                            val canExpandTextBio = isLongBio && !hasRichCss
                            val arrowRotation by animateFloatAsState(
                                targetValue = if (bioExpanded) 180f else 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                                label = "bio_arrow_rot",
                            )
                            val fadeScrimAlpha by animateFloatAsState(
                                targetValue = if (!bioExpanded && canExpandTextBio) 1f else 0f,
                                animationSpec = tween(240),
                                label = "bio_scrim_alpha",
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = JaiPureBlack,
                                border = BorderStroke(0.5.dp, JaiCardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(
                                            animationSpec = spring(
                                                dampingRatio = 0.86f,
                                                stiffness = 280f,
                                            )
                                        )
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Creator Bio",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.65f),
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (!bioExpanded && canExpandTextBio) {
                                                    Modifier.heightIn(max = 136.dp)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        when {
                                            hasRichCss -> {
                                                RichHtmlCard(
                                                    html = rawBioHtml,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    maxInlineHeightDp = 340,
                                                    allowFullScreenReader = true,
                                                )
                                            }
                                            hasHtml -> {
                                                SimpleHtmlBlock(html = rawBioHtml)
                                            }
                                            else -> {
                                                MarkdownBlock(
                                                    content = formatRoleplayTextWithCdnImages(cleanBioText),
                                                )
                                            }
                                        }

                                        if (fadeScrimAlpha > 0.01f) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .alpha(fadeScrimAlpha)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, JaiPureBlack)
                                                        )
                                                    )
                                            )
                                        }
                                    }

                                    if (canExpandTextBio) {
                                        Surface(
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                bioExpanded = !bioExpanded
                                            },
                                            shape = JaiActionBtnShape,
                                            color = JaiPureBlack,
                                            border = BorderStroke(
                                                width = if (bioExpanded) 1.dp else 0.5.dp,
                                                brush = if (bioExpanded) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                AnimatedContent(
                                                    targetState = bioExpanded,
                                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                                    label = "bio_expand_label",
                                                ) { expanded ->
                                                    Text(
                                                        text = if (expanded) "Show Less" else "Expand Bio",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White.copy(alpha = 0.9f),
                                                    )
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier
                                                        .size(17.dp)
                                                        .rotate(arrowRotation),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Character search bar + Sort controls for creator's bots
                    item(span = { GridItemSpan(maxLineSpan) }, key = "profile_bots_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 10.dp),
                        ) {
                            OutlinedTextField(
                                value = botSearch,
                                onValueChange = { botSearch = it },
                                placeholder = {
                                    Text(
                                        "Search ${resolvedName}'s characters...",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF8A8A96)) },
                                trailingIcon = if (botSearch.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { botSearch = "" }) {
                                            Icon(Icons.Rounded.Clear, "Clear", tint = Color(0xFF8A8A96))
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = AppShapes.SearchField,
                                colors = appFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AppShapes.SearchField)
                                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, AppShapes.SearchField),
                            )

                            Spacer(Modifier.height(20.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (botSearch.isBlank()) "Bots (${profile?.botCount ?: bots.size})" else "Matches (${filteredBots.size})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = JaiPureBlack,
                                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        listOf("latest" to "Latest", "popular" to "Popular", "trending" to "Trending").forEach { (key, label) ->
                                            val sel = botSort == key
                                            val chipShape = RoundedCornerShape(10.dp)
                                            Box(
                                                modifier = Modifier
                                                    .clip(chipShape)
                                                    .background(if (sel) JaiPureBlack else Color.Transparent)
                                                    .then(
                                                        if (sel) Modifier.border(1.dp, LiquidGlassTokens.SpecularBorderBrush, chipShape)
                                                        else Modifier
                                                    )
                                                    .clickable {
                                                        haptics.perform(HapticPattern.Pop)
                                                        botSort = key
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text(
                                                    text = label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.56f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading && bots.isEmpty()) {
                        items(4, key = { "prof_bot_skel_$it" }) {
                            JanitorBotCardSkeleton()
                        }
                    } else if (errorMsg != null && bots.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "profile_error") {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFFF6B6B),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            )
                        }
                    } else if (filteredBots.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "profile_no_bots") {
                            Text(
                                text = if (botSearch.isNotBlank()) "No characters match \"$botSearch\"." else "No public bots found for this creator.",
                                color = Color.White.copy(alpha = 0.54f),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            )
                        }
                    } else {
                        items(filteredBots, key = { it.id }) { bot ->
                            CharacterCard(
                                character = bot,
                                onClick = { onSelectBot(bot) },
                                modifier = Modifier.animateItem(),
                            )
                        }

                        val totalCount = profile?.botCount ?: bots.size
                        if (bots.size < totalCount) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "profile_load_more") {
                                JanitorAnimatedLoadMoreButton(
                                    isLoading = isLoadingMore,
                                    onClick = {
                                        botPage++
                                        scope.launch { loadProfile(botSort, botPage, append = true) }
                                    },
                                )
                            }
                        }
                    }
                }
                JanitorBottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun ProfileStatChip(
    label: String,
    value: String,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = JaiPureBlack,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AnimatedContent(
                targetState = isLoading,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "stat_chip_load",
            ) { loading ->
                if (loading) {
                    JanitorGlassSweepPill(modifier = Modifier.width(38.dp).height(15.dp), cornerRadius = 6.dp)
                } else {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (slideInVertically(spring(dampingRatio = 0.82f, stiffness = 420f)) { -it / 2 } + fadeIn(tween(180))) togetherWith
                                (slideOutVertically(tween(140)) { it / 2 } + fadeOut(tween(140)))
                        },
                        label = "stat_chip_value_roll",
                    ) { displayVal ->
                        Text(
                            text = displayVal,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = Color.White.copy(alpha = 0.54f),
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun CreatorAvatarCircle(
    avatarUrl: String,
    name: String,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(JaiPureBlack)
            .border(0.75.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
    if (avatarUrl.isNotBlank()) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val px = with(androidx.compose.ui.platform.LocalDensity.current) { sizeDp.dp.roundToPx().coerceAtLeast(32) }
        val request = remember(context, avatarUrl, px) {
            coil3.request.ImageRequest.Builder(context)
                .data(avatarUrl)
                .size(px, px)
                .precision(coil3.size.Precision.INEXACT)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(id = R.drawable.default_generical_pfp),
            fallback = painterResource(id = R.drawable.default_generical_pfp),
        )
    } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size((sizeDp * 0.52f).dp),
            )
        }
    }
}
