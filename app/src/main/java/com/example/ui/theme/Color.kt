package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.data.PlumbAccent
import kotlin.math.max
import kotlin.math.min

// Plumb Light Palette (Crisp Editorial Neutrals & Deep Pine Teal)
val PlumbLightBg = Color(0xFFEEF2F0)
val PlumbLightSurface = Color(0xFFFFFFFF)
val PlumbLightField = Color(0xFFF5F8F7)
val PlumbLightInk = Color(0xFF102224)
val PlumbLightInkSecondary = Color(0xFF4B6063)
val PlumbLightGlassInkSecondary = Color(0xFF3E5356)
val PlumbLightLine = Color(0xFFD4DFDC)
val PlumbLightLineStrong = Color(0xFF839895)
val PlumbLightBrand = Color(0xFF0B5C57)
val PlumbLightBrandInk = Color(0xFFFFFFFF)
val PlumbLightGood = Color(0xFF1B6B43)
val PlumbLightWarn = Color(0xFF8A5A00)
val PlumbLightWarnFill = Color(0xFFD9A12B)
val PlumbLightWarnBg = Color(0xFFFBF1DC)
val PlumbLightWarnLine = Color(0xFFE5C98A)
val PlumbLightBad = Color(0xFFA93A28)
val PlumbLightBadInk = Color(0xFFFFFFFF)
val PlumbLightTrack = Color(0xFFD9E3E0)
val PlumbLightNoteBg = Color(0xFFE5F0ED)
val PlumbLightNoteLine = Color(0xFFBBD4CF)

// Plumb Dark Palette (Deep Pine Night with Crisp Surface Elevation)
val PlumbDarkBg = Color(0xFF0C1516)
val PlumbDarkSurface = Color(0xFF142224)
val PlumbDarkField = Color(0xFF1A2C2E)
val PlumbDarkInk = Color(0xFFECF3F2)
val PlumbDarkInkSecondary = Color(0xFF9CB3B1)
val PlumbDarkGlassInkSecondary = Color(0xFFA7BFBD)
val PlumbDarkLine = Color(0xFF253B3D)
val PlumbDarkLineStrong = Color(0xFF4F6B6E)
val PlumbDarkBrand = Color(0xFF5FC4BA)
val PlumbDarkBrandInk = Color(0xFF06201E)
val PlumbDarkGood = Color(0xFF6FD39A)
val PlumbDarkWarn = Color(0xFFE8B650)
val PlumbDarkWarnFill = Color(0xFFC99523)
val PlumbDarkWarnBg = Color(0xFF33290F)
val PlumbDarkWarnLine = Color(0xFF5F4A17)
val PlumbDarkBad = Color(0xFFF08A78)
val PlumbDarkBadInk = Color(0xFF2B0C06)
val PlumbDarkTrack = Color(0xFF213537)
val PlumbDarkNoteBg = Color(0xFF162E2D)
val PlumbDarkNoteLine = Color(0xFF2A4D4A)

data class ResolvedAccentColors(
    val brand: Color,
    val brandInk: Color,
    val noteBg: Color,
    val noteLine: Color
)

fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

fun accessibleOnColor(background: Color): Color {
    val deepPineInk = Color(0xFF06201E)
    val darkContrast = wcagContrastRatio(deepPineInk, background)
    val lightContrast = wcagContrastRatio(Color.White, background)
    return when {
        darkContrast >= 4.5f && darkContrast >= lightContrast -> deepPineInk
        lightContrast >= 4.5f && lightContrast >= darkContrast -> Color.White
        wcagContrastRatio(Color.Black, background) >= lightContrast -> Color.Black
        else -> Color.White
    }
}

