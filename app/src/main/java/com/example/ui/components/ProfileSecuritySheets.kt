package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.PlumbLocalProfile
import com.example.data.ProfileAvatarColors
import com.example.data.ProfileLockMode
import com.example.data.ProfilePinHasher
import com.example.data.UserPersona
import com.example.ui.theme.PlumbAppBackground
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

@Composable
fun ProfileLockScreen(
    profile: PlumbLocalProfile,
    hasMultipleProfiles: Boolean,
    onVerifySecret: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onSwitchProfileClick: () -> Unit
) {
    val c = PlumbTheme.colors
    var input by remember(profile.id) { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val isPin = profile.lockMode == ProfileLockMode.PIN

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        PlumbAppBackground(modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(PlumbSpace.Xl),
            contentAlignment = Alignment.Center
        ) {
        PlumbCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PlumbSpace.Xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Md)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(PlumbRadius.PillShape)
                        .background(Color(profile.avatarColorHex)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked profile",
                        tint = Color.White,
                        modifier = Modifier.size(PlumbIcon.Lg)
                    )
                }

                Text(
                    text = "${profile.name} is locked",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.ink,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isPin) "Enter your profile PIN to continue." else "Enter your profile password to continue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        errorMsg = null
                        input = if (isPin) raw.filter { it.isDigit() }.take(8) else raw.take(64)
                    },
                    label = { Text(if (isPin) "Profile PIN" else "Profile Password") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showSecret) "Hide" else "Show",
                                tint = c.inkSecondary,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    },
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_lock_input")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.bad,
                        textAlign = TextAlign.Center
                    )
                }

                PlumbPrimaryButton(
                    text = "Unlock Profile",
                    onClick = {
                        if (onVerifySecret(input)) {
                            input = ""
                            errorMsg = null
                            onUnlocked()
                        } else {
                            errorMsg = if (isPin) "Incorrect PIN. Try again." else "Incorrect password. Try again."
                        }
                    },
                    enabled = input.length >= 4,
                    leadingIcon = Icons.Outlined.LockOpen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_lock_unlock_button")
                )

                if (hasMultipleProfiles) {
                    TextButton(
                        onClick = onSwitchProfileClick,
                        modifier = Modifier.testTag("profile_lock_switch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PeopleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(PlumbIcon.Sm),
                            tint = c.brand
                        )
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        Text("Switch to another profile", color = c.brand, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        }
    }
}

