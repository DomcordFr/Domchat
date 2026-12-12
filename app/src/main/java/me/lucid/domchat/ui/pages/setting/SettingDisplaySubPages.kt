package me.lucid.domchat.ui.pages.setting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.AnimationSpeedLevel
import me.lucid.domchat.data.datastore.DisplaySetting
import me.lucid.domchat.data.datastore.InterfaceStyle
import me.lucid.domchat.data.datastore.resolvedBubbleStyle
import me.lucid.domchat.data.model.BackgroundBlurMode
import me.lucid.domchat.data.model.ChatMessageStyle
import me.lucid.domchat.data.model.LiquidGlassMode
import me.lucid.domchat.ui.components.ui.DomChatGlassPillButton
import me.lucid.domchat.ui.components.ui.DomChatSlider
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.pages.setting.components.SettingGroupItem
import me.lucid.domchat.ui.pages.setting.components.SettingsGroup
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import kotlin.math.roundToInt

internal enum class DisplaySubPage {
    ROOT,
    SURFACE,
    BUBBLES,
    WALLPAPER,
    MOTION,
}

private enum class SurfaceTier(val title: String, val tabLabel: String, val desc: String) {
    LIQUID("Liquid Glass", "Liquid", "Refractive curvature & specular edges"),
    FROSTED("Frosted Glass", "Frosted", "Soft diffused blur, tuned for 60fps"),
    OLED("Pure OLED", "OLED", "True #000000 black, crisp borders"),
}

private val DisplayCardShape = RoundedCornerShape(16.dp)
private val DisplayInnerShape = RoundedCornerShape(12.dp)
private val DisplayTabThumbShape = RoundedCornerShape(9.dp)

@Composable
internal fun DisplayRootHubContent(
    display: DisplaySetting,
    createNewConversationOnStart: Boolean,
    onNavigate: (DisplaySubPage) -> Unit,
    onToggleLinkUiAndBubbles: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RootLiveThemeStage(
            display = display,
            onTapChrome = { onNavigate(DisplaySubPage.SURFACE) },
            onTapBubbles = { onNavigate(DisplaySubPage.BUBBLES) },
            onTapWallpaper = { onNavigate(DisplaySubPage.WALLPAPER) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        SettingsGroup(title = "") {
            SettingGroupItem(
                title = "Link UI & Bubbles",
                subtitle = if (display.linkUiAndBubbleStyle) {
                    "Chrome and message bubbles share one surface look"
                } else {
                    "Customize bubble glass independently from navigation chrome"
                },
                trailing = {
                    HapticSwitch(
                        checked = display.linkUiAndBubbleStyle,
                        onCheckedChange = onToggleLinkUiAndBubbles,
                    )
                },
            )
        }

        SettingsGroup(title = "Appearance & Behavior") {
            DisplayHubRow(
                icon = Icons.Rounded.BlurOn,
                title = "Surface & Bar Optics",
                subtitle = summarizeSurface(display),
                onClick = { onNavigate(DisplaySubPage.SURFACE) },
            )
            HubRowDivider()
            DisplayHubRow(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = "Chat Bubbles",
                subtitle = summarizeBubbles(display),
                onClick = { onNavigate(DisplaySubPage.BUBBLES) },
            )
            HubRowDivider()
            DisplayHubRow(
                icon = Icons.Rounded.Image,
                title = "Wallpaper & Atmosphere",
                subtitle = summarizeWallpaper(display),
                onClick = { onNavigate(DisplaySubPage.WALLPAPER) },
            )
            HubRowDivider()
            DisplayHubRow(
                icon = Icons.Rounded.Tune,
                title = "Chat Layout & Motion",
                subtitle = summarizeMotion(display, createNewConversationOnStart),
                onClick = { onNavigate(DisplaySubPage.MOTION) },
            )
        }
    }
}

@Composable
private fun DisplayHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    SettingGroupItem(
        title = title,
        subtitle = subtitle,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(22.dp),
            )
        },
        trailing = {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun HubRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = Color.White.copy(alpha = 0.08f),
    )
}

@Composable
private fun RootLiveThemeStage(
    display: DisplaySetting,
    onTapChrome: () -> Unit,
    onTapBubbles: () -> Unit,
    onTapWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPremiumHaptics(enabled = display.enableUIHaptics)
    val uiTier = display.liquidGlassMode.toSurfaceTier()
    val bubbleStyle = display.resolvedBubbleStyle
    val bothOled = uiTier == SurfaceTier.OLED && bubbleStyle == InterfaceStyle.OLED

    val effBubbleAlpha = if (display.linkUiAndBubbleStyle) display.glassAlpha else display.chatBubbleAlpha
    val effBubbleSpecular = if (display.linkUiAndBubbleStyle) display.glassSpecularIntensity else display.bubbleSpecularIntensity
    val effBubbleTint = if (display.linkUiAndBubbleStyle) display.glassTintColor else display.chatBubbleTintColor

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(DisplayCardShape)
            .background(Color(0xFF000000))
            .clickable {
                haptics.perform(HapticPattern.Pop)
                onTapWallpaper()
            },
    ) {
        PreviewChatBackdropLayer(
            globalBackground = display.globalBackground,
            showBackdrop = !bothOled || display.chatMessageStyle == ChatMessageStyle.TRANSPARENT_BOTTOM_BLUR,
            dimAlpha = if (display.globalBackground.isNullOrBlank()) 0f else display.globalBackgroundDim.coerceIn(0f, 0.95f),
            blurDp = display.globalBackgroundBlur,
            blurMode = display.backgroundBlurMode,
            fadeHeightFraction = display.globalBackgroundBlurHeightFraction,
            barGradientDensity = display.barGradientDensity,
        )

        // Authentic DomChat top bar -> Surface Optics
        PreviewMiniTopBar(
            tier = uiTier,
            alpha = display.glassAlpha,
            specular = display.glassSpecularIntensity,
            chromatic = display.chromaticDispersionEnabled,
            tintColorLong = display.glassTintColor,
            title = "Seraphina",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            onClick = {
                haptics.perform(HapticPattern.Pop)
                onTapChrome()
            },
        )

        // Authentic DomChat message bubbles -> Chat Bubbles
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 12.dp, bottom = 22.dp)
                .clip(DisplayInnerShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptics.perform(HapticPattern.Pop)
                    onTapBubbles()
                },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PreviewDomChatMessagePair(
                bubbleStyle = bubbleStyle,
                messageStyle = display.chatMessageStyle,
                alpha = effBubbleAlpha,
                specular = effBubbleSpecular,
                tintColorLong = effBubbleTint,
                compact = true,
            )
        }

        // Authentic DomChat bottom composer + caption overlaid cleanly on bottom fade
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.42f to Color(0xCC000000),
                            1.0f to Color(0xFF000000),
                        )
                    )
                )
                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            PreviewMiniComposerRow(
                tier = uiTier,
                alpha = display.glassAlpha,
                specular = display.glassSpecularIntensity,
                chromatic = display.chromaticDispersionEnabled,
                tintColorLong = display.glassTintColor,
                onClick = {
                    haptics.perform(HapticPattern.Pop)
                    onTapChrome()
                },
            )
            Text(
                text = "Tap top bar, bubbles, or backdrop to edit",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = Color.White.copy(alpha = 0.48f),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        // Crisp subtle border drawn above all inner layers
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, DisplayCardShape),
        )
    }
}

