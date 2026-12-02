package me.lucid.domchat.ui.pages.setting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults.ScreenOffset
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import me.lucid.domchat.ui.components.chat.DomChatInWindowBottomSheet
import me.lucid.domchat.ui.components.chat.DomChatSheetDragHandle
import me.lucid.domchat.ui.components.chat.DomChatSheetHeader
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucid.domchat.R
import me.lucid.domchat.ui.motion.ExpandableContent
import me.lucid.domchat.Screen
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.model.InjectionPosition
import me.lucid.domchat.data.model.Skill
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.components.ui.AutoSaveIndicator
import me.lucid.domchat.ui.components.ui.FormItem
import me.lucid.domchat.ui.components.ui.DebouncedTextField
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.ItemPosition
import me.lucid.domchat.ui.components.ui.MaterialIconPickerDialog
import me.lucid.domchat.ui.components.ui.PhysicsSwipeToDelete
import me.lucid.domchat.ui.components.ui.Select
import me.lucid.domchat.ui.components.ui.ToastAction
import me.lucid.domchat.ui.components.ui.UIAvatar
import me.lucid.domchat.ui.components.ui.icons.ModeIcons
import me.lucid.domchat.ui.context.LocalNavController
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.appFieldColors
import me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur
import me.lucid.domchat.ui.modifier.domChatSheetContainerColor
import me.lucid.domchat.ui.modifier.domChatCardContainerColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import me.lucid.domchat.ui.hooks.PremiumHaptics
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.utils.SkillExportImport
import me.lucid.domchat.utils.plus
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun SettingSkillsPage(
    scrollToSkillId: String? = null,
    vm: SettingVM = koinViewModel(),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val haptics = rememberPremiumHaptics()
    val navController = LocalNavController.current
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val listState = rememberLazyListState()
    val useWideLayout = LocalSettingsWideLayout.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<Skill?>(null) }

    LaunchedEffect(scrollToSkillId, settings.skills) {
        if (scrollToSkillId.isNullOrBlank()) return@LaunchedEffect
        val index = settings.skills.indexOfFirst { it.id.toString() == scrollToSkillId }
        if (index >= 0) {
            listState.animateScrollToItem(index + 1)
            editingSkill = settings.skills[index]
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        when (val result = SkillExportImport.importFromUri(context, uri)) {
            is SkillExportImport.ImportResult.Success -> {
                runCatching { SkillExportImport.installPackage(context, result) }
                    .onSuccess { installedSkill ->
                        vm.updateSettings(settings.copy(skills = settings.skills + installedSkill))
                        haptics.perform(HapticPattern.Success)
                        toaster.show(context.getString(R.string.skill_import_success, installedSkill.name))
                    }
                    .onFailure {
                        haptics.perform(HapticPattern.Error)
                        toaster.show(it.message ?: "Could not install skill package")
                    }
            }

            is SkillExportImport.ImportResult.Error -> {
                haptics.perform(HapticPattern.Error)
                toaster.show(result.message)
            }
        }
    }

    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.prompt_injections_page_skills),
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() }
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .then(if (useWideLayout) Modifier else Modifier.offset(y = -ScreenOffset)),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val isDark = LocalDarkMode.current
                    FloatingActionButton(
                        onClick = {
                            haptics.perform(HapticPattern.Tick)
                            importLauncher.launch(arrayOf("application/json", "text/markdown", "application/zip", "*/*"))
                        },
                        shape = CircleShape,
                        containerColor = Color(0xFF000000),
                        contentColor = Color.White,
                        modifier = Modifier.border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Input,
                            contentDescription = stringResource(R.string.import_label),
                            tint = Color.White
                        )
                    }

                    FloatingActionButton(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            showAddDialog = true
                        },
                        shape = CircleShape,
                        containerColor = Color(0xFF000000),
                        contentColor = Color.White,
                        modifier = Modifier.border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add), tint = Color.White)
                    }
                }
            }
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { contentPadding ->
        SkillsPageContent(
            settings = settings,
            vm = vm,
            haptics = haptics,
            listState = listState,
            contentPadding = contentPadding,
            onEditSkill = { editingSkill = it }
        )
    }

    if (showAddDialog || editingSkill != null) {
        SkillEditorSheet(
            skill = editingSkill,
            assistants = settings.assistants,
            onDismiss = {
                showAddDialog = false
                editingSkill = null
            },
            onSave = { savedSkill ->
                val persistedSkill = SkillExportImport.syncManagedSkill(context, savedSkill)
                if (editingSkill == null) {
                    vm.updateSettings(settings.copy(skills = settings.skills + persistedSkill))
                } else {
                    vm.updateSettings(
                        settings.copy(
                            skills = settings.skills.map {
                                if (it.id == persistedSkill.id) persistedSkill else it
                            }
                        )
                    )
                }
                showAddDialog = false
                editingSkill = null
            },
            onSavePreservingPackage = { savedSkill ->
                vm.updateSettings(
                    settings.copy(
                        skills = settings.skills.map {
                            if (it.id == savedSkill.id) savedSkill else it
                        }
                    )
                )
                showAddDialog = false
                editingSkill = null
            },
            onPackageMetadataChanged = { savedSkill ->
                vm.updateSettings(
                    settings.copy(
                        skills = settings.skills.map {
                            if (it.id == savedSkill.id) savedSkill else it
                        }
                    )
                )
            },
            onAutoSave = { savedSkill ->
                val persistedSkill = SkillExportImport.syncManagedSkill(context, savedSkill)
                vm.updateSettings(
                    settings.copy(
                        skills = settings.skills.map {
                            if (it.id == persistedSkill.id) persistedSkill else it
                        }
                    )
                )
            }
        )
    }
}

