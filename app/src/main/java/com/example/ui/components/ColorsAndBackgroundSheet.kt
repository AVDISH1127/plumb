package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Rectangle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.example.data.PlumbAccent
import com.example.data.PlumbBackgroundStyle
import com.example.data.PlumbCardSurface
import com.example.ui.theme.PlumbBackgroundCanvas
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbOuterSoftShadow
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.ThemePreference
import java.util.Locale

private val CUSTOM_QUICK_SWATCHES = listOf(
    0xFF0D9488L,
    0xFF2563EBL,
    0xFF7C3AEDL,
    0xFFDB2777L,
    0xFFEA580CL,
    0xFF059669L
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorsAndBackgroundSheet(
    themePref: ThemePreference,
    activeAccentId: String,
    customAccentHex: Long,
    backgroundStyle: PlumbBackgroundStyle,
    cardSurface: PlumbCardSurface,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectAccent: (PlumbAccent) -> Unit,
    onSelectCustomAccent: (Long, Boolean) -> Unit,
    onSelectBackgroundStyle: (PlumbBackgroundStyle) -> Unit,
    onSelectCardSurface: (PlumbCardSurface) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCustomSelected = remember(activeAccentId) { PlumbAccent.isCustomId(activeAccentId) }
    var showCustomPicker by remember(isCustomSelected) { mutableStateOf(isCustomSelected) }

    val initialCustomColor = remember(customAccentHex, activeAccentId) {
        PlumbAccent.parseCustomHex(activeAccentId) ?: customAccentHex
    }
    val initialHsl = remember(initialCustomColor) {
        FloatArray(3).also { out -> ColorUtils.colorToHSL(initialCustomColor.toInt(), out) }
    }
    var hue by remember(initialCustomColor) { mutableFloatStateOf(initialHsl[0]) }
    var saturation by remember(initialCustomColor) { mutableFloatStateOf(initialHsl[1].coerceIn(0.25f, 1f)) }
    var lightness by remember(initialCustomColor) { mutableFloatStateOf(initialHsl[2].coerceIn(0.22f, 0.72f)) }
    var hexInput by remember(initialCustomColor) {
        mutableStateOf(PlumbAccent.formatHexLabel(initialCustomColor))
    }
    var hexError by remember { mutableStateOf<String?>(null) }

    fun applyHsl(h: Float, s: Float, l: Float, emitToast: Boolean = false) {
        val rgb = ColorUtils.HSLToColor(floatArrayOf(h, s, l))
        val argb = 0xFF000000L or (rgb.toLong() and 0xFFFFFFL)
        hexInput = PlumbAccent.formatHexLabel(argb)
        hexError = null
        onSelectCustomAccent(argb, emitToast)
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Colors & background",
                    subtitle = "Customize theme mode, accent, background & glass surface",
                    onClose = onDismiss
                )
            }
        ) {
            // 1. Live Preview Card at the top
            AppearanceLivePreviewCard(
                backgroundStyle = backgroundStyle,
                cardSurface = cardSurface,
                accentLabel = PlumbAccent.displayLabel(activeAccentId)
            )

            // 2. Theme mode (Auto / Light / Dark)
            Text(
                text = "Theme mode",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            PlumbSegmentedControl(
                items = ThemePreference.entries,
                selectedItem = themePref,
                labelFor = { it.label },
                onSelect = onSelectTheme,
                itemTestTag = { "appearance_theme_${it.name.lowercase(Locale.US)}" }
            )

            // 3. Accent colour: 6 named presets + Custom picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Accent colour",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink
                )
                Text(
                    text = PlumbAccent.displayLabel(activeAccentId),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.brand
                )
            }

            PlumbChipFlowRow {
                PlumbAccent.entries.forEach { acc ->
                    val sel = !isCustomSelected && acc.id == activeAccentId
                    val swatch = Color(if (c.isDark) acc.darkHex else acc.lightHex)
                    val interaction = rememberPressInteractionSource()
                    Row(
                        modifier = Modifier
                            .heightIn(min = PlumbDimens.TouchTarget)
                            .plumbPressScale(interaction, pressedScale = 0.96f)
                            .clip(PlumbRadius.ControlShape)
                            .background(if (sel) c.glassNoteBg else c.glassField)
                            .border(
                                BorderStroke(
                                    if (sel) 1.5.dp else PlumbDimens.Border,
                                    if (sel) swatch else c.line
                                ),
                                PlumbRadius.ControlShape
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current
                            ) {
                                showCustomPicker = false
                                onSelectAccent(acc)
                            }
                            .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                            .testTag("appearance_accent_${acc.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(PlumbIcon.Md)
                                .clip(PlumbRadius.PillShape)
                                .background(swatch),
                            contentAlignment = Alignment.Center
                        ) {
                            if (sel) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(PlumbIcon.Sm)
                                )
                            }
                        }
                        Text(acc.label, style = MaterialTheme.typography.labelMedium, color = c.ink)
                    }
                }

                // Custom colour chip
                val customChipInteraction = rememberPressInteractionSource()
                val rainbowBrush = remember {
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFEF4444),
                            Color(0xFFF59E0B),
                            Color(0xFF10B981),
                            Color(0xFF0EA5E9),
                            Color(0xFF8B5CF6),
                            Color(0xFFEC4899),
                            Color(0xFFEF4444)
                        )
                    )
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = PlumbDimens.TouchTarget)
                        .plumbPressScale(customChipInteraction, pressedScale = 0.96f)
                        .clip(PlumbRadius.ControlShape)
                        .background(if (isCustomSelected || showCustomPicker) c.glassNoteBg else c.glassField)
                        .border(
                            BorderStroke(
                                if (isCustomSelected || showCustomPicker) 1.5.dp else PlumbDimens.Border,
                                if (isCustomSelected || showCustomPicker) c.brand else c.line
                            ),
                            PlumbRadius.ControlShape
                        )
                        .clickable(
                            interactionSource = customChipInteraction,
                            indication = LocalIndication.current
                        ) {
                            showCustomPicker = true
                            if (!isCustomSelected) {
                                onSelectCustomAccent(customAccentHex, false)
                            }
                        }
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                        .testTag("appearance_accent_custom"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(PlumbIcon.Md)
                            .clip(PlumbRadius.PillShape)
                            .background(rainbowBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCustomSelected) Icons.Outlined.Check else Icons.Outlined.Colorize,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text("Custom", style = MaterialTheme.typography.labelMedium, color = c.ink)
                }
            }

            if (showCustomPicker) {
                PlumbCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appearance_custom_picker"),
                    cornerRadius = PlumbRadius.Card,
                    backgroundColor = c.glassField
                ) {
                    Column(
                        modifier = Modifier.padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Custom accent colour",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(c.brand)
                                    .border(BorderStroke(PlumbDimens.Border, c.lineStrong), CircleShape)
                            )
                        }

                        // Rainbow hue bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(PlumbRadius.PillShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFFF3B30),
                                            Color(0xFFFFCC00),
                                            Color(0xFF34C759),
                                            Color(0xFF00C7BE),
                                            Color(0xFF007AFF),
                                            Color(0xFFAF52DE),
                                            Color(0xFFFF2D55),
                                            Color(0xFFFF3B30)
                                        )
                                    )
                                )
                        )
                        Slider(
                            value = hue,
                            onValueChange = { nextHue ->
                                hue = nextHue
                                applyHsl(nextHue, saturation, lightness, emitToast = false)
                            },
                            valueRange = 0f..360f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.brand,
                                activeTrackColor = c.brand,
                                inactiveTrackColor = c.track
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("appearance_custom_hue_slider")
                        )

                        Text(
                            text = "Tone",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkSecondary
                        )
                        Slider(
                            value = lightness,
                            onValueChange = { nextL ->
                                lightness = nextL
                                applyHsl(hue, saturation, nextL, emitToast = false)
                            },
                            valueRange = 0.22f..0.72f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.brand,
                                activeTrackColor = c.brand,
                                inactiveTrackColor = c.track
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("appearance_custom_tone_slider")
                        )

                        // Quick swatches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CUSTOM_QUICK_SWATCHES.forEach { swatchHex ->
                                val selectedSwatch = (customAccentHex and 0xFFFFFFL) == (swatchHex and 0xFFFFFFL) && isCustomSelected
                                Box(
                                    modifier = Modifier
                                        .size(PlumbDimens.TouchTarget)
                                        .clip(CircleShape)
                                        .clickable {
                                            val hsl = FloatArray(3)
                                            ColorUtils.colorToHSL(swatchHex.toInt(), hsl)
                                            hue = hsl[0]
                                            saturation = hsl[1].coerceIn(0.25f, 1f)
                                            lightness = hsl[2].coerceIn(0.22f, 0.72f)
                                            hexInput = PlumbAccent.formatHexLabel(swatchHex)
                                            hexError = null
                                            onSelectCustomAccent(swatchHex, false)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(swatchHex))
                                            .border(
                                                BorderStroke(
                                                    if (selectedSwatch) 2.dp else PlumbDimens.Border,
                                                    if (selectedSwatch) c.ink else c.line
                                                ),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selectedSwatch) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Hex entry row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = hexInput,
                                onValueChange = { raw ->
                                    val filtered = raw.uppercase(Locale.US).filter { ch ->
                                        ch == '#' || ch in '0'..'9' || ch in 'A'..'F'
                                    }.take(7)
                                    hexInput = filtered
                                    hexError = null
                                },
                                label = { Text("Hex colour (#RRGGBB)") },
                                singleLine = true,
                                isError = hexError != null,
                                colors = plumbOutlinedTextFieldColors(),
                                shape = PlumbRadius.ControlShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("appearance_custom_hex_input")
                            )
                            PlumbPrimaryButton(
                                text = "Apply",
                                compact = true,
                                onClick = {
                                    val parsed = PlumbAccent.parseCustomHex(hexInput)
                                    if (parsed == null) {
                                        hexError = "Enter a 6-digit hex like #0D9488"
                                    } else {
                                        val hsl = FloatArray(3)
                                        ColorUtils.colorToHSL(parsed.toInt(), hsl)
                                        hue = hsl[0]
                                        saturation = hsl[1].coerceIn(0.25f, 1f)
                                        lightness = hsl[2].coerceIn(0.22f, 0.72f)
                                        hexError = null
                                        onSelectCustomAccent(parsed, true)
                                    }
                                },
                                modifier = Modifier.testTag("appearance_custom_hex_apply")
                            )
                        }
                        if (hexError != null) {
                            Text(
                                text = hexError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.bad
                            )
                        }
                    }
                }
            }

            // 4. Background style (5 selectable preview tiles)
            Text(
                text = "Background style",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                maxItemsInEachRow = 3
            ) {
                PlumbBackgroundStyle.entries.forEach { style ->
                    val selected = style == backgroundStyle
                    val tileInteraction = rememberPressInteractionSource()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .plumbPressScale(tileInteraction, pressedScale = 0.97f)
                            .clip(PlumbRadius.ControlShape)
                            .background(if (selected) c.glassNoteBg else c.glassField)
                            .border(
                                BorderStroke(
                                    if (selected) 1.5.dp else PlumbDimens.Border,
                                    if (selected) c.brand else c.line
                                ),
                                PlumbRadius.ControlShape
                            )
                            .clickable(
                                interactionSource = tileInteraction,
                                indication = LocalIndication.current
                            ) { onSelectBackgroundStyle(style) }
                            .padding(PlumbSpace.Xs)
                            .testTag("appearance_bg_${style.name.lowercase(Locale.US)}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(PlumbRadius.SmallShape)
                                .border(BorderStroke(PlumbDimens.Border, c.line), PlumbRadius.SmallShape)
                        ) {
                            PlumbBackgroundCanvas(
                                style = style,
                                isDark = c.isDark,
                                brandColor = c.brand,
                                modifier = Modifier.matchParentSize()
                            )
                            // Mini frosted card indicator inside swatch
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth(0.68f)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (c.isGlassSurface) c.glassSurface else c.surface)
                                    .border(
                                        BorderStroke(0.75.dp, if (c.isGlassSurface) c.glassTopHighlight else c.line),
                                        RoundedCornerShape(5.dp)
                                    )
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(c.brand),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = c.brandInk,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) c.brand else c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 5. Card surface (Translucent glass / Crisp solid)
            Text(
                text = "Card surface",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                PlumbCardSurface.entries.forEach { surface ->
                    val selected = surface == cardSurface
                    val isGlassOption = surface == PlumbCardSurface.TRANSLUCENT_GLASS
                    val optionInteraction = rememberPressInteractionSource()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .plumbPressScale(optionInteraction, pressedScale = 0.97f)
                            .clip(PlumbRadius.ControlShape)
                            .background(if (selected) c.glassNoteBg else c.glassField)
                            .border(
                                BorderStroke(
                                    if (selected) 1.5.dp else PlumbDimens.Border,
                                    if (selected) c.brand else c.line
                                ),
                                PlumbRadius.ControlShape
                            )
                            .clickable(
                                interactionSource = optionInteraction,
                                indication = LocalIndication.current
                            ) { onSelectCardSurface(surface) }
                            .padding(PlumbSpace.Sm)
                            .testTag("appearance_surface_${surface.name.lowercase(Locale.US)}"),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isGlassOption) Icons.Outlined.Layers else Icons.Outlined.Rectangle,
                                contentDescription = null,
                                tint = if (selected) c.brand else c.inkSecondary,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(c.brand),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = c.brandInk,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = surface.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isGlassOption) {
                                "Blurred translucent glass with hairline highlight"
                            } else {
                                "Opaque solid cards with crisp 1dp border"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceLivePreviewCard(
    backgroundStyle: PlumbBackgroundStyle,
    cardSurface: PlumbCardSurface,
    accentLabel: String
) {
    val c = PlumbTheme.colors
    val isGlass = cardSurface == PlumbCardSurface.TRANSLUCENT_GLASS
    val previewLayer = rememberGraphicsLayer()
    var cardOffset by remember { mutableStateOf(Offset.Zero) }
    val outerShape = PlumbRadius.CardShape
    val miniCardShape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(outerShape)
            .border(BorderStroke(PlumbDimens.Border, c.lineStrong.copy(alpha = 0.4f)), outerShape)
            .testTag("appearance_live_preview_card")
    ) {
        // Record live drawn background for mini glass blur
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    previewLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(previewLayer)
                }
        ) {
            PlumbBackgroundCanvas(
                style = backgroundStyle,
                isDark = c.isDark,
                brandColor = c.brand,
                modifier = Modifier.matchParentSize()
            )
        }

        // Mini sample card on top
        val miniBorderBrush = if (isGlass) {
            Brush.verticalGradient(listOf(c.glassTopHighlight, c.glassBorder, c.glassBottomEdge))
        } else {
            Brush.verticalGradient(listOf(c.line, c.line))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PlumbSpace.Md)
                .plumbOuterSoftShadow(
                    cornerRadius = 14.dp,
                    shadowColor = if (isGlass) c.glassShadow else Color.Black.copy(alpha = if (c.isDark) 0f else 0.06f),
                    isGlass = isGlass
                )
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) cardOffset = coords.positionInParent()
                }
                .clip(miniCardShape),
            propagateMinConstraints = true
        ) {
            if (isGlass) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val px = 16.dp.toPx().coerceAtLeast(1f)
                                renderEffect = BlurEffect(px, px, TileMode.Clamp)
                            }
                        }
                        .drawBehind {
                            drawContext.transform.translate(-cardOffset.x, -cardOffset.y)
                            drawLayer(previewLayer)
                        }
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isGlass) c.glassSurface else c.surface)
                    .border(PlumbDimens.Border, miniBorderBrush, miniCardShape)
                    .padding(PlumbSpace.Md),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Net balance · Live preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.inkSecondary
                    )
                    Box(
                        modifier = Modifier
                            .clip(PlumbRadius.PillShape)
                            .background(c.brand)
                            .padding(horizontal = PlumbSpace.Xs, vertical = 2.dp)
                    ) {
                        Text(
                            text = accentLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.brandInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "₹28,500",
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        color = c.ink
                    )
                    Text(
                        text = "${backgroundStyle.label} · ${cardSurface.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.brand
                    )
                }
            }
        }
    }
}
