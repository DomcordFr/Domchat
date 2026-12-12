package me.lucid.domchat.service

import android.Manifest
import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.StringRes
import me.lucid.domchat.data.datastore.getAssistantById
import me.lucid.domchat.utils.LogUtil
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import me.lucid.ai.context.ContextUsageBreakdown
import me.lucid.ai.context.ContextTokenEstimator
import me.lucid.ai.context.smartInputBudget
import me.lucid.domchat.data.ai.contextUsageSourceKey
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.withContext
import me.lucid.ai.core.InputSchema
import me.lucid.ai.core.MessageRole
import me.lucid.ai.core.Tool
import me.lucid.ai.core.ToolApprovalMode
import me.lucid.ai.ui.ToolApprovalState
import me.lucid.ai.provider.Modality
import me.lucid.ai.provider.ModelAbility
import me.lucid.ai.provider.Model
import me.lucid.ai.provider.contextCapacityTokens
import me.lucid.ai.provider.ProviderManager
import me.lucid.ai.provider.TextGenerationParams
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessageAnnotation
import me.lucid.ai.ui.UIMessagePart
import me.lucid.ai.ui.finishReasoning
import me.lucid.ai.ui.isEmptyInputMessage
import me.lucid.ai.ui.mergeCurrentVersionMessages
import me.lucid.ai.ui.toTurnGroups
import me.lucid.ai.ui.truncate
import me.lucid.common.android.Logging
import me.lucid.domchat.AppScope
import me.lucid.domchat.data.ai.TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY
import me.lucid.domchat.data.ai.transformers.OcrTransformer
import me.lucid.domchat.service.assist.AssistScreenHolder
import me.lucid.domchat.utils.runCatchingCancellable
import me.lucid.domchat.CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID
import me.lucid.domchat.R
import me.lucid.common.platform.PlatformHttpClient
import me.lucid.common.platform.PlatformHttpRequest
import me.lucid.domchat.data.ai.TOOL_RESULT_INJECT_USER_IMAGE_PROMPT_KEY
import me.lucid.domchat.data.ai.extractInjectedImagePayloads
import me.lucid.domchat.data.ai.tools.prepareImageForModelInspection
import me.lucid.search.KeylessSearchService
import me.lucid.search.SearchCommonOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import me.lucid.domchat.RouteActivity
import me.lucid.domchat.data.ai.GenerationChunk
import me.lucid.domchat.data.ai.GenerationHandler
import me.lucid.domchat.data.ai.buildSuggestionGenerationParams
import me.lucid.domchat.data.ai.buildSummarizerGenerationParams
import me.lucid.domchat.data.ai.buildTitleGenerationParams
import me.lucid.domchat.data.ai.mcp.McpManager
import me.lucid.domchat.data.ai.prompts.buildSuggestionPromptContent
import me.lucid.domchat.data.ai.prompts.parseSuggestionLines
import me.lucid.domchat.data.ai.shouldUseBuiltInSearch
import me.lucid.domchat.data.ai.tools.ASK_USER_TOOL_NAME
import me.lucid.domchat.data.ai.tools.AskUserAnswerPayload
import me.lucid.domchat.data.ai.tools.LocalTools
import me.lucid.domchat.data.ai.tools.createWorkspaceTools
import me.lucid.domchat.data.ai.tools.normalizeAskUserAnswerPayload
import me.lucid.domchat.data.ai.tools.parseAskUserQuestionnaire
import me.lucid.domchat.data.ai.tools.parseJsonElementWithRecovery
import me.lucid.domchat.data.ai.tools.toJsonElement
import me.lucid.domchat.data.ai.transformers.RegexOutputTransformer
import me.lucid.domchat.data.ai.transformers.TemplateTransformer
import me.lucid.domchat.data.ai.transformers.ThinkTagTransformer
import me.lucid.domchat.data.ai.transformers.WorkspaceReminderTransformer
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.datastore.findModelById
import me.lucid.domchat.data.datastore.findProvider
import me.lucid.domchat.data.datastore.getActivePersona
import me.lucid.domchat.data.datastore.getActiveRegexRules
import me.lucid.domchat.data.datastore.getCurrentAssistant
import me.lucid.domchat.data.datastore.resolveConversationContext
import me.lucid.domchat.data.model.AssistantAffectScope
import me.lucid.domchat.data.model.AssistantSearchMode
import me.lucid.domchat.data.model.getInitialMessageNodes
import me.lucid.domchat.data.model.Conversation
import me.lucid.ai.ui.MessageNode
import me.lucid.ai.ui.currentVersionMessages
import me.lucid.domchat.data.model.replaceRegexes
import me.lucid.domchat.data.model.shouldAutoSummarizeMessages
import me.lucid.ai.ui.toMessageNode
import me.lucid.domchat.data.deletion.ConversationDeletionLedger
import me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS
import me.lucid.domchat.data.repository.ChatAttachmentRepository
import me.lucid.domchat.data.repository.ConversationRepository
import me.lucid.domchat.data.repository.MemoryRepository
import me.lucid.domchat.data.repository.WorkspaceRepository
import me.lucid.domchat.utils.JsonInstantPretty
import me.lucid.domchat.utils.applyPlaceholders
import me.lucid.domchat.utils.appLocale
import me.lucid.domchat.utils.getFileMimeType
import me.lucid.search.SearchService
import me.lucid.workspace.WorkspaceShellStatus
import me.lucid.search.SearchServiceOptions
import java.time.Instant
import java.util.Locale
import kotlin.uuid.Uuid

private const val TAG = "ChatService"
private const val STREAMING_CHECKPOINT_INTERVAL_MS = 5_000L
private const val STREAMING_UI_UPDATE_INTERVAL_MS = 85L
private const val SWIPE_SAVE_DEBOUNCE_MS = 1_500L
private const val SMART_CONTEXT_OVERFLOW_RETRIES = 6

private fun Throwable.isContextWindowOverflow(): Boolean = generateSequence(this) { it.cause }
    .mapNotNull { it.message?.lowercase(Locale.ROOT) }
    .any { message ->
        listOf(
            "context length",
            "context window",
            "maximum context",
            "max context",
            "too many tokens",
            "token limit",
            "prompt is too long",
            "input is too long",
            "input too long",
            "context_length_exceeded",
            "request too large",
            "prompt too large",
            "exceeds the model's context",
            "exceeds model context",
            "reduce the length",
            "reduce your prompt",
            "input tokens exceed",
            "tokens exceed",
        ).any(message::contains)
    }

private data class AssistantRegenerationContext(
    val inputMessages: List<UIMessage>,
    val turnStartNodeIndex: Int,
    val versionTag: String,
    val previousSelectIndex: Int,
)

internal fun formatCharacterChatTitle(displayName: String): String {
    val cleaned = displayName.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isBlank()) return ""
    val words = cleaned.split(" ")
    return when {
        words.size > 3 -> {
            val threeWords = words.take(3).joinToString(" ")
            val prefix = if (threeWords.length > 24) words.take(2).joinToString(" ") else threeWords
            "${prefix.trimEnd(',', '.', ';', ':', '-', '!', '?')}..."
        }
        cleaned.length > 26 -> {
            if (words.size == 3) {
                val twoWords = words.take(2).joinToString(" ")
                if (twoWords.length <= 24) {
                    "${twoWords.trimEnd(',', '.', ';', ':', '-', '!', '?')}..."
                } else {
                    "${cleaned.take(23).trimEnd()}..."
                }
            } else {
                "${cleaned.take(23).trimEnd()}..."
            }
        }
        else -> cleaned
    }
}

internal fun shouldPreserveInMemoryConversation(
    conversation: Conversation?,
    persistenceMode: ChatPersistenceMode,
): Boolean {
    return conversation != null &&
        (
            conversation.messageNodes.isNotEmpty() ||
                conversation.title.isNotBlank() ||
                persistenceMode != ChatPersistenceMode.NORMAL
            )
}

internal fun normalizeConversation(conversation: Conversation): Conversation {
    if (conversation.messageNodes.isEmpty()) return conversation

    // Quick pass to see if any node contains empty OCR placeholders or invalid selectIndex
    var needsSanitization = false
    for (node in conversation.messageNodes) {
        if (node.messages.any { it.isEmptyOcrPlaceholder() } || node.selectIndex !in node.messages.indices) {
            needsSanitization = true
            break
        }
    }

    val sanitizedNodes: List<MessageNode> = if (!needsSanitization) {
        conversation.messageNodes
    } else {
        var hasChanges = false
        val result = ArrayList<MessageNode>(conversation.messageNodes.size)
        for (node in conversation.messageNodes) {
            val hasPlaceholder = node.messages.any { it.isEmptyOcrPlaceholder() }
            if (!hasPlaceholder && node.selectIndex in node.messages.indices) {
                result.add(node)
                continue
            }
            hasChanges = true
            val messages = node.messages.filterNot { message -> message.isEmptyOcrPlaceholder() }
            if (messages.isNotEmpty()) {
                val selectedId = node.messages.getOrNull(node.selectIndex)?.id
                val selectedIndex = selectedId
                    ?.let { id -> messages.indexOfFirst { message -> message.id == id } }
                    ?.takeIf { it >= 0 }
                    ?: node.selectIndex.coerceIn(0, messages.lastIndex)
                result.add(
                    node.copy(
                        messages = messages,
                        selectIndex = selectedIndex,
                    )
                )
            }
        }
        if (!hasChanges) conversation.messageNodes else result
    }

    if (sanitizedNodes.isEmpty()) {
        return if (conversation.messageNodes.isEmpty()) conversation else conversation.copy(messageNodes = emptyList())
    }

    var normalizedNodes: MutableList<MessageNode>? = null
    var index = 0
    while (index < sanitizedNodes.size) {
        if (sanitizedNodes[index].role == MessageRole.USER) {
            index++
            continue
        }

        val turnStart = index
        while (index < sanitizedNodes.size && sanitizedNodes[index].role != MessageRole.USER) {
            index++
        }
        val turnNodes = (normalizedNodes ?: sanitizedNodes).subList(turnStart, index)
        val selectedTag = chooseAssistantTurnVersionTag(turnNodes)
        for (turnIndex in turnStart until index) {
            val currentList = normalizedNodes ?: sanitizedNodes
            val node = currentList[turnIndex]
            val bestIndex = findBestMessageIndex(node, selectedTag)
            if (node.selectIndex != bestIndex) {
                if (normalizedNodes == null) {
                    normalizedNodes = sanitizedNodes.toMutableList()
                }
                normalizedNodes[turnIndex] = node.copy(selectIndex = bestIndex)
            }
        }
    }

    return when {
        normalizedNodes != null -> conversation.copy(messageNodes = normalizedNodes)
        sanitizedNodes !== conversation.messageNodes -> conversation.copy(messageNodes = sanitizedNodes)
        else -> conversation
    }
}

private fun UIMessage.isEmptyOcrPlaceholder(): Boolean {
    return role == MessageRole.ASSISTANT &&
        parts.isEmpty() &&
        annotations.isNotEmpty() &&
        annotations.all { annotation -> annotation is UIMessageAnnotation.OcrActivity }
}

internal fun selectConversationTurnVersion(
    conversation: Conversation,
    nodeId: Uuid,
    selectIndex: Int,
): Conversation {
    val normalizedConversation = normalizeConversation(conversation)
    val nodeIndex = normalizedConversation.messageNodes.indexOfFirst { it.id == nodeId }
    if (nodeIndex == -1) {
        return normalizedConversation
    }

    val node = normalizedConversation.messageNodes[nodeIndex]
    val clampedSelectIndex = selectIndex.coerceIn(0, node.messages.lastIndex)
    if (node.role == MessageRole.USER) {
        val nextTurnStart = nodeIndex + 1
        val nextTurnEnd = normalizedConversation.messageNodes
            .subList(nextTurnStart, normalizedConversation.messageNodes.size)
            .indexOfFirst { it.role == MessageRole.USER }
            .let { if (it == -1) normalizedConversation.messageNodes.size else nextTurnStart + it }
        val updatedNodes = normalizedConversation.messageNodes.mapIndexed { index, current ->
            when {
                index == nodeIndex -> current.copy(selectIndex = clampedSelectIndex)
                index in nextTurnStart until nextTurnEnd &&
                    current.role != MessageRole.USER &&
                    current.messages.size > 1 -> {
                    current.copy(
                        selectIndex = clampedSelectIndex.coerceIn(0, current.messages.lastIndex)
                    )
                }
                else -> current
            }
        }
        return normalizeConversation(
            normalizedConversation.copy(messageNodes = updatedNodes)
        )
    }

    val targetTag = node.messages[clampedSelectIndex].versionTag
    val turnStartIndex = normalizedConversation.messageNodes
        .subList(0, nodeIndex + 1)
        .indexOfLast { it.role == MessageRole.USER } + 1
    val turnEndIndex = normalizedConversation.messageNodes
        .subList(nodeIndex, normalizedConversation.messageNodes.size)
        .indexOfFirst { it.role == MessageRole.USER }
        .let { if (it == -1) normalizedConversation.messageNodes.size else nodeIndex + it }
    val versionDelta = clampedSelectIndex - node.selectIndex

    val updatedNodes = normalizedConversation.messageNodes.mapIndexed { index, current ->
        when {
            index == nodeIndex -> current.copy(selectIndex = clampedSelectIndex)
            index in turnStartIndex until turnEndIndex && current.role != MessageRole.USER -> {
                val matchingIndex = current.messages.indexOfLast { it.versionTag == targetTag }
                val fallbackIndex = if (matchingIndex >= 0) {
                    matchingIndex
                } else {
                    (current.selectIndex + versionDelta).coerceIn(0, current.messages.lastIndex)
                }
                current.copy(selectIndex = fallbackIndex)
            }

            else -> current
        }
    }

    return normalizeConversation(
        normalizedConversation.copy(messageNodes = updatedNodes)
    )
}

internal fun mergeRegeneratedAssistantTurn(
    conversation: Conversation,
    turnStartIndex: Int,
    versionTag: String,
    generatedMessages: List<UIMessage>,
): Conversation {
    if (turnStartIndex !in 0..conversation.messageNodes.size) return conversation

    val nodes = conversation.messageNodes.toMutableList()
    generatedMessages.forEachIndexed { offset, generatedMessage ->
        val taggedMessage = if (generatedMessage.versionTag == versionTag) {
            generatedMessage
        } else {
            generatedMessage.copy(versionTag = versionTag)
        }
        val nodeIndex = turnStartIndex + offset
        val currentTurnEnd = nodes
            .subList(turnStartIndex, nodes.size)
            .indexOfFirst { it.role == MessageRole.USER }
            .let { if (it == -1) nodes.size else turnStartIndex + it }

        if (nodeIndex < currentTurnEnd) {
            val node = nodes[nodeIndex]
            val existingIndex = node.messages.indexOfFirst { it.id == taggedMessage.id }
            val blankPlaceholderIndex = if (existingIndex < 0) {
                node.messages.indexOfLast { it.versionTag == versionTag && it.parts.isEmpty() }
            } else {
                -1
            }
            val updatedMessages = node.messages.toMutableList()
            val selectedIndex = when {
                existingIndex >= 0 -> {
                    updatedMessages[existingIndex] = taggedMessage
                    existingIndex
                }
                blankPlaceholderIndex >= 0 -> {
                    updatedMessages[blankPlaceholderIndex] = taggedMessage
                    blankPlaceholderIndex
                }
                else -> {
                    updatedMessages += taggedMessage
                    updatedMessages.lastIndex
                }
            }
            nodes[nodeIndex] = node.copy(messages = updatedMessages, selectIndex = selectedIndex)
        } else {
            nodes.add(nodeIndex, MessageNode.of(taggedMessage))
        }
    }

    return conversation.copy(messageNodes = nodes)
}

internal suspend fun buildForkConversationSnapshot(
    conversation: Conversation,
    messageId: Uuid,
    copyAttachmentUrl: suspend (String) -> String,
    newConversationId: Uuid = Uuid.random(),
    now: Instant = Instant.now(),
): Conversation? {
    val targetNode = conversation.getMessageNodeByMessageId(messageId) ?: return null
    val targetIndex = conversation.messageNodes.indexOf(targetNode)
    if (targetIndex < 0) {
        return null
    }

    val copiedNodes = conversation.messageNodes
        .subList(0, targetIndex + 1)
        .map { node ->
            node.copy(
                messages = node.messages.map { message ->
                    message.copy(
                        parts = message.parts.map { part ->
                            when (part) {
                                is UIMessagePart.Image -> part.copy(url = copyAttachmentUrl(part.url))
                                is UIMessagePart.Document -> part.copy(url = copyAttachmentUrl(part.url))
                                is UIMessagePart.Video -> part.copy(url = copyAttachmentUrl(part.url))
                                is UIMessagePart.Audio -> part.copy(url = copyAttachmentUrl(part.url))
                                else -> part
                            }
                        }
                    )
                }
            )
        }

    return normalizeConversation(
        conversation.copy(
            id = newConversationId,
            messageNodes = copiedNodes,
            createAt = now,
            updateAt = now,
            isFork = true,
        )
    )
}

private fun repairAssistantTurnSelections(
    nodes: MutableList<MessageNode>,
    turnStart: Int,
    turnEndExclusive: Int,
) {
    if (turnStart !in nodes.indices || turnEndExclusive <= turnStart) return

    val turnNodes = nodes.subList(turnStart, turnEndExclusive)
    val selectedTag = chooseAssistantTurnVersionTag(turnNodes)
    for (index in turnStart until turnEndExclusive) {
        val node = nodes[index]
        val bestIndex = findBestMessageIndex(node, selectedTag)
        if (node.selectIndex != bestIndex) {
            nodes[index] = node.copy(selectIndex = bestIndex)
        }
    }
}