@Composable
fun SkillsPageContent(
    settings: Settings,
    vm: SettingVM,
    haptics: PremiumHaptics,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues,
    onEditSkill: (Skill) -> Unit = {},
) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val density = LocalDensity.current

    var draggingIndex by remember { mutableStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isUnlocked by remember { mutableStateOf(false) }
    var neighborsUnlocked by remember { mutableStateOf(false) }
    var orderedSkills by remember { mutableStateOf(settings.skills) }
    var isReordering by remember { mutableStateOf(false) }
    var awaitingPersistedOrder by remember { mutableStateOf(false) }
    val canDelete = true

    LaunchedEffect(settings.skills, isReordering) {
        if (!isReordering) {
            if (awaitingPersistedOrder && settings.skills.map { it.id } != orderedSkills.map { it.id }) {
                return@LaunchedEffect
            }
            awaitingPersistedOrder = false
            orderedSkills = settings.skills
        }
    }

    if (dragOffset == 0f && neighborsUnlocked) {
        neighborsUnlocked = false
    }

    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIndex = from.index
        val toIndex = to.index
        if (fromIndex !in orderedSkills.indices || toIndex !in 0..orderedSkills.size) {
            return@rememberReorderableLazyListState
        }
        orderedSkills = orderedSkills.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = listState, topInsetDp = contentPadding.calculateTopPadding())
                .consumeWindowInsets(contentPadding),
            state = listState,
            contentPadding = contentPadding + PaddingValues(16.dp) + PaddingValues(bottom = 45.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (orderedSkills.isEmpty()) {
                item(key = "empty") {
                    val isDark = LocalDarkMode.current
                    val emptyShape = RoundedCornerShape(20.dp)
                    val borderBrush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.22f else 0.12f),
                            Color.White.copy(alpha = if (isDark) 0.06f else 0.03f)
                        )
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF000000)),
                        shape = emptyShape,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Category,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = Color.White.copy(alpha = 0.65f).copy(alpha = 0.5f)
                                )
                                Text(
                                    text = stringResource(R.string.skills_page_empty_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = stringResource(R.string.skills_page_empty_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = orderedSkills,
                    key = { _, skill -> skill.id }
                ) { index, skill ->
                    val position = when {
                        orderedSkills.size == 1 -> ItemPosition.ONLY
                        index == 0 -> ItemPosition.FIRST
                        index == orderedSkills.lastIndex -> ItemPosition.LAST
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
                        key = skill.id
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
                                    val deletedSkill = skill
                                    vm.updateSettings(
                                        settings.copy(skills = settings.skills.filter { it.id != skill.id })
                                    )
                                    toaster.show(
                                        message = context.getString(
                                            R.string.skills_page_deleted,
                                            skill.name.ifEmpty { context.getString(R.string.skills_page_unnamed) }
                                        ),
                                        action = ToastAction(
                                            label = context.getString(R.string.undo),
                                            onClick = {
                                                vm.updateSettings(
                                                    settings.copy(
                                                        skills = settings.skills.toMutableList().apply {
                                                            add(index.coerceAtMost(size), deletedSkill)
                                                        }
                                                    )
                                                )
                                            }
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .scale(if (isDragging) 0.95f else 1f)
                                    .fillMaxWidth()
                            ) {
                                SkillCard(
                                    skill = skill,
                                    position = position,
                                    onEdit = { onEditSkill(skill) },
                                    dragHandle = {
                                        IconButton(
                                            onClick = {},
                                            modifier = Modifier.longPressDraggableHandle(
                                                onDragStarted = {
                                                    isReordering = true
                                                    haptics.perform(HapticPattern.Pop)
                                                },
                                                onDragStopped = {
                                                    isReordering = false
                                                    if (orderedSkills.map { it.id } != settings.skills.map { it.id }) {
                                                        awaitingPersistedOrder = true
                                                        vm.updateSettings(settings.copy(skills = orderedSkills))
                                                    }
                                                    haptics.perform(HapticPattern.Thud)
                                                }
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragIndicator,
                                                contentDescription = stringResource(R.string.drag_to_reorder)
                                            )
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

@Composable
fun DismissibleBannerCard(
    title: String,
    description: String,
    onDismiss: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF000000)
        ),
        shape = AppShapes.CardLarge
    ) {
        Box {
            Column(
                modifier = Modifier
                    .padding(start = 16.dp, end = 40.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.banner_dismiss),
                    modifier = Modifier.size(16.dp),
                    tint = Color.White.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun SkillCard(
    skill: Skill,
    position: ItemPosition,
    onEdit: () -> Unit,
    dragHandle: @Composable () -> Unit,
) {
    val cornerRadius = 28.dp
    val smallCorner = 8.dp
    val shape = when (position) {
        ItemPosition.ONLY -> RoundedCornerShape(cornerRadius)
        ItemPosition.FIRST -> RoundedCornerShape(
            topStart = cornerRadius,
            topEnd = cornerRadius,
            bottomStart = smallCorner,
            bottomEnd = smallCorner
        )

        ItemPosition.MIDDLE -> RoundedCornerShape(smallCorner)
        ItemPosition.LAST -> RoundedCornerShape(
            topStart = smallCorner,
            topEnd = smallCorner,
            bottomStart = cornerRadius,
            bottomEnd = cornerRadius
        )
    }

    val isDark = LocalDarkMode.current
    val borderBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.22f else 0.12f),
            Color.White.copy(alpha = if (isDark) 0.06f else 0.03f)
        )
    )

    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF000000)),
        shape = shape,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, CircleShape)
                    .background(Color(0xFF000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ModeIcons.getIcon(skill.icon ?: "category"),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = Color.White
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = skill.name.ifEmpty { stringResource(R.string.skills_page_unnamed) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                )
                if (skill.description.isNotBlank()) {
                    Text(
                        text = skill.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            dragHandle()
        }
    }
}

@Composable
private fun SkillAssistantToggleRow(
    assistant: me.lucid.domchat.data.model.Assistant,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF000000))
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UIAvatar(
            value = assistant.avatar,
            name = assistant.name.ifBlank { stringResource(R.string.text_selection_assistant) },
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = assistant.name.ifBlank { stringResource(R.string.text_selection_assistant) },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HapticSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun SkillEditorSheet(
    skill: Skill?,
    assistants: List<me.lucid.domchat.data.model.Assistant>,
    onDismiss: () -> Unit,
    onSave: (Skill) -> Unit,
    onSavePreservingPackage: ((Skill) -> Unit)? = null,
    onPackageMetadataChanged: ((Skill) -> Unit)? = null,
    onAutoSave: ((Skill) -> Unit)? = null,
) {
    val isEditing = skill != null
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val haptics = rememberPremiumHaptics()

    var name by remember { mutableStateOf(skill?.name ?: "") }
    var description by remember { mutableStateOf(skill?.description ?: "") }
    var icon by remember { mutableStateOf(skill?.icon) }
    var instructions by remember { mutableStateOf(skill?.instructions ?: "") }
    var alwaysEnabled by remember { mutableStateOf(skill?.alwaysEnabled ?: false) }
    var disableModelInvocation by remember { mutableStateOf(skill?.disableModelInvocation ?: false) }
    var userInvocable by remember { mutableStateOf(skill?.userInvocable ?: true) }
    var injectionPosition by remember { mutableStateOf(skill?.injectionPosition ?: InjectionPosition.AFTER_SYSTEM) }
    var depth by remember { mutableStateOf(skill?.depth?.toString() ?: "0") }
    var availableForAllAssistants by remember { mutableStateOf(skill?.availableForAllAssistants ?: true) }
    var availableAssistantIds by remember { mutableStateOf(skill?.availableAssistantIds ?: emptySet()) }
    var showIconPicker by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var namePending by remember { mutableStateOf(false) }
    var descriptionPending by remember { mutableStateOf(false) }
    var instructionsPending by remember { mutableStateOf(false) }
    var packageSkillMetadata by remember(skill?.id) { mutableStateOf(skill) }
    var packageEntries by remember(skill?.id) { mutableStateOf(emptyList<SkillExportImport.PackageEntry>()) }
    var editingPackagePath by remember { mutableStateOf<String?>(null) }
    var editingPackageContent by remember { mutableStateOf("") }
    var showAddPackageFile by remember { mutableStateOf(false) }
    var deletePackagePath by remember { mutableStateOf<String?>(null) }
    var skillMdEditedDirectly by remember { mutableStateOf(false) }
    val isAutoSaving = isEditing && (namePending || descriptionPending || instructionsPending)

    fun refreshPackageFiles(currentSkill: Skill? = packageSkillMetadata ?: skill) {
        val resolvedSkill = currentSkill ?: return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { SkillExportImport.listPackageEntries(context, resolvedSkill) }
            }
            result.onSuccess { packageEntries = it }
                .onFailure { toaster.show(it.message ?: "Could not read skill package") }
        }
    }

    LaunchedEffect(skill?.id) {
        val currentSkill = skill ?: return@LaunchedEffect
        val entries = withContext(Dispatchers.IO) {
            var currentEntries = SkillExportImport.listPackageEntries(context, currentSkill)
            if (currentEntries.none { it.relativePath == "SKILL.md" }) {
                SkillExportImport.syncManagedSkill(context, currentSkill)
                currentEntries = SkillExportImport.listPackageEntries(context, currentSkill)
            }
            currentEntries
        }
        packageEntries = entries
    }

    ApplyDialogWindowBlur()
    val isDark = LocalDarkMode.current
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF000000),
        dragHandle = {
            DomChatSheetDragHandle()
        },
        modifier = Modifier.imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DomChatSheetHeader(
                title = stringResource(
                    if (isEditing) R.string.skills_page_edit_skill else R.string.skills_page_add_skill
                ),
                badge = if (isAutoSaving) { { AutoSaveIndicator(visible = true) } } else null,
                onCloseClick = onDismiss,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 76.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                FormItem(label = { Text(stringResource(R.string.skills_page_name)) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { showIconPicker = true },
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = androidx.compose.ui.graphics.Color(0xFF000000)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = ModeIcons.getIcon(icon ?: "category"),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = Color(0xFFFFFFFF)
                                )
                            }
                        }

                        DebouncedTextField(
                            value = name,
                            onValueChange = { rawNewName ->
                                val processed = rawNewName.lowercase()
                                    .filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' }
                                    .take(64)
                                name = processed
                                if (skill != null) {
                                    onAutoSave?.invoke(skill.copy(
                                        name = processed,
                                        description = description.trim(),
                                        icon = icon,
                                        instructions = instructions,
                                        alwaysEnabled = alwaysEnabled,
                                        disableModelInvocation = disableModelInvocation,
                                        userInvocable = userInvocable,
                                        injectionPosition = injectionPosition,
                                        depth = depth.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                        availableForAllAssistants = availableForAllAssistants,
                                        availableAssistantIds = if (availableForAllAssistants) emptySet() else availableAssistantIds,
                                        updatedAt = System.currentTimeMillis()
                                    ))
                                }
                            },
                            stateKey = "skill_name_${skill?.id ?: "new"}",
                            modifier = Modifier.weight(1f),
                            placeholder = stringResource(R.string.skills_page_name_placeholder),
                            singleLine = true,
                            onPendingChange = { namePending = it },
                            textStyle = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                if (showIconPicker) {
                    MaterialIconPickerDialog(
                        onDismiss = { showIconPicker = false },
                        onIconSelected = { selectedIcon ->
                            icon = selectedIcon
                            showIconPicker = false
                        }
                    )
                }

                FormItem(label = { Text(stringResource(R.string.skills_page_description)) }) {
                    DebouncedTextField(
                        value = description,
                        onValueChange = { rawVal ->
                            val processed = rawVal.take(1024)
                            description = processed
                            if (skill != null) {
                                onAutoSave?.invoke(skill.copy(
                                    name = name.trim(),
                                    description = processed.trim(),
                                    icon = icon,
                                    instructions = instructions,
                                    alwaysEnabled = alwaysEnabled,
                                    disableModelInvocation = disableModelInvocation,
                                    userInvocable = userInvocable,
                                    injectionPosition = injectionPosition,
                                    depth = depth.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    availableForAllAssistants = availableForAllAssistants,
                                    availableAssistantIds = if (availableForAllAssistants) emptySet() else availableAssistantIds,
                                    updatedAt = System.currentTimeMillis()
                                ))
                            }
                        },
                        stateKey = "skill_desc_${skill?.id ?: "new"}",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                        placeholder = stringResource(R.string.skills_page_description_placeholder),
                        minLines = 2,
                        maxLines = 4,
                        onPendingChange = { descriptionPending = it },
                    )
                }

                FormItem(label = { Text(stringResource(R.string.skills_page_instructions)) }) {
                    DebouncedTextField(
                        value = instructions,
                        onValueChange = { newVal ->
                            instructions = newVal
                            if (skill != null) {
                                onAutoSave?.invoke(skill.copy(
                                    name = name.trim(),
                                    description = description.trim(),
                                    icon = icon,
                                    instructions = newVal,
                                    alwaysEnabled = alwaysEnabled,
                                    disableModelInvocation = disableModelInvocation,
                                    userInvocable = userInvocable,
                                    injectionPosition = injectionPosition,
                                    depth = depth.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    availableForAllAssistants = availableForAllAssistants,
                                    availableAssistantIds = if (availableForAllAssistants) emptySet() else availableAssistantIds,
                                    updatedAt = System.currentTimeMillis()
                                ))
                            }
                        },
                        stateKey = "skill_instructions_${skill?.id ?: "new"}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        keyboardOptions = me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions,
                        placeholder = stringResource(R.string.skills_page_instructions_placeholder),
                        onPendingChange = { instructionsPending = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 20.sp
                        )
                    )
                }
                if (skill != null) {
                    SkillPackageFilesCard(
                        skill = packageSkillMetadata ?: skill,
                        entries = packageEntries,
                        onAddFile = {
                            haptics.perform(HapticPattern.Pop)
                            showAddPackageFile = true
                        },
                        onEditFile = { entry ->
                            haptics.perform(HapticPattern.Tick)
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        SkillExportImport.readPackageTextFile(
                                            context = context,
                                            skill = packageSkillMetadata ?: skill,
                                            relativePath = entry.relativePath,
                                        )
                                    }
                                }
                                result.onSuccess { content ->
                                    editingPackageContent = content
                                    editingPackagePath = entry.relativePath
                                }.onFailure {
                                    toaster.show(it.message ?: "This file cannot be edited")
                                }
                            }
                        },
                        onDeleteFile = { entry ->
                            haptics.perform(HapticPattern.Tick)
                            deletePackagePath = entry.relativePath
                        },
                    )
                }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF000000)
                    ),
                    shape = AppShapes.CardLarge
                ) {
                    Column {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(stringResource(R.string.skills_page_available_for_all_characters)) },
                            supportingContent = { Text(stringResource(R.string.skills_page_available_for_all_characters_desc)) },
                            trailingContent = {
                                HapticSwitch(
                                    checked = availableForAllAssistants,
                                    onCheckedChange = { checked ->
                                        availableForAllAssistants = checked
                                        if (checked) {
                                            availableAssistantIds = emptySet()
                                        }
                                    }
                                )
                            }
                        )
                        ExpandableContent(visible = !availableForAllAssistants) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                assistants.forEach { assistant ->
                                    SkillAssistantToggleRow(
                                        assistant = assistant,
                                        checked = availableAssistantIds.contains(assistant.id),
                                        onCheckedChange = { checked ->
                                            availableAssistantIds = if (checked) {
                                                availableAssistantIds + assistant.id
                                            } else {
                                                availableAssistantIds - assistant.id
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(stringResource(R.string.skills_page_always_enabled)) },
                            supportingContent = { Text(stringResource(R.string.skills_page_always_enabled_desc)) },
                            trailingContent = {
                                HapticSwitch(
                                    checked = alwaysEnabled,
                                    onCheckedChange = { checked -> alwaysEnabled = checked }
                                )
                            }
                        )
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(stringResource(R.string.skills_page_disable_model_invocation)) },
                            supportingContent = { Text(stringResource(R.string.skills_page_disable_model_invocation_desc)) },
                            trailingContent = {
                                HapticSwitch(
                                    checked = disableModelInvocation,
                                    onCheckedChange = { disableModelInvocation = it }
                                )
                            }
                        )
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = { Text(stringResource(R.string.skills_page_user_invocable)) },
                            supportingContent = { Text(stringResource(R.string.skills_page_user_invocable_desc)) },
                            trailingContent = {
                                HapticSwitch(
                                    checked = userInvocable,
                                    onCheckedChange = { userInvocable = it }
                                )
                            }
                        )
                    }
                }

                FormItem(label = { Text(stringResource(R.string.lorebook_entry_injection_position)) }) {
                    Select(
                        options = InjectionPosition.entries,
                        selectedOption = injectionPosition,
                        onOptionSelected = { injectionPosition = it },
                        optionToString = { position ->
                            when (position) {
                                InjectionPosition.BEFORE_SYSTEM -> stringResource(R.string.injection_position_before_system)
                                InjectionPosition.AFTER_SYSTEM -> stringResource(R.string.injection_position_after_system)
                                InjectionPosition.TOP_OF_CHAT -> stringResource(R.string.injection_position_top_of_chat)
                                InjectionPosition.BEFORE_LATEST -> stringResource(R.string.injection_position_before_latest)
                                InjectionPosition.AT_DEPTH -> stringResource(R.string.injection_position_at_depth)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (injectionPosition == InjectionPosition.AT_DEPTH) {
                    FormItem(label = { Text("Depth") }, description = { Text("Messages before the latest message") }) {
                        OutlinedTextField(
                            value = depth,
                            onValueChange = { depth = it.filter(Char::isDigit) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = appFieldColors(),
                        )
                    }
                }
            }

            // Smooth bottom chin with wide transparent to black gradient
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.25f to Color(0xFF000000).copy(alpha = 0.20f),
                            0.60f to Color(0xFF000000).copy(alpha = 0.75f),
                            1.0f to Color(0xFF000000),
                        )
                    )
                    .padding(top = 48.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing) {
                        TextButton(onClick = { showExportDialog = true }) {
                            Text(stringResource(R.string.export_label), color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                    Surface(
                        onClick = {
                            val base = packageSkillMetadata ?: skill ?: Skill()
                            val availableIds = if (availableForAllAssistants) emptySet() else availableAssistantIds
                            val savedSkill = base.copy(
                                name = name.trim(),
                                description = description.trim(),
                                icon = icon,
                                instructions = instructions,
                                enabled = true,
                                alwaysEnabled = alwaysEnabled,
                                disableModelInvocation = disableModelInvocation,
                                userInvocable = userInvocable,
                                injectionPosition = injectionPosition,
                                depth = depth.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                availableForAllAssistants = availableForAllAssistants,
                                availableAssistantIds = availableIds,
                                updatedAt = System.currentTimeMillis()
                            )
                            haptics.perform(HapticPattern.Success)
                            if (skillMdEditedDirectly && onSavePreservingPackage != null) {
                                onSavePreservingPackage(savedSkill)
                            } else {
                                onSave(savedSkill)
                            }
                        },
                        shape = me.lucid.domchat.ui.theme.AppShapes.SettingControl,
                        color = Color(0xFF000000),
                        contentColor = Color(0xFFF2F2F7),
                        border = androidx.compose.foundation.BorderStroke(
                            0.5.dp,
                            LiquidGlassTokens.SpecularBorderSubtle
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(if (isEditing) R.string.save else R.string.create),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showExportDialog && skill != null) {
        SkillExportDialog(
            skill = (packageSkillMetadata ?: skill).copy(
                name = name.trim(),
                description = description.trim(),
                icon = icon,
                instructions = instructions,
                enabled = true,
                alwaysEnabled = alwaysEnabled,
                disableModelInvocation = disableModelInvocation,
                userInvocable = userInvocable,
                injectionPosition = injectionPosition,
                depth = depth.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                availableForAllAssistants = availableForAllAssistants,
                availableAssistantIds = if (availableForAllAssistants) emptySet() else availableAssistantIds,
            ),
            onDismiss = { showExportDialog = false }
        )
    }

    editingPackagePath?.let { relativePath ->
        SkillPackageTextEditorDialog(
            relativePath = relativePath,
            initialContent = editingPackageContent,
            onDismiss = { editingPackagePath = null },
            onSave = { content ->
                val currentSkill = packageSkillMetadata ?: skill ?: return@SkillPackageTextEditorDialog
                val parsedSkill = if (relativePath == "SKILL.md") {
                    when (val parsed = SkillExportImport.importFromString(content)) {
                        is SkillExportImport.ImportResult.Success -> {
                            if (parsed.format != "skill_md") {
                                toaster.show("SKILL.md must use YAML frontmatter and Markdown")
                                return@SkillPackageTextEditorDialog
                            }
                            parsed.skill
                        }
                        is SkillExportImport.ImportResult.Error -> {
                            toaster.show(parsed.message)
                            return@SkillPackageTextEditorDialog
                        }
                    }
                } else null

                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            SkillExportImport.savePackageTextFile(
                                context = context,
                                skill = currentSkill,
                                relativePath = relativePath,
                                content = content,
                            )
                        }
                    }
                    result.onSuccess {
                        if (parsedSkill != null) {
                            val updatedSkill = currentSkill.copy(
                                name = parsedSkill.name,
                                description = parsedSkill.description,
                                instructions = parsedSkill.instructions,
                                disableModelInvocation = parsedSkill.disableModelInvocation,
                                userInvocable = parsedSkill.userInvocable,
                                argumentHint = parsedSkill.argumentHint,
                                license = parsedSkill.license,
                                compatibility = parsedSkill.compatibility,
                                metadata = parsedSkill.metadata,
                                allowedTools = parsedSkill.allowedTools,
                                updatedAt = System.currentTimeMillis(),
                            )
                            packageSkillMetadata = updatedSkill
                            name = updatedSkill.name
                            description = updatedSkill.description
                            instructions = updatedSkill.instructions
                            disableModelInvocation = updatedSkill.disableModelInvocation
                            userInvocable = updatedSkill.userInvocable
                            skillMdEditedDirectly = true
                            onPackageMetadataChanged?.invoke(updatedSkill)
                        }
                        editingPackagePath = null
                        haptics.perform(HapticPattern.Success)
                        refreshPackageFiles(packageSkillMetadata ?: currentSkill)
                    }.onFailure {
                        haptics.perform(HapticPattern.Error)
                        toaster.show(it.message ?: "Could not save skill file")
                    }
                }
            },
        )
    }

    if (showAddPackageFile && skill != null) {
        AddSkillPackageFileDialog(
            onDismiss = { showAddPackageFile = false },
            onCreate = { relativePath, content ->
                val currentSkill = packageSkillMetadata ?: skill
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            require(relativePath != "SKILL.md") { "SKILL.md already exists" }
                            require(packageEntries.none { it.relativePath == relativePath }) { "A package file already exists at this path" }
                            SkillExportImport.savePackageTextFile(context, currentSkill, relativePath, content)
                        }
                    }
                    result.onSuccess {
                        showAddPackageFile = false
                        haptics.perform(HapticPattern.Success)
                        refreshPackageFiles(currentSkill)
                    }.onFailure {
                        haptics.perform(HapticPattern.Error)
                        toaster.show(it.message ?: "Could not create skill file")
                    }
                }
            },
        )
    }

    deletePackagePath?.let { relativePath ->
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = Color(0xFF000000),
            shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
            modifier = Modifier.border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
            titleContentColor = Color(0xFFF2F2F7),
            textContentColor = Color(0xFFF2F2F7),

            onDismissRequest = { deletePackagePath = null },
            title = { Text("Delete skill file?") },
            text = { Text(relativePath, fontFamily = FontFamily.Monospace) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val currentSkill = packageSkillMetadata ?: skill ?: return@TextButton
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                SkillExportImport.deletePackageFile(context, currentSkill, relativePath)
                            }
                            if (deleted) {
                                haptics.perform(HapticPattern.Success)
                                refreshPackageFiles(currentSkill)
                            } else {
                                haptics.perform(HapticPattern.Error)
                                toaster.show("Could not delete skill file")
                            }
                            deletePackagePath = null
                        }
                    }
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletePackagePath = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SkillPackageFilesCard(
    skill: Skill,
    entries: List<SkillExportImport.PackageEntry>,
    onAddFile: () -> Unit,
    onEditFile: (SkillExportImport.PackageEntry) -> Unit,
    onDeleteFile: (SkillExportImport.PackageEntry) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF000000)
        ),
        shape = AppShapes.CardLarge,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Package files", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${skill.name.ifBlank { "skill" }}/ · ${entries.count { !it.isDirectory }} files",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onAddFile) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("New file")
                }
            }

            if (entries.isEmpty()) {
                Text(
                    "This skill has no package files yet.",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f),
                )
            } else {
                entries.forEach { entry ->
                    val depth = entry.relativePath.count { it == '/' }
                    ListItem(
                        modifier = Modifier.padding(start = (depth * 14).dp),
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (entry.isDirectory) Color.White.copy(alpha = 0.65f)
                                else Color.White,
                            )
                        },
                        headlineContent = {
                            Text(
                                entry.name,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = if (!entry.isDirectory) {
                            {
                                Text(
                                    formatSkillFileSize(entry.sizeBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        } else null,
                        trailingContent = if (!entry.isDirectory) {
                            {
                                Row {
                                    if (entry.isTextEditable) {
                                        IconButton(onClick = { onEditFile(entry) }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit))
                                        }
                                    }
                                    if (entry.relativePath != "SKILL.md") {
                                        IconButton(onClick = { onDeleteFile(entry) }) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = stringResource(R.string.delete),
                                                tint = Color(0xFFFF453A),
                                            )
                                        }
                                    }
                                }
                            }
                        } else null,
                    )
                }
            }
        }
    }
}

