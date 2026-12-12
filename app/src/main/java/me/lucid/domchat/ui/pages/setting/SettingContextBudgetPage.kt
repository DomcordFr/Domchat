package me.lucid.domchat.ui.pages.setting

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import me.lucid.domchat.ui.components.ui.DomChatSlider
import me.lucid.domchat.ui.components.ui.LivingLiquidBudgetBar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.lucid.domchat.data.model.ContextBudgetConfig
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.motion.specularSweepOnTrigger
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.domChatCardContainerColor
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.liquidGlassSurface
import me.lucid.domchat.ui.theme.LocalDarkMode
import org.koin.androidx.compose.koinViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingContextBudgetPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val haptics = rememberPremiumHaptics(enabled = settings.displaySetting.enableUIHaptics)
    val isDark = LocalDarkMode.current
    val cardBg = Color(0xFF000000)

    val currentConfig = settings.displaySetting.contextBudgetConfig

    var maxContextTokens by remember(currentConfig.maxContextTokens) {
        mutableIntStateOf(currentConfig.maxContextTokens)
    }
    var maxResponseTokens by remember(currentConfig.maxResponseTokens) {
        mutableIntStateOf(currentConfig.maxResponseTokens)
    }
    var historyPercent by remember(currentConfig.chatHistoryBudgetPercent) {
        mutableIntStateOf(currentConfig.chatHistoryBudgetPercent)
    }
    var memoryPercent by remember(currentConfig.memoryLorebookBudgetPercent) {
        mutableIntStateOf(currentConfig.memoryLorebookBudgetPercent)
    }
    var autoPrune by remember(currentConfig.autoPruneOverflow) {
        mutableStateOf(currentConfig.autoPruneOverflow)
    }
    var enableCompaction by remember(currentConfig.enableCompaction) {
        mutableStateOf(currentConfig.enableCompaction)
    }
    var compactionThreshold by remember(currentConfig.compactionThresholdPercent) {
        mutableIntStateOf(currentConfig.compactionThresholdPercent)
    }

    var isDraggingContextSlider by remember { mutableStateOf(false) }
    var isDraggingResponseSlider by remember { mutableStateOf(false) }
    var graphReleaseTrigger by remember { mutableIntStateOf(0) }

    val systemPercent = (100 - historyPercent - memoryPercent).coerceAtLeast(10)

    // Smoothly animate token capacities & percentages when switching presets or adjusting sliders
    val animatedMaxContextFloat by animateFloatAsState(
        targetValue = maxContextTokens.toFloat(),
        animationSpec = if (isDraggingContextSlider) snap() else spring(dampingRatio = 0.86f, stiffness = 135f),
        label = "anim_max_context",
    )
    val animatedMaxResponseFloat by animateFloatAsState(
        targetValue = maxResponseTokens.toFloat(),
        animationSpec = if (isDraggingResponseSlider) snap() else spring(dampingRatio = 0.86f, stiffness = 150f),
        label = "anim_max_response",
    )
    val animatedHistoryPercent by animateFloatAsState(
        targetValue = historyPercent.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "anim_history_pct",
    )
    val animatedMemoryPercent by animateFloatAsState(
        targetValue = memoryPercent.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "anim_memory_pct",
    )
    val animatedSystemPercent by animateFloatAsState(
        targetValue = systemPercent.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "anim_system_pct",
    )

    val displayMaxContextTokens = animatedMaxContextFloat.roundToInt().coerceAtLeast(4096)
    val displayMaxResponseTokens = animatedMaxResponseFloat.roundToInt().coerceAtLeast(512)
    val displayAvailableInputFloat = (animatedMaxContextFloat - animatedMaxResponseFloat).coerceAtLeast(1024f)
    val displayHistoryTokensFloat = ((displayAvailableInputFloat * animatedHistoryPercent) / 100f).coerceAtLeast(1024f)
    val displayMemoryTokensFloat = ((displayAvailableInputFloat * animatedMemoryPercent) / 100f).coerceAtLeast(256f)
    val displaySystemTokensFloat = ((displayAvailableInputFloat * animatedSystemPercent) / 100f).coerceAtLeast(512f)

    val displayHistoryTokens = displayHistoryTokensFloat.roundToInt()
    val displayMemoryTokens = displayMemoryTokensFloat.roundToInt()
    val displaySystemTokens = displaySystemTokensFloat.roundToInt()

    val displayHistoryPctInt = animatedHistoryPercent.roundToInt()
    val displayMemoryPctInt = animatedMemoryPercent.roundToInt()
    val displaySystemPctInt = animatedSystemPercent.roundToInt()

    fun formatTokens(count: Int): String = String.format(Locale.US, "%,d", count)

    fun persist(
        newMaxContext: Int = maxContextTokens,
        newMaxResponse: Int = maxResponseTokens,
        newHistoryPercent: Int = historyPercent,
        newMemoryPercent: Int = memoryPercent,
        newAutoPrune: Boolean = autoPrune,
        newEnableCompaction: Boolean = enableCompaction,
        newCompactionThreshold: Int = compactionThreshold,
    ) {
        val newSystem = (100 - newHistoryPercent - newMemoryPercent).coerceAtLeast(10)
        val config = ContextBudgetConfig(
            maxContextTokens = newMaxContext,
            maxResponseTokens = newMaxResponse,
            chatHistoryBudgetPercent = newHistoryPercent,
            memoryLorebookBudgetPercent = newMemoryPercent,
            characterSystemBudgetPercent = newSystem,
            autoPruneOverflow = newAutoPrune,
            enableCompaction = newEnableCompaction,
            compactionThresholdPercent = newCompactionThreshold,
        )
        vm.updateSettings(
            settings.copy(
                displaySetting = settings.displaySetting.copy(
                    contextBudgetConfig = config
                )
            )
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = "Context & Token Budget",
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { contentPadding ->
        val contextBudgetListState = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(
            state = contextBudgetListState,
            modifier = Modifier
                .fillMaxSize()
                .settingsEdgeBlur(listState = contextBudgetListState, topInsetDp = contentPadding.calculateTopPadding())
                .consumeWindowInsets(contentPadding),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Allocation Overview Card
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 0.5.dp,
                                specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                                fillColor = cardBg,
                            )
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Live Budget Allocation",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${(displayMaxContextTokens / 1024f).roundToInt()}k total limit",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }

                        // Living Liquid Budget Allocation Bar
                        LivingLiquidBudgetBar(
                            segments = remember(displaySystemTokensFloat, displayHistoryTokensFloat, displayMemoryTokensFloat) {
                                listOf(
                                    Color(0xFF8B5CF6) to displaySystemTokensFloat,
                                    Color(0xFF10B981) to displayHistoryTokensFloat,
                                    Color(0xFFF59E0B) to displayMemoryTokensFloat,
                                )
                            },
                            triggerKey = graphReleaseTrigger,
                            height = 44.dp,
                            modifier = Modifier.specularSweepOnTrigger(
                                triggerKey = graphReleaseTrigger,
                                peakAlpha = 0.24f,
                                durationMs = 760,
                            ),
                        )

                        // Clean full-width allocation breakdown rows (pure black + liquid glass)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF000000))
                                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            BudgetLegendRow(
                                label = "System Prompt",
                                tokensText = "${formatTokens(displaySystemTokens)} tk",
                                percentText = "$displaySystemPctInt%",
                                accentColor = Color(0xFF8B5CF6),
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = Color.White.copy(alpha = 0.06f),
                            )
                            BudgetLegendRow(
                                label = "Chat History",
                                tokensText = "${formatTokens(displayHistoryTokens)} tk",
                                percentText = "$displayHistoryPctInt%",
                                accentColor = Color(0xFF10B981),
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = Color.White.copy(alpha = 0.06f),
                            )
                            BudgetLegendRow(
                                label = "Memory & Lore",
                                tokensText = "${formatTokens(displayMemoryTokens)} tk",
                                percentText = "$displayMemoryPctInt%",
                                accentColor = Color(0xFFF59E0B),
                            )
                        }
                    }
                }
            }

            // Context Window Presets & Slider
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 0.5.dp,
                                specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                                fillColor = cardBg,
                            )
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Total Context Window",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        // Quick presets grid with 2D gliding active glass pill (horizontal, vertical & diagonal)
                        val presets = remember { listOf(8192, 16384, 32768, 65536, 131072, 204800) }
                        val presetRows = remember(presets) { listOf(presets.take(3), presets.drop(3)) }
                        val density = LocalDensity.current
                        val rowYMap = remember { mutableStateMapOf<Int, Float>() }
                        val cellLocalMap = remember { mutableStateMapOf<Int, Triple<Int, Float, IntSize>>() }
                        val selectedEntry = cellLocalMap[maxContextTokens]
                        val selectedRowY = selectedEntry?.let { rowYMap[it.first] }
                        val hasActivePreset = maxContextTokens in presets && selectedEntry != null && selectedRowY != null

                        val pillX = remember { Animatable(0f) }
                        val pillY = remember { Animatable(0f) }
                        val pillW = remember { Animatable(0f) }
                        val pillH = remember { Animatable(0f) }
                        var pillInitialized by remember { mutableStateOf(false) }

                        LaunchedEffect(maxContextTokens, selectedEntry, selectedRowY) {
                            val entry = selectedEntry ?: return@LaunchedEffect
                            val targetY = selectedRowY ?: return@LaunchedEffect
                            val targetX = entry.second
                            val targetW = entry.third.width.toFloat()
                            val targetH = entry.third.height.toFloat()
                            if (targetW <= 0f || targetH <= 0f) return@LaunchedEffect
                            if (!pillInitialized) {
                                pillX.snapTo(targetX)
                                pillY.snapTo(targetY)
                                pillW.snapTo(targetW)
                                pillH.snapTo(targetH)
                                pillInitialized = true
                            } else {
                                val glideSpec = spring<Float>(dampingRatio = 0.80f, stiffness = 200f)
                                launch { pillX.animateTo(targetX, glideSpec) }
                                launch { pillY.animateTo(targetY, glideSpec) }
                                launch { pillW.animateTo(targetW, glideSpec) }
                                launch { pillH.animateTo(targetH, glideSpec) }
                            }
                        }

                        val pillAlpha by animateFloatAsState(
                            targetValue = if (hasActivePreset && pillInitialized) 1f else 0f,
                            animationSpec = tween(220),
                            label = "preset_pill_alpha",
                        )

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                presetRows.forEachIndexed { rowIndex, rowPresets ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coords ->
                                                val y = coords.positionInParent().y
                                                if (rowYMap[rowIndex] != y) {
                                                    rowYMap[rowIndex] = y
                                                }
                                            },
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowPresets.forEach { tokens ->
                                            val selected = maxContextTokens == tokens
                                            val labelColor by animateColorAsState(
                                                targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                                                animationSpec = tween(240),
                                                label = "preset_label_$tokens",
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .onGloballyPositioned { coords ->
                                                        val entry = Triple(rowIndex, coords.positionInParent().x, coords.size)
                                                        if (cellLocalMap[tokens] != entry) {
                                                            cellLocalMap[tokens] = entry
                                                        }
                                                    }
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xFF000000))
                                                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                    ) {
                                                        haptics.perform(HapticPattern.Tick)
                                                        isDraggingContextSlider = false
                                                        maxContextTokens = tokens
                                                        graphReleaseTrigger++
                                                        persist(newMaxContext = tokens)
                                                    }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${tokens / 1024}k",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        textAlign = TextAlign.Center,
                                                    ),
                                                    color = labelColor,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Gliding 2D liquid-glass active highlight overlay (pure glass rim, zero grey fill)
                            if (pillInitialized && pillAlpha > 0.01f) {
                                val pillWidthDp = with(density) { pillW.value.toDp() }
                                val pillHeightDp = with(density) { pillH.value.toDp() }
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(pillX.value.roundToInt(), pillY.value.roundToInt()) }
                                        .size(width = pillWidthDp, height = pillHeightDp)
                                        .graphicsLayer { alpha = pillAlpha }
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.25.dp, LiquidGlassTokens.SpecularBorderBrush, RoundedCornerShape(12.dp))
                                )
                            }
                        }

                        // Window Capacity Living Liquid Slider
                        DomChatSlider(
                            value = maxContextTokens.toFloat().coerceIn(4096f, 262144f),
                            onValueChange = {
                                isDraggingContextSlider = true
                                val step = 4096f
                                val rounded = ((it / step).roundToInt() * step.toInt()).coerceIn(4096, 262144)
                                if (rounded != maxContextTokens) {
                                    maxContextTokens = rounded
                                }
                            },
                            onValueChangeFinished = {
                                isDraggingContextSlider = false
                                graphReleaseTrigger++
                                haptics.perform(HapticPattern.Tick)
                                persist(newMaxContext = maxContextTokens)
                            },
                            valueRange = 4096f..262144f,
                            label = "Window Capacity",
                            valueText = "${formatTokens(displayMaxContextTokens)} tokens",
                        )
                    }
                }
            }

            // Allocation Sliders Card
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 0.5.dp,
                                specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                                fillColor = cardBg,
                            )
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Token Allocation Division",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        // Chat History
                        DomChatSlider(
                            value = historyPercent.toFloat(),
                            onValueChange = {
                                val newHist = it.roundToInt().coerceIn(15, 80)
                                if (newHist + memoryPercent <= 90) {
                                    historyPercent = newHist
                                }
                            },
                            onValueChangeFinished = {
                                graphReleaseTrigger++
                                haptics.perform(HapticPattern.Tick)
                                persist(newHistoryPercent = historyPercent)
                            },
                            valueRange = 15f..80f,
                            activeTrackColorOverride = Color(0xFF10B981),
                            label = "Chat History Budget",
                            valueText = "$displayHistoryPctInt% (${formatTokens(displayHistoryTokens)} tk)",
                        )

                        // Memory & Lorebooks
                        DomChatSlider(
                            value = memoryPercent.toFloat(),
                            onValueChange = {
                                val newMem = it.roundToInt().coerceIn(5, 50)
                                if (newMem + historyPercent <= 90) {
                                    memoryPercent = newMem
                                }
                            },
                            onValueChangeFinished = {
                                graphReleaseTrigger++
                                haptics.perform(HapticPattern.Tick)
                                persist(newMemoryPercent = memoryPercent)
                            },
                            valueRange = 5f..50f,
                            activeTrackColorOverride = Color(0xFFF59E0B),
                            label = "Memory & Lorebooks",
                            valueText = "$displayMemoryPctInt% (${formatTokens(displayMemoryTokens)} tk)",
                        )

                        // System Prompt (automatic remaining)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Psychology, null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("System Prompt & Persona", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = "$displaySystemPctInt% (${formatTokens(displaySystemTokens)} tk)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF8B5CF6),
                                )
                            }
                            Text(
                                text = "Automatically takes the remaining context allocation ($displaySystemPctInt%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }

            // Output Token Reservation Card
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 0.5.dp,
                                specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                                fillColor = cardBg,
                            )
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Generation & Output Reservation",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        DomChatSlider(
                            value = maxResponseTokens.toFloat().coerceIn(512f, 16384f),
                            onValueChange = {
                                isDraggingResponseSlider = true
                                val step = 256f
                                val rounded = ((it / step).roundToInt() * step.toInt()).coerceIn(512, 16384)
                                if (rounded != maxResponseTokens) {
                                    maxResponseTokens = rounded
                                }
                            },
                            onValueChangeFinished = {
                                isDraggingResponseSlider = false
                                graphReleaseTrigger++
                                haptics.perform(HapticPattern.Tick)
                                persist(newMaxResponse = maxResponseTokens)
                            },
                            valueRange = 512f..16384f,
                            label = "Max Response Tokens",
                            valueText = "${formatTokens(displayMaxResponseTokens)} tk",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Prune Overflow Turns",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Automatically drop oldest message turns to maintain context headroom",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                            HapticSwitch(
                                checked = autoPrune,
                                onCheckedChange = {
                                    autoPrune = it
                                    persist(newAutoPrune = it)
                                }
                            )
                        }
                    }
                }
            }

            // Context Compaction Card
            item {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            Modifier.liquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                borderWidth = 0.5.dp,
                                specularBrush = LiquidGlassTokens.SpecularBorderSubtle,
                                fillColor = cardBg,
                            )
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Context Compaction",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Summarize older conversation turns into a rolling context summary when approaching the threshold, freeing room for new messages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Compaction",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Older turns are condensed into a summary that stays in context",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                            HapticSwitch(
                                checked = enableCompaction,
                                onCheckedChange = {
                                    enableCompaction = it
                                    persist(newEnableCompaction = it)
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = enableCompaction,
                            enter = androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f)) +
                                    androidx.compose.animation.slideInVertically(
                                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f)
                                    ) { -it },
                            exit = androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f)) +
                                   androidx.compose.animation.slideOutVertically(
                                       animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f)
                                   ) { -it },
                        ) {
                            DomChatSlider(
                                value = compactionThreshold.toFloat(),
                                onValueChange = {
                                    compactionThreshold = it.roundToInt().coerceIn(50, 95)
                                },
                                onValueChangeFinished = {
                                    graphReleaseTrigger++
                                    haptics.perform(HapticPattern.Tick)
                                    persist(newCompactionThreshold = compactionThreshold)
                                },
                                valueRange = 50f..95f,
                                label = "Compaction Threshold",
                                valueText = "$compactionThreshold%",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetLegendRow(
    label: String,
    tokensText: String,
    percentText: String,
    accentColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 1,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = tokensText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF000000))
                    .border(0.75.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = percentText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 1,
                )
            }
        }
    }
}
