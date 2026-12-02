@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package me.lucid.domchat.ui.pages.setting

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.FontConfig
import me.lucid.domchat.data.datastore.FontSettings
import me.lucid.domchat.data.datastore.FontSource
import me.lucid.domchat.data.datastore.normalize
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.components.ui.DomChatDestructiveConfirmDialog
import me.lucid.domchat.ui.components.ui.DomChatSlider
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.modifier.ApplyDialogWindowBlur
import me.lucid.domchat.ui.modifier.fadeEdges
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.motion.ExpandableContent
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.AppShapes
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.appFontConfigFromSettings
import me.lucid.domchat.ui.theme.builtinFontFamilyFor
import me.lucid.domchat.ui.theme.rememberAppFontFamily
import me.lucid.domchat.ui.theme.rememberCodeFontFamily
import me.lucid.domchat.utils.FontFileManager
import me.lucid.domchat.utils.plus
import org.koin.androidx.compose.koinViewModel
import java.util.Locale
import kotlin.math.roundToInt

internal const val PhoneSystemFontToggleTag = "phone_system_font_toggle"

private val FontsPureBlack = Color(0xFF000000)
private val FontsSolidRed = Color(0xFFE53935)

private data class BuiltinAppFontOption(
    val source: FontSource,
    val name: String,
    val category: String, // "Sans" or "Serif"
    val isDefault: Boolean = false,
)

private data class BuiltinMonoFontOption(
    val source: FontSource,
    val name: String,
    val isDefault: Boolean = false,
)

private val BuiltinAppFontOptions = listOf(
    BuiltinAppFontOption(FontSource.GeistSerif, "Geist Serif", "Serif", isDefault = true),
    BuiltinAppFontOption(FontSource.SfPro, "SF Pro", "Sans"),
    BuiltinAppFontOption(FontSource.Geist, "Geist", "Sans"),
    BuiltinAppFontOption(FontSource.GoogleSans, "Google Sans", "Sans"),
    BuiltinAppFontOption(FontSource.NewYork, "New York", "Serif"),
    BuiltinAppFontOption(FontSource.InstrumentSerif, "Instrument Serif", "Serif"),
)

private val BuiltinMonoFontOptions = listOf(
    BuiltinMonoFontOption(FontSource.GeistMono, "Geist Mono", isDefault = true),
    BuiltinMonoFontOption(FontSource.SfMono, "SF Mono"),
    BuiltinMonoFontOption(FontSource.GoogleSansCode, "Google Sans Code"),
)

