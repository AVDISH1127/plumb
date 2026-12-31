package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.data.PlumbBackgroundStyle
import kotlin.math.max

/**
 * Pure drawn app-wide background layer supporting Plumb's five named styles in both
 * light and dark themes. Used behind every screen as well as in preview tiles.
 */
@Composable
fun PlumbBackgroundCanvas(
    style: PlumbBackgroundStyle,
    isDark: Boolean,
    brandColor: Color,
    modifier: Modifier = Modifier
) {
    val baseBg = backgroundBaseColor(style, isDark)
    Canvas(
        modifier = modifier.background(baseBg)
    ) {
        when (style) {
            PlumbBackgroundStyle.SOFT_MESH -> drawSoftMesh(isDark, brandColor)
            PlumbBackgroundStyle.AURORA -> drawAurora(isDark, brandColor)
            PlumbBackgroundStyle.CRISP_PAPER -> drawCrispPaper(isDark, brandColor)
            PlumbBackgroundStyle.LEDGER_GRID -> drawLedgerGrid(isDark, brandColor)
            PlumbBackgroundStyle.WARM_LINEN -> drawWarmLinen(isDark, brandColor)
        }
    }
}

/**
 * Full-window app-wide background that renders behind every screen and records itself into
 * [PlumbBackdropState.backgroundLayer] so translucent glass cards can blur the real backdrop.
 */
@Composable
fun PlumbAppBackground(
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val backdrop = LocalPlumbBackdrop.current
    val bgLayer = backdrop?.backgroundLayer

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (bgLayer != null) {
                    Modifier.drawWithContent {
                        bgLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(bgLayer)
                    }
                } else {
                    Modifier
                }
            )
    ) {
        PlumbBackgroundCanvas(
            style = c.backgroundStyle,
            isDark = c.isDark,
            brandColor = c.brand,
            modifier = Modifier.fillMaxSize()
        )
    }
}

fun backgroundBaseColor(style: PlumbBackgroundStyle, isDark: Boolean): Color = when (style) {
    PlumbBackgroundStyle.SOFT_MESH -> if (isDark) Color(0xFF0A1314) else Color(0xFFEEF3F1)
    PlumbBackgroundStyle.AURORA -> if (isDark) Color(0xFF081018) else Color(0xFFECF3F6)
    PlumbBackgroundStyle.CRISP_PAPER -> if (isDark) Color(0xFF101416) else Color(0xFFF6F5F0)
    PlumbBackgroundStyle.LEDGER_GRID -> if (isDark) Color(0xFF0C1416) else Color(0xFFF3F6F4)
    PlumbBackgroundStyle.WARM_LINEN -> if (isDark) Color(0xFF16120E) else Color(0xFFF3EDE3)
}

private fun DrawScope.drawSoftMesh(isDark: Boolean, brand: Color) {
    val w = size.width
    val h = size.height
    val maxDim = max(w, h).coerceAtLeast(1f)
    val baseTop = if (isDark) Color(0xFF0A1415) else Color(0xFFF2F6F4)
    val baseBottom = if (isDark) Color(0xFF0E1A1C) else Color(0xFFE7EFEC)
    drawRect(
        brush = Brush.verticalGradient(listOf(baseTop, baseBottom))
    )

    val mintAccent = if (isDark) lerp(brand, Color(0xFF38B2AC), 0.35f) else lerp(brand, Color(0xFF2AA89A), 0.35f)
    val warmSlate = if (isDark) Color(0xFF2D6A8A) else Color(0xFF6BA69D)
    val subtleAmber = if (isDark) Color(0xFF8C6B32) else Color(0xFFD6B57A)

    drawSoftBlob(
        center = Offset(w * 0.16f, h * 0.14f),
        radius = maxDim * 0.58f,
        color = brand,
        peakAlpha = if (isDark) 0.28f else 0.20f
    )
    drawSoftBlob(
        center = Offset(w * 0.88f, h * 0.36f),
        radius = maxDim * 0.54f,
        color = mintAccent,
        peakAlpha = if (isDark) 0.22f else 0.17f
    )
    drawSoftBlob(
        center = Offset(w * 0.22f, h * 0.82f),
        radius = maxDim * 0.56f,
        color = warmSlate,
        peakAlpha = if (isDark) 0.20f else 0.14f
    )
    drawSoftBlob(
        center = Offset(w * 0.84f, h * 0.90f),
        radius = maxDim * 0.44f,
        color = subtleAmber,
        peakAlpha = if (isDark) 0.12f else 0.11f
    )
}

