package me.lucid.domchat.ui.pages.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import me.lucid.domchat.ui.motion.EntranceDirection
import me.lucid.domchat.ui.motion.LocalMotionPolicy
import me.lucid.domchat.ui.motion.entrance
import me.lucid.domchat.ui.component.backdrop.LocalAppBackdrop
import me.lucid.domchat.ui.component.backdrop.backdrops.LayerBackdrop
import me.lucid.domchat.ui.component.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.lucid.ai.ui.UIMessage
import me.lucid.domchat.R
import me.lucid.domchat.Screen
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.datastore.getAssistantById
import me.lucid.domchat.data.datastore.getEffectiveDisplaySetting
import me.lucid.domchat.data.model.Conversation
import me.lucid.ai.ui.MessageNode
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.ui.components.chat.ChatMessageTurn
import me.lucid.domchat.ui.components.chat.MessageTurnGroup
import me.lucid.domchat.ui.components.chat.groupIntoTurns
import me.lucid.domchat.ui.components.ui.ListSelectableItem
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.ImeLazyListAutoScroller
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.utils.plus
import kotlin.uuid.Uuid
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import me.lucid.ai.ui.UIMessagePart
import me.lucid.domchat.ui.context.LocalNavController
import me.lucid.domchat.utils.BidiDirection
import me.lucid.domchat.utils.appLocale
import me.lucid.domchat.utils.openUrl
import me.lucid.domchat.utils.resolveBidiDirection
import me.lucid.domchat.utils.navigateToChatPage
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextDirection
import me.lucid.domchat.ui.modifier.blurredContainerColor
import me.lucid.domchat.ui.modifier.domChatBlurEffect

private const val TAG = "ChatList"
private const val ScrollBottomKey = "ScrollBottomKey"
private const val AssistantInitialTurnKey = "assistant_initial"
private const val AssistantResponseTurnKey = "assistant_response"

/**
 * Computes a cheap structural fingerprint of a [MessageNode] list that deliberately avoids
 * calling equals() on any [kotlinx.serialization.json.JsonElement] fields (which performs a
 * full deep structural comparison and is the source of scroll-stutter in tool-heavy chats).
 *
 * Only primitive/identity fields are mixed in: node IDs, selectIndex, message IDs, part count,
 * and the *length* of string payloads (never their content, which may embed large JSON).
 */
private fun List<MessageNode>.messageNodesSignature(): Long {
    var hash = -3750763034362895579L
    for (node in this) {
        hash = (hash xor node.id.hashCode().toLong()) * 1099511628211L
        hash = (hash xor node.selectIndex.toLong()) * 1099511628211L
        hash = (hash xor node.messages.size.toLong()) * 1099511628211L
        for (msg in node.messages) {
            hash = (hash xor msg.id.hashCode().toLong()) * 1099511628211L
            hash = (hash xor msg.parts.size.toLong()) * 1099511628211L
            hash = (hash xor msg.annotations.size.toLong()) * 1099511628211L
            for (part in msg.parts) {
                hash = when (part) {
                    is me.lucid.ai.ui.UIMessagePart.Text ->
                        (hash xor 1L xor part.text.length.toLong()) * 1099511628211L
                    is me.lucid.ai.ui.UIMessagePart.ToolCall ->
                        (hash xor 2L xor part.toolCallId.hashCode().toLong()
                            xor part.arguments.length.toLong()) * 1099511628211L
                    is me.lucid.ai.ui.UIMessagePart.ToolResult ->
                        // Use toolCallId + toolName only; never compare content/arguments JsonElement.
                        (hash xor 3L xor part.toolCallId.hashCode().toLong()
                            xor part.toolName.hashCode().toLong()) * 1099511628211L
                    is me.lucid.ai.ui.UIMessagePart.Reasoning ->
                        (hash xor 4L xor part.reasoning.length.toLong()) * 1099511628211L
                    else ->
                        (hash xor part::class.hashCode().toLong()) * 1099511628211L
                }
            }
        }
    }
    return hash
}

internal fun chatListTurnKey(
    group: MessageTurnGroup,
    index: Int,
    previousGroup: MessageTurnGroup? = null,
    isPendingAssistantTurn: Boolean,
): String {
    val previousUserId = previousGroup
        ?.takeIf { it.role == me.lucid.ai.core.MessageRole.USER }
        ?.lastNode
        ?.id

    return when {
        isPendingAssistantTurn && previousUserId != null -> "$AssistantResponseTurnKey:$previousUserId"
        isPendingAssistantTurn -> "$AssistantInitialTurnKey:pending"
        group.role == me.lucid.ai.core.MessageRole.ASSISTANT && previousUserId != null -> {
            "$AssistantResponseTurnKey:$previousUserId"
        }
        group.role == me.lucid.ai.core.MessageRole.ASSISTANT && previousGroup == null -> {
            "$AssistantInitialTurnKey:${group.firstNode.id}"
        }
        else -> "turn:${group.firstNode.id}"
    }
}