fun tuneCustomAccentForSurface(rawColor: Color, darkTheme: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rawColor.toArgb(), hsl)
    if (darkTheme) {
        // Ensure custom accents remain luminous enough on dark glass/solid surfaces
        if (hsl[2] < 0.56f) {
            hsl[2] = 0.62f
            if (hsl[1] > 0.85f) hsl[1] = 0.78f
        }
        var candidate = Color(ColorUtils.HSLToColor(hsl))
        var guard = 0
        while (wcagContrastRatio(candidate, PlumbDarkSurface) < 3.6f && hsl[2] < 0.88f && guard < 10) {
            hsl[2] = (hsl[2] + 0.05f).coerceAtMost(0.88f)
            candidate = Color(ColorUtils.HSLToColor(hsl))
            guard++
        }
    } else {
        // Ensure custom accents maintain strong legibility on light glass/solid surfaces
        val surfaceRef = PlumbLightSurface
        var candidate = rawColor
        var guard = 0
        while (wcagContrastRatio(candidate, surfaceRef) < 3.6f && hsl[2] > 0.24f && guard < 12) {
            hsl[2] = (hsl[2] - 0.05f).coerceAtLeast(0.24f)
            candidate = Color(ColorUtils.HSLToColor(hsl))
            guard++
        }
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

fun resolveAccentColors(accentId: String?, darkTheme: Boolean): ResolvedAccentColors {
    val customHex = PlumbAccent.parseCustomHex(accentId)
    if (customHex != null) {
        val raw = Color(customHex)
        val brand = tuneCustomAccentForSurface(raw, darkTheme)
        val brandInk = accessibleOnColor(brand)
        val noteBase = if (darkTheme) Color(0xFF102022) else Color.White
        val noteBg = lerp(noteBase, brand, if (darkTheme) 0.22f else 0.12f)
        val noteLine = lerp(noteBase, brand, if (darkTheme) 0.42f else 0.34f)
        return ResolvedAccentColors(
            brand = brand,
            brandInk = brandInk,
            noteBg = noteBg,
            noteLine = noteLine
        )
    }
    val preset = PlumbAccent.fromId(accentId)
    return ResolvedAccentColors(
        brand = accentBrandColor(preset, darkTheme),
        brandInk = if (darkTheme) PlumbDarkBrandInk else PlumbLightBrandInk,
        noteBg = accentNoteBg(preset, darkTheme),
        noteLine = accentNoteLine(preset, darkTheme)
    )
}

fun accentBrandColor(accent: PlumbAccent, darkTheme: Boolean): Color {
    return Color(if (darkTheme) accent.darkHex else accent.lightHex)
}

fun accentNoteBg(accent: PlumbAccent, darkTheme: Boolean): Color = when (accent) {
    PlumbAccent.TEAL -> if (darkTheme) PlumbDarkNoteBg else PlumbLightNoteBg
    PlumbAccent.OCEAN -> if (darkTheme) Color(0xFF15273D) else Color(0xFFE4EFFA)
    PlumbAccent.FOREST -> if (darkTheme) Color(0xFF162E20) else Color(0xFFE4F2E8)
    PlumbAccent.TERRACOTTA -> if (darkTheme) Color(0xFF351F17) else Color(0xFFFAECE6)
    PlumbAccent.INDIGO -> if (darkTheme) Color(0xFF1E1E3B) else Color(0xFFECEBFA)
    PlumbAccent.BERRY -> if (darkTheme) Color(0xFF331826) else Color(0xFFF8E7F0)
}

fun accentNoteLine(accent: PlumbAccent, darkTheme: Boolean): Color = when (accent) {
    PlumbAccent.TEAL -> if (darkTheme) PlumbDarkNoteLine else PlumbLightNoteLine
    PlumbAccent.OCEAN -> if (darkTheme) Color(0xFF28476E) else Color(0xFFBAD2EE)
    PlumbAccent.FOREST -> if (darkTheme) Color(0xFF2A543B) else Color(0xFFBBDAC5)
    PlumbAccent.TERRACOTTA -> if (darkTheme) Color(0xFF5D3628) else Color(0xFFE8C4B6)
    PlumbAccent.INDIGO -> if (darkTheme) Color(0xFF3A396E) else Color(0xFFC8C6EE)
    PlumbAccent.BERRY -> if (darkTheme) Color(0xFF5E2C46) else Color(0xFFE5BDD1)
}

// Exact Plumb Category Palette
val PlumbCategoryPalette = listOf(
    Color(0xFF2E6F95),
    Color(0xFF3D8B5A),
    Color(0xFFD0793A),
    Color(0xFF7B5EA7),
    Color(0xFFB5546B),
    Color(0xFF1E9AA0),
    Color(0xFFC29B2C),
    Color(0xFF8A6D3B),
    Color(0xFF6B8E23),
    Color(0xFF7A8793),
    Color(0xFFA0522D),
    Color(0xFF4F6D7A)
)

fun plumbCategoryColor(category: String): Color {
    val index = when (category.lowercase()) {
        "housing", "rent" -> 0
        "groceries", "grocery" -> 1
        "food out", "food & dining", "coffee", "food & drink" -> 2
        "transport" -> 3
        "bills" -> 4
        "health" -> 5
        "shopping" -> 6
        "fun", "entertainment" -> 7
        "education" -> 8
        "other" -> 9
        "salary", "allowance", "freelance", "gift", "other income" -> 1
        "transfer" -> 11
        else -> (category.hashCode() and 0x7fffffff) % PlumbCategoryPalette.size
    }
    return PlumbCategoryPalette[index % PlumbCategoryPalette.size]
}