@Composable
internal fun SurfaceOpticsSubPage(
    display: DisplaySetting,
    onSelectTier: (LiquidGlassMode) -> Unit,
    onUpdate: (DisplaySetting) -> Unit,
    onOpenTintDialog: () -> Unit,
) {
    val activeTier = display.liquidGlassMode.toSurfaceTier()
    val latestDisplay by rememberUpdatedState(display)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MaterialModeDeck(
            activeTier = activeTier,
            isBubbleDeck = false,
            display = display,
            onTierSelected = { tier ->
                val targetMode = when (tier) {
                    SurfaceTier.LIQUID -> if (latestDisplay.liquidGlassMode == LiquidGlassMode.FULL_WATER_LENS) {
                        LiquidGlassMode.FULL_WATER_LENS
                    } else {
                        LiquidGlassMode.BALANCED_BLEND
                    }
                    SurfaceTier.FROSTED -> LiquidGlassMode.SOFT_FROSTED
                    SurfaceTier.OLED -> LiquidGlassMode.OLED
                }
                onSelectTier(targetMode)
            },
        )

        if (activeTier == SurfaceTier.OLED) {
            PureOledInfoCard(
                title = "Pure OLED Active",
                body = "Blur shaders, opacity tinting, refraction depth, and dispersion are bypassed so every bar, sheet, and card renders on true #000000 with crisp hairline borders.",
            )
        } else {
            SettingsGroup(title = "") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    var localGlassAlpha by remember(display.glassAlpha) {
                        mutableFloatStateOf(display.glassAlpha)
                    }
                    DisplaySliderItem(
                        label = "UI Glass Opacity",
                        valueText = "${(localGlassAlpha * 100).roundToInt()}%",
                        value = localGlassAlpha,
                        onValueChange = { localGlassAlpha = (it * 100f).roundToInt() / 100f },
                        onFinished = { onUpdate(latestDisplay.copy(glassAlpha = localGlassAlpha)) },
                    )

                    var localGlassBlur by remember(display.glassBlur) {
                        mutableFloatStateOf(display.glassBlur)
                    }
                    DisplaySliderItem(
                        label = "UI Glass Blur Radius",
                        valueText = "${localGlassBlur.roundToInt()} dp",
                        value = localGlassBlur,
                        valueRange = 0f..100f,
                        isInteger = true,
                        onValueChange = { localGlassBlur = it.roundToInt().toFloat() },
                        onFinished = { onUpdate(latestDisplay.copy(glassBlur = localGlassBlur)) },
                    )

                    AnimatedVisibility(
                        visible = activeTier == SurfaceTier.LIQUID,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            var localDepth by remember(display.glassDepthScale) {
                                mutableFloatStateOf(display.glassDepthScale)
                            }
                            DisplaySliderItem(
                                label = "UI Glass Depth / Refraction",
                                valueText = "${String.format(java.util.Locale.US, "%.1f", localDepth)}x",
                                value = localDepth,
                                valueRange = 0f..3.0f,
                                onValueChange = { localDepth = (it * 10f).roundToInt() / 10f },
                                onFinished = { onUpdate(latestDisplay.copy(glassDepthScale = localDepth)) },
                            )

                            var localSpec by remember(display.glassSpecularIntensity) {
                                mutableFloatStateOf(display.glassSpecularIntensity)
                            }
                            DisplaySliderItem(
                                label = "UI Glass Specular Highlight",
                                valueText = "${(localSpec * 100).roundToInt()}%",
                                value = localSpec,
                                onValueChange = { localSpec = (it * 100f).roundToInt() / 100f },
                                onFinished = { onUpdate(latestDisplay.copy(glassSpecularIntensity = localSpec)) },
                            )
                        }
                    }

                    TintColorTriggerRow(
                        title = "Glass Tint Color",
                        subtitle = "Tint wash over glass surfaces",
                        colorLong = display.glassTintColor,
                        onClick = onOpenTintDialog,
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    var localBarDensity by remember(display.barGradientDensity) {
                        mutableFloatStateOf(display.barGradientDensity)
                    }
                    DisplaySliderItem(
                        label = "Bar Gradient Density",
                        valueText = "${(localBarDensity * 100).roundToInt()}%",
                        value = localBarDensity,
                        onValueChange = { localBarDensity = (it * 100f).roundToInt() / 100f },
                        onFinished = { onUpdate(latestDisplay.copy(barGradientDensity = localBarDensity)) },
                    )

                    var localBarBlur by remember(display.barGradientBlur) {
                        mutableFloatStateOf(display.barGradientBlur)
                    }
                    DisplaySliderItem(
                        label = "Bar Gradient Blur",
                        valueText = "${localBarBlur.roundToInt()} dp",
                        value = localBarBlur,
                        valueRange = 0f..60f,
                        isInteger = true,
                        onValueChange = { localBarBlur = it.roundToInt().toFloat() },
                        onFinished = { onUpdate(latestDisplay.copy(barGradientBlur = localBarBlur)) },
                    )

                    AnimatedVisibility(
                        visible = activeTier == SurfaceTier.LIQUID,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                    Text(
                                        text = "Chromatic Dispersion",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Refracts subtle rainbow highlights along glass curvature edges.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.65f),
                                    )
                                }
                                HapticSwitch(
                                    checked = display.chromaticDispersionEnabled,
                                    onCheckedChange = { onUpdate(latestDisplay.copy(chromaticDispersionEnabled = it)) },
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
internal fun ChatBubblesSubPage(
    display: DisplaySetting,
    onSelectMessageStyle: (ChatMessageStyle) -> Unit,
    onSelectBubbleStyle: (InterfaceStyle) -> Unit,
    onUpdate: (DisplaySetting) -> Unit,
    onOpenTintDialog: () -> Unit,
) {
    val latestDisplay by rememberUpdatedState(display)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BubbleStyleDeck(
            activeStyle = display.chatMessageStyle,
            display = display,
            onStyleSelected = onSelectMessageStyle,
        )

        // When Link UI & Bubbles is ON, all other options except Chat Bubble Style stay hidden.
        if (!display.linkUiAndBubbleStyle) {
            Text(
                text = "Bubble Surface Material",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.padding(start = 16.dp),
            )

            val bubbleTier = display.resolvedBubbleStyle.toSurfaceTier()
            MaterialModeDeck(
                activeTier = bubbleTier,
                isBubbleDeck = true,
                display = display,
                onTierSelected = { tier ->
                    val style = when (tier) {
                        SurfaceTier.LIQUID -> InterfaceStyle.GLASS
                        SurfaceTier.FROSTED -> InterfaceStyle.FROSTED
                        SurfaceTier.OLED -> InterfaceStyle.OLED
                    }
                    onSelectBubbleStyle(style)
                },
            )

            if (bubbleTier == SurfaceTier.OLED) {
                PureOledInfoCard(
                    title = "Pure OLED Bubbles Active",
                    body = "Message bubbles render cleanly on true #000000 black with crisp hairline borders and zero blur overhead.",
                )
            } else {
                SettingsGroup(title = "") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        var localBubbleAlpha by remember(display.chatBubbleAlpha) {
                            mutableFloatStateOf(display.chatBubbleAlpha)
                        }
                        DisplaySliderItem(
                            label = "Bubble Opacity",
                            valueText = "${(localBubbleAlpha * 100).roundToInt()}%",
                            value = localBubbleAlpha,
                            onValueChange = { localBubbleAlpha = (it * 100f).roundToInt() / 100f },
                            onFinished = { onUpdate(latestDisplay.copy(chatBubbleAlpha = localBubbleAlpha)) },
                        )

                        var localBubbleBlur by remember(display.chatBubbleBlur) {
                            mutableFloatStateOf(display.chatBubbleBlur)
                        }
                        DisplaySliderItem(
                            label = "Bubble Blur Radius",
                            valueText = "${localBubbleBlur.roundToInt()} dp",
                            value = localBubbleBlur,
                            valueRange = 0f..100f,
                            isInteger = true,
                            onValueChange = { localBubbleBlur = it.roundToInt().toFloat() },
                            onFinished = { onUpdate(latestDisplay.copy(chatBubbleBlur = localBubbleBlur)) },
                        )

                        AnimatedVisibility(
                            visible = bubbleTier == SurfaceTier.LIQUID,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                var localBubbleDepth by remember(display.bubbleDepthScale) {
                                    mutableFloatStateOf(display.bubbleDepthScale)
                                }
                                DisplaySliderItem(
                                    label = "Bubble Depth / Refraction",
                                    valueText = "${String.format(java.util.Locale.US, "%.1f", localBubbleDepth)}x",
                                    value = localBubbleDepth,
                                    valueRange = 0f..3.0f,
                                    onValueChange = { localBubbleDepth = (it * 10f).roundToInt() / 10f },
                                    onFinished = { onUpdate(latestDisplay.copy(bubbleDepthScale = localBubbleDepth)) },
                                )

                                var localBubbleSpec by remember(display.bubbleSpecularIntensity) {
                                    mutableFloatStateOf(display.bubbleSpecularIntensity)
                                }
                                DisplaySliderItem(
                                    label = "Bubble Specular Intensity",
                                    valueText = "${(localBubbleSpec * 100).roundToInt()}%",
                                    value = localBubbleSpec,
                                    onValueChange = { localBubbleSpec = (it * 100f).roundToInt() / 100f },
                                    onFinished = { onUpdate(latestDisplay.copy(bubbleSpecularIntensity = localBubbleSpec)) },
                                )
                            }
                        }

                        TintColorTriggerRow(
                            title = "Bubble Tint Color",
                            subtitle = "Tint wash over chat bubbles",
                            colorLong = display.chatBubbleTintColor,
                            onClick = onOpenTintDialog,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WallpaperAtmosphereSubPage(
    display: DisplaySetting,
    onUpdate: (DisplaySetting) -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberPremiumHaptics(enabled = display.enableUIHaptics)
    val globalBg = display.globalBackground
    val globalDim = display.globalBackgroundDim
    val globalBlur = display.globalBackgroundBlur

    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val localPath = me.lucid.domchat.utils.ImageUtils.copyImageToAppStorage(
                context = context,
                sourceUri = uri,
                subDir = "wallpapers",
                fileName = "wp_global_${System.currentTimeMillis()}.jpg",
            )
            if (localPath != null) {
                haptics.perform(HapticPattern.Pop)
                onUpdate(display.copy(globalBackground = localPath))
            }
        }
    }

    var localDim by remember(globalDim) { mutableFloatStateOf(globalDim) }
    var localBlur by remember(globalBlur) { mutableFloatStateOf(globalBlur) }
    var localFadeHeight by remember(display.globalBackgroundBlurHeightFraction) {
        mutableFloatStateOf(display.globalBackgroundBlurHeightFraction)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live Wallpaper & Atmosphere Preview Card
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(188.dp)
                .clip(DisplayCardShape)
                .background(Color(0xFF000000)),
        ) {
            PreviewChatBackdropLayer(
                globalBackground = globalBg,
                showBackdrop = true,
                dimAlpha = localDim.coerceIn(0f, 0.95f),
                blurDp = localBlur,
                blurMode = display.backgroundBlurMode,
                fadeHeightFraction = localFadeHeight,
                barGradientDensity = display.barGradientDensity,
            )

            PreviewMiniTopBar(
                tier = display.liquidGlassMode.toSurfaceTier(),
                alpha = display.glassAlpha,
                specular = display.glassSpecularIntensity,
                chromatic = display.chromaticDispersionEnabled,
                tintColorLong = display.glassTintColor,
                title = "Seraphina",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                onClick = null,
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PreviewDomChatMessagePair(
                    bubbleStyle = display.resolvedBubbleStyle,
                    messageStyle = display.chatMessageStyle,
                    alpha = if (display.linkUiAndBubbleStyle) display.glassAlpha else display.chatBubbleAlpha,
                    specular = if (display.linkUiAndBubbleStyle) display.glassSpecularIntensity else display.bubbleSpecularIntensity,
                    tintColorLong = if (display.linkUiAndBubbleStyle) display.glassTintColor else display.chatBubbleTintColor,
                    compact = true,
                )
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, DisplayCardShape),
            )
        }

        SettingsGroup(title = "") {
            SettingGroupItem(
                title = "Global Wallpaper",
                subtitle = if (globalBg.isNullOrBlank()) {
                    "No wallpaper set (pure OLED canvas)"
                } else {
                    "Custom wallpaper active across all chats"
                },
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!globalBg.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    onUpdate(display.copy(globalBackground = null))
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove Wallpaper",
                                    tint = Color(0xFFFF453A),
                                )
                            }
                        }
                        DomChatGlassPillButton(
                            text = if (globalBg.isNullOrBlank()) "Choose" else "Change",
                            onClick = {
                                wallpaperPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                    }
                },
            )

            AnimatedVisibility(
                visible = !globalBg.isNullOrBlank(),
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DisplaySliderItem(
                        label = "Wallpaper Dimming",
                        valueText = "${(localDim * 100).roundToInt()}%",
                        value = localDim,
                        valueRange = 0f..0.95f,
                        onValueChange = { localDim = (it * 100f).roundToInt() / 100f },
                        onFinished = { onUpdate(display.copy(globalBackgroundDim = localDim)) },
                    )

                    DisplaySliderItem(
                        label = "Wallpaper Blur",
                        valueText = "${localBlur.roundToInt()} dp",
                        value = localBlur,
                        valueRange = 0f..100f,
                        isInteger = true,
                        onValueChange = { localBlur = it.roundToInt().toFloat() },
                        onFinished = { onUpdate(display.copy(globalBackgroundBlur = localBlur)) },
                    )

                    Text(
                        text = "Blur Style",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )

                    PureBlackSegmentedBar(
                        options = BackgroundBlurMode.entries,
                        selectedOption = display.backgroundBlurMode,
                        optionLabel = { mode ->
                            when (mode) {
                                BackgroundBlurMode.FULL -> "Full Image"
                                BackgroundBlurMode.BOTTOM_FADE -> "Bottom Fade"
                            }
                        },
                        onSelect = { onUpdate(display.copy(backgroundBlurMode = it)) },
                    )

                    AnimatedVisibility(
                        visible = display.backgroundBlurMode == BackgroundBlurMode.BOTTOM_FADE,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                    ) {
                        DisplaySliderItem(
                            label = "Fade Blur Height",
                            valueText = "${(localFadeHeight * 100).roundToInt()}%",
                            value = localFadeHeight,
                            valueRange = 0.10f..1.0f,
                            onValueChange = { localFadeHeight = (it * 100f).roundToInt() / 100f },
                            onFinished = { onUpdate(display.copy(globalBackgroundBlurHeightFraction = localFadeHeight)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatLayoutMotionSubPage(
    display: DisplaySetting,
    createNewConversationOnStart: Boolean,
    onToggleCreateNewConversationOnStart: (Boolean) -> Unit,
    onToggleNotificationOnCompletion: (Boolean) -> Unit,
    onSelectAnimationSpeed: (AnimationSpeedLevel) -> Unit,
    onToggleChatSwitchAnimation: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsGroup(title = "Chat Layout & Experience") {
            SettingGroupItem(
                title = stringResource(R.string.setting_display_page_create_new_conversation_on_start_title),
                subtitle = stringResource(R.string.setting_display_page_create_new_conversation_on_start_desc),
                trailing = {
                    HapticSwitch(
                        checked = createNewConversationOnStart,
                        onCheckedChange = onToggleCreateNewConversationOnStart,
                    )
                },
            )
            HubRowDivider()
            SettingGroupItem(
                title = stringResource(R.string.setting_display_page_notification_message_generated),
                subtitle = stringResource(R.string.setting_display_page_notification_message_generated_desc),
                trailing = {
                    HapticSwitch(
                        checked = display.enableNotificationOnMessageGeneration,
                        onCheckedChange = onToggleNotificationOnCompletion,
                    )
                },
            )
        }

        SettingsGroup(title = "Motion & Animations") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Animation Speed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                    Text(
                        text = display.animationSpeed.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }

                PureBlackSegmentedBar(
                    options = AnimationSpeedLevel.entries,
                    selectedOption = display.animationSpeed,
                    optionLabel = { it.title },
                    onSelect = onSelectAnimationSpeed,
                )
            }
            HubRowDivider()
            SettingGroupItem(
                title = "Chat Switching Animation",
                subtitle = "Cinematic animated transition when switching between conversations",
                trailing = {
                    HapticSwitch(
                        checked = display.enableChatSwitchAnimation,
                        onCheckedChange = onToggleChatSwitchAnimation,
                    )
                },
            )
        }
    }
}

/**
 * Shared HorizontalPager of live specimen cards with top-edge-faded title footers
 * paired with a spring-animated #000000 segmented tab strip directly underneath.
 */
@Composable
private fun <T> TabbedPreviewDeck(
    options: List<T>,
    selectedOption: T,
    tabLabel: (T) -> String,
    cardTitle: (T) -> String,
    cardSubtitle: (T) -> String,
    onSelect: (T) -> Unit,
    previewContent: @Composable BoxScope.(T) -> Unit,
) {
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = selectedIndex, pageCount = { options.size })
    val scope = rememberCoroutineScope()
    val haptics = rememberPremiumHaptics()
    val currentSelectedOption by rememberUpdatedState(selectedOption)
    val currentOnSelect by rememberUpdatedState(onSelect)
    var pendingProgrammaticPage by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex) {
            pendingProgrammaticPage = selectedIndex
            try {
                pagerState.animateScrollToPage(selectedIndex)
            } finally {
                if (pendingProgrammaticPage == selectedIndex) {
                    pendingProgrammaticPage = null
                }
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val target = pendingProgrammaticPage
                if (target != null && target != page) {
                    return@collect
                }
                pendingProgrammaticPage = null
                val item = options.getOrNull(page) ?: return@collect
                if (item != currentSelectedOption) {
                    currentOnSelect(item)
                }
            }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val option = options[page]
            val isSelected = option == selectedOption
            val cardAlpha by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0.56f,
                animationSpec = tween(200),
                label = "deck_card_alpha",
            )
            val cardScale by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0.97f,
                animationSpec = tween(200),
                label = "deck_card_scale",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .graphicsLayer {
                        alpha = cardAlpha
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    .clip(DisplayCardShape)
                    .background(Color(0xFF000000))
                    .clickable {
                        haptics.perform(HapticPattern.Pop)
                        pendingProgrammaticPage = page
                        scope.launch { pagerState.animateScrollToPage(page) }
                        currentOnSelect(option)
                    },
            ) {
                // Full-bleed preview canvas extending behind the overlapped top-faded footer
                Box(
                    modifier = Modifier.fillMaxSize(),
                    content = { previewContent(option) },
                )

                // Footer overlapped at the bottom with a tall smooth top-edge dissolve
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.22f to Color(0x88000000),
                                    0.48f to Color(0xE6000000),
                                    0.72f to Color(0xFF000000),
                                    1.0f to Color(0xFF000000),
                                )
                            )
                        )
                        .padding(start = 14.dp, end = 14.dp, top = 34.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = cardTitle(option),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = cardSubtitle(option),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.70f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) Color.White else Color(0xFF000000))
                            .border(
                                0.75.dp,
                                if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color(0xFF000000),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                // Crisp border drawn over the rounded card outline
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            brush = if (isSelected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                            shape = DisplayCardShape,
                        ),
                )
            }
        }

        // Tabs positioned directly underneath the preview cards
        PureBlackSegmentedBar(
            options = options,
            selectedOption = selectedOption,
            optionLabel = tabLabel,
            onSelect = { item ->
                val idx = options.indexOf(item).coerceAtLeast(0)
                pendingProgrammaticPage = idx
                scope.launch { pagerState.animateScrollToPage(idx) }
                currentOnSelect(item)
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun MaterialModeDeck(
    activeTier: SurfaceTier,
    isBubbleDeck: Boolean,
    display: DisplaySetting,
    onTierSelected: (SurfaceTier) -> Unit,
) {
    val effAlpha = if (isBubbleDeck && !display.linkUiAndBubbleStyle) display.chatBubbleAlpha else display.glassAlpha
    val effSpec = if (isBubbleDeck && !display.linkUiAndBubbleStyle) display.bubbleSpecularIntensity else display.glassSpecularIntensity
    val effTint = if (isBubbleDeck && !display.linkUiAndBubbleStyle) display.chatBubbleTintColor else display.glassTintColor

    TabbedPreviewDeck(
        options = SurfaceTier.entries,
        selectedOption = activeTier,
        tabLabel = { it.tabLabel },
        cardTitle = { it.title },
        cardSubtitle = { it.desc },
        onSelect = onTierSelected,
    ) { tier ->
        val showBackdrop = tier != SurfaceTier.OLED
        PreviewChatBackdropLayer(
            globalBackground = display.globalBackground,
            showBackdrop = showBackdrop,
            dimAlpha = if (display.globalBackground.isNullOrBlank()) 0f else display.globalBackgroundDim.coerceIn(0f, 0.95f),
            blurDp = display.globalBackgroundBlur,
            blurMode = display.backgroundBlurMode,
            fadeHeightFraction = display.globalBackgroundBlurHeightFraction,
            barGradientDensity = display.barGradientDensity,
        )

        if (!isBubbleDeck) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 58.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                PreviewMiniTopBar(
                    tier = tier,
                    alpha = effAlpha,
                    specular = effSpec,
                    chromatic = display.chromaticDispersionEnabled,
                    tintColorLong = effTint,
                    title = "Seraphina",
                    onClick = null,
                )
                PreviewMiniComposerRow(
                    tier = tier,
                    alpha = effAlpha,
                    specular = effSpec,
                    chromatic = display.chromaticDispersionEnabled,
                    tintColorLong = effTint,
                    onClick = null,
                )
            }
        } else {
            val previewInterface = when (tier) {
                SurfaceTier.LIQUID -> InterfaceStyle.GLASS
                SurfaceTier.FROSTED -> InterfaceStyle.FROSTED
                SurfaceTier.OLED -> InterfaceStyle.OLED
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 56.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            ) {
                PreviewDomChatMessagePair(
                    bubbleStyle = previewInterface,
                    messageStyle = display.chatMessageStyle,
                    alpha = effAlpha,
                    specular = effSpec,
                    tintColorLong = effTint,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun BubbleStyleDeck(
    activeStyle: ChatMessageStyle,
    display: DisplaySetting,
    onStyleSelected: (ChatMessageStyle) -> Unit,
) {
    val bubbleInterface = display.resolvedBubbleStyle
    val effAlpha = if (display.linkUiAndBubbleStyle) display.glassAlpha else display.chatBubbleAlpha
    val effSpec = if (display.linkUiAndBubbleStyle) display.glassSpecularIntensity else display.bubbleSpecularIntensity
    val effTint = if (display.linkUiAndBubbleStyle) display.glassTintColor else display.chatBubbleTintColor

    TabbedPreviewDeck(
        options = ChatMessageStyle.entries,
        selectedOption = activeStyle,
        tabLabel = { style ->
            when (style) {
                ChatMessageStyle.BUBBLES -> "Bubbles"
                ChatMessageStyle.MESSENGER -> "Messenger"
                ChatMessageStyle.TRANSPARENT_BOTTOM_BLUR -> "Immersive"
            }
        },
        cardTitle = { it.displayName },
        cardSubtitle = { it.description },
        onSelect = onStyleSelected,
    ) { style ->
        val showBackdrop = bubbleInterface != InterfaceStyle.OLED || style == ChatMessageStyle.TRANSPARENT_BOTTOM_BLUR
        PreviewChatBackdropLayer(
            globalBackground = display.globalBackground,
            showBackdrop = showBackdrop,
            dimAlpha = if (display.globalBackground.isNullOrBlank()) 0f else display.globalBackgroundDim.coerceIn(0f, 0.95f),
            blurDp = display.globalBackgroundBlur,
            blurMode = display.backgroundBlurMode,
            fadeHeightFraction = display.globalBackgroundBlurHeightFraction,
            barGradientDensity = display.barGradientDensity,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            PreviewDomChatMessagePair(
                bubbleStyle = bubbleInterface,
                messageStyle = style,
                alpha = effAlpha,
                specular = effSpec,
                tintColorLong = effTint,
                compact = false,
            )
        }
    }
}

/**
 * Pure #000000 segmented control with a gliding specular-bordered #000000 pill.
 */
@Composable
private fun <T> PureBlackSegmentedBar(
    options: List<T>,
    selectedOption: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val haptics = rememberPremiumHaptics()
    val safeIndex = options.indexOf(selectedOption).coerceIn(0, options.lastIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(DisplayInnerShape)
            .background(Color(0xFF000000))
            .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, DisplayInnerShape)
            .padding(3.dp),
    ) {
        val tabWidth = maxWidth / options.size
        val thumbOffset by animateDpAsState(
            targetValue = tabWidth * safeIndex,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 240f),
            label = "pure_black_tab_offset",
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .width(tabWidth)
                .fillMaxHeight()
                .clip(DisplayTabThumbShape)
                .background(Color(0xFF000000))
                .border(1.dp, LiquidGlassTokens.SpecularBorderBrush, DisplayTabThumbShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { option ->
                val selected = option == selectedOption
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(DisplayTabThumbShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptics.perform(HapticPattern.Pop)
                            onSelect(option)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = optionLabel(option),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewChatBackdropLayer(
    globalBackground: String?,
    showBackdrop: Boolean,
    dimAlpha: Float,
    blurDp: Float,
    blurMode: BackgroundBlurMode,
    fadeHeightFraction: Float,
    barGradientDensity: Float,
) {
    if (!showBackdrop) return
    Box(modifier = Modifier.fillMaxSize()) {
        if (!globalBackground.isNullOrBlank()) {
            AsyncImage(
                model = globalBackground,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFF0A1020),
                                0.45f to Color(0xFF150E24),
                                0.85f to Color(0xFF0A0812),
                                1.0f to Color(0xFF000000),
                            )
                        )
                    ),
            )
        }

        if (blurMode == BackgroundBlurMode.BOTTOM_FADE && !globalBackground.isNullOrBlank()) {
            val stop = (1f - fadeHeightFraction.coerceIn(0.10f, 1.0f)).coerceIn(0.05f, 0.90f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = (dimAlpha * 0.65f).coerceIn(0f, 0.95f)),
                                stop to Color.Black.copy(alpha = (dimAlpha * 0.72f + blurDp / 260f).coerceIn(0f, 0.95f)),
                                1.0f to Color.Black.copy(alpha = (dimAlpha + 0.24f + blurDp / 180f).coerceIn(0f, 0.95f)),
                            )
                        )
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.95f))),
            )
        }

        val edgeAlpha = (0.55f + barGradientDensity.coerceIn(0f, 1f) * 0.35f).coerceIn(0.35f, 0.92f)
        // Top fade matching ChatTopFadeOverlay
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = edgeAlpha),
                            Color.Black.copy(alpha = edgeAlpha * 0.42f),
                            Color.Transparent,
                        )
                    )
                ),
        )
        // Bottom fade matching ChatBottomFadeOverlay
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(58.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = edgeAlpha * 0.45f),
                            Color.Black.copy(alpha = edgeAlpha),
                        )
                    )
                ),
        )
    }
}

