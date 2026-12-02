@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package me.lucid.domchat.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import me.lucid.domchat.R
import me.lucid.domchat.data.datastore.FontConfig
import me.lucid.domchat.data.datastore.FontSettings
import me.lucid.domchat.data.datastore.FontSource
import me.lucid.domchat.data.datastore.normalize

/**
 * Material 3 Expressive Typography using Google Sans Flex variable font.
 * 
 * Google Sans Flex axes:
 * - wght (weight): 100-1000, standard weight control
 * - wdth (width): 75-125, condensed to expanded
 * - ROND (roundness): 0-100, sharp to rounded letterforms
 * - GRAD (grade): -50 to 150, adjusts visual weight without changing size
 * - slnt (slant): -10 to 0, italic angle
 * - opsz (optical size): auto-adjusts based on font size
 * 
 * M3 Expressive uses:
 * - High roundness (ROND=100) for friendly, approachable feel
 * - Wider width for display text hierarchy
 * - Varied weights for emphasis
 */

// Create font with specific variation settings for M3 Expressive mode
@Composable
fun rememberGoogleSansFlexExpressive(
    weight: FontWeight = FontWeight.Normal,
    width: Float = 100f,  // 75-125, 100 = normal
    roundness: Float = 100f, // 0-100, 100 = fully rounded (M3E style)
    grade: Float = 0f,    // -50 to 150
): FontFamily {
    return remember(weight, width, roundness, grade) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            FontFamily(
                Font(
                    R.font.google_sans_flex,
                    weight = weight,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight.weight),
                        FontVariation.width(width),
                        FontVariation.Setting("ROND", roundness),
                        FontVariation.Setting("GRAD", grade)
                    )
                )
            )
        } else {
            // Fallback for older Android versions
            FontFamily(Font(R.font.google_sans_flex, weight = weight))
        }
    }
}

// Create font for Normal mode (no roundness, standard settings)
@Composable
fun rememberGoogleSansFlexNormal(
    weight: FontWeight = FontWeight.Normal,
    width: Float = 100f,
    grade: Float = 0f,
): FontFamily {
    return remember(weight, width, grade) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            FontFamily(
                Font(
                    R.font.google_sans_flex,
                    weight = weight,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight.weight),
                        FontVariation.width(width),
                        FontVariation.Setting("ROND", 0f), // No roundness
                        FontVariation.Setting("GRAD", grade)
                    )
                )
            )
        } else {
            FontFamily(Font(R.font.google_sans_flex, weight = weight))
        }
    }
}

// Static font families for non-composable contexts
private fun createGoogleSansFlex(roundness: Float, wideForExpressive: Boolean = false): FontFamily {
    // Use wider width (110) for expressive display/headline text
    val displayWidth = if (wideForExpressive) 110f else 100f
    val normalWidth = 100f
    
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            // Light
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.Light,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(300),
                    FontVariation.width(normalWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            ),
            // Normal
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.Normal,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(400),
                    FontVariation.width(normalWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            ),
            // Medium
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.Medium,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(500),
                    FontVariation.width(normalWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            ),
            // SemiBold - used for headlines, slightly wider when expressive
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.SemiBold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(600),
                    FontVariation.width(displayWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            ),
            // Bold - used for display titles, wider when expressive
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.Bold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(700),
                    FontVariation.width(displayWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            ),
            // ExtraBold - even wider for maximum impact
            Font(
                R.font.google_sans_flex,
                weight = FontWeight.ExtraBold,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(800),
                    FontVariation.width(displayWidth),
                    FontVariation.Setting("ROND", roundness)
                )
            )
        )
    } else {
        // Fallback for older Android
        FontFamily(
            Font(R.font.google_sans_flex, FontWeight.Light),
            Font(R.font.google_sans_flex, FontWeight.Normal),
            Font(R.font.google_sans_flex, FontWeight.Medium),
            Font(R.font.google_sans_flex, FontWeight.SemiBold),
            Font(R.font.google_sans_flex, FontWeight.Bold),
            Font(R.font.google_sans_flex, FontWeight.ExtraBold)
        )
    }
}

