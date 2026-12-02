package me.lucid.domchat.ui.pages.chat
import me.lucid.ai.ui.*





import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucid.ai.provider.Model
import me.lucid.ai.context.ContextUsageBreakdown
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessagePart

import me.lucid.domchat.R
import me.lucid.domchat.data.ai.models.ModelMetadataResolver
import me.lucid.domchat.data.datastore.ConversationContext
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.datastore.getActivePersona
import me.lucid.domchat.data.datastore.getActiveRegexRules
import me.lucid.domchat.data.datastore.resolveConversationContext
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.AssistantAffectScope
import me.lucid.domchat.data.model.AssistantMemory
import me.lucid.domchat.data.model.Avatar
import me.lucid.domchat.data.model.Conversation
import me.lucid.domchat.data.model.replaceRegexes
import me.lucid.domchat.data.repository.AppStorageRepository
import me.lucid.domchat.data.repository.ChatAttachmentRepository
import me.lucid.domchat.data.repository.ConversationRepository
import me.lucid.domchat.data.repository.MemoryRepository
import me.lucid.domchat.service.ChatPersistenceMode
import me.lucid.domchat.service.ChatService
import me.lucid.domchat.service.ContextManagementActivity
import me.lucid.domchat.ui.hooks.writeStringPreference
import me.lucid.domchat.utils.UiState
import me.lucid.domchat.utils.UpdateChecker
import me.lucid.domchat.utils.UpdateInfo
import me.lucid.domchat.utils.toLocalString
import java.time.LocalDate
import java.time.ZoneId
import kotlin.uuid.Uuid

private const val TAG = "ChatVM"

internal data class ChatListScrollPosition(
    val firstVisibleItemIndex: Int = 0,
    val firstVisibleItemScrollOffset: Int = 0,
)