private fun DrawScope.drawAurora(isDark: Boolean, brand: Color) {
    val w = size.width
    val h = size.height
    val maxDim = max(w, h).coerceAtLeast(1f)
    val skyTop = if (isDark) Color(0xFF07101A) else Color(0xFFE9F2F7)
    val skyMid = if (isDark) Color(0xFF0B1822) else Color(0xFFF0F5F9)
    val skyBottom = if (isDark) Color(0xFF0A1419) else Color(0xFFE6EEF3)
    drawRect(
        brush = Brush.verticalGradient(listOf(skyTop, skyMid, skyBottom))
    )

    val tealRibbon = lerp(brand, Color(0xFF14B8A6), 0.40f)
    val cyanRibbon = if (isDark) Color(0xFF22D3EE) else Color(0xFF38BDF8)
    val indigoRibbon = if (isDark) Color(0xFF6366F1) else Color(0xFF818CF8)

    // Upper sweeping aurora wave
    val wave1 = Path().apply {
        moveTo(-w * 0.1f, h * 0.26f)
        cubicTo(w * 0.25f, h * 0.06f, w * 0.65f, h * 0.34f, w * 1.1f, h * 0.14f)
        lineTo(w * 1.1f, -h * 0.05f)
        lineTo(-w * 0.1f, -h * 0.05f)
        close()
    }
    drawPath(
        path = wave1,
        brush = Brush.linearGradient(
            colors = listOf(
                tealRibbon.copy(alpha = if (isDark) 0.24f else 0.18f),
                cyanRibbon.copy(alpha = if (isDark) 0.18f else 0.15f),
                Color.Transparent
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h * 0.36f)
        )
    )

    // Soft aurora bloom pools
    drawSoftBlob(
        center = Offset(w * 0.72f, h * 0.18f),
        radius = maxDim * 0.56f,
        color = cyanRibbon,
        peakAlpha = if (isDark) 0.24f else 0.19f
    )
    drawSoftBlob(
        center = Offset(w * 0.26f, h * 0.38f),
        radius = maxDim * 0.52f,
        color = tealRibbon,
        peakAlpha = if (isDark) 0.22f else 0.18f
    )
    drawSoftBlob(
        center = Offset(w * 0.78f, h * 0.78f),
        radius = maxDim * 0.54f,
        color = indigoRibbon,
        peakAlpha = if (isDark) 0.18f else 0.14f
    )
}

private fun DrawScope.drawCrispPaper(isDark: Boolean, brand: Color) {
    val w = size.width
    val h = size.height
    val top = if (isDark) Color(0xFF14181A) else Color(0xFFFAF9F5)
    val bottom = if (isDark) Color(0xFF0D1113) else Color(0xFFF1EFE8)
    drawRect(brush = Brush.verticalGradient(listOf(top, bottom)))

    // Subtle paper vignette & barely-there editorial accent warmth
    drawSoftBlob(
        center = Offset(w * 0.5f, h * 0.18f),
        radius = max(w, h) * 0.70f,
        color = if (isDark) Color(0xFF202A2C) else Color.White,
        peakAlpha = if (isDark) 0.22f else 0.55f
    )
    drawSoftBlob(
        center = Offset(w * 0.85f, h * 0.10f),
        radius = max(w, h) * 0.36f,
        color = brand,
        peakAlpha = if (isDark) 0.05f else 0.04f
    )

    // Ultra-faint paper grain lines
    val step = 10.dp.toPx().coerceAtLeast(4f)
    val grainColor = if (isDark) Color.White.copy(alpha = 0.018f) else Color(0xFF3B3830).copy(alpha = 0.022f)
    var y = step
    var row = 0
    while (y < h) {
        val xOffset = if (row % 2 == 0) 0f else step * 0.5f
        var x = xOffset
        while (x < w) {
            drawCircle(color = grainColor, radius = 0.8f, center = Offset(x, y))
            x += step * 1.8f
        }
        y += step * 1.4f
        row++
    }
}