// M3 Expressive font family - legacy Google Sans Flex rounded
val GoogleSansFlexExpressive = createGoogleSansFlex(roundness = 100f, wideForExpressive = true)

// Normal Google Sans font family - clean standard, no roundness
val GoogleSansFlexNormal = createGoogleSansFlex(roundness = 0f, wideForExpressive = false)

private fun createVariableWeightFamily(
    resourceId: Int,
    minWeight: Int = 300,
    extraSettings: List<FontVariation.Setting> = emptyList(),
): FontFamily {
    val weights = listOf(
        FontWeight.Light to 300.coerceAtLeast(minWeight),
        FontWeight.Normal to 400.coerceAtLeast(minWeight),
        FontWeight.Medium to 500.coerceAtLeast(minWeight),
        FontWeight.SemiBold to 600.coerceAtLeast(minWeight),
        FontWeight.Bold to 700.coerceAtLeast(minWeight),
        FontWeight.ExtraBold to 800.coerceAtLeast(minWeight),
    )
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        FontFamily(
            weights.map { (fw, w) ->
                val settings = (listOf(FontVariation.weight(w)) + extraSettings).toTypedArray()
                Font(
                    resourceId,
                    weight = fw,
                    variationSettings = FontVariation.Settings(*settings),
                )
            }
        )
    } else {
        FontFamily(weights.map { (fw, _) -> Font(resourceId, fw) })
    }
}

private fun createSingleFileFamily(resourceId: Int): FontFamily = FontFamily(
    Font(resourceId, FontWeight.Light),
    Font(resourceId, FontWeight.Normal),
    Font(resourceId, FontWeight.Medium),
    Font(resourceId, FontWeight.SemiBold),
    Font(resourceId, FontWeight.Bold),
    Font(resourceId, FontWeight.ExtraBold),
)

// 6 Built-in App Fonts (3 Sans + 3 Serif)
val SfProFontFamily: FontFamily = createVariableWeightFamily(R.font.sf_pro, minWeight = 300)
val GeistFontFamily: FontFamily = createVariableWeightFamily(R.font.geist, minWeight = 300)
val GoogleSansFontFamily: FontFamily = GoogleSansFlexNormal
val NewYorkFontFamily: FontFamily = createVariableWeightFamily(
    resourceId = R.font.new_york,
    minWeight = 400,
    extraSettings = listOf(FontVariation.Setting("opsz", 20f)),
)
val GeistSerifFontFamily: FontFamily = createSingleFileFamily(R.font.geist_serif)
val InstrumentSerifFontFamily: FontFamily = createSingleFileFamily(R.font.instrument_serif)

// 3 Built-in Code / Mono Fonts
val SfMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.sf_mono_regular, FontWeight.Light),
    Font(R.font.sf_mono_regular, FontWeight.Normal),
    Font(R.font.sf_mono_medium, FontWeight.Medium),
    Font(R.font.sf_mono_semibold, FontWeight.SemiBold),
    Font(R.font.sf_mono_bold, FontWeight.Bold),
    Font(R.font.sf_mono_bold, FontWeight.ExtraBold),
)
val GeistMonoFontFamily: FontFamily = createVariableWeightFamily(R.font.geist_mono, minWeight = 300)
val GoogleSansCodeFontFamily: FontFamily = createVariableWeightFamily(R.font.google_sans_code, minWeight = 300)

/**
 * Instant cached FontFamily lookup for any built-in FontSource.
 */