private fun buildChatStreamingFollowSignature(
    conversation: Conversation,
    loading: Boolean
): String {
    if (!loading) return "idle:${conversation.messageNodes.size}"
    val latestAssistant = conversation.messageNodes
        .asReversed()
        .asSequence()
        .map { it.currentMessage }
        .firstOrNull { it.role == me.lucid.ai.core.MessageRole.ASSISTANT }
    val textLength = latestAssistant
        ?.parts
        ?.filterIsInstance<UIMessagePart.Text>()
        ?.sumOf { it.text.length }
        ?: 0
    val activityLength = latestAssistant
        ?.parts
        ?.sumOf { part ->
            when (part) {
                is UIMessagePart.Text -> part.text.length
                is UIMessagePart.Reasoning -> part.reasoning.length
                is UIMessagePart.ToolCall -> part.arguments.length
                else -> 0
            }
        }
        ?: 0
    return "${conversation.messageNodes.size}:$textLength:$activityLength"
}

internal fun isChatListAtStreamingBottom(
    visibleItems: List<LazyListItemInfo>,
    canScrollForward: Boolean,
): Boolean {
    return visibleItems.isNotEmpty() && !canScrollForward
}

internal fun isStreamingFollowActive(
    loading: Boolean,
    isLastTurnActive: Boolean,
): Boolean = loading || isLastTurnActive

internal fun shouldAutoScrollOnStreamingUpdate(
    loading: Boolean,
    isLastTurnActive: Boolean,
    followStreamingBottom: Boolean,
    isUserInteracting: Boolean,
): Boolean {
    return isStreamingFollowActive(loading = loading, isLastTurnActive = isLastTurnActive) &&
        followStreamingBottom &&
        !isUserInteracting
}

internal fun shouldDetachStreamingBottomOnScroll(
    isScrolling: Boolean,
    loading: Boolean,
    isLastTurnActive: Boolean,
    isAutoScrolling: Boolean,
    isUserInteracting: Boolean,
    previousFirstIndex: Int,
    previousFirstOffset: Int,
    currentFirstIndex: Int,
    currentFirstOffset: Int,
): Boolean {
    if (!isScrolling || !isStreamingFollowActive(loading, isLastTurnActive) || isAutoScrolling) {
        return false
    }
    val movedUpIndex = currentFirstIndex < previousFirstIndex
    val movedUpOffset = currentFirstIndex == previousFirstIndex && currentFirstOffset < previousFirstOffset
    if (!movedUpIndex && !movedUpOffset) return false
    return isUserInteracting || movedUpIndex || (previousFirstOffset - currentFirstOffset) > 24
}

private class IdentityKey(val ref: Any?) {
    override fun equals(other: Any?): Boolean = other is IdentityKey && ref === other.ref
    override fun hashCode(): Int = System.identityHashCode(ref)
}

