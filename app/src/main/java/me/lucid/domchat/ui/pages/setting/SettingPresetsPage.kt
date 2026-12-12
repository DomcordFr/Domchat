package me.lucid.domchat.ui.pages.setting

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.lucid.domchat.data.datastore.normalizeChatPresets
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PresetPromptBlock
import me.lucid.domchat.data.model.PresetRegexRule
import me.lucid.domchat.data.model.PresetSamplers
import me.lucid.domchat.data.model.PromptPostProcessingMode
import me.lucid.domchat.data.model.StandardPresetMarkers
import me.lucid.domchat.data.model.defaultChatPresetBlocks
import me.lucid.domchat.ui.components.chat.PresetMiniTag
import me.lucid.domchat.ui.components.chat.formatPresetCompactMeta
import me.lucid.domchat.ui.components.chat.presetBlockTagLabel
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.components.ui.DomChatDestructiveConfirmDialog
import me.lucid.domchat.ui.components.ui.DomChatSlider
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.ItemPosition
import me.lucid.domchat.ui.components.ui.PhysicsSwipeToDelete
import me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions
import me.lucid.domchat.ui.components.ui.ToastAction
import me.lucid.domchat.ui.components.ui.ToastType
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.motion.ExpandableContent
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.motion.specularSweepOnTrigger
import me.lucid.domchat.ui.theme.appFieldColors
import me.lucid.domchat.utils.PresetImportPreview
import me.lucid.domchat.utils.SillyTavernPresetCodec
import me.lucid.domchat.utils.SillyTavernRegexCodec
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private val PureBlack = Color(0xFF000000)
private val DestructiveRedSolid = Color(0xFFE53935)
private val SettingCardBorder = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.22f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f),
    )
)
private val ActionBtnShape = RoundedCornerShape(12.dp)
private val SettingFieldShape = RoundedCornerShape(14.dp)