fun builtinFontFamilyFor(source: FontSource): FontFamily = when (source) {
    FontSource.System, FontSource.GeistSerif -> GeistSerifFontFamily
    FontSource.SfPro -> SfProFontFamily
    FontSource.Geist -> GeistFontFamily
    FontSource.GoogleSans -> GoogleSansFontFamily
    FontSource.NewYork -> NewYorkFontFamily
    FontSource.InstrumentSerif -> InstrumentSerifFontFamily
    FontSource.SystemCode, FontSource.GeistMono -> GeistMonoFontFamily
    FontSource.SfMono -> SfMonoFontFamily
    FontSource.GoogleSansCode -> GoogleSansCodeFontFamily
    FontSource.Custom -> GeistSerifFontFamily
}

fun createTypography(fontFamily: FontFamily): Typography = buildDomChatTypography(fontFamily)

// Default Typography uses Geist Serif (Heart)
val Typography = createTypography(GeistSerifFontFamily)

// Normal Typography uses Geist Serif (Heart)
val TypographyNormal = createTypography(GeistSerifFontFamily)

/**
 * Create a FontFamily from FontConfig with proper variation settings.
 */
@Composable
fun rememberFontFamilyFromConfig(config: FontConfig): FontFamily {
    return remember(
        config.fontSource,
        config.customFontPath,
        config.weight,
        config.width,
        config.roundness,
        config.grade,
        config.customAxes
    ) {
        when (config.fontSource) {
            FontSource.System, FontSource.GeistSerif -> GeistSerifFontFamily
            FontSource.SfPro -> SfProFontFamily
            FontSource.Geist -> GeistFontFamily
            FontSource.GoogleSans -> GoogleSansFontFamily
            FontSource.NewYork -> NewYorkFontFamily
            FontSource.InstrumentSerif -> InstrumentSerifFontFamily
            FontSource.SystemCode, FontSource.GeistMono -> GeistMonoFontFamily
            FontSource.SfMono -> SfMonoFontFamily
            FontSource.GoogleSansCode -> GoogleSansCodeFontFamily
            FontSource.Custom -> {
                // Custom font from file
                config.customFontPath?.let { path ->
                    try {
                        val fontFile = java.io.File(path)
                        if (fontFile.exists()) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config.customAxes.isNotEmpty()) {
                                val settings = mutableListOf<FontVariation.Setting>()
                                config.customAxes.forEach { axis ->
                                    settings.add(FontVariation.Setting(axis.tag, axis.currentValue))
                                }
                                FontFamily(
                                    Font(fontFile, weight = FontWeight.Light, variationSettings = FontVariation.Settings(*settings.toTypedArray())),
                                    Font(fontFile, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(*settings.toTypedArray())),
                                    Font(fontFile, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(*settings.toTypedArray())),
                                    Font(fontFile, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(*settings.toTypedArray())),
                                    Font(fontFile, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(*settings.toTypedArray()))
                                )
                            } else {
                                FontFamily(
                                    Font(fontFile, weight = FontWeight.Light),
                                    Font(fontFile, weight = FontWeight.Normal),
                                    Font(fontFile, weight = FontWeight.Medium),
                                    Font(fontFile, weight = FontWeight.SemiBold),
                                    Font(fontFile, weight = FontWeight.Bold)
                                )
                            }
                        } else {
                            GeistSerifFontFamily
                        }
                    } catch (e: Exception) {
                        GeistSerifFontFamily
                    }
                } ?: GeistSerifFontFamily
            }
        }
    }
}

fun appFontConfigFromSettings(fontSettings: FontSettings): FontConfig {
    return fontSettings.normalize().headerFont
}

@Composable
fun rememberAppFontFamily(fontSettings: FontSettings): FontFamily {
    val normalizedFontSettings = fontSettings.normalize()
    return if (normalizedFontSettings.usePhoneSystemFont) {
        FontFamily.Default
    } else {
        rememberFontFamilyFromConfig(normalizedFontSettings.headerFont)
    }
}

@Composable
fun rememberCodeFontFamily(fontSettings: FontSettings): FontFamily {
    val normalizedFontSettings = fontSettings.normalize()
    return if (normalizedFontSettings.usePhoneSystemFont) {
        FontFamily.Monospace
    } else {
        rememberFontFamilyFromConfig(normalizedFontSettings.codeFont)
    }
}

