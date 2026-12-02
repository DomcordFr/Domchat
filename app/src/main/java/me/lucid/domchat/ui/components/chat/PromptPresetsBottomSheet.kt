package me.lucid.domchat.ui.components.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.lucid.domchat.Screen
import me.lucid.domchat.data.model.LiquidGlassMode
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.datastore.getActiveChatPreset
import me.lucid.domchat.data.datastore.normalizeChatPresets
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.Conversation
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PresetPromptBlock
import me.lucid.domchat.data.model.StandardPresetMarkers
import me.lucid.domchat.ui.components.ui.DomChatGlassSwitch
import me.lucid.domchat.ui.context.LocalNavController
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.frostedGlassSurface
import me.lucid.domchat.ui.theme.liquidGlassSurface
import org.koin.compose.koinInject
import java.util.Locale

@Composable
private fun Modifier.chatPopoverGlass(
    shape: Shape,
    isFrosted: Boolean,
    highlighted: Boolean = false,
    isFloatingControl: Boolean = false,
): Modifier = if (isFrosted) {
    this.frostedGlassSurface(
        shape = shape,
        borderWidth = if (highlighted) 1.dp else 0.5.dp,
        specularBrush = if (highlighted) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        fillColor = Color.Transparent,
    )
} else {
    this.liquidGlassSurface(
        shape = shape,
        borderWidth = if (highlighted) 1.dp else 0.5.dp,
        specularBrush = if (highlighted) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        fillColor = Color.Transparent,
        glassMode = LiquidGlassMode.BALANCED_BLEND,
        isFloatingControl = isFloatingControl,
    )
}

/**
 * Liquid Glass chat popover for switching active presets and toggling
 * individual prompt blocks and regex scripts. Tapping `+` opens full management
 * in [Screen.SettingPresets].
 */