private fun formatSkillFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}

@Composable
private fun SkillPackageTextEditorDialog(
    relativePath: String,
    initialContent: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var content by remember(relativePath, initialContent) { mutableStateOf(initialContent) }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = Color(0xFF000000),
        shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
        modifier = Modifier.border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
        titleContentColor = Color(0xFFF2F2F7),
        textContentColor = Color(0xFFF2F2F7),

        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(relativePath.substringAfterLast('/'), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    relativePath,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 19.sp,
                ),
                colors = appFieldColors(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(content) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun AddSkillPackageFileDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var relativePath by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val pathSegments = relativePath.split('/')
    val pathInvalid = relativePath.isNotBlank() && (
        relativePath.startsWith('/') ||
            relativePath.contains('\\') ||
            pathSegments.any { it.isBlank() || it == "." || it == ".." } ||
            relativePath == "SKILL.md"
        )

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = Color(0xFF000000),
        shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
        modifier = Modifier.border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
        titleContentColor = Color(0xFFF2F2F7),
        textContentColor = Color(0xFFF2F2F7),

        onDismissRequest = onDismiss,
        title = { Text("New package file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = relativePath,
                    onValueChange = { relativePath = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Path") },
                    placeholder = { Text("references/guide.md", fontFamily = FontFamily.Monospace) },
                    supportingText = if (pathInvalid) {
                        { Text("Use a relative path without empty, . or .. segments") }
                    } else null,
                    isError = pathInvalid,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    colors = appFieldColors(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    label = { Text("Content") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    colors = appFieldColors(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(relativePath.trim(), content) },
                enabled = relativePath.isNotBlank() && !pathInvalid,
            ) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun SkillExportDialog(
    skill: Skill,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val toaster = LocalToaster.current

    val skillMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val content = SkillExportImport.exportToSkillMd(skill)
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(content.toByteArray())
                }
            }.onSuccess {
                toaster.show(context.getString(R.string.skill_export_success))
            }.onFailure {
                toaster.show(
                    context.getString(
                        R.string.export_failed_message,
                        it.message ?: context.getString(R.string.backup_page_unknown_error)
                    )
                )
            }
        }
        onDismiss()
    }

    val skillPackageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(SkillExportImport.exportPackage(context, skill))
                } ?: error("Could not open export destination")
            }.onSuccess {
                toaster.show(context.getString(R.string.skill_export_success))
            }.onFailure {
                toaster.show(it.message ?: "Could not export skill package")
            }
        }
        onDismiss()
    }

    ApplyDialogWindowBlur()
    val isDark = LocalDarkMode.current
    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF000000),
        dragHandle = { DomChatSheetDragHandle() },
        modifier = Modifier.imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DomChatSheetHeader(
                title = stringResource(R.string.skill_export_format),
                onCloseClick = onDismiss,
            )

            val borderBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (isDark) 0.22f else 0.12f),
                    Color.White.copy(alpha = if (isDark) 0.06f else 0.03f)
                )
            )

            Card(
                onClick = {
                    skillMdLauncher.launch(SkillExportImport.getSuggestedFileName(skill, "skill_md"))
                },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF000000)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, borderBrush)
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text(stringResource(R.string.export_format_skill_md)) },
                    supportingContent = { Text(stringResource(R.string.skills_claude_standard)) },
                    leadingContent = {
                        Icon(Icons.Rounded.Code, contentDescription = null)
                    }
                )
            }

            Card(
                onClick = { skillPackageLauncher.launch("${skill.name.ifBlank { "skill" }}.zip") },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF000000)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, borderBrush)
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Full skill package (.zip)") },
                    supportingContent = { Text("Includes SKILL.md, scripts, references, and assets") },
                    leadingContent = { Icon(Icons.Rounded.Archive, contentDescription = null) }
                )
            }
        }
    }
}
