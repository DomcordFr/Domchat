package me.lucid.domchat.ui.pages.setting

import me.lucid.domchat.ui.theme.appFieldColors
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.AddPhotoAlternate

import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import me.lucid.domchat.ui.components.ui.DomChatSlider
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import me.lucid.domchat.ui.components.chat.DomChatInWindowBottomSheet
import me.lucid.domchat.ui.components.chat.DomChatSheetHeader
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.lucid.domchat.R
import me.lucid.domchat.ui.motion.ExpandableContent
import me.lucid.domchat.data.model.InjectionPosition
import me.lucid.domchat.data.model.Lorebook
import me.lucid.domchat.data.model.LorebookActivationType
import me.lucid.domchat.data.model.LorebookEntry
import me.lucid.domchat.data.model.LorebookEntryRole
import me.lucid.domchat.data.model.LorebookSelectiveLogic
import me.lucid.domchat.data.model.ModeAttachment
import me.lucid.domchat.data.model.ModeAttachmentType
import me.lucid.domchat.data.model.Avatar
import me.lucid.domchat.data.model.collectAttachmentFileRefs
import me.lucid.domchat.data.repository.AppStorageRepository
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.components.ui.AutoSaveIndicator
import me.lucid.domchat.ui.components.ui.FormItem
import me.lucid.domchat.ui.components.ui.DebouncedTextField
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.ItemPosition
import me.lucid.domchat.ui.components.ui.PhysicsSwipeToDelete
import me.lucid.domchat.ui.components.ui.Select
import me.lucid.domchat.ui.components.ui.ToastAction
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.utils.OwnedFileDirectory
import me.lucid.domchat.utils.getFileNameFromUri
import me.lucid.domchat.utils.getFileMimeType
import me.lucid.domchat.utils.importOwnedFile
import me.lucid.domchat.utils.importOwnedFiles
import me.lucid.domchat.utils.LorebookExportImport
import me.lucid.domchat.utils.plus
import androidx.activity.result.contract.ActivityResultContracts
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlinx.coroutines.launch
import me.lucid.domchat.data.ai.rag.EmbeddingService
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

