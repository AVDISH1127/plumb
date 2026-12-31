package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PlumbReleaseCatalog
import com.example.data.PlumbReleaseEntry
import com.example.data.ReleaseIconKind
import com.example.ui.theme.IbmPlexSerifFontFamily
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

internal fun ReleaseIconKind.toVector(): ImageVector = when (this) {
    ReleaseIconKind.MOTION -> Icons.Outlined.AutoAwesome
    ReleaseIconKind.HAPTICS -> Icons.Outlined.Vibration
    ReleaseIconKind.RELEASE_NOTES -> Icons.Outlined.NewReleases
    ReleaseIconKind.CLOUD_SYNC -> Icons.Outlined.CloudSync
    ReleaseIconKind.SHIELD -> Icons.Outlined.Shield
    ReleaseIconKind.WALLET -> Icons.Outlined.Wallet
    ReleaseIconKind.IMPORT -> Icons.Outlined.Description
    ReleaseIconKind.ANALYTICS -> Icons.Outlined.BarChart
}

/**
 * Reusable scannable release history cards used by both the upgrade What's New modal
 * and Settings -> About -> What's New.
 */
@Composable
fun PlumbReleaseHistoryList(
    currentVersionCode: Int,
    modifier: Modifier = Modifier,
    entries: List<PlumbReleaseEntry> = PlumbReleaseCatalog.entries
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
    ) {
        entries.forEach { entry ->
            PlumbReleaseCard(
                entry = entry,
                isLatest = entry.versionCode == currentVersionCode || entry.isCurrent
            )
        }
    }
}

@Composable
private fun PlumbReleaseCard(
    entry: PlumbReleaseEntry,
    isLatest: Boolean
) {
    val c = PlumbTheme.colors
    PlumbCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("release_card_v${entry.versionCode}"),
        backgroundColor = if (isLatest) c.noteBg else c.surface,
        borderColor = if (isLatest) c.noteLine else c.line,
        cornerRadius = PlumbRadius.Card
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Text(
                        text = entry.versionLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    if (isLatest) {
                        Box(
                            modifier = Modifier
                                .clip(PlumbRadius.PillShape)
                                .background(c.brand.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brand
                            )
                        }
                    }
                }
                Text(
                    text = entry.releaseDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkSecondary
                )
            }

            Text(
                text = entry.headline,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = c.ink
            )

            entry.highlights.forEach { item ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isLatest) c.brand.copy(alpha = 0.12f) else c.field),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon.toVector(),
                            contentDescription = null,
                            tint = c.brand,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Elegant once-per-upgrade What's New dialog displaying scannable release cards
 * with easy close/dismiss controls. Makes zero changes to user accounts or ledger data.
 */
@Composable
fun PlumbWhatsNewModal(
    currentVersionCode: Int,
    onDismiss: () -> Unit,
    entries: List<PlumbReleaseEntry> = PlumbReleaseCatalog.entries
) {
    val c = PlumbTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Lg)
                .heightIn(max = 620.dp)
                .border(BorderStroke(PlumbDimens.Border, c.lineStrong.copy(alpha = 0.6f)), PlumbRadius.CardShape)
                .testTag("whats_new_modal"),
            shape = PlumbRadius.CardShape,
            color = c.surface,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = PlumbSpace.Md, end = PlumbSpace.Xs, top = PlumbSpace.Md, bottom = PlumbSpace.Sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        PlumbLogoMark(modifier = Modifier.size(34.dp))
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        Column {
                            Text(
                                text = "What's New in Plumb",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = IbmPlexSerifFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = c.ink
                            )
                            Text(
                                text = "Updated to Build $currentVersionCode · your data is untouched",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("whats_new_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close What's New",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    }
                }

                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

                // Scrollable release cards
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(PlumbSpace.Md)
                ) {
                    PlumbReleaseHistoryList(
                        currentVersionCode = currentVersionCode,
                        entries = entries
                    )
                }

                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

                // Footer CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(PlumbSpace.Md)
                ) {
                    PlumbPrimaryButton(
                        text = "Got it",
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whats_new_dismiss_button")
                    )
                }
            }
        }
    }
}
