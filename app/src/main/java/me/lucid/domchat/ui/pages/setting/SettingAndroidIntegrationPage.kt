package me.lucid.domchat.ui.pages.setting

import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.lucid.ai.provider.ModelType
import me.lucid.domchat.data.datastore.findModelById
import me.lucid.domchat.data.datastore.getTextSelectionActionModel
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.model.DEFAULT_TEXT_SELECTION_ACTIONS
import me.lucid.domchat.data.model.TextSelectionAction
import me.lucid.domchat.data.model.TextSelectionConfig
import me.lucid.domchat.ui.components.ai.ModelSelector
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.components.textselection.QuickAskInnerShape
import me.lucid.domchat.ui.components.textselection.QuickAskOuterShape
import me.lucid.domchat.ui.components.textselection.quickAskGroupedButtonShape
import me.lucid.domchat.ui.components.ui.ItemPosition
import me.lucid.domchat.ui.components.ui.PhysicsSwipeToDelete
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.Select
import me.lucid.domchat.ui.components.ui.ToastAction
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.rememberAmoledDarkMode
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.appFieldColors
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.utils.plus
import org.koin.compose.koinInject
import kotlin.uuid.Uuid
import androidx.compose.foundation.layout.widthIn

private val COMMON_LANGUAGES = listOf(
    "English", "Spanish", "French", "German", "Italian", "Portuguese",
    "Russian", "Japanese", "Chinese", "Korean", "Arabic", "Hindi"
)