private enum class NewPresetMode { SIMPLE, CLONE, BLANK }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingPresetsPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    val toaster = LocalToaster.current

    val normalizedDisplay = remember(settings.displaySetting) {
        settings.displaySetting.normalizeChatPresets()
    }
    val allPresets = normalizedDisplay.chatPresets
    val savedActiveId = normalizedDisplay.activeChatPresetId
    val globalRegexes = normalizedDisplay.globalRegexes

    var selectedPresetId by remember { mutableStateOf(savedActiveId) }
    LaunchedEffect(savedActiveId) {
        selectedPresetId = savedActiveId
    }
    val savedPreset = allPresets.firstOrNull { it.id == selectedPresetId }

    var draftPreset by remember(savedPreset?.id, savedPreset?.updatedAt) {
        mutableStateOf(savedPreset)
    }
    val isDirty = savedPreset != null && draftPreset != null && draftPreset != savedPreset

    LaunchedEffect(savedPreset) {
        if (draftPreset?.id != savedPreset?.id) {
            draftPreset = savedPreset
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Prompts, 1 = Regexes, 2 = Samplers, 3 = Export

    // Popups & dialogs state
    var showPresetSwitcher by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var newPresetIsSaveAs by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var importPreview by remember { mutableStateOf<PresetImportPreview?>(null) }
    var pendingSmartRegexImport by remember { mutableStateOf<Pair<String?, List<PresetRegexRule>>?>(null) }
    var editingBlock by remember { mutableStateOf<PresetPromptBlock?>(null) }
    var showAddBlockDialog by remember { mutableStateOf(false) }
    var regexImportTarget by remember { mutableStateOf("global") }
    var editingRegexTarget by remember { mutableStateOf<Pair<String, PresetRegexRule>?>(null) }
    var creatingRegexScope by remember { mutableStateOf<String?>(null) }
    var pendingRegexExportJson by remember { mutableStateOf<String?>(null) }

    fun persistPresets(
        updatedList: List<ChatPreset>,
        newActiveId: String? = normalizedDisplay.activeChatPresetId,
    ) {
        vm.updateSettings(
            settings.copy(
                displaySetting = normalizedDisplay.copy(
                    chatPresets = updatedList,
                    activeChatPresetId = newActiveId,
                )
            )
        )
    }

    fun persistGlobalRegexes(updatedGlobalRegexes: List<PresetRegexRule>) {
        vm.updateSettings(
            settings.copy(
                displaySetting = normalizedDisplay.copy(
                    globalRegexes = updatedGlobalRegexes,
                )
            )
        )
    }

    fun persistPresetRegexes(targetPresetId: String, updatedRegexes: List<PresetRegexRule>) {
        val now = System.currentTimeMillis()
        draftPreset = draftPreset?.takeIf { it.id == targetPresetId }?.copy(regexes = updatedRegexes)
        persistPresets(
            updatedList = allPresets.map {
                if (it.id == targetPresetId) it.copy(regexes = updatedRegexes, updatedAt = now) else it
            },
            newActiveId = normalizedDisplay.activeChatPresetId,
        )
    }

    var saveFlashCount by remember { mutableIntStateOf(0) }

    fun saveDraft() {
        val current = draftPreset ?: return
        val stamped = current.copy(updatedAt = System.currentTimeMillis())
        persistPresets(
            updatedList = allPresets.map { if (it.id == stamped.id) stamped else it },
            newActiveId = normalizedDisplay.activeChatPresetId,
        )
        draftPreset = stamped
        saveFlashCount++
        haptics.perform(HapticPattern.Success)
        toaster.show("Saved \"${stamped.name}\"", type = ToastType.Success)
    }

    fun selectAndActivate(presetId: String?) {
        haptics.perform(HapticPattern.Pop)
        selectedPresetId = presetId
        draftPreset = allPresets.firstOrNull { it.id == presetId }
        persistPresets(
            updatedList = allPresets,
            newActiveId = presetId,
        )
    }

    fun duplicateCurrent() {
        val source = draftPreset ?: savedPreset ?: return
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} (Copy)",
            updatedAt = System.currentTimeMillis(),
        )
        persistPresets(
            updatedList = allPresets + copy,
            newActiveId = copy.id,
        )
        selectedPresetId = copy.id
        draftPreset = copy
        haptics.perform(HapticPattern.Success)
        toaster.show("Duplicated as \"${copy.name}\"", type = ToastType.Success)
    }

    fun deleteCurrent() {
        val target = savedPreset ?: return
        val remaining = allPresets.filterNot { it.id == target.id }
        val nextActive = if (normalizedDisplay.activeChatPresetId == target.id) {
            remaining.firstOrNull()?.id
        } else {
            normalizedDisplay.activeChatPresetId
        }
        persistPresets(
            updatedList = remaining,
            newActiveId = nextActive,
        )
        selectedPresetId = nextActive
        draftPreset = remaining.firstOrNull { it.id == nextActive }
        showDeleteConfirm = false
        haptics.perform(HapticPattern.Pop)
        toaster.show("Deleted \"${target.name}\"", type = ToastType.Info)
    }

    // SAF Import launcher (supports single or multiple .json files and Tavo/ST .zip packs;
    // auto-detects presets, standalone regex scripts, or a preset + regex pack selected together)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val rawFiles = uris.map { uri ->
                        val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                        } ?: uri.lastPathSegment
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read ${fileName ?: "selected file"}.")
                        fileName to bytes
                    }.sortedWith(compareBy(SillyTavernRegexCodec.naturalFileNameComparator) { it.first.orEmpty() })

                    val jsonEntries = mutableListOf<Pair<String?, String>>()
                    for ((fileName, bytes) in rawFiles) {
                        if (SillyTavernRegexCodec.isZipPayload(bytes, fileName)) {
                            val extracted = SillyTavernRegexCodec.extractJsonEntriesFromZip(bytes)
                            if (extracted.isEmpty()) {
                                error("No .json files found inside ${fileName ?: "ZIP archive"}.")
                            }
                            extracted.forEach { (entryName, text) ->
                                jsonEntries += entryName to text
                            }
                        } else {
                            jsonEntries += fileName to bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                        }
                    }

                    var foundPreset: PresetImportPreview? = null
                    val collectedRegexes = mutableListOf<PresetRegexRule>()
                    var lastError: Throwable? = null

                    for ((entryName, raw) in jsonEntries) {
                        if (foundPreset == null) {
                            val presetAttempt = SillyTavernPresetCodec.parseSillyTavernPreset(raw, entryName)
                            if (presetAttempt.isSuccess) {
                                foundPreset = presetAttempt.getOrThrow()
                                continue
                            } else {
                                lastError = presetAttempt.exceptionOrNull()
                            }
                        }
                        val regexAttempt = SillyTavernRegexCodec.parseSillyTavernRegexes(raw, entryName)
                        if (regexAttempt.isSuccess) {
                            collectedRegexes += regexAttempt.getOrThrow()
                        } else if (lastError == null) {
                            lastError = regexAttempt.exceptionOrNull()
                        }
                    }

                    if (foundPreset != null) {
                        val combinedPreset = if (collectedRegexes.isNotEmpty()) {
                            val mergedRules = SillyTavernRegexCodec.mergeRegexRules(
                                existing = foundPreset.preset.regexes,
                                incoming = collectedRegexes,
                            ).merged
                            foundPreset.copy(preset = foundPreset.preset.copy(regexes = mergedRules))
                        } else {
                            foundPreset
                        }
                        Pair<PresetImportPreview?, Pair<String?, List<PresetRegexRule>>?>(combinedPreset, null)
                    } else if (collectedRegexes.isNotEmpty()) {
                        val deduped = SillyTavernRegexCodec.mergeRegexRules(emptyList(), collectedRegexes).merged
                        val sourceLabel = if (rawFiles.size == 1) {
                            rawFiles.first().first
                        } else {
                            "${rawFiles.size} files (${deduped.size} scripts)"
                        }
                        Pair(null, sourceLabel to deduped)
                    } else {
                        throw lastError ?: IllegalArgumentException("No SillyTavern/Tavo preset or regex scripts found.")
                    }
                }
            }
            result.onSuccess { (preview, regexImport) ->
                if (preview != null) {
                    haptics.perform(HapticPattern.Pop)
                    importPreview = preview
                } else if (regexImport != null) {
                    val (_, rules) = regexImport
                    if (draftPreset == null) {
                        val merge = SillyTavernRegexCodec.mergeRegexRules(globalRegexes, rules)
                        persistGlobalRegexes(merge.merged)
                        haptics.perform(HapticPattern.Success)
                        toaster.show(
                            SillyTavernRegexCodec.formatMergeToast("global", merge),
                            type = ToastType.Success,
                        )
                    } else {
                        haptics.perform(HapticPattern.Pop)
                        pendingSmartRegexImport = regexImport
                    }
                }
            }.onFailure { err ->
                toaster.show(err.message ?: "Failed to parse selected file(s)", type = ToastType.Error)
            }
        }
    }

    // SAF Export launcher (SillyTavern Preset .json)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val preset = draftPreset ?: savedPreset ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = SillyTavernPresetCodec.exportToSillyTavernJson(preset)
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
                        ?: error("Unable to open output stream.")
                }
            }
            res.onSuccess {
                haptics.perform(HapticPattern.Success)
                toaster.show("Exported SillyTavern preset", type = ToastType.Success)
            }.onFailure { err ->
                toaster.show(err.message ?: "Export failed", type = ToastType.Error)
            }
        }
    }

    // SAF Import launcher (SillyTavern Regex .json, Tavo .zip packs, or multiple .json files)
    val importRegexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val files = uris.map { uri ->
                        val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                        } ?: uri.lastPathSegment
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read ${fileName ?: "selected file"}.")
                        fileName to bytes
                    }
                    SillyTavernRegexCodec.parseRegexesFromFiles(files).getOrThrow()
                }
            }
            result.onSuccess { imported ->
                val targetDraft = draftPreset
                if (regexImportTarget == "preset" && targetDraft != null) {
                    val merge = SillyTavernRegexCodec.mergeRegexRules(targetDraft.regexes, imported)
                    persistPresetRegexes(targetDraft.id, merge.merged)
                    haptics.perform(HapticPattern.Success)
                    toaster.show(
                        SillyTavernRegexCodec.formatMergeToast("preset", merge),
                        type = ToastType.Success,
                    )
                } else {
                    val merge = SillyTavernRegexCodec.mergeRegexRules(globalRegexes, imported)
                    persistGlobalRegexes(merge.merged)
                    haptics.perform(HapticPattern.Success)
                    toaster.show(
                        SillyTavernRegexCodec.formatMergeToast("global", merge),
                        type = ToastType.Success,
                    )
                }
            }.onFailure { err ->
                toaster.show(err.message ?: "Failed to parse regex file(s)", type = ToastType.Error)
            }
        }
    }

    // SAF Export launcher (SillyTavern Regex .json)
    val exportRegexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingRegexExportJson ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
                        ?: error("Unable to open output stream.")
                }
            }
            res.onSuccess {
                haptics.perform(HapticPattern.Success)
                toaster.show("Exported SillyTavern regex JSON", type = ToastType.Success)
            }.onFailure { err ->
                toaster.show(err.message ?: "Export failed", type = ToastType.Error)
            }
        }
    }

    fun shareExportJson() {
        val preset = draftPreset ?: savedPreset ?: return
        val payload = SillyTavernPresetCodec.exportToSillyTavernJson(preset)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "${preset.name}.json")
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Preset JSON"))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = PureBlack,
        topBar = {
            OneUITopAppBar(
                title = "Prompt Presets",
                navigationIcon = { BackButton() },
                scrollBehavior = scrollBehavior,
                showBottomFade = true,
            )
        },
    ) { innerPadding ->
        val density = LocalDensity.current
        var measuredHeaderHeightPx by remember { mutableIntStateOf(0) }
        var headerOffsetPx by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(measuredHeaderHeightPx) {
            if (measuredHeaderHeightPx > 0) {
                headerOffsetPx = headerOffsetPx.coerceIn(-measuredHeaderHeightPx.toFloat(), 0f)
            }
        }
        val headerCollapseConnection = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val maxCollapse = measuredHeaderHeightPx.toFloat()
                    if (maxCollapse <= 0f) return Offset.Zero
                    if (available.y < 0f && headerOffsetPx > -maxCollapse) {
                        val old = headerOffsetPx
                        val next = (old + available.y).coerceIn(-maxCollapse, 0f)
                        headerOffsetPx = next
                        return Offset(0f, next - old)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    val maxCollapse = measuredHeaderHeightPx.toFloat()
                    if (maxCollapse <= 0f) return Offset.Zero
                    if (available.y > 0f && headerOffsetPx < 0f) {
                        val old = headerOffsetPx
                        val next = (old + available.y).coerceIn(-maxCollapse, 0f)
                        headerOffsetPx = next
                        return Offset(0f, next - old)
                    }
                    return Offset.Zero
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .nestedScroll(headerCollapseConnection),
        ) {
            // Collapsible header (Dirty save bar + Active Preset card) — scrolls away on scroll down
            // so ONLY the 4 tabs below stay sticky at the top without fading!
            val headerVisibleHeightDp = with(density) {
                (measuredHeaderHeightPx + headerOffsetPx).coerceAtLeast(0f).toDp()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (measuredHeaderHeightPx > 0) {
                            Modifier.height(headerVisibleHeightDp)
                        } else {
                            Modifier
                        }
                    )
                    .clipToBounds(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .onSizeChanged { size ->
                            if (size.height > 0) {
                                measuredHeaderHeightPx = size.height
                            }
                        }
                        .graphicsLayer {
                            translationY = headerOffsetPx
                        },
                ) {
            // Active Preset unified black glassy SettingsGroup (flashes specular green on save!)
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .specularSweepOnTrigger(
                        triggerKey = saveFlashCount,
                        tint = Color(0xFF34C759),
                        peakAlpha = 0.22f,
                        durationMs = 600,
                    )
            ) {
            SettingsGroup(title = "Active Preset") {
                val switcherArrowRotation by animateFloatAsState(
                    targetValue = if (showPresetSwitcher) 180f else 0f,
                    animationSpec = tween(180),
                    label = "preset_switcher_arrow",
                )
                // Row 1: Selected Preset with inline glassy DropdownMenu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.perform(HapticPattern.Pop)
                            showPresetSwitcher = true
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Selected Preset",
                            fontSize = 14.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = if (savedPreset == null) "Built-in character & chat layout" else formatPresetCompactMeta(draftPreset ?: savedPreset),
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.56f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box {
                        Surface(
                            onClick = {
                                haptics.perform(HapticPattern.Pop)
                                showPresetSwitcher = true
                            },
                            shape = ActionBtnShape,
                            color = PureBlack,
                            border = BorderStroke(
                                width = 0.5.dp,
                                brush = LiquidGlassTokens.SpecularBorderSubtle,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = draftPreset?.name ?: "Default",
                                    fontSize = 12.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 132.dp),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Select preset",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(switcherArrowRotation),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showPresetSwitcher,
                            onDismissRequest = { showPresetSwitcher = false },
                            containerColor = PureBlack,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .widthIn(min = 220.dp, max = 300.dp)
                                .border(
                                    0.5.dp,
                                    LiquidGlassTokens.SpecularBorderBrush,
                                    RoundedCornerShape(18.dp),
                                ),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "Default",
                                            fontSize = 13.5.sp,
                                            fontWeight = if (selectedPresetId == null) FontWeight.Bold else FontWeight.Medium,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Built-in character & chat layout",
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.54f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                trailingIcon = if (selectedPresetId == null) {
                                    { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
                                } else null,
                                onClick = {
                                    showPresetSwitcher = false
                                    selectAndActivate(null)
                                },
                            )
                            if (allPresets.isNotEmpty()) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
                            }
                            allPresets.forEach { preset ->
                                val isSel = selectedPresetId == preset.id
                                DropdownMenuItem(
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = preset.name,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (preset.isImportedFromST) PresetMiniTag("ST")
                                            }
                                            Text(
                                                text = formatPresetCompactMeta(preset),
                                                fontSize = 11.sp,
                                                color = Color.White.copy(alpha = 0.54f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSel) {
                                        { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
                                    } else null,
                                    onClick = {
                                        showPresetSwitcher = false
                                        selectAndActivate(preset.id)
                                    },
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                // Row 2: Manage
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Manage",
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = "Import .json, .zip, or create",
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            color = Color.White.copy(alpha = 0.56f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SettingActionButton(
                            text = "Import",
                            primary = false,
                            onClick = {
                                haptics.perform(HapticPattern.Pop)
                                importLauncher.launch(arrayOf("*/*"))
                            },
                        )
                        SettingActionButton(
                            text = "New",
                            icon = Icons.Rounded.Add,
                            primary = false,
                            onClick = {
                                haptics.perform(HapticPattern.Pop)
                                newPresetIsSaveAs = false
                                showNewPresetDialog = true
                            },
                        )
                        if (savedPreset != null) {
                            Box {
                                Surface(
                                    onClick = { showOverflowMenu = true },
                                    shape = ActionBtnShape,
                                    color = PureBlack,
                                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                                ) {
                                    Box(
                                        modifier = Modifier.size(32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "More actions",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    containerColor = PureBlack,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.border(
                                        0.5.dp,
                                        LiquidGlassTokens.SpecularBorderBrush,
                                        RoundedCornerShape(16.dp),
                                    ),
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Rename Preset", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showRenameDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            duplicateCurrent()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export ST .json", color = Color.White) },
                                        leadingIcon = { Icon(Icons.Rounded.FileUpload, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            val safeName = (draftPreset?.name ?: "preset")
                                                .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                                            exportLauncher.launch("$safeName.json")
                                        },
                                    )
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                    DropdownMenuItem(
                                        text = { Text("Delete Preset", color = DestructiveRedSolid, fontWeight = FontWeight.SemiBold) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = DestructiveRedSolid, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showDeleteConfirm = true
                                        },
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

            val currentDraft = draftPreset
            if (currentDraft == null) {
                // Default view: Onboarding card + Global Regex Scripts with faded edges
                val defaultListState = rememberLazyListState()
                val defaultCanScrollBack by remember { derivedStateOf { defaultListState.canScrollBackward } }
                val defaultTopFade by animateFloatAsState(
                    targetValue = if (defaultCanScrollBack) 1f else 0f,
                    animationSpec = tween(200),
                    label = "default_top_fade",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    LazyColumn(
                        state = defaultListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .settingsEdgeBlur(listState = defaultListState)
                            .fadeEdges(topProgress = defaultTopFade, fadeHeight = 96f),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "default_onboarding") {
                            SettingsGroup(title = "Getting Started") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Using Built-in Default",
                                            fontSize = 15.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Import any SillyTavern or Tavo preset .json (bundled regexes auto-import) or a regex .json / .zip pack in one tap.",
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.5.sp,
                                            color = Color.White.copy(alpha = 0.62f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        PresetStarterCard(
                                            title = "Simple Preset",
                                            subtitle = "Type instructions",
                                            icon = Icons.Rounded.Add,
                                            highlighted = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                newPresetIsSaveAs = false
                                                showNewPresetDialog = true
                                            },
                                        )
                                        PresetStarterCard(
                                            title = "Import .json / .zip",
                                            subtitle = "ST & Tavo formats",
                                            icon = Icons.Rounded.FileDownload,
                                            highlighted = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptics.perform(HapticPattern.Pop)
                                                importLauncher.launch(arrayOf("*/*"))
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "default_global_regex_header") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                RegexSectionHeaderRow(
                                    title = "Global Regex Scripts",
                                    count = globalRegexes.size,
                                    onImport = {
                                        haptics.perform(HapticPattern.Pop)
                                        regexImportTarget = "global"
                                        importRegexLauncher.launch(arrayOf("*/*"))
                                    },
                                    onAdd = {
                                        haptics.perform(HapticPattern.Pop)
                                        creatingRegexScope = "global"
                                    },
                                    onExportAll = if (globalRegexes.isNotEmpty()) {
                                        {
                                            haptics.perform(HapticPattern.Pop)
                                            pendingRegexExportJson = SillyTavernRegexCodec.exportRegexArrayJson(globalRegexes)
                                            exportRegexLauncher.launch("domchat_global_regexes.json")
                                        }
                                    } else null,
                                )
                            }
                        }

                        if (globalRegexes.isEmpty()) {
                            item(key = "default_global_regex_empty") {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    RegexEmptyCard("Import SillyTavern .json, Tavo .zip packs, or multiple .json regex files (Vexa, Sola V5, FF) to style dialogue, hide thoughts, or render cards across all chats.")
                                }
                            }
                        } else {
                            items(
                                items = globalRegexes,
                                key = { "def_grx:${it.id}" },
                            ) { rule ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    PresetRegexRuleCard(
                                        rule = rule,
                                        scopeBadge = "Global",
                                        onToggle = { enabled ->
                                            persistGlobalRegexes(globalRegexes.map { if (it.id == rule.id) it.copy(enabled = enabled) else it })
                                        },
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            editingRegexTarget = "global" to rule
                                        },
                                    )
                                }
                            }
                        }
                    }
                    BottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
                }
            } else {
                // Sticky dirty-state save bar stays reachable across all tabs regardless of scroll
                AnimatedVisibility(
                    visible = isDirty,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderBrush),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 6.dp, bottom = 2.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = "Unsaved edits",
                                    fontSize = 12.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                                Text(
                                    text = currentDraft.name,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = Color.White.copy(alpha = 0.58f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SettingActionButton(
                                    text = "Save As",
                                    primary = false,
                                    onClick = {
                                        newPresetIsSaveAs = true
                                        showNewPresetDialog = true
                                    },
                                )
                                SettingActionButton(
                                    text = "Save",
                                    primary = true,
                                    onClick = { saveDraft() },
                                )
                            }
                        }
                    }
                }

                // Sticky 4-tab bar with gliding Liquid Glass pill thumb, never faded out!
                val tabs = remember { listOf("Prompts", "Regexes", "Samplers", "Export") }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureBlack)
                        .padding(horizontal = 16.dp)
                        .padding(top = 10.dp, bottom = 10.dp),
                ) {
                    me.lucid.domchat.ui.motion.LiquidGlassSegmentedTabs(
                        tabs = tabs,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        height = 40.dp,
                        fontSize = 12.sp,
                    )
                }

                // Sliding AnimatedContent across all 4 tabs
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    transitionSpec = {
                        val forward = targetState > initialState
                        val enter = slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) {
                            if (forward) it / 3 else -it / 3
                        } + fadeIn(tween(180))
                        val exit = slideOutHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) {
                            if (forward) -it / 3 else it / 3
                        } + fadeOut(tween(140))
                        enter togetherWith exit
                    },
                    label = "settings_preset_tabs",
                ) { tab ->
                    when (tab) {
                        // TAB 0: PROMPT STACK (Provider-style ReorderableLazyList with local drag buffer)
                        0 -> {
                            PromptStackTabContent(
                                currentDraft = currentDraft,
                                isDirty = isDirty,
                                onCommitOrder = { reordered ->
                                    val cur = draftPreset ?: return@PromptStackTabContent
                                    draftPreset = cur.copy(prompts = reordered)
                                },
                                onToggleBlock = { blockId, enabled ->
                                    val cur = draftPreset ?: return@PromptStackTabContent
                                    draftPreset = cur.copy(
                                        prompts = cur.prompts.map {
                                            if (it.identifier == blockId) it.copy(enabled = enabled) else it
                                        }
                                    )
                                },
                                onEditBlock = { block ->
                                    haptics.perform(HapticPattern.Pop)
                                    editingBlock = block
                                },
                                onDeleteBlock = { deletedBlock, originalIndex ->
                                    val cur = draftPreset ?: return@PromptStackTabContent
                                    draftPreset = cur.copy(
                                        prompts = cur.prompts.filterNot { it.identifier == deletedBlock.identifier }
                                    )
                                    toaster.show(
                                        message = "Removed \"${deletedBlock.name}\"",
                                        type = ToastType.Info,
                                        action = ToastAction(
                                            label = "Undo",
                                            onClick = {
                                                val latest = draftPreset ?: return@ToastAction
                                                if (latest.prompts.none { it.identifier == deletedBlock.identifier }) {
                                                    val restored = latest.prompts.toMutableList().apply {
                                                        add(originalIndex.coerceIn(0, size), deletedBlock)
                                                    }
                                                    draftPreset = latest.copy(prompts = restored)
                                                }
                                            },
                                        ),
                                    )
                                },
                                onAddBlock = {
                                    haptics.perform(HapticPattern.Pop)
                                    showAddBlockDialog = true
                                },
                                onSave = { saveDraft() },
                            )
                        }

                        // TAB 1: REGEX SCRIPTS (with faded top & bottom edges)
                        1 -> {
                            val regexListState = rememberLazyListState()
                            val regexCanScrollBack by remember { derivedStateOf { regexListState.canScrollBackward } }
                            val regexTopFade by animateFloatAsState(
                                targetValue = if (regexCanScrollBack) 1f else 0f,
                                animationSpec = tween(200),
                                label = "regex_top_fade",
                            )
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = regexListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .settingsEdgeBlur(listState = regexListState)
                                        .fadeEdges(topProgress = regexTopFade, fadeHeight = 96f),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    item(key = "preset_regex_header") {
                                        RegexSectionHeaderRow(
                                            title = "Preset Regex Scripts",
                                            count = currentDraft.regexes.size,
                                            onImport = {
                                                haptics.perform(HapticPattern.Pop)
                                                regexImportTarget = "preset"
                                                importRegexLauncher.launch(arrayOf("*/*"))
                                            },
                                            onAdd = {
                                                haptics.perform(HapticPattern.Pop)
                                                creatingRegexScope = "preset"
                                            },
                                            onExportAll = if (currentDraft.regexes.isNotEmpty()) {
                                                {
                                                    haptics.perform(HapticPattern.Pop)
                                                    pendingRegexExportJson = SillyTavernRegexCodec.exportRegexArrayJson(currentDraft.regexes)
                                                    val safeName = currentDraft.name.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                                                    exportRegexLauncher.launch("${safeName}_regexes.json")
                                                }
                                            } else null,
                                        )
                                    }

                                    if (currentDraft.regexes.isEmpty()) {
                                        item(key = "preset_regex_empty") {
                                            RegexEmptyCard("No regex scripts attached to this preset. Import a .json, Tavo .zip pack, or multiple .json files, or tap Add.")
                                        }
                                    } else {
                                        items(
                                            items = currentDraft.regexes,
                                            key = { "prx:${it.id}" },
                                        ) { rule ->
                                            PresetRegexRuleCard(
                                                rule = rule,
                                                scopeBadge = "Preset",
                                                onToggle = { enabled ->
                                                    persistPresetRegexes(
                                                        targetPresetId = currentDraft.id,
                                                        updatedRegexes = currentDraft.regexes.map {
                                                            if (it.id == rule.id) it.copy(enabled = enabled) else it
                                                        },
                                                    )
                                                },
                                                onClick = {
                                                    haptics.perform(HapticPattern.Pop)
                                                    editingRegexTarget = "preset" to rule
                                                },
                                            )
                                        }
                                    }

                                    item(key = "global_regex_header") {
                                        Spacer(Modifier.height(10.dp))
                                        RegexSectionHeaderRow(
                                            title = "Global Regex Scripts",
                                            count = globalRegexes.size,
                                            onImport = {
                                                haptics.perform(HapticPattern.Pop)
                                                regexImportTarget = "global"
                                                importRegexLauncher.launch(arrayOf("*/*"))
                                            },
                                            onAdd = {
                                                haptics.perform(HapticPattern.Pop)
                                                creatingRegexScope = "global"
                                            },
                                            onExportAll = if (globalRegexes.isNotEmpty()) {
                                                {
                                                    haptics.perform(HapticPattern.Pop)
                                                    pendingRegexExportJson = SillyTavernRegexCodec.exportRegexArrayJson(globalRegexes)
                                                    exportRegexLauncher.launch("domchat_global_regexes.json")
                                                }
                                            } else null,
                                        )
                                    }

                                    if (globalRegexes.isEmpty()) {
                                        item(key = "global_regex_empty") {
                                            RegexEmptyCard("Global regex scripts run across every character and preset (ideal for colored dialogue, hidden thoughts, or status cards).")
                                        }
                                    } else {
                                        items(
                                            items = globalRegexes,
                                            key = { "grx:${it.id}" },
                                        ) { rule ->
                                            PresetRegexRuleCard(
                                                rule = rule,
                                                scopeBadge = "Global",
                                                onToggle = { enabled ->
                                                    persistGlobalRegexes(globalRegexes.map { if (it.id == rule.id) it.copy(enabled = enabled) else it })
                                                },
                                                onClick = {
                                                    haptics.perform(HapticPattern.Pop)
                                                    editingRegexTarget = "global" to rule
                                                },
                                            )
                                        }
                                    }
                                }
                                BottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
                            }
                        }

                        // TAB 2: SAMPLERS & FORMATTING (Animated override + ALL sampler fields)
                        2 -> {
                            SamplersAndFormattingTab(
                                currentDraft = currentDraft,
                                onUpdateDraft = { updated -> draftPreset = updated },
                            )
                        }

                        // TAB 3: EXPORT & BACKUP (Unified SettingsGroup design)
                        3 -> {
                            ExportTabContent(
                                currentDraft = currentDraft,
                                onExportJson = {
                                    haptics.perform(HapticPattern.Pop)
                                    val safeName = currentDraft.name.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                                    exportLauncher.launch("$safeName.json")
                                },
                                onShareJson = {
                                    haptics.perform(HapticPattern.Pop)
                                    shareExportJson()
                                },
                                onDuplicate = { duplicateCurrent() },
                                onDelete = {
                                    haptics.perform(HapticPattern.Pop)
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // POPUP 2: Import SillyTavern JSON Preview Dialog
    importPreview?.let { preview ->
        var editableName by remember(preview) { mutableStateOf(preview.preset.name) }
        PresetGlassDialog(
            title = "Import SillyTavern Preset",
            subtitle = preview.sourceFileName ?: "Chat Completion .json",
            onDismiss = { importPreview = null },
            footer = {
                SettingActionButton("Cancel", primary = false, onClick = { importPreview = null })
                SettingActionButton(
                    text = "Import & Activate",
                    primary = true,
                    onClick = {
                        val finalPreset = preview.preset.copy(
                            name = editableName.trim().ifBlank { preview.preset.name },
                            updatedAt = System.currentTimeMillis(),
                        )
                        persistPresets(
                            updatedList = allPresets + finalPreset,
                            newActiveId = finalPreset.id,
                        )
                        selectedPresetId = finalPreset.id
                        draftPreset = finalPreset
                        importPreview = null
                        haptics.perform(HapticPattern.Success)
                        toaster.show("Imported \"${finalPreset.name}\"", type = ToastType.Success)
                    },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = editableName,
                    onValueChange = { editableName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    keyboardOptions = SentenceCapitalizationKeyboardOptions,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SettingFieldShape,
                    colors = appFieldColors(),
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureBlack,
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        SummaryStatRow("Prompt Blocks", "${preview.totalBlockCount} (${preview.enabledBlockCount} enabled)")
                        SummaryStatRow("Prompt Order", if (preview.matchedPromptOrder) "Matched" else "Default order")
                        SummaryStatRow("Depth Injections", "${preview.depthInjectionCount}")
                        if (preview.preset.regexes.isNotEmpty()) {
                            SummaryStatRow("Regex Scripts", "${preview.preset.regexes.size} bundled (auto-enabled)")
                        }
                        SummaryStatRow(
                            "Samplers",
                            buildList {
                                preview.preset.samplers.temperature?.let { add("T ${String.format(Locale.US, "%.2f", it)}") }
                                preview.preset.samplers.topP?.let { add("TopP ${String.format(Locale.US, "%.2f", it)}") }
                                preview.preset.samplers.maxResponseTokens?.let { add("Max $it") }
                            }.joinToString(" · ").ifBlank { "Default" }
                        )
                    }
                }
                if (preview.preset.regexes.isNotEmpty()) {
                    Text(
                        text = "${preview.preset.regexes.size} bundled regex scripts are included in this preset automatically—no separate regex upload needed.",
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
                if (preview.warnings.isNotEmpty()) {
                    Text(
                        text = preview.warnings.joinToString("\n"),
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }
        }
    }

    // POPUP 2b: Auto-detected Standalone Regex JSON Destination Chooser
    pendingSmartRegexImport?.let { (fileName, rules) ->
        val activeTarget = draftPreset
        PresetGlassDialog(
            title = "Import Regex Scripts",
            subtitle = fileName ?: "${rules.size} SillyTavern regex script(s)",
            onDismiss = { pendingSmartRegexImport = null },
            footer = {
                SettingActionButton("Cancel", primary = false, onClick = { pendingSmartRegexImport = null })
                SettingActionButton(
                    text = "Global Regexes",
                    primary = activeTarget == null,
                    onClick = {
                        val merge = SillyTavernRegexCodec.mergeRegexRules(globalRegexes, rules)
                        persistGlobalRegexes(merge.merged)
                        selectedTab = 1
                        pendingSmartRegexImport = null
                        haptics.perform(HapticPattern.Success)
                        toaster.show(
                            SillyTavernRegexCodec.formatMergeToast("global", merge),
                            type = ToastType.Success,
                        )
                    },
                )
                if (activeTarget != null) {
                    SettingActionButton(
                        text = "Add to Preset",
                        primary = true,
                        onClick = {
                            val merge = SillyTavernRegexCodec.mergeRegexRules(activeTarget.regexes, rules)
                            persistPresetRegexes(activeTarget.id, merge.merged)
                            selectedTab = 1
                            pendingSmartRegexImport = null
                            haptics.perform(HapticPattern.Success)
                            toaster.show(
                                SillyTavernRegexCodec.formatMergeToast("preset", merge),
                                type = ToastType.Success,
                            )
                        },
                    )
                }
            },
        ) {
            Text(
                text = if (activeTarget != null) {
                    "Detected ${rules.size} SillyTavern regex script(s). Add them to \"${activeTarget.name}\" or import them globally across all presets?"
                } else {
                    "Detected ${rules.size} SillyTavern regex script(s)."
                },
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }

    // POPUP 3: New / Save As Preset Dialog
    if (showNewPresetDialog) {
        var nameInput by remember {
            mutableStateOf(if (newPresetIsSaveAs && draftPreset != null) "${draftPreset!!.name} Copy" else "")
        }
        var starterMode by remember {
            mutableStateOf(
                if (newPresetIsSaveAs && draftPreset != null) NewPresetMode.CLONE else NewPresetMode.SIMPLE
            )
        }
        var simplePromptText by remember { mutableStateOf("") }

        PresetGlassDialog(
            title = if (newPresetIsSaveAs) "Save Preset As" else "New Prompt Preset",
            subtitle = if (newPresetIsSaveAs) {
                "Save your edits as a separate preset"
            } else {
                "Start simple with instructions, clone current, or start blank"
            },
            onDismiss = { showNewPresetDialog = false },
            footer = {
                SettingActionButton("Cancel", primary = false, onClick = { showNewPresetDialog = false })
                SettingActionButton(
                    text = if (newPresetIsSaveAs) "Save As" else "Create",
                    primary = true,
                    onClick = {
                        val finalName = nameInput.trim().ifBlank { "Untitled Preset" }
                        val created = when {
                            newPresetIsSaveAs || starterMode == NewPresetMode.CLONE -> {
                                (draftPreset ?: ChatPreset(name = finalName)).copy(
                                    id = UUID.randomUUID().toString(),
                                    name = finalName,
                                    updatedAt = System.currentTimeMillis(),
                                )
                            }
                            starterMode == NewPresetMode.SIMPLE -> {
                                ChatPreset(
                                    name = finalName,
                                    prompts = defaultChatPresetBlocks(mainPromptContent = simplePromptText.trim()),
                                    samplers = PresetSamplers(enabled = false),
                                )
                            }
                            else -> {
                                ChatPreset(
                                    name = finalName,
                                    prompts = defaultChatPresetBlocks(),
                                    samplers = PresetSamplers(enabled = false),
                                )
                            }
                        }
                        persistPresets(
                            updatedList = allPresets + created,
                            newActiveId = created.id,
                        )
                        selectedPresetId = created.id
                        draftPreset = created
                        showNewPresetDialog = false
                        haptics.perform(HapticPattern.Success)
                        toaster.show("Created \"$finalName\"", type = ToastType.Success)
                    },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Preset Name") },
                    placeholder = { Text("e.g. Vivid Roleplay, Concise Narrator") },
                    singleLine = true,
                    keyboardOptions = SentenceCapitalizationKeyboardOptions,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SettingFieldShape,
                    colors = appFieldColors(),
                )

                if (!newPresetIsSaveAs) {
                    val modes = buildList {
                        add(NewPresetMode.SIMPLE to "Simple")
                        if (draftPreset != null) add(NewPresetMode.CLONE to "Clone")
                        add(NewPresetMode.BLANK to "Blank")
                    }
                    Surface(
                        shape = ActionBtnShape,
                        color = PureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            modes.forEach { (mode, label) ->
                                val selected = starterMode == mode
                                val shape = RoundedCornerShape(9.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) PureBlack else Color.Transparent)
                                        .then(
                                            if (selected) Modifier.border(1.dp, LiquidGlassTokens.SpecularBorderBrush, shape)
                                            else Modifier
                                        )
                                        .clickable {
                                            haptics.perform(HapticPattern.Pop)
                                            starterMode = mode
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    ExpandableContent(visible = starterMode == NewPresetMode.SIMPLE) {
                        OutlinedTextField(
                            value = simplePromptText,
                            onValueChange = { simplePromptText = it },
                            label = { Text("Main Instructions (Optional)") },
                            placeholder = { Text("Write {{char}}'s responses in vivid third person...") },
                            keyboardOptions = SentenceCapitalizationKeyboardOptions,
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                            shape = SettingFieldShape,
                            colors = appFieldColors(),
                        )
                    }
                }
            }
        }
    }

    // Rename Dialog
    if (showRenameDialog && draftPreset != null) {
        var renameValue by remember(draftPreset?.id) { mutableStateOf(draftPreset!!.name) }
        PresetGlassDialog(
            title = "Rename Preset",
            subtitle = "Update the display name for this preset",
            onDismiss = { showRenameDialog = false },
            footer = {
                SettingActionButton("Cancel", primary = false, onClick = { showRenameDialog = false })
                SettingActionButton(
                    text = "Save",
                    primary = true,
                    onClick = {
                        val updatedName = renameValue.trim().ifBlank { return@SettingActionButton }
                        val updated = draftPreset!!.copy(name = updatedName, updatedAt = System.currentTimeMillis())
                        draftPreset = updated
                        persistPresets(
                            updatedList = allPresets.map { if (it.id == updated.id) updated else it },
                            newActiveId = normalizedDisplay.activeChatPresetId,
                        )
                        showRenameDialog = false
                        haptics.perform(HapticPattern.Success)
                    },
                )
            },
        ) {
            OutlinedTextField(
                value = renameValue,
                onValueChange = { renameValue = it },
                label = { Text("Preset Name") },
                singleLine = true,
                keyboardOptions = SentenceCapitalizationKeyboardOptions,
                modifier = Modifier.fillMaxWidth(),
                shape = SettingFieldShape,
                colors = appFieldColors(),
            )
        }
    }

    // POPUP 4: Edit or Create Prompt Block Dialog
    val activeBlockDialogTarget = editingBlock
    if ((activeBlockDialogTarget != null || showAddBlockDialog) && draftPreset != null) {
        val isCreating = showAddBlockDialog && activeBlockDialogTarget == null
        val initial = activeBlockDialogTarget ?: PresetPromptBlock(
            identifier = UUID.randomUUID().toString(),
            name = "",
            role = PresetBlockRole.SYSTEM,
            content = "",
            enabled = true,
            injectionPosition = PresetBlockPosition.RELATIVE,
            injectionDepth = 2,
            injectionOrder = 100,
        )
        PromptBlockEditorDialog(
            block = initial,
            isCreating = isCreating,
            isAfterHistoryByDefault = isCreating,
            onDismiss = {
                editingBlock = null
                showAddBlockDialog = false
            },
            onSave = { savedBlock, insertPlacement ->
                val cur = draftPreset ?: return@PromptBlockEditorDialog
                val updatedPrompts = if (isCreating) {
                    val list = cur.prompts.toMutableList()
                    val historyIdx = list.indexOfFirst { it.identifier == StandardPresetMarkers.CHAT_HISTORY }
                    when {
                        savedBlock.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH -> list.add(savedBlock)
                        insertPlacement == 0 && historyIdx >= 0 -> list.add(historyIdx, savedBlock)
                        else -> list.add(savedBlock)
                    }
                    list
                } else {
                    cur.prompts.map { if (it.identifier == savedBlock.identifier) savedBlock else it }
                }
                draftPreset = cur.copy(prompts = updatedPrompts)
                editingBlock = null
                showAddBlockDialog = false
                haptics.perform(HapticPattern.Pop)
            },
            onDelete = if (!isCreating && !initial.marker && initial.identifier !in StandardPresetMarkers.BUILT_IN_SYSTEM_SLOTS) {
                {
                    val cur = draftPreset ?: return@PromptBlockEditorDialog
                    draftPreset = cur.copy(prompts = cur.prompts.filterNot { it.identifier == initial.identifier })
                    editingBlock = null
                    haptics.perform(HapticPattern.Pop)
                }
            } else null,
        )
    }

    // POPUP 5: Delete Confirmation Dialog
    DomChatDestructiveConfirmDialog(
        visible = showDeleteConfirm && savedPreset != null,
        title = "Delete \"${savedPreset?.name.orEmpty()}\"?",
        consequence = "This cannot be undone. Chats using this preset will fall back to Default.",
        onConfirm = { deleteCurrent() },
        onDismiss = { showDeleteConfirm = false },
    )

    // POPUP 6: Create / Edit SillyTavern Regex Script Dialog
    val activeRegexEdit = editingRegexTarget
    val activeRegexCreateScope = creatingRegexScope
    if (activeRegexEdit != null || activeRegexCreateScope != null) {
        val scopeKey = activeRegexEdit?.first ?: activeRegexCreateScope ?: "global"
        val isCreating = activeRegexEdit == null
        val initialRule = activeRegexEdit?.second ?: PresetRegexRule(
            id = UUID.randomUUID().toString(),
            scriptName = "",
            enabled = true,
            findRegex = "",
            replaceString = "",
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
            promptOnly = false,
        )
        RegexRuleEditorDialog(
            rule = initialRule,
            isCreating = isCreating,
            scopeLabel = if (scopeKey == "preset") "Preset Regex" else "Global Regex",
            onDismiss = {
                editingRegexTarget = null
                creatingRegexScope = null
            },
            onSave = { savedRule ->
                if (scopeKey == "preset") {
                    val cur = draftPreset
                    if (cur != null) {
                        val updated = if (isCreating) cur.regexes + savedRule else cur.regexes.map { if (it.id == savedRule.id) savedRule else it }
                        persistPresetRegexes(cur.id, updated)
                    }
                } else {
                    val updated = if (isCreating) globalRegexes + savedRule else globalRegexes.map { if (it.id == savedRule.id) savedRule else it }
                    persistGlobalRegexes(updated)
                }
                editingRegexTarget = null
                creatingRegexScope = null
                haptics.perform(HapticPattern.Pop)
            },
            onExportSingle = if (!isCreating) {
                { ruleToExport ->
                    haptics.perform(HapticPattern.Pop)
                    pendingRegexExportJson = SillyTavernRegexCodec.exportSingleRegexJson(ruleToExport)
                    val safe = ruleToExport.scriptName.ifBlank { "regex_script" }.replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                    exportRegexLauncher.launch("regex-$safe.json")
                }
            } else null,
            onDelete = if (!isCreating) {
                {
                    if (scopeKey == "preset") {
                        val cur = draftPreset
                        if (cur != null) {
                            persistPresetRegexes(cur.id, cur.regexes.filterNot { it.id == initialRule.id })
                        }
                    } else {
                        persistGlobalRegexes(globalRegexes.filterNot { it.id == initialRule.id })
                    }
                    editingRegexTarget = null
                    haptics.perform(HapticPattern.Pop)
                }
            } else null,
        )
    }
}

/**
 * Tab 0: Dedicated LazyColumn using the exact same `ReorderableItem` + `longPressDraggableHandle`
 * pattern as `SettingProviderPage` + local drag buffer from `SettingLorebooksPage` so dragging
 * never causes `isDirty` layout jumps mid-drag and edges fade smoothly.
 */
@Composable
private fun PromptStackTabContent(
    currentDraft: ChatPreset,
    isDirty: Boolean,
    onCommitOrder: (List<PresetPromptBlock>) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onEditBlock: (PresetPromptBlock) -> Unit,
    onDeleteBlock: (PresetPromptBlock, Int) -> Unit,
    onAddBlock: () -> Unit,
    onSave: () -> Unit,
) {
    val haptics = rememberPremiumHaptics()
    val density = LocalDensity.current
    val lazyListState = rememberLazyListState()

    var orderedPrompts by remember(currentDraft.id) { mutableStateOf(currentDraft.prompts) }
    var isReordering by remember { mutableStateOf(false) }

    // Swipe-to-delete neighbor physics matching SettingProviderPage
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isUnlocked by remember { mutableStateOf(false) }
    var neighborsUnlocked by remember { mutableStateOf(false) }
    if (dragOffset == 0f && neighborsUnlocked) {
        neighborsUnlocked = false
    }

    LaunchedEffect(currentDraft.prompts, isReordering) {
        if (!isReordering) {
            orderedPrompts = currentDraft.prompts
        }
    }

    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromIdx = from.index
        val toIdx = to.index
        if (fromIdx in orderedPrompts.indices && toIdx in orderedPrompts.indices && fromIdx != toIdx) {
            orderedPrompts = orderedPrompts.toMutableList().apply {
                add(toIdx, removeAt(fromIdx))
            }
        }
    }

    val canScrollBackward by remember { derivedStateOf { lazyListState.canScrollBackward } }
    val topFadeProgress by animateFloatAsState(
        targetValue = if (canScrollBackward) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "prompt_stack_top_fade",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Prompt Order (${orderedPrompts.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.88f),
            )
            Text(
                text = "Hold handle to reorder · Swipe to delete",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.48f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .settingsEdgeBlur(listState = lazyListState)
                    .fadeEdges(topProgress = topFadeProgress, fadeHeight = 96f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = orderedPrompts,
                    key = { _, block -> block.identifier },
                ) { index, block ->
                    val isCoreHistory = block.identifier == StandardPresetMarkers.CHAT_HISTORY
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
                    } else 0f

                    ReorderableItem(
                        state = reorderableState,
                        key = block.identifier,
                    ) { isDragging ->
                        val unifiedCardShape = RoundedCornerShape(16.dp)
                        val dragLiftScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.025f else 1f,
                            animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
                            label = "prompt_drag_lift",
                        )
                        PhysicsSwipeToDelete(
                            position = ItemPosition.ONLY,
                            groupCornerRadius = 16.dp,
                            itemCornerRadius = 16.dp,
                            deleteEnabled = !isCoreHistory,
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
                                orderedPrompts = orderedPrompts.filterNot { it.identifier == block.identifier }
                                onDeleteBlock(block, index)
                            },
                            modifier = Modifier
                                .scale(dragLiftScale)
                                .fillMaxWidth(),
                        ) { _ ->
                            Surface(
                                onClick = { if (!isReordering) onEditBlock(block) },
                                shape = unifiedCardShape,
                                color = PureBlack,
                                border = BorderStroke(
                                    width = if (isDragging) 1.dp else 0.5.dp,
                                    brush = if (isDragging) LiquidGlassTokens.SpecularBorderBrush else SettingCardBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .padding(start = 2.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.longPressDraggableHandle(
                                            onDragStarted = {
                                                isReordering = true
                                                haptics.perform(HapticPattern.Pop)
                                            },
                                            onDragStopped = {
                                                haptics.perform(HapticPattern.Thud)
                                                isReordering = false
                                                if (orderedPrompts != currentDraft.prompts) {
                                                    onCommitOrder(orderedPrompts)
                                                }
                                            },
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragIndicator,
                                            contentDescription = "Drag to reorder",
                                            tint = Color.White.copy(alpha = 0.58f),
                                        )
                                    }
                                    PresetMiniTag(presetBlockTagLabel(block))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = block.name,
                                            fontSize = 13.5.sp,
                                            lineHeight = 17.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (block.enabled) Color.White else Color.White.copy(alpha = 0.45f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub = if (block.marker) {
                                            StandardPresetMarkers.subtitleForMarker(block.identifier)
                                        } else if (block.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH) {
                                            "In-Chat @ Depth ${block.injectionDepth} · ${block.role.name.lowercase().replaceFirstChar { it.uppercase() }}"
                                        } else {
                                            block.content.replace('\n', ' ').trim().ifBlank { "Tap to add instructions" }
                                        }
                                        Text(
                                            text = sub,
                                            fontSize = 11.5.sp,
                                            lineHeight = 14.5.sp,
                                            color = Color.White.copy(alpha = 0.52f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    if (isCoreHistory) {
                                        PresetMiniTag("Core")
                                    } else {
                                        HapticSwitch(
                                            checked = block.enabled,
                                            onCheckedChange = { enabled -> onToggleBlock(block.identifier, enabled) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Smooth faded bottom chin overlay + floating action buttons
            BottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingActionButton(
                    text = "Add Prompt Block",
                    icon = Icons.Rounded.Add,
                    primary = false,
                    onClick = onAddBlock,
                )
                if (isDirty) {
                    SettingActionButton(
                        text = "Save Changes",
                        icon = Icons.Rounded.Check,
                        primary = true,
                        onClick = onSave,
                    )
                }
            }
        }
    }
}

/**
 * Tab 2: Animated Sampler Overrides (with ALL SillyTavern & Domchat sampler fields)
 * plus Formatting & Post-Processing in clean black glassy SettingsGroup cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SamplersAndFormattingTab(
    currentDraft: ChatPreset,
    onUpdateDraft: (ChatPreset) -> Unit,
) {
    val haptics = rememberPremiumHaptics()
    val samplers = currentDraft.samplers
    val formatting = currentDraft.formatting

    var maxTokensText by remember(currentDraft.id, samplers.maxResponseTokens) {
        mutableStateOf(samplers.maxResponseTokens?.toString().orEmpty())
    }
    var maxContextText by remember(currentDraft.id, samplers.maxContextTokens) {
        mutableStateOf(samplers.maxContextTokens?.toString().orEmpty())
    }
    var stopSeqText by remember(currentDraft.id, samplers.stopSequences) {
        mutableStateOf(samplers.stopSequences.joinToString("\n"))
    }

    val samplersListState = rememberLazyListState()
    val samplersCanScrollBack by remember { derivedStateOf { samplersListState.canScrollBackward } }
    val samplersTopFade by animateFloatAsState(
        targetValue = if (samplersCanScrollBack) 1f else 0f,
        animationSpec = tween(200),
        label = "samplers_top_fade",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = samplersListState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = samplersListState)
                .fadeEdges(topProgress = samplersTopFade, fadeHeight = 96f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "sampler_overrides_group") {
                SettingsGroup(title = "Sampler Overrides") {
                    SettingGroupItem(
                        title = "Override Character Samplers",
                        subtitle = "When off, each character's own model settings are used",
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        trailing = {
                            HapticSwitch(
                                checked = samplers.enabled,
                                onCheckedChange = { enabled ->
                                    onUpdateDraft(currentDraft.copy(samplers = samplers.copy(enabled = enabled)))
                                },
                            )
                        },
                    )

                ExpandableContent(visible = samplers.enabled) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Temperature",
                            subtitle = "Higher values increase creativity and randomness",
                            value = samplers.temperature,
                            defaultValue = 1.0f,
                            range = 0f..2f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(temperature = if (on) 1.0f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(temperature = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Top P",
                            subtitle = "Limits choices to top cumulative probability",
                            value = samplers.topP,
                            defaultValue = 0.95f,
                            range = 0f..1f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topP = if (on) 0.95f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topP = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableIntSamplerSlider(
                            title = "Top K",
                            subtitle = "Limits token selection to top K candidates",
                            value = samplers.topK,
                            defaultValue = 40,
                            range = 1..100,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topK = if (on) 40 else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topK = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Min P",
                            subtitle = "Filters unlikely tokens relative to top choice",
                            value = samplers.minP,
                            defaultValue = 0.05f,
                            range = 0f..1f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(minP = if (on) 0.05f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(minP = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Top A",
                            subtitle = "Dynamic probability threshold based on top token",
                            value = samplers.topA,
                            defaultValue = 0.1f,
                            range = 0f..1f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topA = if (on) 0.1f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(topA = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Repetition Penalty",
                            subtitle = "Penalizes repeating tokens already in context",
                            value = samplers.repetitionPenalty,
                            defaultValue = 1.08f,
                            range = 1f..2f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(repetitionPenalty = if (on) 1.08f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(repetitionPenalty = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Frequency Penalty",
                            subtitle = "Reduces repeating the exact same words",
                            value = samplers.frequencyPenalty,
                            defaultValue = 0.1f,
                            range = -2f..2f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(frequencyPenalty = if (on) 0.1f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(frequencyPenalty = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        ToggleableSamplerSlider(
                            title = "Presence Penalty",
                            subtitle = "Encourages introducing new topics",
                            value = samplers.presencePenalty,
                            defaultValue = 0.1f,
                            range = -2f..2f,
                            onToggle = { on ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(presencePenalty = if (on) 0.1f else null)))
                            },
                            onValueChange = { v ->
                                onUpdateDraft(currentDraft.copy(samplers = samplers.copy(presencePenalty = v)))
                            },
                        )

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        // Max Response Tokens
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = "Max Response Tokens",
                                        fontSize = 14.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Maximum length of each AI reply",
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        color = Color.White.copy(alpha = 0.54f),
                                    )
                                }
                                PresetMiniTag(samplers.maxResponseTokens?.toString() ?: "Auto")
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf<Int?>(null, 512, 1024, 2048, 4096, 8192).forEach { opt ->
                                    SettingActionButton(
                                        text = opt?.toString() ?: "Auto",
                                        primary = samplers.maxResponseTokens == opt,
                                        onClick = {
                                            haptics.perform(HapticPattern.Pop)
                                            maxTokensText = opt?.toString().orEmpty()
                                            onUpdateDraft(currentDraft.copy(samplers = samplers.copy(maxResponseTokens = opt)))
                                        },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = maxTokensText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(6)
                                    maxTokensText = digits
                                    onUpdateDraft(currentDraft.copy(samplers = samplers.copy(maxResponseTokens = digits.toIntOrNull()?.takeIf { it > 0 })))
                                },
                                label = { Text("Custom Max Response Tokens") },
                                placeholder = { Text("Leave empty for Auto") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                shape = SettingFieldShape,
                                colors = appFieldColors(),
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        // Max Context Tokens
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = "Max Context Tokens",
                                        fontSize = 14.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Optional ST context size target",
                                        fontSize = 11.5.sp,
                                        lineHeight = 14.sp,
                                        color = Color.White.copy(alpha = 0.54f),
                                    )
                                }
                                PresetMiniTag(samplers.maxContextTokens?.toString() ?: "Auto")
                            }
                            OutlinedTextField(
                                value = maxContextText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(7)
                                    maxContextText = digits
                                    onUpdateDraft(currentDraft.copy(samplers = samplers.copy(maxContextTokens = digits.toIntOrNull()?.takeIf { it > 0 })))
                                },
                                label = { Text("Max Context Tokens") },
                                placeholder = { Text("e.g. 32768 (empty = Auto)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                shape = SettingFieldShape,
                                colors = appFieldColors(),
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        // Stop Sequences
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Stop Sequences",
                                fontSize = 14.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = "One sequence per line where generation should halt",
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                color = Color.White.copy(alpha = 0.54f),
                            )
                            OutlinedTextField(
                                value = stopSeqText,
                                onValueChange = { raw ->
                                    stopSeqText = raw
                                    val list = raw.lines().filter { it.isNotEmpty() }
                                    onUpdateDraft(currentDraft.copy(samplers = samplers.copy(stopSequences = list)))
                                },
                                placeholder = { Text("Leave empty for none") },
                                minLines = 2,
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.White,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                shape = SettingFieldShape,
                                colors = appFieldColors(),
                            )
                        }
                    }
                }
            }
        }

        item(key = "formatting_group") {
            SettingsGroup(title = "Formatting & Post-Processing") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Prompt Post-Processing",
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = postProcessingDescription(formatting.postProcessing),
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.56f),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            PromptPostProcessingMode.NONE to "None",
                            PromptPostProcessingMode.MERGE_CONSECUTIVE to "Merge",
                            PromptPostProcessingMode.SEMI_STRICT to "Semi-Strict",
                            PromptPostProcessingMode.STRICT to "Strict",
                            PromptPostProcessingMode.SINGLE_USER to "Single User",
                        ).forEach { (mode, label) ->
                            SettingActionButton(
                                text = label,
                                primary = formatting.postProcessing == mode,
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    onUpdateDraft(currentDraft.copy(formatting = formatting.copy(postProcessing = mode)))
                                },
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Assistant Prefill",
                            fontSize = 14.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            text = "Optional opening words for the AI reply (Claude / OpenRouter)",
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = Color.White.copy(alpha = 0.56f),
                        )
                    }
                    OutlinedTextField(
                        value = formatting.assistantPrefill,
                        onValueChange = { v ->
                            onUpdateDraft(currentDraft.copy(formatting = formatting.copy(assistantPrefill = v)))
                        },
                        placeholder = { Text("Leave empty for none") },
                        keyboardOptions = SentenceCapitalizationKeyboardOptions,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        shape = SettingFieldShape,
                        colors = appFieldColors(),
                    )
                }
            }
        }
        }
        BottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Tab 3: Clean, properly aligned Export & Backup tab matching Domchat's SettingsGroup design.
 */
@Composable
private fun ExportTabContent(
    currentDraft: ChatPreset,
    onExportJson: () -> Unit,
    onShareJson: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val exportListState = rememberLazyListState()
    val exportCanScrollBack by remember { derivedStateOf { exportListState.canScrollBackward } }
    val exportTopFade by animateFloatAsState(
        targetValue = if (exportCanScrollBack) 1f else 0f,
        animationSpec = tween(200),
        label = "export_top_fade",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = exportListState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = exportListState)
                .fadeEdges(topProgress = exportTopFade, fadeHeight = 96f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        item(key = "export_summary") {
            SettingsGroup(title = "Preset Summary") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SummaryStatRow("Name", currentDraft.name)
                    SummaryStatRow(
                        "Prompt Blocks",
                        "${currentDraft.prompts.count { it.enabled }} / ${currentDraft.prompts.size} enabled"
                    )
                    SummaryStatRow(
                        "Bundled Regex Scripts",
                        "${currentDraft.regexes.count { it.enabled }} / ${currentDraft.regexes.size} enabled"
                    )
                    SummaryStatRow(
                        "Sampler Overrides",
                        if (currentDraft.samplers.enabled) "Active" else "Off (Character defaults)"
                    )
                    SummaryStatRow(
                        "ST Metadata Preserved",
                        if (currentDraft.preservedExtraJson.isNotEmpty()) "${currentDraft.preservedExtraJson.size} extra keys" else "Standard"
                    )
                }
            }
        }

        item(key = "export_actions") {
            SettingsGroup(title = "Export & Backup") {
                SettingGroupItem(
                    title = "Export SillyTavern JSON",
                    subtitle = "Save prompts, prompt_order, samplers & regexes as .json",
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailing = {
                        SettingActionButton(text = "Export", primary = true, onClick = onExportJson)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onExportJson,
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                SettingGroupItem(
                    title = "Share JSON",
                    subtitle = "Send preset file via Android share sheet",
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailing = {
                        SettingActionButton(text = "Share", primary = false, onClick = onShareJson)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onShareJson,
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                SettingGroupItem(
                    title = "Duplicate Preset",
                    subtitle = "Create an editable copy to experiment safely",
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailing = {
                        SettingActionButton(text = "Copy", primary = false, onClick = onDuplicate)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onDuplicate,
                )
            }
        }

        item(key = "danger_zone") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                RedDeleteButton(
                    text = "Delete Preset",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDelete,
                )
            }
        }
        }
        BottomFadeChin(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptBlockEditorDialog(
    block: PresetPromptBlock,
    isCreating: Boolean,
    isAfterHistoryByDefault: Boolean,
    onDismiss: () -> Unit,
    onSave: (PresetPromptBlock, Int) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val haptics = rememberPremiumHaptics()
    var name by remember(block.identifier) { mutableStateOf(block.name) }
    var role by remember(block.identifier) { mutableStateOf(block.role) }
    var position by remember(block.identifier) { mutableStateOf(block.injectionPosition) }
    var relativePlacement by remember(block.identifier) { mutableIntStateOf(if (isAfterHistoryByDefault) 1 else 0) }
    var depthText by remember(block.identifier) { mutableStateOf(block.injectionDepth.toString()) }
    var content by remember(block.identifier) { mutableStateOf(block.content) }
    var enabled by remember(block.identifier) { mutableStateOf(block.enabled) }

    PresetGlassDialog(
        title = when {
            block.marker -> block.name
            isCreating -> "Add Prompt Block"
            else -> "Edit Prompt Block"
        },
        subtitle = if (block.marker) {
            "Dynamic marker slot (hold handle in list to reorder)"
        } else {
            null
        },
        onDismiss = onDismiss,
        footerLeft = if (!block.marker && onDelete != null) {
            {
                RedDeleteButton(
                    text = "Delete",
                    onClick = {
                        haptics.perform(HapticPattern.Tick)
                        onDelete()
                    },
                )
            }
        } else null,
        footer = {
            if (block.marker) {
                SettingActionButton(
                    "Done",
                    primary = true,
                    onClick = {
                        haptics.perform(HapticPattern.Pop)
                        onSave(block.copy(enabled = enabled), 0)
                    },
                )
            } else {
                SettingActionButton(
                    "Cancel",
                    primary = false,
                    onClick = {
                        haptics.perform(HapticPattern.Tick)
                        onDismiss()
                    },
                )
                SettingActionButton(
                    text = if (isCreating) "Add Block" else "Save",
                    primary = true,
                    onClick = {
                        haptics.perform(HapticPattern.Pop)
                        val updated = block.copy(
                            name = name.trim().ifBlank { "Custom Prompt" },
                            role = role,
                            content = content,
                            enabled = enabled,
                            injectionPosition = position,
                            injectionDepth = depthText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        )
                        onSave(updated, relativePlacement)
                    },
                )
            }
        },
    ) {
        if (block.marker) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = StandardPresetMarkers.subtitleForMarker(block.identifier),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = Color.White.copy(alpha = 0.78f),
                )
                if (block.identifier != StandardPresetMarkers.CHAT_HISTORY) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Include in prompt", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
                            HapticSwitch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Block Name") },
                    placeholder = { Text("e.g. Writing Style, Formatting Rules") },
                    singleLine = true,
                    keyboardOptions = SentenceCapitalizationKeyboardOptions,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SettingFieldShape,
                    colors = appFieldColors(),
                )

                // Role segmented control
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Role", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.65f))
                    Surface(
                        shape = ActionBtnShape,
                        color = PureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            listOf(
                                PresetBlockRole.SYSTEM to "System",
                                PresetBlockRole.USER to "User",
                                PresetBlockRole.ASSISTANT to "Assistant",
                            ).forEach { (opt, label) ->
                                val selected = role == opt
                                val shape = RoundedCornerShape(9.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) PureBlack else Color.Transparent)
                                        .then(
                                            if (selected) Modifier.border(1.dp, LiquidGlassTokens.SpecularBorderBrush, shape)
                                            else Modifier
                                        )
                                        .clickable {
                                            haptics.perform(HapticPattern.Pop)
                                            role = opt
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }

                // Placement
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Placement", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.65f))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isCreating) {
                            SettingActionButton(
                                text = "Before Chat",
                                primary = position == PresetBlockPosition.RELATIVE && relativePlacement == 0,
                                onClick = {
                                    position = PresetBlockPosition.RELATIVE
                                    relativePlacement = 0
                                },
                            )
                            SettingActionButton(
                                text = "After Chat",
                                primary = position == PresetBlockPosition.RELATIVE && relativePlacement == 1,
                                onClick = {
                                    position = PresetBlockPosition.RELATIVE
                                    relativePlacement = 1
                                },
                            )
                        } else {
                            SettingActionButton(
                                text = "In Stack Order",
                                primary = position == PresetBlockPosition.RELATIVE,
                                onClick = { position = PresetBlockPosition.RELATIVE },
                            )
                        }
                        SettingActionButton(
                            text = "In-Chat @ Depth",
                            primary = position == PresetBlockPosition.IN_CHAT_DEPTH,
                            onClick = { position = PresetBlockPosition.IN_CHAT_DEPTH },
                        )
                    }

                    ExpandableContent(visible = position == PresetBlockPosition.IN_CHAT_DEPTH) {
                        OutlinedTextField(
                            value = depthText,
                            onValueChange = { raw -> depthText = raw.filter { it.isDigit() }.take(3) },
                            label = { Text("Depth (0 = very end of chat)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            shape = SettingFieldShape,
                            colors = appFieldColors(),
                        )
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Prompt Content") },
                    placeholder = { Text("Write instructions... Supports {{char}}, {{user}}, {{persona}}") },
                    keyboardOptions = SentenceCapitalizationKeyboardOptions,
                    minLines = 4,
                    maxLines = 7,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp,
                        color = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = SettingFieldShape,
                    colors = appFieldColors(),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("{{char}}", "{{user}}", "{{persona}}", "{{scenario}}", "{{time}}").forEach { macro ->
                        val chipShape = RoundedCornerShape(8.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(PureBlack)
                                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, chipShape)
                                .clickable {
                                    haptics.perform(HapticPattern.Pop)
                                    content = if (content.isEmpty() || content.endsWith(" ") || content.endsWith("\n")) {
                                        content + macro
                                    } else {
                                        "$content $macro"
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = macro,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegexRuleEditorDialog(
    rule: PresetRegexRule,
    isCreating: Boolean,
    scopeLabel: String,
    onDismiss: () -> Unit,
    onSave: (PresetRegexRule) -> Unit,
    onExportSingle: ((PresetRegexRule) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val haptics = rememberPremiumHaptics()
    var scriptName by remember(rule.id) { mutableStateOf(rule.scriptName) }
    var findRegex by remember(rule.id) { mutableStateOf(rule.findRegex) }
    var replaceString by remember(rule.id) { mutableStateOf(rule.replaceString) }
    var placements by remember(rule.id) { mutableStateOf(rule.placement.toSet()) }
    var markdownOnly by remember(rule.id) { mutableStateOf(rule.markdownOnly) }
    var promptOnly by remember(rule.id) { mutableStateOf(rule.promptOnly) }
    var runOnEdit by remember(rule.id) { mutableStateOf(rule.runOnEdit) }
    var substituteRegex by remember(rule.id) { mutableIntStateOf(rule.substituteRegex.coerceIn(0, 2)) }
    var minDepthText by remember(rule.id) { mutableStateOf(rule.minDepth?.toString().orEmpty()) }
    var maxDepthText by remember(rule.id) { mutableStateOf(rule.maxDepth?.toString().orEmpty()) }
    var trimStringsText by remember(rule.id) { mutableStateOf(rule.trimStrings.joinToString("\n")) }
    var showAdvanced by remember(rule.id) {
        mutableStateOf(
            rule.minDepth != null || rule.maxDepth != null || rule.trimStrings.isNotEmpty() || rule.substituteRegex != 0
        )
    }

    val regexError = remember(findRegex) {
        SillyTavernRegexCodec.validateFindRegex(findRegex)
    }

    fun buildCurrentRule(): PresetRegexRule = rule.copy(
        scriptName = scriptName.trim().ifBlank { "Untitled Regex" },
        findRegex = findRegex,
        replaceString = replaceString,
        placement = placements.toList().ifEmpty { listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT) },
        markdownOnly = markdownOnly,
        promptOnly = promptOnly,
        runOnEdit = runOnEdit,
        substituteRegex = substituteRegex.coerceIn(0, 2),
        minDepth = minDepthText.trim().toIntOrNull(),
        maxDepth = maxDepthText.trim().toIntOrNull(),
        trimStrings = trimStringsText.lines().filter { it.isNotEmpty() },
    )

    PresetGlassDialog(
        title = if (isCreating) "Add $scopeLabel" else "Edit $scopeLabel",
        subtitle = "Supports /pattern/gi, {{match}}, \$1, and HTML/CSS",
        onDismiss = onDismiss,
        footerLeft = if (onDelete != null || onExportSingle != null) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onDelete != null) {
                        RedDeleteButton(text = "Delete", onClick = onDelete)
                    }
                    if (onExportSingle != null) {
                        Surface(
                            onClick = { onExportSingle(buildCurrentRule()) },
                            shape = ActionBtnShape,
                            color = PureBlack,
                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileUpload,
                                    contentDescription = "Export ST Regex JSON",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else null,
        footer = {
            SettingActionButton("Cancel", primary = false, onClick = onDismiss)
            SettingActionButton(
                text = if (isCreating) "Add Rule" else "Save",
                primary = regexError == null,
                onClick = {
                    if (regexError != null) {
                        haptics.perform(HapticPattern.Error)
                    } else {
                        onSave(buildCurrentRule())
                    }
                },
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = scriptName,
                onValueChange = { scriptName = it },
                label = { Text("Script Name") },
                placeholder = { Text("e.g. Colored Dialogue, Status Dropdown") },
                singleLine = true,
                keyboardOptions = SentenceCapitalizationKeyboardOptions,
                modifier = Modifier.fillMaxWidth(),
                shape = SettingFieldShape,
                colors = appFieldColors(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                OutlinedTextField(
                    value = findRegex,
                    onValueChange = { findRegex = it },
                    label = { Text("Find Regex") },
                    placeholder = { Text("""e.g. /"([^"]+)"/g""") },
                    isError = regexError != null,
                    minLines = 2,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = SettingFieldShape,
                    colors = appFieldColors(),
                )
                if (regexError != null) {
                    Text(
                        text = "Invalid regex: $regexError",
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = DestructiveRedSolid,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            OutlinedTextField(
                value = replaceString,
                onValueChange = { replaceString = it },
                label = { Text("Replace With") },
                placeholder = { Text("HTML, CSS, or replacement text (empty = strip match)") },
                minLines = 3,
                maxLines = 6,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 17.sp,
                    color = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = SettingFieldShape,
                colors = appFieldColors(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("{{match}}", "\$1", "\$2", "<details><summary>...</summary>{{match}}</details>").forEach { snippet ->
                    val label = if (snippet.startsWith("<details>")) "<details>" else snippet
                    Surface(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            replaceString += snippet
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = PureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Applies To", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.65f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        PresetRegexRule.PLACEMENT_AI_OUTPUT to "AI Output",
                        PresetRegexRule.PLACEMENT_USER_INPUT to "User Input",
                        PresetRegexRule.PLACEMENT_WORLD_INFO to "World Info",
                        PresetRegexRule.PLACEMENT_REASONING to "Reasoning",
                    ).forEach { (code, label) ->
                        val selected = code in placements || (code == PresetRegexRule.PLACEMENT_USER_INPUT && 0 in placements)
                        SettingActionButton(
                            text = label,
                            primary = selected,
                            onClick = {
                                haptics.perform(HapticPattern.Pop)
                                placements = if (selected) placements - code - (if (code == 1) 0 else -1) else placements + code
                            },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Mode", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.65f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SettingActionButton(
                        text = "Display Only",
                        primary = markdownOnly,
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            markdownOnly = !markdownOnly
                        },
                    )
                    SettingActionButton(
                        text = "Prompt Only",
                        primary = promptOnly,
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            promptOnly = !promptOnly
                        },
                    )
                    SettingActionButton(
                        text = "Run on Edit",
                        primary = runOnEdit,
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            runOnEdit = !runOnEdit
                        },
                    )
                }
                val modeSummary = when {
                    markdownOnly && promptOnly -> "Visual display + outgoing prompt (saved message untouched)."
                    markdownOnly -> "Visual display only (preserves raw saved message)."
                    promptOnly -> "Outgoing LLM prompt only (hidden from saved chat)."
                    else -> "Permanent edit on newly sent/generated messages."
                }
                Text(
                    text = modeSummary,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = Color.White.copy(alpha = 0.50f),
                )
            }

            Surface(
                onClick = {
                    haptics.perform(HapticPattern.Pop)
                    showAdvanced = !showAdvanced
                },
                shape = ActionBtnShape,
                color = PureBlack,
                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Advanced (Depth & Trim)", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.8f))
                    Icon(
                        imageVector = if (showAdvanced) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            ExpandableContent(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = minDepthText,
                            onValueChange = { raw -> minDepthText = raw.filter { it.isDigit() }.take(4) },
                            label = { Text("Min Depth") },
                            placeholder = { Text("None") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = SettingFieldShape,
                            colors = appFieldColors(),
                        )
                        OutlinedTextField(
                            value = maxDepthText,
                            onValueChange = { raw -> maxDepthText = raw.filter { it.isDigit() }.take(4) },
                            label = { Text("Max Depth") },
                            placeholder = { Text("None") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = SettingFieldShape,
                            colors = appFieldColors(),
                        )
                    }
                    OutlinedTextField(
                        value = trimStringsText,
                        onValueChange = { trimStringsText = it },
                        label = { Text("Trim Out (one per line)") },
                        placeholder = { Text("Substrings to strip from {{match}}") },
                        minLines = 2,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = SettingFieldShape,
                        colors = appFieldColors(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Substitute Macros in Pattern", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.65f))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(0 to "Don't Substitute", 1 to "Raw", 2 to "Regex-Escaped").forEach { (mode, label) ->
                                SettingActionButton(
                                    text = label,
                                    primary = substituteRegex == mode,
                                    onClick = {
                                        haptics.perform(HapticPattern.Pop)
                                        substituteRegex = mode
                                    },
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
private fun ToggleableSamplerSlider(
    title: String,
    subtitle: String,
    value: Float?,
    defaultValue: Float,
    range: ClosedFloatingPointRange<Float>,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    if (value != null) {
                        PresetMiniTag(String.format(Locale.US, "%.2f", value))
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = Color.White.copy(alpha = 0.54f),
                )
            }
            Spacer(Modifier.width(8.dp))
            HapticSwitch(
                checked = value != null,
                onCheckedChange = onToggle,
            )
        }
        ExpandableContent(visible = value != null) {
            val currentVal = (value ?: defaultValue).coerceIn(range.start, range.endInclusive)
            DomChatSlider(
                value = currentVal,
                onValueChange = { raw ->
                    val snapped = (raw * 100f).roundToInt() / 100f
                    onValueChange(snapped)
                },
                valueRange = range,
                label = title,
                valueText = String.format(java.util.Locale.US, "%.2f", currentVal),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun ToggleableIntSamplerSlider(
    title: String,
    subtitle: String,
    value: Int?,
    defaultValue: Int,
    range: IntRange,
    onToggle: (Boolean) -> Unit,
    onValueChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    if (value != null) {
                        PresetMiniTag("$value")
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = Color.White.copy(alpha = 0.54f),
                )
            }
            Spacer(Modifier.width(8.dp))
            HapticSwitch(
                checked = value != null,
                onCheckedChange = onToggle,
            )
        }
        ExpandableContent(visible = value != null) {
            val currentInt = (value ?: defaultValue).coerceIn(range.first, range.last)
            DomChatSlider(
                value = currentInt.toFloat(),
                onValueChange = { raw -> onValueChange(raw.roundToInt().coerceIn(range.first, range.last)) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                label = title,
                valueText = "$currentInt",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }
    }
}

/**
 * Pure black AMOLED glassy dialog matching `SettingPersonaPage`, with a fixed header,
 * scrollable body, and PINNED action footer so buttons are always visible without scrolling.
 */
@Composable
private fun PresetGlassDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    footerLeft: (@Composable () -> Unit)? = null,
    footer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val dialogHaptics = rememberPremiumHaptics()
    ApplyDialogWindowBlur()
    val dialogShape = AppShapes.SettingDialog
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = Color.Transparent,
        confirmButton = {},
        text = {
            Surface(
                shape = dialogShape,
                color = PureBlack,
                border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderBrush),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Fixed Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = title,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                dialogHaptics.perform(HapticPattern.Tick)
                                onDismiss()
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.09f), thickness = 0.5.dp)

                    // Scrollable Body with pure black edge fades (no RenderEffect blur inside dialogs so white hazy bands never appear)
                    val dialogScrollState = rememberScrollState()
                    val dialogCanScrollUp by remember { derivedStateOf { dialogScrollState.value > 0 } }
                    val dialogCanScrollDown by remember { derivedStateOf { dialogScrollState.value < dialogScrollState.maxValue } }
                    val dialogTopFade by animateFloatAsState(if (dialogCanScrollUp) 1f else 0f, tween(180), label = "dlg_top_fade")
                    val dialogBottomFade by animateFloatAsState(if (dialogCanScrollDown) 1f else 0f, tween(180), label = "dlg_bot_fade")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 390.dp)
                            .clipToBounds(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fadeEdges(
                                    topProgress = { dialogTopFade },
                                    bottomProgress = { dialogBottomFade },
                                    fadeHeight = 56f,
                                    edgeColor = PureBlack,
                                )
                                .verticalScroll(dialogScrollState),
                        ) {
                            content()
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.09f), thickness = 0.5.dp)

                    // Pinned Action Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (footerLeft != null) {
                            footerLeft()
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            footer()
                        }
                    }
                }
            }
        },
    )
}

/**
 * Smooth bottom chin fade matching `SettingProviderPage` and `SettingLorebooksPage`.
 */
@Composable
private fun BottomFadeChin(modifier: Modifier = Modifier) {
    me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge(
        modifier = modifier,
        height = 96.dp,
        fromTop = false,
    )
}

/**
 * Domchat Settings rectangular-rounded button (`12.dp` corners, pure black + specular border, zero grey).
 */
@Composable
private fun SettingActionButton(
    text: String,
    primary: Boolean,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ActionBtnShape,
        color = PureBlack,
        border = BorderStroke(
            width = if (primary) 1.dp else 0.5.dp,
            brush = if (primary) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        ),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = if (primary) FontWeight.Bold else FontWeight.SemiBold,
                color = if (primary) Color.White else Color.White.copy(alpha = 0.84f),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/**
 * Solid red destructive button with pure white icon and pure white text.
 */
@Composable
private fun RedDeleteButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ActionBtnShape,
        color = DestructiveRedSolid,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PresetStarterCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = PureBlack,
        border = BorderStroke(
            width = if (highlighted) 1.dp else 0.5.dp,
            brush = if (highlighted) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
            Text(title, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, fontSize = 11.sp, lineHeight = 14.sp, color = Color.White.copy(alpha = 0.56f))
        }
    }
}

@Composable
private fun SummaryStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.5.sp, lineHeight = 16.sp, color = Color.White.copy(alpha = 0.62f))
        Text(
            text = value,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RegexSectionHeaderRow(
    title: String,
    count: Int,
    onImport: () -> Unit,
    onAdd: () -> Unit,
    onExportAll: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count > 0) {
                PresetMiniTag("$count")
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (onExportAll != null) {
                Surface(
                    onClick = onExportAll,
                    shape = ActionBtnShape,
                    color = PureBlack,
                    border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                ) {
                    Box(
                        modifier = Modifier.size(30.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = "Export regex scripts",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            SettingActionButton(text = "Import", primary = false, onClick = onImport)
            SettingActionButton(text = "Add", icon = Icons.Rounded.Add, primary = true, onClick = onAdd)
        }
    }
}

@Composable
private fun RegexEmptyCard(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureBlack,
        border = BorderStroke(0.5.dp, SettingCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun PresetRegexRuleCard(
    rule: PresetRegexRule,
    scopeBadge: String,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val patternError = remember(rule.findRegex) {
        SillyTavernRegexCodec.validateFindRegex(rule.findRegex)
    }
    val rowShape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        shape = rowShape,
        color = PureBlack,
        border = BorderStroke(0.5.dp, SettingCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = rule.scriptName.ifBlank { "Untitled Regex" },
                        fontSize = 13.5.sp,
                        lineHeight = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (rule.enabled) Color.White else Color.White.copy(alpha = 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    PresetMiniTag(
                        when {
                            rule.markdownOnly && !rule.promptOnly -> "Display"
                            rule.promptOnly && !rule.markdownOnly -> "Prompt"
                            rule.markdownOnly && rule.promptOnly -> "Both"
                            else -> scopeBadge
                        }
                    )
                }
                Text(
                    text = rule.findRegex.ifBlank { "Tap to set pattern" },
                    fontSize = 11.5.sp,
                    lineHeight = 14.5.sp,
                    fontFamily = if (rule.findRegex.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                    color = if (patternError != null) DestructiveRedSolid else Color.White.copy(alpha = 0.52f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HapticSwitch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

private fun postProcessingDescription(mode: PromptPostProcessingMode): String = when (mode) {
    PromptPostProcessingMode.NONE -> "Send prompt roles exactly as ordered."
    PromptPostProcessingMode.MERGE_CONSECUTIVE -> "Combines back-to-back messages with the same role."
    PromptPostProcessingMode.SEMI_STRICT -> "Recommended: keeps leading system prompts together and converts mid-chat system injections to user messages."
    PromptPostProcessingMode.STRICT -> "Semi-Strict plus guarantees a user turn starts the chat before any assistant greeting."
    PromptPostProcessingMode.SINGLE_USER -> "Flattens all messages into one combined user message."
}
