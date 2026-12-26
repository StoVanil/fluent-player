package io.github.zennmn.fluentplayer.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.microsoft.fluentui.theme.FluentTheme as MsFluentTheme
import com.microsoft.fluentui.theme.ThemeMode as MsThemeMode
import com.microsoft.fluentui.theme.token.AliasTokens as MsAliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens
import com.microsoft.fluentui.theme.token.FluentColor
import com.microsoft.fluentui.theme.token.TokenSet

@Immutable
data class FluentAccentPreset(
    val name: String,
    val light: Color,
    val dark: Color,
)

val FluentAccentPresets = listOf(
    FluentAccentPreset("Windows 蓝", Color(0xFF0067C0), Color(0xFF60CDFF)),
    FluentAccentPreset("青碧", Color(0xFF038387), Color(0xFF4CC2FF)),
    FluentAccentPreset("鸢尾紫", Color(0xFF5C2E91), Color(0xFFB4A0FF)),
    FluentAccentPreset("琥珀橙", Color(0xFFCA5010), Color(0xFFFFB900)),
    FluentAccentPreset("翡翠绿", Color(0xFF107C10), Color(0xFF6CCB5F)),
)

/**
 * Bridges dynamic adaptive artwork/preset accent colors directly into Microsoft's official
 * `com.microsoft.fluentui.theme.token.AliasTokens`.
 */
private class AdaptiveFluentAliasTokens(
    private val lightAccent: Color,
    private val darkAccent: Color,
) : MsAliasTokens() {
    override val brandColor: TokenSet<FluentAliasTokens.BrandColorTokens, Color> = TokenSet { token ->
        when (token) {
            FluentAliasTokens.BrandColorTokens.Color10 -> lerp(Color.Black, lightAccent, 0.25f)
            FluentAliasTokens.BrandColorTokens.Color20 -> lerp(Color.Black, lightAccent, 0.36f)
            FluentAliasTokens.BrandColorTokens.Color30 -> lerp(Color.Black, lightAccent, 0.48f)
            FluentAliasTokens.BrandColorTokens.Color40 -> lerp(Color.Black, lightAccent, 0.60f)
            FluentAliasTokens.BrandColorTokens.Color50 -> lerp(Color.Black, lightAccent, 0.72f)
            FluentAliasTokens.BrandColorTokens.Color60 -> lerp(Color.Black, lightAccent, 0.84f)
            FluentAliasTokens.BrandColorTokens.Color70 -> lerp(Color.Black, lightAccent, 0.92f)
            FluentAliasTokens.BrandColorTokens.Color80 -> lightAccent
            FluentAliasTokens.BrandColorTokens.Color90 -> lerp(lightAccent, darkAccent, 0.35f)
            FluentAliasTokens.BrandColorTokens.Color100 -> lerp(lightAccent, darkAccent, 0.68f)
            FluentAliasTokens.BrandColorTokens.Color110 -> darkAccent
            FluentAliasTokens.BrandColorTokens.Color120 -> lerp(darkAccent, Color.White, 0.20f)
            FluentAliasTokens.BrandColorTokens.Color130 -> lerp(darkAccent, Color.White, 0.38f)
            FluentAliasTokens.BrandColorTokens.Color140 -> lerp(darkAccent, Color.White, 0.56f)
            FluentAliasTokens.BrandColorTokens.Color150 -> lerp(darkAccent, Color.White, 0.74f)
            FluentAliasTokens.BrandColorTokens.Color160 -> lerp(darkAccent, Color.White, 0.88f)
        }
    }

    override val brandBackgroundColor: TokenSet<FluentAliasTokens.BrandBackgroundColorTokens, FluentColor> =
        TokenSet { token ->
            when (token) {
                FluentAliasTokens.BrandBackgroundColorTokens.BrandBackground1 ->
                    FluentColor(light = lightAccent, dark = darkAccent)
                FluentAliasTokens.BrandBackgroundColorTokens.BrandBackground1Pressed ->
                    FluentColor(
                        light = lerp(lightAccent, Color.Black, 0.16f),
                        dark = lerp(darkAccent, Color.Black, 0.16f),
                    )
                FluentAliasTokens.BrandBackgroundColorTokens.BrandBackground1Selected ->
                    FluentColor(
                        light = lerp(lightAccent, Color.Black, 0.12f),
                        dark = lerp(darkAccent, Color.Black, 0.12f),
                    )
                FluentAliasTokens.BrandBackgroundColorTokens.BrandBackgroundTint ->
                    FluentColor(
                        light = lightAccent.copy(alpha = 0.14f),
                        dark = darkAccent.copy(alpha = 0.22f),
                    )
                else -> super.brandBackgroundColor[token]
            }
        }

    override val brandForegroundColor: TokenSet<FluentAliasTokens.BrandForegroundColorTokens, FluentColor> =
        TokenSet { token ->
            when (token) {
                FluentAliasTokens.BrandForegroundColorTokens.BrandForeground1,
                FluentAliasTokens.BrandForegroundColorTokens.BrandForeground1Pressed,
                FluentAliasTokens.BrandForegroundColorTokens.BrandForeground1Selected,
                FluentAliasTokens.BrandForegroundColorTokens.BrandForegroundTint,
                -> FluentColor(light = lightAccent, dark = darkAccent)
                else -> super.brandForegroundColor[token]
            }
        }
}