@Composable
fun SettingFontsPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var localFontSettings by remember(settings) {
        mutableStateOf(settings.displaySetting.fontSettings.normalize())
    }
    val context = LocalContext.current
    val fontManager = remember { FontFileManager(context) }

    var showResetAllDialog by remember { mutableStateOf(false) }

    fun persistFontSettings(fontSettings: FontSettings) {
        val normalizedFontSettings = fontSettings.normalize()
        val newDisplaySetting = settings.displaySetting.copy(fontSettings = normalizedFontSettings)
        vm.updateSettings(settings.copy(displaySetting = newDisplaySetting))
    }

    fun updateLocalFontSettings(fontSettings: FontSettings, persist: Boolean = false) {
        val normalizedFontSettings = fontSettings.normalize()
        localFontSettings = normalizedFontSettings
        if (persist) {
            persistFontSettings(normalizedFontSettings)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        containerColor = FontsPureBlack,
        topBar = {
            OneUITopAppBar(
                title = stringResource(R.string.setting_fonts_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = { BackButton() },
                actions = {
                    IconButton(onClick = { showResetAllDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.setting_fonts_reset_all),
                            tint = Color.White,
                        )
                    }
                }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { contentPadding ->
        FontSettingsContent(
            fontSettings = localFontSettings,
            fontManager = fontManager,
            contentPadding = contentPadding,
            onFontSettingsChange = ::updateLocalFontSettings
        )
    }

    if (showResetAllDialog) {
        ApplyDialogWindowBlur()
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = FontsPureBlack,
            shape = AppShapes.SettingDialog,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, AppShapes.SettingDialog),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.78f),
            title = {
                Text(stringResource(R.string.setting_fonts_reset_all_title))
            },
            text = {
                Text(stringResource(R.string.setting_fonts_reset_all_desc))
            },
            confirmButton = {
                Surface(
                    onClick = {
                        updateLocalFontSettings(FontSettings(), persist = true)
                        showResetAllDialog = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = FontsSolidRed,
                ) {
                    Text(
                        text = stringResource(R.string.setting_fonts_reset_all),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) {
                    Text(stringResource(R.string.cancel), color = Color.White.copy(alpha = 0.75f))
                }
            }
        )
    }
}

@Composable
internal fun FontSettingsContent(
    fontSettings: FontSettings,
    fontManager: FontFileManager,
    onFontSettingsChange: (FontSettings, Boolean) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val normalizedFontSettings = fontSettings.normalize()
    val lazyListState = rememberLazyListState()
    val canScrollBack by remember { derivedStateOf { lazyListState.canScrollBackward } }
    val canScrollForward by remember { derivedStateOf { lazyListState.canScrollForward } }
    val topFade by animateFloatAsState(
        targetValue = if (canScrollBack) 1f else 0f,
        animationSpec = tween(200),
        label = "fonts_top_fade",
    )
    val bottomFade by animateFloatAsState(
        targetValue = if (canScrollForward) 1f else 0f,
        animationSpec = tween(200),
        label = "fonts_bottom_fade",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FontsPureBlack)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding)
                .settingsEdgeBlur(listState = lazyListState, topInsetDp = contentPadding.calculateTopPadding())
                .fadeEdges(topProgress = topFade, bottomProgress = bottomFade, fadeHeight = 96f),
            state = lazyListState,
            contentPadding = contentPadding + PaddingValues(top = 6.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Live Animated Preview at the top so every font switch animates right in view
            item(key = "fonts_preview") {
                SettingsGroup(title = stringResource(R.string.setting_fonts_preview)) {
                    AnimatedFontPreviewCard(fontSettings = normalizedFontSettings)
                }
            }

            // 2. General (Use Phone System Font toggle)
            item(key = "fonts_general") {
                SettingsGroup(title = stringResource(R.string.setting_fonts_general)) {
                    SettingGroupItem(
                        title = stringResource(R.string.setting_fonts_use_system),
                        subtitle = stringResource(R.string.setting_fonts_use_system_desc),
                        trailing = {
                            HapticSwitch(
                                checked = normalizedFontSettings.usePhoneSystemFont,
                                onCheckedChange = { enabled ->
                                    onFontSettingsChange(
                                        normalizedFontSettings.copy(usePhoneSystemFont = enabled),
                                        true
                                    )
                                },
                                modifier = Modifier.testTag(PhoneSystemFontToggleTag)
                            )
                        }
                    )
                }
            }

            // 3. 6 Built-In App Fonts (3 Sans + 3 Serif) + Custom Import
            item(key = "fonts_app_selector") {
                ExpandableContent(visible = !normalizedFontSettings.usePhoneSystemFont) {
                    AppFontSelectorSection(
                        title = stringResource(R.string.setting_fonts_app_font),
                        config = normalizedFontSettings.headerFont,
                        fontManager = fontManager,
                        onConfigChange = { newConfig, persist ->
                            onFontSettingsChange(
                                normalizedFontSettings.copy(
                                    headerFont = newConfig,
                                    contentFont = newConfig
                                ),
                                persist
                            )
                        }
                    )
                }
            }

            // 4. 3 Built-In Code / Mono Fonts + Custom Import
            item(key = "fonts_code_selector") {
                ExpandableContent(visible = !normalizedFontSettings.usePhoneSystemFont) {
                    CodeFontSelectorSection(
                        title = stringResource(R.string.setting_fonts_code_blocks),
                        config = normalizedFontSettings.codeFont,
                        fontManager = fontManager,
                        onConfigChange = { newConfig, persist ->
                            onFontSettingsChange(
                                normalizedFontSettings.copy(codeFont = newConfig),
                                persist
                            )
                        }
                    )
                }
            }

            // 5. Fine-Tuning (Size, Line Spacing, Letter Spacing + any Custom Variable Axes)
            item(key = "fonts_fine_tuning") {
                ExpandableContent(visible = !normalizedFontSettings.usePhoneSystemFont) {
                    TypographyFineTuningSection(
                        config = normalizedFontSettings.headerFont,
                        onConfigChange = { newConfig, persist ->
                            onFontSettingsChange(
                                normalizedFontSettings.copy(
                                    headerFont = newConfig,
                                    contentFont = newConfig
                                ),
                                persist
                            )
                        }
                    )
                }
            }
        }

        // Compact 5dp optical blur bottom fade chin
        me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge(
            modifier = Modifier.align(Alignment.BottomCenter),
            height = 52.dp,
            fromTop = false,
        )
    }
}

