package com.example.ui.theme

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

@Immutable
class PlumbBackdropState(
    val backgroundLayer: GraphicsLayer,
    val screenLayer: GraphicsLayer
)

val LocalPlumbBackdrop = compositionLocalOf<PlumbBackdropState?> { null }
val LocalInPlumbOverlayWindow = compositionLocalOf { false }

@Composable
fun rememberPlumbBackdropState(): PlumbBackdropState {
    val backgroundLayer = rememberGraphicsLayer()
    val screenLayer = rememberGraphicsLayer()
    return remember(backgroundLayer, screenLayer) {
        PlumbBackdropState(backgroundLayer = backgroundLayer, screenLayer = screenLayer)
    }
}

/**
 * Records the main screen canvas (background + scrolling screens) into [screenLayer] so
 * top/bottom bars outside this container can blur live scrolled content behind them without recursion.
 */
fun Modifier.recordPlumbScreenBackdrop(backdrop: PlumbBackdropState?): Modifier {
    if (backdrop == null) return this
    return this.drawWithContent {
        backdrop.screenLayer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(backdrop.screenLayer)
    }
}

/**
 * Draws a real blurred slice of [sourceLayer] behind a clipped translucent surface,
 * with a 1px hairline border + top specular highlight and an exterior-only soft shadow
 * (cut out via PathOperation.Difference so dark shadow never muddies translucent glass).
 *
 * Uses [propagateMinConstraints = true] so wrap-content cards never stretch unexpectedly while
 * fixed-size or fillMaxWidth cards still fill cleanly.
 */
@Composable
fun PlumbGlassSurfaceBox(
    modifier: Modifier = Modifier,
    shape: Shape = PlumbRadius.CardShape,
    cornerRadius: Dp = PlumbRadius.Card,
    surfaceColor: Color? = null,
    borderColor: Color? = null,
    useScreenBackdrop: Boolean = false,
    drawShadow: Boolean = true,
    drawTopHighlight: Boolean = true,
    drawBorder: Boolean = shape != RectangleShape,
    blurRadius: Dp = 20.dp,
    clickableModifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val c = PlumbTheme.colors
    val backdrop = LocalPlumbBackdrop.current
    val inOverlayWindow = LocalInPlumbOverlayWindow.current
    val isGlass = c.isGlassSurface
    val effectiveFill = surfaceColor ?: if (isGlass) c.glassSurface else c.surface

    val sourceLayer = when {
        !isGlass || inOverlayWindow || backdrop == null -> null
        useScreenBackdrop -> backdrop.screenLayer
        else -> backdrop.backgroundLayer
    }

    var posInRoot by remember { mutableStateOf(Offset.Zero) }

    val shadowModifier = if (drawShadow) {
        Modifier.plumbOuterSoftShadow(
            cornerRadius = cornerRadius,
            shadowColor = if (isGlass) c.glassShadow else Color.Black.copy(alpha = if (c.isDark) 0f else 0.05f),
            isGlass = isGlass,
            isRectangle = shape == RectangleShape
        )
    } else {
        Modifier
    }

    val borderBrush = remember(
        borderColor,
        isGlass,
        c.glassTopHighlight,
        c.glassBorder,
        c.glassBottomEdge,
        c.line
    ) {
        if (borderColor != null) {
            Brush.verticalGradient(
                listOf(
                    if (isGlass) c.glassTopHighlight else borderColor,
                    borderColor,
                    borderColor
                )
            )
        } else if (isGlass) {
            Brush.verticalGradient(
                listOf(
                    c.glassTopHighlight,
                    c.glassBorder,
                    c.glassBottomEdge
                )
            )
        } else {
            Brush.verticalGradient(listOf(c.line, c.line))
        }
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .onGloballyPositioned { coords ->
                if (sourceLayer != null && coords.isAttached) {
                    posInRoot = coords.positionInRoot()
                }
            }
            .clip(shape)
            .then(clickableModifier),
        propagateMinConstraints = true
    ) {
        if (sourceLayer != null) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val px = blurRadius.toPx().coerceAtLeast(1f)
                            renderEffect = BlurEffect(px, px, TileMode.Clamp)
                        }
                    }
                    .drawBehind {
                        translate(left = -posInRoot.x, top = -posInRoot.y) {
                            drawLayer(sourceLayer)
                        }
                    }
            )
        }

        Box(
            modifier = Modifier
                .background(effectiveFill)
                .then(
                    if (isGlass && drawTopHighlight) {
                        Modifier.drawBehind {
                            val topBand = (size.height * 0.35f).coerceAtMost(26.dp.toPx())
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (c.isDark) 0.08f else 0.36f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = topBand
                                ),
                                size = Size(size.width, topBand)
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (drawBorder) {
                        Modifier.border(width = PlumbDimens.Border, brush = borderBrush, shape = shape)
                    } else {
                        Modifier
                    }
                ),
            propagateMinConstraints = true,
            content = content
        )
    }
}

/**
 * Styling modifier for lightweight inline glass surfaces (search bar, metric chips, pills)
 * with translucent fill, 1px top-highlight hairline border, and optional soft shadow.
 */
