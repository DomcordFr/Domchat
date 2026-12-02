package me.lucid.domchat.ui.pages.menu

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.stats.DomChatStatCard
import me.lucid.domchat.ui.components.stats.DomChatActivityHeatmapCard
import me.lucid.domchat.ui.components.stats.DomChatStatIcon
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.utils.currentAppLocale
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.shimmer
import me.lucid.domchat.ui.motion.LocalMotionPolicy
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.LocalDarkMode
import me.lucid.domchat.utils.plus
import me.lucid.domchat.R
import kotlinx.coroutines.delay
import me.lucid.common.calendar.CalendarHeatmapDay
import me.lucid.common.calendar.CalendarMonth
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

private val StatCardMinHeight = 136.dp
private val HeatmapCardMinHeight = 264.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MenuPage() {
    val vm: MenuVM = koinViewModel()
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val isDark = LocalDarkMode.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = if (isDark) Color(0xFF000000) else MaterialTheme.colorScheme.background,
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.menu_statistics_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    BackButton()
                },
            )
        },
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { innerPadding ->
        MenuStatsContent(
            uiState = uiState,
            innerPadding = innerPadding
        )
    }
}

@Composable
private fun MenuStatsContent(
    uiState: MenuUiState,
    innerPadding: PaddingValues
) {
    val loadedStats = when (uiState) {
        MenuUiState.Loading -> null
        is MenuUiState.Ready -> uiState.stats
        is MenuUiState.Empty -> uiState.stats
    }
    val showEmptyActivity = uiState is MenuUiState.Empty
    val motionPolicy = LocalMotionPolicy.current
    val statsListState = rememberLazyListState()

    // Single synchronized full-width specular sweep shared by all Stats loading cards
    val sweepTransition = rememberInfiniteTransition(label = "stats_glass_sweep")
    val sweepProgressState = sweepTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stats_glass_sweep_progress",
    )

    val isLoaded = loadedStats != null
    val revealStage = rememberStatsWidgetRevealStage(
        isLoading = uiState is MenuUiState.Loading,
        revealKey = isLoaded
    )

    // Smooth per-section entrance progress (never keyed on revealStage so in-flight springs aren't cancelled)
    val sectionAnims = remember {
        List(4) { Animatable(if (motionPolicy.reduceMotion) 1f else 0f) }
    }
    LaunchedEffect(isLoaded, motionPolicy.reduceMotion) {
        if (motionPolicy.reduceMotion) {
            sectionAnims.forEach { it.snapTo(1f) }
            return@LaunchedEffect
        }
        if (!isLoaded) {
            sectionAnims.forEach { it.snapTo(0f) }
            return@LaunchedEffect
        }
        coroutineScope {
            sectionAnims.forEachIndexed { idx, anim ->
                launch {
                    delay(220L + idx * 75L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.84f,
                            stiffness = 170f,
                        ),
                    )
                }
            }
        }
    }

    LazyColumn(
        state = statsListState,
        modifier = Modifier
            .fillMaxSize()
            .settingsEdgeBlur(
                listState = statsListState,
                topInsetDp = innerPadding.calculateTopPadding(),
            ),
        contentPadding = innerPadding + PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StatsWidgetCrossfade(
                showContent = loadedStats != null && revealStage >= 0,
                revealProgress = { sectionAnims[0].value },
                loadingContent = {
                    ChatHeatmapSkeletonCard(
                        sweepProgress = { sweepProgressState.value },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                loadedContent = {
                    val stats = checkNotNull(loadedStats)
                    ChatHeatmapCard(
                        heatmapData = stats.heatmapData,
                        showEmptyState = showEmptyActivity,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }

        item {
            StatsWidgetCrossfade(
                showContent = loadedStats != null && revealStage >= 1,
                revealProgress = { sectionAnims[1].value },
                loadingContent = {
                    StatsRow {
                        StatCardSkeleton(
                            sweepProgress = { sweepProgressState.value },
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        )
                    }
                },
                loadedContent = {
                    val stats = checkNotNull(loadedStats)
                    StatsRow {
                        StatCard(
                            title = stringResource(R.string.menu_stat_conversations),
                            value = formatCount(stats.usageStats.totalConversations),
                            icon = DomChatStatIcon.Conversations,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                        )
                    }
                }
            )
        }

        item {
            StatsWidgetCrossfade(
                showContent = loadedStats != null && revealStage >= 2,
                revealProgress = { sectionAnims[2].value },
                loadingContent = {
                    StatsRow {
                        StatCardSkeleton(
                            sweepProgress = { sweepProgressState.value },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        StatCardSkeleton(
                            sweepProgress = { sweepProgressState.value },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                },
                loadedContent = {
                    val stats = checkNotNull(loadedStats)
                    StatsRow {
                        StatCard(
                            title = stringResource(R.string.menu_stat_messages),
                            value = formatCount(stats.usageStats.totalMessages),
                            icon = DomChatStatIcon.Messages,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        StatCard(
                            title = stringResource(R.string.menu_stat_input_tokens),
                            value = formatTokenCount(stats.usageStats.inputTokens),
                            icon = DomChatStatIcon.InputTokens,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            )
        }

        item {
            StatsWidgetCrossfade(
                showContent = loadedStats != null && revealStage >= 3,
                revealProgress = { sectionAnims[3].value },
                loadingContent = {
                    StatsRow {
                        StatCardSkeleton(
                            sweepProgress = { sweepProgressState.value },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        StatCardSkeleton(
                            sweepProgress = { sweepProgressState.value },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                },
                loadedContent = {
                    val stats = checkNotNull(loadedStats)
                    StatsRow {
                        StatCard(
                            title = stringResource(R.string.menu_stat_output_tokens),
                            value = formatTokenCount(stats.usageStats.outputTokens),
                            icon = DomChatStatIcon.OutputTokens,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        StatCard(
                            title = stringResource(R.string.menu_stat_cached_tokens),
                            value = formatTokenCount(stats.usageStats.cachedTokens),
                            icon = DomChatStatIcon.CachedTokens,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatsRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun StatsWidgetCrossfade(
    showContent: Boolean,
    revealProgress: () -> Float,
    loadingContent: @Composable () -> Unit,
    loadedContent: @Composable () -> Unit
) {
    val motionPolicy = LocalMotionPolicy.current

    Crossfade(
        targetState = showContent,
        animationSpec = tween(
            durationMillis = if (motionPolicy.reduceMotion) 120 else 320
        ),
        label = "stats-widget-crossfade"
    ) { isLoaded ->
        if (isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        if (!motionPolicy.reduceMotion) {
                            val p = revealProgress().coerceIn(0f, 1f)
                            translationY = (1f - p) * 18.dp.toPx()
                            val s = 0.975f + 0.025f * p
                            scaleX = s
                            scaleY = s
                            alpha = 0.25f + 0.75f * p
                        }
                    }
            ) {
                loadedContent()
            }
        } else {
            loadingContent()
        }
    }
}

@Composable
private fun rememberStatsWidgetRevealStage(
    isLoading: Boolean,
    revealKey: Any
): Int {
    val motionPolicy = LocalMotionPolicy.current
    var revealStage by remember(revealKey, motionPolicy.reduceMotion) {
        mutableIntStateOf(if (isLoading) -1 else if (motionPolicy.reduceMotion) 3 else -1)
    }

    LaunchedEffect(isLoading, revealKey, motionPolicy.reduceMotion) {
        if (isLoading) {
            revealStage = -1
            return@LaunchedEffect
        }
        if (motionPolicy.reduceMotion) {
            revealStage = 3
            return@LaunchedEffect
        }

        // Brief graceful shimmer beat before cascading each stat card smoothly into place
        delay(220)
        revealStage = 0
        delay(75)
        revealStage = 1
        delay(75)
        revealStage = 2
        delay(75)
        revealStage = 3
    }

    return revealStage
}

/**
 * Full-width edge-to-edge AMOLED specular light sweep that measures each card's real bounds
 * so the shimmer always enters from off the left edge and clears past the right edge smoothly.
 */
private fun Modifier.statsSpecularSweep(
    progress: () -> Float,
    peakAlpha: Float = 0.11f,
    edgeAlpha: Float = peakAlpha * 0.28f,
    bandWidthFraction: Float = 0.34f,
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@drawBehind
    val p = progress().coerceIn(0f, 1f)
    val bandHalf = maxOf(w * bandWidthFraction, 64f)
    val dy = minOf(h * 0.32f, bandHalf * 0.42f)
    val startCx = -bandHalf - (dy * dy) / (2f * bandHalf) - 4f
    val endCx = w + bandHalf + (h * dy) / (2f * bandHalf) + 4f
    val cx = startCx + p * (endCx - startCx)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = edgeAlpha),
                Color.White.copy(alpha = peakAlpha),
                Color.White.copy(alpha = edgeAlpha),
                Color.Transparent,
            ),
            start = Offset(cx - bandHalf, 0f),
            end = Offset(cx + bandHalf, dy),
        )
    )
}

@Composable
private fun ChatHeatmapSkeletonCard(
    sweepProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val containerColor = if (isDark) Color(0xFF000000) else Color.White
    val contentColor = if (isDark) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.onSurface
    val borderStroke = BorderStroke(
        0.5.dp,
        if (isDark) LiquidGlassTokens.SpecularBorderSubtle else LiquidGlassTokens.LightSpecularBorder,
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = borderStroke,
        shape = AppShapes.CardMedium,
        modifier = modifier.heightIn(min = HeatmapCardMinHeight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HeatmapCardMinHeight)
                .statsSpecularSweep(progress = sweepProgress, peakAlpha = 0.085f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatsGlassSkeletonPill(
                    sweepProgress = sweepProgress,
                    modifier = Modifier.width(108.dp).height(18.dp),
                    cornerRadius = 7.dp,
                )
                StatsGlassSkeletonPill(
                    sweepProgress = sweepProgress,
                    modifier = Modifier.width(74.dp).height(12.dp),
                    cornerRadius = 6.dp,
                )
            }
            // Lightweight single-Canvas heatmap dot grid with a synchronized traveling glass wave
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val cellPx = 11.dp.toPx()
                val gapPx = 4.5.dp.toPx()
                val step = cellPx + gapPx
                val cols = ((size.width + gapPx) / step).toInt().coerceAtLeast(1)
                val rows = 7
                val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val waveX = (-0.25f + sweepProgress().coerceIn(0f, 1f) * 1.5f) * size.width
                val waveRadius = maxOf(size.width * 0.28f, 90f)
                val gridHeight = rows * cellPx + (rows - 1) * gapPx
                val topOffset = ((size.height - gridHeight) / 2f).coerceAtLeast(0f)

                for (col in 0 until cols) {
                    val x = col * step
                    if (x + cellPx > size.width) break
                    val dist = kotlin.math.abs((x + cellPx * 0.5f) - waveX)
                    val waveBoost = (1f - (dist / waveRadius)).coerceIn(0f, 1f)
                    val smoothBoost = waveBoost * waveBoost * (3f - 2f * waveBoost)
                    for (row in 0 until rows) {
                        val y = topOffset + row * step
                        val baseAlpha = 0.045f + (((col * 3 + row * 5) % 4) * 0.012f)
                        val alpha = (baseAlpha + smoothBoost * 0.14f).coerceIn(0f, 0.24f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = alpha),
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = corner,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatsGlassSkeletonPill(
                    sweepProgress = sweepProgress,
                    modifier = Modifier.width(88.dp).height(11.dp),
                    cornerRadius = 5.dp,
                )
            }
        }
    }
}

@Composable
private fun StatCardSkeleton(
    sweepProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalDarkMode.current
    val containerColor = if (isDark) Color(0xFF000000) else Color.White
    val contentColor = if (isDark) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.onSurface
    val borderStroke = BorderStroke(
        0.5.dp,
        if (isDark) LiquidGlassTokens.SpecularBorderSubtle else LiquidGlassTokens.LightSpecularBorder,
    )

    Card(
        modifier = modifier.heightIn(min = StatCardMinHeight),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = borderStroke,
        shape = AppShapes.CardMedium
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statsSpecularSweep(progress = sweepProgress, peakAlpha = 0.09f)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(AppShapes.Chip)
                    .background(Color(0xFF000000))
                    .statsSpecularSweep(progress = sweepProgress, peakAlpha = 0.16f)
                    .border(
                        BorderStroke(0.5.dp, if (isDark) LiquidGlassTokens.SpecularBorderSubtle else LiquidGlassTokens.LightSpecularBorder),
                        AppShapes.Chip
                    )
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsGlassSkeletonPill(
                    sweepProgress = sweepProgress,
                    modifier = Modifier
                        .width(74.dp)
                        .height(24.dp),
                    cornerRadius = 7.dp,
                )
                StatsGlassSkeletonPill(
                    sweepProgress = sweepProgress,
                    modifier = Modifier
                        .width(88.dp)
                        .height(12.dp),
                    cornerRadius = 6.dp,
                )
            }
        }
    }
}

@Composable
private fun StatsGlassSkeletonPill(
    sweepProgress: () -> Float,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF000000))
            .statsSpecularSweep(progress = sweepProgress, peakAlpha = 0.16f, edgeAlpha = 0.045f)
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, shape)
    )
}

@Composable
private fun ChatHeatmapCard(
    heatmapData: List<HeatmapDay>,
    showEmptyState: Boolean,
    modifier: Modifier = Modifier
) {
    val haptics = rememberPremiumHaptics()
    val today = LocalDate.now()
    val activeLocale = currentAppLocale()
    val isDark = LocalDarkMode.current
    val borderStroke = BorderStroke(
        0.5.dp,
        if (isDark) LiquidGlassTokens.SpecularBorderSubtle else LiquidGlassTokens.LightSpecularBorder,
    )
    DomChatActivityHeatmapCard(
        heatmapData = heatmapData.map { day ->
            CalendarHeatmapDay(
                date = kotlinx.datetime.LocalDate(day.date.year, day.date.monthValue, day.date.dayOfMonth),
                count = day.count,
            )
        },
        today = kotlinx.datetime.LocalDate(today.year, today.monthValue, today.dayOfMonth),
        activityTitle = stringResource(R.string.menu_activity_title),
        emptyText = stringResource(R.string.menu_activity_empty),
        weekdayLabels = listOf(
            stringResource(R.string.menu_weekday_monday),
            "",
            stringResource(R.string.menu_weekday_wednesday),
            "",
            stringResource(R.string.menu_weekday_friday),
            "",
            stringResource(R.string.menu_weekday_sunday),
        ),
        lessLabel = stringResource(R.string.menu_activity_less),
        moreLabel = stringResource(R.string.menu_activity_more),
        fallbackMonthLabel = stringResource(R.string.activity_timeline_title),
        monthName = { month: CalendarMonth, abbreviated: Boolean ->
            YearMonth.of(month.year, month.monthNumber).month.getDisplayName(
                if (abbreviated) TextStyle.SHORT else TextStyle.FULL,
                activeLocale,
            )
        },
        messageCountText = { count ->
            pluralStringResource(
                R.plurals.menu_messages_count,
                count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                formatCount(count),
            )
        },
        showEmptyState = showEmptyState,
        darkTheme = isDark,
        border = borderStroke,
        onMonthSelected = { haptics.perform(HapticPattern.Pop) },
        modifier = modifier,
    )
}

private fun heatmapWidthForWeeks(
    weekCount: Int,
    cellSize: Dp,
    cellSpacing: Dp,
): Dp {
    if (weekCount <= 0) return 0.dp
    return (cellSize * weekCount) + (cellSpacing * (weekCount - 1))
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: DomChatStatIcon,
    accentColor: Color = Color.White,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val isDark = LocalDarkMode.current
    val containerColor = if (isDark) Color(0xFF000000) else Color.White
    val contentColor = if (isDark) Color(0xFFF2F2F7) else MaterialTheme.colorScheme.onSurface
    val borderStroke = BorderStroke(
        0.5.dp,
        if (isDark) LiquidGlassTokens.SpecularBorderSubtle else LiquidGlassTokens.LightSpecularBorder,
    )
    DomChatStatCard(
        title = title,
        value = value,
        containerColor = containerColor,
        contentColor = contentColor,
        border = borderStroke,
        iconBackgroundColor = Color(0xFF000000),
        iconBorder = borderStroke,
        modifier = modifier,
        subtitle = subtitle,
        icon = { me.lucid.domchat.ui.components.stats.DomChatStatIconGlyph(icon, tint = Color.White) },
    )
}

private fun formatCount(count: Long): String {
    val locale = currentAppLocale()
    return when {
        count >= 1_000_000 -> String.format(locale, "%.1fM", count / 1_000_000.0)
        count >= 10_000 -> String.format(locale, "%.1fK", count / 1_000.0)
        count >= 1_000 -> String.format(locale, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}

private fun formatTokenCount(count: Long): String {
    val locale = currentAppLocale()
    return when {
        count >= 1_000_000_000 -> String.format(locale, "%.1fB", count / 1_000_000_000.0)
        count >= 1_000_000 -> String.format(locale, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(locale, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