@Composable
private fun AnimatedFontPreviewCard(fontSettings: FontSettings) {
    val normalized = fontSettings.normalize()
    val appConfig = appFontConfigFromSettings(normalized)
    val appFontFamily = rememberAppFontFamily(normalized)
    val codeFontFamily = rememberCodeFontFamily(normalized)

    val appLabel = remember(normalized.usePhoneSystemFont, appConfig.fontSource, appConfig.customFontName) {
        if (normalized.usePhoneSystemFont) "Phone System"
        else fontSourceDisplayLabel(appConfig, isCode = false, prefixCustom = true)
    }
    val codeLabel = remember(normalized.usePhoneSystemFont, normalized.codeFont.fontSource, normalized.codeFont.customFontName) {
        if (normalized.usePhoneSystemFont) "System Mono"
        else fontSourceDisplayLabel(normalized.codeFont, isCode = true, prefixCustom = true)
    }

    val appTransitionKey = remember(normalized.usePhoneSystemFont, appConfig.fontSource, appConfig.customFontPath) {
        "${normalized.usePhoneSystemFont}|${appConfig.fontSource.name}|${appConfig.customFontPath.orEmpty()}"
    }
    val codeTransitionKey = remember(normalized.usePhoneSystemFont, normalized.codeFont.fontSource, normalized.codeFont.customFontPath) {
        "${normalized.usePhoneSystemFont}|${normalized.codeFont.fontSource.name}|${normalized.codeFont.customFontPath.orEmpty()}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f)
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Active font pair badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = appLabel,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -it / 6 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 6 })
                },
                label = "preview_app_badge",
            ) { label ->
                PreviewPillBadge(text = label)
            }
            AnimatedContent(
                targetState = codeLabel,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 6 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { -it / 6 })
                },
                label = "preview_code_badge",
            ) { label ->
                PreviewPillBadge(text = label)
            }
        }

        // Smooth morphing App Font preview (Headline + Roleplay Narration & Dialogue)
        AnimatedContent(
            targetState = appTransitionKey,
            transitionSpec = {
                (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(240, easing = FastOutSlowInEasing))) togetherWith
                    (fadeOut(tween(150)) + scaleOut(targetScale = 0.985f, animationSpec = tween(150)))
            },
            label = "preview_app_font_morph",
        ) { _ ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Midnight at the Glass Observatory",
                    style = TextStyle(
                        fontFamily = appFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (20f * appConfig.fontSize).sp,
                        lineHeight = (26f * appConfig.fontSize * appConfig.lineHeight).sp,
                        letterSpacing = appConfig.letterSpacing.sp,
                        color = Color.White,
                    ),
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color.White.copy(alpha = 0.66f))) {
                            append("Rain traced silver paths down the black glass as she set the lantern on the desk. ")
                        }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.90f))) {
                            append("\"You brought the star charts after all,\" she murmured, watching the skyline glow.")
                        }
                    },
                    style = TextStyle(
                        fontFamily = appFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = (14.5f * appConfig.fontSize).sp,
                        lineHeight = (22f * appConfig.fontSize * appConfig.lineHeight).sp,
                        letterSpacing = appConfig.letterSpacing.sp,
                    ),
                )
            }
        }

        // Smooth morphing Code / Mono Font preview
        AnimatedContent(
            targetState = codeTransitionKey,
            transitionSpec = {
                (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.985f, animationSpec = tween(140)))
            },
            label = "preview_code_font_morph",
        ) { _ ->
            val shortAppName = appLabel.substringBefore(" ·")
            val shortCodeName = codeLabel.substringBefore(" ·")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(FontsPureBlack)
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(13.dp))
                    .padding(horizontal = 13.dp, vertical = 11.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF93C5FD))) { append("val ") }
                        withStyle(SpanStyle(color = Color(0xFFC4B5FD))) { append("theme") }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.85f))) { append(" = Typography(\n  app = ") }
                        withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("\"$shortAppName\"") }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.85f))) { append(",\n  mono = ") }
                        withStyle(SpanStyle(color = Color(0xFF6EE7B7))) { append("\"$shortCodeName\"") }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.85f))) { append("\n) ") }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.44f))) { append("// 0123 != ->") }
                    },
                    style = TextStyle(
                        fontFamily = codeFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = (12.5f * appConfig.fontSize).sp,
                        lineHeight = (19f * appConfig.fontSize * appConfig.lineHeight).sp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PreviewPillBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FontsPureBlack,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.84f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun AppFontSelectorSection(
    title: String,
    config: FontConfig,
    fontManager: FontFileManager,
    onConfigChange: (FontConfig, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    var categoryTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Sans, 2 = Serif
    var showDeleteDialog by remember { mutableStateOf(false) }

    val resolvedSelected = if (config.fontSource == FontSource.Custom) FontSource.Custom else config.fontSource.resolvedAppSource()

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    cursor.moveToFirst()
                    if (nameIndex >= 0) cursor.getString(nameIndex) else context.getString(R.string.setting_fonts_source_custom_fallback)
                } ?: context.getString(R.string.setting_fonts_source_custom_fallback)

                val fontPath = fontManager.importFont(uri, displayName)
                if (fontPath != null) {
                    val axes = fontManager.detectFontAxes(fontPath)
                    val features = fontManager.detectFontFeatures(fontPath)
                    onConfigChange(
                        config.copy(
                            fontSource = FontSource.Custom,
                            customFontPath = fontPath,
                            customFontName = displayName,
                            customAxes = axes,
                            features = features,
                        ),
                        true,
                    )
                }
            }
        }
    }

    SettingsGroup(title = title) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Gliding Liquid Glass Category Filter (All | Sans | Serif)
            val categories = remember { listOf("All (6)", "Sans (3)", "Serif (3)") }
            me.lucid.domchat.ui.motion.LiquidGlassSegmentedTabs(
                tabs = categories,
                selectedIndex = categoryTab,
                onSelect = { categoryTab = it },
                height = 38.dp,
                fontSize = 12.sp,
                containerCornerRadius = 13.dp,
                thumbCornerRadius = 10.dp,
            )

            // Smooth horizontal slide between All / Sans / Serif
            AnimatedContent(
                targetState = categoryTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) { if (forward) it / 4 else -it / 4 } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(spring(dampingRatio = 0.86f, stiffness = 360f)) { if (forward) -it / 4 else it / 4 } +
                            fadeOut(tween(130)))
                },
                label = "app_font_category_slide",
            ) { tab ->
                val filtered = remember(tab) {
                    when (tab) {
                        1 -> BuiltinAppFontOptions.filter { it.category == "Sans" }
                        2 -> BuiltinAppFontOptions.filter { it.category == "Serif" }
                        else -> BuiltinAppFontOptions
                    }
                }
                val rows = remember(filtered) { filtered.chunked(2) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { option ->
                                BuiltinAppFontTile(
                                    option = option,
                                    selected = resolvedSelected == option.source,
                                    onClick = {
                                        haptics.perform(HapticPattern.Success)
                                        onConfigChange(
                                            config.copy(
                                                fontSource = option.source,
                                                roundness = 0f,
                                            ),
                                            true,
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Active Custom Font card (if any)
            if (config.fontSource == FontSource.Custom && config.customFontName != null) {
                CustomFontInfoRow(
                    fontName = config.customFontName,
                    axisCount = config.customAxes.size,
                    onDeleteClick = { showDeleteDialog = true },
                )
            }

            // Import Custom Font button
            ImportCustomFontButton(
                label = "Import Custom Font (.ttf / .otf)",
                onClick = {
                    haptics.perform(HapticPattern.Pop)
                    fontPicker.launch(
                        arrayOf(
                            "font/ttf",
                            "font/otf",
                            "application/x-font-ttf",
                            "application/x-font-otf",
                            "application/octet-stream"
                        )
                    )
                }
            )
        }
    }

    DomChatDestructiveConfirmDialog(
        visible = showDeleteDialog,
        title = stringResource(R.string.setting_fonts_delete_title),
        consequence = stringResource(R.string.setting_fonts_delete_consequence),
        onDismiss = { showDeleteDialog = false },
        onConfirm = {
            config.customFontPath?.let { fontManager.deleteFont(it) }
            onConfigChange(
                config.copy(
                    fontSource = FontSource.GeistSerif,
                    customFontPath = null,
                    customFontName = null,
                    customAxes = emptyList(),
                    features = emptyList(),
                ),
                true,
            )
            showDeleteDialog = false
        },
    )
}

@Composable
private fun BuiltinAppFontTile(
    option: BuiltinAppFontOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileFamily = remember(option.source) { builtinFontFamilyFor(option.source) }
    var bounceCount by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (bounceCount % 2 == 1) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "font_tile_bounce",
    )
    LaunchedEffect(bounceCount) {
        if (bounceCount % 2 == 1) {
            delay(100)
            bounceCount++
        }
    }

    // One-shot specular light-sweep when selected
    val sweepProgress = remember { Animatable(-0.6f) }
    LaunchedEffect(selected) {
        if (selected) {
            sweepProgress.snapTo(-0.5f)
            sweepProgress.animateTo(1.7f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        }
    }

    val tileShape = RoundedCornerShape(16.dp)
    val sweepBrush = if (sweepProgress.value in -0.45f..1.65f) {
        Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent,
            ),
            start = Offset(sweepProgress.value * 360f - 100f, 0f),
            end = Offset(sweepProgress.value * 360f + 100f, 180f),
        )
    } else null

    Surface(
        onClick = {
            bounceCount++
            onClick()
        },
        shape = tileShape,
        color = FontsPureBlack,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            brush = if (selected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        ),
        modifier = modifier.scale(scale),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (sweepBrush != null) Modifier.background(sweepBrush) else Modifier)
                .padding(13.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "Aa",
                        style = TextStyle(
                            fontFamily = tileFamily,
                            fontSize = 26.sp,
                            lineHeight = 29.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        ),
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 420f)) + fadeIn(tween(150)),
                        exit = scaleOut(tween(120)) + fadeOut(tween(120)),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = FontsPureBlack,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Text(
                    text = option.name,
                    style = TextStyle(
                        fontFamily = tileFamily,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MiniMetaBadge(text = option.category, highlighted = false)
                    if (option.isDefault) {
                        MiniMetaBadge(text = "Default", highlighted = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeFontSelectorSection(
    title: String,
    config: FontConfig,
    fontManager: FontFileManager,
    onConfigChange: (FontConfig, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    var showDeleteDialog by remember { mutableStateOf(false) }

    val resolvedSelected = if (config.fontSource == FontSource.Custom) FontSource.Custom else config.fontSource.resolvedCodeSource()

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    cursor.moveToFirst()
                    if (nameIndex >= 0) cursor.getString(nameIndex) else context.getString(R.string.setting_fonts_source_custom_fallback)
                } ?: context.getString(R.string.setting_fonts_source_custom_fallback)

                val fontPath = fontManager.importFont(uri, displayName)
                if (fontPath != null) {
                    val axes = fontManager.detectFontAxes(fontPath)
                    val features = fontManager.detectFontFeatures(fontPath)
                    onConfigChange(
                        config.copy(
                            fontSource = FontSource.Custom,
                            customFontPath = fontPath,
                            customFontName = displayName,
                            customAxes = axes,
                            features = features,
                        ),
                        true,
                    )
                }
            }
        }
    }

    SettingsGroup(title = title) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BuiltinMonoFontOptions.forEach { option ->
                    BuiltinMonoFontTile(
                        option = option,
                        selected = resolvedSelected == option.source,
                        onClick = {
                            haptics.perform(HapticPattern.Success)
                            onConfigChange(
                                config.copy(
                                    fontSource = option.source,
                                    roundness = 0f,
                                ),
                                true,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (config.fontSource == FontSource.Custom && config.customFontName != null) {
                CustomFontInfoRow(
                    fontName = config.customFontName,
                    axisCount = config.customAxes.size,
                    onDeleteClick = { showDeleteDialog = true },
                )
            }

            ImportCustomFontButton(
                label = "Import Custom Mono Font (.ttf / .otf)",
                onClick = {
                    haptics.perform(HapticPattern.Pop)
                    fontPicker.launch(
                        arrayOf(
                            "font/ttf",
                            "font/otf",
                            "application/x-font-ttf",
                            "application/x-font-otf",
                            "application/octet-stream"
                        )
                    )
                }
            )
        }
    }

    DomChatDestructiveConfirmDialog(
        visible = showDeleteDialog,
        title = stringResource(R.string.setting_fonts_delete_title),
        consequence = stringResource(R.string.setting_fonts_delete_consequence),
        onDismiss = { showDeleteDialog = false },
        onConfirm = {
            config.customFontPath?.let { fontManager.deleteFont(it) }
            onConfigChange(
                config.copy(
                    fontSource = FontSource.GeistMono,
                    customFontPath = null,
                    customFontName = null,
                    customAxes = emptyList(),
                    features = emptyList(),
                ),
                true,
            )
            showDeleteDialog = false
        },
    )
}

@Composable
private fun BuiltinMonoFontTile(
    option: BuiltinMonoFontOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val monoFamily = remember(option.source) { builtinFontFamilyFor(option.source) }
    var bounceCount by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (bounceCount % 2 == 1) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "mono_tile_bounce",
    )
    LaunchedEffect(bounceCount) {
        if (bounceCount % 2 == 1) {
            delay(100)
            bounceCount++
        }
    }

    val sweepProgress = remember { Animatable(-0.6f) }
    LaunchedEffect(selected) {
        if (selected) {
            sweepProgress.snapTo(-0.5f)
            sweepProgress.animateTo(1.7f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        }
    }

    val tileShape = RoundedCornerShape(14.dp)
    val sweepBrush = if (sweepProgress.value in -0.45f..1.65f) {
        Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent,
            ),
            start = Offset(sweepProgress.value * 260f - 80f, 0f),
            end = Offset(sweepProgress.value * 260f + 80f, 150f),
        )
    } else null

    Surface(
        onClick = {
            bounceCount++
            onClick()
        },
        shape = tileShape,
        color = FontsPureBlack,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            brush = if (selected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
        ),
        modifier = modifier
            .height(108.dp)
            .scale(scale),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (sweepBrush != null) Modifier.background(sweepBrush) else Modifier)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "{0x}",
                        style = TextStyle(
                            fontFamily = monoFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        ),
                    )
                    AnimatedVisibility(
                        visible = selected,
                        enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 420f)) + fadeIn(tween(150)),
                        exit = scaleOut(tween(120)) + fadeOut(tween(120)),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = FontsPureBlack,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = option.name,
                        style = TextStyle(
                            fontFamily = monoFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiniMetaBadge(
                        text = if (option.isDefault) "Default" else "Mono",
                        highlighted = option.isDefault,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetaBadge(
    text: String,
    highlighted: Boolean,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(FontsPureBlack)
            .border(
                0.5.dp,
                if (highlighted) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlighted) Color.White else Color.White.copy(alpha = 0.65f),
            maxLines = 1,
        )
    }
}

@Composable
private fun CustomFontInfoRow(
    fontName: String,
    axisCount: Int,
    onDeleteClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(FontsPureBlack)
            .border(0.75.dp, LiquidGlassTokens.SpecularBorderBrush, RoundedCornerShape(13.dp))
            .padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Custom: $fontName",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (axisCount > 0) {
                Text(
                    text = stringResource(R.string.setting_fonts_variable_font, axisCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.62f),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            onClick = onDeleteClick,
            shape = RoundedCornerShape(10.dp),
            color = FontsSolidRed,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.setting_fonts_remove),
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.setting_fonts_remove),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ImportCustomFontButton(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = FontsPureBlack,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.FileUpload,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TypographyFineTuningSection(
    config: FontConfig,
    onConfigChange: (FontConfig, Boolean) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.setting_fonts_typography)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FontAxisSlider(
                label = stringResource(R.string.setting_fonts_size),
                value = config.fontSize.coerceIn(0.85f, 1.35f),
                valueRange = 0.85f..1.35f,
                steps = 9,
                formatValue = { "${(it * 100).roundToInt()}%" },
                onValueChange = { onConfigChange(config.copy(fontSize = it), false) },
                onValueChangeFinished = { onConfigChange(config, true) },
            )

            FontAxisSlider(
                label = "Line Spacing",
                value = config.lineHeight.coerceIn(0.90f, 1.35f),
                valueRange = 0.90f..1.35f,
                steps = 8,
                formatValue = { String.format(Locale.US, "%.2fx", it) },
                onValueChange = { onConfigChange(config.copy(lineHeight = it), false) },
                onValueChangeFinished = { onConfigChange(config, true) },
            )

            FontAxisSlider(
                label = stringResource(R.string.setting_fonts_letter_spacing),
                value = config.letterSpacing.coerceIn(-0.03f, 0.08f),
                valueRange = -0.03f..0.08f,
                steps = 10,
                formatValue = { String.format(Locale.US, "%+.2f em", it) },
                onValueChange = { onConfigChange(config.copy(letterSpacing = it), false) },
                onValueChangeFinished = { onConfigChange(config, true) },
            )

            if (config.fontSource == FontSource.Custom && config.customAxes.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.setting_fonts_axes),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f),
                )
                config.customAxes.forEach { axis ->
                    FontAxisSlider(
                        label = axis.name,
                        value = axis.currentValue,
                        valueRange = axis.minValue..axis.maxValue,
                        steps = ((axis.maxValue - axis.minValue) / 10).toInt().coerceIn(1, 20),
                        onValueChange = { newValue ->
                            val updatedAxes = config.customAxes.map {
                                if (it.tag == axis.tag) it.copy(currentValue = newValue) else it
                            }
                            onConfigChange(config.copy(customAxes = updatedAxes), false)
                        },
                        onValueChangeFinished = { onConfigChange(config, true) }
                    )
                }
            }

            if (config.fontSource == FontSource.Custom && config.features.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.setting_fonts_opentype_features),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.72f),
                )
                config.features.forEach { feature ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = feature.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text(text = feature.tag, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.56f))
                        }
                        HapticSwitch(
                            checked = feature.enabled,
                            onCheckedChange = { enabled ->
                                val updatedFeatures = config.features.map {
                                    if (it.tag == feature.tag) it.copy(enabled = enabled) else it
                                }
                                onConfigChange(config.copy(features = updatedFeatures), true)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Slider with local state for smooth dragging.
 * Updates the parent on every change for live preview, persists on release.
 */
@Composable
private fun FontAxisSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    formatValue: (Float) -> String = { it.roundToInt().toString() },
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {}
) {
    var localValue by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) {
        localValue = value
    }

    DomChatSlider(
        value = localValue,
        onValueChange = { newValue ->
            localValue = newValue
            onValueChange(newValue)
        },
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        label = label,
        valueText = formatValue(localValue),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun fontSourceDisplayLabel(
    config: FontConfig,
    isCode: Boolean,
    prefixCustom: Boolean = false,
): String {
    if (config.fontSource == FontSource.Custom) {
        val raw = config.customFontName ?: "Custom Font"
        return if (prefixCustom) "Custom · $raw" else raw
    }
    return if (isCode) {
        when (config.fontSource.resolvedCodeSource()) {
            FontSource.SfMono -> "SF Mono"
            FontSource.GeistMono -> "Geist Mono"
            FontSource.GoogleSansCode -> "Google Sans Code"
            else -> "SF Mono"
        }
    } else {
        when (config.fontSource.resolvedAppSource()) {
            FontSource.SfPro -> "SF Pro · Sans"
            FontSource.Geist -> "Geist · Sans"
            FontSource.GoogleSans -> "Google Sans · Sans"
            FontSource.NewYork -> "New York · Serif"
            FontSource.GeistSerif -> "Geist Serif · Serif"
            FontSource.InstrumentSerif -> "Instrument Serif · Serif"
            else -> "SF Pro · Sans"
        }
    }
}