private fun resolvePreviewChromeFill(
    tier: SurfaceTier,
    alpha: Float,
    tintColorLong: Long,
): Color {
    if (tier == SurfaceTier.OLED) return Color(0xFF000000)
    val tintColor = Color(tintColorLong)
    val baseFill = if (tier == SurfaceTier.FROSTED) {
        Color.Black.copy(alpha = maxOf(0.45f, alpha.coerceIn(0f, 1f) * 0.75f))
    } else {
        Color.Black.copy(alpha = maxOf(0.16f, alpha.coerceIn(0f, 1f) * 0.55f))
    }
    return if (tintColorLong != 0L && tintColor.alpha > 0.02f) {
        lerp(baseFill, tintColor.copy(alpha = 1f), (tintColor.alpha * 0.50f).coerceIn(0f, 0.80f))
            .copy(alpha = maxOf(baseFill.alpha, tintColor.alpha * 0.85f))
    } else {
        baseFill
    }
}

private fun resolvePreviewChromeBorder(
    tier: SurfaceTier,
    specular: Float,
    chromatic: Boolean,
): BorderStroke {
    if (tier == SurfaceTier.OLED) {
        return BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
    }
    if (tier == SurfaceTier.LIQUID && chromatic) {
        return BorderStroke(
            0.75.dp,
            Brush.horizontalGradient(
                listOf(
                    Color(0xFF60A5FA).copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.40f),
                    Color(0xFFF472B6).copy(alpha = 0.55f),
                )
            ),
        )
    }
    if (tier == SurfaceTier.LIQUID) {
        val rim = (0.18f + specular.coerceIn(0f, 1f) * 0.28f).coerceIn(0.10f, 0.50f)
        return BorderStroke(
            0.65.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = rim),
                    Color.White.copy(alpha = rim * 0.28f),
                    Color.Transparent,
                )
            ),
        )
    }
    return BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
}