@Composable
fun ProfileUnlockDialog(
    profile: PlumbLocalProfile,
    reason: String,
    onVerifySecret: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val isPin = profile.lockMode == ProfileLockMode.PIN
    var secret by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    PlumbAlertDialog(
        onDismissRequest = onDismiss,
        shape = PlumbRadius.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(PlumbRadius.PillShape)
                        .background(Color(profile.avatarColorHex)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(PlumbIcon.Sm)
                    )
                }
                Text("Unlock ${profile.name}", style = MaterialTheme.typography.titleLarge, color = c.ink)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                Text(reason, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                OutlinedTextField(
                    value = secret,
                    onValueChange = { raw ->
                        errorMsg = null
                        secret = if (isPin) raw.filter { it.isDigit() }.take(8) else raw.take(64)
                    },
                    label = { Text(if (isPin) "PIN" else "Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_unlock_dialog_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", style = MaterialTheme.typography.bodySmall, color = c.bad)
                }
            }
        },
        confirmButton = {
            PlumbPrimaryButton(
                text = "Unlock",
                onClick = {
                    if (onVerifySecret(secret)) {
                        onSuccess()
                    } else {
                        errorMsg = if (isPin) "Incorrect PIN." else "Incorrect password."
                    }
                },
                enabled = secret.length >= 4,
                compact = true
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.inkSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSwitcherSheet(
    profiles: List<PlumbLocalProfile>,
    activeProfileId: String,
    onSelectProfile: (PlumbLocalProfile) -> Unit,
    onEditProfile: (PlumbLocalProfile) -> Unit,
    onAddProfile: () -> Unit,
    onLockActiveNow: (() -> Unit)?,
    onOpenSupabaseSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Profiles & Security",
                    subtitle = "Switch profiles, set PIN/password lock, or sync each profile to Supabase.",
                    onClose = onDismiss
                )
            },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    PlumbPrimaryButton(
                        text = "New Profile",
                        onClick = onAddProfile,
                        leadingIcon = Icons.Outlined.Add,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_profile_button")
                    )
                    if (onLockActiveNow != null) {
                        PlumbSecondaryButton(
                            text = "Lock Now",
                            onClick = onLockActiveNow,
                            leadingIcon = Icons.Outlined.Lock,
                            accent = true,
                            modifier = Modifier.testTag("lock_profile_now_button")
                        )
                    }
                }
                PlumbSecondaryButton(
                    text = "Supabase Cloud Sync & PC Web",
                    onClick = {
                        onDismiss()
                        onOpenSupabaseSync()
                    },
                    leadingIcon = Icons.Outlined.Security,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            profiles.forEach { profile ->
                val isActive = profile.id == activeProfileId
                PlumbCard(
                    onClick = {
                        if (!isActive) onSelectProfile(profile)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_row_${profile.id}"),
                    backgroundColor = if (isActive) c.noteBg else c.field,
                    borderColor = if (isActive) c.brand else c.line
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PlumbSpace.Md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(PlumbRadius.PillShape)
                                .background(Color(profile.avatarColorHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.name.firstOrNull()?.uppercase() ?: "P",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                                if (profile.isLocked) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = "Protected",
                                        tint = c.brand,
                                        modifier = Modifier.size(PlumbIcon.Sm)
                                    )
                                }
                                if (isActive) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = c.brandInk,
                                        modifier = Modifier
                                            .clip(PlumbRadius.PillShape)
                                            .background(c.brand)
                                            .padding(horizontal = PlumbSpace.Xs, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${profile.persona.title} · ${if (profile.isLocked) profile.lockMode.label else "Unlocked"} · Vault: ${profile.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }

                        IconButton(
                            onClick = { onEditProfile(profile) },
                            modifier = Modifier
                                .size(PlumbDimens.TouchTarget)
                                .testTag("edit_profile_${profile.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit ${profile.name}",
                                tint = c.inkSecondary,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditProfileSheet(
    existingProfile: PlumbLocalProfile?,
    canDelete: Boolean,
    onSaveNew: (
        name: String,
        colorHex: Long,
        persona: UserPersona,
        lockMode: ProfileLockMode,
        secret: String?,
        lockOnLaunch: Boolean
    ) -> Unit,
    onSaveEdit: (PlumbLocalProfile) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEdit = existingProfile != null

    var name by remember(existingProfile?.id) { mutableStateOf(existingProfile?.name ?: "") }
    var colorHex by remember(existingProfile?.id) {
        mutableStateOf(existingProfile?.avatarColorHex ?: ProfileAvatarColors.Palette.first())
    }
    var persona by remember(existingProfile?.id) {
        mutableStateOf(existingProfile?.persona ?: UserPersona.EVERYTHING)
    }
    var lockMode by remember(existingProfile?.id) {
        mutableStateOf(existingProfile?.lockMode ?: ProfileLockMode.NONE)
    }
    var lockOnLaunch by remember(existingProfile?.id) {
        mutableStateOf(existingProfile?.lockOnLaunch ?: true)
    }
    var currentSecret by remember { mutableStateOf("") }
    var newSecret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val hadLock = existingProfile?.isLocked == true
    val lockChanged = existingProfile == null ||
        lockMode != existingProfile.lockMode ||
        newSecret.isNotBlank()

    fun handleSave() {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            errorMsg = "Enter a profile name."
            return
        }

        if (existingProfile == null) {
            if (lockMode != ProfileLockMode.NONE) {
                if (newSecret.length < 4) {
                    errorMsg = if (lockMode == ProfileLockMode.PIN) "PIN must be 4–8 digits." else "Password must be at least 4 characters."
                    return
                }
                if (newSecret != confirmSecret) {
                    errorMsg = "Confirmation does not match."
                    return
                }
            }
            onSaveNew(
                cleanName,
                colorHex,
                persona,
                lockMode,
                newSecret.takeIf { lockMode != ProfileLockMode.NONE },
                lockOnLaunch
            )
            onDismiss()
        } else {
            val needsVerify = hadLock && (lockMode != existingProfile.lockMode || newSecret.isNotBlank())
            if (needsVerify && !ProfilePinHasher.verifySecret(currentSecret, existingProfile.lockSaltB64, existingProfile.lockHashB64)) {
                errorMsg = "Current PIN/password is incorrect."
                return
            }

            var nextSalt = existingProfile.lockSaltB64
            var nextHash = existingProfile.lockHashB64
            if (lockMode == ProfileLockMode.NONE) {
                nextSalt = null
                nextHash = null
            } else if (newSecret.isNotBlank() || !hadLock || lockMode != existingProfile.lockMode) {
                if (newSecret.length < 4) {
                    errorMsg = if (lockMode == ProfileLockMode.PIN) "PIN must be 4–8 digits." else "Password must be at least 4 characters."
                    return
                }
                if (newSecret != confirmSecret) {
                    errorMsg = "Confirmation does not match."
                    return
                }
                val pair = ProfilePinHasher.hashSecret(newSecret)
                nextSalt = pair.first
                nextHash = pair.second
            }

            onSaveEdit(
                existingProfile.copy(
                    name = cleanName,
                    avatarColorHex = colorHex,
                    persona = persona,
                    lockMode = lockMode,
                    lockSaltB64 = nextSalt,
                    lockHashB64 = nextHash,
                    lockOnLaunch = if (lockMode == ProfileLockMode.NONE) false else lockOnLaunch
                )
            )
            onDismiss()
        }
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = if (isEdit) "Edit Profile & Security" else "Create New Profile",
                    onClose = onDismiss
                )
            },
            footer = {
                if (errorMsg != null) {
                    Text(errorMsg ?: "", style = MaterialTheme.typography.bodySmall, color = c.bad)
                }
                PlumbPrimaryButton(
                    text = if (isEdit) "Save Profile" else "Create Profile",
                    onClick = ::handleSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_profile_button")
                )
                if (isEdit && canDelete) {
                    PlumbSecondaryButton(
                        text = "Delete Profile",
                        onClick = {
                            if (hadLock && !ProfilePinHasher.verifySecret(currentSecret, existingProfile.lockSaltB64, existingProfile.lockHashB64)) {
                                errorMsg = "Enter current PIN/password above to delete this profile."
                                return@PlumbSecondaryButton
                            }
                            onDelete(existingProfile.id)
                            onDismiss()
                        },
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        destructive = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32); errorMsg = null },
                label = { Text("Profile name (e.g., Personal, Home, Work)") },
                singleLine = true,
                shape = PlumbRadius.ControlShape,
                colors = plumbOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            Text("Avatar color", style = MaterialTheme.typography.titleSmall, color = c.ink)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                ProfileAvatarColors.Palette.forEach { hex ->
                    val sel = hex == colorHex
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(PlumbRadius.PillShape)
                            .background(Color(hex))
                            .border(
                                BorderStroke(if (sel) 2.dp else PlumbDimens.Border, if (sel) c.ink else c.line),
                                PlumbRadius.PillShape
                            )
                            .clickable { colorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sel) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }
                }
            }

            Text("Default feature preset", style = MaterialTheme.typography.titleSmall, color = c.ink)
            PlumbChipFlowRow(
                modifier = Modifier.testTag("profile_preset_chips")
            ) {
                UserPersona.entries.forEach { p ->
                    PlumbChip(
                        label = p.title,
                        selected = p == persona,
                        onClick = { persona = p }
                    )
                }
            }

            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

            Text(
                text = "PIN / Password Security",
                style = MaterialTheme.typography.titleSmall,
                color = c.ink
            )
            Text(
                text = "Protected locally with salted PBKDF2-HMAC-SHA256 hashing. Required when switching profiles or opening the app.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
            )

            PlumbSegmentedControl(
                items = ProfileLockMode.entries,
                selectedItem = lockMode,
                labelFor = { it.label },
                onSelect = { mode ->
                    lockMode = mode
                    newSecret = ""
                    confirmSecret = ""
                    errorMsg = null
                },
                itemTestTag = { "lock_mode_${it.key}" }
            )

            if (hadLock && lockChanged) {
                val existingIsPin = existingProfile.lockMode == ProfileLockMode.PIN
                OutlinedTextField(
                    value = currentSecret,
                    onValueChange = { raw ->
                        errorMsg = null
                        currentSecret = if (existingIsPin) {
                            raw.filter { it.isDigit() }.take(8)
                        } else {
                            raw.take(64)
                        }
                    },
                    label = {
                        Text(
                            if (existingIsPin) "Current PIN (required to change/remove)"
                            else "Current Password (required to change/remove)"
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (existingIsPin) {
                            KeyboardType.NumberPassword
                        } else {
                            KeyboardType.Password
                        }
                    ),
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (lockMode != ProfileLockMode.NONE) {
                val isPin = lockMode == ProfileLockMode.PIN
                val existingLockMode = existingProfile?.lockMode
                OutlinedTextField(
                    value = newSecret,
                    onValueChange = { raw ->
                        errorMsg = null
                        newSecret = if (isPin) raw.filter { it.isDigit() }.take(8) else raw.take(64)
                    },
                    label = {
                        Text(
                            if (hadLock && existingLockMode == lockMode) {
                                if (isPin) "New PIN (leave blank to keep existing)" else "New Password (leave blank to keep existing)"
                            } else {
                                if (isPin) "Set 4–8 digit PIN" else "Set Password (min 4 characters)"
                            }
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    shape = PlumbRadius.ControlShape,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_new_secret_input")
                )

                if (newSecret.isNotBlank() || !hadLock || existingLockMode != lockMode) {
                    OutlinedTextField(
                        value = confirmSecret,
                        onValueChange = { raw ->
                            errorMsg = null
                            confirmSecret = if (isPin) raw.filter { it.isDigit() }.take(8) else raw.take(64)
                        },
                        label = { Text(if (isPin) "Confirm PIN" else "Confirm Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        shape = PlumbRadius.ControlShape,
                        colors = plumbOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_confirm_secret_input")
                    )
                }

                PlumbCard(modifier = Modifier.fillMaxWidth()) {
                    PlumbSwitchRow(
                        title = "Require on app open",
                        subtitle = "Lock this profile automatically when Plumb launches.",
                        checked = lockOnLaunch,
                        onCheckedChange = { lockOnLaunch = it }
                    )
                }
            }
        }
    }
}
