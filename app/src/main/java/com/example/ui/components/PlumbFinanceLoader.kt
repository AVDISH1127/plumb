package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.rememberPlumbReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original finance-themed micro-loader variants used ONLY during genuine async operations.
 */
enum class PlumbLoaderVariant(val defaultStateLabel: String) {
    /** Rotating/foreshortened rupee coin with gentle ledger stack shadow (startup, saving). */
    RUPEE_COIN("Loading"),

    /** Crisp wallet silhouette with gently sliding card tab (sign-in, session check). */
    WALLET("Verifying session"),

    /** Card with opposing ledger sync chevrons orbiting smoothly (cloud vault sync). */
    CLOUD_SYNC("Syncing cloud vault"),

    /** Serrated receipt card with calm ledger scan sweep (PDF/SMS/CSV parsing). */
    RECEIPT("Reading statement"),

    /** Three rounded ledger bars gently settling in a calm wave (reports, analytics). */
    CHART("Preparing ledger")
}

enum class PlumbLoaderSize(val dimension: Dp) {
    Inline(20.dp),
    Compact(32.dp),
    Featured(56.dp)
}

/**
 * Tracks whether the host LifecycleOwner is currently at least STARTED so looping loaders
 * pause automatically when the app moves to the background.
 */
@Composable
private fun rememberIsLifecycleStarted(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isStarted
}

/**
 * Returns a normalized 0f..1f animation phase while active, or a static resting phase (0.35f)
 * when reduced motion is enabled or the lifecycle is stopped.
 */
@Composable
private fun rememberLoaderPhase(animate: Boolean): State<Float> {
    if (!animate) {
        return remember { mutableStateOf(0.35f) }
    }
    val infinite = rememberInfiniteTransition(label = "plumb_finance_loader_phase")
    return infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1500,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "plumb_finance_loader_t"
    )
}

/**
 * Shared finance-themed loading indicator.
 * Reads animation phase exclusively inside Canvas draw blocks to prevent per-frame recompositions
 * and uses fixed dimensions to avoid layout jank.
 */
@Composable
fun PlumbFinanceLoader(
    variant: PlumbLoaderVariant,
    modifier: Modifier = Modifier,
    size: PlumbLoaderSize = PlumbLoaderSize.Compact,
    statusLabel: String? = null,
    tint: Color = PlumbTheme.colors.brand,
    secondaryTint: Color = PlumbTheme.colors.inkSecondary.copy(alpha = 0.55f),
    labelColor: Color = PlumbTheme.colors.inkSecondary,
    inlineHorizontal: Boolean = false,
    contentDescription: String? = statusLabel ?: variant.defaultStateLabel
) {
    val reducedMotion = rememberPlumbReducedMotion()
    val isLifecycleStarted = rememberIsLifecycleStarted()
    val shouldAnimate = !reducedMotion && isLifecycleStarted
    val phaseState = rememberLoaderPhase(animate = shouldAnimate)

    val a11yModifier = Modifier
        .semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            if (!contentDescription.isNullOrBlank()) {
                this.contentDescription = contentDescription
                this.stateDescription = contentDescription
            }
        }
        .testTag("plumb_loader_${variant.name.lowercase()}")

    val glyph: @Composable () -> Unit = {
        Canvas(
            modifier = Modifier
                .size(size.dimension)
                .testTag("plumb_loader_glyph_${if (shouldAnimate) "animated" else "static"}")
        ) {
            val phase = phaseState.value
            when (variant) {
                PlumbLoaderVariant.RUPEE_COIN -> drawRupeeCoinLoader(phase, tint, secondaryTint)
                PlumbLoaderVariant.WALLET -> drawWalletLoader(phase, tint, secondaryTint)
                PlumbLoaderVariant.CLOUD_SYNC -> drawCloudSyncLoader(phase, tint, secondaryTint)
                PlumbLoaderVariant.RECEIPT -> drawReceiptLoader(phase, tint, secondaryTint)
                PlumbLoaderVariant.CHART -> drawChartLoader(phase, tint, secondaryTint)
            }
        }
    }

    if (statusLabel.isNullOrBlank()) {
        Box(
            modifier = modifier.then(a11yModifier),
            contentAlignment = Alignment.Center
        ) {
            glyph()
        }
    } else if (inlineHorizontal) {
        Row(
            modifier = modifier.then(a11yModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            glyph()
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = labelColor
            )
        }
    } else {
        Column(
            modifier = modifier.then(a11yModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
        ) {
            glyph()
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = labelColor
            )
        }
    }
}

