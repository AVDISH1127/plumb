package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.PlumbAccent
import com.example.data.PlumbBackgroundStyle
import com.example.data.PlumbCardSurface

@Immutable
data class PlumbExtendedColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val field: Color,
    val ink: Color,
    val inkSecondary: Color,
    val line: Color,
    val lineStrong: Color,
    val brand: Color,
    val brandInk: Color,
    val good: Color,
    val warn: Color,
    val warnFill: Color,
    val warnBg: Color,
    val warnLine: Color,
    val bad: Color,
    val badInk: Color,
    val track: Color,
    val noteBg: Color,
    val noteLine: Color,
    val backgroundStyle: PlumbBackgroundStyle = PlumbBackgroundStyle.SOFT_MESH,
    val cardSurface: PlumbCardSurface = PlumbCardSurface.TRANSLUCENT_GLASS,
    val isGlassSurface: Boolean = true,
    val glassSurface: Color = surface,
    val glassChrome: Color = surface,
    val glassSheet: Color = surface,
    val glassField: Color = field,
    val glassNoteBg: Color = noteBg,
    val glassTopHighlight: Color = Color.White.copy(alpha = 0.85f),
    val glassBorder: Color = line,
    val glassBottomEdge: Color = line,
    val glassShadow: Color = Color.Black.copy(alpha = 0.12f)
)

private fun buildExtendedColors(
    darkTheme: Boolean,
    accentId: String,
    backgroundStyle: PlumbBackgroundStyle,
    cardSurface: PlumbCardSurface
): PlumbExtendedColors {
    val resolvedAccent = resolveAccentColors(accentId, darkTheme)
    val isGlass = cardSurface == PlumbCardSurface.TRANSLUCENT_GLASS
    return if (darkTheme) {
        val surfaceOpaque = PlumbDarkSurface
        val fieldOpaque = PlumbDarkField
        PlumbExtendedColors(
            isDark = true,
            bg = PlumbDarkBg,
            surface = surfaceOpaque,
            field = fieldOpaque,
            ink = PlumbDarkInk,
            inkSecondary = if (isGlass) PlumbDarkGlassInkSecondary else PlumbDarkInkSecondary,
            line = PlumbDarkLine,
            lineStrong = PlumbDarkLineStrong,
            brand = resolvedAccent.brand,
            brandInk = resolvedAccent.brandInk,
            good = PlumbDarkGood,
            warn = PlumbDarkWarn,
            warnFill = PlumbDarkWarnFill,
            warnBg = PlumbDarkWarnBg,
            warnLine = PlumbDarkWarnLine,
            bad = PlumbDarkBad,
            badInk = PlumbDarkBadInk,
            track = PlumbDarkTrack,
            noteBg = resolvedAccent.noteBg,
            noteLine = resolvedAccent.noteLine,
            backgroundStyle = backgroundStyle,
            cardSurface = cardSurface,
            isGlassSurface = isGlass,
            glassSurface = if (isGlass) Color(0xFF132224).copy(alpha = 0.74f) else surfaceOpaque,
            glassChrome = if (isGlass) Color(0xFF101D1F).copy(alpha = 0.80f) else surfaceOpaque,
            glassSheet = if (isGlass) Color(0xFF122022).copy(alpha = 0.88f) else surfaceOpaque,
            glassField = if (isGlass) Color(0xFF1A2D30).copy(alpha = 0.72f) else fieldOpaque,
            glassNoteBg = if (isGlass) resolvedAccent.noteBg.copy(alpha = 0.78f) else resolvedAccent.noteBg,
            glassTopHighlight = if (isGlass) Color.White.copy(alpha = 0.24f) else PlumbDarkLine,
            glassBorder = if (isGlass) Color.White.copy(alpha = 0.14f) else PlumbDarkLine,
            glassBottomEdge = if (isGlass) Color.Black.copy(alpha = 0.28f) else PlumbDarkLine,
            glassShadow = if (isGlass) Color.Black.copy(alpha = 0.44f) else Color.Transparent
        )
    } else {
        val surfaceOpaque = PlumbLightSurface
        val fieldOpaque = PlumbLightField
        PlumbExtendedColors(
            isDark = false,
            bg = PlumbLightBg,
            surface = surfaceOpaque,
            field = fieldOpaque,
            ink = PlumbLightInk,
            inkSecondary = if (isGlass) PlumbLightGlassInkSecondary else PlumbLightInkSecondary,
            line = PlumbLightLine,
            lineStrong = PlumbLightLineStrong,
            brand = resolvedAccent.brand,
            brandInk = resolvedAccent.brandInk,
            good = PlumbLightGood,
            warn = PlumbLightWarn,
            warnFill = PlumbLightWarnFill,
            warnBg = PlumbLightWarnBg,
            warnLine = PlumbLightWarnLine,
            bad = PlumbLightBad,
            badInk = PlumbLightBadInk,
            track = PlumbLightTrack,
            noteBg = resolvedAccent.noteBg,
            noteLine = resolvedAccent.noteLine,
            backgroundStyle = backgroundStyle,
            cardSurface = cardSurface,
            isGlassSurface = isGlass,
            glassSurface = if (isGlass) Color.White.copy(alpha = 0.72f) else surfaceOpaque,
            glassChrome = if (isGlass) Color(0xFFFDFEFE).copy(alpha = 0.78f) else surfaceOpaque,
            glassSheet = if (isGlass) Color(0xFFFBFDFC).copy(alpha = 0.88f) else surfaceOpaque,
            glassField = if (isGlass) Color(0xFFF4F8F7).copy(alpha = 0.68f) else fieldOpaque,
            glassNoteBg = if (isGlass) resolvedAccent.noteBg.copy(alpha = 0.78f) else resolvedAccent.noteBg,
            glassTopHighlight = if (isGlass) Color.White.copy(alpha = 0.92f) else PlumbLightLine,
            glassBorder = if (isGlass) Color.White.copy(alpha = 0.60f) else PlumbLightLine,
            glassBottomEdge = if (isGlass) PlumbLightLineStrong.copy(alpha = 0.24f) else PlumbLightLine,
            glassShadow = if (isGlass) Color(0xFF0A1F21).copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.04f)
        )
    }
}

