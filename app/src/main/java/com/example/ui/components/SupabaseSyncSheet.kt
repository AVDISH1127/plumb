package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlumbLocalProfile
import com.example.domain.EncryptedShareResult
import com.example.domain.PLUMB_PC_WEB_URL
import com.example.domain.QrCodeEncoder
import com.example.domain.SupabaseSession
import com.example.domain.SyncHistoryEntry
import com.example.domain.SyncStatus
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

enum class SupabaseSheetTab(val label: String) {
    CLOUD_SYNC("Cloud Sync"),
    PC_WEB("PC Web"),
    HISTORY("History")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupabaseSyncSheet(
    initialTab: SupabaseSheetTab,
    isSupabaseConfigured: Boolean,
    supabaseUrl: String,
    defaultEmail: String?,
    vaultProfileSlot: String,
    session: SupabaseSession?,
    activeProfile: PlumbLocalProfile,
    lastRev: Long,
    isSyncing: Boolean,
    lastError: String?,
    syncHistory: List<SyncHistoryEntry>,
    lastShareResult: EncryptedShareResult?,
    onLinkWithGoogle: () -> Unit,
    onOpenSupabaseProviders: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String) -> Unit,
    onSendMagicLink: (String) -> Unit,
    onSupabaseSignOut: () -> Unit,
    onSyncNow: (e2eePassphrase: String?) -> Unit,
    onOpenPcWeb: () -> Unit,
    onCopyPcWebUrl: () -> Unit,
    onSharePcWebUrl: () -> Unit,
    onGenerateShareCode: (passphrase: String) -> Unit,
    onReceiveShareCode: (codeOrUrl: String, passphrase: String) -> Unit,
    onCopyText: (String, String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    var emailInput by remember { mutableStateOf(session?.email ?: defaultEmail.orEmpty()) }
    var passwordInput by remember { mutableStateOf("") }
    var e2eePass by remember { mutableStateOf("") }
    var showWebQr by remember { mutableStateOf(false) }

    var sendSharePass by remember { mutableStateOf("") }
    var recvCodeInput by remember { mutableStateOf("") }
    var recvPassInput by remember { mutableStateOf("") }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Supabase Sync & PC Web",
                    subtitle = "Sync ${activeProfile.name} with Plumb Web on PC",
                    onClose = onDismiss
                )
            },
            footer = if (activeTab == SupabaseSheetTab.CLOUD_SYNC && session != null) {
                {
                    if (isSyncing) {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = PlumbRadius.ControlShape,
                            colors = ButtonDefaults.buttonColors(containerColor = c.brand, contentColor = c.brandInk),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(PlumbDimens.ButtonHeight)
                                .testTag("supabase_sync_now_button")
                        ) {
                            PlumbFinanceLoader(
                                variant = PlumbLoaderVariant.CLOUD_SYNC,
                                size = PlumbLoaderSize.Inline,
                                tint = c.brandInk,
                                secondaryTint = c.brandInk.copy(alpha = 0.55f),
                                contentDescription = "Syncing with Supabase"
                            )
                            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                            Text("Syncing with Supabase…", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        PlumbPrimaryButton(
                            text = "Sync Now (PC ↔ Android)",
                            leadingIcon = Icons.Outlined.Sync,
                            enabled = isSupabaseConfigured,
                            onClick = { onSyncNow(e2eePass.takeIf { it.isNotBlank() }) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_sync_now_button")
                        )
                    }
                }
            } else {
                null
            }
        ) {
            // 3-tab selector
            PlumbSegmentedControl(
                items = SupabaseSheetTab.entries,
                selectedItem = activeTab,
                labelFor = { tab ->
                    val suffix = if (tab == SupabaseSheetTab.HISTORY && syncHistory.isNotEmpty()) {
                        " (${syncHistory.size})"
                    } else ""
                    tab.label + suffix
                },
                onSelect = { activeTab = it },
                itemTestTag = { "supabase_tab_${it.name.lowercase()}" }
            )

            when (activeTab) {
                SupabaseSheetTab.CLOUD_SYNC -> {
                    // Status card
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card,
                        backgroundColor = if (session != null) c.noteBg else c.field,
                        borderColor = if (session != null) c.noteLine else c.line
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (session != null) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
                                        contentDescription = null,
                                        tint = if (session != null) c.good else c.brand,
                                        modifier = Modifier.size(PlumbIcon.Md)
                                    )
                                    Text(
                                        text = session?.email ?: "Supabase Cloud Vault",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = when {
                                        !isSupabaseConfigured -> "Key needed"
                                        isSyncing -> "Syncing…"
                                        session != null -> "Connected"
                                        else -> "Signed out"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = when {
                                        !isSupabaseConfigured -> c.warn
                                        session != null -> c.good
                                        else -> c.inkSecondary
                                    }
                                )
                            }
                            Text(
                                text = "Table: public.plumb_vault · Slot: $vaultProfileSlot · Rev #$lastRev",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                            if (!isSupabaseConfigured) {
                                Text(
                                    text = "Configure SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in your local .env file and rebuild to activate live Supabase sync.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.warn
                                )
                            }
                            if (!lastError.isNullOrBlank()) {
                                val audienceClientId = remember(lastError) {
                                    Regex("""Unacceptable audience in id_token:\s*\[([^\]]+)]""", RegexOption.IGNORE_CASE)
                                        .find(lastError)
                                        ?.groupValues
                                        ?.getOrNull(1)
                                        ?.trim()
                                }
                                if (!audienceClientId.isNullOrBlank()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                                        Text(
                                            text = "One-time Supabase Google setup needed",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.bad
                                        )
                                        Text(
                                            text = "Add this Android Client ID in Supabase -> Sign In / Providers -> Supabase Auth -> Google -> Client IDs (after a comma, keeping your Web Client ID). Or sign in with Email & Password below.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.inkSecondary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                        ) {
                                            PlumbSecondaryButton(
                                                text = "Copy Client ID",
                                                leadingIcon = Icons.Outlined.ContentCopy,
                                                compact = true,
                                                onClick = {
                                                    onCopyText(audienceClientId, "Android Client ID copied — paste into Supabase Google Client IDs.")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("supabase_copy_client_id_button")
                                            )
                                            PlumbPrimaryButton(
                                                text = "Open Supabase",
                                                leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                                compact = true,
                                                onClick = onOpenSupabaseProviders,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("supabase_open_providers_button")
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = lastError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.bad
                                    )
                                }
                            }
                        }
                    }

                    if (session != null) {
                        OutlinedTextField(
                            value = e2eePass,
                            onValueChange = { e2eePass = it },
                            label = { Text("Optional E2EE passphrase (AES-256-GCM)") },
                            placeholder = { Text("Leave blank unless set on PC Web") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = c.inkSecondary,
                                    modifier = Modifier.size(PlumbIcon.Md)
                                )
                            },
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        PlumbSecondaryButton(
                            text = "Sign Out of Supabase",
                            enabled = !isSyncing,
                            onClick = onSupabaseSignOut,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        PlumbPrimaryButton(
                            text = "Link with Google Sign-In",
                            leadingIcon = Icons.Outlined.VerifiedUser,
                            enabled = !isSyncing && isSupabaseConfigured,
                            onClick = onLinkWithGoogle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_link_google_button")
                        )

                        Text(
                            text = "Or sign in with the same email you use on Plumb Web:",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_email_input")
                        )

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_password_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            PlumbPrimaryButton(
                                text = "Sign In",
                                enabled = !isSyncing && isSupabaseConfigured && emailInput.contains("@") && passwordInput.length >= 6,
                                onClick = { onEmailSignIn(emailInput, passwordInput) },
                                modifier = Modifier.weight(1f)
                            )

                            PlumbSecondaryButton(
                                text = "Sign Up",
                                enabled = !isSyncing && isSupabaseConfigured && emailInput.contains("@") && passwordInput.length >= 6,
                                onClick = { onEmailSignUp(emailInput, passwordInput) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        TextButton(
                            onClick = { onSendMagicLink(emailInput) },
                            enabled = !isSyncing && isSupabaseConfigured && emailInput.contains("@"),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Send Magic Sign-In Link to Email",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.brand
                            )
                        }
                    }
                }

                SupabaseSheetTab.PC_WEB -> {
                    // PC Web Link Card
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card,
                        backgroundColor = c.noteBg,
                        borderColor = c.noteLine
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                            ) {
                                Icon(
                                    Icons.Outlined.Computer,
                                    contentDescription = null,
                                    tint = c.brand,
                                    modifier = Modifier.size(PlumbIcon.Lg)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Plumb Web for PC",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.ink
                                    )
                                    Text(
                                        text = PLUMB_PC_WEB_URL,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.brand,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "Open Plumb on your desktop browser and sign in with the same Supabase / Google account to keep PC and Android synced.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                PlumbPrimaryButton(
                                    text = "Open Web",
                                    leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                    compact = true,
                                    onClick = onOpenPcWeb,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_pc_web_button")
                                )
                                PlumbSecondaryButton(
                                    text = "Copy",
                                    leadingIcon = Icons.Outlined.ContentCopy,
                                    compact = true,
                                    onClick = onCopyPcWebUrl,
                                    modifier = Modifier.testTag("copy_pc_web_button")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                PlumbSecondaryButton(
                                    text = "Send Link to PC",
                                    leadingIcon = Icons.Outlined.Share,
                                    compact = true,
                                    onClick = onSharePcWebUrl,
                                    modifier = Modifier.weight(1f)
                                )
                                PlumbSecondaryButton(
                                    text = if (showWebQr) "Hide QR" else "Show QR",
                                    leadingIcon = Icons.Outlined.QrCode2,
                                    compact = true,
                                    onClick = { showWebQr = !showWebQr },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (showWebQr) {
                                val qrMatrix = remember {
                                    QrCodeEncoder.encode(PLUMB_PC_WEB_URL)
                                }
                                if (qrMatrix != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = PlumbSpace.Xs),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(PlumbRadius.CardShape)
                                                .background(Color.White)
                                                .border(BorderStroke(PlumbDimens.Border, c.line), PlumbRadius.CardShape)
                                                .padding(PlumbSpace.Md)
                                        ) {
                                            Canvas(modifier = Modifier.size(180.dp)) {
                                                val n = qrMatrix.size
                                                if (n > 0) {
                                                    val cell = size.width / n
                                                    for (r in 0 until n) {
                                                        for (col in 0 until n) {
                                                            if (qrMatrix[r][col]) {
                                                                drawRect(
                                                                    color = Color.Black,
                                                                    topLeft = Offset(col * cell, r * cell),
                                                                    size = Size(cell + 0.5f, cell + 0.5f)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

                    // 24h Encrypted Share Code (public.plumb_vault, profile_id = 'share:' + CODE)
                    Text(
                        text = "24h Encrypted PC ↔ Mobile Transfer",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Text(
                        text = "Uses public.plumb_shares (24h expiry, exact-code RPC lookup) with AES-256-GCM encryption so you can push or pull a profile snapshot in seconds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )

                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Text("Send to PC Web", style = MaterialTheme.typography.titleSmall, color = c.ink)
                            OutlinedTextField(
                                value = sendSharePass,
                                onValueChange = { sendSharePass = it },
                                label = { Text("Temporary passphrase (min 8 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            PlumbPrimaryButton(
                                text = if (session == null) "Sign in to Supabase first" else "Generate 24h Share Code",
                                enabled = !isSyncing && session != null && sendSharePass.trim().length >= 8,
                                compact = true,
                                onClick = { onGenerateShareCode(sendSharePass) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (lastShareResult != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(PlumbRadius.ControlShape)
                                        .background(c.noteBg)
                                        .border(BorderStroke(PlumbDimens.Border, c.noteLine), PlumbRadius.ControlShape)
                                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Code: ${lastShareResult.code}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.brand
                                        )
                                        Text(
                                            text = lastShareResult.directWebUrl,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCopyText(lastShareResult.code, "Share code copied.") },
                                        modifier = Modifier.size(PlumbDimens.TouchTarget)
                                    ) {
                                        Icon(
                                            Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy share code",
                                            tint = c.brand,
                                            modifier = Modifier.size(PlumbIcon.Md)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Text("Receive from PC Web", style = MaterialTheme.typography.titleSmall, color = c.ink)
                            OutlinedTextField(
                                value = recvCodeInput,
                                onValueChange = { recvCodeInput = it },
                                label = { Text("8-char share code or ?shareCode= link") },
                                singleLine = true,
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = recvPassInput,
                                onValueChange = { recvPassInput = it },
                                label = { Text("Sender passphrase (min 8 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = PlumbRadius.ControlShape,
                                colors = plumbOutlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            PlumbSecondaryButton(
                                text = "Decrypt & Merge Snapshot",
                                enabled = !isSyncing && session != null && recvCodeInput.trim().length >= 6 && recvPassInput.trim().length >= 8,
                                compact = true,
                                onClick = { onReceiveShareCode(recvCodeInput, recvPassInput) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                SupabaseSheetTab.HISTORY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Icon(
                                Icons.Outlined.History,
                                contentDescription = null,
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                            Text(
                                text = "Sync & Restore History",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                        }
                        if (syncHistory.isNotEmpty()) {
                            PlumbSecondaryButton(
                                text = "Clear",
                                leadingIcon = Icons.Outlined.DeleteOutline,
                                destructive = true,
                                compact = true,
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("clear_sync_history_button")
                            )
                        }
                    }

                    if (syncHistory.isEmpty()) {
                        PlumbEmptyState(
                            icon = Icons.Outlined.History,
                            title = "No sync events yet",
                            message = "Every Supabase sync, JSON restore, and PC ↔ Mobile transfer will be logged here with timestamps and revisions."
                        )
                    } else {
                        syncHistory.forEach { entry ->
                            val isOk = entry.status == SyncStatus.SUCCESS
                            val badgeColor = when (entry.status) {
                                SyncStatus.SUCCESS -> c.good
                                SyncStatus.OFFLINE -> c.warn
                                SyncStatus.FAILED -> c.bad
                            }
                            PlumbCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = PlumbRadius.Card
                            ) {
                                Column(
                                    modifier = Modifier.padding(PlumbSpace.Md),
                                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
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
                                            Icon(
                                                imageVector = if (isOk) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                                contentDescription = entry.status.label,
                                                tint = badgeColor,
                                                modifier = Modifier.size(PlumbIcon.Sm)
                                            )
                                            Text(
                                                text = entry.direction.label,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.ink
                                            )
                                        }
                                        Text(
                                            text = entry.formattedTime,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.inkSecondary
                                        )
                                    }
                                    Text(
                                        text = entry.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.ink
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Profile: ${entry.profileName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.inkSecondary
                                        )
                                        if (entry.rev > 0L) {
                                            Text(
                                                text = "· Rev #${entry.rev}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.brand
                                            )
                                        }
                                    }
                                    if (!entry.detail.isNullOrBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOk) c.inkSecondary else c.bad
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