@Composable
fun SettingAndroidIntegrationPage(
    settingsStore: SettingsStore = koinInject()
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    val context = LocalContext.current
    
    val config = settings.textSelectionConfig
    var editingAction by remember { mutableStateOf<TextSelectionAction?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showWaveOriginPicker by remember { mutableStateOf(false) }

    if (showWaveOriginPicker) {
        me.lucid.domchat.ui.pages.setting.components.WaveOriginPickerDialog(
            initialX = settings.assistantOverlayConfig.waveOriginX,
            initialY = settings.assistantOverlayConfig.waveOriginY,
            onDismiss = { showWaveOriginPicker = false },
            onSave = { x, y ->
                showWaveOriginPicker = false
                scope.launch {
                    settingsStore.update {
                        it.copy(
                            assistantOverlayConfig = it.assistantOverlayConfig.copy(
                                waveOriginX = x,
                                waveOriginY = y,
                            )
                        )
                    }
                }
            },
        )
    }

    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.setting_android_integration),
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        val androidIntegrationListState = androidx.compose.foundation.lazy.rememberLazyListState()
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = androidIntegrationListState,
                modifier = Modifier
                    .fillMaxSize()
                    .settingsEdgeBlur(listState = androidIntegrationListState, topInsetDp = innerPadding.calculateTopPadding()),
                contentPadding = innerPadding + PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                
                // Try It Section - Demo with selectable text
                item {
                    SettingsGroup(title = stringResource(R.string.text_selection_try_it)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.text_selection_setup_instructions),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                            
                            // Demo text box
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (LocalDarkMode.current) Color(0xFF000000) else Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, if (LocalDarkMode.current) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                androidx.compose.foundation.text.selection.SelectionContainer {
                                    Text(
                                        text = stringResource(R.string.text_selection_demo_text),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp),
                                        color = if (LocalDarkMode.current) Color(0xFFF2F2F7) else Color.White
                                    )
                                }
                            }
                            
                            Text(
                                text = stringResource(R.string.text_selection_demo_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }

                // Digital Assistant Section
                item {
                    val overlayConfig = settings.assistantOverlayConfig
                    val isDefaultAssistant = remember(settings) { isDomChatDefaultAssistant(context) }
                    SettingsGroup(title = stringResource(R.string.assistant_overlay_section)) {
                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_set_default),
                            subtitle = if (isDefaultAssistant) {
                                stringResource(R.string.assistant_overlay_is_default)
                            } else {
                                stringResource(R.string.assistant_overlay_set_default_desc)
                            },
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(AndroidSettings.ACTION_VOICE_INPUT_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(AndroidSettings.ACTION_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            }
                        )

                        val overlayDefaultAssistant = settings.assistants.find { it.name == "Generical" }
                            ?: settings.assistants.firstOrNull()
                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_assistant),
                            subtitle = settings.assistants.find { it.id == overlayConfig.assistantId }?.name
                                ?: overlayDefaultAssistant?.name ?: "None",
                            trailing = {
                                Select(
                                    options = settings.assistants.map { it.id },
                                    selectedOption = overlayConfig.assistantId ?: overlayDefaultAssistant?.id,
                                    onOptionSelected = { selected ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(assistantOverlayConfig = it.assistantOverlayConfig.copy(assistantId = selected))
                                            }
                                        }
                                    },
                                    optionToString = { id ->
                                        settings.assistants.find { it.id == id }?.name ?: "Unknown"
                                    },
                                )
                            }
                        )

                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_auto_stt),
                            subtitle = stringResource(R.string.assistant_overlay_auto_stt_desc),
                            trailing = {
                                HapticSwitch(
                                    checked = overlayConfig.autoStartStt,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(assistantOverlayConfig = it.assistantOverlayConfig.copy(autoStartStt = checked))
                                            }
                                        }
                                    }
                                )
                            }
                        )

                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_auto_send),
                            subtitle = stringResource(R.string.assistant_overlay_auto_send_desc),
                            trailing = {
                                HapticSwitch(
                                    checked = overlayConfig.autoSendOnSttFinish,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(assistantOverlayConfig = it.assistantOverlayConfig.copy(autoSendOnSttFinish = checked))
                                            }
                                        }
                                    }
                                )
                            }
                        )

                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_auto_read),
                            subtitle = stringResource(R.string.assistant_overlay_auto_read_desc),
                            trailing = {
                                HapticSwitch(
                                    checked = overlayConfig.autoReadReply,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(assistantOverlayConfig = it.assistantOverlayConfig.copy(autoReadReply = checked))
                                            }
                                        }
                                    }
                                )
                            }
                        )

                        SettingGroupItem(
                            title = stringResource(R.string.assistant_overlay_attach_screenshot),
                            subtitle = stringResource(R.string.assistant_overlay_attach_screenshot_desc),
                            trailing = {
                                HapticSwitch(
                                    checked = overlayConfig.attachScreenshot,
                                    onCheckedChange = { checked ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(assistantOverlayConfig = it.assistantOverlayConfig.copy(attachScreenshot = checked))
                                            }
                                        }
                                    }
                                )
                            }
                        )

                        SettingGroupItem(
                            title = "Wave origin",
                            subtitle = "Choose where the glow wave comes from",
                            onClick = { showWaveOriginPicker = true },
                        )
                    }
                }

            // Settings Section
                item {
                    SettingsGroup(title = stringResource(R.string.settings)) {
                        // Assistant picker - default to Generical
                        val defaultAssistant = settings.assistants.find { it.name == "Generical" }
                            ?: settings.assistants.firstOrNull()
                        
                        SettingGroupItem(
                            title = stringResource(R.string.text_selection_assistant),
                            subtitle = settings.assistants.find { it.id == config.assistantId }?.name
                                ?: defaultAssistant?.name ?: "None",
                            trailing = {
                                Select(
                                    options = settings.assistants.map { it.id },
                                    selectedOption = config.assistantId ?: defaultAssistant?.id,
                                    onOptionSelected = { selected ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(textSelectionConfig = config.copy(assistantId = selected))
                                            }
                                        }
                                    },
                                    optionToString = { id ->
                                        settings.assistants.find { it.id == id }?.name ?: "Unknown"
                                    },
                                )
                            }
                        )

                        // Translate language
                        SettingGroupItem(
                            title = stringResource(R.string.text_selection_translate_language),
                            subtitle = config.translateLanguage,
                            trailing = {
                                Select(
                                    options = COMMON_LANGUAGES,
                                    selectedOption = config.translateLanguage,
                                    onOptionSelected = { lang ->
                                        scope.launch {
                                            settingsStore.update {
                                                it.copy(textSelectionConfig = config.copy(translateLanguage = lang))
                                            }
                                        }
                                    },
                                    optionToString = { it },
                                )
                            }
                        )

                        // Reset to defaults button
                        SettingGroupItem(
                            title = stringResource(R.string.reset),
                            subtitle = stringResource(R.string.setting_android_integration_reset_actions),
                            onClick = { showResetDialog = true }
                        )
                    }
                }

                // Quick Actions Section (grouped)
                item {
                    SettingsGroup(title = stringResource(R.string.text_selection_actions)) {
                        config.actions.forEachIndexed { index, action ->
                            ActionCard(
                                action = action,
                                settings = settings,
                                onModelSelected = { modelId ->
                                    scope.launch {
                                        val newActions = config.actions.map { currentAction ->
                                            if (currentAction.id == action.id) {
                                                currentAction.copy(modelId = modelId)
                                            } else {
                                                currentAction
                                            }
                                        }
                                        settingsStore.update {
                                            it.copy(textSelectionConfig = config.copy(actions = newActions))
                                        }
                                    }
                                },
                                onClick = { editingAction = action }
                            )
                            if (index < config.actions.lastIndex) {
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Action Dialog
    editingAction?.let { action ->
        EditActionDialog(
            action = action,
            onDismiss = { editingAction = null },
            onSave = { updated ->
                scope.launch {
                    val newActions = config.actions.map {
                        if (it.id == updated.id) updated else it
                    }
                    settingsStore.update {
                        it.copy(textSelectionConfig = config.copy(actions = newActions))
                    }
                }
                editingAction = null
            }
        )
    }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        ApplyDialogWindowBlur()
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = Color(0xFF000000),
            shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
            modifier = Modifier.widthIn(max = 360.dp).border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
            titleContentColor = Color(0xFFF2F2F7),
            textContentColor = Color(0xFFF2F2F7),

            title = { Text(stringResource(R.string.reset)) },
            text = { Text(stringResource(R.string.setting_android_integration_reset_actions_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        val oldActions = config.actions
                        scope.launch {
                            settingsStore.update {
                                it.copy(textSelectionConfig = config.copy(
                                    actions = DEFAULT_TEXT_SELECTION_ACTIONS
                                ))
                            }
                        }
                        toaster.show(
                            message = context.getString(R.string.setting_android_integration_reset_actions_success),
                            action = ToastAction(
                                label = context.getString(R.string.undo),
                                onClick = {
                                    scope.launch {
                                        settingsStore.update {
                                            it.copy(textSelectionConfig = it.textSelectionConfig.copy(
                                                actions = oldActions
                                            ))
                                        }
                                    }
                                }
                            )
                        )
                        showResetDialog = false
                    }
                ) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PreviewCard(
    config: TextSelectionConfig,
    onActionClick: (TextSelectionAction) -> Unit
) {
    val amoledMode by rememberAmoledDarkMode()
    val isDarkMode = LocalDarkMode.current
    val enabledActions = config.actions.filter { it.enabled }

    CompositionLocalProvider(LocalAbsoluteTonalElevation provides if (amoledMode && isDarkMode) 0.dp else LocalAbsoluteTonalElevation.current) {
        // Edge-to-edge Surface like actual popup
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp), // No horizontal padding - edge to edge
            shape = QuickAskOuterShape,
            color = androidx.compose.ui.graphics.Color(0xFF000000),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header with LastChat icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.mipmap.ic_launcher_domchat_foreground),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp) // Match popup icon size
                        )
                        Text(
                            text = stringResource(R.string.text_selection_menu_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
                
                // Preview text
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = QuickAskInnerShape,
                    color = androidx.compose.ui.graphics.Color(0xFF000000) // Same as popup
                ) {
                    Text(
                        text = "Selected text preview...",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // Action buttons grid - matching actual popup layout
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val rows = enabledActions.chunked(2)
                    rows.forEachIndexed { rowIndex, rowActions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowActions.forEachIndexed { colIndex, action ->
                                val isLastOdd = rowIndex == rows.lastIndex && rowActions.size == 1
                                PreviewActionButton(
                                    modifier = Modifier.weight(if (isLastOdd) 2f else 1f),
                                    action = action,
                                    shape = quickAskGroupedButtonShape(rowIndex, colIndex, rows.size, rowActions.size),
                                    isBlack = amoledMode && isDarkMode,
                                    onClick = { onActionClick(action) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewActionButton(
    modifier: Modifier = Modifier,
    action: TextSelectionAction,
    shape: RoundedCornerShape,
    isBlack: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
        label = "button_scale"
    )

    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = shape,
        color = androidx.compose.ui.graphics.Color(0xFF000000),
        tonalElevation = if (isBlack) 0.dp else 6.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = getIconForName(action.icon),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = action.name,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f).copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ActionCard(
    action: TextSelectionAction,
    settings: me.lucid.domchat.data.datastore.Settings,
    onModelSelected: (kotlin.uuid.Uuid?) -> Unit,
    onClick: () -> Unit
) {
    val configuredModel = action.modelId?.let(settings::findModelById)
    val isDark = LocalDarkMode.current
    val promptPreview = action.prompt
        .take(72)
        .replace("\n", " ")
        .let { preview ->
            if (action.prompt.length > 72) "$preview..." else preview
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = getIconForName(action.icon),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = action.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = promptPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (action.isCustomPrompt) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF000000),
                    border = BorderStroke(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle)
                ) {
                    Text(
                        text = "Input",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) Color(0xFFA6A6A6) else Color(0xFFFFFFFF),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f).copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Model: ${configuredModel?.displayName ?: "Default"}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f)
            )
            ModelSelector(
                modelId = configuredModel?.id,
                providers = settings.providers,
                type = ModelType.CHAT,
                allowClear = true,
                onSelect = { selectedModel ->
                    onModelSelected(settings.findModelById(selectedModel.id)?.id)
                }
            )
        }
    }
}

@Composable
private fun EditActionDialog(
    action: TextSelectionAction,
    isNew: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TextSelectionAction) -> Unit
) {
    var prompt by remember { mutableStateOf(action.prompt) }

    val isDark = LocalDarkMode.current
    ApplyDialogWindowBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = me.lucid.domchat.ui.theme.AppShapes.SettingDialog,
        containerColor = Color(0xFF000000),
        modifier = Modifier.widthIn(max = 360.dp).border(0.5.dp, me.lucid.domchat.ui.theme.LiquidGlassTokens.SpecularBorderSubtle, me.lucid.domchat.ui.theme.AppShapes.SettingDialog),
        titleContentColor = Color(0xFFF2F2F7),
        textContentColor = Color(0xFFF2F2F7),

        title = {
            Text(
                if (isNew) stringResource(R.string.text_selection_add_action)
                else stringResource(R.string.text_selection_edit_action),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(R.string.text_selection_action_prompt)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 150.dp),
                    minLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = appFieldColors(),
                )
                // Show variable hint only for relevant actions
                val variableHint = when (action.id) {
                    "translate" -> "Variable: {{language}}"
                    "custom" -> "Variable: {{custom_prompt}}"
                    else -> null
                }
                if (variableHint != null) {
                    Text(
                        text = variableHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(action.copy(prompt = prompt)) },
                enabled = prompt.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.7f))
            }
        }
    )
}

private fun isDomChatDefaultAssistant(context: Context): Boolean {
    return runCatching {
        val value = AndroidSettings.Secure.getString(
            context.contentResolver,
            "voice_interaction_service",
        )
        !value.isNullOrBlank() && value.contains(context.packageName)
    }.getOrDefault(false)
}

private fun isLastChatDefaultAssistant(context: Context): Boolean = isDomChatDefaultAssistant(context)

private fun getIconForName(name: String): ImageVector {
    return when (name.lowercase()) {
        "translate" -> Icons.Rounded.Translate
        "lightbulb" -> Icons.Rounded.Lightbulb
        "summarize" -> Icons.Rounded.Summarize
        "autoawesome" -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.AutoAwesome
    }
}