@Immutable
data class FluentColors(
    val isDark: Boolean,
    val micaBase: Color,
    val micaTint: Color,
    val layerFill: Color,
    val cardFill: Color,
    val cardSecondary: Color,
    val acrylicSurface: Color,
    val controlFill: Color,
    val controlFillHover: Color,
    val cardStroke: Color,
    val elevationTopHighlight: Color,
    val controlStroke: Color,
    val controlStrokeBottom: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentLight: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val danger: Color,
    val scrim: Color,
    val infoBarWarningBg: Color,
    val infoBarWarningBorder: Color,
    val infoBarWarningIcon: Color,
    val flyoutSurface: Color,
    val flyoutBorder: Color,
)

@Immutable
data class FluentTypography(
    val display: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    val titleLarge: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 25.sp,
    ),
    val subtitle: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    val bodyStrong: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    val caption: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    val badge: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Immutable
data class FluentShapes(
    val controlRadius: androidx.compose.ui.unit.Dp = 4.dp,
    val cardRadius: androidx.compose.ui.unit.Dp = 8.dp,
    val overlayRadius: androidx.compose.ui.unit.Dp = 12.dp,
)

private fun buildFluentColors(
    isDark: Boolean,
    lightAccent: Color,
    darkAccent: Color,
    micaTintEnabled: Boolean,
): FluentColors {
    val accent = if (isDark) darkAccent else lightAccent
    val onAccent = if (accent.luminance() > 0.46f) Color(0xFF101214) else Color(0xFFFFFFFF)
    val accentLight = if (isDark) lerp(accent, Color.White, 0.24f) else lerp(accent, Color.White, 0.14f)

    return if (isDark) {
        val base = Color(0xFF202020)
        val tint = if (micaTintEnabled) lerp(base, accent, 0.10f) else base
        FluentColors(
            isDark = true,
            micaBase = base,
            micaTint = tint,
            layerFill = Color(0xFF272727),
            cardFill = Color(0xFF2B2B2B),
            cardSecondary = Color(0xFF323232),
            acrylicSurface = Color(0xE0252525),
            controlFill = Color(0x14FFFFFF),
            controlFillHover = Color(0x1EFFFFFF),
            cardStroke = Color(0x14FFFFFF),
            elevationTopHighlight = Color(0x1FFFFFFF),
            controlStroke = Color(0x1CFFFFFF),
            controlStrokeBottom = Color(0x2E000000),
            divider = Color(0x16FFFFFF),
            textPrimary = Color(0xFFF5F5F5),
            textSecondary = Color(0xFFC8C8C8),
            textTertiary = Color(0xFF929292),
            accent = accent,
            accentLight = accentLight,
            accentContainer = accent.copy(alpha = 0.20f),
            onAccent = onAccent,
            danger = Color(0xFFFF99A4),
            scrim = Color(0x99000000),
            infoBarWarningBg = Color(0xFF433519),
            infoBarWarningBorder = Color(0x24FFFFFF),
            infoBarWarningIcon = Color(0xFFFCE100),
            flyoutSurface = Color(0xFF2C2C2C),
            flyoutBorder = Color(0x22FFFFFF),
        )
    } else {
        val base = Color(0xFFF3F3F3)
        val tint = if (micaTintEnabled) lerp(base, accent, 0.06f) else base
        FluentColors(
            isDark = false,
            micaBase = base,
            micaTint = tint,
            layerFill = Color(0xFFF9F9F9),
            cardFill = Color(0xFFFFFFFF),
            cardSecondary = Color(0xFFF5F5F5),
            acrylicSurface = Color(0xE8F6F6F6),
            controlFill = Color(0xB3FFFFFF),
            controlFillHover = Color(0xE6FFFFFF),
            cardStroke = Color(0x14000000),
            elevationTopHighlight = Color(0xCCFFFFFF),
            controlStroke = Color(0x1A000000),
            controlStrokeBottom = Color(0x2E000000),
            divider = Color(0x12000000),
            textPrimary = Color(0xFF1A1A1A),
            textSecondary = Color(0xFF5C5C5C),
            textTertiary = Color(0xFF8A8A8A),
            accent = accent,
            accentLight = accentLight,
            accentContainer = accent.copy(alpha = 0.12f),
            onAccent = onAccent,
            danger = Color(0xFFC42B1C),
            scrim = Color(0x66000000),
            infoBarWarningBg = Color(0xFFFFF4CE),
            infoBarWarningBorder = Color(0x18000000),
            infoBarWarningIcon = Color(0xFF9D5D00),
            flyoutSurface = Color(0xFFFCFCFC),
            flyoutBorder = Color(0x1A000000),
        )
    }
}

