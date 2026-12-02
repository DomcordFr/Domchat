package me.lucid.domchat.ui.pages.setting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import me.lucid.domchat.ui.components.chat.DomChatInWindowBottomSheet
import me.lucid.domchat.ui.components.chat.LocalSheetDismiss
import me.lucid.domchat.ui.theme.LocalDarkMode
import androidx.core.net.toUri
import me.lucid.domchat.utils.saveToDownloads
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.Image
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import kotlin.text.Charsets
import kotlin.text.Regex
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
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
import me.lucid.ai.core.MessageRole
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessagePart
import me.lucid.domchat.R
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.Avatar
import me.lucid.domchat.data.model.Tag
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.components.ui.ToastType
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.pages.assistant.AssistantVM
import me.lucid.domchat.ui.components.chat.formatRoleplayTextWithCdnImages
import me.lucid.domchat.ui.components.chat.cleanHtmlImgToMarkdown
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.derivedStateOf
import me.lucid.domchat.data.datastore.SavedJanitorCreator
import me.lucid.domchat.ui.components.richtext.RichHtmlCard
import me.lucid.domchat.ui.components.richtext.RichHtmlDetector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.modifier.fadeHorizontalEdges
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.components.richtext.MarkdownBlock
import me.lucid.domchat.ui.components.richtext.SimpleHtmlBlock
import me.lucid.domchat.ui.components.richtext.ZoomableAsyncImage
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.appFieldColors
import me.lucid.domchat.utils.JsonInstant
import org.koin.compose.koinInject
import org.koin.androidx.compose.koinViewModel

private const val JANITOR_BASE_URL = "https://yuki.domcord.org"
private const val ELLA_CDN_BASE = "https://ella.janitorai.com/bot-avatars/"
private val JANITOR_UUID_REGEX = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

@Serializable
data class JanitorCharacter(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("creator") val creator: String? = null,
    @SerialName("creator_name") val creatorName: String? = null,
    @SerialName("creatorId") val creatorId: String? = null,
    @SerialName("creator_id") val creatorIdSnake: String? = null,
    @SerialName("creatorVerified") val creatorVerified: Boolean = false,
    @SerialName("bio") val bio: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("character_version") val characterVersion: String? = null,
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("avatar") val avatarHash: String? = null,
    @SerialName("avatar_hash") val avatarHash2: String? = null,
    @SerialName("systemPrompt") val systemPrompt: String? = null,
    @SerialName("firstMessage") val firstMessage: String? = null,
    @SerialName("alternateGreetings") val alternateGreetings: List<String> = emptyList(),
    @SerialName("chatCount") val chatCount: Long = 0L,
    @SerialName("messageCount") val messageCount: Long = 0L,
    @SerialName("totalTokens") val totalTokens: Int = 0,
    @SerialName("isNsfw") val isNsfw: Boolean = true,
    @SerialName("createdAt") val createdAt: String? = null,
)

internal fun JanitorCharacter.resolvedCreatorId(): String =
    (creatorId ?: creatorIdSnake).orEmpty().trim()

internal fun JanitorCharacter.resolvedCreatorName(): String =
    (creator ?: creatorName).orEmpty().trim()

internal fun JanitorCharacter.resolvedAvatarUrl(): String =
    resolveAvatarUrl(avatarHash ?: avatarHash2)

@Serializable
data class JanitorListResponse(
    @SerialName("bots") val bots: List<JanitorCharacter> = emptyList(),
    @SerialName("characters") val characters: List<JanitorCharacter> = emptyList(),
    @SerialName("results") val results: List<JanitorCharacter> = emptyList(),
    @SerialName("total") val total: Int = 0,
    @SerialName("nextPage") val nextPage: Int = 0,
    @SerialName("hasMore") val hasMore: Boolean = true,
)

@Serializable
data class JanitorExtractResponse(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("creator") val creator: String? = null,
    @SerialName("creator_name") val creatorName: String? = null,
    @SerialName("creatorId") val creatorId: String? = null,
    @SerialName("creatorVerified") val creatorVerified: Boolean = false,
    @SerialName("bio") val bio: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("clean_description") val cleanDescription: String? = null,
    @SerialName("scenario") val scenario: String? = null,
    @SerialName("example_dialogue") val exampleDialogue: String? = null,
    @SerialName("firstMessage") val firstMessage: String? = null,
    @SerialName("character_version") val characterVersion: String? = null,
    @SerialName("tags") val tags: List<String> = emptyList(),
    @SerialName("embeddedImages") val embeddedImages: List<String> = emptyList(),
    @SerialName("systemPrompt") val systemPrompt: String? = null,
    @SerialName("alternateGreetings") val alternateGreetings: List<String> = emptyList(),
    @SerialName("avatar") val avatarHash: String? = null,
    @SerialName("avatar_hash") val avatarHash2: String? = null,
    @SerialName("chatCount") val chatCount: Long = 0L,
    @SerialName("messageCount") val messageCount: Long = 0L,
    @SerialName("permanentTokens") val permanentTokens: Int = 0,
    @SerialName("temporaryTokens") val temporaryTokens: Int = 0,
    @SerialName("totalTokens") val totalTokens: Int = 0,
    @SerialName("isNsfw") val isNsfw: Boolean = true,
)

private fun resolveAvatarUrl(raw: String?): String =
    if (raw.isNullOrBlank()) "" else if (raw.startsWith("http")) raw else "$ELLA_CDN_BASE$raw"

/**
 * Extracts a JanitorAI bot UUID from a full bot URL (e.g. https://janitorai.com/bots/abc-123-def).
 * Returns null if no UUID pattern is found.
 */
private fun extractJanitorUuidFromUrl(url: String): String? {
    val uuidRegex = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    return uuidRegex.find(url)?.value
}

/**
 * JAI-safe HTML cleanup: preserves Markdown and inline images instead of stripping them.
 * `` tags and raw image URLs are converted to Markdown image syntax so they render
 * in-place via MarkdownBlock. Other HTML/entity content is left intact for the renderer.
 */
private fun sanitizeHtml(html: String?): String {
    val text = html ?: return ""
    var result = text
        .replace(Regex("""<img[^>]+src=['"]([^'"]+)['"][^>]*>""", RegexOption.IGNORE_CASE)) { match ->
            "\n![Image](${match.groupValues[1]})\n"
        }
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace(Regex("&#(\\d+);")) { match ->
            match.groupValues[1].toIntOrNull()?.let { it.toChar() }?.toString() ?: match.value
        }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { it.toChar() }?.toString() ?: match.value
        }
        .replace(Regex("""https?://[^\s<>"]+\.(?:png|jpg|jpeg|webp|gif)""", RegexOption.IGNORE_CASE)) { match ->
            "\n![Image](${match.value})\n"
        }
        .replace(Regex("[ \\t]+"), " ")
        .trim()
    return result
}

/**
 * Normalizes a tag string for comparison by stripping emojis and non-alphanumeric characters,
 * then lowercasing. So "👩 Female" becomes "female", matching "female", "FEMALE", etc.
 */
private fun normalizeTag(tag: String): String {
    return tag
        .filter { c -> c.isLetterOrDigit() || c.isWhitespace() }
        .lowercase()
        .trim()
}

sealed class JanitorLoadState {
    object Loading : JanitorLoadState()
    data class Success(val items: List<JanitorCharacter>) : JanitorLoadState()
    data class Error(val message: String) : JanitorLoadState()
}

enum class ImportStatus {
    IDLE,
    IMPORTING,
    SUCCESS,
    ERROR
}

@Serializable
private data class JanitorExtractRequest(
    @SerialName("bot_id") val botId: String,
    @SerialName("character_id") val characterId: String,
)