private fun BidiDirection.toLayoutDirection(): LayoutDirection {
    return if (this == BidiDirection.Rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
}

private fun BidiDirection.toComposeTextDirection(): TextDirection {
    return if (this == BidiDirection.Rtl) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr
}

private fun resolveSnippetDirection(text: String, locale: Locale): BidiDirection {
    return resolveBidiDirection(text = text, fallbackLocale = locale)
}

@Composable
fun ChatList(
    innerPadding: PaddingValues,
    conversation: Conversation,
    state: LazyListState,
    loading: Boolean,
    previewMode: Boolean,
    settings: Settings,
    // Clean wallpaper layer only. Chat bubbles must never sample the chat content
    // or page backdrop, otherwise messages mirror themselves onto their own glass.
    wallpaperBackdrop: LayerBackdrop = rememberLayerBackdrop(),
    contentMaxWidth: Dp = Dp.Unspecified,
    recentlyRestoredNodeIds: Set<Uuid> = emptySet(),
    initialSearchQuery: String? = null,
    searchQuery: String = initialSearchQuery.orEmpty(),
    onSearchQueryChange: (String) -> Unit = {},
    shareSelecting: Boolean = false,
    selectedShareItems: Set<Uuid> = emptySet(),
    onSelectedShareItemsChange: (Set<Uuid>) -> Unit = {},
    onRegenerate: (UIMessage) -> Unit = {},
    onEdit: (UIMessage) -> Unit = {},
    onForkMessage: (UIMessage) -> Unit = {},
    onDelete: (UIMessage) -> Unit = {},
    onDeleteSwipe: ((UIMessage) -> Unit)? = null,
    onUpdateMessage: (MessageNode) -> Unit = {},
    onAddCustomGreeting: () -> Unit = {},
    onJumpToMessage: (Int) -> Unit = {},
    onAssistantTurnActiveChanged: ((Boolean) -> Unit)? = null,
    onStreamingAutoScrollingChanged: ((Boolean) -> Unit)? = null,
) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalAppBackdrop provides wallpaperBackdrop) {
            AnimatedContent(
                targetState = previewMode,
                label = "ChatListMode",
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.8f) togetherWith fadeOut() + scaleOut(targetScale = 0.8f))
                }
            ) { target ->
                if (target) {
                    ChatListPreview(
                        innerPadding = innerPadding,
                        conversation = conversation,
                        settings = settings,
                        contentMaxWidth = contentMaxWidth,
                        onJumpToMessage = onJumpToMessage,
                        animatedVisibilityScope = this@AnimatedContent,
                        searchQuery = searchQuery,
                        onSearchQueryChange = onSearchQueryChange,
                    )
                } else {
                    ChatListNormal(
                        innerPadding = innerPadding,
                        conversation = conversation,
                        state = state,
                        loading = loading,
                        settings = settings,
                        contentMaxWidth = contentMaxWidth,
                        recentlyRestoredNodeIds = recentlyRestoredNodeIds,
                        selecting = shareSelecting,
                        selectedItems = selectedShareItems,
                        onSelectedItemsChange = onSelectedShareItemsChange,
                        onRegenerate = onRegenerate,
                        onEdit = onEdit,
                        onForkMessage = onForkMessage,
                        onDelete = onDelete,
                        onDeleteSwipe = onDeleteSwipe,
                        onUpdateMessage = onUpdateMessage,
                        onAddCustomGreeting = onAddCustomGreeting,
                        onAssistantTurnActiveChanged = onAssistantTurnActiveChanged,
                        onStreamingAutoScrollingChanged = onStreamingAutoScrollingChanged,
                        animatedVisibilityScope = this@AnimatedContent,
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedTransitionScope.ChatListNormal(
    innerPadding: PaddingValues,
    conversation: Conversation,
    state: LazyListState,
    loading: Boolean,
    settings: Settings,
    contentMaxWidth: Dp,
    recentlyRestoredNodeIds: Set<Uuid> = emptySet(),
    selecting: Boolean,
    selectedItems: Set<Uuid>,
    onSelectedItemsChange: (Set<Uuid>) -> Unit,
    onRegenerate: (UIMessage) -> Unit,
    onEdit: (UIMessage) -> Unit,
    onForkMessage: (UIMessage) -> Unit,
    onDelete: (UIMessage) -> Unit,
    onDeleteSwipe: ((UIMessage) -> Unit)? = null,
    onUpdateMessage: (MessageNode) -> Unit,
    onAddCustomGreeting: () -> Unit,
    onAssistantTurnActiveChanged: ((Boolean) -> Unit)? = null,
    onStreamingAutoScrollingChanged: ((Boolean) -> Unit)? = null,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val scope = rememberCoroutineScope()
    val motionPolicy = LocalMotionPolicy.current
    // Entrance window: only the first paint after opening this chat animates
    // the visible turns; afterwards only brand-new last turns animate, so
    // scrolling through history never pops items.
    val entranceOpen = remember(conversation.id) { mutableStateOf(true) }
    LaunchedEffect(conversation.id) {
        kotlinx.coroutines.delay(1500)
        entranceOpen.value = false
    }
    val loadingState by rememberUpdatedState(loading)
    var isRecentScroll by remember { mutableStateOf(false) }
    var followStreamingBottom by remember { mutableStateOf(true) }
    var forceBottomAttachPending by remember(conversation.id) { mutableStateOf(false) }
    var isLastTurnActive by remember(conversation.id) { mutableStateOf(false) }
    val isLastTurnActiveState by rememberUpdatedState(isLastTurnActive)
    val conversationUpdated by rememberUpdatedState(conversation)
    val context = LocalContext.current
    val navController = LocalNavController.current

    var scrollJob: Job? by remember { mutableStateOf(null) }
    var hasPendingStreamingSnap by remember { mutableStateOf(false) }
    var isUserInteracting by remember { mutableStateOf(false) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var sendFollowGraceUntilMs by remember(conversation.id) { mutableStateOf(0L) }

    suspend fun snapToStreamingBottom() {
        if (!shouldAutoScrollOnStreamingUpdate(loadingState, isLastTurnActiveState, followStreamingBottom, isUserInteracting)) {
            return
        }
        val layoutInfo = state.layoutInfo
        val totalCount = layoutInfo.totalItemsCount
        if (totalCount <= 0) return
        val targetIndex = totalCount - 1
        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
        isAutoScrolling = true
        onStreamingAutoScrollingChanged?.invoke(true)
        try {
            if (lastVisible != null && lastVisible.index == targetIndex) {
                val contentBottomEdge = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
                val overflowPx = (lastVisible.offset + lastVisible.size) - contentBottomEdge
                if (overflowPx > 1) {
                    state.scrollBy(overflowPx.toFloat())
                }
            } else {
                state.animateScrollToItem(targetIndex)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The lazy list can be between measure passes while a streaming turn morphs.
        } finally {
            isAutoScrolling = false
            onStreamingAutoScrollingChanged?.invoke(false)
        }
    }

    fun requestSnapToStreamingBottom() {
        if (!shouldAutoScrollOnStreamingUpdate(loadingState, isLastTurnActiveState, followStreamingBottom, isUserInteracting)) {
            return
        }
        if (scrollJob?.isActive == true) {
            hasPendingStreamingSnap = true
            return
        }
        scrollJob = scope.launch {
            do {
                if (!shouldAutoScrollOnStreamingUpdate(loadingState, isLastTurnActiveState, followStreamingBottom, isUserInteracting)) {
                    hasPendingStreamingSnap = false
                    break
                }
                hasPendingStreamingSnap = false
                snapToStreamingBottom()
                withFrameNanos { }
            } while (
                hasPendingStreamingSnap &&
                shouldAutoScrollOnStreamingUpdate(loadingState, isLastTurnActiveState, followStreamingBottom, isUserInteracting)
            )
        }
    }

    val currentConversationState = rememberUpdatedState(conversation)
    val onCitationClick = remember {
        { citationId: String ->
            run findCitation@{
                currentConversationState.value.currentMessages.forEach { message ->
                    message.parts.forEach { part ->
                        if (part is UIMessagePart.ToolResult && part.toolName == "search_web") {
                            val items = part.content.jsonObject["items"]?.jsonArray ?: return@forEach
                            items.forEach { item ->
                                val id = item.jsonObject["id"]?.jsonPrimitive?.content ?: return@forEach
                                val url = item.jsonObject["url"]?.jsonPrimitive?.content ?: return@forEach
                                if (citationId == id) {
                                    context.openUrl(url)
                                    return@findCitation
                                }
                            }
                        }
                    }
                }
            }
            Unit
        }
    }
    val generationHaptics = rememberPremiumHaptics(
        enabled = settings.displaySetting.enableMessageGenerationHapticEffect
    )
    var lastHapticTimeMs by remember(conversation.id) { mutableLongStateOf(0L) }
    val onStreamingTextRevealTick = remember(conversation.id, settings.displaySetting.enableMessageGenerationHapticEffect) {
        {
            if (settings.displaySetting.enableMessageGenerationHapticEffect) {
                val now = System.currentTimeMillis()
                if (now - lastHapticTimeMs >= 120L) {
                    lastHapticTimeMs = now
                    generationHaptics.perform(HapticPattern.ScrollEdge)
                }
            }
        }
    }

    // 聊天选择
    // 自动跟随键盘滚动
    ImeLazyListAutoScroller(lazyListState = state)

    Box(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        // Empty chat state removed - assistant icon now shown in TopBar

        // Detach immediately when the user starts dragging during streaming,
        // before programmatic scroll can override their touch gesture.
        LaunchedEffect(state) {
            state.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is androidx.compose.foundation.interaction.DragInteraction.Start -> {
                        isUserInteracting = true
                        if (isStreamingFollowActive(loadingState, isLastTurnActiveState)) {
                            followStreamingBottom = false
                            hasPendingStreamingSnap = false
                            scrollJob?.cancel()
                            scrollJob = null
                        }
                    }
                    is androidx.compose.foundation.interaction.DragInteraction.Stop,
                    is androidx.compose.foundation.interaction.DragInteraction.Cancel -> {
                        isUserInteracting = false
                    }
                }
            }
        }

        // User scrolls detach live following; reaching the bottom reattaches it.
        LaunchedEffect(state) {
            var previousFirstIndex = state.firstVisibleItemIndex
            var previousFirstOffset = state.firstVisibleItemScrollOffset
            snapshotFlow {
                Triple(state.isScrollInProgress, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
            }.collect { (isScrolling, firstIndex, firstOffset) ->
                if (isScrolling && isStreamingFollowActive(loadingState, isLastTurnActiveState)) {
                    val scrolledDown = firstIndex > previousFirstIndex ||
                        (firstIndex == previousFirstIndex && firstOffset > previousFirstOffset)
                    val inSendGraceWindow = !isUserInteracting && android.os.SystemClock.uptimeMillis() < sendFollowGraceUntilMs
                    if (
                        !inSendGraceWindow &&
                        shouldDetachStreamingBottomOnScroll(
                            isScrolling = isScrolling,
                            loading = loadingState,
                            isLastTurnActive = isLastTurnActiveState,
                            isAutoScrolling = isAutoScrolling,
                            isUserInteracting = isUserInteracting,
                            previousFirstIndex = previousFirstIndex,
                            previousFirstOffset = previousFirstOffset,
                            currentFirstIndex = firstIndex,
                            currentFirstOffset = firstOffset,
                        )
                    ) {
                        followStreamingBottom = false
                        hasPendingStreamingSnap = false
                        scrollJob?.cancel()
                        scrollJob = null
                    } else if (
                        scrolledDown &&
                        isChatListAtStreamingBottom(
                            visibleItems = state.layoutInfo.visibleItemsInfo,
                            canScrollForward = state.canScrollForward,
                        )
                    ) {
                        followStreamingBottom = true
                    }
                }
                previousFirstIndex = firstIndex
                previousFirstOffset = firstOffset
            }
        }

        // New generations start attached unless the user scrolls away.
        // Give a short grace window so keyboard-close layout shifts don't falsely detach auto-scroll.
        LaunchedEffect(loading) {
            if (loading) {
                followStreamingBottom = true
                forceBottomAttachPending = true
                sendFollowGraceUntilMs = android.os.SystemClock.uptimeMillis() + 900L
            } else {
                forceBottomAttachPending = false
            }
        }

        // Whenever a brand-new user turn is appended to this conversation, always re-attach and scroll into view.
        val latestUserNodeId = remember(conversation.messageNodes) {
            conversation.messageNodes.lastOrNull { it.role == me.lucid.ai.core.MessageRole.USER }?.id
        }
        var lastSeenUserNodeId by remember(conversation.id) { mutableStateOf(latestUserNodeId) }
        LaunchedEffect(conversation.id, latestUserNodeId) {
            val previousUserNodeId = lastSeenUserNodeId
            lastSeenUserNodeId = latestUserNodeId
            if (latestUserNodeId != null && latestUserNodeId != previousUserNodeId) {
                followStreamingBottom = true
                forceBottomAttachPending = true
                sendFollowGraceUntilMs = android.os.SystemClock.uptimeMillis() + 900L
                withFrameNanos { }
                val totalCount = state.layoutInfo.totalItemsCount
                if (totalCount > 0) {
                    isAutoScrolling = true
                    onStreamingAutoScrollingChanged?.invoke(true)
                    try {
                        state.animateScrollToItem(totalCount - 1)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Ignore transient layout race during turn insertion
                    } finally {
                        isAutoScrolling = false
                        onStreamingAutoScrollingChanged?.invoke(false)
                    }
                }
            }
        }

        LaunchedEffect(state) {
            snapshotFlow {
                !state.isScrollInProgress && !isUserInteracting && isChatListAtStreamingBottom(
                    visibleItems = state.layoutInfo.visibleItemsInfo,
                    canScrollForward = state.canScrollForward,
                )
            }.collect { isAtBottom ->
                if (isStreamingFollowActive(loadingState, isLastTurnActiveState) && isAtBottom) {
                    followStreamingBottom = true
                }
            }
        }

        LaunchedEffect(state) {
            snapshotFlow {
                buildChatStreamingFollowSignature(
                    conversation = conversationUpdated,
                    loading = loadingState
                )
            }.collect {
                if (
                    shouldAutoScrollOnStreamingUpdate(
                        loading = loadingState,
                        isLastTurnActive = isLastTurnActiveState,
                        followStreamingBottom = followStreamingBottom,
                        isUserInteracting = isUserInteracting,
                    )
                ) {
                    requestSnapToStreamingBottom()
                }
            }
        }

        // 判断最近是否滚动
        LaunchedEffect(state.isScrollInProgress) {
            if (state.isScrollInProgress) {
                isRecentScroll = true
                delay(1500)
                isRecentScroll = false
            } else {
                delay(1500)
                isRecentScroll = false
            }
        }

        // Group consecutive messages by role into turns.
        // Memoized with a cheap structural signature to prevent O(N) grouping on every
        // recomposition. We deliberately avoid using `conversation.messageNodes` directly as the
        // key because Kotlin List.equals() deep-compares JsonElement fields inside ToolResult
        // (content/arguments), which can be huge JSON trees and causes a visible stutter on
        // first scroll in tool-heavy chats.
        val cachedTurnGroupsHolder = remember(conversation.id) {
            object {
                var groups: List<MessageTurnGroup>? = null
            }
        }
        val nodesIdentityKey = IdentityKey(conversation.messageNodes)
        val turnGroups = remember(nodesIdentityKey) {
            val nextGroups = conversation.messageNodes.groupIntoTurns(cachedTurnGroupsHolder.groups)
            cachedTurnGroupsHolder.groups = nextGroups
            nextGroups
        }

        // Check if we need a phantom loading turn (loading but no assistant response yet)
        val needsPhantomLoadingTurn = loading && (
            turnGroups.isEmpty() || 
            turnGroups.lastOrNull()?.role == me.lucid.ai.core.MessageRole.USER
        )

        val pendingAssistantGroup = remember(conversation.id) {
            MessageTurnGroup(
                nodes = listOf(MessageNode.of(UIMessage.assistant(""))),
                role = me.lucid.ai.core.MessageRole.ASSISTANT
            )
        }
        val displayGroups = if (needsPhantomLoadingTurn) {
            turnGroups + pendingAssistantGroup
        } else {
            turnGroups
        }

        LaunchedEffect(loading, displayGroups.size, state) {
            if (!loading || !forceBottomAttachPending) return@LaunchedEffect

            scrollJob?.cancel()
            scrollJob = null
            hasPendingStreamingSnap = false
            withFrameNanos { }
            snapToStreamingBottom()
            withFrameNanos { }
            snapToStreamingBottom()
            followStreamingBottom = true
            forceBottomAttachPending = false
        }

        val assistant = remember(settings.assistants, conversation.assistantId) {
            settings.getAssistantById(conversation.assistantId)
        }
        val modelById = remember(settings.providers) {
            settings.providers
                .flatMap { it.models }
                .associateBy { it.id }
        }

        val onRegenerateNode = remember(onRegenerate) {
            { node: MessageNode -> onRegenerate(node.currentMessage) }
        }
        val onEditNode = remember(onEdit) {
            { node: MessageNode -> onEdit(node.currentMessage) }
        }
        val onForkNode = remember(onForkMessage) {
            { node: MessageNode -> onForkMessage(node.currentMessage) }
        }
        val onDeleteNode = remember(onDelete) {
            { node: MessageNode -> onDelete(node.currentMessage) }
        }
        val onDeleteSwipeCallback = remember(onDeleteSwipe) {
            if (onDeleteSwipe != null) { msg: UIMessage -> onDeleteSwipe(msg) } else null
        }
        val onUpdateNode = remember(onUpdateMessage) {
            { node: MessageNode -> onUpdateMessage(node) }
        }
        val onEditLorebookEntry = remember(navController) {
            { entry: me.lucid.ai.ui.UsedLorebookEntry ->
                navController.navigate(Screen.SettingLorebookDetail(entry.lorebookId, entry.entryId))
            }
        }
        val onModeClick = remember {
            { _: me.lucid.ai.ui.UsedMode -> }
        }
        val onMemoryClick = remember(navController, conversation.assistantId) {
            { memory: me.lucid.ai.ui.UsedMemory ->
                navController.navigate(
                    Screen.AssistantDetail(
                        id = conversation.assistantId.toString(),
                        startRoute = "memory",
                        initialMemoryTab = memory.memoryType,
                        scrollToMemoryId = memory.memoryId
                    )
                )
            }
        }
        val onStreamingCodeBlockExpanded = remember {
            {
                if (followStreamingBottom && !isUserInteracting) {
                    requestSnapToStreamingBottom()
                }
            }
        }
        
        val truncateTargetNodeId = remember(nodesIdentityKey, conversation.truncateIndex) {
            conversation.messageNodes.getOrNull(conversation.truncateIndex - 1)?.id
        }

        val selectedItemsState = rememberUpdatedState(selectedItems)
        val firstUserTurnIndex = remember(displayGroups) {
            displayGroups.indexOfFirst { it.role == me.lucid.ai.core.MessageRole.USER }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 16.dp) + PaddingValues(bottom = 32.dp) + innerPadding,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .imePadding()
                    .sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "conversation_list"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                    .align(Alignment.TopCenter)
                    .then(
                        if (contentMaxWidth != Dp.Unspecified) {
                            Modifier
                                .widthIn(max = contentMaxWidth)
                                .fillMaxWidth()
                                .fillMaxHeight()
                        } else {
                            Modifier.fillMaxSize()
                        }
                    ),
            ) {
                itemsIndexed(
                    items = displayGroups,
                    key = { index, group ->
                        chatListTurnKey(
                            group = group,
                            index = index,
                            previousGroup = displayGroups.getOrNull(index - 1),
                            isPendingAssistantTurn = needsPhantomLoadingTurn && index == displayGroups.lastIndex,
                        )
                    },
                    contentType = { _, group ->
                        // Distinguish tool-bearing assistant turns (heavy composition subtrees)
                        // from text-only turns so Compose reuses the most appropriate slot.
                        if (group.role == me.lucid.ai.core.MessageRole.USER) {
                            "user"
                        } else if (group.nodes.any { it.role == me.lucid.ai.core.MessageRole.TOOL }) {
                            "assistant_tools"
                        } else {
                            "assistant_text"
                        }
                    },
                ) { index, group ->
                    val isPreexisting = group.firstNode.id.toString() in me.lucid.domchat.ui.motion.LocalPreexistingMessageNodes.current
                    Column(
                        modifier = Modifier
                            .entrance(
                                key = "${conversation.id}:turn:${group.firstNode.id}",
                                motionPolicy = motionPolicy,
                                from = EntranceDirection.UP,
                                delayMs = (displayGroups.lastIndex - index).coerceAtLeast(0) * 70,
                                allow = !isPreexisting && (entranceOpen.value || index >= displayGroups.lastIndex - 1),
                            )
                    ) {
                        // Check if any node in group is selected
                        val isSelected by remember(group.firstNode.id, selecting) {
                            derivedStateOf { selecting && group.nodes.any { selectedItemsState.value.contains(it.id) } }
                        }
                        val onSelectChange = remember(group, onSelectedItemsChange) {
                            { checked: Boolean ->
                                val current = selectedItemsState.value
                                val groupIds = group.nodes.map { it.id }.toSet()
                                if (checked) {
                                    onSelectedItemsChange(current + groupIds)
                                } else {
                                    onSelectedItemsChange(current - groupIds)
                                }
                            }
                        }
                        ListSelectableItem(
                            isSelected = isSelected,
                            onSelectChange = onSelectChange,
                            enabled = selecting,
                        ) {
                            val isLastTurn = index == displayGroups.lastIndex
                            val previousGroup = displayGroups.getOrNull(index - 1)
                            val showRegenerate = remember(group.role, isLastTurn, previousGroup == null) {
                                shouldOfferMessageRegenerate(
                                    role = group.role,
                                    isLastTurn = isLastTurn,
                                    previousGroup = previousGroup,
                                )
                            }
                            val isIntroMessage = remember(group.role, index, firstUserTurnIndex) {
                                group.role == me.lucid.ai.core.MessageRole.ASSISTANT &&
                                    (firstUserTurnIndex < 0 || index < firstUserTurnIndex)
                            }
                            val isIntroLocked = isIntroMessage && firstUserTurnIndex >= 0
                            ChatMessageTurn(
                                group = group,
                                isLastTurn = isLastTurn,
                                onCitationClick = onCitationClick,
                                model = group.lastNode.currentMessage.modelId?.let(modelById::get),
                                assistant = assistant,
                                loading = loading && isLastTurn,
                                conversationActiveChatPresetId = conversation.activeChatPresetId,
                                turnDepth = (displayGroups.lastIndex - index).coerceAtLeast(0),
                                onRegenerate = onRegenerateNode,
                                onEdit = onEditNode,
                                onFork = onForkNode,
                                onDelete = onDeleteNode,
                                onDeleteSwipe = onDeleteSwipeCallback,
                                onUpdate = onUpdateNode,
                                onEditLorebookEntry = onEditLorebookEntry,
                                onModeClick = onModeClick,
                                onMemoryClick = onMemoryClick,
                                showRegenerate = showRegenerate,
                                onExpandedStreamingCodeBlockChanged = if ((loading || isLastTurnActive) && isLastTurn) onStreamingCodeBlockExpanded else null,
                                onStreamingRevealTick = if (isLastTurn) onStreamingTextRevealTick else null,
                                onTurnActiveChanged = if (isLastTurn) {
                                    { active ->
                                        isLastTurnActive = active
                                        onAssistantTurnActiveChanged?.invoke(active)
                                    }
                                } else null,
                                isIntroMessage = isIntroMessage,
                                isIntroLocked = isIntroLocked,
                                onAddCustomGreeting = onAddCustomGreeting,
                                modifier = if (isLastTurn && (loading || isLastTurnActive)) {
                                    Modifier.onSizeChanged {
                                        if (followStreamingBottom && !isUserInteracting) {
                                            requestSnapToStreamingBottom()
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                        }
                        // Show truncate indicator if any node in this group is at the truncate point
                        val hasTruncateNode = truncateTargetNodeId != null && group.nodes.any { it.id == truncateTargetNodeId }
                        if (hasTruncateNode) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .fillMaxWidth()
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f))
                                Text(
                                    text = stringResource(R.string.chat_page_clear_context),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Phantom loading turn now handled as a synthetic assistant group for morphing.

                // 为了能正确滚动到这
                item(ScrollBottomKey) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val captureProgress = LocalScrollCaptureInProgress.current
            val effectiveDisplay = settings.getEffectiveDisplaySetting(
                settings.getAssistantById(conversation.assistantId)
            )

            // 消息快速跳转
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MessageJumper(
                    show = isRecentScroll && !state.isScrollInProgress && effectiveDisplay.showMessageJumper && !captureProgress,
                    onLeft = effectiveDisplay.messageJumperOnLeft,
                    scope = scope,
                    state = state
                )
            }
        }
    }
}

/**
 * 提取包含搜索词的文本片段，确保匹配词在开头可见
 */
private fun extractMatchingSnippet(
    text: String,
    query: String
): String {
    if (query.isBlank()) {
        return text
    }

    val matchIndex = text.indexOf(query, ignoreCase = true)
    if (matchIndex == -1) {
        return text
    }

    // 直接从匹配词开始显示，确保匹配词在最前面
    val snippet = text.substring(matchIndex)

    // 只在前面有内容时添加省略号
    return if (matchIndex > 0) {
        "...$snippet"
    } else {
        snippet
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color
): AnnotatedString {
    if (query.isBlank()) {
        return AnnotatedString(text)
    }

    return buildAnnotatedString {
        var startIndex = 0
        var index = text.indexOf(query, startIndex, ignoreCase = true)

        while (index >= 0) {
            // 添加高亮前的文本
            append(text.substring(startIndex, index))

            // 添加高亮文本
            withStyle(
                style = SpanStyle(
                    background = highlightColor,
                    color = Color.Black
                )
            ) {
                append(text.substring(index, index + query.length))
            }

            startIndex = index + query.length
            index = text.indexOf(query, startIndex, ignoreCase = true)
        }

        // 添加剩余文本
        if (startIndex < text.length) {
            append(text.substring(startIndex))
        }
    }
}

@Composable
private fun SharedTransitionScope.ChatListPreview(
    innerPadding: PaddingValues,
    conversation: Conversation,
    settings: Settings,
    contentMaxWidth: Dp,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onJumpToMessage: (Int) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
) {
    val previewTopPadding = 20.dp
    val appLocale = LocalContext.current.appLocale()
    val previewLayoutDirection = LocalLayoutDirection.current

    // Filter messages
    val filteredMessages = remember(conversation.messageNodes, searchQuery) {
        if (searchQuery.isBlank()) {
            conversation.messageNodes
        } else {
            conversation.messageNodes.filterIndexed { index, node ->
                node.currentMessage.toText().contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .padding(
                start = innerPadding.calculateStartPadding(previewLayoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(previewLayoutDirection),
                bottom = 0.dp
            )
            .padding(top = previewTopPadding)
            .then(
                if (contentMaxWidth != Dp.Unspecified) {
                    Modifier
                        .widthIn(max = contentMaxWidth)
                        .fillMaxWidth()
                        .fillMaxHeight()
                } else {
                    Modifier.fillMaxSize()
                }
            ),
    ) {
        // 搜索框
        // 消息预览
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, top = 64.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "conversation_list"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.12f to Color.Black,
                                    0.88f to Color.Black,
                                    1f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    },
            ) {
                itemsIndexed(
                    items = filteredMessages,
                    key = { index, item -> "preview:${item.id}:$index" },
                ) { _, node ->
                    val message = node.currentMessage
                    val isUser = message.role == me.lucid.ai.core.MessageRole.USER
                    val originalIndex = conversation.messageNodes.indexOf(node)
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .then(
                                if (!isUser) Modifier.padding(end = 24.dp) else Modifier
                            ),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable {
                                        onJumpToMessage(originalIndex)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val highlightColor = MaterialTheme.colorScheme.tertiaryContainer
                                val snippetText = remember(searchQuery, message) {
                                    val fullText = message.toText().trim().ifBlank { "[...]" }
                                    extractMatchingSnippet(
                                        text = fullText,
                                        query = searchQuery
                                    )
                                }
                                val highlightedText = remember(snippetText, searchQuery, highlightColor) {
                                    buildHighlightedText(
                                        text = snippetText,
                                        query = searchQuery,
                                        highlightColor = highlightColor
                                    )
                                }
                                val snippetDirection = remember(snippetText, appLocale) {
                                    resolveSnippetDirection(snippetText, appLocale)
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides snippetDirection.toLayoutDirection()) {
                                    Text(
                                        text = highlightedText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDirection = snippetDirection.toComposeTextDirection()
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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


@Composable
private fun BoxScope.MessageJumper(
    show: Boolean,
    onLeft: Boolean,
    scope: CoroutineScope,
    state: LazyListState
) {
    AnimatedVisibility(
        visible = show,
        modifier = Modifier.align(if (onLeft) Alignment.CenterStart else Alignment.CenterEnd),
        enter = slideInHorizontally(
            initialOffsetX = { if (onLeft) -it * 2 else it * 2 },
        ),
        exit = slideOutHorizontally(
            targetOffsetX = { if (onLeft) -it * 2 else it * 2 },
        )
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val oledBorder = if (me.lucid.domchat.ui.context.LocalDisplaySetting.current.liquidGlassMode == me.lucid.domchat.data.model.LiquidGlassMode.OLED) {
                androidx.compose.foundation.BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle)
            } else null
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem(0)
                    }
                },
                shape = CircleShape,
                tonalElevation = if (oledBorder != null) 0.dp else 4.dp,
                border = oledBorder,
                color = blurredContainerColor(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                ),
                modifier = Modifier.domChatBlurEffect(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                    CircleShape
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem(
                            (state.firstVisibleItemIndex - 1).fastCoerceAtLeast(
                                0
                            )
                        )
                    }
                },
                shape = CircleShape,
                tonalElevation = if (oledBorder != null) 0.dp else 4.dp,
                border = oledBorder,
                color = blurredContainerColor(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                ),
                modifier = Modifier.domChatBlurEffect(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                    CircleShape
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem(state.firstVisibleItemIndex + 1)
                    }
                },
                shape = CircleShape,
                border = oledBorder,
                color = blurredContainerColor(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                ),
                modifier = Modifier.domChatBlurEffect(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                    CircleShape
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem(state.layoutInfo.totalItemsCount - 1)
                    }
                },
                shape = CircleShape,
                border = oledBorder,
                color = blurredContainerColor(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
                ),
                modifier = Modifier.domChatBlurEffect(
                    MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                    CircleShape
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardDoubleArrowDown,
                    contentDescription = stringResource(R.string.chat_page_scroll_to_bottom),
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
        }
    }
}

/**
 * Phantom loading turn shown immediately when user sends a message,
 * before any tokens arrive from the assistant.
 */
@Composable
private fun PhantomLoadingTurn(
    assistant: Assistant?,
    settings: Settings,
    modifier: Modifier = Modifier
) {
    val effectiveDisplay = settings.getEffectiveDisplaySetting(assistant)
    val showIcon = effectiveDisplay.showModelIcon
    val showModelName = effectiveDisplay.showModelName
    val showAssistantBubbles = effectiveDisplay.showAssistantBubbles
    val avatarName = assistant?.name?.ifEmpty { null } ?: "Assistant"
    val avatarValue = assistant?.avatar ?: me.lucid.domchat.data.model.Avatar.Dummy
    val elementSpacing = if (showAssistantBubbles) 4.dp else 3.dp
    
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(elementSpacing)
    ) {
        if (showAssistantBubbles) {
            // Name above pills (only if enabled)
            if (showModelName) {
                Text(
                    text = avatarName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alpha(0f)
                )
            }

            // Avatar + Waiting pill row
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(elementSpacing)
            ) {
                if (showIcon) {
                    me.lucid.domchat.ui.components.ui.UIAvatar(
                        name = avatarName,
                        modifier = Modifier.size(36.dp),
                        value = avatarValue,
                        loading = true,
                    )
                }

                me.lucid.domchat.ui.components.chat.ActivityPillRow(
                    state = me.lucid.domchat.ui.components.chat.ActivityState.Waiting,
                    onClick = { _ -> },
                    connectsToBubbleBelow = false,
                    modifier = Modifier.height(36.dp)
                )
            }
        } else {
            // No assistant bubbles layout
            if (showIcon || showModelName) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showIcon) {
                        me.lucid.domchat.ui.components.ui.UIAvatar(
                            name = avatarName,
                            modifier = Modifier.size(36.dp),
                            value = avatarValue,
                            loading = true,
                        )
                    }
                    if (showModelName) {
                        Text(
                            text = avatarName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.alpha(0f)
                        )
                    }
                }
            }

            me.lucid.domchat.ui.components.chat.ActivityPillRow(
                state = me.lucid.domchat.ui.components.chat.ActivityState.Waiting,
                onClick = { _ -> },
                connectsToBubbleBelow = false,
                modifier = Modifier.height(36.dp)
            )
        }
    }
}