@Composable
private fun PreviewMiniTopBar(
    tier: SurfaceTier,
    alpha: Float,
    specular: Float,
    chromatic: Boolean,
    tintColorLong: Long,
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val pillFill = resolvePreviewChromeFill(tier, alpha, tintColorLong)
    val pillBorder = resolvePreviewChromeBorder(tier, specular, chromatic)
    val buttonSize = 26.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left circular menu pill matching ChatToolbar
        Surface(
            shape = CircleShape,
            color = pillFill,
            border = pillBorder,
            modifier = Modifier.size(buttonSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Centered character title matching ChatToolbar
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Right mini Context Circle + MoreVert pills matching ChatToolbar
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = pillFill,
                border = pillBorder,
                modifier = Modifier.size(buttonSize),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = Color.White.copy(alpha = 0.20f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.40f),
                            startAngle = -90f + (1f - 0.14f) * 360f,
                            sweepAngle = 0.14f * 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        drawArc(
                            color = Color(0xFFFFFFFF),
                            startAngle = -90f,
                            sweepAngle = 0.34f * 360f,
                            useCenter = false,
                            style = stroke,
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = pillFill,
                border = pillBorder,
                modifier = Modifier.size(buttonSize),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewMiniComposerRow(
    tier: SurfaceTier,
    alpha: Float,
    specular: Float,
    chromatic: Boolean,
    tintColorLong: Long,
    onClick: (() -> Unit)?,
) {
    val pillFill = resolvePreviewChromeFill(tier, alpha, tintColorLong)
    val capsuleBorder = resolvePreviewChromeBorder(tier, specular, chromatic)
    val plusBorder = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
    val capsuleShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Plus pill matching DomChatComposerAddButton (subtle border)
        Surface(
            shape = CircleShape,
            color = pillFill,
            border = plusBorder,
            modifier = Modifier.size(28.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // Composer input capsule + embedded circular send button
        Surface(
            shape = capsuleShape,
            color = pillFill,
            border = capsuleBorder,
            modifier = Modifier
                .weight(1f)
                .height(28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Message Seraphina...",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.56f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = Color(0xFF000000),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewDomChatMessagePair(
    bubbleStyle: InterfaceStyle,
    messageStyle: ChatMessageStyle,
    alpha: Float,
    specular: Float,
    tintColorLong: Long,
    compact: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
    ) {
        when (messageStyle) {
            ChatMessageStyle.BUBBLES -> {
                // Assistant character header row (matches AssistantMessageItem in BUBBLES mode)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(start = 2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFA5B4FC), Color(0xFFF472B6))
                                )
                            )
                            .border(0.5.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                    )
                    Text(
                        text = "Seraphina",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                PreviewRealBubble(
                    narration = "*She glances toward the rain-streaked glass.*",
                    dialogue = " \"The glass shifts with the scene.\"",
                    isUser = false,
                    bubbleStyle = bubbleStyle,
                    messageStyle = messageStyle,
                    alpha = alpha,
                    specular = specular,
                    tintColorLong = tintColorLong,
                    modifier = Modifier.align(Alignment.Start),
                )
                PreviewRealBubble(
                    narration = null,
                    dialogue = "Show me how each surface feels.",
                    isUser = true,
                    bubbleStyle = bubbleStyle,
                    messageStyle = messageStyle,
                    alpha = alpha,
                    specular = specular,
                    tintColorLong = tintColorLong,
                    modifier = Modifier.align(Alignment.End),
                )
            }

            ChatMessageStyle.MESSENGER -> {
                Row(
                    modifier = Modifier.align(Alignment.Start),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFA5B4FC), Color(0xFFF472B6))
                                )
                            )
                            .border(0.5.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                    )
                    PreviewRealBubble(
                        narration = null,
                        dialogue = "Compact bubbles with messenger tails.",
                        isUser = false,
                        bubbleStyle = bubbleStyle,
                        messageStyle = messageStyle,
                        alpha = alpha,
                        specular = specular,
                        tintColorLong = tintColorLong,
                    )
                }
                PreviewRealBubble(
                    narration = null,
                    dialogue = "Crisp blue replies on the right.",
                    isUser = true,
                    bubbleStyle = bubbleStyle,
                    messageStyle = messageStyle,
                    alpha = alpha,
                    specular = specular,
                    tintColorLong = tintColorLong,
                    modifier = Modifier.align(Alignment.End),
                )
            }

            ChatMessageStyle.TRANSPARENT_BOTTOM_BLUR -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontStyle = FontStyle.Italic,
                                )
                            ) {
                                append("*Rain taps softly outside.* ")
                            }
                            withStyle(SpanStyle(color = Color.White)) {
                                append("\"No bubble boxes, pure dialogue over soft fade.\"")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Replies blend cleanly into the canvas.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.align(Alignment.End),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewRealBubble(
    narration: String?,
    dialogue: String,
    isUser: Boolean,
    bubbleStyle: InterfaceStyle,
    messageStyle: ChatMessageStyle,
    alpha: Float,
    specular: Float,
    tintColorLong: Long,
    modifier: Modifier = Modifier,
) {
    val isMessenger = messageStyle == ChatMessageStyle.MESSENGER
    val bubbleShape = when {
        isMessenger -> RoundedCornerShape(
            topStart = 13.dp,
            topEnd = 13.dp,
            bottomStart = if (isUser) 13.dp else 4.dp,
            bottomEnd = if (isUser) 4.dp else 13.dp,
        )
        else -> RoundedCornerShape(16.dp)
    }

    val tintColor = Color(tintColorLong)
    val bgColor = when {
        isMessenger && isUser -> Color(0xFF0A84FF).copy(alpha = 0.92f)
        bubbleStyle == InterfaceStyle.OLED -> Color(0xFF000000)
        bubbleStyle == InterfaceStyle.FROSTED -> {
            val base = Color(0xFF000000).copy(alpha = maxOf(0.46f, alpha.coerceIn(0f, 1f) * 0.78f))
            if (tintColorLong != 0L && tintColor.alpha > 0.02f) {
                lerp(base, tintColor.copy(alpha = 1f), (tintColor.alpha * 0.55f).coerceIn(0f, 0.80f))
                    .copy(alpha = maxOf(base.alpha, tintColor.alpha * 0.85f))
            } else {
                base
            }
        }
        else -> {
            val base = Color(0xFF000000).copy(alpha = maxOf(0.18f, alpha.coerceIn(0f, 1f)))
            if (tintColorLong != 0L && tintColor.alpha > 0.02f) {
                lerp(base, tintColor.copy(alpha = 1f), (tintColor.alpha * 0.55f).coerceIn(0f, 0.80f))
                    .copy(alpha = maxOf(base.alpha, tintColor.alpha * 0.85f))
            } else {
                base
            }
        }
    }

    val borderStroke = when {
        isMessenger && isUser -> null
        bubbleStyle == InterfaceStyle.OLED -> BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
        bubbleStyle == InterfaceStyle.GLASS && specular > 0f -> BorderStroke(
            0.55.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = (0.18f + specular.coerceIn(0f, 1f) * 0.28f).coerceIn(0f, 0.50f)),
                    Color.White.copy(alpha = 0.06f),
                    Color.Transparent,
                )
            ),
        )
        else -> BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle)
    }

    Surface(
        shape = bubbleShape,
        color = bgColor,
        border = borderStroke,
        modifier = modifier.widthIn(max = 264.dp),
    ) {
        Text(
            text = buildAnnotatedString {
                if (!narration.isNullOrBlank()) {
                    withStyle(
                        SpanStyle(
                            color = Color.White.copy(alpha = 0.68f),
                            fontStyle = FontStyle.Italic,
                        )
                    ) {
                        append(narration)
                    }
                }
                withStyle(SpanStyle(color = Color.White)) {
                    append(dialogue)
                }
            },
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
            ),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PureOledInfoCard(
    title: String,
    body: String,
) {
    SettingsGroup(title = "") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.70f),
            )
        }
    }
}