@Composable
fun SettingJanitorPage(initialCreatorName: String? = null) {
    val httpClient: PlatformHttpClient = koinInject<PlatformHttpClient>()
    val assistantVM: AssistantVM = koinViewModel<AssistantVM>()
    val settings by assistantVM.settings.collectAsStateWithLifecycle()
    val toaster = LocalToaster.current
    val haptics = rememberPremiumHaptics()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val janitorPrefs = remember { context.getSharedPreferences("janitor_hub_prefs", android.content.Context.MODE_PRIVATE) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navController = me.lucid.domchat.ui.context.LocalNavController.current
    val openedDirectlyToCreator = remember(initialCreatorName) { !initialCreatorName.isNullOrBlank() }

    var hubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Bots, 1 = Creators, 2 = Following
    var activeCreatorProfile by remember(initialCreatorName) {
        mutableStateOf(
            initialCreatorName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { parseCreatorReference(it) }
        )
    }
    var showLatestFeedOverlay by remember { mutableStateOf(false) }
    var latestFeedInitialBots by remember { mutableStateOf<List<JanitorCharacter>>(emptyList()) }
    var latestFeedInitialHasMore by remember { mutableStateOf(false) }
    var nextBrowsePage by rememberSaveable { mutableIntStateOf(2) }
    var hasMoreBrowse by remember { mutableStateOf(true) }
    var browseOverflowBuffer by remember { mutableStateOf<List<JanitorCharacter>>(emptyList()) }

    val followedCreators = settings.displaySetting.followedJanitorCreators
    val blockedCreators = settings.displaySetting.blockedJanitorCreators

    fun toggleFollowCreator(creator: SavedJanitorCreator) {
        assistantVM.updateSettings { current ->
            val curFollowed = current.displaySetting.followedJanitorCreators
            val curBlocked = current.displaySetting.blockedJanitorCreators
            val targetFollow = curFollowed.none { isCreatorMatch(it, creator.id, creator.name) }
            val updatedFollowed = if (targetFollow) {
                curFollowed + creator
            } else {
                curFollowed.filterNot { isCreatorMatch(it, creator.id, creator.name) }
            }
            val updatedBlocked = if (targetFollow) {
                curBlocked.filterNot { isCreatorMatch(it, creator.id, creator.name) }
            } else curBlocked
            scope.launch(Dispatchers.Main) {
                toaster.show(
                    message = if (targetFollow) "Following ${creator.name}" else "Unfollowed ${creator.name}",
                    type = if (targetFollow) ToastType.Success else ToastType.Error,
                )
            }
            current.copy(
                displaySetting = current.displaySetting.copy(
                    followedJanitorCreators = updatedFollowed,
                    blockedJanitorCreators = updatedBlocked,
                )
            )
        }
    }

    fun toggleBlockCreator(creator: SavedJanitorCreator) {
        assistantVM.updateSettings { current ->
            val curFollowed = current.displaySetting.followedJanitorCreators
            val curBlocked = current.displaySetting.blockedJanitorCreators
            val targetBlock = curBlocked.none { isCreatorMatch(it, creator.id, creator.name) }
            val updatedBlocked = if (targetBlock) {
                curBlocked + creator
            } else {
                curBlocked.filterNot { isCreatorMatch(it, creator.id, creator.name) }
            }
            val updatedFollowed = if (targetBlock) {
                curFollowed.filterNot { isCreatorMatch(it, creator.id, creator.name) }
            } else curFollowed
            scope.launch(Dispatchers.Main) {
                toaster.show(
                    message = if (targetBlock) "Blocked ${creator.name}" else "Unblocked ${creator.name}",
                    type = if (targetBlock) ToastType.Error else ToastType.Info,
                )
            }
            current.copy(
                displaySetting = current.displaySetting.copy(
                    followedJanitorCreators = updatedFollowed,
                    blockedJanitorCreators = updatedBlocked,
                )
            )
        }
    }

    var searchQuery by remember { mutableStateOf("") }

    var browseState by remember { mutableStateOf<JanitorLoadState>(JanitorLoadState.Loading) }
    var searchState by remember { mutableStateOf<JanitorLoadState>(JanitorLoadState.Loading) }
    var isTabSwitching by remember { mutableStateOf(false) }
    var feedMode by rememberSaveable { mutableStateOf(janitorPrefs.getString("feed_mode", "Popular") ?: "Popular") }
    var page by rememberSaveable { mutableIntStateOf(1) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var feedMenuOpen by remember { mutableStateOf(false) }
    val feedArrowRotation by animateFloatAsState(
        targetValue = if (feedMenuOpen) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.5f,
            stiffness = 400f
        ),
        label = "feed_arrow_rotation"
    )
    var sortMenuOpen by remember { mutableStateOf(false) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var sortMode by rememberSaveable { mutableStateOf("Default") }
    val sortArrowRotation by animateFloatAsState(
        targetValue = if (sortMenuOpen) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.5f,
            stiffness = 400f
        ),
        label = "sort_arrow_rotation"
    )
    var filterTags by remember { mutableStateOf(emptySet<String>()) }

    var selectedCharacter by remember { mutableStateOf<JanitorCharacter?>(null) }

    val activeState: JanitorLoadState = if (searchQuery.isNotBlank()) searchState else browseState
    val currentItems: List<JanitorCharacter> = when (activeState) {
        is JanitorLoadState.Success -> activeState.items
        else -> emptyList()
    }
    val isLoading: Boolean = isTabSwitching || activeState is JanitorLoadState.Loading
    val loadError: String? = when (activeState) {
        is JanitorLoadState.Error -> activeState.message
        else -> null
    }

    val sortedFilteredItems: List<JanitorCharacter> = remember(activeState, blockedCreators, filterTags, sortMode) {
        when (activeState) {
            is JanitorLoadState.Success -> {
                val unblocked = activeState.items.filterNot { ch ->
                    val cid = ch.resolvedCreatorId()
                    val cname = ch.resolvedCreatorName()
                    blockedCreators.any { isCreatorMatch(it, cid, cname) }
                }
                val normalizedFilterTags = filterTags.map { normalizeTag(it) }.toSet()
                val items = if (normalizedFilterTags.isEmpty()) {
                    unblocked
                } else {
                    unblocked.filter { character ->
                        val charNormalizedTags = character.tags.map { normalizeTag(it) }.toSet()
                        normalizedFilterTags.all { it in charNormalizedTags }
                    }
                }
                when (sortMode) {
                    "Name A-Z" -> items.sortedBy { it.name.lowercase() }
                    "Name Z-A" -> items.sortedByDescending { it.name.lowercase() }
                    else -> items
                }
            }
            else -> emptyList()
        }
    }

    fun loadBrowse(
        tab: String = "trending",
        pageNum: Int = 1,
        append: Boolean = false,
        activeTags: Set<String> = filterTags,
    ) {
        if (!settings.displaySetting.enableJanitorHub) {
            browseState = JanitorLoadState.Error("JanitorAI Hub is disabled in About DomChat")
            isLoadingMore = false
            return
        }
        scope.launch {
            try {
                if (!append) {
                    browseState = JanitorLoadState.Loading
                    hasMoreBrowse = true
                } else {
                    isLoadingMore = true
                }
                val normalizedTagQuery = activeTags
                    .map { normalizeTag(it) }
                    .filter { it.isNotBlank() }
                    .joinToString(",")
                val tagsPart = if (normalizedTagQuery.isNotBlank()) {
                    "&tags=${normalizedTagQuery.urlEncode()}&min_count=20"
                } else ""
                var lastErr: String? = null
                var succeeded = false
                for (attempt in 0 until 3) {
                    try {
                        val existingSnapshot = if (append) (browseState as? JanitorLoadState.Success)?.items ?: emptyList() else emptyList()
                        val bufferedSnapshot = if (append) browseOverflowBuffer else emptyList()
                        val result = withContext(Dispatchers.IO) {
                            suspend fun fetchBrowsePage(targetPage: Int): Triple<List<JanitorCharacter>, Int, Boolean>? {
                                val response = httpClient.execute(
                                    PlatformHttpRequest(
                                        method = "GET",
                                        url = "$JANITOR_BASE_URL/api/browse?tab=$tab&page=$targetPage$tagsPart",
                                    )
                                )
                                if (response.statusCode !in 200..299) {
                                    lastErr = "HTTP ${response.statusCode}"
                                    return null
                                }
                                val json = String(response.body, charset = Charsets.UTF_8)
                                val list = JsonInstant.decodeFromString<JanitorListResponse>(json)
                                val pageItems = (list.bots + list.characters + list.results).distinctBy { it.id }
                                val nextP = if (list.nextPage > targetPage) list.nextPage else targetPage + 1
                                val more = list.hasMore && pageItems.isNotEmpty()
                                return Triple(pageItems, nextP, more)
                            }

                            val normalizedTags = activeTags.map { normalizeTag(it) }.toSet()
                            fun matchesBrowseFilters(ch: JanitorCharacter): Boolean {
                                val cid = ch.resolvedCreatorId()
                                val cname = ch.resolvedCreatorName()
                                if (blockedCreators.any { isCreatorMatch(it, cid, cname) }) return false
                                if (normalizedTags.isEmpty()) return true
                                val charTags = ch.tags.map { normalizeTag(it) }.toSet()
                                return normalizedTags.all { it in charTags }
                            }

                            val firstFetch = fetchBrowsePage(pageNum)
                            if (firstFetch != null) {
                                val (newItems, firstNextPage, firstHasMore) = firstFetch
                                var merged = (if (append) (existingSnapshot + bufferedSnapshot + newItems) else newItems).distinctBy { it.id }
                                var resolvedNextPage = firstNextPage
                                var resolvedHasMore = firstHasMore
                                var nextBuffer: List<JanitorCharacter> = emptyList()

                                val matchingItems = merged.filter(::matchesBrowseFilters)
                                if (matchingItems.size % 2 != 0 && resolvedHasMore) {
                                    if (!append) {
                                        // Initial page has an odd visible count: fetch next page and pull 1 matching item so both columns stay uniform.
                                        val extraFetch = fetchBrowsePage(resolvedNextPage)
                                        if (extraFetch != null) {
                                            val (extraItems, extraNextPage, extraHasMore) = extraFetch
                                            resolvedNextPage = extraNextPage
                                            resolvedHasMore = extraHasMore
                                            val seenIds = merged.map { it.id }.toHashSet()
                                            val freshExtra = extraItems.filter { it.id !in seenIds }
                                            val firstMatchingExtra = freshExtra.firstOrNull(::matchesBrowseFilters)
                                            if (firstMatchingExtra != null) {
                                                merged = merged + firstMatchingExtra
                                                nextBuffer = freshExtra.filter { it.id != firstMatchingExtra.id }
                                            } else {
                                                merged = (merged + freshExtra).distinctBy { it.id }
                                            }
                                        }
                                    } else {
                                        // Hold back the last trailing matching item in buffer so the 2-column grid stays even and Load More reveals it next.
                                        val lastMatchingId = matchingItems.last().id
                                        nextBuffer = listOf(matchingItems.last())
                                        merged = merged.filterNot { it.id == lastMatchingId }
                                    }
                                }
                                Triple(Triple(merged, nextBuffer, resolvedNextPage), resolvedHasMore, Unit)
                            } else {
                                null
                            }
                        }
                        if (result != null) {
                            val (mergedAndMeta, resolvedHasMore, _) = result
                            val (merged, nextBuffer, resolvedNextPage) = mergedAndMeta
                            withContext(Dispatchers.Main) {
                                nextBrowsePage = resolvedNextPage
                                hasMoreBrowse = resolvedHasMore
                                browseOverflowBuffer = nextBuffer
                                browseState = JanitorLoadState.Success(merged)
                                if (append) isLoadingMore = false
                            }
                            succeeded = true
                            break
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastErr = e.message ?: e.toString()
                    }
                    if (attempt < 2) delay(550L * (attempt + 1))
                }
                if (!succeeded) {
                    withContext(Dispatchers.Main) {
                        if (append) isLoadingMore = false
                        val existing = (browseState as? JanitorLoadState.Success)?.items
                        val errMsg = lastErr ?: "Network error"
                        if (existing != null && existing.isNotEmpty()) {
                            toaster.show(
                                message = "Failed to load more characters ($errMsg).",
                                type = ToastType.Error,
                            )
                        } else {
                            browseState = JanitorLoadState.Error(errMsg)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (append) isLoadingMore = false
                    val existing = (browseState as? JanitorLoadState.Success)?.items
                    if (existing != null && existing.isNotEmpty()) {
                        toaster.show(
                            message = "Failed to load more characters. ${e.message ?: e.toString()}",
                            type = ToastType.Error,
                        )
                    } else {
                        browseState = JanitorLoadState.Error(e.message ?: e.toString())
                    }
                }
            }
        }
    }

    fun loadSearch() {
        scope.launch {
            try {
                searchState = JanitorLoadState.Loading
                val trimmedQuery = searchQuery.trim()
                val uuid = JANITOR_UUID_REGEX.find(trimmedQuery)?.value
                var lastErr: String? = null
                var succeeded = false

                for (attempt in 0 until 3) {
                    // Abort stale retry if the user typed a different query
                    if (searchQuery.trim() != trimmedQuery) return@launch
                    try {
                        if (uuid != null) {
                            val parsedChar = withContext(Dispatchers.IO) {
                                val body = JsonInstant.encodeToString(JanitorExtractRequest(botId = uuid, characterId = uuid)).toByteArray()
                                val response = httpClient.execute(
                                    PlatformHttpRequest(
                                        method = "POST",
                                        url = "$JANITOR_BASE_URL/api/extract",
                                        body = body,
                                        mediaType = "application/json",
                                    )
                                )
                                if (response.statusCode in 200..299) {
                                    val json = String(response.body, charset = Charsets.UTF_8)
                                    val extract = JsonInstant.decodeFromString<JanitorExtractResponse>(json)
                                    JanitorCharacter(
                                        id = extract.id ?: "",
                                        name = extract.name ?: "Imported Character",
                                        creator = extract.creator ?: extract.creatorName,
                                        creatorId = extract.creatorId,
                                        creatorVerified = extract.creatorVerified,
                                        bio = extract.bio,
                                        description = extract.description,
                                        characterVersion = extract.characterVersion,
                                        tags = extract.tags,
                                        avatarHash = extract.avatarHash ?: extract.avatarHash2,
                                        systemPrompt = extract.systemPrompt,
                                        firstMessage = extract.firstMessage,
                                        alternateGreetings = extract.alternateGreetings,
                                        chatCount = extract.chatCount,
                                        messageCount = extract.messageCount,
                                        totalTokens = extract.totalTokens,
                                        isNsfw = extract.isNsfw,
                                    )
                                } else {
                                    lastErr = "Failed to load character. Server returned HTTP ${response.statusCode}."
                                    null
                                }
                            }
                            if (parsedChar != null) {
                                withContext(Dispatchers.Main) {
                                    searchState = JanitorLoadState.Success(listOf(parsedChar))
                                }
                                succeeded = true
                                break
                            }
                        } else {
                            val encodedQuery = trimmedQuery.urlEncode()
                            val sortParam = when (feedMode) {
                                "Popular" -> "popular"
                                "Trending" -> "trending"
                                "Trending 24h" -> "24h"
                                else -> "latest"
                            }
                            val parsedList = withContext(Dispatchers.IO) {
                                val response = httpClient.execute(
                                    PlatformHttpRequest(
                                        method = "GET",
                                        url = "$JANITOR_BASE_URL/api/search?q=$encodedQuery&sort=$sortParam",
                                    )
                                )
                                if (response.statusCode in 200..299) {
                                    val json = String(response.body, charset = Charsets.UTF_8)
                                    val list = JsonInstant.decodeFromString<JanitorListResponse>(json)
                                    (list.bots + list.characters + list.results).distinctBy { it.id }
                                } else {
                                    lastErr = "Search failed. Server returned HTTP ${response.statusCode}."
                                    null
                                }
                            }
                            if (parsedList != null) {
                                withContext(Dispatchers.Main) {
                                    searchState = JanitorLoadState.Success(parsedList)
                                }
                                succeeded = true
                                break
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastErr = "Search failed (${e.message ?: "network error"})."
                    }
                    if (attempt < 2) delay(550L * (attempt + 1))
                }

                if (!succeeded && searchQuery.trim() == trimmedQuery) {
                    withContext(Dispatchers.Main) {
                        searchState = JanitorLoadState.Error(lastErr ?: "Search failed. Please try again.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    searchState = JanitorLoadState.Error("An unexpected error occurred. Please try again.")
                }
            }
        }
    }

    LaunchedEffect(feedMode, filterTags) {
        if (openedDirectlyToCreator && activeCreatorProfile != null) {
            isTabSwitching = false
            return@LaunchedEffect
        }
        isTabSwitching = true
        page = 1
        nextBrowsePage = 2
        hasMoreBrowse = true
        browseOverflowBuffer = emptyList()
        try {
            val tab = when (feedMode) {
                "Popular" -> "popular"
                "Trending" -> "trending"
                "Trending 24h" -> "24h"
                else -> "latest"
            }
            loadBrowse(tab, 1, append = false, activeTags = filterTags)
        } finally {
            isTabSwitching = false
        }
        if (searchQuery.isNotBlank()) {
            loadSearch()
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) {
            delay(350)
            if (searchQuery.isNotBlank()) {
                loadSearch()
            }
        } else {
            searchState = JanitorLoadState.Success(emptyList())
        }
    }

    // Keep the 2-column JAI Hub grid balanced if local creator blocking leaves an odd visible count
    LaunchedEffect(sortedFilteredItems.size, browseOverflowBuffer.size, blockedCreators.size, searchQuery, hubTab) {
        if (
            hubTab == 0 &&
            searchQuery.isBlank() &&
            !isLoading &&
            !isLoadingMore &&
            sortedFilteredItems.isNotEmpty() &&
            sortedFilteredItems.size % 2 != 0 &&
            browseOverflowBuffer.isNotEmpty()
        ) {
            val currentItems = (browseState as? JanitorLoadState.Success)?.items ?: return@LaunchedEffect
            val normalizedTags = filterTags.map { normalizeTag(it) }.toSet()
            val matchFromBuffer = browseOverflowBuffer.firstOrNull { ch ->
                val cid = ch.resolvedCreatorId()
                val cname = ch.resolvedCreatorName()
                val unblocked = blockedCreators.none { isCreatorMatch(it, cid, cname) }
                val tagOk = normalizedTags.isEmpty() || normalizedTags.all { it in ch.tags.map { t -> normalizeTag(t) }.toSet() }
                unblocked && tagOk
            }
            if (matchFromBuffer != null) {
                browseOverflowBuffer = browseOverflowBuffer.filterNot { it.id == matchFromBuffer.id }
                browseState = JanitorLoadState.Success((currentItems + matchFromBuffer).distinctBy { it.id })
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color(0xFF000000),
        topBar = {
            OneUITopAppBar(
                title = "JanitorAI Hub",
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() },
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { innerPadding ->
        val density = LocalDensity.current
        val botsGridState = rememberLazyGridState()
        val creatorsListState = rememberLazyListState()
        val followingListState = rememberLazyListState()

        val tabCollapseRangePx = with(density) { 84.dp.toPx() }
        val targetTabCollapsePx by remember(hubTab) {
            derivedStateOf {
                val offsetPx = when (hubTab) {
                    0 -> if (botsGridState.firstVisibleItemIndex > 0) tabCollapseRangePx else botsGridState.firstVisibleItemScrollOffset.toFloat()
                    1 -> if (creatorsListState.firstVisibleItemIndex > 0) tabCollapseRangePx else creatorsListState.firstVisibleItemScrollOffset.toFloat()
                    else -> if (followingListState.firstVisibleItemIndex > 0) tabCollapseRangePx else followingListState.firstVisibleItemScrollOffset.toFloat()
                }
                offsetPx.coerceIn(0f, tabCollapseRangePx)
            }
        }
        val tabCollapsePx by animateFloatAsState(
            targetValue = targetTabCollapsePx,
            animationSpec = spring(dampingRatio = 0.94f, stiffness = 1200f),
            label = "janitor_tab_collapse",
        )
        val tabOverlayAlpha = (1f - (tabCollapsePx / (tabCollapseRangePx * 0.85f))).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .clipToBounds(),
        ) {
        AnimatedContent(
            targetState = hubTab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(140)))
            },
            label = "janitor_hub_main_tabs",
        ) { currentHubTab ->
            when (currentHubTab) {
                0 -> {
                    val botsCanScrollBack by remember { derivedStateOf { botsGridState.canScrollBackward } }
                    val botsTopFadeState = animateFloatAsState(
                        targetValue = if (botsCanScrollBack) 1f else 0f,
                        animationSpec = tween(200),
                        label = "bots_top_fade",
                    )
                    Box(modifier = Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        state = botsGridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .settingsEdgeBlur(
                                gridState = botsGridState,
                                topInsetDp = 0.dp,
                            )
                            .fadeEdges(
                                topProgress = { botsTopFadeState.value },
                                fadeHeight = 96f,
                                edgeColor = Color(0xFF000000),
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 100.dp,
                            bottom = 120.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                // Search Bar -> Feed/Sort/Filter controls
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "bots_unified_header",
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Search bar (full width, text queries and Janitor bot URLs)
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    "Search characters or paste link...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF8A8A96)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = Color(0xFF8A8A96))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = AppShapes.SearchField,
                            colors = appFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppShapes.SearchField)
                                .border(
                                    0.5.dp,
                                    LiquidGlassTokens.SpecularBorderSubtle,
                                    AppShapes.SearchField,
                                ),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                imeAction = androidx.compose.ui.text.input.ImeAction.Search
                            ),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                onSearch = {
                                    if (searchQuery.isNotBlank()) {
                                        scope.launch {
                                            loadSearch()
                                        }
                                    }
                                },
                            ),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                            // Controls row: Feed mode dropdown + Sort & Filter buttons
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Feed mode dropdown pill
                                Box {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color(0xFF000000))
                                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp)),
                                        color = Color.Transparent,
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            feedMenuOpen = true
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = feedMode,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Dropdown",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp).rotate(feedArrowRotation),
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = feedMenuOpen,
                                        onDismissRequest = { feedMenuOpen = false },
                                        shape = RoundedCornerShape(20.dp),
                                        containerColor = Color(0xFF000000),
                                        modifier = Modifier
                                            .background(Color(0xFF000000))
                                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp))
                                    ) {
                                        listOf("Popular", "Trending", "Trending 24h", "Latest").forEach { option ->
                                            val isSelected = feedMode == option
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = option,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = if (isSelected) Color.White else Color(0xFFCCCCCC),
                                                    )
                                                },
                                                onClick = {
                                                    haptics.perform(HapticPattern.Pop)
                                                    janitorPrefs.edit().putString("feed_mode", option).apply()
                                                    feedMode = option
                                                    page = 1
                                                    feedMenuOpen = false
                                                    val tab = when (option) {
                                                        "Popular" -> "popular"
                                                        "Trending" -> "trending"
                                                        "Trending 24h" -> "24h"
                                                        else -> "latest"
                                                    }
                                                    loadBrowse(tab, page)
                                                },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                        )
                                                    }
                                                } else null,
                                            )
                                        }
                                    }
                                }

                                // Right side: Sort and Filter buttons
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Sort button
                                    Box {
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(Color(0xFF000000))
                                                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp)),
                                            color = Color.Transparent,
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                sortMenuOpen = true
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Sort,
                                                    contentDescription = "Sort",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = sortMode,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color.White,
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Dropdown",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp).rotate(sortArrowRotation),
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = sortMenuOpen,
                                            onDismissRequest = { sortMenuOpen = false },
                                            shape = RoundedCornerShape(20.dp),
                                            containerColor = Color(0xFF000000),
                                            modifier = Modifier
                                                .background(Color(0xFF000000))
                                                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp))
                                        ) {
                                            listOf("Default", "Name A-Z", "Name Z-A").forEach { option ->
                                                val isSelected = sortMode == option
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = option,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (isSelected) Color.White else Color(0xFFCCCCCC),
                                                        )
                                                    },
                                                    onClick = {
                                                        haptics.perform(HapticPattern.Pop)
                                                        sortMode = option
                                                        sortMenuOpen = false
                                                    },
                                                    trailingIcon = if (isSelected) {
                                                        {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                            )
                                                        }
                                                    } else null,
                                                )
                                            }
                                        }
                                    }

                                    // Filter button
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(Color(0xFF000000))
                                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp)),
                                        color = Color.Transparent,
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            filterMenuOpen = true
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FilterAlt,
                                                contentDescription = "Filter",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = if (filterTags.isEmpty()) "Filter" else "Filter (${filterTags.size})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Load error message with Retry button (only shown after automatic retries fail)
                    loadError?.let { error ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "bots_load_error") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF000000),
                                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFF6B6B),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                    Surface(
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            if (searchQuery.isNotBlank()) {
                                                loadSearch()
                                            } else {
                                                val tab = when (feedMode) {
                                                    "Popular" -> "popular"
                                                    "Trending" -> "trending"
                                                    "Trending 24h" -> "24h"
                                                    else -> "latest"
                                                }
                                                loadBrowse(tab, 1, append = false, activeTags = filterTags)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF000000),
                                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                    ) {
                                        Text(
                                            text = "Retry",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Content: shimmer skeleton grid while loading, empty state, or character cards
                    if (isLoading && currentItems.isEmpty()) {
                        if (filterTags.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "tag_scan_hint") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    JanitorOrbitalLoader(modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Scanning pages for matching characters...",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                        items(6, key = { "bot_skel_$it" }) {
                            JanitorBotCardSkeleton()
                        }
                    } else if (!isLoading && sortedFilteredItems.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        filterTags.isNotEmpty() -> "No characters match all selected tags"
                                        searchQuery.isNotBlank() -> "No characters found for \"$searchQuery\""
                                        else -> "No characters loaded"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF8A8A96),
                                )
                            }
                        }
                    } else {
                        // Character items with smooth item placement animation
                        items(sortedFilteredItems, key = { it.id }) { character ->
                            CharacterCard(
                                character = character,
                                onClick = {
                                    selectedCharacter = character
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }

                    // Smooth animated Load More pill (scans multiple pages when tag filters are active)
                    if (hasMoreBrowse && currentItems.isNotEmpty() && searchQuery.isBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "bots_load_more") {
                            JanitorAnimatedLoadMoreButton(
                                isLoading = isLoadingMore,
                                label = "Load More",
                                loadingLabel = if (filterTags.isNotEmpty()) "Scanning pages..." else "Loading more...",
                                onClick = {
                                    page = nextBrowsePage
                                    val tab = when (feedMode) {
                                        "Popular" -> "popular"
                                        "Trending" -> "trending"
                                        "Trending 24h" -> "24h"
                                        else -> "latest"
                                    }
                                    loadBrowse(tab, nextBrowsePage, append = true, activeTags = filterTags)
                                },
                            )
                        }
                    }
                        }
                        JanitorBottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
                        }
                    }

                1 -> {
                    JanitorCreatorsTab(
                        hubTab = hubTab,
                        onSelectHubTab = { hubTab = it },
                        topPadding = 100.dp,
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        httpClient = httpClient,
                        baseUrl = JANITOR_BASE_URL,
                        followedCreators = followedCreators,
                        blockedCreators = blockedCreators,
                        onToggleFollow = { creator -> toggleFollowCreator(creator) },
                        onUnblockCreator = { creator -> toggleBlockCreator(creator) },
                        onOpenCreatorProfile = { target -> activeCreatorProfile = target },
                        listState = creatorsListState,
                    )
                }

                2 -> {
                    JanitorFollowingTab(
                        hubTab = hubTab,
                        onSelectHubTab = { hubTab = it },
                        topPadding = 100.dp,
                        bottomPadding = innerPadding.calculateBottomPadding(),
                        httpClient = httpClient,
                        baseUrl = JANITOR_BASE_URL,
                        followedCreators = followedCreators,
                        onToggleFollow = { creator -> toggleFollowCreator(creator) },
                        onOpenCreatorProfile = { target -> activeCreatorProfile = target },
                        onOpenLatestFeed = { bots, more ->
                            latestFeedInitialBots = bots
                            latestFeedInitialHasMore = more
                            showLatestFeedOverlay = true
                        },
                        onSelectBot = { bot -> selectedCharacter = bot },
                        listState = followingListState,
                    )
                }
            }
        }
            // Collapsible main hub tab bar: stays outside AnimatedContent so horizontal tab switches never slide it,
            // and scrolls cleanly upward off-screen above OneUITopAppBar so no frozen gap remains while browsing.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, -tabCollapsePx.roundToInt()) }
                    .graphicsLayer { alpha = tabOverlayAlpha }
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 28.dp,
                    ),
            ) {
                JanitorHubMainTabBar(
                    selectedTab = hubTab,
                    onSelectTab = { hubTab = it },
                )
            }
        }
    }

    // Smooth sliding full-screen Latest Feed view
    JanitorLatestFeedOverlay(
        visible = showLatestFeedOverlay,
        initialBots = latestFeedInitialBots,
        initialHasMore = latestFeedInitialHasMore,
        followedCreators = followedCreators,
        httpClient = httpClient,
        baseUrl = JANITOR_BASE_URL,
        onSelectBot = { bot -> selectedCharacter = bot },
        onClose = { showLatestFeedOverlay = false },
    )

    // Smooth sliding bannerless Creator Profile overlay
    JanitorCreatorProfileOverlay(
        target = activeCreatorProfile,
        httpClient = httpClient,
        baseUrl = JANITOR_BASE_URL,
        followedCreators = followedCreators,
        blockedCreators = blockedCreators,
        onToggleFollow = { creator -> toggleFollowCreator(creator) },
        onToggleBlock = { creator -> toggleBlockCreator(creator) },
        onSelectBot = { bot -> selectedCharacter = bot },
        onClose = {
            if (openedDirectlyToCreator && navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                activeCreatorProfile = null
            }
        },
    )
    }

    // Filter Dialog
    if (filterMenuOpen) {
        Dialog(onDismissRequest = { filterMenuOpen = false }) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF000000))
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderBrush, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filter by Tags",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = {
                            haptics.perform(HapticPattern.Pop)
                            filterMenuOpen = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    val filterTagList = listOf("👩 Female", "👨 Male", "❤️‍🔥 Smut", "🕊🗡 Dead Dove", "❤️‍🩹 Fluff", "💔 Angst", "🐉 Fantasy", "🚀 Sci-Fi", "⛓️ Dominant", "👩 FemPov", "🧑‍🎨 OC", "😂 Comedy", "🔦 Horror", "🎲 RPG")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterTagList.forEach { tag ->
                            val isSelected = filterTags.contains(tag)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.Transparent)
                                    .border(
                                        if (isSelected) 1.dp else 0.5.dp,
                                        if (isSelected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable {
                                        haptics.perform(HapticPattern.Pop)
                                        filterTags = if (isSelected) filterTags - tag else filterTags + tag
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.72f),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            haptics.perform(HapticPattern.Pop)
                            filterTags = emptySet()
                        }) {
                            Text("Reset", color = Color(0xFF8A8A96))
                        }
                        TextButton(onClick = {
                            haptics.perform(HapticPattern.Success)
                            filterMenuOpen = false
                        }) {
                            Text("Apply", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    var pendingCreatorFromSheet by remember { mutableStateOf<JanitorProfileTarget?>(null) }

    selectedCharacter?.let { character ->
        JanitorCharacterInspectorSheet(
            character = character,
            onDismiss = {
                selectedCharacter = null
                pendingCreatorFromSheet?.let { target ->
                    pendingCreatorFromSheet = null
                    activeCreatorProfile = target
                }
            },
            onOpenCreatorProfile = { target ->
                pendingCreatorFromSheet = target
            },
            httpClient = httpClient,
            assistantVM = assistantVM,
            settings = settings,
        )
    }
}

/**
 * Self-contained Janitor bot details bottom sheet. Opens/closes smoothly via
 * rememberModalBottomSheetState + dismissWithAnimation instead of snapping.
 */
@Composable
private fun JanitorCharacterInspectorSheet(
    character: JanitorCharacter,
    onDismiss: () -> Unit,
    onOpenCreatorProfile: (JanitorProfileTarget) -> Unit,
    httpClient: PlatformHttpClient,
    assistantVM: AssistantVM,
    settings: Settings,
) {
    val sheetBgColor = Color(0xFF000000)
    val cardContainerColor = Color(0xFF000000)
    val cardBorderColor = LiquidGlassTokens.SpecularBorderSubtle
    val contentTextColor = Color(0xFFF2F2F7)
    val imageUrl = resolveAvatarUrl(character.avatarHash ?: character.avatarHash2)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberPremiumHaptics()
    val toaster = LocalToaster.current

    var isImporting by remember(character.id) { mutableStateOf(false) }
    var importStatus by remember(character.id) { mutableStateOf(ImportStatus.IDLE) }
    val isAlreadyInHub = remember(character.name, settings.assistants) {
        settings.assistants.any { it.name.trim().equals(character.name.trim(), ignoreCase = true) }
    }

    var sheetSelectedTab by rememberSaveable(character.id) { mutableIntStateOf(0) }
    var activeGreetingIndex by rememberSaveable(character.id) { mutableIntStateOf(0) }
    val sheetTabTitles = listOf("Notes", "Personality", "Greetings")

    var fullExtract by remember(character.id) { mutableStateOf<JanitorExtractResponse?>(null) }
    var isExtractLoading by remember(character.id) { mutableStateOf(false) }
    var showFullScreenImage by remember { mutableStateOf(false) }

    LaunchedEffect(character.id) {
        isExtractLoading = true
        fullExtract = null
        try {
            val response = withContext(Dispatchers.IO) {
                httpClient.execute(
                    PlatformHttpRequest(
                        method = "POST",
                        url = "$JANITOR_BASE_URL/api/extract",
                        body = JsonInstant.encodeToString(JanitorExtractRequest(botId = character.id, characterId = character.id)).toByteArray(),
                        mediaType = "application/json",
                    )
                )
            }
            if (response.statusCode in 200..299) {
                val json = String(response.body, charset = Charsets.UTF_8)
                fullExtract = JsonInstant.decodeFromString<JanitorExtractResponse>(json)
            }
        } catch (_: Exception) {} finally {
            isExtractLoading = false
        }
    }

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF000000),
        dragHandle = null,
        shape = sheetShape,
        maxHeight = screenHeight * 0.92f,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides Color(0xFFF2F2F7),
            LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFF2F2F7))
        ) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    surface = Color(0xFF000000),
                    onSurface = Color(0xFFF2F2F7),
                    surfaceVariant = Color(0xFF141418),
                    onSurfaceVariant = Color(0xFFC7C7CC),
                    background = Color(0xFF000000),
                    onBackground = Color(0xFFF2F2F7),
                )
            ) {
                var sheetViewportHeightPx by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .onSizeChanged { if (it.height > 0) sheetViewportHeightPx = it.height }
                ) {
            val sheetScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(sheetScrollState)
            ) {
                // Full-bleed edge-to-edge hero image matching Character Hub
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .then(
                                if (imageUrl.isNotBlank()) Modifier.clickable {
                                    haptics.perform(HapticPattern.Pop)
                                    showFullScreenImage = true
                                }
                                else Modifier
                            )
                    ) {
                        val heroPlaceholder = painterResource(id = R.drawable.placeholder_dark)
                        Image(
                            painter = heroPlaceholder,
                            contentDescription = if (imageUrl.isBlank()) character.name else null,
                            modifier = Modifier.fillMaxSize(),
                            alignment = Alignment.TopCenter,
                            contentScale = ContentScale.Crop,
                        )
                        if (imageUrl.isNotBlank()) {
                            val heroContext = LocalContext.current
                            val heroRequest = remember(imageUrl, heroContext) {
                                ImageRequest.Builder(heroContext)
                                    .data(imageUrl)
                                    .precision(Precision.INEXACT)
                                    .crossfade(false)
                                    .build()
                            }
                            var heroLoadedInstant by remember(imageUrl) { mutableStateOf(false) }
                            var heroLoadedAnimated by remember(imageUrl) { mutableStateOf(false) }
                            val heroAlpha by animateFloatAsState(
                                targetValue = if (heroLoadedAnimated) 1f else 0f,
                                animationSpec = tween(220),
                                label = "jai_hero_img_fade",
                            )
                            AsyncImage(
                                model = heroRequest,
                                contentDescription = character.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = if (heroLoadedInstant) 1f else heroAlpha },
                                alignment = Alignment.TopCenter,
                                contentScale = ContentScale.Crop,
                                onSuccess = { state ->
                                    if (state.result.dataSource == coil3.decode.DataSource.MEMORY_CACHE ||
                                        state.result.dataSource == coil3.decode.DataSource.MEMORY
                                    ) {
                                        heroLoadedInstant = true
                                    } else {
                                        heroLoadedAnimated = true
                                    }
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            sheetBgColor.copy(alpha = 0.15f),
                                            sheetBgColor.copy(alpha = 0.50f),
                                            sheetBgColor.copy(alpha = 0.85f),
                                            sheetBgColor.copy(alpha = 1f),
                                        )
                                    )
                                )
                        )
                        // Drag handle overlaid at top center over hero image
                        Box(
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.35f))
                            )
                        }
                    }
                }

                // Content below hero image with 20.dp horizontal padding
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = character.name.takeIf { it.isNotBlank() } ?: "Character",
                            style = MaterialTheme.typography.headlineSmall,
                            color = contentTextColor,
                        )

                        val displayCreator = (fullExtract?.creator ?: fullExtract?.creatorName ?: character.creator ?: character.creatorName)?.trim()
                        val displayCreatorId = (fullExtract?.creatorId ?: character.resolvedCreatorId()).trim()
                        val displayCreatorVerified = fullExtract?.creatorVerified ?: character.creatorVerified
                        val sheetDismissForCreator = LocalSheetDismiss.current
                        if (!displayCreator.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    onOpenCreatorProfile(
                                        JanitorProfileTarget(
                                            id = displayCreatorId,
                                            name = displayCreator,
                                            isVerified = displayCreatorVerified,
                                        )
                                    )
                                    sheetDismissForCreator?.invoke() ?: onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = cardContainerColor,
                                border = BorderStroke(0.5.dp, cardBorderColor),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "Created by $displayCreator",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (displayCreatorVerified) {
                                        Icon(Icons.Rounded.Verified, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(14.dp))
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }

                    // Row 1: Scenario Greetings badge
                    val introsCount = (if (!character.firstMessage.isNullOrBlank() || !fullExtract?.firstMessage.isNullOrBlank()) 1 else 0) +
                        (fullExtract?.alternateGreetings ?: character.alternateGreetings).size
                    val resolvedChats = maxOf(fullExtract?.chatCount ?: 0L, character.chatCount)
                    val resolvedMsgs = maxOf(fullExtract?.messageCount ?: 0L, character.messageCount)
                    if (introsCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(cardContainerColor)
                                .border(0.5.dp, cardBorderColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$introsCount scenario greeting${if (introsCount > 1) "s" else ""}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = contentTextColor.copy(alpha = 0.9f)
                            )
                        }
                    } else if (isExtractLoading) {
                        JanitorGlassSweepPill(modifier = Modifier.width(128.dp).height(24.dp), cornerRadius = 8.dp)
                    }

                    // Row 2: New line below Scenario Greetings + NSFW for Chats & Messages
                    if (resolvedChats > 0L || resolvedMsgs > 0L || isExtractLoading) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (resolvedChats > 0L) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cardContainerColor)
                                        .border(0.5.dp, cardBorderColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.ChatBubbleOutline, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "${formatCompactCount(resolvedChats)} chats",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = contentTextColor.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                            } else if (isExtractLoading) {
                                JanitorGlassSweepPill(modifier = Modifier.width(78.dp).height(22.dp), cornerRadius = 8.dp)
                            }
                            if (resolvedMsgs > 0L) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cardContainerColor)
                                        .border(0.5.dp, cardBorderColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Forum, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "${formatCompactCount(resolvedMsgs)} msgs",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = contentTextColor.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                            } else if (isExtractLoading) {
                                JanitorGlassSweepPill(modifier = Modifier.width(84.dp).height(22.dp), cornerRadius = 8.dp)
                            }
                        }
                    }

                    // Row 3: Permanent / Temporary / Total Token Estimates (liquid-glass light-sweep while loading)
                    val permTokens = remember(fullExtract, character) {
                        val serverPerm = fullExtract?.permanentTokens ?: 0
                        if (serverPerm > 0) serverPerm
                        else {
                            val sp = fullExtract?.systemPrompt ?: character.systemPrompt.orEmpty()
                            val sc = fullExtract?.scenario.orEmpty()
                            if (sp.isNotBlank() || sc.isNotBlank()) ((sp.length + sc.length) / 4).coerceAtLeast(1) else 0
                        }
                    }
                    val tempTokens = remember(fullExtract, character) {
                        val serverTemp = fullExtract?.temporaryTokens ?: 0
                        if (serverTemp > 0) serverTemp
                        else {
                            val fm = fullExtract?.firstMessage ?: character.firstMessage.orEmpty()
                            if (fm.isNotBlank()) (fm.length / 4).coerceAtLeast(1) else 0
                        }
                    }
                    val totalTokens = remember(fullExtract, character, permTokens, tempTokens) {
                        val serverTot = maxOf(fullExtract?.totalTokens ?: 0, character.totalTokens)
                        if (serverTot > 0) serverTot else (permTokens + tempTokens)
                    }
                    if (isExtractLoading || totalTokens > 0 || permTokens > 0 || tempTokens > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple("Permanent", permTokens, isExtractLoading && permTokens == 0),
                                Triple("Temporary", tempTokens, isExtractLoading && tempTokens == 0),
                                Triple("Total Tokens", totalTokens, isExtractLoading && totalTokens == 0),
                            ).forEach { (label, count, loadingThis) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = cardContainerColor,
                                    border = BorderStroke(0.5.dp, cardBorderColor),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        AnimatedContent(
                                            targetState = loadingThis,
                                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                            label = "token_stat_$label",
                                        ) { loading ->
                                            if (loading) {
                                                JanitorGlassSweepPill(modifier = Modifier.width(42.dp).height(15.dp), cornerRadius = 6.dp)
                                            } else {
                                                val formatted = when {
                                                    count <= 0 -> "N/A"
                                                    label == "Total Tokens" -> "$count"
                                                    else -> "~$count"
                                                }
                                                Text(
                                                    text = formatted,
                                                    fontSize = 13.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            color = Color.White.copy(alpha = 0.56f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tags heading & tags row
                    if (character.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tags",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = contentTextColor.copy(alpha = 0.7f)
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(character.tags, key = { it }) { tagId ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color(0xFF000000))
                                        .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = tagId.replace("_", " ").trim(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Blurb
                    val blurbRaw = fullExtract?.description?.takeIf { it.isNotBlank() }
                        ?: fullExtract?.bio?.takeIf { it.isNotBlank() }
                        ?: character.description?.takeIf { it.isNotBlank() }
                        ?: character.bio.orEmpty()
                    val cleanBlurb = remember(blurbRaw) { cleanBlurbText(blurbRaw) }
                    if (cleanBlurb.isNotBlank()) {
                        val firstPara = cleanBlurb.split("\n\n").firstOrNull()?.trim().orEmpty()
                        if (firstPara.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = firstPara,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Primary Action: Agency-grade Import to Hub button with liquid wave, radial emerald wipe & sparks
                    Spacer(modifier = Modifier.height(6.dp))
                    val importButtonScale by animateFloatAsState(
                        targetValue = when {
                            isImporting -> 0.978f
                            importStatus == ImportStatus.SUCCESS -> 1.015f
                            else -> 1f
                        },
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 200f),
                        label = "ImportButtonScale",
                    )
                    val radialWipeProgress = remember(character.id) { androidx.compose.animation.core.Animatable(0f) }
                    val sparkProgress = remember(character.id) { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(importStatus) {
                        if (importStatus == ImportStatus.SUCCESS) {
                            radialWipeProgress.snapTo(0f)
                            sparkProgress.snapTo(0f)
                            launch {
                                radialWipeProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
                            }
                            launch {
                                delay(120)
                                sparkProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
                            }
                        } else {
                            radialWipeProgress.snapTo(0f)
                            sparkProgress.snapTo(0f)
                        }
                    }
                    val waveTransition = rememberInfiniteTransition(label = "import_wave")
                    val wavePos by waveTransition.animateFloat(
                        initialValue = -0.4f,
                        targetValue = 1.6f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1450, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "import_wave_pos",
                    )
                    val buttonBaseBgColor by animateColorAsState(
                        targetValue = when (importStatus) {
                            ImportStatus.ERROR -> Color(0xFFD32F2F)
                            else -> Color.White
                        },
                        animationSpec = tween(480, easing = FastOutSlowInEasing),
                        label = "ImportButtonBg",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .graphicsLayer {
                                scaleX = importButtonScale
                                scaleY = importButtonScale
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(buttonBaseBgColor)
                            .clickable(enabled = !isImporting && importStatus != ImportStatus.SUCCESS) {
                                haptics.perform(HapticPattern.Pop)
                                isImporting = true
                                scope.launch {
                                    val importStartMs = System.currentTimeMillis()
                                    try {
                                        val extractToUse = fullExtract ?: withContext(Dispatchers.IO) {
                                            val resp = httpClient.execute(
                                                PlatformHttpRequest(
                                                    method = "POST",
                                                    url = "$JANITOR_BASE_URL/api/extract",
                                                    body = JsonInstant.encodeToString(JanitorExtractRequest(botId = character.id, characterId = character.id)).toByteArray(),
                                                    mediaType = "application/json",
                                                )
                                            )
                                            if (resp.statusCode in 200..299) {
                                                JsonInstant.decodeFromString<JanitorExtractResponse>(String(resp.body, charset = Charsets.UTF_8))
                                            } else null
                                        }

                                        // Artificially pace instant/cached imports so the liquid wave reads smoothly
                                        val elapsedMs = System.currentTimeMillis() - importStartMs
                                        val minWaveMs = 520L
                                        if (elapsedMs < minWaveMs) {
                                            delay(minWaveMs - elapsedMs)
                                        }

                                        if (extractToUse != null) {
                                            val newTagNames = extractToUse.tags.filter { tagName ->
                                                tagName.isNotBlank() && settings.assistantTags.none { tag -> tag.name == tagName }
                                            }
                                            val updatedSettings = if (newTagNames.isNotEmpty()) {
                                                val newTags = newTagNames.map { Tag(id = Uuid.random(), name = it) }
                                                assistantVM.updateSettings(
                                                    settings.copy(assistantTags = settings.assistantTags + newTags)
                                                )
                                                settings.copy(assistantTags = settings.assistantTags + newTags)
                                            } else {
                                                settings
                                            }
                                            val assistant = extractToAssistant(extractToUse, updatedSettings)
                                            assistantVM.addAssistant(assistant)
                                            isImporting = false
                                            importStatus = ImportStatus.SUCCESS
                                            haptics.perform(HapticPattern.Success)
                                            delay(1750)
                                            onDismiss()
                                            toaster.show("Imported ${character.name}", ToastType.Success)
                                        } else {
                                            isImporting = false
                                            importStatus = ImportStatus.ERROR
                                            toaster.show("Import failed: unable to fetch character data", ToastType.Error)
                                        }
                                    } catch (e: Exception) {
                                        if (e is CancellationException) throw e
                                        isImporting = false
                                        importStatus = ImportStatus.ERROR
                                        toaster.show("Import error: ${e.message ?: "network issue"}", ToastType.Error)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Continuous translucent wave while importing + radial emerald burst & micro sparks on success
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            if (isImporting) {
                                val cx = wavePos * size.width
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.08f),
                                            Color.Black.copy(alpha = 0.16f),
                                            Color.Black.copy(alpha = 0.08f),
                                            Color.Transparent,
                                        ),
                                        start = androidx.compose.ui.geometry.Offset(cx - size.width * 0.3f, 0f),
                                        end = androidx.compose.ui.geometry.Offset(cx + size.width * 0.3f, size.height),
                                    )
                                )
                            }
                            val wipe = radialWipeProgress.value
                            if (wipe > 0.001f) {
                                val origin = androidx.compose.ui.geometry.Offset(size.width * 0.38f, size.height * 0.5f)
                                val maxR = kotlin.math.hypot(size.width.toDouble(), size.height.toDouble()).toFloat()
                                drawCircle(
                                    color = Color(0xFF1E7E34),
                                    radius = maxR * wipe,
                                    center = origin,
                                )
                            }
                            val sp = sparkProgress.value
                            if (sp in 0.02f..0.98f) {
                                val origin = androidx.compose.ui.geometry.Offset(size.width * 0.38f, size.height * 0.5f)
                                val sparkAlpha = (1f - sp).coerceIn(0f, 1f) * 0.85f
                                val angles = listOf(-45.0, -135.0, 35.0, 145.0)
                                angles.forEach { deg ->
                                    val rad = Math.toRadians(deg)
                                    val dist = 12f + 26f * sp
                                    val px = origin.x + (kotlin.math.cos(rad) * dist).toFloat()
                                    val py = origin.y + (kotlin.math.sin(rad) * dist).toFloat()
                                    drawCircle(
                                        color = Color.White.copy(alpha = sparkAlpha),
                                        radius = (2.6f * (1f - sp * 0.5f)).coerceAtLeast(0.8f),
                                        center = androidx.compose.ui.geometry.Offset(px, py),
                                    )
                                }
                            }
                        }
                        AnimatedContent(
                            targetState = importStatus to isImporting,
                            transitionSpec = { fadeIn(tween(340, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(240)) },
                            label = "ImportButtonContent",
                        ) { (status, importingNow) ->
                            when (status) {
                                ImportStatus.SUCCESS -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        me.lucid.domchat.ui.motion.AnimatedCheckmarkPath(
                                            modifier = Modifier.size(19.dp),
                                            color = Color.White,
                                            strokeWidth = 2.4.dp,
                                            durationMs = 540,
                                        )
                                        Text("Imported!", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                                    }
                                }
                                ImportStatus.ERROR -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Failed",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text("Import Failed", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                                    }
                                }
                                else -> {
                                    if (importingNow) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            me.lucid.domchat.ui.motion.OrbitalStatusRing(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.Black,
                                            )
                                            Text("Importing...", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color.Black)
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isAlreadyInHub) Icons.Rounded.Refresh else Icons.Rounded.Download,
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = if (isAlreadyInHub) "Import Again" else "Import to Hub",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 3 Inspection Tabs (Notes, Personality, Greetings) with spring-gliding glass pill
                    me.lucid.domchat.ui.motion.LiquidGlassSegmentedTabs(
                        tabs = sheetTabTitles,
                        selectedIndex = sheetSelectedTab,
                        onSelect = { sheetSelectedTab = it },
                        height = 42.dp,
                        fontSize = 13.sp,
                        containerCornerRadius = 14.dp,
                        thumbCornerRadius = 10.dp,
                        containerColor = cardContainerColor,
                        thumbColor = Color(0xFF000000),
                    )

                    val minTabFloorDp = with(LocalDensity.current) {
                        if (!isExtractLoading && sheetScrollState.value > 0 && sheetViewportHeightPx > 0) {
                            (sheetViewportHeightPx - 120).coerceAtLeast(0).toDp()
                        } else {
                            0.dp
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minTabFloorDp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                    AnimatedContent<Int>(
                        targetState = sheetSelectedTab,
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopStart,
                        transitionSpec = {
                            val isForward = targetState > initialState
                            (fadeIn(animationSpec = tween(220)) + slideInHorizontally(animationSpec = tween(220)) { width -> if (isForward) width / 4 else -width / 4 }) togetherWith
                                (fadeOut(animationSpec = tween(180)) + slideOutHorizontally(animationSpec = tween(180)) { width -> if (isForward) -width / 4 else width / 4 }) using
                                SizeTransform(clip = false)
                        },
                        label = "JanitorSheetTabsContent"
                    ) { tab ->
                        when (tab) {
                            0 -> {
                                // Notes Tab — full creator notes / bio (with in-place embedded images)
                                // Prefer the /api/extract payload (full bio/description from the
                                // detail endpoint) over the list card's possibly-truncated fields,
                                // matching what Character Hub shows when the character is opened
                                // from there.
                                val extractNotes = fullExtract?.description?.takeIf { it.isNotBlank() }
                                    ?: fullExtract?.bio?.takeIf { it.isNotBlank() }
                                    ?: character.description?.takeIf { it.isNotBlank() }
                                    ?: character.bio
                                val rawNotes = extractNotes.orEmpty()

                                if (isExtractLoading) {
                                    JanitorGlassContentLoader(
                                        title = "Loading creator notes",
                                        subtitle = "Preparing card description & formatting...",
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(cardContainerColor, RoundedCornerShape(16.dp))
                                            .border(0.5.dp, cardBorderColor, RoundedCornerShape(16.dp))
                                            .padding(16.dp),
                                    ) {
                                        val notesContent = rawNotes
                                        if (notesContent.isNotBlank()) {
                                            val hasRichCss = remember(notesContent) {
                                                RichHtmlDetector.isRichStyledHtmlBlock(notesContent) ||
                                                    notesContent.contains("<style", ignoreCase = true)
                                            }
                                            val hasHtml = remember(notesContent) {
                                                hasRichCss ||
                                                    notesContent.contains("<p", ignoreCase = true) ||
                                                    notesContent.contains("<div", ignoreCase = true) ||
                                                    notesContent.contains("<img", ignoreCase = true) ||
                                                    notesContent.contains("<span", ignoreCase = true) ||
                                                    notesContent.contains("<center", ignoreCase = true) ||
                                                    notesContent.contains("<details", ignoreCase = true) ||
                                                    notesContent.contains("<h1", ignoreCase = true) ||
                                                    notesContent.contains("<h2", ignoreCase = true) ||
                                                    notesContent.contains("<h3", ignoreCase = true) ||
                                                    notesContent.contains("<br", ignoreCase = true) ||
                                                    notesContent.contains("<hr", ignoreCase = true)
                                            }
                                            when {
                                                hasRichCss -> {
                                                    RichHtmlCard(
                                                        html = notesContent,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                                hasHtml -> {
                                                    SimpleHtmlBlock(html = notesContent)
                                                }
                                                else -> {
                                                    MarkdownBlock(
                                                        content = formatRoleplayTextWithCdnImages(
                                                            sanitizeHtml(notesContent)
                                                        )
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "No notes available.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                            1 -> {
                                // Personality Tab — system prompt / definition
                                if (isExtractLoading) {
                                    JanitorGlassContentLoader(
                                        title = "Loading personality",
                                        subtitle = "Fetching character definition...",
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(cardContainerColor)
                                            .border(0.5.dp, cardBorderColor, RoundedCornerShape(16.dp))
                                            .padding(16.dp),
                                    ) {
                                        val systemPrompt = fullExtract?.systemPrompt ?: character.systemPrompt ?: ""
                                        if (systemPrompt.isNotBlank()) {
                                            Text(
                                                text = systemPrompt,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = contentTextColor.copy(alpha = 0.9f),
                                            )
                                        } else {
                                            Text(
                                                text = "No system prompt defined.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                            2 -> {
                                // Greetings Tab — tabbed carousel matching Character Hub
                                if (isExtractLoading) {
                                    JanitorGlassContentLoader(
                                        title = "Loading greetings",
                                        subtitle = "Fetching intro & alternate scenarios...",
                                    )
                                } else {
                                    val allGreetings = remember(fullExtract, character) {
                                        val list = mutableListOf<String>()
                                        val first = fullExtract?.firstMessage ?: character.firstMessage.orEmpty()
                                        if (first.isNotBlank() && !isDummyGreeting(first)) {
                                            list.add(first)
                                        }
                                        val alts = fullExtract?.alternateGreetings ?: character.alternateGreetings
                                        alts.filter { it.isNotBlank() && !isDummyGreeting(it) }.forEach { list.add(it) }
                                        list
                                    }
                                    val formattedGreetings = remember(allGreetings) {
                                        allGreetings.map { raw ->
                                            formatRoleplayTextWithCdnImages(cleanHtmlImgToMarkdown(raw))
                                        }
                                    }

                                    if (allGreetings.isNotEmpty()) {
                                        val safeIndex = activeGreetingIndex.coerceIn(0, allGreetings.lastIndex)
                                        val greetingRowState = rememberLazyListState()
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (allGreetings.size > 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFF000000))
                                                        .border(0.5.dp, cardBorderColor, RoundedCornerShape(12.dp))
                                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                                ) {
                                                    LazyRow(
                                                        state = greetingRowState,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        items(allGreetings.size, key = { it }) { idx ->
                                                            val isGreetingSelected = safeIndex == idx
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(Color(0xFF000000))
                                                                    .border(
                                                                        0.5.dp,
                                                                        if (isGreetingSelected) {
                                                                            Brush.verticalGradient(
                                                                                listOf(
                                                                                    Color.White.copy(alpha = 0.42f),
                                                                                    Color.White.copy(alpha = 0.18f),
                                                                                    Color.White.copy(alpha = 0.06f),
                                                                                )
                                                                            )
                                                                        } else cardBorderColor,
                                                                        RoundedCornerShape(8.dp)
                                                                    )
                                                                    .clickable {
                                                                        if (idx != safeIndex) {
                                                                            haptics.perform(HapticPattern.Tick)
                                                                            activeGreetingIndex = idx
                                                                        }
                                                                    }
                                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (idx == 0) "Intro #1 (Default)" else "Greeting #${idx + 1}",
                                                                    fontSize = 12.sp,
                                                                    fontWeight = if (isGreetingSelected) FontWeight.Bold else FontWeight.Medium,
                                                                    color = if (isGreetingSelected) Color(0xFFFFFFFF) else Color.White.copy(alpha = 0.65f)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            AnimatedContent(
                                                targetState = safeIndex,
                                                modifier = Modifier.fillMaxWidth(),
                                                contentAlignment = Alignment.TopStart,
                                                transitionSpec = {
                                                    val direction = if (targetState > initialState) 1 else -1
                                                    (slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { width -> (width / 5) * direction } +
                                                        fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))) togetherWith
                                                        (slideOutHorizontally(animationSpec = tween(160, easing = FastOutSlowInEasing)) { width -> (-width / 5) * direction } +
                                                            fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))) using
                                                        SizeTransform(clip = false) { _, _ ->
                                                            tween(durationMillis = 260, easing = FastOutSlowInEasing)
                                                        }
                                                },
                                                label = "janitor_greetings_carousel"
                                            ) { currentIdx ->
                                                val greetingContent = formattedGreetings.getOrNull(currentIdx).orEmpty()
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(cardContainerColor)
                                                        .border(0.5.dp, cardBorderColor, RoundedCornerShape(16.dp))
                                                        .padding(16.dp)
                                                ) {
                                                    MarkdownBlock(
                                                        content = greetingContent,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(cardContainerColor)
                                                .border(0.5.dp, cardBorderColor, RoundedCornerShape(16.dp))
                                                .padding(16.dp)
                                        ) {
                                            Text(
                                                text = "No greetings available.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }

                    Spacer(modifier = Modifier.height(10.dp).navigationBarsPadding())
                }
            }

            // Close button floating at top-right with safe margin (sticky, matching Character Hub)
            val sheetDismiss = LocalSheetDismiss.current
            IconButton(
                onClick = { sheetDismiss?.invoke() ?: onDismiss() },
                modifier = Modifier
                    .padding(top = 16.dp, end = 16.dp)
                    .align(Alignment.TopEnd)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF000000))
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
}

    if (showFullScreenImage && imageUrl.isNotBlank()) {
        val dismissImage: () -> Unit = {
            haptics.perform(HapticPattern.Tick)
            showFullScreenImage = false
        }
        Dialog(
            onDismissRequest = dismissImage,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            LaunchedEffect(Unit) {
                haptics.perform(HapticPattern.Pop)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { dismissImage() },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = character.name,
                    modifier = Modifier.fillMaxSize(),
                    alignment = Alignment.Center,
                    contentScale = ContentScale.Fit,
                )
                // Close button top-end
                Surface(
                    onClick = dismissImage,
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 16.dp, end = 16.dp)
                        .align(Alignment.TopEnd)
                        .size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Download button bottom-end (matching chat)
                Surface(
                    onClick = {
                        scope.launch {
                            try {
                                val uri = imageUrl.toUri()
                                val fileName = "${character.name.replace(" ", "_")}_${System.currentTimeMillis()}.png"
                                context.saveToDownloads(uri, fileName)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    },
                    shape = CircleShape,
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp, end = 24.dp)
                        .align(Alignment.BottomEnd)
                        .size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download Image",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Custom pulsing dark-glass orbital loader. Replaces the stock circular progress spinner
 * with a rotating ring that pulses alpha, matching the unified 0xFF141520 glass theme.
 */
@Composable
internal fun JanitorOrbitalLoader(modifier: Modifier = Modifier.size(54.dp)) {
    val infiniteTransition = rememberInfiniteTransition(label = "janitorOrbital")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitalRotation"
    )
    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitalCounterRotation"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbitalPulse"
    )
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Outer glowing spinning aperture
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = rotation
                    alpha = 0.7f + 0.3f * pulse
                }
                .border(
                    1.5.dp,
                    Brush.sweepGradient(
                        listOf(
                            Color.White.copy(alpha = 0.95f),
                            Color.White.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.75f),
                        )
                    ),
                    CircleShape
                )
        )
        // Inner counter-rotating ring
        Box(
            modifier = Modifier
                .fillMaxSize(0.60f)
                .graphicsLayer {
                    rotationZ = counterRotation
                    alpha = 0.5f + 0.5f * pulse
                }
                .border(
                    1.dp,
                    Brush.sweepGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.85f),
                            Color.Transparent,
                        )
                    ),
                    CircleShape
                )
        )
        // Center pulsing beacon
        Box(
            modifier = Modifier
                .fillMaxSize(0.22f)
                .graphicsLayer {
                    scaleX = 0.8f + 0.35f * pulse
                    scaleY = 0.8f + 0.35f * pulse
                    alpha = 0.75f + 0.25f * pulse
                }
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
internal fun CharacterCard(
    character: JanitorCharacter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val imageUrl = resolveAvatarUrl(character.avatarHash ?: character.avatarHash2)

    val isDark = LocalDarkMode.current
    val cardBg = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(
                0.5.dp,
                LiquidGlassTokens.SpecularBorderSubtle,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick),
    ) {
        // Full-bleed avatar background (disable Coil CrossfadePainter which forces center alignment)
        val placeholderPainter = painterResource(id = R.drawable.placeholder_dark)
        Image(
            painter = placeholderPainter,
            contentDescription = if (imageUrl.isBlank()) character.name else null,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.TopCenter,
            contentScale = ContentScale.Crop,
        )
        if (imageUrl.isNotBlank()) {
            val context = LocalContext.current
            val imageRequest = remember(imageUrl, context) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(360, 520)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            var loadedInstant by remember(imageUrl) { mutableStateOf(false) }
            var loadedAnimated by remember(imageUrl) { mutableStateOf(false) }
            val imageAlpha by animateFloatAsState(
                targetValue = if (loadedAnimated) 1f else 0f,
                animationSpec = tween(220),
                label = "jai_card_img_fade",
            )
            AsyncImage(
                model = imageRequest,
                contentDescription = character.name,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (loadedInstant) 1f else imageAlpha },
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    if (state.result.dataSource == coil3.decode.DataSource.MEMORY_CACHE ||
                        state.result.dataSource == coil3.decode.DataSource.MEMORY
                    ) {
                        loadedInstant = true
                    } else {
                        loadedAnimated = true
                    }
                },
            )
        }

        // Bottom vertical gradient scrim: transparent -> pure black
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.50f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF000000).copy(alpha = 0.55f),
                            Color(0xFF000000).copy(alpha = 0.92f),
                        )
                    )
                )
        )

        // Bottom content: display name + chat/msg counts + tag row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val displayName = character.name.takeIf { it.isNotBlank() } ?: "Character"
            Text(
                text = displayName,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                lineHeight = 16.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = Color.White,
            )

            // Creator + Chat & Message counts directly on card
            val creatorLabel = character.resolvedCreatorName()
            if (creatorLabel.isNotBlank() || character.chatCount > 0L || character.messageCount > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (character.chatCount > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(10.dp))
                            Text(
                                text = formatCompactCount(character.chatCount),
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                            )
                        }
                    }
                    if (character.messageCount > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Rounded.Forum, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(10.dp))
                            Text(
                                text = formatCompactCount(character.messageCount),
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                            )
                        }
                    }
                    if (creatorLabel.isNotBlank() && character.chatCount == 0L && character.messageCount == 0L) {
                        Text(
                            text = "@$creatorLabel",
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Horizontally scrollable tag pills with smooth left & right edge fades
            val tagScrollState = rememberScrollState()
            val canScrollTagsLeft by remember(tagScrollState) {
                derivedStateOf { tagScrollState.canScrollBackward }
            }
            val canScrollTagsRight by remember(tagScrollState) {
                derivedStateOf { tagScrollState.maxValue != Int.MAX_VALUE && tagScrollState.canScrollForward }
            }
            val leftTagFade = animateFloatAsState(
                targetValue = if (canScrollTagsLeft) 1f else 0f,
                animationSpec = tween(220),
                label = "jai_card_tags_left_fade",
            )
            val rightTagFade = animateFloatAsState(
                targetValue = if (canScrollTagsRight) 1f else 0f,
                animationSpec = tween(220),
                label = "jai_card_tags_right_fade",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fadeHorizontalEdges(
                        leftProgress = { leftTagFade.value },
                        rightProgress = { rightTagFade.value },
                        fadeWidthDp = 28.dp,
                    )
                    .horizontalScroll(tagScrollState),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                character.tags.forEach { tagId ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF000000))
                            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(20.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = tagId.toString().replace("_", " "),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun extractToAssistant(extract: JanitorExtractResponse, settings: Settings): Assistant {
    val rawName = extract.name ?: "Imported Character"
    val creator = extract.creator ?: extract.creatorName
    val avatarUrl = resolveAvatarUrl(extract.avatarHash ?: extract.avatarHash2)
    val systemPrompt = extract.systemPrompt ?: ""
    // Full bio / description stays in the extract (shown in the sheet's Notes / Personality
    // tabs). creatorNotes preserves the full description (never truncated). Embedded image URLs
    // are rendered in-place in the inspector Notes tab via MarkdownBlock / SimpleHtmlBlock; they
    // are NOT appended as a raw "---\nEmbedded images:\n..." block to creatorNotes.
    val fullNotes = when {
        !extract.description.isNullOrBlank() -> extract.description
        !extract.bio.isNullOrBlank() -> extract.bio
        else -> ""
    }
    val creatorNotes = fullNotes.trimEnd()

    // Map firstMessage to presetMessages as an assistant greeting
    val presetMessages = extract.firstMessage?.takeIf { it.isNotBlank() }?.let { message ->
        listOf(
            UIMessage(
                role = MessageRole.ASSISTANT,
                parts = listOf(UIMessagePart.Text(message)),
            )
        )
    } ?: emptyList()

    // Register string tags into settings.assistantTags, assigning tag UUIDs to assistant.tags
    val registeredTagIds = extract.tags.filter { it.isNotBlank() }.map { tagName ->
        settings.assistantTags.find { it.name == tagName }?.id ?: Uuid.random()
    }

    return Assistant(
        name = rawName,
        displayName = rawName,
        chatName = extractCleanChatName(rawName),
        avatar = if (avatarUrl.isBlank()) Avatar.Dummy else Avatar.Image(avatarUrl),
        systemPrompt = systemPrompt,
        presetMessages = presetMessages,
        alternateGreetings = extract.alternateGreetings,
        creator = creator,
        creatorNotes = creatorNotes,
        characterVersion = extract.characterVersion ?: "",
        scenario = extract.scenario?.takeIf { it.isNotBlank() },
        exampleDialogue = extract.exampleDialogue?.takeIf { it.isNotBlank() },
        tags = registeredTagIds,
    )
}

/**
 * Extracts a clean chat name from a raw bot name by cutting at the first platform
 * delimiter ('|', '-', '—', '[', '('). Returns the full name trimmed when no
 * delimiter is present. Strictly null-safe; never throws on blank input.
 */
private fun extractCleanChatName(name: String): String {
    val delimiters = charArrayOf('|', '-', '\u2014', '[', '(')
    val cutIndex = delimiters.map { name.indexOf(it) }.filter { it > 0 }.minOrNull() ?: name.length
    val clean = name.substring(0, cutIndex.coerceAtLeast(0).coerceAtMost(name.length)).trim()
    return clean.ifBlank { name.trim() }
}

private val BLURB_STYLE_REGEX = Regex("""<style\b[^>]*>[\s\S]*?</style>""", RegexOption.IGNORE_CASE)
private val BLURB_MD_IMG_REGEX = Regex("""!\[.*?\]\(.*?\)""")
private val BLURB_RAW_IMG_URL_REGEX = Regex("""https?://[^\s<>"]+\.(?:png|jpg|jpeg|webp|gif)(\?[^\s<>"]*)?""", RegexOption.IGNORE_CASE)
private val BLURB_BR_REGEX = Regex("""(?i)<br\s*/?>""")
private val BLURB_P_CLOSE_REGEX = Regex("""(?i)</p>""")
private val BLURB_HTML_TAG_REGEX = Regex("""<[^>]*>""")
private val BLURB_DEC_ENTITY_REGEX = Regex("""&#(\d+);""")
private val BLURB_HEX_ENTITY_REGEX = Regex("""&#x([0-9a-fA-F]+);""")

/**
 * Strips HTML tags, Markdown images, raw image URLs, and unescapes common entities,
 * returning clean plain text for blurb and card descriptions.
 */
private fun cleanBlurbText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    // Slice to first 6KB so 240KB custom-CSS notes never stall the UI thread just to compute a 3-line blurb
    val sample = if (raw.length > 6000) raw.substring(0, 6000) else raw
    return sample
        .replace(BLURB_STYLE_REGEX, "")
        .replace(BLURB_MD_IMG_REGEX, "")
        .replace(BLURB_RAW_IMG_URL_REGEX, "")
        .replace(BLURB_BR_REGEX, "\n")
        .replace(BLURB_P_CLOSE_REGEX, "\n\n")
        .replace(BLURB_HTML_TAG_REGEX, "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace(BLURB_DEC_ENTITY_REGEX) { match ->
            match.groupValues[1].toIntOrNull()?.let { it.toChar() }?.toString() ?: ""
        }
        .replace(BLURB_HEX_ENTITY_REGEX) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { it.toChar() }?.toString() ?: ""
        }
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .joinToString("\n\n")
        .trim()
}

/**
 * Strips HTML tags and unescapes common entities, returning plain text. Used for short
 * blurbs (creatorNotes) so rich HTML descriptions don't get truncated mid-tag.
 */
private fun stripHtmlTags(html: String): String {
    return html
        .replace(Regex("<[^>]*>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace(Regex("&#(\\d+);")) { match ->
            match.groupValues[1].toIntOrNull()?.let { it.toChar() }?.toString() ?: match.value
        }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { it.toChar() }?.toString() ?: match.value
        }
        .trim()
}

/**
 * Returns true if a greeting text is a dummy placeholder (single dot, dash, underscore, "none"/"None"/"null", empty).
 */
private fun isDummyGreeting(text: String?): Boolean {
    val t = text?.trim() ?: return true
    return when (t) {
        "", ".", "..", "...", "-", "_", "none", "None", "null" -> true
        else -> false
    }
}
