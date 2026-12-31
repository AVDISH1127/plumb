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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DISABLED_MODULE_MESSAGE
import com.example.data.FeatureKey
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisabledModuleSheet(
    featureKey: FeatureKey,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PlumbSpace.Xl)
                .padding(bottom = 28.dp)
                .testTag("disabled_module_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.noteBg)
                    .border(BorderStroke(PlumbDimens.Border, c.noteLine), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = c.brand,
                    modifier = Modifier.size(PlumbIcon.Lg)
                )
            }

            Text(
                text = featureKey.title,
                style = MaterialTheme.typography.headlineSmall,
                color = c.ink,
                textAlign = TextAlign.Center
            )

            Text(
                text = DISABLED_MODULE_MESSAGE,
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("disabled_module_message")
            )

            Spacer(modifier = Modifier.height(PlumbSpace.Xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                PlumbSecondaryButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disabled_module_close")
                )
                PlumbPrimaryButton(
                    text = "Open Settings",
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disabled_module_open_settings")
                )
            }
        }
    }
}
