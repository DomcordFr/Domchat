package me.lucid.domchat.ui.pages.setting

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.DisplaySetting
import me.lucid.domchat.data.datastore.InterfaceStyle
import me.lucid.domchat.data.model.LiquidGlassMode
import me.lucid.domchat.ui.components.nav.BackButton
import me.lucid.domchat.ui.components.nav.DomChatBackButton
import me.lucid.domchat.ui.components.nav.OneUITopAppBar
import me.lucid.domchat.ui.components.ui.DomChatGlassPillButton
import me.lucid.domchat.ui.components.ui.DomChatSlider
import me.lucid.domchat.ui.components.ui.ToastAction
import me.lucid.domchat.ui.components.ui.ToastType
import me.lucid.domchat.ui.components.ui.permission.PermissionManager
import me.lucid.domchat.ui.components.ui.permission.PermissionNotification
import me.lucid.domchat.ui.components.ui.permission.rememberPermissionState
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.hooks.rememberSharedPreferenceBoolean
import me.lucid.domchat.ui.modifier.settingsEdgeBlur
import me.lucid.domchat.ui.motion.SettingsOpticalFadeEdge
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingDisplayPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val display = settings.displaySetting

    fun updateDisplaySettingTransform(transform: (DisplaySetting) -> DisplaySetting) {
        vm.updateDisplaySetting(transform)
    }

    var currentSubPage by remember { mutableStateOf(DisplaySubPage.ROOT) }
    var uiTintPickerOpen by remember { mutableStateOf(false) }
    var bubbleTintPickerOpen by remember { mutableStateOf(false) }
    var createNewConversationOnStart by rememberSharedPreferenceBoolean(
        "create_new_conversation_on_start",
        true,
    )

    val context = LocalContext.current
    val toaster = LocalToaster.current
    val haptics = rememberPremiumHaptics(enabled = display.enableUIHaptics)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lazyListState = rememberLazyListState()

    val permissionState = rememberPermissionState(
        permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setOf(PermissionNotification)
        } else {
            emptySet()
        },
    )
    PermissionManager(permissionState = permissionState)

    val expectedLinkedBubble = when (display.liquidGlassMode) {
        LiquidGlassMode.OLED -> InterfaceStyle.OLED
        LiquidGlassMode.SOFT_FROSTED -> InterfaceStyle.FROSTED
        LiquidGlassMode.BALANCED_BLEND,
        LiquidGlassMode.FULL_WATER_LENS -> InterfaceStyle.GLASS
    }
    LaunchedEffect(display.linkUiAndBubbleStyle, display.liquidGlassMode) {
        if (display.linkUiAndBubbleStyle && display.bubbleInterfaceStyle != expectedLinkedBubble) {
            updateDisplaySettingTransform { current ->
                if (!current.linkUiAndBubbleStyle) current else {
                    val linked = when (current.liquidGlassMode) {
                        LiquidGlassMode.OLED -> InterfaceStyle.OLED
                        LiquidGlassMode.SOFT_FROSTED -> InterfaceStyle.FROSTED
                        LiquidGlassMode.BALANCED_BLEND,
                        LiquidGlassMode.FULL_WATER_LENS -> InterfaceStyle.GLASS
                    }
                    if (current.bubbleInterfaceStyle == linked) current
                    else current.copy(bubbleInterfaceStyle = linked)
                }
            }
        }
    }

    LaunchedEffect(currentSubPage) {
        lazyListState.scrollToItem(0)
        scrollBehavior.state.heightOffset = 0f
    }

    BackHandler(enabled = currentSubPage != DisplaySubPage.ROOT) {
        haptics.perform(HapticPattern.Pop)
        currentSubPage = DisplaySubPage.ROOT
    }

    fun showShaderRestartToast(modeLabel: String) {
        toaster.show(
            message = "Switched to $modeLabel. Restart recommended for full shader reinitialization.",
            type = ToastType.Normal,
            action = ToastAction("Restart") {
                val packageManager = context.packageManager
                val intent = packageManager.getLaunchIntentForPackage(context.packageName)
                val componentName = intent?.component
                val mainIntent = android.content.Intent.makeRestartActivityTask(componentName)
                context.startActivity(mainIntent)
                kotlin.system.exitProcess(0)
            },
        )
    }

    val topBarTitle = when (currentSubPage) {
        DisplaySubPage.ROOT -> stringResource(R.string.setting_display_page_title)
        DisplaySubPage.SURFACE -> "Surface & Bar Optics"
        DisplaySubPage.BUBBLES -> "Chat Bubbles"
        DisplaySubPage.WALLPAPER -> "Wallpaper & Atmosphere"
        DisplaySubPage.MOTION -> "Chat Layout & Motion"
    }

    Scaffold(
        topBar = {
            OneUITopAppBar(
                title = topBarTitle,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (currentSubPage == DisplaySubPage.ROOT) {
                        BackButton()
                    } else {
                        DomChatBackButton(
                            onClick = { currentSubPage = DisplaySubPage.ROOT },
                            contentDescription = "Back",
                            onHaptic = { haptics.perform(HapticPattern.Pop) },
                        )
                    }
                },
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .settingsEdgeBlur(
                        listState = lazyListState,
                        topInsetDp = contentPadding.calculateTopPadding(),
                    ),
                state = lazyListState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
                item {
                    AnimatedContent(
                        targetState = currentSubPage,
                        transitionSpec = {
                            val forward = targetState != DisplaySubPage.ROOT
                            if (forward) {
                                (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(220)))
                                    .togetherWith(slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(160)))
                            } else {
                                (slideInHorizontally(tween(240)) { -it / 4 } + fadeIn(tween(220)))
                                    .togetherWith(slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(160)))
                            }
                        },
                        label = "display_subpage_transition",
                    ) { page ->
                        when (page) {
                            DisplaySubPage.ROOT -> DisplayRootHubContent(
                                display = display,
                                createNewConversationOnStart = createNewConversationOnStart,
                                onNavigate = { next ->
                                    haptics.perform(HapticPattern.Pop)
                                    currentSubPage = next
                                },
                                onToggleLinkUiAndBubbles = { linked ->
                                    haptics.perform(HapticPattern.Pop)
                                    updateDisplaySettingTransform { latest ->
                                        if (linked) {
                                            val syncedStyle = when (latest.liquidGlassMode) {
                                                LiquidGlassMode.OLED -> InterfaceStyle.OLED
                                                LiquidGlassMode.SOFT_FROSTED -> InterfaceStyle.FROSTED
                                                LiquidGlassMode.BALANCED_BLEND,
                                                LiquidGlassMode.FULL_WATER_LENS -> InterfaceStyle.GLASS
                                            }
                                            latest.copy(
                                                linkUiAndBubbleStyle = true,
                                                bubbleInterfaceStyle = syncedStyle,
                                            )
                                        } else {
                                            latest.copy(linkUiAndBubbleStyle = false)
                                        }
                                    }
                                },
                            )

                            DisplaySubPage.SURFACE -> SurfaceOpticsSubPage(
                                display = display,
                                onSelectTier = { targetMode ->
                                    var changed = false
                                    updateDisplaySettingTransform { latest ->
                                        if (latest.liquidGlassMode == targetMode) {
                                            latest
                                        } else {
                                            changed = true
                                            val syncedBubble = when (targetMode) {
                                                LiquidGlassMode.OLED -> InterfaceStyle.OLED
                                                LiquidGlassMode.SOFT_FROSTED -> InterfaceStyle.FROSTED
                                                LiquidGlassMode.BALANCED_BLEND,
                                                LiquidGlassMode.FULL_WATER_LENS -> InterfaceStyle.GLASS
                                            }
                                            if (latest.linkUiAndBubbleStyle) {
                                                latest.copy(
                                                    liquidGlassMode = targetMode,
                                                    bubbleInterfaceStyle = syncedBubble,
                                                )
                                            } else {
                                                latest.copy(liquidGlassMode = targetMode)
                                            }
                                        }
                                    }
                                    if (display.liquidGlassMode != targetMode || changed) {
                                        haptics.perform(HapticPattern.Pop)
                                        val modeLabel = when (targetMode) {
                                            LiquidGlassMode.OLED -> "Pure OLED"
                                            LiquidGlassMode.SOFT_FROSTED -> "Frosted Glass"
                                            LiquidGlassMode.BALANCED_BLEND,
                                            LiquidGlassMode.FULL_WATER_LENS -> "Liquid Glass"
                                        }
                                        showShaderRestartToast(modeLabel)
                                    }
                                },
                                onUpdate = { updated -> vm.updateDisplaySetting(updated) },
                                onOpenTintDialog = {
                                    haptics.perform(HapticPattern.Pop)
                                    uiTintPickerOpen = true
                                },
                            )

                            DisplaySubPage.BUBBLES -> ChatBubblesSubPage(
                                display = display,
                                onSelectMessageStyle = { style ->
                                    if (vm.settings.value.displaySetting.chatMessageStyle != style) {
                                        haptics.perform(HapticPattern.Pop)
                                    }
                                    updateDisplaySettingTransform { latest ->
                                        if (latest.chatMessageStyle == style) latest
                                        else latest.copy(chatMessageStyle = style)
                                    }
                                },
                                onSelectBubbleStyle = { style ->
                                    if (vm.settings.value.displaySetting.bubbleInterfaceStyle != style) {
                                        haptics.perform(HapticPattern.Pop)
                                    }
                                    updateDisplaySettingTransform { latest ->
                                        if (latest.bubbleInterfaceStyle == style) latest
                                        else latest.copy(bubbleInterfaceStyle = style)
                                    }
                                },
                                onUpdate = { updated -> vm.updateDisplaySetting(updated) },
                                onOpenTintDialog = {
                                    haptics.perform(HapticPattern.Pop)
                                    bubbleTintPickerOpen = true
                                },
                            )

                            DisplaySubPage.WALLPAPER -> WallpaperAtmosphereSubPage(
                                display = display,
                                onUpdate = { updated -> vm.updateDisplaySetting(updated) },
                            )

                            DisplaySubPage.MOTION -> ChatLayoutMotionSubPage(
                                display = display,
                                createNewConversationOnStart = createNewConversationOnStart,
                                onToggleCreateNewConversationOnStart = { enabled ->
                                    haptics.perform(HapticPattern.Pop)
                                    createNewConversationOnStart = enabled
                                },
                                onToggleNotificationOnCompletion = { enabled ->
                                    if (enabled && !permissionState.allPermissionsGranted) {
                                        permissionState.requestPermissions()
                                    }
                                    updateDisplaySettingTransform { latest ->
                                        latest.copy(enableNotificationOnMessageGeneration = enabled)
                                    }
                                },
                                onSelectAnimationSpeed = { speed ->
                                    if (vm.settings.value.displaySetting.animationSpeed != speed) {
                                        haptics.perform(HapticPattern.Tick)
                                    }
                                    updateDisplaySettingTransform { latest ->
                                        if (latest.animationSpeed == speed) latest
                                        else latest.copy(animationSpeed = speed)
                                    }
                                },
                                onToggleChatSwitchAnimation = { enabled ->
                                    updateDisplaySettingTransform { latest ->
                                        latest.copy(enableChatSwitchAnimation = enabled)
                                    }
                                },
                            )
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }

            SettingsOpticalFadeEdge(
                modifier = Modifier.align(Alignment.BottomCenter),
                height = 72.dp,
                fromTop = false,
            )
        }
    }

    TintColorPickerDialog(
        open = uiTintPickerOpen,
        onDismiss = { uiTintPickerOpen = false },
        initialColor = display.glassTintColor,
        onPick = { picked ->
            updateDisplaySettingTransform { it.copy(glassTintColor = picked) }
        },
    )

    TintColorPickerDialog(
        open = bubbleTintPickerOpen,
        onDismiss = { bubbleTintPickerOpen = false },
        initialColor = display.chatBubbleTintColor,
        onPick = { picked ->
            updateDisplaySettingTransform { it.copy(chatBubbleTintColor = picked) }
        },
    )
}