val LocalPlumbColors = staticCompositionLocalOf {
    buildExtendedColors(
        darkTheme = false,
        accentId = PlumbAccent.TEAL.id,
        backgroundStyle = PlumbBackgroundStyle.SOFT_MESH,
        cardSurface = PlumbCardSurface.TRANSLUCENT_GLASS
    )
}

private val PlumbShapes = Shapes(
    extraSmall = PlumbRadius.SmallShape,
    small = PlumbRadius.ControlShape,
    medium = PlumbRadius.CardShape,
    large = PlumbRadius.CardShape,
    extraLarge = PlumbRadius.SheetShape
)

object PlumbTheme {
    val colors: PlumbExtendedColors
        @Composable
        get() = LocalPlumbColors.current
}

@Composable
fun PlumbAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: PlumbAccent = PlumbAccent.TEAL,
    accentId: String = accent.id,
    backgroundStyle: PlumbBackgroundStyle = PlumbBackgroundStyle.SOFT_MESH,
    cardSurface: PlumbCardSurface = PlumbCardSurface.TRANSLUCENT_GLASS,
    content: @Composable () -> Unit
) {
    val extended = buildExtendedColors(
        darkTheme = darkTheme,
        accentId = accentId,
        backgroundStyle = backgroundStyle,
        cardSurface = cardSurface
    )
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = extended.brand,
            onPrimary = extended.brandInk,
            primaryContainer = extended.noteBg,
            onPrimaryContainer = extended.brand,
            secondary = extended.good,
            onSecondary = extended.brandInk,
            secondaryContainer = extended.noteBg,
            onSecondaryContainer = extended.ink,
            tertiary = extended.warnFill,
            onTertiary = extended.brandInk,
            tertiaryContainer = extended.warnBg,
            onTertiaryContainer = extended.warn,
            background = extended.bg,
            onBackground = extended.ink,
            surface = extended.surface,
            onSurface = extended.ink,
            surfaceVariant = extended.field,
            onSurfaceVariant = extended.inkSecondary,
            outline = extended.lineStrong,
            outlineVariant = extended.line,
            error = extended.bad,
            onError = extended.badInk
        )
    } else {
        lightColorScheme(
            primary = extended.brand,
            onPrimary = extended.brandInk,
            primaryContainer = extended.noteBg,
            onPrimaryContainer = extended.brand,
            secondary = extended.good,
            onSecondary = Color.White,
            secondaryContainer = extended.noteBg,
            onSecondaryContainer = extended.ink,
            tertiary = extended.warnFill,
            onTertiary = extended.ink,
            tertiaryContainer = extended.warnBg,
            onTertiaryContainer = extended.warn,
            background = extended.bg,
            onBackground = extended.ink,
            surface = extended.surface,
            onSurface = extended.ink,
            surfaceVariant = extended.noteBg,
            onSurfaceVariant = extended.inkSecondary,
            outline = extended.lineStrong,
            outlineVariant = extended.line,
            error = extended.bad,
            onError = extended.badInk
        )
    }

    CompositionLocalProvider(LocalPlumbColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PlumbTypography,
            shapes = PlumbShapes,
            content = content
        )
    }
}
