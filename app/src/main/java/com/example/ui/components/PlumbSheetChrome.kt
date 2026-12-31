package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ConfigurePlumbOverlayWindowBlur
import com.example.ui.theme.LocalInPlumbOverlayWindow
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource

/**
 * Standard Plumb modal bottom sheet supporting Translucent glass (with OS backdrop blur on API 31+
 * and a luminous top highlight edge) and Crisp solid card surfaces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlumbModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    modifier: Modifier = Modifier,
    shape: Shape = PlumbRadius.SheetShape,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = PlumbTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        containerColor = if (c.isGlassSurface) c.glassSheet else c.surface,
        contentColor = c.ink,
        shape = shape,
        dragHandle = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (c.isGlassSurface) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(PlumbDimens.Border)
                            .background(c.glassTopHighlight)
                    )
                }
                BottomSheetDefaults.DragHandle(color = c.lineStrong.copy(alpha = 0.55f))
            }
        }
    ) {
        ConfigurePlumbOverlayWindowBlur(isGlass = c.isGlassSurface)
        CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
            content()
        }
    }
}

/**
 * Standard Plumb alert dialog supporting Translucent glass (with OS backdrop blur on API 31+,
 * hairline top-highlight border) and Crisp solid styling.
 */
@Composable
fun PlumbAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = PlumbRadius.SheetShape
) {
    val c = PlumbTheme.colors
    val borderBrush = if (c.isGlassSurface) {
        Brush.verticalGradient(listOf(c.glassTopHighlight, c.glassBorder, c.glassBottomEdge))
    } else {
        Brush.verticalGradient(listOf(c.line, c.line))
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfigurePlumbOverlayWindowBlur(isGlass = c.isGlassSurface)
            CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
                confirmButton()
            }
        },
        modifier = modifier.border(PlumbDimens.Border, borderBrush, shape),
        dismissButton = dismissButton?.let { btn ->
            {
                CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
                    btn()
                }
            }
        },
        icon = icon?.let { ic ->
            {
                CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
                    ic()
                }
            }
        },
        title = title?.let { t ->
            {
                CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
                    t()
                }
            }
        },
        text = text?.let { body ->
            {
                CompositionLocalProvider(LocalInPlumbOverlayWindow provides true) {
                    body()
                }
            }
        },
        shape = shape,
        containerColor = if (c.isGlassSurface) c.glassSheet else c.surface,
        titleContentColor = c.ink,
        textContentColor = c.inkSecondary,
        iconContentColor = c.brand
    )
}

/**
 * Standard header row for Plumb modal bottom sheets.
 */
@Composable
fun PlumbSheetHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    backTestTag: String? = null,
    onClose: (() -> Unit)? = null,
    closeTestTag: String? = null,
    subtitleTestTag: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(PlumbDimens.TouchTarget)
                    .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = backContentDescription,
                    tint = c.ink,
                    modifier = Modifier.size(PlumbIcon.Lg)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary,
                    modifier = if (subtitleTestTag != null) Modifier.testTag(subtitleTestTag) else Modifier
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
        if (onClose != null) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(PlumbDimens.TouchTarget)
                    .then(if (closeTestTag != null) Modifier.testTag(closeTestTag) else Modifier)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = c.inkSecondary,
                    modifier = Modifier.size(PlumbIcon.Md)
                )
            }
        }
    }
}

/**
 * Keyboard- and gesture-bar-safe container for modal bottom sheets.
 * Keeps the header pinned at top, scrolls the main content cleanly on short screens,
 * and pins any footer CTA above both the keyboard (imePadding) and system navigation bar.
 */
@Composable
fun PlumbSheetScaffold(
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    scrollableBody: Boolean = true,
    bodyContent: @Composable ColumnScope.() -> Unit
) {
    val c = PlumbTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Xs)
        ) {
            header()
        }
        HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

        if (scrollableBody) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Md)
                    .padding(bottom = if (footer == null) PlumbSpace.Md else PlumbSpace.Xxs),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                content = bodyContent
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                content = bodyContent
            )
        }

        if (footer != null) {
            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                content = footer
            )
        }
    }
}

/**
 * Unified segmented tab / mode bar using Plumb design tokens (12dp radius, 1dp border,
 * 4dp spacing, 40dp+ interactive touch target, smooth color animation & press scale).
 */
@Composable
fun <T> PlumbSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    itemTestTag: ((T) -> String)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val fieldColor = if (c.isGlassSurface) c.glassField else c.field
    val containerBorder = if (c.isGlassSurface) c.glassBorder else c.lineStrong.copy(alpha = 0.65f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PlumbRadius.ControlShape)
            .background(fieldColor)
            .border(BorderStroke(PlumbDimens.Border, containerBorder), PlumbRadius.ControlShape)
            .padding(PlumbSpace.Xxs),
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            val interaction = rememberPressInteractionSource()
            val bg by animateColorAsState(
                targetValue = if (selected) c.brand else Color.Transparent,
                animationSpec = PlumbMotion.microSpec(),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) c.brandInk else c.inkSecondary,
                animationSpec = PlumbMotion.microSpec(),
                label = "seg_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = PlumbDimens.CompactButtonHeight)
                    .plumbPressScale(interaction, pressedScale = 0.97f)
                    .clip(PlumbRadius.SmallShape)
                    .background(bg)
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = { onSelect(item) }
                    )
                    .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xs)
                    .then(if (itemTestTag != null) Modifier.testTag(itemTestTag(item)) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelFor(item),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Standard M3 OutlinedTextField colors matching Plumb's tokenized surfaces.
 */
@Composable
fun plumbOutlinedTextFieldColors(): TextFieldColors {
    val c = PlumbTheme.colors
    val fieldColor = if (c.isGlassSurface) c.glassField else c.field
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.brand,
        unfocusedBorderColor = c.lineStrong.copy(alpha = 0.7f),
        focusedContainerColor = fieldColor,
        unfocusedContainerColor = fieldColor,
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedLabelColor = c.brand,
        unfocusedLabelColor = c.inkSecondary,
        cursorColor = c.brand
    )
}