private fun DrawScope.drawLedgerGrid(isDark: Boolean, brand: Color) {
    val w = size.width
    val h = size.height
    val baseTop = if (isDark) Color(0xFF0E1618) else Color(0xFFF6F8F6)
    val baseBottom = if (isDark) Color(0xFF0A1113) else Color(0xFFEDF2EE)
    drawRect(brush = Brush.verticalGradient(listOf(baseTop, baseBottom)))

    drawSoftBlob(
        center = Offset(w * 0.86f, h * 0.12f),
        radius = max(w, h) * 0.45f,
        color = brand,
        peakAlpha = if (isDark) 0.10f else 0.08f
    )

    val minorStep = 24.dp.toPx().coerceAtLeast(6f)
    val majorStep = minorStep * 4f
    val minorColor = if (isDark) Color(0xFF283D40).copy(alpha = 0.48f) else Color(0xFFCBD8D4).copy(alpha = 0.58f)
    val majorColor = if (isDark) Color(0xFF375357).copy(alpha = 0.52f) else Color(0xFFB2C4BE).copy(alpha = 0.62f)
    val strokeMinor = 0.8.dp.toPx().coerceAtLeast(0.5f)
    val strokeMajor = 1.dp.toPx().coerceAtLeast(0.8f)

    var x = 0f
    var colIdx = 0
    while (x <= w) {
        val isMajor = colIdx % 4 == 0
        drawLine(
            color = if (isMajor) majorColor else minorColor,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = if (isMajor) strokeMajor else strokeMinor
        )
        x += minorStep
        colIdx++
    }

    var y = 0f
    var rowIdx = 0
    while (y <= h) {
        val isMajor = rowIdx % 4 == 0
        drawLine(
            color = if (isMajor) majorColor else minorColor,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = if (isMajor) strokeMajor else strokeMinor
        )
        y += minorStep
        rowIdx++
    }

    // Subtle vertical ledger margin line
    val marginX = (w * 0.09f).coerceAtLeast(24.dp.toPx().coerceAtMost(w * 0.2f))
    if (w > 120f) {
        drawLine(
            color = brand.copy(alpha = if (isDark) 0.22f else 0.16f),
            start = Offset(marginX, 0f),
            end = Offset(marginX, h),
            strokeWidth = 1.2.dp.toPx().coerceAtLeast(0.8f),
            cap = StrokeCap.Butt
        )
    }
}

private fun DrawScope.drawWarmLinen(isDark: Boolean, brand: Color) {
    val w = size.width
    val h = size.height
    val top = if (isDark) Color(0xFF191410) else Color(0xFFF6F1E7)
    val bottom = if (isDark) Color(0xFF110D0A) else Color(0xFFECE3D3)
    drawRect(brush = Brush.verticalGradient(listOf(top, bottom)))

    val warmGold = if (isDark) Color(0xFFB58042) else Color(0xFFD9A66A)
    drawSoftBlob(
        center = Offset(w * 0.20f, h * 0.18f),
        radius = max(w, h) * 0.54f,
        color = warmGold,
        peakAlpha = if (isDark) 0.14f else 0.14f
    )
    drawSoftBlob(
        center = Offset(w * 0.85f, h * 0.78f),
        radius = max(w, h) * 0.48f,
        color = brand,
        peakAlpha = if (isDark) 0.09f else 0.07f
    )

    // Fine woven linen threads (orthogonal micro-weave)
    val threadStep = 6.dp.toPx().coerceAtLeast(3f)
    val warpColor = if (isDark) Color(0xFFE7D8C3).copy(alpha = 0.032f) else Color(0xFF7B6648).copy(alpha = 0.045f)
    val weftColor = if (isDark) Color(0xFF000000).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.22f)
    val strokeW = 0.7.dp.toPx().coerceAtLeast(0.5f)

    var x = 0f
    while (x < w) {
        drawLine(
            color = warpColor,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = strokeW
        )
        x += threadStep
    }
    var y = 0f
    var idx = 0
    while (y < h) {
        drawLine(
            color = if (idx % 2 == 0) warpColor else weftColor,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = strokeW
        )
        y += threadStep
        idx++
    }
}

private fun DrawScope.drawSoftBlob(
    center: Offset,
    radius: Float,
    color: Color,
    peakAlpha: Float
) {
    if (radius <= 0f || peakAlpha <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to color.copy(alpha = peakAlpha),
            0.35f to color.copy(alpha = peakAlpha * 0.65f),
            0.70f to color.copy(alpha = peakAlpha * 0.22f),
            1.0f to Color.Transparent,
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}
