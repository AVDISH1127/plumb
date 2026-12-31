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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.UserPersona
import com.example.data.isEnabled
import com.example.data.resolvePersonaToggles
import com.example.data.withToggle
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonaOnboardingSheet(
    currentPersona: UserPersona,
    currentToggles: FeatureToggles,
    isFirstLaunchSetup: Boolean,
    onApplyPersona: (UserPersona, FeatureToggles) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPersona by remember(currentPersona) { mutableStateOf(currentPersona) }
    var customToggles by remember(currentToggles) { mutableStateOf(currentToggles) }
    var showCustomModulePicker by remember { mutableStateOf(false) }

    val activeToggles = resolvePersonaToggles(selectedPersona, customToggles)

    PlumbModalBottomSheet(
        onDismissRequest = {
            if (showCustomModulePicker) {
                showCustomModulePicker = false
            } else if (isFirstLaunchSetup) {
                onApplyPersona(selectedPersona, activeToggles)
            } else {
                onDismiss()
            }
        },
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        if (showCustomModulePicker) {
            CustomNeedsModulePickerContent(
                initialToggles = customToggles,
                onSave = { savedToggles ->
                    customToggles = savedToggles
                    selectedPersona = UserPersona.CUSTOM
                    showCustomModulePicker = false
                    onApplyPersona(UserPersona.CUSTOM, savedToggles)
                },
                onCancel = {
                    showCustomModulePicker = false
                }
            )
        } else {
            PlumbSheetScaffold(
                header = {
                    PlumbSheetHeader(
                        title = if (isFirstLaunchSetup) "Personalize your Plumb" else "Choose your profile type",
                        subtitle = "Tell us how you manage money and we'll allot only the features you actually need.",
                        onClose = if (!isFirstLaunchSetup) onDismiss else null
                    )
                },
                footer = {
                    PlumbPrimaryButton(
                        text = if (selectedPersona == UserPersona.CUSTOM) {
                            "Choose Custom Modules (${customToggles.enabledCount} of ${FeatureToggles.TOTAL_FEATURES})"
                        } else {
                            "Continue as ${selectedPersona.title} (${activeToggles.enabledCount} modules)"
                        },
                        onClick = {
                            if (selectedPersona == UserPersona.CUSTOM) {
                                showCustomModulePicker = true
                            } else {
                                onApplyPersona(selectedPersona, activeToggles)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_confirm_button")
                    )
                    Text(
                        text = "You can switch profile types or toggle any individual feature anytime in Settings.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }
            ) {
                UserPersona.entries.forEach { persona ->
                    val isSelected = selectedPersona == persona
                    val isCustom = persona == UserPersona.CUSTOM
                    val icon = personaIcon(persona)
                    val borderColor = if (isSelected) c.brand else c.line
                    val bgColor = if (isSelected) c.noteBg else c.field

                    PlumbCard(
                        onClick = {
                            selectedPersona = persona
                            if (isCustom) {
                                showCustomModulePicker = true
                            } else {
                                customToggles = persona.defaultToggles
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_option_${persona.id}"),
                        backgroundColor = bgColor,
                        borderColor = borderColor
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(PlumbRadius.PillShape)
                                    .background(if (isSelected) c.brand else c.surface)
                                    .border(
                                        BorderStroke(PlumbDimens.Border, if (isSelected) c.brand else c.line),
                                        PlumbRadius.PillShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) c.brandInk else c.brand,
                                    modifier = Modifier.size(PlumbIcon.Md)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = persona.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = c.brand,
                                                modifier = Modifier.size(PlumbIcon.Md)
                                            )
                                        }
                                        if (isCustom) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                contentDescription = "Choose custom modules",
                                                tint = c.brand,
                                                modifier = Modifier.size(PlumbIcon.Md)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = persona.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
                                Text(
                                    text = if (isCustom) {
                                        "Pick your own modules (${customToggles.enabledCount} of ${FeatureToggles.TOTAL_FEATURES} selected)"
                                    } else {
                                        persona.highlightTag
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.brand
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomNeedsModulePickerContent(
    initialToggles: FeatureToggles,
    onSave: (FeatureToggles) -> Unit,
    onCancel: () -> Unit
) {
    val c = PlumbTheme.colors
    var draftToggles by remember(initialToggles) { mutableStateOf(initialToggles) }

    PlumbSheetScaffold(
        modifier = Modifier.testTag("custom_module_picker_sheet"),
        scrollableBody = false,
        header = {
            PlumbSheetHeader(
                title = "Custom Needs",
                subtitle = "${draftToggles.enabledCount} of ${FeatureToggles.TOTAL_FEATURES} modules active",
                subtitleTestTag = "custom_modules_active_count",
                onBack = onCancel,
                backContentDescription = "Back to profile types",
                backTestTag = "custom_modules_back_button"
            )
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbSecondaryButton(
                    text = "Cancel",
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_modules_cancel_button")
                )
                PlumbPrimaryButton(
                    text = "Save",
                    onClick = { onSave(draftToggles) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_modules_save_button")
                )
            }
        }
    ) {
        PlumbCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("persona_custom_checklist")
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(
                    items = FeatureKey.entries,
                    key = { _, key -> key.prefKey }
                ) { idx, key ->
                    val enabled = draftToggles.isEnabled(key)
                    PlumbSwitchRow(
                        title = key.title,
                        subtitle = key.description,
                        checked = enabled,
                        onCheckedChange = { checked ->
                            draftToggles = draftToggles.withToggle(key, checked)
                        },
                        switchTestTag = "persona_custom_${key.prefKey}",
                        showDivider = idx < FeatureKey.entries.lastIndex,
                        modifier = Modifier.testTag("custom_module_row_${key.prefKey}")
                    )
                }
            }
        }
    }
}

private fun personaIcon(persona: UserPersona): ImageVector = when (persona) {
    UserPersona.HOMEMAKER -> Icons.Outlined.Home
    UserPersona.SALARIED -> Icons.Outlined.WorkOutline
    UserPersona.STUDENT -> Icons.Outlined.School
    UserPersona.FREELANCER -> Icons.Outlined.BusinessCenter
    UserPersona.EVERYTHING -> Icons.Outlined.AutoAwesome
    UserPersona.CUSTOM -> Icons.Outlined.Tune
}