@Composable
private fun DisplaySliderItem(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    isInteger: Boolean = false,
    onValueChange: (Float) -> Unit,
    onFinished: () -> Unit,
) {
    val haptics = rememberPremiumHaptics()
    DomChatSlider(
        value = value,
        onValueChange = { next ->
            val prevKey = if (isInteger) value.roundToInt() else (value * 100f).roundToInt()
            val nextKey = if (isInteger) next.roundToInt() else (next * 100f).roundToInt()
            if (nextKey != prevKey) {
                haptics.perform(HapticPattern.Tick)
            }
            onValueChange(next)
        },
        onValueChangeFinished = onFinished,
        valueRange = valueRange,
        steps = 0,
        label = label,
        valueText = valueText,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

@Composable
private fun TintColorTriggerRow(
    title: String,
    subtitle: String,
    colorLong: Long,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
        Row(
            modifier = Modifier
                .wrapContentWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF000000))
                .border(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle, RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(colorLong))
                    .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(5.dp)),
            )
            Text(
                text = "Pick color",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.90f),
            )
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}

private fun LiquidGlassMode.toSurfaceTier(): SurfaceTier = when (this) {
    LiquidGlassMode.OLED -> SurfaceTier.OLED
    LiquidGlassMode.SOFT_FROSTED -> SurfaceTier.FROSTED
    LiquidGlassMode.BALANCED_BLEND,
    LiquidGlassMode.FULL_WATER_LENS -> SurfaceTier.LIQUID
}