/**
 * HSV / Hex color picker dialog for glass and bubble tint washes
 * (Color wheel replacement: sliders + hex input + preview swatch).
 */
@Composable
private fun TintColorPickerDialog(
    open: Boolean,
    onDismiss: () -> Unit,
    initialColor: Long,
    onPick: (Long) -> Unit,
) {
    if (!open) return
    var pickerColor by remember { mutableStateOf(initialColor) }
    LaunchedEffect(initialColor) { pickerColor = initialColor }

    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(pickerColor.toInt(), hsv)
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1] * 100f) }
    var brightness by remember { mutableFloatStateOf(hsv[2] * 100f) }
    var alpha by remember { mutableFloatStateOf(Color(pickerColor).alpha * 100f) }
    var hex by remember { mutableStateOf(String.format("%08X", pickerColor.toInt())) }

    fun derive() {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation / 100f, brightness / 100f))
        val a = (alpha / 100f * 255f).toInt().coerceIn(0, 255)
        val r = android.graphics.Color.red(argb)
        val g = android.graphics.Color.green(argb)
        val b = android.graphics.Color.blue(argb)
        pickerColor = (android.graphics.Color.argb(a, r, g, b).toLong() and 0xFFFFFFFFL)
        hex = String.format("%08X", pickerColor.toInt())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF000000),
            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
            modifier = Modifier.padding(16.dp),
        ) {
            Column(modifier = Modifier.padding(20.dp).width(340.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(pickerColor)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = hex,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                tintSliderRow("Hue", "${hue.roundToInt()}°", hue, 0f..360f) {
                    hue = it
                    derive()
                }
                tintSliderRow("Saturation", "${saturation.roundToInt()}%", saturation, 0f..100f) {
                    saturation = it
                    derive()
                }
                tintSliderRow("Brightness", "${brightness.roundToInt()}%", brightness, 0f..100f) {
                    brightness = it
                    derive()
                }
                tintSliderRow("Alpha", "${alpha.roundToInt()}%", alpha, 0f..100f) {
                    alpha = it
                    derive()
                }

                OutlinedTextField(
                    value = hex,
                    onValueChange = { input ->
                        hex = input
                        try {
                            val raw = input.trimStart()
                            val parsed = android.graphics.Color.parseColor(if (raw.startsWith("#")) raw else "#$raw")
                            pickerColor = parsed.toLong()
                            val parsedHsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(parsed, parsedHsv)
                            hue = parsedHsv[0]
                            saturation = parsedHsv[1] * 100f
                            brightness = parsedHsv[2] * 100f
                            alpha = Color(parsed).alpha * 100f
                        } catch (_: IllegalArgumentException) {
                        }
                    },
                    singleLine = true,
                    maxLines = 1,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Hex") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.White.copy(alpha = 0.35f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = Color.White.copy(alpha = 0.8f),
                        unfocusedLabelColor = Color.White.copy(alpha = 0.45f),
                        cursorColor = Color.White.copy(alpha = 0.9f),
                    ),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    DomChatGlassPillButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    DomChatGlassPillButton(
                        text = "Apply",
                        onClick = {
                            onPick(pickerColor)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun tintSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    DomChatSlider(
        value = value,
        onValueChange = onChange,
        valueRange = valueRange,
        steps = 0,
        label = label,
        valueText = valueText,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