val LocalFluentColors = staticCompositionLocalOf {
    buildFluentColors(
        isDark = false,
        lightAccent = FluentAccentPresets[0].light,
        darkAccent = FluentAccentPresets[0].dark,
        micaTintEnabled = true,
    )
}

val LocalFluentTypography = staticCompositionLocalOf { FluentTypography() }
val LocalFluentShapes = staticCompositionLocalOf { FluentShapes() }

object FluentTheme {
    val colors: FluentColors
        @Composable get() = LocalFluentColors.current

    val typography: FluentTypography
        @Composable get() = LocalFluentTypography.current

    val shapes: FluentShapes
        @Composable get() = LocalFluentShapes.current
}

@Composable
fun FluentTheme(
    colorSchemeModeIndex: Int = 0,
    accentPresetIndex: Int = 0,
    artworkSeedColor: Color? = null,
    useArtworkColor: Boolean = true,
    micaTintEnabled: Boolean = true,
    forceLightSystemBarIcons: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (colorSchemeModeIndex) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    val msThemeMode = when (colorSchemeModeIndex) {
        1 -> MsThemeMode.Light
        2 -> MsThemeMode.Dark
        else -> MsThemeMode.Auto
    }
    val preset = FluentAccentPresets[accentPresetIndex.coerceIn(0, FluentAccentPresets.lastIndex)]
    val targetLightAccent = if (useArtworkColor && artworkSeedColor != null) {
        if (artworkSeedColor.luminance() > 0.52f) lerp(artworkSeedColor, Color(0xFF142230), 0.42f) else artworkSeedColor
    } else preset.light
    val targetDarkAccent = if (useArtworkColor && artworkSeedColor != null) {
        if (artworkSeedColor.luminance() < 0.36f) lerp(artworkSeedColor, Color.White, 0.40f) else artworkSeedColor
    } else preset.dark

    val lightAccent = animateColorAsState(
        targetValue = targetLightAccent,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "fluentLightAccent",
    ).value
    val darkAccent = animateColorAsState(
        targetValue = targetDarkAccent,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "fluentDarkAccent",
    ).value

    val colors = remember(isDark, lightAccent, darkAccent, micaTintEnabled) {
        buildFluentColors(
            isDark = isDark,
            lightAccent = lightAccent,
            darkAccent = darkAccent,
            micaTintEnabled = micaTintEnabled,
        )
    }
    val aliasTokens = remember(lightAccent, darkAccent) {
        AdaptiveFluentAliasTokens(lightAccent = lightAccent, darkAccent = darkAccent)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val useDarkIcons = !isDark && !forceLightSystemBarIcons
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
        }
    }

    val nativeRipple = remember(isDark) {
        ripple(bounded = true, color = if (isDark) Color.White else Color.Black)
    }

    MsFluentTheme(
        aliasTokens = aliasTokens,
        themeMode = msThemeMode,
    ) {
        CompositionLocalProvider(
            LocalFluentColors provides colors,
            LocalFluentTypography provides FluentTypography(),
            LocalFluentShapes provides FluentShapes(),
            LocalIndication provides nativeRipple,
            content = content,
        )
    }
}
