package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource

/**
 * Standard section header: title (+ optional subtitle) on the left,
 * single concise text action on the right.
 */
@Composable
fun PlumbSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
            }
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
            trailingContent()
        } else if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
            val actionInteraction = rememberPressInteractionSource()
            Box(
                modifier = Modifier
                    .plumbPressScale(actionInteraction, pressedScale = 0.96f)
                    .clip(PlumbRadius.ControlShape)
                    .background(c.brand.copy(alpha = 0.08f))
                    .clickable(
                        interactionSource = actionInteraction,
                        indication = LocalIndication.current,
                        onClick = onActionClick
                    )
                    .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xs),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.brand,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = c.brand,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Standard list row for cards and grouped lists: consistent 16dp horizontal padding,
 * 48dp+ touch target, aligned leading/trailing slots, and optional inset divider.
 */
@Composable
fun PlumbListRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val rowInteraction = rememberPressInteractionSource()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(
                    if (onClick != null) {
                        Modifier
                            .plumbPressScale(rowInteraction, pressedScale = 0.985f)
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = LocalIndication.current,
                                onClick = onClick
                            )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
        ) {
            if (leading != null) {
                leading()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = PlumbDimens.Border,
                color = c.line,
                modifier = Modifier.padding(horizontal = PlumbSpace.Md)
            )
        }
    }
}

/**
 * Standard switch row used across Settings, Notifications, and Module pickers.
 */
@Composable
fun PlumbSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null,
    showDivider: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) c.ink else c.inkSecondary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(PlumbSpace.Sm))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.brandInk,
                    checkedTrackColor = c.brand
                ),
                modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = PlumbDimens.Border,
                color = c.line,
                modifier = Modifier.padding(horizontal = PlumbSpace.Md)
            )
        }
    }
}

/**
 * Single chip / pill component used for filters, quick tools, currencies, languages, and tags.
 */
@Composable
fun PlumbChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    subtle: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val interactionSource = rememberPressInteractionSource()
    val targetBg = when {
        selected -> c.brand
        subtle -> if (c.isGlassSurface) c.glassSurface else c.surface
        else -> if (c.isGlassSurface) c.glassField else c.field
    }
    val targetBorder = when {
        selected -> c.brand
        c.isGlassSurface -> c.glassBorder
        else -> c.lineStrong.copy(alpha = 0.55f)
    }
    val targetFg = if (selected) c.brandInk else c.ink

    val bg by animateColorAsState(targetBg, animationSpec = PlumbMotion.microSpec(), label = "chip_bg")
    val borderColor by animateColorAsState(targetBorder, animationSpec = PlumbMotion.microSpec(), label = "chip_border")
    val fg by animateColorAsState(targetFg, animationSpec = PlumbMotion.microSpec(), label = "chip_fg")

    Row(
        modifier = modifier
            .plumbPressScale(interactionSource, pressedScale = 0.96f)
            .clip(PlumbRadius.PillShape)
            .background(bg)
            .border(BorderStroke(PlumbDimens.Border, borderColor), PlumbRadius.PillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) c.brandInk else c.brand,
                modifier = Modifier.size(PlumbIcon.Sm)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Wrapping chip row using the 8dp spacing token (PlumbSpace.Xs) both horizontally and vertically,
 * animating height smoothly when chip selection or content causes lines to reflow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlumbChipFlowRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = PlumbMotion.fastSpec()),
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
    ) {
        content()
    }
}

/**
 * Labelled wrapping chip group for keeping multi-faceted filter or preference rows scannable
 * instead of one long wrap.
 */
@Composable
fun PlumbLabeledChipGroup(
    label: String,
    modifier: Modifier = Modifier,
    labelTestTag: String? = null,
    flowTestTag: String? = null,
    content: @Composable () -> Unit
) {
    val c = PlumbTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.inkSecondary,
            modifier = if (labelTestTag != null) Modifier.testTag(labelTestTag) else Modifier
        )
        PlumbChipFlowRow(
            modifier = if (flowTestTag != null) Modifier.testTag(flowTestTag) else Modifier,
            content = content
        )
    }
}

/**
 * Standard primary filled CTA button in Plumb Teal.
 */
@Composable
fun PlumbPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    destructive: Boolean = false,
    compact: Boolean = false
) {
    val c = PlumbTheme.colors
    val interactionSource = rememberPressInteractionSource()
    val container = if (destructive) c.bad else c.brand
    val content = if (destructive) c.badInk else c.brandInk
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = PlumbRadius.ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content
        ),
        contentPadding = if (compact) {
            PaddingValues(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
        } else {
            PaddingValues(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm)
        },
        modifier = modifier
            .plumbPressScale(interactionSource, pressedScale = 0.975f, enabled = enabled)
            .height(if (compact) PlumbDimens.CompactButtonHeight else PlumbDimens.ButtonHeight)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(PlumbIcon.Sm)
            )
            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
        }
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Standard secondary outlined button.
 */
@Composable
fun PlumbSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    accent: Boolean = false,
    destructive: Boolean = false,
    compact: Boolean = false
) {
    val c = PlumbTheme.colors
    val interactionSource = rememberPressInteractionSource()
    val fg: Color = when {
        destructive -> c.bad
        accent -> c.brand
        else -> c.ink
    }
    val borderColor: Color = when {
        destructive -> c.bad.copy(alpha = 0.7f)
        accent -> c.brand
        else -> c.lineStrong.copy(alpha = 0.7f)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = PlumbRadius.ControlShape,
        border = BorderStroke(PlumbDimens.Border, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
        contentPadding = if (compact) {
            PaddingValues(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
        } else {
            PaddingValues(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm)
        },
        modifier = modifier
            .plumbPressScale(interactionSource, pressedScale = 0.975f, enabled = enabled)
            .height(if (compact) PlumbDimens.CompactButtonHeight else PlumbDimens.ButtonHeight)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(PlumbIcon.Sm)
            )
            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
        }
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(PlumbSpace.Xxs))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(PlumbIcon.Sm)
            )
        }
    }
}

/**
 * Standard empty state card: icon emblem, short title, clear explanation, and one clear action.
 */
@Composable
fun PlumbEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    PlumbCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PlumbSpace.Xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(PlumbRadius.PillShape)
                    .background(c.noteBg)
                    .border(BorderStroke(PlumbDimens.Border, c.noteLine), PlumbRadius.PillShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.brand,
                    modifier = Modifier.size(PlumbIcon.Lg)
                )
            }
            Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(PlumbSpace.Xs))
                PlumbPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    compact = true,
                    modifier = Modifier.testTag("empty_state_action")
                )
            }
        }
    }
}
