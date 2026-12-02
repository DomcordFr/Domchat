package me.lucid.domchat.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import kotlinx.serialization.Serializable

import me.lucid.domchat.ui.hooks.rememberColorMode
import me.lucid.domchat.ui.hooks.rememberUserSettingsState

private val ExtendLightColors = lightExtendColors()
private val ExtendDarkColors = darkExtendColors()
val LocalExtendColors = compositionLocalOf { ExtendLightColors }

val LocalDarkMode = compositionLocalOf { false }
val LocalCodeFontFamily = compositionLocalOf<FontFamily> { GeistMonoFontFamily }

@Serializable
enum class ColorMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun DomchatTheme(
    content: @Composable () -> Unit
) {
    val settingsStore: me.lucid.domchat.data.datastore.SettingsStore = org.koin.compose.koinInject()
    val initialThemeSlice = remember(settingsStore) {
        val s = settingsStore.settingsFlow.value
        s.dynamicColor to s.themeId
    }
    val themeSliceFlow = remember(settingsStore) {
        settingsStore.settingsFlow
            .map { it.dynamicColor to it.themeId }
            .distinctUntilChanged()
    }
    val themeSlice by themeSliceFlow.collectAsState(initial = initialThemeSlice)
    val (dynamicColor, themeId) = themeSlice

    val colorMode by rememberColorMode()
    val darkTheme = when (colorMode) {
        ColorMode.SYSTEM -> isSystemInDarkTheme()
        ColorMode.LIGHT -> false
        ColorMode.DARK -> true
    }


    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> findPresetTheme(themeId).getColorScheme(dark = true)
        else -> findPresetTheme(themeId).getColorScheme(dark = false)
    }
    val colorSchemeConverted = remember(darkTheme, colorScheme) {
        colorScheme.withDomChatAmoledSurface(darkTheme)
    }
    val extendColors = if (darkTheme) ExtendDarkColors else ExtendLightColors
    val statusBarColor = colorSchemeConverted.background

    // 更新状态栏图标颜色
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = statusBarColor.luminance() > 0.5f
                isAppearanceLightNavigationBars = !darkTheme
            }
            view.layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.statusBarColor = statusBarColor.toArgb()
        }
    }

    // Create typography and code font from font settings
    val fontSettings = me.lucid.domchat.ui.hooks.rememberFontSettings()
    val typography = rememberTypographyFromFontSettings(fontSettings)
    val codeFontFamily = rememberCodeFontFamily(fontSettings)

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalDarkMode provides darkTheme,
        LocalExtendColors provides extendColors,
        LocalCodeFontFamily provides codeFontFamily,
    ) {
        MaterialTheme(
            colorScheme = colorSchemeConverted,
            typography = typography,
            shapes = Shapes,
            content = content
        )
    }
}

val MaterialTheme.extendColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendColors.current