@Composable
fun PromptPresetsBottomSheet(
    settings: Settings,
    conversation: Conversation,
    onUpdateConversation: (Conversation) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val settingsStore: SettingsStore = koinInject()
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()

    val isFrosted = settings.displaySetting.liquidGlassMode == LiquidGlassMode.SOFT_FROSTED
    val normalizedDisplay = remember(settings.displaySetting) {
        settings.displaySetting.normalizeChatPresets()
    }
    val allPresets = normalizedDisplay.chatPresets
    val activePreset = normalizedDisplay.getActiveChatPreset(conversation.activeChatPresetId)
    val activeBlocks = activePreset?.prompts.orEmpty()
    val presetRegexes = activePreset?.regexes.orEmpty()
    val globalRegexes = normalizedDisplay.globalRegexes
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Presets, 1 = Prompts & Regexes

    fun activatePreset(presetId: String?) {
        haptics.perform(HapticPattern.Pop)
        if (conversation.activeChatPresetId != null) {
            onUpdateConversation(conversation.copy(activeChatPresetId = null))
        }
        scope.launch {
            settingsStore.update { cur ->
                val disp = cur.displaySetting.normalizeChatPresets()
                cur.copy(displaySetting = disp.copy(activeChatPresetId = presetId))
            }
        }
    }

    fun toggleBlock(blockIdentifier: String, enabled: Boolean) {
        val current = activePreset ?: return
        haptics.perform(HapticPattern.Pop)
        val updatedPreset = current.copy(
            prompts = current.prompts.map { block ->
                if (block.identifier == blockIdentifier) block.copy(enabled = enabled) else block
            },
            updatedAt = System.currentTimeMillis(),
        )
        scope.launch {
            settingsStore.update { cur ->
                val disp = cur.displaySetting.normalizeChatPresets()
                cur.copy(
                    displaySetting = disp.copy(
                        chatPresets = disp.chatPresets.map { if (it.id == updatedPreset.id) updatedPreset else it }
                    )
                )
            }
        }
    }

    fun togglePresetRegex(ruleId: String, enabled: Boolean) {
        val current = activePreset ?: return
        haptics.perform(HapticPattern.Pop)
        val updatedPreset = current.copy(
            regexes = current.regexes.map { rule ->
                if (rule.id == ruleId) rule.copy(enabled = enabled) else rule
            },
            updatedAt = System.currentTimeMillis(),
        )
        scope.launch {
            settingsStore.update { cur ->
                val disp = cur.displaySetting.normalizeChatPresets()
                cur.copy(
                    displaySetting = disp.copy(
                        chatPresets = disp.chatPresets.map { if (it.id == updatedPreset.id) updatedPreset else it }
                    )
                )
            }
        }
    }

    fun toggleGlobalRegex(ruleId: String, enabled: Boolean) {
        haptics.perform(HapticPattern.Pop)
        scope.launch {
            settingsStore.update { cur ->
                val disp = cur.displaySetting.normalizeChatPresets()
                cur.copy(
                    displaySetting = disp.copy(
                        globalRegexes = disp.globalRegexes.map { rule ->
                            if (rule.id == ruleId) rule.copy(enabled = enabled) else rule
                        }
                    )
                )
            }
        }
    }

    val overscrollAbsorber = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
        }
    }

    DomChatInWindowBottomSheet(
        visible = true,
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DomChatSheetHeader(
                title = "Prompt Presets",
                subtitle = "Active: ${activePreset?.name ?: "Default"}",
                actions = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .chatPopoverGlass(
                                shape = CircleShape,
                                isFrosted = isFrosted,
                                highlighted = false,
                                isFloatingControl = true,
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptics.perform(HapticPattern.Pop)
                                onDismissRequest()
                                navController.navigate(Screen.SettingPresets)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Manage Prompt Presets",
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                onCloseClick = onDismissRequest,
            )

            // Gliding Liquid Glass segmented tab bar
            val tabs = listOf(
                "Presets",
                if (activeBlocks.isNotEmpty()) "Prompts (${activeBlocks.count { it.enabled }})" else "Prompts",
            )
            me.lucid.domchat.ui.motion.LiquidGlassSegmentedTabs(
                tabs = tabs,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                height = 40.dp,
                fontSize = 12.5.sp,
                useRealLiquidGlass = true,
            )

            // Direction-aware horizontal sliding tab transition
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) {
                        if (forward) it / 3 else -it / 3
                    } + fadeIn(tween(180))
                    val slideOut = slideOutHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) {
                        if (forward) -it / 3 else it / 3
                    } + fadeOut(tween(140))
                    slideIn togetherWith slideOut
                },
                label = "preset_popover_tab",
            ) { tab ->
                if (tab == 0) {
                    val presetListState = rememberLazyListState()
                    val canScrollUp by remember { derivedStateOf { presetListState.canScrollBackward } }
                    val canScrollDown by remember { derivedStateOf { presetListState.canScrollForward } }
                    LazyColumn(
                        state = presetListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 370.dp)
                            .fadeEdges(fadeTop = canScrollUp, fadeBottom = canScrollDown, fadeHeight = 40f)
                            .nestedScroll(overscrollAbsorber),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                    ) {
                        item(key = "__default__") {
                            PopoverPresetCard(
                                name = "Default",
                                subtitle = "Built-in character & chat layout",
                                showStBadge = false,
                                isActive = activePreset == null,
                                isFrosted = isFrosted,
                                onClick = { activatePreset(null) },
                            )
                        }
                        items(items = allPresets, key = { it.id }) { preset ->
                            PopoverPresetCard(
                                name = preset.name,
                                subtitle = formatPresetCompactMeta(preset),
                                showStBadge = preset.isImportedFromST,
                                isActive = activePreset?.id == preset.id,
                                isFrosted = isFrosted,
                                onClick = { activatePreset(preset.id) },
                            )
                        }
                        if (allPresets.isEmpty()) {
                            item(key = "__empty_hint__") {
                                val hintShape = RoundedCornerShape(16.dp)
                                Surface(
                                    onClick = {
                                        haptics.perform(HapticPattern.Pop)
                                        onDismissRequest()
                                        navController.navigate(Screen.SettingPresets)
                                    },
                                    shape = hintShape,
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .chatPopoverGlass(shape = hintShape, isFrosted = isFrosted),
                                ) {
                                    Text(
                                        text = "Tap + above to create a preset or import a SillyTavern .json file.",
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val hasAnyToggles = activeBlocks.isNotEmpty() || presetRegexes.isNotEmpty() || globalRegexes.isNotEmpty()
                    if (!hasAnyToggles) {
                        val emptyShape = RoundedCornerShape(16.dp)
                        Surface(
                            shape = emptyShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .chatPopoverGlass(shape = emptyShape, isFrosted = isFrosted),
                        ) {
                            Text(
                                text = "Using Default layout. Switch to a preset or tap + to create or import presets and SillyTavern regex scripts.",
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    } else {
                        val promptListState = rememberLazyListState()
                        val canScrollUp by remember { derivedStateOf { promptListState.canScrollBackward } }
                        val canScrollDown by remember { derivedStateOf { promptListState.canScrollForward } }
                        LazyColumn(
                            state = promptListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 370.dp)
                                .fadeEdges(fadeTop = canScrollUp, fadeBottom = canScrollDown, fadeHeight = 40f)
                                .nestedScroll(overscrollAbsorber),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                        ) {
                            items(items = activeBlocks, key = { "blk:${it.identifier}" }) { block ->
                                PopoverPromptToggleRow(
                                    block = block,
                                    isFrosted = isFrosted,
                                    onToggle = { enabled -> toggleBlock(block.identifier, enabled) },
                                )
                            }
                            if (presetRegexes.isNotEmpty() || globalRegexes.isNotEmpty()) {
                                item(key = "__regex_header__") {
                                    Text(
                                        text = "REGEX SCRIPTS",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.6.sp,
                                        color = Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(start = 4.dp, top = if (activeBlocks.isNotEmpty()) 6.dp else 0.dp),
                                    )
                                }
                                items(items = presetRegexes, key = { "prx:${it.id}" }) { rule ->
                                    PopoverRegexToggleRow(
                                        title = rule.scriptName.ifBlank { "Preset Regex" },
                                        badge = "Preset",
                                        subtitle = rule.findRegex.ifBlank { "Empty pattern" },
                                        checked = rule.enabled,
                                        isFrosted = isFrosted,
                                        onToggle = { enabled -> togglePresetRegex(rule.id, enabled) },
                                    )
                                }
                                items(items = globalRegexes, key = { "grx:${it.id}" }) { rule ->
                                    PopoverRegexToggleRow(
                                        title = rule.scriptName.ifBlank { "Global Regex" },
                                        badge = "Global",
                                        subtitle = rule.findRegex.ifBlank { "Empty pattern" },
                                        checked = rule.enabled,
                                        isFrosted = isFrosted,
                                        onToggle = { enabled -> toggleGlobalRegex(rule.id, enabled) },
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
private fun PopoverPresetCard(
    name: String,
    subtitle: String,
    showStBadge: Boolean,
    isActive: Boolean,
    isFrosted: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .chatPopoverGlass(shape = shape, isFrosted = isFrosted, highlighted = isActive),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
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
                        text = name,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showStBadge) {
                        PopoverGlassBadge("ST", isFrosted = isFrosted)
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            val btnShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .chatPopoverGlass(shape = btnShape, isFrosted = isFrosted, highlighted = isActive)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isActive) "Active" else "Use",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PopoverPromptToggleRow(
    block: PresetPromptBlock,
    isFrosted: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val isCoreHistory = block.identifier == StandardPresetMarkers.CHAT_HISTORY
    val shape = RoundedCornerShape(16.dp)
    val subtitle = remember(block.identifier, block.marker, block.injectionPosition, block.injectionDepth, block.content) {
        when {
            block.marker -> StandardPresetMarkers.subtitleForMarker(block.identifier)
            block.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH -> "In-Chat @ Depth ${block.injectionDepth}"
            else -> block.content.replace('\n', ' ').trim().ifBlank { "Custom prompt block" }
        }
    }
    Surface(
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .chatPopoverGlass(shape = shape, isFrosted = isFrosted),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PopoverGlassBadge(presetBlockTagLabel(block), isFrosted = isFrosted)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = block.name,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (block.enabled) Color.White else Color.White.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = Color.White.copy(alpha = 0.54f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            if (isCoreHistory) {
                PopoverGlassBadge("Core", isFrosted = isFrosted)
            } else {
                DomChatGlassSwitch(
                    checked = block.enabled,
                    onCheckedChange = onToggle,
                )
            }
        }
    }
}

@Composable
private fun PopoverRegexToggleRow(
    title: String,
    badge: String,
    subtitle: String,
    checked: Boolean,
    isFrosted: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .chatPopoverGlass(shape = shape, isFrosted = isFrosted),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PopoverGlassBadge(badge, isFrosted = isFrosted)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (checked) Color.White else Color.White.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = Color.White.copy(alpha = 0.54f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            DomChatGlassSwitch(
                checked = checked,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun PopoverGlassBadge(
    text: String,
    isFrosted: Boolean,
) {
    val badgeShape = RoundedCornerShape(6.dp)
    Surface(
        shape = badgeShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier.chatPopoverGlass(
            shape = badgeShape,
            isFrosted = isFrosted,
            highlighted = false,
        ),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}

@Composable
internal fun PresetMiniTag(text: String) {
    val shape = RoundedCornerShape(6.dp)
    Surface(
        shape = shape,
        color = Color(0xFF000000),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        tonalElevation = 0.dp,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}

internal fun presetBlockTagLabel(block: PresetPromptBlock): String = when {
    block.marker -> when (block.identifier) {
        StandardPresetMarkers.WORLD_INFO_BEFORE, StandardPresetMarkers.WORLD_INFO_AFTER -> "WI"
        StandardPresetMarkers.CHAT_HISTORY -> "CHAT"
        else -> "MARKER"
    }
    block.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH -> "@${block.injectionDepth}"
    block.identifier == StandardPresetMarkers.JAILBREAK -> "POST"
    block.role == PresetBlockRole.USER -> "USR"
    block.role == PresetBlockRole.ASSISTANT -> "AST"
    else -> "SYS"
}

internal fun formatPresetCompactMeta(preset: ChatPreset): String {
    val parts = mutableListOf<String>()
    if (preset.samplers.enabled) {
        preset.samplers.temperature?.let {
            parts += "T ${String.format(Locale.US, "%.2f", it)}"
        }
        preset.samplers.topP?.let {
            parts += "TopP ${String.format(Locale.US, "%.2f", it)}"
        }
    }
    val customCount = preset.prompts.count { !it.marker && it.content.isNotBlank() }
    val enabledCount = preset.prompts.count { it.enabled && !it.marker && it.content.isNotBlank() }
    parts += if (customCount > 0) "$enabledCount/$customCount prompts" else "${preset.prompts.size} slots"
    if (preset.regexes.isNotEmpty()) {
        parts += "${preset.regexes.size} regex"
    }
    return parts.joinToString(" · ")
}