private fun chooseAssistantTurnVersionTag(turnNodes: List<MessageNode>): String? {
    if (turnNodes.isEmpty()) return null
    
    // The first node in the turn acts as the source of truth for the turn's active version.
    // If it has a tag, we enforce that tag across all sibling nodes in this turn.
    // If it has a null tag (e.g. from an older generation or a standard model that didn't output a tag),
    // we must STILL treat 'null' as the source of truth to avoid forcefully switching back to a newer version
    // during fallback scoring.
    val firstNode = turnNodes.first()
    if (firstNode.messages.isEmpty()) {
        return null
    }

    return firstNode.currentMessage.versionTag
}

private fun findBestMessageIndex(node: MessageNode, versionTag: String?): Int {
    val clampedIndex = node.selectIndex.coerceIn(0, node.messages.lastIndex)
    if (node.messages[clampedIndex].versionTag == versionTag) {
        return clampedIndex
    }

    val matchingIndex = node.messages.indexOfLast { it.versionTag == versionTag }
    if (matchingIndex >= 0) {
        return matchingIndex
    }

    if (versionTag == null) {
        val legacyIndex = node.messages.indexOfLast { it.versionTag == null }
        if (legacyIndex >= 0) {
            return legacyIndex
        }
    }

    return clampedIndex
}

internal fun Conversation.hasPendingToolApprovals(): Boolean {
    return currentMessages.any { message ->
        message.getToolCalls().any { it.approvalState is ToolApprovalState.Pending }
    }
}

internal fun UIMessage.hasDurableAssistantProgress(): Boolean {
    if (role != MessageRole.ASSISTANT) return false

    return parts.any { part ->
        when (part) {
            is UIMessagePart.Text -> part.text.isNotBlank()
            is UIMessagePart.Reasoning -> part.reasoning.isNotBlank()
            is UIMessagePart.Thinking -> part.thinking.isNotBlank()
            is UIMessagePart.Image -> part.url.isNotBlank()
            is UIMessagePart.Document -> part.url.isNotBlank()
            is UIMessagePart.Video -> part.url.isNotBlank()
            is UIMessagePart.Audio -> part.url.isNotBlank()
            is UIMessagePart.ToolCall -> part.toolName.isNotBlank() || part.arguments.isNotBlank()
            is UIMessagePart.ToolResult -> true
            else -> false
        }
    }
}

/**
 * Returns true if this assistant message has actual visible response output
 * (text, media, or tool activity) rather than being blank or reasoning-only.
 */
internal fun UIMessage.hasVisibleAssistantOutput(): Boolean {
    if (role != MessageRole.ASSISTANT) return false

    return parts.any { part ->
        when (part) {
            is UIMessagePart.Text -> part.text.isNotBlank()
            is UIMessagePart.Image -> part.url.isNotBlank()
            is UIMessagePart.Document -> part.url.isNotBlank()
            is UIMessagePart.Video -> part.url.isNotBlank()
            is UIMessagePart.Audio -> part.url.isNotBlank()
            is UIMessagePart.ToolCall -> part.toolName.isNotBlank() || part.arguments.isNotBlank()
            is UIMessagePart.ToolResult -> true
            else -> false
        }
    }
}

internal fun shouldPersistStreamingCheckpoint(
    conversation: Conversation,
    nowMs: Long,
    lastPersistMs: Long,
): Boolean {
    if (lastPersistMs > 0L && nowMs - lastPersistMs < STREAMING_CHECKPOINT_INTERVAL_MS) {
        return false
    }
    return conversation.currentMessages.lastOrNull()?.hasDurableAssistantProgress() == true
}

internal fun mergeLiveMessagesIfIncomingIsStale(
    liveConversation: Conversation?,
    incomingConversation: Conversation,
): Conversation {
    if (liveConversation == null) return incomingConversation
    if (liveConversation.id != incomingConversation.id) return incomingConversation
    if (!incomingConversation.updateAt.isBefore(liveConversation.updateAt)) return incomingConversation
    if (
        !incomingConversation.losesDurableAssistantProgressFrom(liveConversation) &&
        !incomingConversation.losesLiveUserMessagesFrom(liveConversation)
    ) {
        return incomingConversation
    }

    return liveConversation.copy(
        assistantId = incomingConversation.assistantId,
        title = incomingConversation.title,
        truncateIndex = incomingConversation.truncateIndex,
        chatSuggestions = incomingConversation.chatSuggestions,
        isPinned = incomingConversation.isPinned,
        enabledModeIds = incomingConversation.enabledModeIds,
        enabledLorebookIds = incomingConversation.enabledLorebookIds,
        updateAt = liveConversation.updateAt,
        isConsolidated = incomingConversation.isConsolidated,
        contextSummary = incomingConversation.contextSummary,
        contextSummaryUpToIndex = incomingConversation.contextSummaryUpToIndex,
        lastPruneTime = incomingConversation.lastPruneTime,
        lastPruneMessageCount = incomingConversation.lastPruneMessageCount,
        lastRefreshTime = incomingConversation.lastRefreshTime,
        isFork = incomingConversation.isFork,
    )
}

private fun Conversation.losesDurableAssistantProgressFrom(liveConversation: Conversation): Boolean {
    val incomingMessagesById = currentMessages.associateBy { it.id }
    return liveConversation.currentMessages.any { liveMessage ->
        liveMessage.role == MessageRole.ASSISTANT &&
            liveMessage.hasDurableAssistantProgress() &&
            incomingMessagesById[liveMessage.id]?.hasAtLeastAssistantProgressOf(liveMessage) != true
    }
}

private fun Conversation.losesLiveUserMessagesFrom(liveConversation: Conversation): Boolean {
    val incomingUserIds = currentMessages
        .asSequence()
        .filter { it.role == MessageRole.USER }
        .map { it.id }
        .toHashSet()
    return liveConversation.currentMessages.any { liveMessage ->
        liveMessage.role == MessageRole.USER && liveMessage.id !in incomingUserIds
    }
}

private fun UIMessage.hasAtLeastAssistantProgressOf(liveMessage: UIMessage): Boolean {
    if (role != liveMessage.role) return false
    if (!hasDurableAssistantProgress()) return false
    return assistantProgressScore() >= liveMessage.assistantProgressScore()
}

private fun UIMessage.assistantProgressScore(): Int {
    return parts.sumOf { part ->
        when (part) {
            is UIMessagePart.Text -> part.text.length
            is UIMessagePart.Reasoning -> part.reasoning.length
            is UIMessagePart.Thinking -> part.thinking.length
            is UIMessagePart.Image -> part.url.length
            is UIMessagePart.Document -> part.url.length + part.fileName.length
            is UIMessagePart.Video -> part.url.length
            is UIMessagePart.Audio -> part.url.length
            is UIMessagePart.ToolCall -> part.toolCallId.length + part.toolName.length + part.arguments.length
            is UIMessagePart.ToolResult -> part.toolCallId.length + part.toolName.length + part.content.toString().length
            else -> 0
        }
    }
}

internal fun dropDanglingAutoToolCallNodes(messageNodes: List<MessageNode>): List<MessageNode> {
    return messageNodes.mapIndexed { index, node ->
        val toolCalls = node.currentMessage.getToolCalls()
        val nextMessage = messageNodes.getOrNull(index + 1)?.currentMessage
        val hasFollowingToolResult = nextMessage?.hasPart<UIMessagePart.ToolResult>() == true
        val shouldDropCurrentMessage = toolCalls.isNotEmpty() &&
            toolCalls.all { toolCall -> toolCall.approvalState is ToolApprovalState.Auto } &&
            !hasFollowingToolResult

        if (!shouldDropCurrentMessage) {
            node
        } else {
            node.copy(
                messages = node.messages.filter { message -> message.id != node.currentMessage.id },
                selectIndex = node.selectIndex - 1,
            )
        }
    }
}

private fun Conversation.findCurrentToolCall(toolCallId: String): UIMessagePart.ToolCall? {
    return currentMessages
        .flatMap { it.getToolCalls() }
        .firstOrNull { it.toolCallId == toolCallId }
}

private fun Conversation.removeTrailingEmptyOcrPlaceholder(): Conversation {
    val lastNode = messageNodes.lastOrNull() ?: return this
    val lastMessage = lastNode.currentMessage
    val isOcrOnlyPlaceholder = lastMessage.role == MessageRole.ASSISTANT &&
        lastMessage.parts.isEmpty() &&
        lastMessage.annotations.isNotEmpty() &&
        lastMessage.annotations.all { annotation ->
            annotation is UIMessageAnnotation.OcrActivity
        }

    if (!isOcrOnlyPlaceholder) {
        return this
    }

    return copy(
        messageNodes = messageNodes.dropLast(1),
        updateAt = Instant.now(),
    )
}

private fun Conversation.updateToolApprovalState(
    toolCallId: String,
    approvalState: ToolApprovalState,
): Conversation {
    val updatedNodes = messageNodes.map { node ->
        val updatedMessages = node.messages.map { message ->
            val updatedParts = message.parts.map { part ->
                if (part is UIMessagePart.ToolCall && part.toolCallId == toolCallId) {
                    part.copy(approvalState = approvalState)
                } else {
                    part
                }
            }
            if (updatedParts == message.parts) {
                message
            } else {
                message.copy(parts = updatedParts)
            }
        }
        if (updatedMessages == node.messages) {
            node
        } else {
            node.copy(messages = updatedMessages)
        }
    }
    return copy(
        messageNodes = updatedNodes,
        updateAt = Instant.now(),
    )
}