class ChatVM(
    id: String,
    private val context: Application,
    private val settingsStore: SettingsStore,
    private val conversationRepo: ConversationRepository,
    private val chatAttachmentRepository: ChatAttachmentRepository,
    private val memoryRepository: MemoryRepository,
    private val chatService: ChatService,
    val updateChecker: UpdateChecker,
    private val appScope: me.lucid.domchat.AppScope,
    private val appStorageRepository: AppStorageRepository,
    private val modelMetadataResolver: ModelMetadataResolver,
) : ViewModel() {
    private val activeConversationId = MutableStateFlow(Uuid.parse(id))
    private val _conversationId: Uuid get() = activeConversationId.value
    private var initConversationJob: Job? = null

    val conversation: StateFlow<Conversation> = activeConversationId
        .flatMapLatest { convId -> chatService.getConversationFlow(convId) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            chatService.getConversationFlow(Uuid.parse(id)).value
        )
    val assistantMemories: StateFlow<List<AssistantMemory>> = conversation
        .map { current -> current.assistantId.toString() }
        .distinctUntilChanged()
        .flatMapLatest(memoryRepository::getCombinedMemoriesFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val contextUsage: StateFlow<ContextUsageBreakdown?> = activeConversationId
        .flatMapLatest { convId ->
            chatService.contextUsage.map { usageByConversation -> usageByConversation[convId] }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val contextManagementActivity: StateFlow<ContextManagementActivity?> = activeConversationId
        .flatMapLatest { convId ->
            chatService.contextManagementActivity.map { activityByConversation -> activityByConversation[convId] }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _conversationInitialized = MutableStateFlow(false)
    val conversationInitialized: StateFlow<Boolean> = _conversationInitialized
    internal var chatListScrollPosition: ChatListScrollPosition? = null
        private set

    fun updateChatListScrollPosition(
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffset: Int,
    ) {
        chatListScrollPosition = ChatListScrollPosition(
            firstVisibleItemIndex = firstVisibleItemIndex,
            firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
        )
    }
    var chatListInitialized by mutableStateOf(false) // 聊天列表是否已经滚动到底部

    // 异步任务 (从ChatService获取，响应式)
    val conversationJob: StateFlow<Job?> = activeConversationId
        .flatMapLatest { convId -> chatService.getGenerationJobStateFlow(convId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val conversationPersistenceMode: StateFlow<ChatPersistenceMode> = activeConversationId
        .flatMapLatest { convId -> chatService.getConversationPersistenceModeFlow(convId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatPersistenceMode.NORMAL)

    val conversationJobs = chatService
        .getConversationJobs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // Track recently restored conversations for fade-in animation
    val recentlyRestoredIds: StateFlow<Set<Uuid>> = chatService.recentlyRestoredIds

    // Track recently restored message nodes for fade-in animation
    private val _recentlyRestoredNodeIds = MutableStateFlow<Set<Uuid>>(emptySet())
    val recentlyRestoredNodeIds: StateFlow<Set<Uuid>> = _recentlyRestoredNodeIds

    fun markNodesAsRestored(nodeIds: Set<Uuid>) {
        _recentlyRestoredNodeIds.value = _recentlyRestoredNodeIds.value + nodeIds
        viewModelScope.launch {
            kotlinx.coroutines.delay(1000)
            _recentlyRestoredNodeIds.value = _recentlyRestoredNodeIds.value - nodeIds
        }
    }

    private var referencedConversationId: Uuid? = null

    @Synchronized
    fun ensureActiveReference() {
        val currentId = activeConversationId.value
        if (referencedConversationId == currentId) return
        referencedConversationId?.let { oldId ->
            chatService.removeConversationReference(oldId)
        }
        chatService.addConversationReference(currentId)
        referencedConversationId = currentId
    }

    @Synchronized
    fun releaseReference() {
        val oldId = referencedConversationId ?: return
        referencedConversationId = null
        chatService.removeConversationReference(oldId)
    }

    fun setConversationId(newId: Uuid) {
        if (activeConversationId.value == newId) {
            ensureActiveReference()
            if (!chatService.hasInMemoryConversation(newId) && initConversationJob?.isActive != true) {
                _conversationInitialized.value = false
                initConversationJob = viewModelScope.launch {
                    try {
                        chatService.initializeConversation(newId)
                    } finally {
                        if (activeConversationId.value == newId) {
                            _conversationInitialized.value = true
                        }
                    }
                }
            }
            return
        }
        releaseReference()
        chatListScrollPosition = null
        chatListInitialized = false
        _conversationInitialized.value = false
        activeConversationId.value = newId
        ensureActiveReference()
        initConversationJob?.cancel()
        initConversationJob = viewModelScope.launch {
            try {
                chatService.initializeConversation(newId)
            } finally {
                if (activeConversationId.value == newId) {
                    _conversationInitialized.value = true
                }
            }
        }
    }

    init {
        // 初始化对话
        val initialId = activeConversationId.value
        initConversationJob = viewModelScope.launch {
            try {
                chatService.initializeConversation(initialId)
            } finally {
                if (activeConversationId.value == initialId) {
                    _conversationInitialized.value = true
                }
            }
        }

        // 记住已保存的非临时对话ID, 方便下次启动恢复
        viewModelScope.launch(Dispatchers.IO) {
            conversation
                .map { conv -> conv.id to conv.messageNodes.any { it.role == me.lucid.ai.core.MessageRole.USER } }
                .distinctUntilChanged()
                .collect { (id, hasUserMessage) ->
                    if (
                        conversationPersistenceMode.value == ChatPersistenceMode.NORMAL &&
                        hasUserMessage
                    ) {
                        context.writeStringPreference("lastConversationId", id.toString())
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        // 移除对话引用
        releaseReference()
    }

    // 用户设置
    val settings: StateFlow<Settings> =
        settingsStore.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings.dummy())

    val conversationContext: StateFlow<ConversationContext> =
        combine(
            settings,
            conversation
                .map { it.assistantId }
                .distinctUntilChanged()
        ) { currentSettings, assistantId ->
            currentSettings.resolveConversationContext(assistantId)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            Settings.dummy().resolveConversationContext(conversation.value.assistantId)
        )

    val conversationAssistant: StateFlow<Assistant> =
        conversationContext
            .map { it.assistant }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), conversationContext.value.assistant)

    val conversationTitle: StateFlow<String> = conversation
        .map { it.title }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), conversation.value.title)

    val hasMessages: StateFlow<Boolean> = conversation
        .map { it.messageNodes.isNotEmpty() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), conversation.value.messageNodes.isNotEmpty())

    val messageCount: StateFlow<Int> = conversation
        .map { it.messageNodes.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), conversation.value.messageNodes.size)

    // 网络搜索 - 从当前会话助手的searchMode派生
    val enableWebSearch = conversationContext.map { context ->
        when (context.searchMode) {
            is me.lucid.domchat.data.model.AssistantSearchMode.Off -> false
            is me.lucid.domchat.data.model.AssistantSearchMode.BuiltIn -> true
            is me.lucid.domchat.data.model.AssistantSearchMode.Provider -> true
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    // 获取当前会话助手的searchMode
    val currentSearchMode = conversationContext.map { it.searchMode }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            me.lucid.domchat.data.model.AssistantSearchMode.Off
        )

    // 更新当前会话助手的searchMode
    fun updateAssistantSearchMode(searchMode: me.lucid.domchat.data.model.AssistantSearchMode) {
        viewModelScope.launch {
            settingsStore.update { settings ->
                settings.copy(
                    assistants = settings.assistants.map {
                        if (it.id == conversation.value.assistantId) {
                            it.copy(searchMode = searchMode)
                        } else {
                            it
                        }
                    }
                )
            }
        }
    }

    // 搜索关键词
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // 聊天列表 (使用 Paging 分页加载，展示所有角色的全部会话)
    @OptIn(FlowPreview::class)
    val conversations: Flow<PagingData<ConversationListItem>> =
        _searchQuery
            .debounce(300L)
            .distinctUntilChanged()
            .flatMapLatest { query ->
                // 根据搜索关键词决定使用哪个数据源
                if (query.isBlank()) {
                    conversationRepo.getAllConversationsPaging()
                } else {
                    conversationRepo.searchAllConversationsPaging(query)
                }
            }
            .map { pagingData ->

                pagingData
                    .map { ConversationListItem.Item(it) }
                    .insertSeparators { before, after ->
                        when {
                            // 列表开头：检查第一项是否置顶
                            before == null && after is ConversationListItem.Item -> {
                                if (after.conversation.isPinned) {
                                    ConversationListItem.PinnedHeader
                                } else {
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    ConversationListItem.DateHeader(
                                        date = afterDate,
                                        label = getDateLabel(afterDate)
                                    )
                                }
                            }

                            // 中间项：检查置顶状态变化和日期变化
                            before is ConversationListItem.Item && after is ConversationListItem.Item -> {
                                // 从置顶切换到非置顶，显示日期头部
                                if (before.conversation.isPinned && !after.conversation.isPinned) {
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    ConversationListItem.DateHeader(
                                        date = afterDate,
                                        label = getDateLabel(afterDate)
                                    )
                                }
                                // 对于非置顶项，检查日期变化
                                else if (!after.conversation.isPinned) {
                                    val beforeDate = before.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                    val afterDate = after.conversation.updateAt
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()

                                    if (beforeDate != afterDate) {
                                        ConversationListItem.DateHeader(
                                            date = afterDate,
                                            label = getDateLabel(afterDate)
                                        )
                                    } else {
                                        null
                                    }
                                } else {
                                    null
                                }
                            }

                            else -> null
                        }
                    }
            }
            .catch { e ->
                e.printStackTrace()
                emit(PagingData.empty())
            }
            .cachedIn(viewModelScope)

    // 更新搜索关键词
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // 当前模型
    val currentChatModel = conversationContext.map { it.chatModel }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), conversationContext.value.chatModel)

    // 错误流 (从ChatService获取)
    val errorFlow: SharedFlow<Throwable> = chatService.errorFlow
    val scopedErrorFlow: SharedFlow<Pair<Uuid?, Throwable>> = chatService.scopedErrorFlow

    fun consumePendingError(conversationId: Uuid = _conversationId): Throwable? {
        return chatService.consumePendingError(conversationId)
    }

    fun wasGenerationCancelled(conversationId: Uuid = _conversationId): Boolean {
        return chatService.wasGenerationCancelled(conversationId)
    }

    // 生成完成 (从ChatService获取)
    val generationDoneFlow: SharedFlow<Uuid> = chatService.generationDoneFlow

    fun stopGeneration() {
        chatService.stopGeneration(_conversationId)
    }

    // MCP管理器 (从ChatService获取)
    val mcpManager = chatService.mcpManager

    // 更新设置
    fun updateSettings(newSettings: Settings) {
        viewModelScope.launch {
            val oldSettings = settings.value
            // 检查用户头像是否有变化，如果有则删除旧头像
            checkUserAvatarDelete(oldSettings, newSettings)
            settingsStore.update(newSettings)
            appStorageRepository.deleteFilesIfUnreferenced(
                collectRemovedUserAvatarRefs(oldSettings, newSettings)
            )
        }
    }

    // 检查用户头像删除
    private suspend fun checkUserAvatarDelete(oldSettings: Settings, newSettings: Settings) {
        // Cleanup now happens after the settings update through orphan-aware storage checks.
    }

    fun updateConversationAssistant(updatedAssistant: Assistant) {
        viewModelScope.launch {
            settingsStore.update { settings ->
                settings.copy(
                    assistants = settings.assistants.map {
                        if (it.id == updatedAssistant.id) {
                            updatedAssistant
                        } else {
                            it
                        }
                    })
            }
        }
    }

    fun addAssistant(assistant: Assistant) {
        viewModelScope.launch {
            settingsStore.update { settings ->
                if (settings.assistants.none { it.id == assistant.id }) {
                    settings.copy(assistants = settings.assistants.plus(assistant))
                } else settings
            }
        }
    }

    fun removeAssistant(assistant: Assistant) {
        if (assistant.id == me.lucid.domchat.data.datastore.DEFAULT_ASSISTANT_ID) return
        appScope.launch {
            val chatCount = withContext(Dispatchers.IO) {
                conversationRepo.getConversationCountOfAssistant(assistant.id)
            }
            settingsStore.update { settings ->
                val fallbackAssistantId = if (settings.assistantId == assistant.id) {
                    settings.assistants.firstOrNull { it.id != assistant.id && !it.isDeleted }?.id
                        ?: me.lucid.domchat.data.datastore.DEFAULT_ASSISTANT_ID
                } else {
                    settings.assistantId
                }
                val updatedAssistants = if (chatCount > 0) {
                    settings.assistants.map {
                        if (it.id == assistant.id) it.copy(isDeleted = true) else it
                    }
                } else {
                    settings.assistants.filter { it.id != assistant.id }
                }
                settings.copy(
                    assistantId = fallbackAssistantId,
                    assistants = updatedAssistants,
                    recentlyUsedAssistants = settings.recentlyUsedAssistants.filter { it != assistant.id },
                )
            }
        }
    }

    fun undoRemoveAssistant(assistant: Assistant) {
        val restored = assistant.copy(isDeleted = false)
        appScope.launch {
            settingsStore.update { settings ->
                val hasExisting = settings.assistants.any { it.id == assistant.id }
                val updated = if (hasExisting) {
                    settings.assistants.map {
                        if (it.id == assistant.id) it.copy(isDeleted = false) else it
                    }
                } else {
                    settings.assistants.plus(restored)
                }
                settings.copy(assistants = updated)
            }
        }
    }

    // 设置聊天模型
    fun setChatModel(model: Model) {
        val assistant = conversationAssistant.value
        updateConversationAssistant(
            assistant.copy(chatModelId = model.id)
        )
    }

    // 更新模型上下文限制
    fun updateModelContextLimit(modelId: kotlin.uuid.Uuid, customLimitTokens: Int?) {
        viewModelScope.launch {
            settingsStore.update { current ->
                val updatedProviders = current.providers.map { provider ->
                    if (provider.models.any { it.id == modelId }) {
                        val targetModel = provider.models.first { it.id == modelId }
                        val resolvedCatalogModel = modelMetadataResolver.applyToModel(targetModel)
                        val rawBase = targetModel.contextWindowTokens?.takeIf { it > 0 }
                            ?: targetModel.maxInputTokens?.takeIf { it > 0 }
                            ?: resolvedCatalogModel.contextWindowTokens?.takeIf { it > 0 }
                            ?: resolvedCatalogModel.maxInputTokens?.takeIf { it > 0 }
                            ?: 32_000

                        val isCustom = customLimitTokens != null && customLimitTokens < rawBase
                        val effectiveCustomLimit = if (isCustom) customLimitTokens else null

                        val catalogCapacity = resolvedCatalogModel.contextWindowTokens?.takeIf { it > 0 }
                        val restoredBaseCapacity = if (catalogCapacity != null && catalogCapacity > rawBase) {
                            catalogCapacity
                        } else {
                            rawBase
                        }

                        val updatedModel = targetModel.copy(
                            contextWindowTokens = restoredBaseCapacity,
                            customContextLimitTokens = effectiveCustomLimit,
                            contextLimitSource = if (effectiveCustomLimit != null) {
                                me.lucid.ai.provider.ContextLimitSource.MANUAL
                            } else {
                                if (targetModel.contextLimitSource == me.lucid.ai.provider.ContextLimitSource.MANUAL) null else targetModel.contextLimitSource
                            },
                        )
                        provider.editModel(updatedModel)
                    } else {
                        provider
                    }
                }
                current.copy(providers = updatedProviders)
            }
        }
    }

    fun setSelectedAssistant(assistantId: Uuid) {
        viewModelScope.launch {
            settingsStore.updateAssistant(assistantId)
        }
    }

    suspend fun createConversationForAssistant(assistantId: Uuid): Conversation {
        settingsStore.updateAssistant(assistantId)
        return chatService.createConversation(assistantId)
    }

    // --- Update checker ---
    val isForcedCheck: StateFlow<Boolean> = updateChecker.isForcedCheck

    val updateState: StateFlow<UiState<UpdateInfo>> = updateChecker.checkTrigger
        .flatMapLatest { updateChecker.checkUpdate() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val updateCheckerInstance = updateChecker

    /**
     * 处理消息发送
     *
     * @param content 消息内容
     * @param answer 是否触发消息生成，如果为false，则仅添加消息到消息列表中
     * @param isTemporaryChat 是否为临时对话（不保存历史、不使用记忆）
     */
    fun handleMessageSend(
        content: List<UIMessagePart>,
        answer: Boolean = true,
        persistenceMode: ChatPersistenceMode = ChatPersistenceMode.NORMAL,
    ) {
        if (content.isEmptyInputMessage()) return

        val assistant = conversationAssistant.value
        val currentDisplay = settingsStore.settingsFlow.value.displaySetting
        val activeRegexRules = currentDisplay.getActiveRegexRules(conversation.value.activeChatPresetId)
        val activeUserName = currentDisplay.getActivePersona().name
        val processedContent = if (assistant != null || activeRegexRules.isNotEmpty()) {
            content.map { part ->
                when (part) {
                    is UIMessagePart.Text -> {
                        val afterAssistant = part.text.replaceRegexes(
                            assistant = assistant,
                            scope = AssistantAffectScope.USER,
                            visual = false,
                            userNickname = activeUserName,
                        )
                        val afterGlobal = me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                            text = afterAssistant,
                            rules = activeRegexRules,
                            targetPlacement = me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_USER_INPUT,
                            stage = me.lucid.domchat.utils.RegexApplyStage.PERSIST,
                            charName = assistant?.effectiveChatName.orEmpty(),
                            userName = activeUserName,
                            isEdit = false,
                        )
                        part.copy(text = afterGlobal)
                    }

                    else -> part
                }
            }
        } else {
            content
        }

        chatService.sendMessage(_conversationId, processedContent, answer, persistenceMode)
    }

    fun applyRoutePersistenceMode(mode: ChatPersistenceMode?) {
        if (mode == null) return
        viewModelScope.launch(Dispatchers.IO) {
            val existsInDb = conversationRepo.getConversationById(_conversationId) != null
            if (!existsInDb) {
                chatService.ensureConversationPersistenceMode(_conversationId, mode)
            } else {
                chatService.ensureConversationPersistenceMode(_conversationId, ChatPersistenceMode.NORMAL)
            }
        }
    }

    fun handleMessageEdit(parts: List<UIMessagePart>, messageId: Uuid) {
        if (parts.isEmptyInputMessage()) return

        val assistant = conversationAssistant.value
        val currentDisplay = settingsStore.settingsFlow.value.displaySetting
        val activeRegexRules = currentDisplay.getActiveRegexRules(conversation.value.activeChatPresetId)
        val activeUserName = currentDisplay.getActivePersona().name
        val processedParts = if (assistant != null || activeRegexRules.isNotEmpty()) {
            parts.map { part ->
                when (part) {
                    is UIMessagePart.Text -> {
                        val afterAssistant = part.text.replaceRegexes(
                            assistant = assistant,
                            scope = AssistantAffectScope.USER,
                            visual = false,
                            userNickname = activeUserName,
                        )
                        val afterGlobal = me.lucid.domchat.utils.SillyTavernRegexCodec.applyRegexRules(
                            text = afterAssistant,
                            rules = activeRegexRules,
                            targetPlacement = me.lucid.domchat.data.model.PresetRegexRule.PLACEMENT_USER_INPUT,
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

        appScope.launch {
            chatService.editMessage(_conversationId, messageId, processedParts)
        }
    }

    fun handleToolApproval(
        toolCallId: String,
        approved: Boolean,
        reason: String = "",
        answer: String? = null,
    ) {
        viewModelScope.launch {
            chatService.handleToolApproval(
                conversationId = _conversationId,
                toolCallId = toolCallId,
                approved = approved,
                reason = reason,
                answer = answer,
            )
        }
    }

    fun handleMessageTruncate() {
        viewModelScope.launch {
            val lastTruncateIndex = conversation.value.messageNodes.lastIndex + 1
            // 如果截断在最后一个索引，则取消截断，否则更新 truncateIndex 到最后一个截断位置
            val newConversation = conversation.value.copy(
                truncateIndex = if (conversation.value.truncateIndex == lastTruncateIndex) -1 else lastTruncateIndex,
                title = "",
                chatSuggestions = emptyList(), // 清空建议
            )
            chatService.saveConversation(conversationId = _conversationId, conversation = newConversation)
        }
    }

    suspend fun forkMessage(message: UIMessage): Conversation? {
        return chatService.forkConversationAtMessage(_conversationId, message.id)
    }

    suspend fun deleteMessage(message: UIMessage): Set<Uuid> {
        val previousNodeIds = conversation.value.messageNodes.map { it.id }.toSet()
        chatService.deleteMessage(_conversationId, message.id)
        val updatedNodeIds = conversation.value.messageNodes.map { it.id }.toSet()
        return previousNodeIds - updatedNodeIds
    }

    fun selectMessageNode(nodeId: Uuid, selectIndex: Int) {
        appScope.launch {
            chatService.selectMessageNode(_conversationId, nodeId, selectIndex)
        }
    }

    fun regenerateAtMessage(
        message: UIMessage,
        regenerateAssistantMsg: Boolean = true,
    ) {
        chatService.regenerateAtMessage(_conversationId, message, regenerateAssistantMsg)
    }

    fun saveConversationAsync() {
        viewModelScope.launch {
            chatService.saveConversation(_conversationId, conversation.value)
        }
    }

    fun updateTitle(title: String) {
        viewModelScope.launch {
            val updatedConversation = conversation.value.copy(title = title)
            chatService.saveConversation(
                conversationId = _conversationId,
                conversation = updatedConversation,
                preserveConsolidation = true,
            )
        }
    }

    fun deleteConversation(conversation: Conversation) {
        chatService.deleteConversation(conversation)
    }

    fun undoDeleteConversation(conversationId: Uuid): Boolean {
        return chatService.undoDeleteConversation(conversationId)
    }

    fun updatePinnedStatus(conversation: Conversation) {
        viewModelScope.launch(Dispatchers.IO) {
            conversationRepo.togglePinStatus(conversation.id)
        }
    }

    fun updateConversationTitle(conversation: Conversation, title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            conversationRepo.updateTitle(
                conversationId = conversation.id,
                title = title,
                updateAt = conversation.updateAt,
            )
        }
    }

    fun generateTitle(conversation: Conversation, force: Boolean = false) {
        viewModelScope.launch {
            val conversationFull = withContext(Dispatchers.IO) {
                conversationRepo.getConversationById(conversation.id)
            } ?: return@launch
            chatService.generateTitle(conversation.id, conversationFull, force)
        }
    }

    fun generateSuggestion(conversation: Conversation) {
        viewModelScope.launch {
            chatService.generateSuggestion(conversation.id, conversation)
        }
    }

    fun updateConversation(newConversation: Conversation) {
        appScope.launch {
            chatService.saveConversation(_conversationId, newConversation)
        }
    }

    fun deleteFile(uri: Uri) {
        appScope.launch(Dispatchers.IO) {
            chatAttachmentRepository.discardImportedUri(uri)
        }
    }

    // Context Refresh - summarize conversation and update context
    suspend fun refreshContext(): ChatService.ContextRefreshResult {
        return chatService.summarizeAndRefresh(_conversationId)
    }

    private fun getDateLabel(date: LocalDate): String {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)

        return when (date) {
            today -> context.getString(R.string.chat_page_today)
            yesterday -> context.getString(R.string.chat_page_yesterday)
            else -> date.toLocalString(date.year != today.year)
        }
    }
}

private fun collectRemovedUserAvatarRefs(
    oldSettings: Settings,
    newSettings: Settings,
): List<String> {
    val oldAvatar = oldSettings.displaySetting.userAvatar as? Avatar.Image ?: return emptyList()
    val newAvatar = newSettings.displaySetting.userAvatar as? Avatar.Image
    return if (oldAvatar.url != newAvatar?.url) listOf(oldAvatar.url) else emptyList()
}