@Composable
fun Modifier.plumbGlassSurface(
    shape: Shape = PlumbRadius.ControlShape,
    cornerRadius: Dp = PlumbRadius.Control,
    surfaceColor: Color? = null,
    borderColor: Color? = null,
    drawShadow: Boolean = false,
    drawTopHighlight: Boolean = true
): Modifier {
    val c = PlumbTheme.colors
    val isGlass = c.isGlassSurface
    val effectiveFill = surfaceColor ?: if (isGlass) c.glassSurface else c.surface

    val borderBrush = remember(
        borderColor,
        isGlass,
        c.glassTopHighlight,
        c.glassBorder,
        c.glassBottomEdge,
        c.line
    ) {
        if (borderColor != null) {
            Brush.verticalGradient(
                listOf(
                    if (isGlass) c.glassTopHighlight else borderColor,
                    borderColor,
                    borderColor
                )
            )
        } else if (isGlass) {
            Brush.verticalGradient(
                listOf(
                    c.glassTopHighlight,
                    c.glassBorder,
                    c.glassBottomEdge
                )
            )
        } else {
            Brush.verticalGradient(listOf(c.line, c.line))
        }
    }

    return this
        .then(
            if (drawShadow) {
                Modifier.plumbOuterSoftShadow(
                    cornerRadius = cornerRadius,
                    shadowColor = if (isGlass) c.glassShadow else Color.Black.copy(alpha = if (c.isDark) 0f else 0.05f),
                    isGlass = isGlass,
                    isRectangle = shape == RectangleShape
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(effectiveFill)
        .then(
            if (isGlass && drawTopHighlight) {
                Modifier.drawBehind {
                    val topBand = (size.height * 0.35f).coerceAtMost(20.dp.toPx())
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (c.isDark) 0.07f else 0.32f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = topBand
                        ),
                        size = Size(size.width, topBand)
                    )
                }
            } else {
                Modifier
            }
        )
        .then(
            if (shape != RectangleShape) {
                Modifier.border(PlumbDimens.Border, borderBrush, shape)
            } else {
                Modifier
            }
        )
}

/**
 * Draws soft exterior-only shadow around the rounded card without filling the interior,
 * preventing dark shadow bleed-through behind translucent glass surfaces.
 */
fun Modifier.plumbOuterSoftShadow(
    cornerRadius: Dp,
    shadowColor: Color,
    isGlass: Boolean,
    isRectangle: Boolean = false
): Modifier {
    if (shadowColor.alpha <= 0.001f) return this
    // Cache expensive path boolean operations until size, density or style changes,
    // rather than rebuilding shadow geometry on each animated scroll/draw frame.
    return this.drawWithCache {
        if (size.width <= 0f || size.height <= 0f) {
            onDrawBehind {}
        } else if (isRectangle) {
            val spread = if (isGlass) 6.dp.toPx() else 2.dp.toPx()
            val brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, shadowColor.copy(alpha = shadowColor.alpha * 0.65f)),
                startY = size.height,
                endY = size.height + spread
            )
            val shadowOrigin = Offset(0f, size.height)
            val shadowSize = Size(size.width, spread)
            onDrawBehind {
                drawRect(brush = brush, topLeft = shadowOrigin, size = shadowSize)
            }
        } else {
            val r = cornerRadius.toPx()
            val cardPath = Path().apply {
                addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r, r)))
            }
            val layers = if (isGlass) 3 else 1
            val shadowPaths = (1..layers).map { i ->
                val expand = (i * 2.2f).dp.toPx()
                val yOffset = (i * 1.4f).dp.toPx()
                val alphaFactor = when (i) {
                    1 -> 0.55f
                    2 -> 0.30f
                    else -> 0.14f
                }
                val shadowRect = Rect(
                    left = -expand * 0.45f,
                    top = yOffset - expand * 0.25f,
                    right = size.width + expand * 0.45f,
                    bottom = size.height + yOffset + expand * 0.65f
                )
                val outerPath = Path().apply {
                    addRoundRect(RoundRect(shadowRect, CornerRadius(r + expand * 0.3f, r + expand * 0.3f)))
                }
                Path.combine(PathOperation.Difference, outerPath, cardPath) to
                    shadowColor.copy(alpha = shadowColor.alpha * alphaFactor)
            }
            onDrawBehind {
                shadowPaths.forEach { (path, color) ->
                    drawPath(path = path, color = color, style = Fill)
                }
            }
        }
    }
}

/**
 * Configures Android 12+ (API 31+) cross-window backdrop blur on Dialog / ModalBottomSheet windows
 * when Translucent glass surface treatment is active.
 */
@Composable
fun ConfigurePlumbOverlayWindowBlur(
    isGlass: Boolean,
    blurRadius: Dp = 22.dp
) {
    val view = LocalView.current
    val density = LocalDensity.current
    SideEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            val blurPx = with(density) { blurRadius.roundToPx() }.coerceAtLeast(1)
            runCatching {
                if (isGlass) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = blurPx
                    }
                    window.setBackgroundBlurRadius(blurPx)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = 0
                    }
                    window.setBackgroundBlurRadius(0)
                }
            }
        }
    }
}