class ChatService(
    private val context: Application,
    private val appScope: AppScope,
    private val settingsStore: SettingsStore,
    private val conversationRepo: ConversationRepository,
    private val chatAttachmentRepository: ChatAttachmentRepository,
    private val memoryRepository: MemoryRepository,
    private val generationHandler: GenerationHandler,
    private val templateTransformer: TemplateTransformer,
    private val providerManager: ProviderManager,
    private val localTools: LocalTools,
    private val workspaceRepository: WorkspaceRepository,
    val mcpManager: McpManager,
    private val platformHttpClient: PlatformHttpClient,
) {
    // 存储每个对话的状态
    private val conversationsLock = Any()
    private val conversations = mutableMapOf<Uuid, MutableStateFlow<Conversation>>()

    // 记录哪些conversation有VM引用
    private val conversationReferencesLock = Any()
    private val conversationReferences = mutableMapOf<Uuid, Int>()

    // 记录哪些对话是临时对话（不持久化、不使用记忆）
    private val _conversationPersistenceModes = MutableStateFlow<Map<Uuid, ChatPersistenceMode>>(emptyMap())
    private val conversationPersistenceModes: StateFlow<Map<Uuid, ChatPersistenceMode>> =
        _conversationPersistenceModes.asStateFlow()

    // 存储每个对话的生成任务状态
    private val _generationJobs = MutableStateFlow<Map<Uuid, Job?>>(emptyMap())
    val generationJobs: StateFlow<Map<Uuid, Job?>> = _generationJobs
        .asStateFlow()

    private val conversationDeletionLedger = ConversationDeletionLedger()

    private val _contextUsage = MutableStateFlow<Map<Uuid, ContextUsageBreakdown>>(emptyMap())
    val contextUsage: StateFlow<Map<Uuid, ContextUsageBreakdown>> = _contextUsage.asStateFlow()

    private val _contextManagementActivity =
        MutableStateFlow<Map<Uuid, ContextManagementActivity>>(emptyMap())
    val contextManagementActivity: StateFlow<Map<Uuid, ContextManagementActivity>> =
        _contextManagementActivity.asStateFlow()

    // 错误流
    private val _errorFlow = MutableSharedFlow<Throwable>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val errorFlow: SharedFlow<Throwable> = _errorFlow.asSharedFlow()

    private val _scopedErrorFlow = MutableSharedFlow<Pair<Uuid?, Throwable>>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val scopedErrorFlow: SharedFlow<Pair<Uuid?, Throwable>> = _scopedErrorFlow.asSharedFlow()

    private val pendingErrorsByConversation = ConcurrentHashMap<Uuid, Throwable>()
    private val generationTokenSeq = AtomicLong(0L)
    private val activeGenerationTokens = ConcurrentHashMap<Uuid, Long>()
    private val cancelledGenerationConversations = ConcurrentHashMap.newKeySet<Uuid>()
    private val streamingCheckpointJobs = ConcurrentHashMap<Uuid, Job>()
    private val swipeSaveJobs = ConcurrentHashMap<Uuid, Job>()
    private val initJobs = ConcurrentHashMap<Uuid, Job>()
    private val persistMutexes = ConcurrentHashMap<Uuid, kotlinx.coroutines.sync.Mutex>()

    fun consumePendingError(conversationId: Uuid): Throwable? {
        return pendingErrorsByConversation.remove(conversationId)
    }

    fun wasGenerationCancelled(conversationId: Uuid): Boolean {
        return cancelledGenerationConversations.contains(conversationId)
    }

    private suspend fun emitScopedError(conversationId: Uuid?, error: Throwable) {
        if (conversationId != null && !_isForeground.value) {
            pendingErrorsByConversation[conversationId] = error
        }
        _scopedErrorFlow.emit(conversationId to error)
        _errorFlow.emit(error)
    }

    // 生成完成流
    private val _generationDoneFlow = MutableSharedFlow<Uuid>()
    val generationDoneFlow: SharedFlow<Uuid> = _generationDoneFlow.asSharedFlow()

    // 前台状态管理
    private val _isForeground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> {
                _isForeground.value = true
            }
            Lifecycle.Event.ON_STOP -> {
                _isForeground.value = false
            }
            else -> {}
        }
    }

    init {
        // 添加生命周期观察者
        ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
    }

    fun cleanup() = runCatching {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(lifecycleObserver)
        GenerationForegroundService.stop(context)
        _generationJobs.value.values.forEach { it?.cancel() }
    }

    // 添加引用
    fun hasInMemoryConversation(conversationId: Uuid): Boolean =
        getConversationState(conversationId) != null

    private fun getConversationState(conversationId: Uuid): MutableStateFlow<Conversation>? =
        synchronized(conversationsLock) {
            conversations[conversationId]
        }

    private fun getOrCreateConversationState(
        conversationId: Uuid,
        initialConversation: () -> Conversation,
    ): MutableStateFlow<Conversation> = synchronized(conversationsLock) {
        conversations.getOrPut(conversationId) {
            MutableStateFlow(initialConversation())
        }
    }

    private fun conversationIdsSnapshot(): List<Uuid> = synchronized(conversationsLock) {
        conversations.keys.toList()
    }

    private fun removeConversationState(conversationId: Uuid) = synchronized(conversationsLock) {
        conversations.remove(conversationId)
    }

    private fun conversationReferenceCount(): Int = synchronized(conversationReferencesLock) {
        conversationReferences.size
    }

    private fun hasConversationReference(conversationId: Uuid): Boolean =
        synchronized(conversationReferencesLock) {
            conversationReferences.containsKey(conversationId)
        }

    fun addConversationReference(conversationId: Uuid) {
        val referenceCount = synchronized(conversationReferencesLock) {
            val nextCount = conversationReferences.getOrDefault(conversationId, 0) + 1
            conversationReferences[conversationId] = nextCount
            nextCount
        }
        LogUtil.d(
            TAG,
            "Added reference for $conversationId (current references: $referenceCount)"
        )
        // Opening or starting another chat is a cheap opportunity to catch up eligible prior
        // conversations. WorkManager keeps this non-blocking and deduplicates concurrent scans.
        MemoryConsolidationWorker.enqueueCatchUp(context)
    }

    // 移除引用
    fun removeConversationReference(conversationId: Uuid) {
        val referenceCount = synchronized(conversationReferencesLock) {
            conversationReferences[conversationId]?.let { count ->
                if (count > 1) {
                    val nextCount = count - 1
                    conversationReferences[conversationId] = nextCount
                    nextCount
                } else {
                    conversationReferences.remove(conversationId)
                    0
                }
            } ?: 0
        }
        LogUtil.d(
            TAG,
            "Removed reference for $conversationId (current references: $referenceCount)"
        )
        appScope.launch {
            delay(500)
            if (referenceCount == 0) {
                enqueueAutomaticMemoryConsolidation(conversationId)
            }
            checkAllConversationsReferences()
        }
    }

    // 检查是否有引用
    private fun hasReference(conversationId: Uuid): Boolean {
        return hasConversationReference(conversationId) || _generationJobs.value.containsKey(
            conversationId
        )
    }

    // 检查所有conversation的引用情况（生成结束后调用）
    fun checkAllConversationsReferences() {
        conversationIdsSnapshot().forEach { conversationId ->
            if (!hasReference(conversationId)) {
                cleanupConversation(conversationId)
            }
        }
    }

    // Pre-seed a brand-new conversation's assistant synchronously (e.g. cold start generic assistant)
    fun preseedConversationAssistant(conversationId: Uuid, assistantId: Uuid) {
        val state = getOrCreateConversationState(conversationId) {
            Conversation.ofId(
                id = conversationId,
                assistantId = assistantId,
            )
        }
        val current = state.value
        if (current.messageNodes.isEmpty() && current.assistantId != assistantId) {
            state.value = current.copy(assistantId = assistantId)
        }
    }

    // 获取对话的StateFlow
    fun getConversationFlow(conversationId: Uuid): StateFlow<Conversation> {
        val settings = settingsStore.settingsFlow.value
        return getOrCreateConversationState(conversationId) {
            Conversation.ofId(
                id = conversationId,
                assistantId = settings.getCurrentAssistant().id
            )
        }
    }

    // 获取生成任务状态流
    fun getGenerationJobStateFlow(conversationId: Uuid): Flow<Job?> {
        return generationJobs.map { jobs -> jobs[conversationId] }
    }

    fun getConversationJobs(): Flow<Map<Uuid, Job?>> {
        return generationJobs
    }

    fun getConversationPersistenceModeFlow(conversationId: Uuid): Flow<ChatPersistenceMode> {
        return conversationPersistenceModes.map { modes ->
            modes[conversationId] ?: ChatPersistenceMode.NORMAL
        }
    }

    fun getConversationPersistenceMode(conversationId: Uuid): ChatPersistenceMode {
        return conversationPersistenceModes.value[conversationId] ?: ChatPersistenceMode.NORMAL
    }

    fun ensureConversationPersistenceMode(conversationId: Uuid, mode: ChatPersistenceMode) {
        val currentMode = getConversationPersistenceMode(conversationId)
        if (currentMode == ChatPersistenceMode.NORMAL && mode != ChatPersistenceMode.NORMAL) {
            val inMemory = getConversationState(conversationId)?.value
            if (inMemory != null && inMemory.messageNodes.isNotEmpty()) {
                val isDraft = inMemory.messageNodes.size == 1 &&
                    inMemory.messageNodes.first().messages.all { it.role == MessageRole.ASSISTANT }
                if (!isDraft && mode == ChatPersistenceMode.PERSIST_ON_REPLY) {
                    return
                }
            }
            setConversationPersistenceMode(conversationId, mode)
        } else if (mode == ChatPersistenceMode.NORMAL && currentMode != ChatPersistenceMode.NORMAL) {
            setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)
        }
    }

    private fun setConversationPersistenceMode(conversationId: Uuid, mode: ChatPersistenceMode) {
        _conversationPersistenceModes.update { current ->
            if (mode == ChatPersistenceMode.NORMAL) {
                current - conversationId
            } else {
                current + (conversationId to mode)
            }
        }
    }

    private fun setGenerationJob(conversationId: Uuid, job: Job?) {
        if (job == null) {
            removeGenerationJob(conversationId)
            return
        }
        _generationJobs.update { current ->
            current + (conversationId to job)
        }
    }

    private fun getGenerationJob(conversationId: Uuid): Job? {
        return _generationJobs.value[conversationId]
    }

    private fun removeGenerationJob(conversationId: Uuid) {
        _generationJobs.update { current ->
            current - conversationId
        }
    }

    // 初始化对话
    suspend fun initializeConversation(conversationId: Uuid) {
        val currentJob = currentCoroutineContext()[Job]
        if (currentJob != null) {
            initJobs[conversationId] = currentJob
        }
        try {
            val inMemoryConversation = getConversationState(conversationId)?.value
            val persistenceMode = getConversationPersistenceMode(conversationId)
            if (shouldPreserveInMemoryConversation(
                    conversation = inMemoryConversation,
                    persistenceMode = persistenceMode,
                )
            ) {
                val preservedConversation = inMemoryConversation ?: return
                if (!isGenerating(conversationId) && persistenceMode == ChatPersistenceMode.NORMAL) {
                    val persisted = withContext(Dispatchers.IO) {
                        conversationRepo.getConversationById(conversationId)
                    }
                    val latestInMemory = getConversationState(conversationId)?.value ?: preservedConversation
                    if (
                        persisted != null &&
                        !isGenerating(conversationId) &&
                        (
                            persisted.messageNodes.size > latestInMemory.messageNodes.size ||
                                persisted.updateAt.isAfter(latestInMemory.updateAt)
                            )
                    ) {
                        updateConversation(conversationId, persisted)
                        return
                    }
                }
                updateConversation(conversationId, preservedConversation)
                return
            }

            val conversation = withContext(Dispatchers.IO) {
                conversationRepo.getConversationById(conversationId)
            }
            val latestInMemory = getConversationState(conversationId)?.value
            if (shouldPreserveInMemoryConversation(
                    conversation = latestInMemory,
                    persistenceMode = getConversationPersistenceMode(conversationId),
                )
            ) {
                return
            }
            if (conversation != null) {
                updateConversation(conversationId, conversation)
            } else {
                // 新建对话, 并添加预设消息
                val currentSettings = settingsStore.settingsFlowRaw.first()
                val assistant = currentSettings.getCurrentAssistant()

                var initialNodes = assistant.getInitialMessageNodes()
                if (assistant.cycleIntrosOnNewChat) {
                    val introCount = initialNodes.firstOrNull()?.messages?.size ?: 0
                    if (introCount > 1) {
                        val pastCount = withContext(Dispatchers.IO) {
                            conversationRepo.getConversationCountOfAssistant(assistant.id)
                        }
                        val index = pastCount % introCount
                        initialNodes = initialNodes.map { node ->
                            if (node.role == me.lucid.ai.core.MessageRole.ASSISTANT && node.messages.size > 1) {
                                node.copy(selectIndex = index)
                            } else {
                                node
                            }
                        }
                    }
                }

                val postSettingsInMemory = getConversationState(conversationId)?.value
                if (shouldPreserveInMemoryConversation(
                        conversation = postSettingsInMemory,
                        persistenceMode = getConversationPersistenceMode(conversationId),
                    )
                ) {
                    return
                }

                val newConversation = Conversation.ofId(
                    id = conversationId,
                    assistantId = assistant.id,
                    messages = initialNodes
                )
                setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)
                updateConversation(conversationId, newConversation)
            }
        } finally {
            if (currentJob != null) {
                initJobs.remove(conversationId, currentJob)
            }
        }
    }

    suspend fun createConversation(assistantId: Uuid): Conversation {
        val settings = settingsStore.settingsFlow.value
        val assistant = settings.getAssistantById(assistantId) ?: settings.getCurrentAssistant()
        var initialNodes = assistant.getInitialMessageNodes()
        if (assistant.cycleIntrosOnNewChat) {
            val introCount = initialNodes.firstOrNull()?.messages?.size ?: 0
            if (introCount > 1) {
                val pastCount = withContext(Dispatchers.IO) {
                    conversationRepo.getConversationCountOfAssistant(assistantId)
                }
                val index = pastCount % introCount
                initialNodes = initialNodes.map { node ->
                    if (node.role == me.lucid.ai.core.MessageRole.ASSISTANT && node.messages.size > 1) {
                        node.copy(selectIndex = index)
                    } else {
                        node
                    }
                }
            }
        }
        val conversation = Conversation.ofId(
            id = Uuid.random(),
            assistantId = assistant.id,
            messages = initialNodes,
        ).copy(title = formatCharacterChatTitle(assistant.effectiveDisplayName))
        setConversationPersistenceMode(conversation.id, ChatPersistenceMode.NORMAL)
        updateConversation(conversation.id, conversation)
        return conversation
    }

    suspend fun seedSpontaneousDraftConversation(
        assistantId: Uuid,
        content: String,
        conversationId: Uuid = Uuid.random(),
    ): Conversation {
        val trimmedContent = content.trim()
        require(trimmedContent.isNotBlank()) { "Spontaneous message content cannot be blank" }

        val existingInDb = withContext(Dispatchers.IO) {
            conversationRepo.getConversationById(conversationId)
        }
        if (existingInDb != null) {
            setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)
            updateConversation(conversationId, existingInDb)
            return existingInDb
        }

        val inMemory = getConversationState(conversationId)?.value
        if (inMemory != null && inMemory.messageNodes.isNotEmpty()) {
            return inMemory
        }

        val conversation = Conversation.ofId(
            id = conversationId,
            assistantId = assistantId,
            messages = listOf(MessageNode.of(UIMessage.assistant(trimmedContent))),
        )
        setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)
        saveConversation(conversationId, conversation)
        return conversation
    }

    suspend fun persistSpontaneousAssistantMessage(
        assistantId: Uuid,
        content: String,
        conversationId: Uuid? = null,
    ): Conversation {
        val trimmedContent = content.trim()
        require(trimmedContent.isNotBlank()) { "Spontaneous message content cannot be blank" }

        val existingConversation = conversationId?.let { ensureConversationLoaded(it) }
        val assistantMessage = MessageNode.of(
            message = UIMessage.assistant(trimmedContent),
            forceTurnBreakBefore = existingConversation != null,
        )

        val conversation = if (existingConversation != null) {
            existingConversation.copy(
                messageNodes = existingConversation.messageNodes + assistantMessage,
                updateAt = Instant.now(),
            )
        } else {
            Conversation.ofId(
                id = conversationId ?: Uuid.random(),
                assistantId = assistantId,
                messages = listOf(assistantMessage),
            )
        }

        saveConversation(conversation.id, conversation)
        return conversation
    }

    private suspend fun persistConversationToRepository(
        conversation: Conversation,
        preserveConsolidation: Boolean = false,
        syncAttachments: Boolean = true,
    ): Boolean {
        if (conversationDeletionLedger.isTombstoned(conversation.id)) {
            LogUtil.i(TAG, "persistConversationToRepository: refusing tombstoned ${conversation.id}")
            return false
        }
        val normalizedConversation = normalizeConversation(conversation).stripEphemeralToolImagePayloads()
        if (normalizedConversation.title.isBlank() && normalizedConversation.messageNodes.isEmpty()) return false

        val retryDelaysMs = longArrayOf(40L, 120L, 240L)
        val mutex = persistMutexes.computeIfAbsent(normalizedConversation.id) { kotlinx.coroutines.sync.Mutex() }
        return mutex.withLock {
            val latestToPersist = mergeLiveMessagesIfIncomingIsStale(
                liveConversation = getConversationState(normalizedConversation.id)?.value,
                incomingConversation = normalizedConversation,
            ).stripEphemeralToolImagePayloads()
            repeat(retryDelaysMs.size + 1) { attempt ->
                try {
                    if (conversationDeletionLedger.isTombstoned(latestToPersist.id)) {
                        return@withLock false
                    }
                    withContext(Dispatchers.IO) {
                        if (conversationDeletionLedger.isTombstoned(latestToPersist.id)) {
                            return@withContext
                        }
                        if (!conversationRepo.conversationExists(latestToPersist.id)) {
                            if (conversationDeletionLedger.isTombstoned(latestToPersist.id)) {
                                return@withContext
                            }
                            try {
                                conversationRepo.insertConversation(latestToPersist)
                            } catch (e: SQLiteConstraintException) {
                                conversationRepo.updateConversation(
                                    conversation = latestToPersist,
                                    preserveConsolidation = preserveConsolidation,
                                    syncAttachments = syncAttachments,
                                )
                            }
                        } else {
                            conversationRepo.updateConversation(
                                conversation = latestToPersist,
                                preserveConsolidation = preserveConsolidation,
                                syncAttachments = syncAttachments,
                            )
                        }
                    }
                    if (conversationDeletionLedger.isTombstoned(latestToPersist.id)) {
                        withContext(Dispatchers.IO) {
                            conversationRepo.getConversationById(latestToPersist.id)?.let { existing ->
                                conversationRepo.deleteConversation(existing, deleteFiles = false)
                            }
                        }
                        return@withLock false
                    }
                    return@withLock true
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (attempt == retryDelaysMs.size) {
                        e.printStackTrace()
                        return@withLock false
                    }
                    delay(retryDelaysMs[attempt])
                }
            }
            false
        }
    }

    suspend fun getConversationSnapshot(conversationId: Uuid): Conversation? {
        val currentState = getConversationState(conversationId)?.value
        return currentState ?: withContext(Dispatchers.IO) {
            conversationRepo.getConversationById(conversationId)
        }?.let(::normalizeConversation)
    }

    suspend fun ensureConversationLoaded(conversationId: Uuid): Conversation? {
        val currentState = getConversationState(conversationId)?.value
        if (currentState != null) return currentState

        val persistedConversation = withContext(Dispatchers.IO) {
            conversationRepo.getConversationById(conversationId)
        } ?: return null
        val normalizedConversation = normalizeConversation(persistedConversation)
        updateConversation(conversationId, normalizedConversation)
        return normalizedConversation
    }

    fun stopGeneration(conversationId: Uuid) {
        val job = getGenerationJob(conversationId)
        if (job != null && job.isActive) {
            cancelledGenerationConversations.add(conversationId)
        }
        job?.cancel()
    }

    fun isGenerating(conversationId: Uuid): Boolean {
        return getGenerationJob(conversationId)?.isActive == true
    }

    // 发送消息
    suspend fun editMessage(
        conversationId: Uuid,
        messageId: Uuid,
        parts: List<UIMessagePart>,
    ) {
        if (parts.isEmptyInputMessage()) return

        val currentConversation = ensureConversationLoaded(conversationId) ?: return
        val assistant = settingsStore.settingsFlow.value.getAssistantById(currentConversation.assistantId)
        val targetIndex = currentConversation.messageNodes.indexOfFirst { node ->
            node.messages.any { it.id == messageId }
        }
        if (targetIndex == -1) return
        val targetOriginalMessage = currentConversation.messageNodes[targetIndex].messages.find { it.id == messageId } ?: return
        val affectScope = if (targetOriginalMessage.role == MessageRole.USER) {
            AssistantAffectScope.USER
        } else {
            AssistantAffectScope.ASSISTANT
        }
        val currentSettings = settingsStore.settingsFlow.value
        val activeRegexRules = currentSettings.displaySetting.getActiveRegexRules(currentConversation.activeChatPresetId)
        val activeUserName = currentSettings.displaySetting.getActivePersona().name
        val placementCode = if (targetOriginalMessage.role == MessageRole.USER) {
            me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_USER_INPUT
        } else {
            me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_AI_OUTPUT
        }
        val processedParts = if (assistant != null || activeRegexRules.isNotEmpty()) {
            parts.map { part ->
                when (part) {
                    is UIMessagePart.Text -> {
                        val afterAssistant = part.text.replaceRegexes(
                            assistant = assistant,
                            scope = affectScope,
                            visual = false,
                            userNickname = activeUserName,
                        )
                        val afterGlobal = me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                            text = afterAssistant,
                            rules = activeRegexRules,
                            targetPlacement = placementCode,
                            stage = me.lucid.domchat.utils.RegexApplyStage.PERSIST,
                            charName = assistant?.effectiveChatName.orEmpty(),
                            userName = activeUserName,
                            isEdit = true,
                        )
                        part.copy(text = afterGlobal)
                    }

                    else -> part
                }
            }
        } else {
            parts
        }

        val newTag = kotlin.uuid.Uuid.random().toString()
        val isAssistantTurnEdit = targetOriginalMessage.role != MessageRole.USER
        val turnStart = if (isAssistantTurnEdit) {
            currentConversation.messageNodes
                .subList(0, targetIndex + 1)
                .indexOfLast { it.role == MessageRole.USER } + 1
        } else {
            targetIndex
        }
        val turnEnd = if (isAssistantTurnEdit) {
            currentConversation.messageNodes
                .subList(targetIndex, currentConversation.messageNodes.size)
                .indexOfFirst { it.role == MessageRole.USER }
                .let { if (it == -1) currentConversation.messageNodes.size else targetIndex + it }
        } else {
            targetIndex + 1
        }

        val updatedConversation = currentConversation.copy(
            messageNodes = currentConversation.messageNodes.mapIndexed { index, node ->
                when {
                    index == targetIndex -> {
                        if (node.messages.size <= 1) {
                            node.copy(
                                messages = listOf(
                                    targetOriginalMessage.copy(
                                        parts = processedParts,
                                        versionTag = targetOriginalMessage.versionTag ?: newTag,
                                    )
                                ),
                                selectIndex = 0,
                            )
                        } else {
                            node.copy(
                                messages = node.messages + UIMessage(
                                    role = targetOriginalMessage.role,
                                    parts = processedParts,
                                    modelId = targetOriginalMessage.modelId,
                                    versionTag = newTag,
                                ),
                                selectIndex = node.messages.size,
                            )
                        }
                    }
                    isAssistantTurnEdit && index in turnStart until turnEnd && node.role != MessageRole.USER -> {
                        val activeSibling = node.currentMessage
                        if (activeSibling.versionTag == targetOriginalMessage.versionTag || targetOriginalMessage.versionTag == null) {
                            val clonedSibling = activeSibling.copy(
                                id = Uuid.random(),
                                versionTag = newTag,
                            )
                            node.copy(
                                messages = node.messages + clonedSibling,
                                selectIndex = node.messages.size,
                            )
                        } else {
                            node
                        }
                    }
                    else -> node
                }
            },
            updateAt = Instant.now(),
        )

        saveConversation(conversationId, updatedConversation)
    }

    suspend fun forkConversationAtMessage(
        conversationId: Uuid,
        messageId: Uuid,
    ): Conversation? {
        val currentConversation = ensureConversationLoaded(conversationId) ?: return null
        val forkConversation = withContext(Dispatchers.IO) {
            buildForkConversationSnapshot(
                conversation = currentConversation,
                messageId = messageId,
                copyAttachmentUrl = ::copyAttachmentUrl,
            )
        } ?: return null
        saveConversation(forkConversation.id, forkConversation)
        return forkConversation
    }

    suspend fun deleteMessage(
        conversationId: Uuid,
        messageId: Uuid,
    ) {
        val currentConversation = ensureConversationLoaded(conversationId) ?: return
        val message = currentConversation.messageNodes
            .flatMap { it.messages }
            .firstOrNull { it.id == messageId }
            ?: return

        val updatedConversation = if (message.role == MessageRole.USER) {
            // User message: delete this message and ALL messages after it
            val node = currentConversation.getMessageNodeByMessageId(messageId) ?: return
            val nodeIndex = currentConversation.messageNodes.indexOf(node)
            if (nodeIndex == -1) return

            if (node.messages.size > 1) {
                // Multi-version node: remove just this version and truncate everything after
                val remainingMessages = node.messages.filter { it.id != messageId }
                val updatedNode = node.copy(
                    messages = remainingMessages,
                    selectIndex = if (node.selectIndex >= remainingMessages.size) {
                        remainingMessages.lastIndex
                    } else {
                        node.selectIndex
                    }
                )
                currentConversation.copy(
                    messageNodes = currentConversation.messageNodes.subList(0, nodeIndex) +
                        listOf(updatedNode)
                )
            } else {
                // Single-version node: truncate everything from this node onward
                currentConversation.copy(
                    messageNodes = currentConversation.messageNodes.subList(0, nodeIndex)
                )
            }
        } else {
            // Assistant/Tool message: existing behavior
            val relatedMessages = collectRelatedMessages(currentConversation, message)
            var result = deleteMessageInternal(currentConversation, message)
            relatedMessages.forEach { related ->
                result = deleteMessageInternal(result, related)
            }
            result
        }

        val finalUpdatedConversation = updatedConversation.copy(updateAt = Instant.now())
        saveConversation(
            conversationId = conversationId,
            conversation = finalUpdatedConversation,
        )
        if (finalUpdatedConversation.title.isBlank() &&
            finalUpdatedConversation.messageNodes.isEmpty() &&
            getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL
        ) {
            withContext(Dispatchers.IO) {
                if (conversationRepo.conversationExists(conversationId)) {
                    conversationRepo.updateConversation(
                        conversation = normalizeConversation(finalUpdatedConversation),
                        syncAttachments = false,
                    )
                }
            }
        }
    }

    suspend fun selectMessageNode(
        conversationId: Uuid,
        nodeId: Uuid,
        selectIndex: Int,
    ) {
        val currentConversation = ensureConversationLoaded(conversationId) ?: return
        val updatedConversation = selectConversationTurnVersion(
            conversation = currentConversation,
            nodeId = nodeId,
            selectIndex = selectIndex,
        ).copy(
            updateAt = Instant.now(),
        )
        updateConversation(conversationId, updatedConversation)
        if (getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL) {
            swipeSaveJobs.remove(conversationId)?.cancel()
            swipeSaveJobs[conversationId] = appScope.launch(Dispatchers.IO) {
                delay(SWIPE_SAVE_DEBOUNCE_MS)
                val latest = getConversationState(conversationId)?.value ?: updatedConversation
                persistConversationToRepository(
                    conversation = latest,
                    syncAttachments = false,
                )
            }
        }
    }

    suspend fun handleToolApproval(
        conversationId: Uuid,
        toolCallId: String,
        approved: Boolean,
        reason: String,
        answer: String?,
    ) {
        val genToken = generationTokenSeq.incrementAndGet()
        val previousReady = CompletableDeferred<Job?>()
        val job = appScope.launch(start = CoroutineStart.LAZY) {
            val previous = previousReady.await()
            if (previous != null && previous !== currentCoroutineContext()[Job]) {
                previous.cancelAndJoin()
            }
            activeGenerationTokens[conversationId] = genToken
            cancelledGenerationConversations.remove(conversationId)
            try {
                val currentConversation = ensureConversationLoaded(conversationId)
                    ?: error("Conversation not found")
                val pendingToolCall = currentConversation.findCurrentToolCall(toolCallId)
                    ?: error("Tool call $toolCallId not found")
                if (pendingToolCall.approvalState !is ToolApprovalState.Pending) {
                    Log.w(TAG, "Ignoring tool approval for non-pending call: $toolCallId")
                    return@launch
                }

                val settings = settingsStore.settingsFlow.first()
                val assistant = settings.assistants.find { it.id == currentConversation.assistantId }
                    ?: settings.getCurrentAssistant()
                val modelId = assistant.chatModelId ?: settings.chatModelId
                val model = settings.findModelById(modelId)
                    ?: error("Conversation model not found")
                val tools = buildConversationTools(
                    settings = settings,
                    assistant = assistant,
                    conversation = currentConversation,
                    model = model,
                )

                val resolution = createToolApprovalResolution(
                    toolCall = pendingToolCall,
                    approved = approved,
                    reason = reason,
                    answer = answer,
                    tools = tools,
                )

                val sanitizedResults = extractInjectedImagePayloads(
                    listOf(resolution.toolResult),
                    supportsVision = model.inputModalities.contains(Modality.IMAGE),
                )
                val baseToolMessage = UIMessage(
                    role = MessageRole.TOOL,
                    parts = sanitizedResults,
                )

                val updatedConversation = currentConversation
                    .updateToolApprovalState(
                        toolCallId = toolCallId,
                        approvalState = resolution.approvalState,
                    )
                    .let { conversationWithApproval ->
                        val existing = conversationWithApproval.currentMessages
                        val lastMsg = existing.lastOrNull()
                        val newMessages = if (lastMsg?.role == MessageRole.TOOL) {
                            existing.dropLast(1) + lastMsg.copy(parts = lastMsg.parts + sanitizedResults)
                        } else {
                            existing + baseToolMessage
                        }
                        conversationWithApproval.updateCurrentMessages(newMessages)
                    }

                saveConversation(conversationId, updatedConversation)
                handleMessageComplete(
                    conversationId = conversationId,
                    suppressCompletionNotification = true,
                    generationToken = genToken,
                )

                emitGenerationDone(conversationId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                emitScopedError(conversationId, e)
            }
        }

        val wasEmpty = _generationJobs.value.isEmpty()
        val previous = _generationJobs.getAndUpdate { it + (conversationId to job) }[conversationId]
        previous?.cancel()
        previousReady.complete(previous)
        job.invokeOnCompletion {
            _generationJobs.update { current ->
                if (current[conversationId] === job) current - conversationId else current
            }
            if (_generationJobs.value.isEmpty()) {
                GenerationForegroundService.stop(context)
            }
            appScope.launch {
                delay(500)
                checkAllConversationsReferences()
            }
        }
        job.start()
        ensureGenerationForegroundServiceStarted(wasEmpty)
    }

    fun sendMessage(
        conversationId: Uuid,
        content: List<UIMessagePart>,
        answer: Boolean = true,
        persistenceMode: ChatPersistenceMode = ChatPersistenceMode.NORMAL,
        suppressCompletionNotification: Boolean = false,
    ) {
        // 标记为临时对话
        val currentMode = getConversationPersistenceMode(conversationId)
        val effectiveMode = if (persistenceMode == ChatPersistenceMode.NORMAL) {
            currentMode
        } else {
            persistenceMode
        }
        setConversationPersistenceMode(conversationId, effectiveMode)

        val genToken = generationTokenSeq.incrementAndGet()
        val previousReady = CompletableDeferred<Job?>()
        val job = appScope.launch(start = CoroutineStart.LAZY) {
            val previous = previousReady.await()
            if (previous != null && previous !== currentCoroutineContext()[Job]) {
                previous.cancelAndJoin()
            }
            activeGenerationTokens[conversationId] = genToken
            cancelledGenerationConversations.remove(conversationId)
            try {
                initJobs[conversationId]?.join()
                if (!hasInMemoryConversation(conversationId)) {
                    initializeConversation(conversationId)
                }
                var effectiveContent = content
                val currentConversation = getConversationFlow(conversationId).value
                val settings = settingsStore.settingsFlow.first()
                val conversationContext = settings.resolveConversationContext(currentConversation)
                val resolvedTitle = currentConversation.title.ifBlank {
                    formatCharacterChatTitle(
                        conversationContext.assistant?.effectiveDisplayName
                            ?: settings.getCurrentAssistant().effectiveDisplayName
                    )
                }
                val newUserNode = UIMessage(
                    role = MessageRole.USER,
                    parts = effectiveContent,
                ).toMessageNode()
                // Show the user's message immediately before any workspace file IO or DB persistence
                val newConversation = currentConversation.copy(
                    title = resolvedTitle,
                    messageNodes = currentConversation.messageNodes + newUserNode,
                    updateAt = Instant.now(),
                )
                updateConversation(conversationId, newConversation)
                val workspaceId = conversationContext.assistant?.workspaceId?.toString()

                val hasLocalFileUploads = effectiveContent.any { part ->
                    val url = when (part) {
                        is UIMessagePart.Image -> part.url
                        is UIMessagePart.Video -> part.url
                        is UIMessagePart.Audio -> part.url
                        is UIMessagePart.Document -> part.url
                        else -> null
                    }
                    url != null && url.startsWith("file://")
                }
                if (workspaceId != null && hasLocalFileUploads) {
                    withContext(Dispatchers.IO) {
                        effectiveContent.forEach { part ->
                            val url = when(part) {
                                is UIMessagePart.Image -> part.url
                                is UIMessagePart.Video -> part.url
                                is UIMessagePart.Audio -> part.url
                                is UIMessagePart.Document -> part.url
                                else -> null
                            }
                            val fileName = when(part) {
                                is UIMessagePart.Document -> part.fileName ?: url?.substringAfterLast("/")?.substringBefore("?")
                                else -> url?.substringAfterLast("/")?.substringBefore("?")
                            }
                            if (url != null && url.startsWith("file://")) {
                                try {
                                    val uri = java.net.URI(url)
                                    val file = java.io.File(uri)
                                    if (file.exists()) {
                                        file.inputStream().use { stream ->
                                            workspaceRepository.importFile(
                                                id = workspaceId,
                                                area = me.lucid.workspace.WorkspaceStorageArea.FILES,
                                                destinationPath = getWorkspaceCwd(
                                                    assistantName = conversationContext.assistant.name,
                                                    chatTitle = newConversation.title,
                                                    chatId = newConversation.id.toString()
                                                ).removePrefix("/workspace/").removePrefix("/workspace") + "/uploads",
                                                fileName = fileName ?: file.name,
                                                inputStream = stream
                                            )
                                        }
                                    }
                                } catch (e: Exception) {
                                    if (e is CancellationException) throw e
                                    e.printStackTrace()
                                }
                            }
                        }
                    }
                }

                // Persist user message to database
                if (effectiveMode == ChatPersistenceMode.PERSIST_ON_REPLY) {
                    updateConversation(conversationId, newConversation)
                    persistConversationToRepository(newConversation)
                    setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)
                } else {
                    saveConversation(conversationId, newConversation)
                }

                // Record daily activity for the heatmap (persists even if chat is deleted)
                withContext(Dispatchers.IO) {
                    conversationRepo.recordDailyActivity()
                }

                // 开始补全
                if(answer){
                    handleMessageComplete(
                        conversationId = conversationId,
                        suppressCompletionNotification = suppressCompletionNotification,
                        generationToken = genToken,
                    )
                }

                emitGenerationDone(conversationId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                emitScopedError(conversationId, e)
            }
        }
        val wasEmpty = _generationJobs.value.isEmpty()
        val previous = _generationJobs.getAndUpdate { it + (conversationId to job) }[conversationId]
        previous?.cancel()
        previousReady.complete(previous)
        job.invokeOnCompletion {
            _generationJobs.update { current ->
                if (current[conversationId] === job) current - conversationId else current
            }
            if (_generationJobs.value.isEmpty()) {
                GenerationForegroundService.stop(context)
            }
            // 取消生成任务后，检查是否有其他任务在进行
            appScope.launch {
                delay(500)
                checkAllConversationsReferences()
            }
        }
        job.start()
        ensureGenerationForegroundServiceStarted(wasEmpty)
    }

    // Regenerate message - TURN-BASED for assistant messages
    // When regenerating an assistant message, we regenerate the entire turn
    // by finding the last user message and regenerating from there
    //
    fun regenerateAtMessage(
        conversationId: Uuid,
        message: UIMessage,
        regenerateAssistantMsg: Boolean = true,
        suppressCompletionNotification: Boolean = false,
    ) {
        val genToken = generationTokenSeq.incrementAndGet()
        val previousReady = CompletableDeferred<Job?>()
        val job = appScope.launch(start = CoroutineStart.LAZY) {
            val previous = previousReady.await()
            if (previous != null && previous !== currentCoroutineContext()[Job]) {
                previous.cancelAndJoin()
            }
            activeGenerationTokens[conversationId] = genToken
            cancelledGenerationConversations.remove(conversationId)
            try {
                val conversation = getConversationFlow(conversationId).value

                val lastUserIndex = if (message.role == MessageRole.USER) {
                    val userNode = conversation.getMessageNodeByMessage(message)
                    conversation.messageNodes.indexOf(userNode)
                } else {
                    val clickedNode = conversation.getMessageNodeByMessage(message)
                    val clickedIndex = conversation.messageNodes.indexOf(clickedNode).let { idx ->
                        if (idx >= 0) idx else conversation.messageNodes.indexOfLast { it.role != MessageRole.USER }
                    }
                    if (clickedIndex >= 0) {
                        conversation.messageNodes
                            .subList(0, clickedIndex + 1)
                            .indexOfLast { it.role == MessageRole.USER }
                    } else {
                        conversation.messageNodes.indexOfLast { it.role == MessageRole.USER }
                    }
                }

                if (lastUserIndex >= 0) {
                    val firstAssistantIndex = lastUserIndex + 1
                    val versionTag = kotlin.uuid.Uuid.random().toString()
                    val oldFirstAssistant = conversation.messageNodes.getOrNull(firstAssistantIndex)

                    if (oldFirstAssistant != null && oldFirstAssistant.role != MessageRole.USER) {
                        val blankMessage = UIMessage(
                            role = MessageRole.ASSISTANT,
                            parts = emptyList(),
                            versionTag = versionTag,
                        )
                        val previousSelectedMsgId = oldFirstAssistant.messages
                            .getOrNull(oldFirstAssistant.selectIndex)
                            ?.id
                        val cleanedExisting = oldFirstAssistant.messages.filter { it.parts.isNotEmpty() }
                        val resolvedPreviousSelectIndex = previousSelectedMsgId?.let { id ->
                            cleanedExisting.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                        } ?: oldFirstAssistant.selectIndex.coerceIn(0, cleanedExisting.lastIndex.coerceAtLeast(0))
                        val newMessages = cleanedExisting + blankMessage
                        val seededNodes = conversation.messageNodes.toMutableList().apply {
                            this[firstAssistantIndex] = oldFirstAssistant.copy(
                                messages = newMessages,
                                selectIndex = newMessages.lastIndex,
                            )
                        }
                        val inputMessages = conversation.messageNodes
                            .subList(0, lastUserIndex + 1)
                            .currentVersionMessages()
                            .filter { it.parts.isNotEmpty() }
                            .ifEmpty {
                                conversation.messageNodes
                                    .subList(0, lastUserIndex + 1)
                                    .currentVersionMessages()
                            }
                        saveConversation(
                            conversationId = conversationId,
                            conversation = conversation.copy(messageNodes = seededNodes),
                            preserveConsolidation = true,
                        )
                        handleMessageComplete(
                            conversationId = conversationId,
                            preserveConsolidation = true,
                            suppressCompletionNotification = suppressCompletionNotification,
                            assistantRegeneration = AssistantRegenerationContext(
                                inputMessages = inputMessages,
                                turnStartNodeIndex = firstAssistantIndex,
                                versionTag = versionTag,
                                previousSelectIndex = resolvedPreviousSelectIndex,
                            ),
                            generationToken = genToken,
                        )
                    } else {
                        // User message is at the end or no assistant node yet - generate new assistant response
                        handleMessageComplete(
                            conversationId = conversationId,
                            preserveConsolidation = true,
                            suppressCompletionNotification = suppressCompletionNotification,
                            generationToken = genToken,
                        )
                    }
                } else {
                    // Fallback
                    handleMessageComplete(
                        conversationId = conversationId,
                        preserveConsolidation = true,
                        suppressCompletionNotification = suppressCompletionNotification,
                        generationToken = genToken,
                    )
                }

                emitGenerationDone(conversationId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitScopedError(conversationId, e)
            }
        }

        val wasEmpty = _generationJobs.value.isEmpty()
        val previous = _generationJobs.getAndUpdate { it + (conversationId to job) }[conversationId]
        previous?.cancel()
        previousReady.complete(previous)
        job.invokeOnCompletion {
            _generationJobs.update { current ->
                if (current[conversationId] === job) current - conversationId else current
            }
            if (_generationJobs.value.isEmpty()) {
                GenerationForegroundService.stop(context)
            }
            // 取消生成任务后，检查是否有其他任务在进行
            appScope.launch {
                delay(500)
                checkAllConversationsReferences()
            }
        }
        job.start()
        ensureGenerationForegroundServiceStarted(wasEmpty)
    }

    private fun ensureGenerationForegroundServiceStarted(wasEmpty: Boolean) {
        if (_isForeground.value && wasEmpty) {
            GenerationForegroundService.start(context)
        }
    }

    private suspend fun revertCancelledEmptyRegeneration(
        conversationId: Uuid,
        regeneration: AssistantRegenerationContext,
        currentConversation: Conversation,
    ): Boolean {
        val turnStart = currentConversation.messageNodes.indexOfFirst { node ->
            node.messages.any { it.versionTag == regeneration.versionTag }
        }.takeIf { it >= 0 } ?: regeneration.turnStartNodeIndex
        if (turnStart !in currentConversation.messageNodes.indices) return false

        val turnEndIndex = currentConversation.messageNodes
            .subList(turnStart, currentConversation.messageNodes.size)
            .indexOfFirst { it.role == MessageRole.USER }
            .let { offset ->
                if (offset == -1) currentConversation.messageNodes.size
                else turnStart + offset
            }

        val hasTaggedMessages = (turnStart until turnEndIndex).any { nodeIdx ->
            currentConversation.messageNodes[nodeIdx].messages.any { msg ->
                msg.versionTag == regeneration.versionTag
            }
        }
        if (!hasTaggedMessages) return false

        // Keep the branch only if it produced actual visible output (not just blank or reasoning/thinking)
        val hasVisibleOutput = (turnStart until turnEndIndex).any { nodeIdx ->
            currentConversation.messageNodes[nodeIdx].messages.any { msg ->
                msg.versionTag == regeneration.versionTag && msg.hasVisibleAssistantOutput()
            }
        }
        if (hasVisibleOutput) return false

        // No visible output: instantly remove the blank/reasoning-only branch and switch back
        val updatedNodes = currentConversation.messageNodes.mapIndexedNotNull { index, node ->
            if (index in turnStart until turnEndIndex) {
                val filteredMessages = node.messages.filter { it.versionTag != regeneration.versionTag }
                if (filteredMessages.isEmpty()) {
                    null
                } else {
                    val targetSelectIndex = if (index == turnStart) {
                        regeneration.previousSelectIndex.coerceIn(0, filteredMessages.lastIndex)
                    } else {
                        node.selectIndex.coerceIn(0, filteredMessages.lastIndex)
                    }
                    node.copy(
                        messages = filteredMessages,
                        selectIndex = targetSelectIndex,
                    )
                }
            } else {
                node
            }
        }

        val reverted = normalizeConversation(
            currentConversation.copy(
                messageNodes = updatedNodes,
                updateAt = Instant.now(),
            )
        )
        updateConversation(conversationId, reverted)
        if (getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL) {
            withContext(kotlinx.coroutines.NonCancellable) {
                persistConversationToRepository(
                    conversation = reverted,
                    preserveConsolidation = true,
                )
            }
        }
        return true
    }

    /**
     * When a non-regeneration generation (initial send or retry with no prior assistant turn)
     * is stopped before any visible response output arrives (blank or reasoning-only),
     * remove those trailing assistant nodes so the user's message stays last and ready for Retry.
     */
    private suspend fun revertCancelledEmptyAssistantTurn(
        conversationId: Uuid,
        anchorMessageId: Uuid?,
        currentConversation: Conversation,
    ): Boolean {
        val anchorIndex = if (anchorMessageId != null) {
            currentConversation.messageNodes.indexOfLast { node ->
                node.messages.any { it.id == anchorMessageId }
            }
        } else {
            currentConversation.messageNodes.indexOfLast { it.role == MessageRole.USER }
        }
        if (anchorIndex < 0) return false
        val turnStart = anchorIndex + 1
        if (turnStart >= currentConversation.messageNodes.size) return false

        val trailingNodes = currentConversation.messageNodes.subList(turnStart, currentConversation.messageNodes.size)
        if (trailingNodes.any { it.role == MessageRole.USER }) return false

        val hasVisibleOutput = trailingNodes.any { node ->
            node.messages.any { it.hasVisibleAssistantOutput() }
        }
        if (hasVisibleOutput) return false

        val reverted = normalizeConversation(
            currentConversation.copy(
                messageNodes = currentConversation.messageNodes.subList(0, turnStart),
                updateAt = Instant.now(),
            )
        )
        updateConversation(conversationId, reverted)
        if (getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL) {
            withContext(kotlinx.coroutines.NonCancellable) {
                persistConversationToRepository(
                    conversation = reverted,
                    preserveConsolidation = true,
                )
            }
        }
        return true
    }

    private fun mergeStreamingChunkIntoConversation(
        liveConversation: Conversation,
        chunkMessages: List<UIMessage>,
        requestMessagesCount: Int,
        anchorMessageId: Uuid?,
        assistantRegeneration: AssistantRegenerationContext?,
    ): Conversation? {
        if (assistantRegeneration != null) {
            val resolvedTurnStart = liveConversation.messageNodes.indexOfFirst { node ->
                node.messages.any { it.versionTag == assistantRegeneration.versionTag }
            }
            if (resolvedTurnStart < 0) return null
            return mergeRegeneratedAssistantTurn(
                conversation = liveConversation,
                turnStartIndex = resolvedTurnStart,
                versionTag = assistantRegeneration.versionTag,
                generatedMessages = chunkMessages.drop(assistantRegeneration.inputMessages.size),
            )
        }

        if (anchorMessageId != null) {
            val anchorNodeIndex = liveConversation.messageNodes.indexOfFirst { node ->
                node.messages.any { it.id == anchorMessageId }
            }
            if (anchorNodeIndex < 0) return null
            val generatedTail = chunkMessages.drop(requestMessagesCount)
            if (generatedTail.isEmpty()) return liveConversation
            val prefixNodes = liveConversation.messageNodes.subList(0, anchorNodeIndex + 1)
            val existingTail = liveConversation.messageNodes.subList(
                anchorNodeIndex + 1,
                liveConversation.messageNodes.size,
            )
            val mergedTail = existingTail.mergeCurrentVersionMessages(generatedTail)
            return liveConversation.copy(messageNodes = prefixNodes + mergedTail)
        }

        return liveConversation.updateCurrentMessages(chunkMessages)
    }

    // 处理消息补全
    private suspend fun handleMessageComplete(
        conversationId: Uuid,
        messageRange: ClosedRange<Int>? = null,
        preserveConsolidation: Boolean = false,
        suppressCompletionNotification: Boolean = false,
        assistantRegeneration: AssistantRegenerationContext? = null,
        generationToken: Long? = null,
    ) {
        val settings = settingsStore.settingsFlow.first()

        // Track generation start time for tokens/sec calculation
        // Set on first token arrival to exclude TTFT (time to first token) from the calculation
        var firstTokenTime: Long? = null
        var lastStreamingPersistMs = 0L
        var lastStreamingUiUpdateMs = 0L
        var lastStreamingChunkMessages: List<UIMessage>? = null
        var targetDeletedDuringStreaming = false
        var lastAnchorMessageId: Uuid? = null
        var contextOverflowAttempts = 0
        var contextBudgetScale = 1.0

        runCatching {
            var conversation = normalizeConversation(getConversationFlow(conversationId).value)
            val conversationContext = settings.resolveConversationContext(conversation)
            val assistant = conversationContext.assistant
            val rawModel = conversationContext.chatModel ?: return
            val model = me.lucid.domchat.data.ai.ContextBudgetCalculator.applyConfiguredLimit(
                model = rawModel,
                conversation = conversation,
                settings = settings,
            )

            // reset suggestions
            updateConversation(conversationId, conversation.copy(chatSuggestions = emptyList()))
            conversation = getConversationFlow(conversationId).value

            // Check if model supports tools when external tools are configured
            val tools = buildConversationTools(
                settings = settings,
                assistant = assistant,
                conversation = conversation,
                model = model,
            )
            val hasExternalTools = tools.isNotEmpty()
            if (!model.abilities.contains(ModelAbility.TOOL)) {
                if (hasExternalTools) {
                    emitScopedError(conversationId, IllegalStateException(context.getString(R.string.tools_warning)))
                }
            }

            // check invalid messages
            checkInvalidMessages(conversationId)
            conversation = getConversationFlow(conversationId).value

            while (true) {
                conversation = getConversationFlow(conversationId).value
                lastStreamingChunkMessages = null
                targetDeletedDuringStreaming = false
                val requestMessages = (assistantRegeneration?.inputMessages ?: conversation.currentMessages.let {
                    if (messageRange != null) {
                        it.subList(messageRange.start, messageRange.endInclusive + 1)
                    } else {
                        it
                    }
                }).let { msgs ->
                    val nonEmpty = msgs.filter { it.parts.isNotEmpty() }
                    nonEmpty.ifEmpty { msgs }
                }
                val anchorMessageId = requestMessages.lastOrNull()?.id
                lastAnchorMessageId = anchorMessageId
                try {
                    val memoryContextEnabled = assistant.enableMemory &&
                        getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL
                    val memorySnapshot = if (memoryContextEnabled) {
                        memoryRepository.getCombinedMemoriesFlow(conversation.assistantId.toString()).first()
                    } else {
                        emptyList()
                    }
                    val requestMemories = if (!memoryContextEnabled) {
                        emptyList()
                    } else if (assistant.useRagMemoryRetrieval) {
                        val lastUserMessage = conversation.currentMessages
                            .lastOrNull { it.role == MessageRole.USER }
                            ?.toText()
                            .orEmpty()
                        if (settings.enableRagLogging) Log.d("RAG", "Query: $lastUserMessage")
                        if (lastUserMessage.isNotBlank()) {
                            memoryRepository.retrieveRelevantMemories(
                                assistantId = conversation.assistantId.toString(),
                                query = lastUserMessage,
                                limit = if (assistant.ragLimit > 50) 9999 else assistant.ragLimit,
                                similarityThreshold = assistant.ragSimilarityThreshold,
                                includeCore = assistant.ragIncludeCore,
                                includeEpisodes = assistant.ragIncludeEpisodes,
                            ).also { results ->
                                if (settings.enableRagLogging) {
                                    Log.d("RAG", "Retrieved ${results.size} memories")
                                    results.forEach { memory ->
                                        Log.d("RAG", " - [${memory.type}] ${memory.content.take(50)}...")
                                    }
                                }
                            }
                        } else {
                            memorySnapshot.filter { it.type == 0 }.take(50)
                        }
                    } else {
                        memorySnapshot.filter { it.type == 0 }.take(50)
                    }
                    val memoryRevisionCandidates = if (assistant.useRagMemoryRetrieval) {
                        memorySnapshot.filter { memory ->
                            (memory.type == 0 && assistant.ragIncludeCore) ||
                                (memory.type == 1 && assistant.ragIncludeEpisodes)
                        }.take(1_000)
                    } else {
                        memorySnapshot.filter { it.type == 0 }.take(50)
                    }
                    val memoryRevision = memoryRevisionCandidates.map { memory ->
                        listOf(memory.id, memory.content, memory.type, memory.timestamp)
                    }.hashCode()
                    // start generating
                    generationHandler.generateText(
                settings = settings,
                model = model,
                messages = requestMessages,
                assistant = assistant,
                memories = requestMemories,
                inputTransformers = buildList {
                    addAll(defaultChatInputTransformers)
                    val cwd = getWorkspaceCwd(
                        assistantName = assistant?.name ?: "",
                        chatTitle = conversation.title,
                        chatId = conversation.id.toString()
                    )
                    add(WorkspaceReminderTransformer(workspaceRepository, cwd))
                    add(templateTransformer)
                },
                outputTransformers = defaultChatOutputTransformers,
                tools = tools,
                truncateIndex = conversation.truncateIndex,
                enabledModeIds = conversation.enabledModeIds,
                enabledLorebookIds = conversation.enabledLorebookIds,
                enabledPromptPresetIds = conversation.enabledPromptPresetIds,
                activeChatPresetId = conversation.activeChatPresetId,
                activeConversationId = conversation.id,
                contextSummary = conversation.contextSummary,
                contextSummaryUpToIndex = conversation.contextSummaryUpToIndex,
                contextBudgetScale = contextBudgetScale,
                contextUsageSourceKey = if (assistantRegeneration == null && messageRange == null) {
                    contextUsageSourceKey(conversation, assistant, model, settings, memoryRevision)
                } else {
                    null
                },
                onContextUsage = { usage ->
                    _contextUsage.update { it + (conversationId to usage) }
                },
            ).onCompletion { cause ->
                streamingCheckpointJobs.remove(conversationId)?.cancel()
                swipeSaveJobs.remove(conversationId)?.cancel()

                if (conversationDeletionLedger.isTombstoned(conversationId) || targetDeletedDuringStreaming) {
                    LogUtil.i(TAG, "generation onCompletion: skipping persist for tombstoned/deleted target $conversationId")
                    return@onCompletion
                }
                val liveBeforeCompletion = getConversationFlow(conversationId).value
                val mergedLive = lastStreamingChunkMessages?.let { chunkMsgs ->
                    mergeStreamingChunkIntoConversation(
                        liveConversation = liveBeforeCompletion,
                        chunkMessages = chunkMsgs,
                        requestMessagesCount = requestMessages.size,
                        anchorMessageId = anchorMessageId,
                        assistantRegeneration = assistantRegeneration,
                    )
                } ?: liveBeforeCompletion

                if (cause != null) {
                    val reverted = if (assistantRegeneration != null) {
                        revertCancelledEmptyRegeneration(conversationId, assistantRegeneration, mergedLive)
                    } else if (cause is CancellationException) {
                        revertCancelledEmptyAssistantTurn(conversationId, anchorMessageId, mergedLive)
                    } else {
                        false
                    }
                    if (reverted) {
                        return@onCompletion
                    }
                }
                // Calculate generation duration from first token (excludes TTFT)
                val generationDurationMs = firstTokenTime?.let { System.currentTimeMillis() - it }

                val currentConversation = mergedLive
                val regenerationLastNodeIndex = assistantRegeneration?.let { regeneration ->
                    val turnStart = currentConversation.messageNodes.indexOfFirst { node ->
                        node.messages.any { it.versionTag == regeneration.versionTag }
                    }
                    if (turnStart < 0) {
                        null
                    } else {
                        val turnEndIndex = currentConversation.messageNodes
                            .subList(turnStart, currentConversation.messageNodes.size)
                            .indexOfFirst { it.role == MessageRole.USER }
                            .let { offset ->
                                if (offset == -1) currentConversation.messageNodes.size
                                else turnStart + offset
                            }
                        (turnStart until turnEndIndex).lastOrNull { index ->
                            currentConversation.messageNodes[index].messages.any {
                                it.versionTag == regeneration.versionTag
                            }
                        }
                    }
                }
                val updatedConversation = currentConversation.copy(
                    messageNodes = currentConversation.messageNodes.mapIndexed { index, node ->
                        node.copy(messages = node.messages.map { msg ->
                            val finishedMsg = msg.finishReasoning()
                            // Add generation duration to the last assistant message
                            val isCompletionTarget = if (assistantRegeneration == null) {
                                index == currentConversation.messageNodes.lastIndex
                            } else {
                                index == regenerationLastNodeIndex &&
                                    finishedMsg.versionTag == assistantRegeneration.versionTag
                            }
                            if (isCompletionTarget && finishedMsg.role == MessageRole.ASSISTANT && finishedMsg.generationDurationMs == null) {
                                // Debug usage
                                if (finishedMsg.usage == null) {
                                    Log.w(TAG, "Assistant message usage is null in onCompletion")
                                }
                                finishedMsg.copy(generationDurationMs = generationDurationMs)
                            } else {
                                finishedMsg
                            }
                        })
                    },
                    updateAt = Instant.now()
                )
                val cleanedConversation = updatedConversation.removeTrailingEmptyOcrPlaceholder()
                val completionPersisted = withContext(kotlinx.coroutines.NonCancellable) {
                    if (generationToken != null && activeGenerationTokens[conversationId] != generationToken) {
                        return@withContext false
                    }
                    updateConversation(conversationId, cleanedConversation)
                    if (getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL) {
                        persistConversationToRepository(
                            conversation = cleanedConversation,
                            preserveConsolidation = preserveConsolidation,
                        )
                    } else {
                        true
                    }
                }

                // Show notification if app is not in foreground
                if (
                    cause == null &&
                    completionPersisted &&
                    !cleanedConversation.hasPendingToolApprovals() &&
                    cleanedConversation.currentMessages.lastOrNull()?.hasDurableAssistantProgress() == true &&
                    !suppressCompletionNotification &&
                    !isForeground.value &&
                    settings.displaySetting.enableNotificationOnMessageGeneration
                ) {
                    sendGenerationDoneNotification(conversationId)
                }
            }.collect { chunk ->
                when (chunk) {
                    is GenerationChunk.Messages -> {
                        lastStreamingChunkMessages = chunk.messages
                        val nowMs = System.currentTimeMillis()
                        val hasDurableContent = chunk.messages.lastOrNull()?.hasDurableAssistantProgress() == true
                        val isFirstTokenArrival = firstTokenTime == null && hasDurableContent
                        if (isFirstTokenArrival) {
                            firstTokenTime = nowMs
                        }
                        val hasNewToolCall = chunk.messages.lastOrNull()?.getToolCalls()?.isNotEmpty() == true
                        val hasPendingInChunk = chunk.messages.any { msg ->
                            msg.getToolCalls().any { it.approvalState is ToolApprovalState.Pending }
                        }
                        val shouldUpdateUi = isFirstTokenArrival || hasPendingInChunk || hasNewToolCall ||
                            (nowMs - lastStreamingUiUpdateMs >= STREAMING_UI_UPDATE_INTERVAL_MS)
                        val shouldPersistCheckpoint = getConversationPersistenceMode(conversationId) == ChatPersistenceMode.NORMAL &&
                            (lastStreamingPersistMs == 0L || nowMs - lastStreamingPersistMs >= STREAMING_CHECKPOINT_INTERVAL_MS)

                        if (shouldUpdateUi || shouldPersistCheckpoint) {
                            val liveConversation = getConversationFlow(conversationId).value
                            val mergedConversation = mergeStreamingChunkIntoConversation(
                                liveConversation = liveConversation,
                                chunkMessages = chunk.messages,
                                requestMessagesCount = requestMessages.size,
                                anchorMessageId = anchorMessageId,
                                assistantRegeneration = assistantRegeneration,
                            )
                            if (mergedConversation == null) {
                                targetDeletedDuringStreaming = true
                                throw CancellationException("Target message deleted during streaming")
                            }
                            val updatedConversation = mergedConversation.copy(updateAt = Instant.now())

                            if (shouldUpdateUi) {
                                updateConversation(conversationId, updatedConversation)
                                lastStreamingUiUpdateMs = nowMs
                            }

                            if (
                                shouldPersistCheckpoint &&
                                shouldPersistStreamingCheckpoint(
                                    conversation = updatedConversation,
                                    nowMs = nowMs,
                                    lastPersistMs = lastStreamingPersistMs,
                                )
                            ) {
                                lastStreamingPersistMs = nowMs
                                streamingCheckpointJobs.remove(conversationId)?.cancel()
                                streamingCheckpointJobs[conversationId] = appScope.launch(Dispatchers.IO) {
                                    if (generationToken == null || activeGenerationTokens[conversationId] == generationToken) {
                                        persistConversationToRepository(
                                            conversation = updatedConversation,
                                            preserveConsolidation = preserveConsolidation,
                                            syncAttachments = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    if (
                        assistant.smartContextManagement &&
                        model.contextCapacityTokens != null &&
                        contextOverflowAttempts < SMART_CONTEXT_OVERFLOW_RETRIES &&
                        error.isContextWindowOverflow()
                    ) {
                        contextOverflowAttempts++
                        contextBudgetScale = (contextBudgetScale * 0.65).coerceAtLeast(0.08)
                        Log.w(
                            TAG,
                            "Provider rejected context; silently retrying with budget scale " +
                                "$contextBudgetScale ($contextOverflowAttempts/$SMART_CONTEXT_OVERFLOW_RETRIES)",
                        )
                        firstTokenTime = null
                        continue
                    }
                    throw error
                }

                break
            }
        }.onFailure {
            if (it is CancellationException) {
                if (!targetDeletedDuringStreaming) {
                    val snapshot = getConversationFlow(conversationId).value
                    if (assistantRegeneration != null) {
                        revertCancelledEmptyRegeneration(conversationId, assistantRegeneration, snapshot)
                    } else {
                        revertCancelledEmptyAssistantTurn(conversationId, lastAnchorMessageId, snapshot)
                    }
                }
                return@onFailure
            }
            it.printStackTrace()
            emitScopedError(conversationId, it)
            Logging.log(TAG, "handleMessageComplete: $it")
            Logging.log(TAG, it.stackTraceToString())
        }.onSuccess {
            val finalConversation = getConversationFlow(conversationId).value
            saveConversation(
                conversationId = conversationId,
                conversation = finalConversation,
                preserveConsolidation = preserveConsolidation,
            )
            if (finalConversation.hasPendingToolApprovals()) {
                return@onSuccess
            }

            addConversationReference(conversationId) // 添加引用
            appScope.launch {
                coroutineScope {
                    launch {
                        // Fetch fresh conversation from DB to ensure we have the latest state
                        // This matches the manual regeneration pattern which works correctly
                        val freshConversation = withContext(Dispatchers.IO) {
                            conversationRepo.getConversationById(conversationId)
                        }
                        if (freshConversation != null) {
                            generateTitle(conversationId, freshConversation)
                        } else {
                            Log.w(TAG, "generateTitle: conversation not found in DB for $conversationId")
                        }
                    }
                    launch {
                        generateSuggestion(
                            conversationId = conversationId,
                            conversation = finalConversation,
                            preserveConsolidation = preserveConsolidation,
                        )
                    }
                    
                    // Auto-summarization check
                    launch {
                        checkAndAutoSummarize(conversationId, finalConversation, settings)
                    }
                }
            }.invokeOnCompletion {
                removeConversationReference(conversationId) // 移除引用
            }
        }
    }

    // 创建搜索工具
    private data class ToolApprovalResolution(
        val approvalState: ToolApprovalState,
        val toolResult: UIMessagePart.ToolResult,
    )

    private suspend fun buildConversationTools(
        settings: Settings,
        assistant: me.lucid.domchat.data.model.Assistant,
        conversation: Conversation,
        model: Model,
    ): List<Tool> {
        if (!model.abilities.contains(ModelAbility.TOOL)) return emptyList()
        return buildList {
            val useBuiltInSearch = shouldUseBuiltInSearch(model, assistant)

            when (val searchMode = assistant.searchMode) {
                is AssistantSearchMode.Provider -> {
                    if (!useBuiltInSearch) {
                        addAll(createSearchTool(settings, searchMode.index, model = model))
                    }
                }

                is AssistantSearchMode.BuiltIn -> Unit
                is AssistantSearchMode.Off -> Unit
            }

            addAll(
                localTools.getTools(
                    options = assistant.localTools,
                    assistantId = assistant.id,
                    conversationId = conversation.id,
                )
            )

            val workspaceId = assistant.workspaceId?.toString()
            val workspace = workspaceId?.let { workspaceRepository.getById(it) }
            if (
                model.abilities.contains(ModelAbility.TOOL) &&
                workspace != null &&
                workspace.shellStatus == WorkspaceShellStatus.READY.name
            ) {
                addAll(
                    createWorkspaceTools(
                        workspaceId = workspaceId,
                        workspaceRepository = workspaceRepository,
                        model = model,
                    )
                )
            }

            mcpManager.getAvailableTools(assistant).forEach { (serverId, tool) ->
                add(
                    Tool(
                        name = tool.name,
                        description = tool.description ?: "",
                        parameters = { tool.inputSchema },
                        execute = {
                            val contextAwareCharacterLimit = (
                                (model.contextCapacityTokens?.toLong() ?: 16_000L) * 2L
                                ).coerceIn(2_000L, 32_000L).toInt()
                            mcpManager.callTool(serverId, tool.name, it.jsonObject)
                                .truncateLargeJsonText(contextAwareCharacterLimit)
                        },
                    )
                )
            }

            // look_at_screen: available whenever a fresh assist screenshot was captured (i.e.
            // the assistant overlay was just summoned) and screenshot-attach is enabled. Vision
            // models get the image (injected as a follow-up USER message via
            // TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY so it isn't stuffed into a tool result);
            // non-vision models get OCR text.
            if (settings.assistantOverlayConfig.attachScreenshot && AssistScreenHolder.hasFreshScreenshot()) {
                add(createLookAtScreenTool(model))
            }
        }.withUniqueToolNames()
    }


    private suspend fun createToolApprovalResolution(
        toolCall: UIMessagePart.ToolCall,
        approved: Boolean,
        reason: String,
        answer: String?,
        tools: List<Tool>,
    ): ToolApprovalResolution {
        val parsedArguments = parseToolArguments(toolCall.arguments)
        if (!approved) {
            return ToolApprovalResolution(
                approvalState = ToolApprovalState.Denied(reason = reason),
                toolResult = UIMessagePart.ToolResult(
                    toolCallId = toolCall.toolCallId,
                    toolName = toolCall.toolName,
                    content = buildJsonObject {
                        put("denied", true)
                        if (reason.isNotBlank()) {
                            put("reason", reason)
                        }
                    },
                    arguments = parsedArguments,
                    metadata = toolCall.metadata,
                )
            )
        }

        if (toolCall.toolName == ASK_USER_TOOL_NAME) {
            val questionnaire = parseAskUserQuestionnaire(parsedArguments)
                ?: error("Invalid ask_user questionnaire")
            val payload = normalizeAskUserAnswerPayload(
                questionnaire = questionnaire,
                rawAnswer = answer,
            )
            val payloadJson = payload.toJsonElement()
            val payloadText = JsonInstantPretty.encodeToString(JsonElement.serializer(), payloadJson)
            return ToolApprovalResolution(
                approvalState = ToolApprovalState.Answered(answer = payloadText),
                toolResult = UIMessagePart.ToolResult(
                    toolCallId = toolCall.toolCallId,
                    toolName = toolCall.toolName,
                    content = payloadJson,
                    arguments = parsedArguments,
                    metadata = toolCall.metadata,
                )
            )
        }

        val tool = tools.find { it.name == toolCall.toolName }
        val result = runCatchingCancellable {
            checkNotNull(tool) { "Tool ${toolCall.toolName} not found" }
            tool.execute(parsedArguments)
        }.getOrElse { throwable ->
            buildJsonObject {
                put(
                    "error",
                    "[${throwable::class.simpleName ?: "Throwable"}] ${throwable.message.orEmpty()}".trim()
                )
            }
        }

        return ToolApprovalResolution(
            approvalState = ToolApprovalState.Approved,
            toolResult = UIMessagePart.ToolResult(
                toolCallId = toolCall.toolCallId,
                toolName = toolCall.toolName,
                content = result,
                arguments = parsedArguments,
                metadata = toolCall.metadata,
            )
        )
    }

    private fun parseToolArguments(arguments: String): JsonElement {
        return parseJsonElementWithRecovery(arguments, JsonInstantPretty) ?: JsonPrimitive(arguments)
    }

    private fun createSearchTool(settings: Settings, providerIndex: Int? = null, model: Model? = null): Set<Tool> {
        // Use the provided providerIndex (from assistant's searchMode) or fall back to global selection
        val effectiveIndex = providerIndex ?: settings.searchServiceSelected
        return buildSet {
            add(
                Tool(
                    name = "search_web",
                    description = "Search the web for current information (news, weather, sports, facts, and images). Returns titles, URLs, snippets, dates, and optional inline images.",
                    parameters = {
                        val options = settings.searchServices.getOrElse(
                            index = effectiveIndex,
                            defaultValue = { SearchServiceOptions.DEFAULT })
                        val service = SearchService.getService(options)
                        val baseSchema = service.parameters
                        if (baseSchema is InputSchema.Obj) {
                            val currentProps = (baseSchema.properties as? JsonObject)?.toMutableMap() ?: mutableMapOf()
                            if (model?.inputModalities?.contains(Modality.IMAGE) == true) {
                                if (!currentProps.containsKey("include_images")) {
                                    currentProps["include_images"] = buildJsonObject {
                                        put("type", "boolean")
                                        put("description", "Whether to fetch and visually inspect relevant images for the search query.")
                                    }
                                }
                                if (!currentProps.containsKey("topic")) {
                                    currentProps["topic"] = buildJsonObject {
                                        put("type", "string")
                                        put("description", "Optional intent hint: weather, news, sports, images, or general.")
                                    }
                                }
                            }
                            InputSchema.Obj(
                                properties = JsonObject(currentProps),
                                required = baseSchema.required,
                            )
                        } else {
                            baseSchema
                        }
                    },
                    execute = {
                        val options = settings.searchServices.getOrElse(
                            index = effectiveIndex,
                            defaultValue = { SearchServiceOptions.DEFAULT })
                        val service = SearchService.getService(options)
                        val params = it.jsonObject
                        val query = params["query"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val topic = params["topic"]?.jsonPrimitive?.contentOrNull
                        val includeImages = params["include_images"]?.jsonPrimitive?.booleanOrNull ?: false

                        var searchResult = service.search(
                            params = params,
                            commonOptions = settings.searchCommonOptions,
                            serviceOptions = options,
                        ).getOrThrow()

                        if (searchResult.images.isEmpty() && (topic == "images" || includeImages)) {
                            try {
                                val keylessFallback = KeylessSearchService.search(
                                    params = buildJsonObject {
                                        put("query", query)
                                        put("topic", "images")
                                    },
                                    commonOptions = settings.searchCommonOptions.copy(resultSize = 4),
                                    serviceOptions = SearchServiceOptions.KeylessOptions(),
                                ).getOrNull()
                                if (keylessFallback != null && keylessFallback.images.isNotEmpty()) {
                                    searchResult = searchResult.copy(images = keylessFallback.images)
                                }
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                Log.w(TAG, "Keyless image search fallback failed", e)
                            }
                        }

                        val supportsVision = model?.inputModalities?.contains(Modality.IMAGE) == true
                        val injectedImageObjects = mutableListOf<JsonObject>()

                        if (supportsVision && searchResult.images.isNotEmpty()) {
                            val maxImages = minOf(searchResult.images.size, 4, model?.maxImagesInContext ?: 4)
                            val candidateImages = searchResult.images
                                .filter { img ->
                                    val lowerUrl = img.url.lowercase()
                                    !lowerUrl.endsWith(".svg") && !lowerUrl.endsWith(".ico")
                                }
                                .take(maxImages)

                            coroutineScope {
                                val downloadJobs = candidateImages.mapIndexed { index, img ->
                                    async(Dispatchers.IO) {
                                        runCatching {
                                            withTimeoutOrNull(6_000L) {
                                                val response = platformHttpClient.execute(
                                                    PlatformHttpRequest(
                                                        url = img.url,
                                                        method = "GET",
                                                        headers = mapOf(
                                                            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                                                            "Accept" to "image/jpeg,image/png,image/webp;q=0.9",
                                                        ),
                                                    )
                                                )
                                                if (response.statusCode in 200..299 && response.body.isNotEmpty()) {
                                                    val contentType = (response.headers.entries
                                                        .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
                                                        ?.value?.firstOrNull() ?: "").lowercase()
                                                    if (contentType.startsWith("text/") || contentType.contains("image/svg")) {
                                                        null
                                                    } else {
                                                        val prepared = me.lucid.domchat.data.ai.tools.prepareImageForModelInspection(
                                                            path = img.url,
                                                            bytes = response.body,
                                                            minDimension = 48,
                                                        )
                                                        if (prepared != null) {
                                                            Triple(index + 1, img, prepared)
                                                        } else null
                                                    }
                                                } else null
                                            }
                                        }.getOrNull()
                                    }
                                }
                                val downloaded = downloadJobs.awaitAll().filterNotNull()
                                downloaded.forEach { (index, img, prepared) ->
                                    injectedImageObjects.add(
                                        buildJsonObject {
                                            put("data_url", JsonPrimitive(prepared.dataUrl))
                                            put("mime_type", JsonPrimitive(prepared.mimeType))
                                            put("title", JsonPrimitive(img.title))
                                            put("source_url", JsonPrimitive(img.url))
                                            put("markdown_image", JsonPrimitive(img.markdownImage))
                                            put("origin_tool", JsonPrimitive("search_web"))
                                        }
                                    )
                                }
                            }
                        }

                        val results =
                            JsonInstantPretty.encodeToJsonElement(searchResult).jsonObject.let { json ->
                                val map = json.toMutableMap()
                                val items = map["items"]
                                if (items is JsonArray) {
                                    map["items"] = JsonArray(items.mapIndexed { index, item ->
                                        if (item is JsonObject) {
                                            JsonObject(item.toMutableMap().apply {
                                                put("id", JsonPrimitive(Uuid.random().toString().take(6)))
                                                put("index", JsonPrimitive(index + 1))
                                            })
                                        } else {
                                            item
                                        }
                                    })
                                }
                                if (injectedImageObjects.isNotEmpty()) {
                                    map[TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY] = JsonArray(injectedImageObjects)
                                }
                                JsonObject(map)
                            }
                        results
                    }, systemPrompt = { promptModel, messages ->
                        val hasToolCall =
                            messages.any { it.getToolCalls().any { toolCall -> toolCall.toolName == "search_web" } }
                        val prompt = StringBuilder()
                        val visionSupported = promptModel.inputModalities.contains(Modality.IMAGE)
                        prompt.append(
                            """
                    ## tool: search_web

                    ### usage
                    - You can use the search_web tool to search the internet for the latest news, weather, sports, or to confirm some facts.
                    - You can perform multiple search if needed
                    - Generate keywords based on the user's question. For live data, prefer a `topic` of `weather`, `news`, `sports`, or `images` when it is obvious.
                    - Today is {{cur_date}}
                    - Trust structured weather `answer` fields over encyclopedia snippets.
                    - For news, prefer items with recent `publishedAt` dates. Do not treat Wikipedia as live news.
                    - Search results and any retrieved images are private behind-the-scenes data for your eyes only. The user CANNOT see them and did NOT provide or upload them.
                    - When the result includes an `images` array, if the user asks for images or if an image is useful, put 1–4 relevant `markdown_image` values (e.g. `![title](url)`) each on their own line in your reply so they render inline for the user. If you do not explicitly embed `![title](url)`, the user will see nothing.
                    """.trimIndent()
                        )
                        if (visionSupported) {
                            prompt.append("\n- When images are retrieved from a search, they are automatically delivered directly into your context for your private visual inspection so you can verify what they look like before deciding whether to show them. Remember: the user CANNOT see these images and did NOT provide them; you must embed `![title](url)` in your reply if the user should see them.")
                        }
                        if (hasToolCall) {
                            prompt.append(
                                """
                        ### result example
                        ```json
                        {
                            "items": [
                                {
                                    "id": "random id in 6 characters",
                                    "title": "Title",
                                    "url": "https://example.com",
                                    "text": "Some relevant snippets",
                                    "source": "Example",
                                    "publishedAt": "Sun, 20 Sep 2026 10:00:00 GMT"
                                }
                            ],
                            "images": [
                                {
                                    "title": "Photo",
                                    "url": "https://example.com/photo.jpg",
                                    "markdown_image": "![Photo](https://example.com/photo.jpg)"
                                }
                            ]
                        }
                        ```

                        ### citation
                        After using the search tool, when replying to users, you need to add a reference format to the referenced search terms in the content.
                        When citing facts or data from search results, you need to add a citation marker after the sentence: `[citation,domain](id of the search result)`.

                        For example:
                        ```
                        The capital of France is Paris. [citation,example.com](id of the search result)

                        The population of Paris is about 2.1 million. [citation,example.com](id of the search result) [citation,example2.com](id of the search result)
                        ```

                        If no search results are cited, you do not need to add a citation marker.
                        """.trimIndent()
                            )
                        }
                        prompt.toString()
                    }
                )
            )

            val options = settings.searchServices.getOrElse(
                index = effectiveIndex,
                defaultValue = { SearchServiceOptions.DEFAULT })
            val service = SearchService.getService(options)
            if (service.scrapingParameters != null) {
                add(
                    Tool(
                        name = "scrape_web",
                        description = "scrape web for content",
                        parameters = {
                            val options = settings.searchServices.getOrElse(
                                index = effectiveIndex,
                                defaultValue = { SearchServiceOptions.DEFAULT })
                            val service = SearchService.getService(options)
                            service.scrapingParameters
                        },
                        execute = {
                            val options = settings.searchServices.getOrElse(
                                index = effectiveIndex,
                                defaultValue = { SearchServiceOptions.DEFAULT })
                            val service = SearchService.getService(options)
                            val result = service.scrape(
                                params = it.jsonObject,
                                commonOptions = settings.searchCommonOptions,
                                serviceOptions = options,
                            )
                            JsonInstantPretty.encodeToJsonElement(result.getOrThrow()).jsonObject
                        },
                        systemPrompt = { model, messages ->
                            return@Tool """
                            ## tool: scrape_web

                            ### usage
                            - You can use the scrape_web tool to scrape url for detailed content.
                            - You can perform multiple scrape if needed.
                            - For common problems, try not to use this tool unless the user requests it.
                        """.trimIndent()
                        }
                    ))
            }
        }
    }

    // 检查无效消息
    private suspend fun checkInvalidMessages(conversationId: Uuid) {
        val conversation = normalizeConversation(getConversationFlow(conversationId).value)
        val messagesNodes = dropDanglingAutoToolCallNodes(conversation.messageNodes)

        updateConversation(
            conversationId,
            normalizeConversation(conversation.copy(messageNodes = messagesNodes))
        )
    }

    // 设置角色显示名为对话标题（不再调用模型生成）
    suspend fun generateTitle(
        conversationId: Uuid,
        conversation: Conversation,
        force: Boolean = false
    ) {
        val shouldGenerate = when {
            force -> true
            conversation.title.isBlank() -> true
            else -> false
        }
        if (!shouldGenerate) {
            LogUtil.d(TAG, "generateTitle: skipped (title='${conversation.title.take(20)}', force=$force)")
            return
        }

        runCatchingCancellable {
            val settings = settingsStore.settingsFlow.first()
            val assistant = settings.getAssistantById(conversation.assistantId)
                ?: settings.getCurrentAssistant()
            val characterTitle = formatCharacterChatTitle(assistant.effectiveDisplayName)
            if (characterTitle.isBlank()) return

            getConversationSnapshot(conversationId)?.let { latest ->
                if (force || latest.title.isBlank()) {
                    saveConversation(
                        conversationId = conversationId,
                        conversation = latest.copy(title = characterTitle),
                        preserveConsolidation = true,
                    )
                }
            }
        }.onFailure {
            Log.e(TAG, "generateTitle failed: ${it.message}", it)
        }
    }

    // 生成建议
    suspend fun generateSuggestion(
        conversationId: Uuid,
        conversation: Conversation,
        preserveConsolidation: Boolean = false,
    ) {
        runCatchingCancellable {
            val settings = settingsStore.settingsFlow.first()
            val model = settings.findModelById(settings.suggestionModelId) ?: return
            val provider = model.findProvider(settings.providers) ?: return

            updateConversation(
                conversationId,
                getConversationFlow(conversationId).value.copy(chatSuggestions = emptyList())
            )

            val providerHandler = providerManager.getProviderByType(provider)
            val promptContent = buildSuggestionPromptContent(
                messages = conversation.currentMessages,
                truncateIndex = conversation.truncateIndex,
            )
            val result = providerHandler.generateText(
                providerSetting = provider,
                messages = listOf(
                    UIMessage.user(
                        settings.suggestionPrompt.applyPlaceholders(
                            "locale" to context.appLocale().displayName,
                            "content" to promptContent,
                        ),
                    )
                ),
                params = settings.buildSuggestionGenerationParams(model),
            )
            val suggestions = parseSuggestionLines(
                result.choices.firstOrNull()?.message?.toContentText().orEmpty()
            )

            // Apply suggestions to the current live snapshot so a stale DB checkpoint cannot overwrite messages.
            getConversationSnapshot(conversationId)?.let { freshConversation ->
                saveConversation(
                    conversationId = conversationId,
                    conversation = freshConversation.copy(chatSuggestions = suggestions),
                    preserveConsolidation = preserveConsolidation,
                )
            }
        }.onFailure {
            it.printStackTrace()
        }
    }

    // Track recently restored conversations for fade-in animation
    private val _recentlyRestoredIds = kotlinx.coroutines.flow.MutableStateFlow<Set<Uuid>>(emptySet())
    val recentlyRestoredIds: kotlinx.coroutines.flow.StateFlow<Set<Uuid>> = _recentlyRestoredIds

    /**
     * Stops generation and blocks persist/re-insert for [conversationId]. Used by delayed
     * assistant wipe so a streaming checkpoint cannot resurrect chats that were just deleted.
     */
    fun tombstoneConversation(conversationId: Uuid) {
        conversationDeletionLedger.cancelJob(conversationId)?.cancel()
        conversationDeletionLedger.tombstone(conversationId)
        conversationDeletionLedger.expireUndoWindow(conversationId)
        stopGeneration(conversationId)
        cleanupConversation(conversationId)
    }

    fun deleteConversation(conversation: Conversation) {
        // Tombstone + cancel first so onCompletion persist cannot re-insert the row.
        conversationDeletionLedger.cancelJob(conversation.id)?.cancel()
        conversationDeletionLedger.tombstone(conversation.id)
        stopGeneration(conversation.id)

        val liveSnapshot = getConversationState(conversation.id)?.value
        val expireJob = appScope.launch {
            kotlinx.coroutines.delay(DESTRUCTIVE_UNDO_WINDOW_MS)
            val expired = conversationDeletionLedger.expireUndoWindow(conversation.id)
            if (expired != null) {
                withContext(Dispatchers.IO) {
                    if (conversationRepo.getConversationById(expired.id) == null) {
                        conversationRepo.finalizeConversationDeletion(expired.id)
                        purgeSoftDeletedAssistantIfUnused(expired.assistantId)
                    }
                }
            }
        }
        if (liveSnapshot != null && (liveSnapshot.messageNodes.isNotEmpty() || liveSnapshot.title.isNotBlank())) {
            conversationDeletionLedger.remember(conversation.id, liveSnapshot, expireJob)
        }

        appScope.launch {
            val persisted = withContext(Dispatchers.IO) {
                conversationRepo.getConversationById(conversation.id)
            }
            if (!conversationDeletionLedger.isTombstoned(conversation.id)) {
                return@launch
            }
            val snapshot = persisted ?: liveSnapshot
            if (snapshot != null && (snapshot.messageNodes.isNotEmpty() || snapshot.title.isNotBlank())) {
                conversationDeletionLedger.rememberIfTombstoned(conversation.id, snapshot, expireJob)
            }
            if (persisted != null && conversationDeletionLedger.isTombstoned(conversation.id)) {
                withContext(Dispatchers.IO) {
                    conversationRepo.deleteConversation(persisted, deleteFiles = false)
                }
            }
            cleanupConversation(conversation.id)
        }
    }

    private suspend fun purgeSoftDeletedAssistantIfUnused(assistantId: Uuid) {
        val currentSettings = settingsStore.settingsFlow.value
        val target = currentSettings.assistants.find { it.id == assistantId } ?: return
        if (!target.isDeleted) return
        if (conversationRepo.getConversationCountOfAssistant(assistantId) > 0) return

        memoryRepository.deleteMemoriesOfAssistant(assistantId.toString())
        settingsStore.update { settings ->
            settings.copy(
                assistants = settings.assistants.filter { it.id != assistantId }
            )
        }
    }

    fun undoDeleteConversation(conversationId: Uuid): Boolean {
        conversationDeletionLedger.cancelJob(conversationId)?.cancel()
        val conversation = conversationDeletionLedger.takeForUndo(conversationId) ?: return false
        appScope.launch {
            withContext(Dispatchers.IO) {
                val existing = conversationRepo.getConversationById(conversation.id)
                if (existing == null) {
                    conversationRepo.insertConversation(conversation)
                } else {
                    conversationRepo.updateConversation(conversation)
                }
            }

            // Track for fade-in animation
            _recentlyRestoredIds.update { it + conversationId }

            // Remove from tracking after animation completes
            kotlinx.coroutines.delay(1000)
            _recentlyRestoredIds.update { it - conversationId }
        }
        return true
    }


    // 发送生成完成通知
    private fun sendGenerationDoneNotification(conversationId: Uuid) {
        val conversation = getConversationFlow(conversationId).value
        val contentPreview = conversation.currentMessages.lastOrNull()?.toContentText()?.take(50).orEmpty()
        val notification =
            NotificationCompat.Builder(context, CHAT_COMPLETED_NOTIFICATION_CHANNEL_ID)
                .setContentTitle(context.getString(R.string.notification_chat_done_title))
                .setContentText(contentPreview)
                .setSmallIcon(R.drawable.ic_notification)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(getPendingIntent(context, conversationId))

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return
        }
        NotificationManagerCompat.from(context).notify(conversationId.hashCode(), notification.build())
    }

    private fun getPendingIntent(context: Context, conversationId: Uuid): PendingIntent {
        val intent = Intent(context, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("conversationId", conversationId.toString())
        }
        return PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    // 更新对话
    private suspend fun copyAttachmentUrl(url: String): String {
        if (!url.startsWith("file:") && !url.startsWith("content:")) {
            return url
        }

        return chatAttachmentRepository.copyOrReuseUrl(url)
    }

    private fun collectRelatedMessages(
        conversation: Conversation,
        message: UIMessage,
    ): List<UIMessage> {
        val currentMessages = conversation.currentMessages
        val index = currentMessages.indexOfFirst { it.id == message.id }
        if (index == -1) return emptyList()

        val relatedMessages = linkedSetOf<UIMessage>()
        for (i in index - 1 downTo 0) {
            if (currentMessages[i].hasPart<UIMessagePart.ToolCall>() || currentMessages[i].hasPart<UIMessagePart.ToolResult>()) {
                relatedMessages += currentMessages[i]
            } else {
                break
            }
        }
        for (i in index + 1 until currentMessages.size) {
            if (currentMessages[i].hasPart<UIMessagePart.ToolCall>() || currentMessages[i].hasPart<UIMessagePart.ToolResult>()) {
                relatedMessages += currentMessages[i]
            } else {
                break
            }
        }
        return relatedMessages.toList()
    }

    private fun deleteMessageInternal(
        conversation: Conversation,
        message: UIMessage,
    ): Conversation {
        val node = conversation.getMessageNodeByMessageId(message.id) ?: return conversation
        val nodeIndex = conversation.messageNodes.indexOf(node)
        if (nodeIndex == -1) return conversation

        val deleteVersionTag = message.versionTag
        val turnStartIndex = conversation.messageNodes
            .subList(0, nodeIndex + 1)
            .indexOfLast { it.role == MessageRole.USER } + 1
        val turnEndIndex = conversation.messageNodes
            .subList(nodeIndex, conversation.messageNodes.size)
            .indexOfFirst { it.role == MessageRole.USER }
            .let { if (it == -1) conversation.messageNodes.size else nodeIndex + it }

        return if (node.messages.size == 1 && deleteVersionTag == null) {
            conversation.copy(
                messageNodes = conversation.messageNodes.filterIndexed { index, _ -> index != nodeIndex },
                updateAt = Instant.now()
            )
        } else {
            val updatedNodes = conversation.messageNodes.mapIndexedNotNull { index, messageNode ->
                if (index == nodeIndex) {
                    val removedIndex = messageNode.messages.indexOfFirst { it.id == message.id }
                    val remainingMessages = messageNode.messages
                        .filter { it.id != message.id && it.parts.isNotEmpty() }
                    if (remainingMessages.isEmpty()) {
                        null
                    } else {
                        val nextSelectIndex = when {
                            removedIndex > 0 -> (removedIndex - 1).coerceIn(0, remainingMessages.lastIndex)
                            else -> messageNode.selectIndex.coerceIn(0, remainingMessages.lastIndex)
                        }
                        messageNode.copy(
                            messages = remainingMessages,
                            selectIndex = nextSelectIndex
                        )
                    }
                } else {
                    messageNode
                }
            }
            conversation.copy(messageNodes = updatedNodes, updateAt = Instant.now())
        }
    }

    private suspend fun updateConversation(conversationId: Uuid, conversation: Conversation) {
        if (conversation.id != conversationId) return
        if (conversationDeletionLedger.isTombstoned(conversationId)) return
        val normalizedConversation = normalizeConversation(conversation)
        getOrCreateConversationState(conversationId) { normalizedConversation }.value =
            normalizedConversation
    }

    private suspend fun emitGenerationDone(conversationId: Uuid) {
        enqueueAutomaticMemoryConsolidation(conversationId)
        _generationDoneFlow.emit(conversationId)
    }

    private suspend fun enqueueAutomaticMemoryConsolidation(conversationId: Uuid) {
        if (getConversationPersistenceMode(conversationId) != ChatPersistenceMode.NORMAL) return
        val conversation = getConversationState(conversationId)?.value
            ?: conversationRepo.getConversationById(conversationId)
            ?: return
        val assistant = settingsStore.settingsFlow.value.getAssistantById(conversation.assistantId)
            ?: return
        if (!assistant.enableMemory || !assistant.enableMemoryConsolidation) return
        MemoryConsolidationWorker.enqueueForConversation(
            context = context,
            conversation = conversation,
            consolidationDelayMinutes = assistant.consolidationDelayMinutes,
        )
    }

    // 检查文件删除
    private suspend fun checkFilesDelete(newConversation: Conversation, oldConversation: Conversation) {
        // Attachment lifecycle is synchronized through ChatAttachmentRepository.
    }

    // Context Refresh result
    data class ContextRefreshResult(
        val success: Boolean,
        val summary: String = "",
        val messagesSummarized: Int = 0,
        val tokensSaved: Int = 0,
        @param:StringRes val errorResId: Int? = null,
        val errorArgs: List<Any> = emptyList()
    )

    private fun contextRefreshError(
        @StringRes errorResId: Int,
        vararg errorArgs: Any
    ): ContextRefreshResult = ContextRefreshResult(
        success = false,
        errorResId = errorResId,
        errorArgs = errorArgs.toList(),
    )

    // Check if auto-summarization threshold is reached and trigger if needed
    private suspend fun checkAndAutoSummarize(
        conversationId: Uuid,
        conversation: Conversation,
        settings: Settings
    ) {
        try {
            val assistant = settings.resolveConversationContext(conversation).assistant
            val messages = conversation.currentMessages
            val lastSummaryIndex = conversation.contextSummaryUpToIndex
            val hasPreviousSummary = !conversation.contextSummary.isNullOrBlank() && lastSummaryIndex >= 0
            
            val messagesToKeep = 4 // Keep last 2 user+assistant exchanges
            val messagesToSummarizeCount = if (hasPreviousSummary && lastSummaryIndex < messages.size) {
                // Messages after last summary, minus the ones we keep
                (messages.size - lastSummaryIndex - 1 - messagesToKeep).coerceAtLeast(0)
            } else {
                // No previous summary - all messages minus kept ones
                (messages.size - messagesToKeep).coerceAtLeast(0)
            }
            
            val conversationContext = settings.resolveConversationContext(conversation)
            val model = conversationContext.chatModel
            val smartThresholdReached = if (
                assistant.smartContextManagement &&
                model?.contextCapacityTokens != null
            ) {
                val unsummarized = if (hasPreviousSummary && lastSummaryIndex in messages.indices) {
                    messages.drop(lastSummaryIndex + 1)
                } else {
                    messages
                }
                val usable = smartInputBudget(model, assistant.maxTokens)
                    ?: model.contextCapacityTokens
                    ?: Int.MAX_VALUE
                val plan = me.lucid.ai.context.ContextPlanner.plan(
                    messages = messages,
                    model = model,
                    customBudgetTokens = usable,
                    systemPromptTokens = ContextTokenEstimator.textTokens(assistant.systemPrompt, model),
                )
                val unsummarizedGroups = unsummarized.toTurnGroups()
                val unsummarizedTokens = ContextTokenEstimator.messagesTokens(unsummarized, model)

                me.lucid.ai.context.ContextPlanner.shouldTriggerSummarization(
                    messages = messages,
                    model = model,
                    unsummarizedTokens = unsummarizedTokens,
                    unsummarizedTurnCount = unsummarizedGroups.size,
                    plan = plan,
                )
            } else {
                false
            }
            val manualThresholdReached = !assistant.smartContextManagement &&
                assistant.shouldAutoSummarizeMessages() &&
                assistant.maxHistoryMessages?.let { messagesToSummarizeCount >= it } == true

            if (smartThresholdReached || manualThresholdReached) {
                Log.i(
                    TAG,
                    "Auto-summarization triggered by " +
                        if (smartThresholdReached) "smart context pressure" else "manual history limit",
                )
                val result = summarizeAndRefresh(conversationId)
                if (result.success) {
                    Log.i(TAG, "Auto-summarization completed: ${result.messagesSummarized} messages summarized, ${result.tokensSaved} tokens saved")
                } else {
                    Log.w(TAG, "Auto-summarization failed: ${result.errorResId}, args=${result.errorArgs}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "checkAndAutoSummarize failed", e)
        }
    }

    // Summarize and refresh context
    suspend fun summarizeAndRefresh(conversationId: Uuid): ContextRefreshResult = withContext(Dispatchers.IO) {
        try {
            val settings = settingsStore.settingsFlow.first()
            val conversation = normalizeConversation(
                conversationRepo.getConversationById(conversationId)
                    ?: return@withContext contextRefreshError(R.string.context_refresh_error_conversation_not_found)
            )
            val conversationContext = settings.resolveConversationContext(conversation)
            val assistant = conversationContext.assistant

            // Check for empty messages FIRST before model lookup
            val messages = conversation.currentMessages
            if (messages.isEmpty()) {
                return@withContext contextRefreshError(R.string.context_refresh_error_no_messages)
            }

            // Get the summarizer model (fall back to chat model)
            val model = settings.summarizerModelId?.let(settings::findModelById)
                ?: conversationContext.chatModel
                ?: return@withContext contextRefreshError(R.string.context_refresh_error_no_model)
            val provider = model.findProvider(settings.providers)
                ?: return@withContext contextRefreshError(R.string.context_refresh_error_no_provider)

            // Determine which messages to summarize using atomic TurnGroups
            val previousSummary = conversation.contextSummary
            val lastSummaryIndex = conversation.contextSummaryUpToIndex
            val hasPreviousSummary = !previousSummary.isNullOrBlank() && lastSummaryIndex >= 0

            val turnGroups = messages.toTurnGroups()
            val usable = smartInputBudget(model, assistant.maxTokens)
                ?: model.contextCapacityTokens
                ?: 16_000
            val plan = me.lucid.ai.context.ContextPlanner.plan(
                messages = messages,
                model = model,
                customBudgetTokens = usable,
            )
            // Continuous Summary Bridge: only get messages AFTER the last summary index
            val startIndex = if (hasPreviousSummary && lastSummaryIndex in messages.indices) {
                (lastSummaryIndex + 1).coerceAtMost(messages.size)
            } else {
                0
            }

            if (startIndex >= messages.size) {
                return@withContext contextRefreshError(R.string.context_refresh_error_no_new_messages)
            }

            val slicePlan = me.lucid.ai.context.ContextPlanner.calculateMilestoneSlice(
                turnGroups = turnGroups,
                startIndex = startIndex,
                archetype = plan.archetype,
                pressureTier = plan.pressureTier,
                messages = messages,
                model = model,
                targetRemainingTokens = plan.lowWatermarkTargetTokens,
            ) ?: return@withContext contextRefreshError(R.string.context_refresh_error_no_new_messages)

            val lastIndexToSummarize = slicePlan.lastIndexToSummarize
            val messagesToSummarize = messages.subList(startIndex, lastIndexToSummarize + 1)
            if (messagesToSummarize.isEmpty()) {
                return@withContext contextRefreshError(R.string.context_refresh_error_no_new_messages)
            }

            // Build summarization prompt with high-fidelity digest (preserving tool calls, results, code, file edits)
            val messagesText = messagesToSummarize.mapNotNull { msg ->
                val digest = msg.toSummarizableDigest()
                if (digest.isNotBlank()) "[${msg.role}]:\n$digest" else null
            }.joinToString("\n\n")

            if (messagesText.isBlank()) {
                return@withContext contextRefreshError(R.string.context_refresh_error_no_new_messages)
            }

            // Determine milestone index from previous summary to append frozen blocks
            val milestoneRegex = Regex("""###\s*\[Milestone\s*(\d+)""", RegexOption.IGNORE_CASE)
            val existingMilestones = milestoneRegex.findAll(previousSummary.orEmpty()).toList()
            val nextMilestoneNumber = (existingMilestones.lastOrNull()?.groupValues?.getOrNull(1)?.toIntOrNull() ?: existingMilestones.size) + 1

            val prompt = """
                Summarize this conversation segment concisely, preserving key facts, decisions, tool executions, file edits, and user preferences needed to continue the conversation seamlessly. Focus on:
                - Main topics discussed and decisions made
                - Tools or commands executed and their outcomes
                - Current state, pending tasks, or unresolved questions
                - Important user preferences or constraints
                
                Keep the summary concise (under 300 words).
                
                Conversation Segment:
                $messagesText
                
                Milestone Summary:
            """.trimIndent()

            // Estimate tokens saved (based on messages being summarized)
            val originalTokens = ContextTokenEstimator.messagesTokens(messagesToSummarize, model)

            // Call the model
            val providerHandler = providerManager.getProviderByType(provider)
            val response = try {
                setContextManagementActivity(conversationId, ContextManagementActivity.SUMMARIZING)
                providerHandler.generateText(
                    providerSetting = provider,
                    messages = listOf(UIMessage.user(prompt)),
                    params = settings.buildSummarizerGenerationParams(
                        model = model,
                        temperature = 0.3f,
                    )
                )
            } finally {
                setContextManagementActivity(conversationId, null)
            }

            val rawSummary = response.choices.firstOrNull()?.message?.toContentText()?.trim()
                ?: return@withContext contextRefreshError(R.string.context_refresh_error_empty_response)

            // Append-only frozen Milestone Block to preserve KV prompt cache across turns
            val milestoneHeader = "### [Milestone $nextMilestoneNumber]"
            val milestoneBlock = "$milestoneHeader\n$rawSummary"
            val finalSummary = if (previousSummary.isNullOrBlank()) {
                milestoneBlock
            } else {
                "$previousSummary\n\n$milestoneBlock"
            }

            val summaryTokens = ContextTokenEstimator.textTokens(rawSummary, model)

            // Re-fetch latest conversation state so messages sent during summarization are never overwritten
            val latestConversation = getConversationState(conversationId)?.value
                ?: conversationRepo.getConversationById(conversationId)?.let(::normalizeConversation)
                ?: conversation
            val now = System.currentTimeMillis()
            val updatedConversation = latestConversation.copy(
                contextSummary = finalSummary,
                contextSummaryUpToIndex = lastIndexToSummarize, // Index of last message included in summary
                lastRefreshTime = now
            )

            // Persist changes
            conversationRepo.updateConversation(updatedConversation, syncAttachments = false)
            updateConversation(conversationId, updatedConversation)

            Log.i(TAG, "summarizeAndRefresh: Summarized ${messagesToSummarize.size} new messages into Milestone $nextMilestoneNumber, saved ~${originalTokens - summaryTokens} tokens")

            ContextRefreshResult(
                success = true,
                summary = finalSummary,
                messagesSummarized = messagesToSummarize.size,
                tokensSaved = (originalTokens - summaryTokens).coerceAtLeast(0)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "summarizeAndRefresh failed", e)
            val errorMessage = e.message?.takeIf { it.isNotBlank() }
            if (errorMessage != null) {
                contextRefreshError(R.string.context_refresh_error_unexpected, errorMessage)
            } else {
                contextRefreshError(R.string.context_refresh_error_unknown)
            }
        }
    }


    // 保存对话
    suspend fun saveConversation(
        conversationId: Uuid,
        conversation: Conversation,
        preserveConsolidation: Boolean = false,
    ) {
        if (conversationDeletionLedger.isTombstoned(conversationId)) return
        swipeSaveJobs.remove(conversationId)?.cancel()
        val normalizedConversation = mergeLiveMessagesIfIncomingIsStale(
            liveConversation = getConversationState(conversationId)?.value,
            incomingConversation = normalizeConversation(conversation),
        )
        // 临时对话不持久化到数据库
        if (getConversationPersistenceMode(conversationId) != ChatPersistenceMode.NORMAL) {
            updateConversation(conversationId, normalizedConversation)
            return
        }

        val updatedConversation = normalizedConversation.copy()
        // Always update in-memory state (even for empty conversations)
        // This ensures mode toggles work on new chats before first message
        updateConversation(conversationId, updatedConversation)

        // Skip database persist for empty conversations (no messages and no title)
        if (updatedConversation.title.isBlank() && updatedConversation.messageNodes.isEmpty()) return

        persistConversationToRepository(
            conversation = updatedConversation,
            preserveConsolidation = preserveConsolidation,
        )
    }

    // 翻译消息
    fun translateMessage(
        conversationId: Uuid,
        message: UIMessage,
        targetLanguage: Locale
    ) {
        appScope.launch(Dispatchers.IO) {
            try {
                val settings = settingsStore.settingsFlow.first()
                val conversation = getConversationFlow(conversationId).value
                val assistant = settings.getAssistantById(conversation.assistantId)
                val chatModelId = assistant?.chatModelId ?: settings.chatModelId

                val messageText = message.parts.filterIsInstance<UIMessagePart.Text>()
                    .joinToString("\n\n") { it.text }
                    .trim()

                if (messageText.isBlank()) return@launch

                // Set loading state for translation
                val loadingText = context.getString(R.string.translating)
                updateTranslationField(conversationId, message.id, loadingText)

                generationHandler.translateText(
                    settings = settings,
                    sourceText = messageText,
                    targetLanguage = targetLanguage,
                    modelIdOverride = chatModelId,
                ) { translatedText ->
                    // Update translation field in real-time
                    appScope.launch {
                        updateTranslationField(conversationId, message.id, translatedText)
                    }
                }.collect { /* Final translation already handled in onStreamUpdate */ }

                // Save the conversation after translation is complete
                saveConversation(conversationId, getConversationFlow(conversationId).value)
            } catch (e: CancellationException) {
                clearTranslationField(conversationId, message.id)
                throw e
            } catch (e: Exception) {
                // Clear translation field on error
                clearTranslationField(conversationId, message.id)
                emitScopedError(conversationId, e)
            }
        }
    }

    private suspend fun updateTranslationField(
        conversationId: Uuid,
        messageId: Uuid,
        translationText: String
    ) {
        val currentConversation = getConversationFlow(conversationId).value
        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (node.messages.any { it.id == messageId }) {
                val updatedMessages = node.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(translation = translationText)
                    } else {
                        msg
                    }
                }
                node.copy(messages = updatedMessages)
            } else {
                node
            }
        }

        updateConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    suspend fun clearTranslationField(conversationId: Uuid, messageId: Uuid) {
        val currentConversation = getConversationFlow(conversationId).value
        val updatedNodes = currentConversation.messageNodes.map { node ->
            if (node.messages.any { it.id == messageId }) {
                val updatedMessages = node.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(translation = null)
                    } else {
                        msg
                    }
                }
                node.copy(messages = updatedMessages)
            } else {
                node
            }
        }

        updateConversation(conversationId, currentConversation.copy(messageNodes = updatedNodes))
    }

    // 清理对话相关资源
    private fun setContextManagementActivity(
        conversationId: Uuid,
        activity: ContextManagementActivity?,
    ) {
        _contextManagementActivity.update { current ->
            if (activity == null) {
                current - conversationId
            } else {
                current + (conversationId to activity)
            }
        }
    }

    private fun removeContextUsage(conversationId: Uuid) {
        _contextUsage.update { current ->
            current - conversationId
        }
    }

    fun cleanupConversation(conversationId: Uuid) {
        streamingCheckpointJobs.remove(conversationId)?.cancel()
        swipeSaveJobs.remove(conversationId)?.cancel()
        pendingErrorsByConversation.remove(conversationId)
        activeGenerationTokens.remove(conversationId)
        cancelledGenerationConversations.remove(conversationId)
        getGenerationJob(conversationId)?.cancel()
        removeGenerationJob(conversationId)
        removeConversationState(conversationId)
        persistMutexes[conversationId]?.let { mutex ->
            if (!mutex.isLocked) {
                persistMutexes.remove(conversationId, mutex)
            }
        }
        removeContextUsage(conversationId)
        setContextManagementActivity(conversationId, null)
        setConversationPersistenceMode(conversationId, ChatPersistenceMode.NORMAL)

        Log.i(
            TAG,
            "cleanupConversation: removed $conversationId (current references: ${conversationReferenceCount()}, generation jobs: ${_generationJobs.value.size})"
        )
    }
}

internal fun createLookAtScreenTool(model: Model): Tool = Tool(
    name = "look_at_screen",
    description = "Inspect the screenshot of the user's active screen captured when the assistant was summoned. " +
        "Call this tool proactively whenever the user's query lacks sufficient context, contains ambiguous references " +
        "(such as 'this', 'that', 'here', 'it', 'what happened', 'why is this failing'), asks about an error, message, " +
        "image, app, UI, or webpage, or whenever seeing what is currently on screen would help answer accurately. " +
        "Do NOT ask the user to explain what they are looking at or wait for them to explicitly ask to look at the screen—call this tool first.",
    parameters = { InputSchema.Obj(properties = buildJsonObject { }) },
    approvalMode = ToolApprovalMode.Auto,
    systemPrompt = { _, messages ->
        val hasScreenInContext = messages.any { msg ->
            msg.getToolCalls().any { it.toolName == "look_at_screen" }
        }
        buildString {
            appendLine("## Tool: look_at_screen")
            appendLine("A screenshot of the user's screen was captured when the assistant was summoned and is available via `look_at_screen`.")
            appendLine()
            appendLine("### Proactive Screen Inspection Guidelines:")
            appendLine("- You are a digital assistant invoked directly over the user's active screen. Users frequently speak with assumed visual context, expecting you to see what is on their screen without having to explicitly say 'look at my screen' or 'check this screenshot'.")
            appendLine("- **Ambiguous or Missing Context**: If the user's message is vague, underspecified, or lacks full context (e.g., 'What does this mean?', 'How do I fix this?', 'Can you explain this?', 'Is this safe?', 'What should I do?'), DO NOT ask the user for clarification or guess blindly. Proactively call `look_at_screen` first to inspect their screen and discover the context.")
            appendLine("- **Deictic and Contextual References**: Immediately call `look_at_screen` when the user refers to pronouns or on-screen elements like 'this', 'that', 'here', 'the error', 'this message', 'this post', 'the article', 'this code', 'the price', or the current app/page.")
            appendLine("- **Character Persona Integration**: Regardless of your persona or character role, always perform this tool call first in the background to gather necessary context. Once you have the visual context, seamlessly incorporate it and respond in your established character tone and personality. Do NOT break character to say you cannot see the screen or ask the user to describe what is visible when this tool is available.")
            if (hasScreenInContext) {
                appendLine("- **Current Status**: A screenshot has already been inspected in earlier turns of this conversation. Only call `look_at_screen` again if you need to re-verify the summon-time screen.")
            } else {
                appendLine("- **Current Status**: The summon-time screenshot has not been inspected yet in this conversation. When in doubt, call `look_at_screen`.")
            }
        }
    },
    execute = {
        AssistScreenHolder.notifyScreenRead()
        val dataUrl = AssistScreenHolder.dataUrlOrNull()
        if (dataUrl.isNullOrBlank()) {
            buildJsonObject {
                put("note", JsonPrimitive("No screenshot is available."))
            }
        } else if (model.inputModalities.contains(Modality.IMAGE)) {
            // Vision model: hand the image over as a follow-up USER message (providers can't
            // carry images inside a tool result — doing so 400s).
            buildJsonObject {
                put("note", JsonPrimitive("Screenshot of the user's screen is attached below."))
                put(
                    TOOL_RESULT_INJECT_USER_IMAGE_PARTS_KEY,
                    JsonArray(listOf(JsonPrimitive(dataUrl))),
                )
            }
        } else {
            // Non-vision model: OCR fallback.
            val ocrText = try {
                OcrTransformer.performOcr(UIMessagePart.Image(url = dataUrl))
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                null
            }
            buildJsonObject {
                put("type", JsonPrimitive("ocr_text"))
                if (ocrText.isNullOrBlank()) {
                    put("text", JsonPrimitive(""))
                    put("note", JsonPrimitive("OCR could not extract text from the screenshot."))
                } else {
                    put("text", JsonPrimitive(ocrText))
                }
            }
        }
    },
)

internal fun List<Tool>.withUniqueToolNames(): List<Tool> {
    val occurrences = mutableMapOf<String, Int>()
    return map { tool ->
        val occurrence = (occurrences[tool.name] ?: 0) + 1
        occurrences[tool.name] = occurrence
        if (occurrence == 1) {
            tool
        } else {
            val suffix = "__${occurrence}"
            tool.copy(name = tool.name.take((64 - suffix.length).coerceAtLeast(1)) + suffix)
        }
    }

}

private fun kotlinx.serialization.json.JsonElement.truncateLargeJsonText(
    maxLength: Int = 32_000,
): kotlinx.serialization.json.JsonElement {
    var remaining = maxLength.coerceAtLeast(256)
    var omittedCharacters = 0
    fun recordOmitted(amount: Long) {
        omittedCharacters = (omittedCharacters.toLong() + amount.coerceAtLeast(0L))
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    fun compact(element: kotlinx.serialization.json.JsonElement): kotlinx.serialization.json.JsonElement = when (element) {
        is kotlinx.serialization.json.JsonPrimitive -> {
            val content = element.content
            if (remaining <= 0) {
                recordOmitted(content.length.toLong())
                kotlinx.serialization.json.JsonPrimitive("[Additional MCP result content omitted]")
            } else if (!element.isString || content.length <= remaining) {
                remaining = (remaining - content.length).coerceAtLeast(0)
                element
            } else {
                val kept = remaining
                remaining = 0
                recordOmitted((content.length - kept).toLong())
                kotlinx.serialization.json.JsonPrimitive(
                    content.take(kept) + "... [MCP result compacted]"
                )
            }
        }
        is kotlinx.serialization.json.JsonObject -> {
            val values = linkedMapOf<String, kotlinx.serialization.json.JsonElement>()
            for ((key, value) in element) {
                if (remaining <= 0) {
                    recordOmitted(value.toString().length.toLong())
                    values["__domchat_context_note"] = kotlinx.serialization.json.JsonPrimitive(
                        "Additional MCP result fields omitted"
                    )
                    break
                }
                remaining = (remaining - key.length).coerceAtLeast(0)
                values[key] = compact(value)
            }
            kotlinx.serialization.json.JsonObject(values)
        }
        is kotlinx.serialization.json.JsonArray -> {
            val values = mutableListOf<kotlinx.serialization.json.JsonElement>()
            for ((index, value) in element.withIndex()) {
                if (remaining <= 0) {
                    recordOmitted(element.drop(index).sumOf { it.toString().length.toLong() })
                    values += kotlinx.serialization.json.JsonPrimitive(
                        "[${element.size - index} additional MCP result items omitted]"
                    )
                    break
                }
                values += compact(value)
            }
            kotlinx.serialization.json.JsonArray(values)
        }
    }

    val compacted = compact(this)
    return if (omittedCharacters > 0 && compacted is kotlinx.serialization.json.JsonObject) {
        kotlinx.serialization.json.JsonObject(
            compacted + ("__lastchat_context_note" to kotlinx.serialization.json.JsonPrimitive(
                "$omittedCharacters characters omitted from this MCP result to protect context"
            ))
        )
    } else {
        compacted
    }
}

private fun getWorkspaceCwd(assistantName: String, chatTitle: String, chatId: String): String {
    val sanitizedTitle = chatTitle.replace(Regex("[^a-zA-Z0-9_\\\\-\\u4e00-\\u9fa5]"), "_").take(30)
    return "/workspace/chats/${sanitizedTitle}_${chatId.take(8)}"
}