/**
 * Create a dynamic font family with variable font settings.
 * Creates multiple weight variants for proper font styling.
 */
private fun createDynamicFontFamily(
    resourceId: Int,
    weight: Float,
    width: Float,
    roundness: Float,
    grade: Float
): FontFamily {
    return FontFamily(
        Font(
            resourceId,
            weight = FontWeight.Light,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(300),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        ),
        Font(
            resourceId,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(400),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        ),
        Font(
            resourceId,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(500),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        ),
        Font(
            resourceId,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        ),
        Font(
            resourceId,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(700),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        ),
        Font(
            resourceId,
            weight = FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(800),
                FontVariation.width(width),
                FontVariation.Setting("ROND", roundness),
                FontVariation.Setting("GRAD", grade)
            )
        )
    )
}

/**
 * Create Typography from FontSettings.
 * All non-code styles share the same app font configuration.
 */
@Composable
fun rememberTypographyFromFontSettings(fontSettings: FontSettings): Typography {
    val normalizedFontSettings = fontSettings.normalize()
    val appFontConfig = appFontConfigFromSettings(normalizedFontSettings)
    val appFontFamily = rememberAppFontFamily(normalizedFontSettings)

    return remember(appFontConfig, appFontFamily, normalizedFontSettings) {
        Typography(
            // Display styles - use shared app font
            displayLarge = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (57 * appFontConfig.fontSize).sp,
                lineHeight = (64 * appFontConfig.lineHeight).sp,
                letterSpacing = (-0.25 + appFontConfig.letterSpacing).sp
            ),
            displayMedium = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (45 * appFontConfig.fontSize).sp,
                lineHeight = (52 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            displaySmall = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (36 * appFontConfig.fontSize).sp,
                lineHeight = (44 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            
            // Headline styles - use shared app font
            headlineLarge = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (32 * appFontConfig.fontSize).sp,
                lineHeight = (40 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            headlineMedium = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (28 * appFontConfig.fontSize).sp,
                lineHeight = (36 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            headlineSmall = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (24 * appFontConfig.fontSize).sp,
                lineHeight = (32 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            
            // Title styles - use shared app font
            titleLarge = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (22 * appFontConfig.fontSize).sp,
                lineHeight = (28 * appFontConfig.lineHeight).sp,
                letterSpacing = (0 + appFontConfig.letterSpacing).sp
            ),
            titleMedium = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (16 * appFontConfig.fontSize).sp,
                lineHeight = (24 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.15 + appFontConfig.letterSpacing).sp
            ),
            titleSmall = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (14 * appFontConfig.fontSize).sp,
                lineHeight = (20 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.1 + appFontConfig.letterSpacing).sp
            ),
            
            // Body styles - use shared app font with crisp Normal weight
            bodyLarge = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (16 * appFontConfig.fontSize).sp,
                lineHeight = (24 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.25 + appFontConfig.letterSpacing).sp
            ),
            bodyMedium = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (14 * appFontConfig.fontSize).sp,
                lineHeight = (20 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.15 + appFontConfig.letterSpacing).sp
            ),
            bodySmall = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (12 * appFontConfig.fontSize).sp,
                lineHeight = (16 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.25 + appFontConfig.letterSpacing).sp
            ),
            
            // Label styles - use shared app font
            labelLarge = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (14 * appFontConfig.fontSize).sp,
                lineHeight = (20 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.1 + appFontConfig.letterSpacing).sp
            ),
            labelMedium = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (12 * appFontConfig.fontSize).sp,
                lineHeight = (16 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.5 + appFontConfig.letterSpacing).sp
            ),
            labelSmall = TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (11 * appFontConfig.fontSize).sp,
                lineHeight = (16 * appFontConfig.lineHeight).sp,
                letterSpacing = (0.5 + appFontConfig.letterSpacing).sp
            )
        )
    }
}