@Composable
fun SettingLorebookDetailPage(
    id: String,
    scrollToEntryId: String? = null,
    vm: SettingVM = koinViewModel()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lorebook = settings.lorebooks.find { it.id.toString() == id }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val haptics = rememberPremiumHaptics()
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val embeddingService: EmbeddingService = koinInject()
    val scope = rememberCoroutineScope()
    
    var showAddEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<LorebookEntry?>(null) }
    var showEditLorebookSheet by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf("") }
    var pendingExportContent by remember { mutableStateOf("") }
    var showAssistantToggleSheet by remember { mutableStateOf(false) }
    
    // Search state
    var searchQuery by remember { mutableStateOf("") }
    
    // Filter entries based on search query (name and keywords only)
    val filteredEntries = remember(lorebook?.entries, searchQuery) {
        val entries = lorebook?.entries ?: emptyList()
        if (searchQuery.isBlank()) {
            entries
        } else {
            entries.filter { entry ->
                entry.name.contains(searchQuery, ignoreCase = true) ||
                entry.keywords.any { it.contains(searchQuery, ignoreCase = true) }
            }
        }
    }
    val isFiltering = searchQuery.isNotBlank()
    
    // Track drag state for neighbor offset
    var draggingIndex by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isUnlocked by remember { mutableStateOf(false) }
    var neighborsUnlocked by remember { mutableStateOf(false) }

    if (dragOffset == 0f && neighborsUnlocked) {
        neighborsUnlocked = false
    }
    
    // Scroll to specific entry if requested
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    LaunchedEffect(scrollToEntryId, lorebook) {
        if (scrollToEntryId != null && lorebook != null) {
            val entryIndex = lorebook.entries.indexOfFirst { it.id.toString() == scrollToEntryId }
            if (entryIndex >= 0) {
                // Collapse the top bar to give more space
                if (scrollBehavior.state.heightOffsetLimit != -Float.MAX_VALUE) {
                    scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
                }
                
                // Calculate offset to center the item (approximate)
                // We want the item effectively in the middle of the screen
                // scrollToItem's offset is "pixels from start of viewport"
                // So we use a negative offset to push the item down
                val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
                val targetOffset = -(screenHeightPx / 2.5f).toInt() // Slightly above center usually looks better
                
                // +1 for header item
                lazyListState.animateScrollToItem(entryIndex + 1, scrollOffset = targetOffset)
            }
        }
    }
    
    // Export file launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { 
                    it.write(pendingExportContent.toByteArray())
                }
                haptics.perform(HapticPattern.Success)
                toaster.show(context.getString(R.string.lorebook_export_success))
            } catch (e: Exception) {
                haptics.perform(HapticPattern.Error)
                toaster.show(context.getString(R.string.lorebook_export_error))
            }
            pendingExportContent = ""
            pendingExportFormat = ""
        }
    }
    
    if (lorebook == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.lorebook_detail_not_found))
        }
        return
    }
    val canDelete = true
    
    fun updateLorebook(updated: Lorebook) {
        vm.updateSettings(settings.copy(
            lorebooks = settings.lorebooks.map {
                if (it.id == lorebook.id) updated else it
            }
        ))
    }
    
    fun exportLorebook(format: String) {
        val content = when (format) {
            "domchat", "lastchat" -> LorebookExportImport.exportToDomChatFormat(lorebook, context)
            "tavern" -> LorebookExportImport.exportToTavernFormat(lorebook)
            "sillytavern" -> LorebookExportImport.exportToSillyTavernFormat(lorebook)
            else -> LorebookExportImport.exportToDomChatFormat(lorebook, context)
        }
        pendingExportContent = content
        pendingExportFormat = format
        exportLauncher.launch(LorebookExportImport.getSuggestedFileName(lorebook, format))
    }
    
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (isFiltering) {
            return@rememberReorderableLazyListState
        }
        val fromIndex = from.index - 1
        val toIndex = to.index - 1
        if (fromIndex !in lorebook.entries.indices || toIndex !in 0..lorebook.entries.size) {
            return@rememberReorderableLazyListState
        }
        val newEntries = lorebook.entries.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
        updateLorebook(lorebook.copy(entries = newEntries))
        haptics.perform(HapticPattern.Pop)
    }
    
    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = lorebook.name.ifEmpty { stringResource(R.string.lorebooks_page_unnamed) },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    IconButton(
                        onClick = {
                            showEditLorebookSheet = true
                            haptics.perform(HapticPattern.Tick)
                        }
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit))
                    }
                    Box {
                        IconButton(
                            onClick = {
                                haptics.perform(HapticPattern.Tick)
                                showExportMenu = true
                            }
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = stringResource(R.string.export_label))
                        }
                        val isDark = LocalDarkMode.current
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = Color(0xFF000000),
                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_format_aetherchat)) },
                                onClick = {
                                    showExportMenu = false
                                    exportLorebook("aetherchat")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_format_sillytavern)) },
                                onClick = {
                                    showExportMenu = false
                                    exportLorebook("sillytavern")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_format_tavern)) },
                                onClick = {
                                    showExportMenu = false
                                    exportLorebook("tavern")
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Toggle assistants FAB - same size as Add, dark glass pill
                FloatingActionButton(
                    onClick = { 
                        showAssistantToggleSheet = true
                        haptics.perform(HapticPattern.Tick)
                    },
                    shape = CircleShape,
                    containerColor = Color(0xFF000000),
                    contentColor = Color.White,
                    modifier = Modifier.border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.ToggleOn,
                        contentDescription = stringResource(R.string.lorebook_toggle_assistants),
                        tint = Color.White
                    )
                }
                
                // Main FAB for add entry
                FloatingActionButton(
                    onClick = { 
                        showAddEntrySheet = true
                        haptics.perform(HapticPattern.Pop)
                    },
                    shape = CircleShape,
                    containerColor = Color(0xFF000000),
                    contentColor = Color.White,
                    modifier = Modifier.border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add), tint = Color.White)
                }
            }
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { contentPadding ->
        val canScrollBackward by remember { derivedStateOf { lazyListState.canScrollBackward } }
        val topFadeProgress by animateFloatAsState(
            targetValue = if (canScrollBackward) 1f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "lorebook_detail_top_fade",
        )
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = lazyListState, topInsetDp = contentPadding.calculateTopPadding())
                .fadeEdges(topProgress = topFadeProgress, fadeHeight = 96f)
                .consumeWindowInsets(contentPadding),
            state = lazyListState,
            contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 14.dp) + PaddingValues(bottom = 144.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Lorebook description & search bar with generous breathing room
            item(key = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (lorebook.description.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF000000),
                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = lorebook.description,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 20.sp,
                                color = Color.White.copy(alpha = 0.72f),
                                textAlign = TextAlign.Start,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                    // Search bar
                    if (lorebook.entries.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.lorebook_search_entries_placeholder)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(me.lucid.domchat.ui.theme.AppShapes.SearchField)
                                .border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SearchField),
                            shape = me.lucid.domchat.ui.theme.AppShapes.SearchField,
                            singleLine = true,
                            colors = appFieldColors(),
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.clear_search)
                                        )
                                    }
                                }
                            } else null
                        )
                    }
                }
            }
            
            if (lorebook.entries.isEmpty()) {
                item(key = "empty") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF000000),
                        ),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                        shape = AppShapes.CardLarge
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lorebook_detail_no_entries),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.lorebook_detail_add_entry_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredEntries,
                    key = { _, entry -> entry.id }
                ) { index, entry ->
                    val position = when {
                        filteredEntries.size == 1 -> ItemPosition.ONLY
                        index == 0 -> ItemPosition.FIRST
                        index == filteredEntries.lastIndex -> ItemPosition.LAST
                        else -> ItemPosition.MIDDLE
                    }
                    
                    val thresholdPx = with(density) { 35.dp.toPx() }
                    if (draggingIndex >= 0 && !neighborsUnlocked && kotlin.math.abs(dragOffset) >= thresholdPx) {
                        neighborsUnlocked = true
                    }

                    val shouldNeighborFollow = draggingIndex >= 0 &&
                        draggingIndex != index &&
                        !isUnlocked &&
                        !neighborsUnlocked

                    val neighborOffset = if (shouldNeighborFollow) {
                        when (kotlin.math.abs(index - draggingIndex)) {
                            1 -> dragOffset * 0.35f
                            2 -> dragOffset * 0.12f
                            else -> 0f
                        }
                    } else {
                        0f
                    }

                    ReorderableItem(
                        state = reorderableState, 
                        key = entry.id
                    ) { isDragging ->
                        androidx.compose.runtime.key(canDelete) {
                            PhysicsSwipeToDelete(
                                position = position,
                                deleteEnabled = canDelete,
                                neighborOffset = neighborOffset,
                                onDragProgress = { offset, unlocked ->
                                    draggingIndex = index
                                    dragOffset = offset
                                    isUnlocked = unlocked
                                },
                                onDragEnd = {
                                    if (draggingIndex == index) {
                                        draggingIndex = -1
                                        dragOffset = 0f
                                    }
                                },
                                onDelete = {
                                    val deletedEntry = entry
                                    val cleanupKey = "lorebook-entry:${deletedEntry.id}"
                                    updateLorebook(lorebook.copy(
                                        entries = lorebook.entries.filter { it.id != entry.id }
                                    ))
                                    vm.cleanupFilesIfUnreferenced(
                                        fileRefs = deletedEntry.collectAttachmentFileRefs(),
                                        delayMs = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
                                        cleanupKey = cleanupKey,
                                    )
                                    toaster.show(
                                        message = context.getString(R.string.lorebook_entry_deleted, entry.name.ifEmpty { context.getString(R.string.lorebook_entry_unnamed) }),
                                        duration = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
                                        action = ToastAction(
                                            label = context.getString(R.string.undo),
                                            onClick = {
                                                vm.cancelUnreferencedFileCleanup(cleanupKey)
                                                updateLorebook(lorebook.copy(
                                                    entries = lorebook.entries.toMutableList().apply {
                                                        add(index.coerceAtMost(size), deletedEntry)
                                                    }
                                                ))
                                            }
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .scale(if (isDragging) 0.95f else 1f)
                                    .fillMaxWidth()
                            ) { _ ->
                                EntryCard(
                                    entry = entry,
                                    priority = (lorebook.entries.indexOf(entry) + 1),
                                    onEdit = {
                                        haptics.perform(HapticPattern.Pop)
                                        editingEntry = entry
                                    },
                                    dragHandle = {
                                        if (!isFiltering) {
                                            IconButton(
                                                onClick = {},
                                                modifier = Modifier.longPressDraggableHandle(
                                                    onDragStarted = {
                                                        haptics.perform(HapticPattern.Pop)
                                                    },
                                                    onDragStopped = {
                                                        haptics.perform(HapticPattern.Thud)
                                                    }
                                                )
                                            ) {
                                                Icon(Icons.Rounded.DragIndicator, contentDescription = null)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge(
            modifier = Modifier.align(Alignment.BottomCenter),
            height = 104.dp,
            fromTop = false,
        )
        }
    }

    // Add/Edit Entry Sheet
    if (showAddEntrySheet || editingEntry != null) {
        EntryEditorSheet(
            entry = editingEntry,
            onDismiss = { discardedFileRefs ->
                vm.cleanupFilesIfUnreferenced(discardedFileRefs)
                showAddEntrySheet = false
                editingEntry = null
            },
            onDelete = editingEntry?.let { targetEntry ->
                {
                    val idx = lorebook.entries.indexOfFirst { it.id == targetEntry.id }.coerceAtLeast(0)
                    val cleanupKey = "lorebook-entry:${targetEntry.id}"
                    updateLorebook(lorebook.copy(entries = lorebook.entries.filter { it.id != targetEntry.id }))
                    vm.cleanupFilesIfUnreferenced(
                        fileRefs = targetEntry.collectAttachmentFileRefs(),
                        delayMs = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
                        cleanupKey = cleanupKey,
                    )
                    showAddEntrySheet = false
                    editingEntry = null
                    toaster.show(
                        message = context.getString(R.string.lorebook_entry_deleted, targetEntry.name.ifEmpty { context.getString(R.string.lorebook_entry_unnamed) }),
                        duration = me.lucid.domchat.data.deletion.DESTRUCTIVE_UNDO_WINDOW_MS,
                        action = ToastAction(
                            label = context.getString(R.string.undo),
                            onClick = {
                                vm.cancelUnreferencedFileCleanup(cleanupKey)
                                updateLorebook(lorebook.copy(
                                    entries = lorebook.entries.toMutableList().apply {
                                        add(idx.coerceAtMost(size), targetEntry)
                                    }
                                ))
                            }
                        )
                    )
                }
            },
            onSave = { savedEntry ->
                // Capture editing state before async work
                val wasEditing = editingEntry != null
                val currentLorebook = lorebook
                val originalEntry = editingEntry
                
                // Generate embedding for RAG entries
                scope.launch {
                    val finalEntry = if (savedEntry.activationType == LorebookActivationType.RAG && savedEntry.prompt.isNotBlank()) {
                        try {
                            val embeddingResult = embeddingService.embedWithModelId(savedEntry.prompt)
                            savedEntry.copy(
                                embedding = embeddingResult.embeddings.firstOrNull(),
                                hasEmbedding = true,
                                embeddingModelId = embeddingResult.modelId
                            )
                        } catch (e: Exception) {
                            android.util.Log.w("LorebookDetail", "Failed to generate embedding", e)
                            toaster.show(
                                context.getString(R.string.lorebook_embedding_failed, e.message ?: ""),
                                me.lucid.domchat.ui.components.ui.ToastType.Error
                            )
                            savedEntry.copy(hasEmbedding = false)
                        }
                    } else {
                        savedEntry.copy(embedding = null, hasEmbedding = false, embeddingModelId = null)
                    }
                    
                    if (wasEditing) {
                        val updatedEntries = currentLorebook.entries.map {
                            if (it.id == finalEntry.id) finalEntry else it
                        }
                        updateLorebook(currentLorebook.copy(entries = updatedEntries))
                        vm.cleanupFilesIfUnreferenced(
                            originalEntry
                                ?.attachments
                                .orEmpty()
                                .map { attachment -> attachment.url }
                                .filter { url -> finalEntry.attachments.none { it.url == url } }
                        )
                    } else {
                        updateLorebook(currentLorebook.copy(entries = currentLorebook.entries + finalEntry))
                    }
                }
                showAddEntrySheet = false
                editingEntry = null
            },
            onAutoSave = { savedEntry ->
                val currentLorebook = lorebook
                scope.launch {
                    val finalEntry = if (savedEntry.activationType == LorebookActivationType.RAG && savedEntry.prompt.isNotBlank()) {
                        try {
                            val embeddingResult = embeddingService.embedWithModelId(savedEntry.prompt)
                            savedEntry.copy(
                                embedding = embeddingResult.embeddings.firstOrNull(),
                                hasEmbedding = true,
                                embeddingModelId = embeddingResult.modelId
                            )
                        } catch (e: Exception) {
                            android.util.Log.w("LorebookDetail", "Failed to generate embedding", e)
                            savedEntry.copy(hasEmbedding = false)
                        }
                    } else {
                        savedEntry.copy(embedding = null, hasEmbedding = false, embeddingModelId = null)
                    }
                    
                    val updatedEntries = currentLorebook.entries.map {
                        if (it.id == finalEntry.id) finalEntry else it
                    }
                    updateLorebook(currentLorebook.copy(entries = updatedEntries))
                }
            }
        )
    }
    
    // Edit Lorebook Sheet
    if (showEditLorebookSheet) {
        LorebookEditorSheet(
            lorebook = lorebook,
            onDismiss = { discardedFileRefs ->
                vm.cleanupFilesIfUnreferenced(discardedFileRefs)
                showEditLorebookSheet = false
            },
            onSave = { updated ->
                updateLorebook(updated)
                val previousCoverUrl = (lorebook.cover as? Avatar.Image)?.url
                val updatedCoverUrl = (updated.cover as? Avatar.Image)?.url
                if (previousCoverUrl != null && previousCoverUrl != updatedCoverUrl) {
                    vm.cleanupFilesIfUnreferenced(listOf(previousCoverUrl))
                }
                showEditLorebookSheet = false
            },
            onAutoSave = { updated ->
                updateLorebook(updated)
            }
        )
    }
    
    // Assistant Toggle Sheet
    if (showAssistantToggleSheet) {
        AssistantLorebookToggleSheet(
            lorebook = lorebook,
            assistants = settings.assistants,
            onUpdateAssistant = { assistant ->
                vm.updateSettings(settings.copy(
                    assistants = settings.assistants.map { 
                        if (it.id == assistant.id) assistant else it 
                    }
                ))
            },
            onDismiss = { showAssistantToggleSheet = false }
        )
    }
}

@Composable
private fun EntryCard(
    entry: LorebookEntry,
    priority: Int,
    onEdit: () -> Unit,
    dragHandle: @Composable () -> Unit
) {
    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF000000)
        ),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
        shape = AppShapes.CardLarge
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Leading Content (Number badge: pure black + glassy border + white text)
            Surface(
                shape = CircleShape,
                color = Color(0xFF000000),
                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                modifier = Modifier.size(30.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = priority.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Middle Content (Text)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = entry.name.ifEmpty { stringResource(R.string.lorebook_entry_unnamed) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.prompt.take(50) + if (entry.prompt.length > 50) "..." else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1
                )
                Text(
                    text = when (entry.activationType) {
                        LorebookActivationType.ALWAYS -> stringResource(R.string.activation_always)
                        LorebookActivationType.KEYWORDS -> stringResource(R.string.activation_keywords_with_count, entry.keywords.size)
                        LorebookActivationType.RAG -> stringResource(R.string.activation_rag)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Trailing Content (Drag Handle)
            dragHandle()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryEditorSheet(
    entry: LorebookEntry?,
    onDismiss: (List<String>) -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (LorebookEntry) -> Unit,
    onAutoSave: ((LorebookEntry) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    val appStorageRepository: AppStorageRepository = koinInject()

    val entryId by remember { mutableStateOf(entry?.id) }

    var name by remember { mutableStateOf(entry?.name ?: "") }
    var prompt by remember { mutableStateOf(entry?.prompt ?: "") }
    var activationType by remember { mutableStateOf(entry?.activationType ?: LorebookActivationType.KEYWORDS) }
    var keywords by remember { mutableStateOf(entry?.keywords?.joinToString(", ") ?: "") }
    var secondaryKeywords by remember { mutableStateOf(entry?.secondaryKeywords?.joinToString(", ") ?: "") }
    var selectiveLogic by remember { mutableStateOf(entry?.selectiveLogic ?: LorebookSelectiveLogic.AND_ANY) }
    var caseSensitive by remember { mutableStateOf(entry?.caseSensitive ?: false) }
    var matchWholeWords by remember { mutableStateOf(entry?.matchWholeWords ?: false) }
    var useRegex by remember { mutableStateOf(entry?.useRegex ?: false) }
    var scanDepth by remember { mutableStateOf(entry?.scanDepth ?: 10) }
    var tokenBudget by remember { mutableStateOf(entry?.tokenBudget ?: 1000) }
    var injectionPosition by remember {
        mutableStateOf(entry?.injectionPosition ?: InjectionPosition.AFTER_SYSTEM)
    }
    var depth by remember { mutableStateOf(entry?.depth ?: 4) }
    var role by remember { mutableStateOf(entry?.role ?: LorebookEntryRole.SYSTEM) }
    var insertionOrder by remember { mutableStateOf(entry?.insertionOrder ?: 100) }
    var probability by remember { mutableStateOf(entry?.probability ?: 100) }
    var sticky by remember { mutableStateOf(entry?.sticky ?: 0) }
    var cooldown by remember { mutableStateOf(entry?.cooldown ?: 0) }
    var delay by remember { mutableStateOf(entry?.delay ?: 0) }
    var excludeRecursion by remember { mutableStateOf(entry?.excludeRecursion ?: false) }
    var preventRecursion by remember { mutableStateOf(entry?.preventRecursion ?: false) }
    var delayUntilRecursion by remember { mutableStateOf(entry?.delayUntilRecursion ?: false) }
    var showAdvancedSt by remember {
        mutableStateOf(
            (entry?.secondaryKeywords?.isNotEmpty() == true) ||
                (entry?.probability ?: 100) < 100 ||
                (entry?.sticky ?: 0) > 0 ||
                (entry?.cooldown ?: 0) > 0 ||
                (entry?.delay ?: 0) > 0 ||
                (entry?.excludeRecursion == true) ||
                (entry?.preventRecursion == true) ||
                (entry?.delayUntilRecursion == true)
        )
    }

    var attachments by remember { mutableStateOf(entry?.attachments ?: emptyList()) }
    var namePending by remember { mutableStateOf(false) }
    var promptPending by remember { mutableStateOf(false) }
    var keywordsPending by remember { mutableStateOf(false) }
    var scanDepthPending by remember { mutableStateOf(false) }
    val isAutoSaving = entry != null && (namePending || promptPending || keywordsPending || scanDepthPending)
    val initialAttachmentUrls = remember(entry) {
        entry?.attachments?.map { attachment -> attachment.url }?.toSet().orEmpty()
    }

    fun buildCurrentEntry(
        currentName: String = name,
        currentPrompt: String = prompt,
        currentKeywords: String = keywords,
        currentSecondaryKeywords: String = secondaryKeywords,
        currentScanDepth: Int = scanDepth,
        currentTokenBudget: Int = tokenBudget,
        currentDepth: Int = depth,
        currentOrder: Int = insertionOrder,
    ): LorebookEntry {
        return (entry ?: LorebookEntry(id = entryId ?: kotlin.uuid.Uuid.random())).copy(
            id = entryId ?: kotlin.uuid.Uuid.random(),
            name = currentName,
            prompt = currentPrompt,
            activationType = activationType,
            keywords = currentKeywords.split(",").map { it.trim() }.filter { it.isNotBlank() },
            secondaryKeywords = currentSecondaryKeywords.split(",").map { it.trim() }.filter { it.isNotBlank() },
            selectiveLogic = selectiveLogic,
            caseSensitive = caseSensitive,
            matchWholeWords = matchWholeWords,
            useRegex = useRegex,
            scanDepth = currentScanDepth.coerceAtLeast(1),
            tokenBudget = currentTokenBudget.coerceAtLeast(0),
            injectionPosition = injectionPosition,
            depth = currentDepth.coerceAtLeast(0),
            role = role,
            insertionOrder = currentOrder,
            probability = probability.coerceIn(0, 100),
            sticky = sticky.coerceAtLeast(0),
            cooldown = cooldown.coerceAtLeast(0),
            delay = delay.coerceAtLeast(0),
            excludeRecursion = excludeRecursion,
            preventRecursion = preventRecursion,
            delayUntilRecursion = delayUntilRecursion,
            attachments = attachments
        )
    }

    fun cleanupUnsavedAttachments(urls: Collection<String>) {
        if (urls.isEmpty()) return
        scope.launch {
            appStorageRepository.deleteFilesIfUnreferenced(urls)
        }
    }

    fun currentDiscardedAttachmentUrls(): List<String> {
        return attachments.map { attachment -> attachment.url }
            .filter { url -> url !in initialAttachmentUrls }
    }

    fun dismissEditor() {
        onDismiss(currentDiscardedAttachmentUrls())
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val savedUris = context.importOwnedFiles(
                    uris = uris,
                    directory = OwnedFileDirectory.LOREBOOK_ATTACHMENT,
                )
                val newAttachments = savedUris.mapIndexed { index, uri ->
                    val originalUri = uris.getOrNull(index)
                    val fileName = originalUri?.let { context.getFileNameFromUri(it) } ?: "image"
                    val mime = originalUri?.let { context.getFileMimeType(it) } ?: "image/*"
                    val type = when {
                        mime.startsWith("video/") -> ModeAttachmentType.VIDEO
                        else -> ModeAttachmentType.IMAGE
                    }
                    ModeAttachment(
                        url = uri.toString(),
                        type = type,
                        fileName = fileName,
                        mime = mime
                    )
                }
                attachments = attachments + newAttachments
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val savedUris = context.importOwnedFiles(
                    uris = uris,
                    directory = OwnedFileDirectory.LOREBOOK_ATTACHMENT,
                )
                val newAttachments = savedUris.mapIndexed { index, uri ->
                    val originalUri = uris.getOrNull(index)
                    val fileName = originalUri?.let { context.getFileNameFromUri(it) } ?: "file"
                    val mime = originalUri?.let { context.getFileMimeType(it) } ?: "application/octet-stream"
                    val type = when {
                        mime.startsWith("audio/") -> ModeAttachmentType.AUDIO
                        else -> ModeAttachmentType.DOCUMENT
                    }
                    ModeAttachment(
                        url = uri.toString(),
                        type = type,
                        fileName = fileName,
                        mime = mime
                    )
                }
                attachments = attachments + newAttachments
            }
        }
    }

    val pureBlack = Color(0xFF000000)
    val deleteRed = Color(0xFFE53935)
    val btnShape = RoundedCornerShape(12.dp)
    val fieldShape = RoundedCornerShape(14.dp)
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val maxSheetHeight = with(density) { configuration.screenHeightDp.dp * 0.84f }
    val scrollState = rememberScrollState()
    val canScrollUp by remember { derivedStateOf { scrollState.value > 0 } }
    val canScrollDown by remember { derivedStateOf { scrollState.value < scrollState.maxValue } }

    me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur()
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = { dismissEditor() },
        shape = AppShapes.SettingBottomSheet,
        containerColor = pureBlack,
        maxHeight = maxSheetHeight,
        modifier = Modifier.imePadding(),
        dragHandle = {
            me.lucid.domchat.ui.components.chat.DomChatSheetDragHandle()
        },
    ) {
        me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 16.dp),
        ) {
            // Fixed Header (DomChatSheetHeader already provides its own subtle bottom separator)
            DomChatSheetHeader(
                title = stringResource(
                    if (entry != null) R.string.lorebook_entry_edit
                    else R.string.lorebook_entry_add
                ),
                badge = { AutoSaveIndicator(visible = isAutoSaving) },
                onCloseClick = { dismissEditor() },
            )

            // Faded Scrollable Body with smooth top & bottom chin gradients
            val topFadeAlpha by animateFloatAsState(if (canScrollUp) 1f else 0f, tween(180), label = "entry_top_fade")
            val bottomFadeAlpha by animateFloatAsState(if (canScrollDown) 1f else 0f, tween(180), label = "entry_bottom_fade")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fadeEdges(
                            topProgress = { topFadeAlpha },
                            bottomProgress = { bottomFadeAlpha },
                            fadeHeight = 84f,
                            edgeColor = Color(0xFF000000),
                        )
                        .verticalScroll(scrollState)
                        .padding(top = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                FormItem(
                    label = { Text(stringResource(R.string.lorebook_entry_name), color = Color.White.copy(alpha = 0.72f)) }
                ) {
                    DebouncedTextField(
                        value = name,
                        onValueChange = { newVal ->
                            name = newVal
                            if (entry != null && newVal.isNotBlank()) {
                                onAutoSave?.invoke(buildCurrentEntry(currentName = newVal))
                            }
                        },
                        stateKey = "entry_name_${entry?.id ?: "new"}",
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                        placeholder = stringResource(R.string.lorebook_entry_name_placeholder),
                        onPendingChange = { namePending = it },
                    )
                }

                FormItem(
                    label = { Text(stringResource(R.string.lorebook_entry_prompt), color = Color.White.copy(alpha = 0.72f)) }
                ) {
                    DebouncedTextField(
                        value = prompt,
                        onValueChange = { newVal ->
                            prompt = newVal
                            if (entry != null && newVal.isNotBlank()) {
                                onAutoSave?.invoke(buildCurrentEntry(currentPrompt = newVal))
                            }
                        },
                        stateKey = "entry_prompt_${entry?.id ?: "new"}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 180.dp),
                        keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                        placeholder = stringResource(R.string.lorebook_entry_prompt_placeholder),
                        onPendingChange = { promptPending = it },
                    )
                }

                // Activation Mode (zero-grey pure black segmented selector)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.lorebook_entry_activation_type),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = pureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            listOf(
                                LorebookActivationType.KEYWORDS to "Keywords",
                                LorebookActivationType.ALWAYS to "Always",
                                LorebookActivationType.RAG to "RAG",
                            ).forEach { (type, label) ->
                                val selected = activationType == type
                                val pillShape = RoundedCornerShape(11.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(pillShape)
                                        .background(if (selected) pureBlack else Color.Transparent)
                                        .then(
                                            if (selected) Modifier.border(1.dp, LiquidGlassTokens.SpecularBorderBrush, pillShape)
                                            else Modifier
                                        )
                                        .clickable {
                                            haptics.perform(HapticPattern.Pop)
                                            activationType = type
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                                    )
                                }
                            }
                        }
                    }
                }

                ExpandableContent(visible = activationType == LorebookActivationType.KEYWORDS) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = pureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FormItem(
                                label = { Text(stringResource(R.string.lorebook_entry_keywords), color = Color.White.copy(alpha = 0.72f)) }
                            ) {
                                DebouncedTextField(
                                    value = keywords,
                                    onValueChange = { newVal ->
                                        keywords = newVal
                                        if (entry != null) {
                                            onAutoSave?.invoke(buildCurrentEntry(currentKeywords = newVal))
                                        }
                                    },
                                    stateKey = "entry_keywords_${entry?.id ?: "new"}",
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = stringResource(R.string.lorebook_entry_keywords_placeholder),
                                    onPendingChange = { keywordsPending = it },
                                )
                            }

                            LorebookToggleRow(
                                title = "Match Whole Words",
                                subtitle = "Prevents partial substring false triggers",
                                checked = matchWholeWords,
                                onCheckedChange = { matchWholeWords = it },
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                            LorebookToggleRow(
                                title = stringResource(R.string.lorebook_entry_case_sensitive),
                                subtitle = "Require exact uppercase/lowercase match",
                                checked = caseSensitive,
                                onCheckedChange = { caseSensitive = it },
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                            LorebookToggleRow(
                                title = stringResource(R.string.lorebook_entry_use_regex),
                                subtitle = "Evaluate keywords as regular expressions",
                                checked = useRegex,
                                onCheckedChange = { useRegex = it },
                            )
                        }
                    }
                }

                // Injection Position + AT_DEPTH depth input + Role
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = pureBlack,
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.lorebook_entry_injection_position),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                listOf(
                                    InjectionPosition.BEFORE_SYSTEM to stringResource(R.string.injection_position_before_system),
                                    InjectionPosition.AFTER_SYSTEM to stringResource(R.string.injection_position_after_system),
                                    InjectionPosition.TOP_OF_CHAT to stringResource(R.string.injection_position_top_of_chat),
                                    InjectionPosition.BEFORE_LATEST to stringResource(R.string.injection_position_before_latest),
                                    InjectionPosition.AT_DEPTH to stringResource(R.string.injection_position_at_depth),
                                ).forEach { (pos, label) ->
                                    val selected = injectionPosition == pos
                                    Surface(
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            injectionPosition = pos
                                        },
                                        shape = btnShape,
                                        color = pureBlack,
                                        border = BorderStroke(
                                            width = if (selected) 1.dp else 0.5.dp,
                                            brush = if (selected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                        ),
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }

                        ExpandableContent(visible = injectionPosition == InjectionPosition.AT_DEPTH) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = depth.toString(),
                                    onValueChange = { raw ->
                                        depth = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 999) ?: 0
                                    },
                                    label = { Text("Injection Depth (0 = very end)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = fieldShape,
                                    colors = appFieldColors(),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        text = "Message Role",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                    Surface(
                                        shape = btnShape,
                                        color = pureBlack,
                                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            listOf(
                                                LorebookEntryRole.SYSTEM to "System",
                                                LorebookEntryRole.USER to "User",
                                                LorebookEntryRole.ASSISTANT to "Assistant",
                                            ).forEach { (r, label) ->
                                                val sel = role == r
                                                val rShape = RoundedCornerShape(9.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(rShape)
                                                        .background(if (sel) pureBlack else Color.Transparent)
                                                        .then(
                                                            if (sel) Modifier.border(1.dp, LiquidGlassTokens.SpecularBorderBrush, rShape)
                                                            else Modifier
                                                        )
                                                        .clickable {
                                                            haptics.perform(HapticPattern.Pop)
                                                            role = r
                                                        }
                                                        .padding(vertical = 7.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontSize = 12.sp,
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = scanDepth.toString(),
                                onValueChange = { raw ->
                                    val parsed = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 500) ?: 10
                                    scanDepth = parsed
                                    if (entry != null) onAutoSave?.invoke(buildCurrentEntry(currentScanDepth = parsed))
                                },
                                label = { Text("Scan Depth") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = fieldShape,
                                colors = appFieldColors(),
                            )
                            OutlinedTextField(
                                value = insertionOrder.toString(),
                                onValueChange = { raw ->
                                    val parsed = raw.filter { it.isDigit() || it == '-' }.toIntOrNull() ?: 100
                                    insertionOrder = parsed
                                },
                                label = { Text("Order") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = fieldShape,
                                colors = appFieldColors(),
                            )
                        }
                    }
                }

                // Token Budget Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = pureBlack,
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LorebookToggleRow(
                            title = "Unlimited Entry Budget",
                            subtitle = if (tokenBudget <= 0) "No token cap for this entry" else "Capped at $tokenBudget tokens",
                            checked = tokenBudget <= 0,
                            onCheckedChange = { unlimited ->
                                tokenBudget = if (unlimited) 0 else 1000
                                if (entry != null) {
                                    onAutoSave?.invoke(buildCurrentEntry(currentTokenBudget = tokenBudget))
                                }
                            },
                        )
                        ExpandableContent(visible = tokenBudget > 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = tokenBudget.toString(),
                                    onValueChange = { newVal ->
                                        val parsed = newVal.filter { it.isDigit() }.toIntOrNull() ?: 1000
                                        tokenBudget = parsed
                                        if (entry != null) {
                                            onAutoSave?.invoke(buildCurrentEntry(currentTokenBudget = parsed))
                                        }
                                    },
                                    label = { Text("Max Tokens") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = fieldShape,
                                    colors = appFieldColors(),
                                )
                                DomChatSlider(
                                    value = tokenBudget.toFloat().coerceIn(0f, 8192f),
                                    onValueChange = { newVal: Float ->
                                        val parsed = newVal.toInt()
                                        tokenBudget = parsed
                                        if (entry != null) {
                                            onAutoSave?.invoke(buildCurrentEntry(currentTokenBudget = parsed))
                                        }
                                    },
                                    valueRange = 0f..8192f,
                                    label = "Token Limit",
                                    valueText = "$tokenBudget tk",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Collapsible Advanced SillyTavern Rules
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = pureBlack,
                    border = BorderStroke(
                        width = if (showAdvancedSt) 1.dp else 0.5.dp,
                        brush = if (showAdvancedSt) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.perform(HapticPattern.Pop)
                                    showAdvancedSt = !showAdvancedSt
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Advanced SillyTavern Rules",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Secondary keys, probability, sticky/cooldown & recursion",
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.54f),
                                )
                            }
                            Icon(
                                imageVector = if (showAdvancedSt) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                            )
                        }

                        ExpandableContent(visible = showAdvancedSt) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                                OutlinedTextField(
                                    value = secondaryKeywords,
                                    onValueChange = { secondaryKeywords = it },
                                    label = { Text("Secondary Keywords (comma-separated)") },
                                    placeholder = { Text("Optional filter keywords") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = fieldShape,
                                    colors = appFieldColors(),
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Selective Logic",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        listOf(
                                            LorebookSelectiveLogic.AND_ANY to "AND ANY",
                                            LorebookSelectiveLogic.AND_ALL to "AND ALL",
                                            LorebookSelectiveLogic.NOT_ANY to "NOT ANY",
                                            LorebookSelectiveLogic.NOT_ALL to "NOT ALL",
                                        ).forEach { (logic, label) ->
                                            val sel = selectiveLogic == logic
                                            Surface(
                                                onClick = {
                                                    haptics.perform(HapticPattern.Pop)
                                                    selectiveLogic = logic
                                                },
                                                shape = btnShape,
                                                color = pureBlack,
                                                border = BorderStroke(
                                                    width = if (sel) 1.dp else 0.5.dp,
                                                    brush = if (sel) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                                ),
                                            ) {
                                                Text(
                                                    text = label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.58f),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Trigger Probability
                                DomChatSlider(
                                    value = probability.toFloat(),
                                    onValueChange = { probability = it.toInt().coerceIn(0, 100) },
                                    valueRange = 0f..100f,
                                    label = "Trigger Probability",
                                    valueText = "$probability%",
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                // Sticky, Cooldown, Delay
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = sticky.toString(),
                                        onValueChange = { sticky = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0 },
                                        label = { Text("Sticky") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = fieldShape,
                                        colors = appFieldColors(),
                                    )
                                    OutlinedTextField(
                                        value = cooldown.toString(),
                                        onValueChange = { cooldown = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0 },
                                        label = { Text("Cooldown") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = fieldShape,
                                        colors = appFieldColors(),
                                    )
                                    OutlinedTextField(
                                        value = delay.toString(),
                                        onValueChange = { delay = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0 },
                                        label = { Text("Delay") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                        shape = fieldShape,
                                        colors = appFieldColors(),
                                    )
                                }

                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                                LorebookToggleRow(
                                    title = "Exclude Recursion",
                                    subtitle = "Cannot be triggered by other lorebook entries",
                                    checked = excludeRecursion,
                                    onCheckedChange = { excludeRecursion = it },
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                                LorebookToggleRow(
                                    title = "Prevent Further Recursion",
                                    subtitle = "This entry's text won't trigger other entries",
                                    checked = preventRecursion,
                                    onCheckedChange = { preventRecursion = it },
                                )
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                                LorebookToggleRow(
                                    title = "Delay Until Recursion",
                                    subtitle = "Only activates during recursion checks",
                                    checked = delayUntilRecursion,
                                    onCheckedChange = { delayUntilRecursion = it },
                                )
                            }
                        }
                    }
                }

                // Attachments section
                FormItem(
                    label = { Text(stringResource(R.string.modes_page_attachments), color = Color.White.copy(alpha = 0.72f)) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (attachments.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                attachments.forEach { attachment ->
                                    LorebookEntryAttachmentItem(
                                        attachment = attachment,
                                        onRemove = {
                                            if (attachment.url !in initialAttachmentUrls) {
                                                cleanupUnsavedAttachments(listOf(attachment.url))
                                            }
                                            attachments = attachments.filter { it != attachment }
                                        }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                shape = btnShape,
                                color = pureBlack,
                                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(stringResource(R.string.modes_page_add_image), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                }
                            }
                            Surface(
                                onClick = { documentPickerLauncher.launch(arrayOf("*/*")) },
                                shape = btnShape,
                                color = pureBlack,
                                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.AttachFile, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(stringResource(R.string.modes_page_add_file), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                }
                            }
                        }
                    }
                }
                }
            }

            // PINNED Footer (always visible without scrolling!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    Surface(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            onDelete()
                        },
                        shape = btnShape,
                        color = deleteRed,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.Delete, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.delete),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { dismissEditor() },
                        shape = btnShape,
                        color = pureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                    Surface(
                        onClick = {
                            if (prompt.isNotBlank()) {
                                haptics.perform(HapticPattern.Success)
                                onSave(buildCurrentEntry())
                            }
                        },
                        enabled = prompt.isNotBlank(),
                        shape = btnShape,
                        color = pureBlack,
                        border = BorderStroke(
                            width = 1.dp,
                            brush = if (prompt.isNotBlank()) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (prompt.isNotBlank()) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LorebookToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = Color.White.copy(alpha = 0.54f),
            )
        }
        Spacer(Modifier.width(10.dp))
        HapticSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun LorebookEditorSheet(
    lorebook: Lorebook,
    onDismiss: (List<String>) -> Unit,
    onSave: (Lorebook) -> Unit,
    onAutoSave: ((Lorebook) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appStorageRepository: AppStorageRepository = koinInject()
    
    var name by remember { mutableStateOf(lorebook.name) }
    var description by remember { mutableStateOf(lorebook.description) }
    var cover by remember { mutableStateOf(lorebook.cover) }
    var tokenBudget by remember { mutableStateOf(lorebook.tokenBudget) }
    var namePending by remember { mutableStateOf(false) }
    var descriptionPending by remember { mutableStateOf(false) }
    val isAutoSaving = namePending || descriptionPending
    val initialCoverUrl = remember(lorebook) {
        (lorebook.cover as? Avatar.Image)?.url
    }

    fun cleanupIfUnsaved(url: String?) {
        if (url.isNullOrBlank() || url == initialCoverUrl) {
            return
        }
        scope.launch {
            appStorageRepository.deleteFilesIfUnreferenced(listOf(url))
        }
    }

    fun discardedCoverRefs(): List<String> {
        val currentCoverUrl = (cover as? Avatar.Image)?.url
        return listOfNotNull(currentCoverUrl?.takeIf { it != initialCoverUrl })
    }

    fun dismissEditor() {
        onDismiss(discardedCoverRefs())
    }
    
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        uri?.let {
            scope.launch {
                val previousUnsavedCoverUrl = (cover as? Avatar.Image)?.url?.takeIf { existing ->
                    existing != initialCoverUrl
                }
                context.importOwnedFile(
                    sourceUri = it,
                    directory = OwnedFileDirectory.LOREBOOK_COVER,
                )?.let { localUri ->
                    cleanupIfUnsaved(previousUnsavedCoverUrl)
                    val newCover = me.lucid.domchat.data.model.Avatar.Image(localUri.toString())
                    cover = newCover
                    onAutoSave?.invoke(lorebook.copy(
                        name = name,
                        description = description,
                        cover = newCover
                    ))
                }
            }
        }
    }
    
    me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val maxSheetHeight = with(density) { configuration.screenHeightDp.dp * 0.75f }
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = { dismissEditor() },
        shape = AppShapes.SettingBottomSheet,
        containerColor = Color(0xFF000000),
        maxHeight = maxSheetHeight,
        modifier = Modifier.imePadding(),
        dragHandle = { me.lucid.domchat.ui.components.chat.DomChatSheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DomChatSheetHeader(
                title = stringResource(R.string.lorebook_edit),
                badge = { AutoSaveIndicator(visible = isAutoSaving) },
                onCloseClick = { dismissEditor() }
            )

            // Cover picker + Name input inline
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cover picker - book-like aspect ratio
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier.size(width = 56.dp, height = 78.dp),
                    onClick = { imagePickerLauncher.launch("image/*") }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (val c = cover) {
                            is me.lucid.domchat.data.model.Avatar.Image -> {
                                coil3.compose.AsyncImage(
                                    model = c.url,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            }
                            is me.lucid.domchat.data.model.Avatar.Emoji -> {
                                Text(text = c.content, fontSize = 28.sp)
                            }
                            else -> {
                                Icon(
                                    androidx.compose.material.icons.Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = Color(0xFFFFFFFF)
                                )
                            }
                        }
                    }
                }
                
                // Name input
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.lorebooks_page_name),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                    DebouncedTextField(
                        value = name,
                        onValueChange = { newVal ->
                            name = newVal
                            if (newVal.isNotBlank()) {
                                onAutoSave?.invoke(lorebook.copy(
                                    name = newVal,
                                    description = description,
                                    cover = cover
                                ))
                            }
                        },
                        stateKey = "lorebook_name_${lorebook.id}",
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                        placeholder = stringResource(R.string.lorebooks_page_name_placeholder),
                        onPendingChange = { namePending = it },
                    )
                }
            }

            FormItem(
                label = { Text(stringResource(R.string.lorebooks_page_description)) }
            ) {
                DebouncedTextField(
                    value = description,
                    onValueChange = { newVal ->
                        description = newVal
                        onAutoSave?.invoke(lorebook.copy(
                            name = name,
                            description = newVal,
                            cover = cover
                        ))
                    },
                    stateKey = "lorebook_desc_${lorebook.id}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                    placeholder = stringResource(R.string.lorebooks_page_description_placeholder),
                    onPendingChange = { descriptionPending = it },
                )
            }

            FormItem(
                label = { Text("Total Token Budget") }
            ) {
                DomChatSlider(
                    value = tokenBudget.coerceIn(512, 16384).toFloat(),
                    onValueChange = { newVal: Float ->
                        val parsed = newVal.toInt()
                        tokenBudget = parsed
                        onAutoSave?.invoke(lorebook.copy(
                            name = name,
                            description = description,
                            cover = cover,
                            tokenBudget = parsed
                        ))
                    },
                    valueRange = 512f..16384f,
                    label = "Total Token Budget",
                    valueText = if (tokenBudget <= 0) "Unlimited" else "$tokenBudget tokens",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { dismissEditor() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF000000),
                        contentColor = Color(0xFFA6A6A6)
                    ),
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(lorebook.copy(
                            name = name,
                            description = description,
                            cover = cover,
                            tokenBudget = tokenBudget
                        ))
                    },
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF000000),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
private fun LorebookEntryAttachmentItem(
    attachment: ModeAttachment,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier.size(80.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            color = Color(0xFF000000),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when (attachment.type) {
                    ModeAttachmentType.IMAGE -> {
                        coil3.compose.AsyncImage(
                            model = attachment.url,
                            contentDescription = attachment.fileName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }
                    ModeAttachmentType.VIDEO -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = Color.White
                            )
                            Text(
                                text = attachment.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                    ModeAttachmentType.AUDIO -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = Color.White
                            )
                            Text(
                                text = attachment.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                    ModeAttachmentType.DOCUMENT -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.AttachFile,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = Color.White
                            )
                            Text(
                                text = attachment.fileName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        
        // Remove button
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            modifier = Modifier
                .size(20.dp)
                .clickable { onRemove() }
                .align(Alignment.TopEnd)
                .background(Color.White.copy(alpha = 0.65f), CircleShape),
            tint = Color.Black
        )
    }
}

@Composable
private fun AssistantLorebookToggleSheet(
    lorebook: Lorebook,
    assistants: List<me.lucid.domchat.data.model.Assistant>,
    onUpdateAssistant: (me.lucid.domchat.data.model.Assistant) -> Unit,
    onDismiss: () -> Unit
) {
    val cornerRadius = 28.dp
    val smallCorner = 8.dp
    val isDarkMode = LocalDarkMode.current
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = onDismiss,
        shape = AppShapes.SettingBottomSheet,
        containerColor = Color(0xFF000000),
        modifier = Modifier.imePadding(),
        dragHandle = {
            me.lucid.domchat.ui.components.chat.DomChatSheetDragHandle()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DomChatSheetHeader(
                title = lorebook.name.ifEmpty { stringResource(R.string.lorebooks_page_unnamed) },
                onCloseClick = onDismiss
            )

            assistants.forEachIndexed { index, assistant ->
                val isEnabled = assistant.enabledLorebookIds.contains(lorebook.id)
                
                // Calculate position for connected card styling
                val position = when {
                    assistants.size == 1 -> ItemPosition.ONLY
                    index == 0 -> ItemPosition.FIRST
                    index == assistants.lastIndex -> ItemPosition.LAST
                    else -> ItemPosition.MIDDLE
                }
                
                // Calculate shape based on position (grouped cards)
                val shape = when (position) {
                    ItemPosition.ONLY -> androidx.compose.foundation.shape.RoundedCornerShape(cornerRadius)
                    ItemPosition.FIRST -> androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = cornerRadius, topEnd = cornerRadius,
                        bottomStart = smallCorner, bottomEnd = smallCorner
                    )
                    ItemPosition.MIDDLE -> androidx.compose.foundation.shape.RoundedCornerShape(smallCorner)
                    ItemPosition.LAST -> androidx.compose.foundation.shape.RoundedCornerShape(
                        topStart = smallCorner, topEnd = smallCorner,
                        bottomStart = cornerRadius, bottomEnd = cornerRadius
                    )
                }
                
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF000000)
                    ),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle),
                    shape = shape
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Assistant avatar
                        me.lucid.domchat.ui.components.ui.UIAvatar(
                            name = assistant.name,
                            value = assistant.avatar,
                            modifier = Modifier.size(40.dp)
                        )

                        Text(
                            text = assistant.name.ifEmpty { "Character" },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        HapticSwitch(
                            checked = isEnabled,
                            onCheckedChange = { newEnabled ->
                                val newIds = if (newEnabled) {
                                    assistant.enabledLorebookIds + lorebook.id
                                } else {
                                    assistant.enabledLorebookIds - lorebook.id
                                }
                                onUpdateAssistant(assistant.copy(enabledLorebookIds = newIds))
                            }
                        )
                    }
                }
            }
        }
    }
}