private fun InterfaceStyle.toSurfaceTier(): SurfaceTier = when (this) {
    InterfaceStyle.OLED -> SurfaceTier.OLED
    InterfaceStyle.FROSTED -> SurfaceTier.FROSTED
    InterfaceStyle.GLASS -> SurfaceTier.LIQUID
}

private fun summarizeSurface(display: DisplaySetting): String = when (display.liquidGlassMode) {
    LiquidGlassMode.OLED -> "Pure OLED · #000000"
    LiquidGlassMode.SOFT_FROSTED -> "Frosted Glass · ${(display.glassAlpha * 100).roundToInt()}% · ${display.glassBlur.roundToInt()} dp"
    LiquidGlassMode.BALANCED_BLEND,
    LiquidGlassMode.FULL_WATER_LENS -> "Liquid Glass · ${(display.glassAlpha * 100).roundToInt()}% · ${display.glassBlur.roundToInt()} dp"
}

private fun summarizeBubbles(display: DisplaySetting): String {
    val styleLabel = when (display.chatMessageStyle) {
        ChatMessageStyle.BUBBLES -> "Liquid Bubbles"
        ChatMessageStyle.MESSENGER -> "Messenger"
        ChatMessageStyle.TRANSPARENT_BOTTOM_BLUR -> "Immersive"
    }
    val tierLabel = when (display.resolvedBubbleStyle) {
        InterfaceStyle.GLASS -> "Liquid Glass"
        InterfaceStyle.FROSTED -> "Frosted Glass"
        InterfaceStyle.OLED -> "Pure OLED"
    }
    return if (display.linkUiAndBubbleStyle) {
        "$styleLabel · Linked ($tierLabel)"
    } else {
        "$styleLabel · $tierLabel"
    }
}

private fun summarizeWallpaper(display: DisplaySetting): String {
    if (display.globalBackground.isNullOrBlank()) return "Pure OLED canvas"
    return "${(display.globalBackgroundDim * 100).roundToInt()}% dim · ${display.globalBackgroundBlur.roundToInt()} dp blur"
}

private fun summarizeMotion(display: DisplaySetting, createNewChat: Boolean): String {
    val startLabel = if (createNewChat) "New chat on start" else "Resume last chat"
    return "${display.animationSpeed.title} motion · $startLabel"
}