private fun DrawScope.drawRupeeCoinLoader(phase: Float, tint: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val strokeW = (w * 0.085f).coerceAtLeast(1.5f)
    val rad = phase * 2f * PI.toFloat()

    // Subtle coin stacking shadow beneath the coin
    val stackY = h * 0.86f
    val bobY = sin(rad) * (h * 0.06f)
    val coinCenterY = h * 0.46f + bobY
    val coinR = w * 0.34f
    // Gentle 3D horizontal foreshortening (never collapses to invisible sliver)
    val widthScale = 0.42f + 0.58f * abs(cos(rad))

    // Lower stacked coin rim
    drawOval(
        color = secondary.copy(alpha = 0.45f),
        topLeft = Offset(cx - coinR * 0.85f, stackY - h * 0.055f),
        size = Size(coinR * 1.7f, h * 0.11f)
    )
    // Coin rim / body
    scale(scaleX = widthScale, scaleY = 1f, pivot = Offset(cx, coinCenterY)) {
        drawCircle(
            color = tint.copy(alpha = 0.16f),
            radius = coinR,
            center = Offset(cx, coinCenterY)
        )
        drawCircle(
            color = tint,
            radius = coinR,
            center = Offset(cx, coinCenterY),
            style = Stroke(width = strokeW)
        )
        // Minimal crisp rupee symbol (₹) drawn with vector strokes
        val left = cx - coinR * 0.34f
        val right = cx + coinR * 0.34f
        val topBarY = coinCenterY - coinR * 0.34f
        val midBarY = coinCenterY - coinR * 0.08f
        val bottomY = coinCenterY + coinR * 0.42f
        val rStroke = (strokeW * 0.85f).coerceAtLeast(1.2f)

        drawLine(tint, Offset(left, topBarY), Offset(right, topBarY), rStroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(left, midBarY), Offset(right, midBarY), rStroke, cap = StrokeCap.Round)
        val body = Path().apply {
            moveTo(left + coinR * 0.16f, topBarY)
            cubicTo(
                cx + coinR * 0.34f, topBarY,
                cx + coinR * 0.34f, midBarY + coinR * 0.24f,
                left + coinR * 0.04f, midBarY + coinR * 0.24f
            )
            lineTo(right - coinR * 0.06f, bottomY)
        }
        drawPath(body, tint, style = Stroke(width = rStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawWalletLoader(phase: Float, tint: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.085f).coerceAtLeast(1.5f)
    val rad = phase * 2f * PI.toFloat()
    val cardLift = (0.5f - 0.5f * cos(rad)) * (h * 0.12f)

    // Slipping card behind wallet top edge
    drawRoundRect(
        color = secondary.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.20f, h * 0.18f - cardLift * 0.4f),
        size = Size(w * 0.56f, h * 0.30f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Wallet outer shell
    val bodyTop = h * 0.32f
    val bodyH = h * 0.52f
    drawRoundRect(
        color = tint.copy(alpha = 0.14f),
        topLeft = Offset(w * 0.10f, bodyTop),
        size = Size(w * 0.80f, bodyH),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.10f, bodyTop),
        size = Size(w * 0.80f, bodyH),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
        style = Stroke(width = strokeW)
    )
    // Clasp notch + animated dot
    val claspTop = bodyTop + bodyH * 0.32f
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.58f, claspTop),
        size = Size(w * 0.32f, bodyH * 0.36f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
        style = Stroke(width = strokeW * 0.85f)
    )
    val dotAlpha = 0.55f + 0.45f * (0.5f + 0.5f * sin(rad))
    drawCircle(
        color = tint.copy(alpha = dotAlpha),
        radius = (w * 0.055f).coerceAtLeast(1.4f),
        center = Offset(w * 0.70f, claspTop + bodyH * 0.18f)
    )
}

private fun DrawScope.drawCloudSyncLoader(phase: Float, tint: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val strokeW = (w * 0.09f).coerceAtLeast(1.5f)
    val radius = w * 0.36f
    val sweepOffset = phase * 360f

    // Track circle
    drawCircle(
        color = secondary.copy(alpha = 0.30f),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = strokeW)
    )
    // Opposing smooth ledger sync arcs
    val arcTopLeft = Offset(cx - radius, cy - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    drawArc(
        color = tint,
        startAngle = sweepOffset,
        sweepAngle = 105f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
    drawArc(
        color = tint.copy(alpha = 0.65f),
        startAngle = sweepOffset + 180f,
        sweepAngle = 105f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
    // Center mini vault card dot
    drawRoundRect(
        color = tint,
        topLeft = Offset(cx - w * 0.11f, cy - h * 0.08f),
        size = Size(w * 0.22f, h * 0.16f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
}

private fun DrawScope.drawReceiptLoader(phase: Float, tint: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.08f).coerceAtLeast(1.4f)
    val left = w * 0.20f
    val right = w * 0.80f
    val top = h * 0.12f
    val bottom = h * 0.84f

    // Receipt outline with subtle serrated bottom
    val zig = w * 0.10f
    val receiptPath = Path().apply {
        moveTo(left, top + w * 0.06f)
        quadraticTo(left, top, left + w * 0.06f, top)
        lineTo(right - w * 0.06f, top)
        quadraticTo(right, top, right, top + w * 0.06f)
        lineTo(right, bottom)
        lineTo(right - zig, bottom - w * 0.06f)
        lineTo(w * 0.50f, bottom)
        lineTo(left + zig, bottom - w * 0.06f)
        lineTo(left, bottom)
        close()
    }
    drawPath(receiptPath, tint.copy(alpha = 0.12f))
    drawPath(receiptPath, tint, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Calm ledger line rows
    val lineStroke = (strokeW * 0.78f).coerceAtLeast(1.2f)
    val y1 = h * 0.30f
    val y2 = h * 0.46f
    val y3 = h * 0.62f
    drawLine(secondary, Offset(left + w * 0.10f, y1), Offset(right - w * 0.10f, y1), lineStroke, StrokeCap.Round)
    drawLine(secondary, Offset(left + w * 0.10f, y2), Offset(right - w * 0.18f, y2), lineStroke, StrokeCap.Round)
    drawLine(secondary, Offset(left + w * 0.10f, y3), Offset(right - w * 0.26f, y3), lineStroke, StrokeCap.Round)

    // Smooth vertical scan bar across receipt rows
    val scanNorm = 0.5f - 0.5f * cos(phase * 2f * PI.toFloat())
    val scanY = h * 0.24f + scanNorm * (h * 0.46f)
    drawLine(
        color = tint,
        start = Offset(left - w * 0.06f, scanY),
        end = Offset(right + w * 0.06f, scanY),
        strokeWidth = (strokeW * 0.9f).coerceAtLeast(1.6f),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawChartLoader(phase: Float, tint: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    val base = h * 0.84f
    val barW = w * 0.18f
    val gap = w * 0.10f
    val startX = (w - (barW * 3 + gap * 2)) * 0.5f
    val rad = phase * 2f * PI.toFloat()

    // Baseline
    drawLine(
        color = secondary.copy(alpha = 0.55f),
        start = Offset(w * 0.12f, base),
        end = Offset(w * 0.88f, base),
        strokeWidth = (w * 0.06f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )

    // Three staggered bars with gentle wave motion
    val offsets = floatArrayOf(0f, 1.3f, 2.6f)
    val baseHeights = floatArrayOf(0.32f, 0.56f, 0.42f)
    for (i in 0..2) {
        val wave = 0.14f * (0.5f + 0.5f * sin(rad + offsets[i]))
        val barH = h * (baseHeights[i] + wave).coerceAtMost(0.68f)
        val x = startX + i * (barW + gap)
        drawRoundRect(
            color = if (i == 1) tint else tint.copy(alpha = 0.72f),
            topLeft = Offset(x, base - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW * 0.35f, barW * 0.35f)
        )
    }
}

/**
 * Immutable event emitted when an intentional ledger write succeeds (e.g. transaction add/update).
 */
@Immutable
data class PlumbSuccessEvent(
    val id: Long,
    val label: String,
    val detail: String? = null
)

/**
 * Brief, non-blocking success confirmation overlay (expanding seal + crisp check draw).
 * Respects reduced motion and auto-dismisses without delaying user actions.
 */
@Composable
fun PlumbSuccessBurst(
    event: PlumbSuccessEvent?,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val reducedMotion = rememberPlumbReducedMotion()
    var activeEvent by remember { mutableStateOf<PlumbSuccessEvent?>(null) }
    val checkProgress = remember { Animatable(0f) }

    LaunchedEffect(event?.id) {
        if (event != null) {
            activeEvent = event
            if (reducedMotion) {
                checkProgress.snapTo(1f)
            } else {
                checkProgress.snapTo(0f)
                checkProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = PlumbMotion.StandardEasing)
                )
            }
            delay(if (reducedMotion) 1150L else 1250L)
            activeEvent = null
            onFinished(event.id)
        } else {
            activeEvent = null
        }
    }

    AnimatedVisibility(
        visible = activeEvent != null,
        enter = if (reducedMotion) {
            fadeIn(tween(80))
        } else {
            fadeIn(tween(180)) +
                slideInVertically(initialOffsetY = { -it / 2 }, animationSpec = tween(220, easing = PlumbMotion.StandardEasing)) +
                scaleIn(initialScale = 0.90f, animationSpec = tween(220, easing = PlumbMotion.StandardEasing))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(80))
        } else {
            fadeOut(tween(180)) +
                slideOutVertically(targetOffsetY = { -it / 3 }, animationSpec = tween(180, easing = PlumbMotion.ExitEasing)) +
                scaleOut(targetScale = 0.94f, animationSpec = tween(180, easing = PlumbMotion.ExitEasing))
        },
        modifier = modifier
    ) {
        val current = activeEvent ?: return@AnimatedVisibility
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .shadow(elevation = 8.dp, shape = RoundedCornerShape(999.dp))
                .background(c.surface, RoundedCornerShape(999.dp))
                .border(BorderStroke(1.dp, c.good.copy(alpha = 0.45f)), RoundedCornerShape(999.dp))
                .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Xs)
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                }
                .testTag("plumb_success_burst")
        ) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val p = checkProgress.value
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = size.width * 0.44f

                // Soft success halo
                drawCircle(
                    color = c.good.copy(alpha = 0.16f + 0.08f * p),
                    radius = r * (0.85f + 0.15f * p),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = c.good,
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
                // Crisp animated checkmark
                val start = Offset(cx - r * 0.36f, cy + r * 0.02f)
                val mid = Offset(cx - r * 0.08f, cy + r * 0.30f)
                val end = Offset(cx + r * 0.40f, cy - r * 0.26f)
                val stroke = 2.2.dp.toPx()
                if (p <= 0.45f) {
                    val t = (p / 0.45f).coerceIn(0f, 1f)
                    val cur = Offset(start.x + (mid.x - start.x) * t, start.y + (mid.y - start.y) * t)
                    drawLine(c.good, start, cur, stroke, cap = StrokeCap.Round)
                } else {
                    val t = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    drawLine(c.good, start, mid, stroke, cap = StrokeCap.Round)
                    val cur = Offset(mid.x + (end.x - mid.x) * t, mid.y + (end.y - mid.y) * t)
                    drawLine(c.good, mid, cur, stroke, cap = StrokeCap.Round)
                }
            }
            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
            Column {
                Text(
                    text = current.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink
                )
                if (!current.detail.isNullOrBlank()) {
                    Text(
                        text = current.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }
            }
        }
    }
}
