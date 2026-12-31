package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Account
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.pdf.BankColumnMapping
import com.example.pdf.BankProfileStore
import com.example.pdf.DebugPdfFixtureProvider
import com.example.pdf.DraftDecision
import com.example.pdf.ParsedPdfStatement
import com.example.pdf.PdfFileMetadata
import com.example.pdf.PdfLoadResult
import com.example.pdf.PdfStatementDraft
import com.example.pdf.PdfStatementParser
import com.example.pdf.StatementColumnRole
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.viewmodel.FinTrackDashboardData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Arrays
import java.util.Locale

private enum class PdfImportUiStep {
    PICK_OR_READY,
    PARSING,
    PASSWORD,
    SCANNED_ERROR,
    COLUMN_MAPPING,
    REVIEW_QUEUE,
    ERROR
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfStatementImportSheet(
    data: FinTrackDashboardData,
    initialFileMeta: PdfFileMetadata?,
    initialBytes: ByteArray?,
    bankProfileStore: BankProfileStore,
    isSaving: Boolean,
    onPickPdfDocument: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenBulkTextImport: () -> Unit,
    onImportDrafts: (List<PdfStatementDraft>, String, Account?, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Volatile in-memory state only — NEVER rememberSaveable, NEVER persisted to disk
    var fileMeta by remember { mutableStateOf(initialFileMeta) }
    var pdfBytes by remember { mutableStateOf(initialBytes) }
    var isDebugSampleLoaded by remember { mutableStateOf(false) }
    var uiStep by remember {
        mutableStateOf(
            if (initialFileMeta != null && initialBytes != null) PdfImportUiStep.PICK_OR_READY
            else PdfImportUiStep.PICK_OR_READY
        )
    }

    // Password input kept strictly in volatile memory (never rememberSaveable, never saved)
    var passwordChars by remember { mutableStateOf(CharArray(0)) }
    var passwordDisplayLen by remember { mutableStateOf(0) }
    var showPasswordPlain by remember { mutableStateOf(false) }
    var wrongPasswordAttempted by remember { mutableStateOf(false) }
    var showRemovePasswordHelp by remember { mutableStateOf(false) }

    var scannedOrErrorMsg by remember { mutableStateOf("") }
    var needsMappingState by remember { mutableStateOf<PdfLoadResult.NeedsColumnMapping?>(null) }
    var editableRoles by remember { mutableStateOf<List<StatementColumnRole>>(emptyList()) }
    var rememberBankMapping by remember { mutableStateOf(true) }

    var parsedStatement by remember { mutableStateOf<ParsedPdfStatement?>(null) }
    var selectedAccount by remember { mutableStateOf<Account?>(null) }
    var editingDraft by remember { mutableStateOf<PdfStatementDraft?>(null) }

    fun clearSensitivePassword() {
        Arrays.fill(passwordChars, '\u0000')
        passwordChars = CharArray(0)
        passwordDisplayLen = 0
        showPasswordPlain = false
        wrongPasswordAttempted = false
    }

    LaunchedEffect(initialFileMeta, initialBytes) {
        if (initialFileMeta != null && initialBytes != null) {
            clearSensitivePassword()
            isDebugSampleLoaded = false
            fileMeta = initialFileMeta
            pdfBytes = initialBytes
            uiStep = PdfImportUiStep.PICK_OR_READY
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            clearSensitivePassword()
            isDebugSampleLoaded = false
            pdfBytes?.let { Arrays.fill(it, 0.toByte()) }
            pdfBytes = null
        }
    }

    fun pickDefaultAccountForHeader(last4: String?, bankName: String): Account? {
        val bankAccounts = data.accounts.filter { it.kind == "bank" || it.kind == "card" }
        val pool = if (bankAccounts.isNotEmpty()) bankAccounts else data.accounts
        if (pool.isEmpty()) return null
        if (!last4.isNullOrBlank()) {
            pool.firstOrNull { it.name.contains(last4) }?.let { return it }
        }
        val bankWord = bankName.split(" ").firstOrNull().orEmpty()
        if (bankWord.length >= 3) {
            pool.firstOrNull { it.name.contains(bankWord, ignoreCase = true) }?.let { return it }
        }
        return pool.firstOrNull()
    }

    fun runParse(manualMapping: BankColumnMapping? = null, usePassword: Boolean = false) {
        val bytes = pdfBytes ?: return
        val meta = fileMeta ?: return
        val attemptCopy: CharArray? = if (usePassword && passwordChars.isNotEmpty()) {
            passwordChars.copyOf()
        } else {
            null
        }
        uiStep = PdfImportUiStep.PARSING
        scope.launch {
            val result = try {
                withContext(Dispatchers.Default) {
                    PdfStatementParser.parsePdfBytes(
                        context = context,
                        bytes = bytes,
                        fileMeta = meta,
                        password = attemptCopy,
                        manualMapping = manualMapping,
                        rememberedMappingProvider = { key -> bankProfileStore.loadMapping(key) },
                        existingTransactions = data.allTransactions,
                        selectedAccount = selectedAccount,
                        autoRules = data.autoRules
                    )
                }
            } catch (ce: CancellationException) {
                attemptCopy?.let { Arrays.fill(it, '\u0000') }
                throw ce
            } catch (t: Throwable) {
                attemptCopy?.let { Arrays.fill(it, '\u0000') }
                PdfLoadResult.Error(
                    fileMeta = meta,
                    message = "Could not read this PDF (${t.localizedMessage ?: t.javaClass.simpleName})."
                )
            }
            when (result) {
                is PdfLoadResult.PasswordRequired -> {
                    val prefill = DebugPdfFixtureProvider.copySamplePasswordCharsIfEnabled(isDebugSampleLoaded)
                    if (prefill.isNotEmpty()) {
                        clearSensitivePassword()
                        passwordChars = prefill
                        passwordDisplayLen = prefill.size
                    }
                    wrongPasswordAttempted = false
                    uiStep = PdfImportUiStep.PASSWORD
                }
                is PdfLoadResult.WrongPassword -> {
                    // Keep sheet open and keep typed password for correction/retry
                    wrongPasswordAttempted = true
                    uiStep = PdfImportUiStep.PASSWORD
                }
                is PdfLoadResult.ScannedOrEmpty -> {
                    clearSensitivePassword()
                    isDebugSampleLoaded = false
                    scannedOrErrorMsg = result.message
                    uiStep = PdfImportUiStep.SCANNED_ERROR
                }
                is PdfLoadResult.NeedsColumnMapping -> {
                    clearSensitivePassword()
                    isDebugSampleLoaded = false
                    needsMappingState = result
                    editableRoles = result.suggestedMapping.rolesByIndex
                    uiStep = PdfImportUiStep.COLUMN_MAPPING
                }
                is PdfLoadResult.Parsed -> {
                    clearSensitivePassword()
                    isDebugSampleLoaded = false
                    val matchedAcct = pickDefaultAccountForHeader(
                        result.statement.summary.header.accountLast4,
                        result.statement.summary.header.bankName
                    )
                    selectedAccount = matchedAcct
                    val updatedDrafts = PdfStatementParser.applyDuplicateDetection(
                        drafts = result.statement.drafts,
                        existingTransactions = data.allTransactions,
                        selectedAccount = matchedAcct
                    )
                    parsedStatement = result.statement.copy(drafts = updatedDrafts)
                    uiStep = PdfImportUiStep.REVIEW_QUEUE
                }
                is PdfLoadResult.Error -> {
                    clearSensitivePassword()
                    isDebugSampleLoaded = false
                    scannedOrErrorMsg = result.message
                    uiStep = PdfImportUiStep.ERROR
                }
            }
        }
    }

    val activeDrafts = parsedStatement?.drafts?.filter { it.decision != DraftDecision.DISCARDED }.orEmpty()
    val acceptedCount = activeDrafts.count { it.decision == DraftDecision.ACCEPT }

    PlumbModalBottomSheet(
        onDismissRequest = {
            clearSensitivePassword()
            onDismiss()
        },
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                val subtitle = when (uiStep) {
                    PdfImportUiStep.REVIEW_QUEUE -> {
                        val s = parsedStatement?.summary
                        if (s != null) "${fileMeta?.displayName.orEmpty()} · ${s.totalPages} pages · ${s.transactionCount} rows"
                        else fileMeta?.displayName
                    }
                    else -> fileMeta?.let { "${it.displayName} · ${PdfStatementParser.formatFileSize(it.sizeBytes)}" }
                        ?: "Select a bank statement PDF on your device"
                }
                PlumbSheetHeader(
                    title = "Bank statement (PDF)",
                    subtitle = subtitle,
                    onClose = {
                        clearSensitivePassword()
                        onDismiss()
                    }
                )
            },
            footer = {
                when (uiStep) {
                    PdfImportUiStep.PICK_OR_READY -> {
                        if (fileMeta != null && pdfBytes != null) {
                            PlumbPrimaryButton(
                                text = "Read statement",
                                onClick = { runParse(usePassword = false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_parse_start_button")
                            )
                        } else {
                            PlumbPrimaryButton(
                                text = "Choose PDF statement",
                                leadingIcon = Icons.Outlined.FileUpload,
                                onClick = onPickPdfDocument,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_choose_file_button")
                            )
                        }
                    }
                    PdfImportUiStep.PASSWORD -> {
                        PlumbPrimaryButton(
                            text = if (wrongPasswordAttempted) "Retry unlock" else "Unlock & read",
                            enabled = passwordChars.isNotEmpty(),
                            onClick = { runParse(usePassword = true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_unlock_button")
                        )
                    }
                    PdfImportUiStep.COLUMN_MAPPING -> {
                        val mapState = needsMappingState
                        PlumbPrimaryButton(
                            text = "Apply column mapping",
                            enabled = mapState != null && editableRoles.any { it == StatementColumnRole.DATE },
                            onClick = {
                                if (mapState != null) {
                                    val mapping = BankColumnMapping(
                                        bankKey = mapState.detectedBankKey,
                                        profileId = mapState.header.profileId,
                                        columnCount = editableRoles.size,
                                        rolesByIndex = editableRoles,
                                        hasHeaderRow = false
                                    )
                                    if (rememberBankMapping) {
                                        bankProfileStore.saveMapping(mapping)
                                    }
                                    runParse(manualMapping = mapping, usePassword = false)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_apply_mapping_button")
                        )
                    }
                    PdfImportUiStep.REVIEW_QUEUE -> {
                        val bankLabel = parsedStatement?.summary?.header?.bankName ?: "Bank"
                        PlumbPrimaryButton(
                            text = "Import $acceptedCount ${if (acceptedCount == 1) "entry" else "entries"}",
                            enabled = !isSaving && acceptedCount > 0,
                            onClick = {
                                val st = parsedStatement ?: return@PlumbPrimaryButton
                                onImportDrafts(st.drafts, bankLabel, selectedAccount) {
                                    parsedStatement = null
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_confirm_import_button")
                        )
                    }
                    PdfImportUiStep.SCANNED_ERROR, PdfImportUiStep.ERROR -> {
                        PlumbPrimaryButton(
                            text = "Choose another PDF",
                            onClick = onPickPdfDocument,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PdfImportUiStep.PARSING -> Unit
                }
            }
        ) {
            when (uiStep) {
                PdfImportUiStep.PICK_OR_READY -> {
                    val meta = fileMeta
                    if (meta != null && pdfBytes != null) {
                        PlumbCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_file_ready_card"),
                            backgroundColor = c.field
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(PlumbSpace.Md),
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PictureAsPdf,
                                    contentDescription = null,
                                    tint = c.brand,
                                    modifier = Modifier.size(PlumbIcon.Lg)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                ) {
                                    Text(
                                        text = meta.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    DebugPdfFixtureProvider.SamplePasswordCaption(
                                        visible = isDebugSampleLoaded
                                    )
                                    Text(
                                        text = "Size: ${PdfStatementParser.formatFileSize(meta.sizeBytes)} · Stays in memory only",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary
                                    )
                                }
                            }
                        }
                        PlumbSecondaryButton(
                            text = "Choose a different PDF",
                            leadingIcon = Icons.Outlined.FileUpload,
                            compact = true,
                            onClick = onPickPdfDocument,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        PlumbEmptyState(
                            icon = Icons.Outlined.PictureAsPdf,
                            title = "On-device PDF statement reader",
                            message = "Reads Union Bank of India and other Indian bank statements locally. Passwords and statement files never leave your phone."
                        )
                    }

                    DebugPdfFixtureProvider.SampleLoaderButton(
                        enabled = true,
                        coroutineScope = scope,
                        onStartLoading = { uiStep = PdfImportUiStep.PARSING },
                        onLoaded = { fixture ->
                            clearSensitivePassword()
                            fileMeta = fixture.meta
                            pdfBytes = fixture.bytes
                            isDebugSampleLoaded = true
                            uiStep = PdfImportUiStep.PICK_OR_READY
                        },
                        onError = { msg ->
                            clearSensitivePassword()
                            isDebugSampleLoaded = false
                            scannedOrErrorMsg = msg
                            uiStep = PdfImportUiStep.ERROR
                        }
                    )
                }

                PdfImportUiStep.PARSING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = PlumbSpace.Xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        PlumbFinanceLoader(
                            variant = PlumbLoaderVariant.RECEIPT,
                            size = PlumbLoaderSize.Featured,
                            tint = c.brand,
                            statusLabel = "Reading pages and verifying running balance…"
                        )
                    }
                }

                PdfImportUiStep.PASSWORD -> {
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = c.field
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Lg)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                                Text(
                                    text = "This statement is password protected",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink
                                )
                                Text(
                                    text = "Banks lock statements so they cannot be opened casually. Plumb clears the password right after opening.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                    }

                    // Volatile text backed by CharArray cleared on close/unlock
                    val currentText = remember(passwordChars, passwordDisplayLen) {
                        String(passwordChars, 0, passwordDisplayLen.coerceIn(0, passwordChars.size))
                    }
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { next ->
                            val prev = passwordChars
                            val arr = next.toCharArray()
                            Arrays.fill(prev, '\u0000')
                            passwordChars = arr
                            passwordDisplayLen = arr.size
                            wrongPasswordAttempted = false
                        },
                        label = { Text("Statement password") },
                        singleLine = true,
                        visualTransformation = if (showPasswordPlain) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPasswordPlain = !showPasswordPlain },
                                modifier = Modifier.testTag("pdf_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showPasswordPlain) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPasswordPlain) "Hide password" else "Show password",
                                    tint = c.inkSecondary
                                )
                            }
                        },
                        colors = plumbOutlinedTextFieldColors(),
                        shape = PlumbRadius.ControlShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_password_input")
                    )

                    if (wrongPasswordAttempted) {
                        PlumbCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_wrong_password_banner"),
                            backgroundColor = c.bad.copy(alpha = 0.09f),
                            borderColor = c.bad.copy(alpha = 0.35f)
                        ) {
                            Column(
                                modifier = Modifier.padding(PlumbSpace.Md),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                Text(
                                    text = "That password did not unlock the file. Check uppercase letters or digits and try again.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = c.bad
                                )
                                Text(
                                    text = if (showRemovePasswordHelp) "Hide steps to remove password" else "Or remove the password first →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.brand,
                                    modifier = Modifier
                                        .clickable { showRemovePasswordHelp = !showRemovePasswordHelp }
                                        .padding(vertical = PlumbSpace.Sm)
                                        .testTag("pdf_remove_password_route")
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Or remove the password first",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.brand,
                            modifier = Modifier
                                .clickable { showRemovePasswordHelp = !showRemovePasswordHelp }
                                .padding(vertical = PlumbSpace.Sm)
                                .testTag("pdf_remove_password_route")
                        )
                    }

                    AnimatedVisibility(visible = showRemovePasswordHelp) {
                        PlumbCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_remove_password_steps_card"),
                            backgroundColor = c.field
                        ) {
                            Column(
                                modifier = Modifier.padding(PlumbSpace.Md),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                            ) {
                                Text(
                                    text = "How to save an unlocked copy",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink
                                )
                                Text(
                                    text = "1. Open the PDF in any PDF viewer (Files, Chrome, or Drive) and enter your password.\n2. Tap Print → Save as PDF.\n3. Import that unlocked copy back here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                    }

                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = c.noteBg,
                        borderColor = c.noteLine
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Text(
                                text = "Common bank password patterns",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.brand
                            )
                            Text(
                                text = "• HDFC: first 4 letters of your name in CAPITALS + DDMM of birth (or first 4 letters + first 4 digits of Customer ID)\n• Union Bank / SBI / ICICI / Axis: check your DOB (DDMMYYYY), customer ID, or the password your bank told you when you downloaded it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                        }
                    }

                    PlumbSecondaryButton(
                        text = "Choose another PDF",
                        compact = true,
                        onClick = {
                            clearSensitivePassword()
                            onPickPdfDocument()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                PdfImportUiStep.SCANNED_ERROR, PdfImportUiStep.ERROR -> {
                    PlumbCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_error_card"),
                        backgroundColor = c.warnBg,
                        borderColor = c.warnLine
                    ) {
                        Row(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = c.warn,
                                modifier = Modifier.size(PlumbIcon.Lg)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                                Text(
                                    text = if (uiStep == PdfImportUiStep.SCANNED_ERROR) "Cannot read scanned PDF" else "Could not read PDF",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink
                                )
                                Text(
                                    text = scannedOrErrorMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        PlumbSecondaryButton(
                            text = "Add manually",
                            compact = true,
                            onClick = {
                                onDismiss()
                                onOpenManualEntry()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PlumbSecondaryButton(
                            text = "Paste SMS / CSV",
                            compact = true,
                            onClick = {
                                onDismiss()
                                onOpenBulkTextImport()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                PdfImportUiStep.COLUMN_MAPPING -> {
                    val mapState = needsMappingState
                    if (mapState != null) {
                        Text(
                            text = "Plumb could not auto-match column headers for ${mapState.header.bankName}. Assign each column below once:",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )
                        mapState.sampleRows.take(2).forEach { sample ->
                            PlumbCard(modifier = Modifier.fillMaxWidth(), backgroundColor = c.field) {
                                Text(
                                    text = sample.cells.joinToString("  |  "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = c.inkSecondary,
                                    modifier = Modifier.padding(PlumbSpace.Sm)
                                )
                            }
                        }
                        editableRoles.forEachIndexed { colIdx, currentRole ->
                            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                                val sampleCell = mapState.sampleRows.firstOrNull()?.cells?.getOrNull(colIdx).orEmpty()
                                SheetLabel("Column ${colIdx + 1}" + if (sampleCell.isNotBlank()) " · \"$sampleCell\"" else "")
                                PlumbChipFlowRow {
                                    StatementColumnRole.entries.forEach { role ->
                                        PlumbChip(
                                            label = role.label,
                                            selected = currentRole == role,
                                            onClick = {
                                                editableRoles = editableRoles.toMutableList().also { it[colIdx] = role }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        PlumbCard(modifier = Modifier.fillMaxWidth(), backgroundColor = c.field) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { rememberBankMapping = !rememberBankMapping }
                                    .padding(PlumbSpace.Sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                Checkbox(
                                    checked = rememberBankMapping,
                                    onCheckedChange = { rememberBankMapping = it },
                                    colors = CheckboxDefaults.colors(checkedColor = c.brand)
                                )
                                Text(
                                    text = "Remember layout for ${mapState.header.bankName} (next statement opens in one tap)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ink
                                )
                            }
                        }
                    }
                }

                PdfImportUiStep.REVIEW_QUEUE -> {
                    val statement = parsedStatement
                    if (statement != null) {
                        val summary = statement.summary

                        // Statement Header & Running Balance Chain Summary Card
                        PlumbCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_summary_card"),
                            backgroundColor = c.field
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
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalance,
                                            contentDescription = null,
                                            tint = c.brand,
                                            modifier = Modifier.size(PlumbIcon.Md)
                                        )
                                        Text(
                                            text = summary.header.bankName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.ink
                                        )
                                    }
                                    summary.header.ifsc?.let {
                                        PlumbTinyBadge(it, c.noteBg, c.noteLine, c.brand)
                                    }
                                }
                                val metaParts = buildList {
                                    summary.header.accountNumberMasked?.let { add("A/c $it") }
                                    summary.header.statementPeriod?.let { add(it) }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkSecondary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Opening (derived)", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                                        Text(
                                            text = summary.derivedOpeningBalance?.let {
                                                PdfStatementParser.formatIndianAmount(it, currency)
                                            } ?: "—",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.ink
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Closing", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                                        Text(
                                            text = summary.closingBalance?.let {
                                                PdfStatementParser.formatIndianAmount(it, currency)
                                            } ?: "—",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.ink
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Debits: ${PdfStatementParser.formatIndianAmount(summary.totalDebit, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkSecondary
                                    )
                                    Text(
                                        text = "Credits: ${PdfStatementParser.formatIndianAmount(summary.totalCredit, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.good
                                    )
                                }

                                if (summary.isChainClean) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = c.good,
                                            modifier = Modifier.size(PlumbIcon.Sm)
                                        )
                                        Text(
                                            text = "Running balance verified across ${summary.transactionCount} rows",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = c.good
                                        )
                                    }
                                } else {
                                    PlumbCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pdf_chain_break_warning"),
                                        backgroundColor = c.bad.copy(alpha = 0.09f),
                                        borderColor = c.bad.copy(alpha = 0.35f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(PlumbSpace.Sm),
                                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                        ) {
                                            Text(
                                                text = "Running balance breaks (${summary.chainBreaks.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = c.bad
                                            )
                                            summary.chainBreaks.forEach { brk ->
                                                Text(
                                                    text = "Row ${brk.rowIndex} (Page ${brk.pageNumber}): expected ${PdfStatementParser.formatIndianAmount(brk.expectedBalance, currency)}, statement shows ${PdfStatementParser.formatIndianAmount(brk.actualBalance, currency)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.ink
                                                )
                                            }
                                            summary.reconciliationIssues.forEach { issue ->
                                                Text(
                                                    text = issue,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.ink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Target Account Picker
                        if (data.accounts.isNotEmpty()) {
                            SheetLabel("Assign to account (for duplicate check & ledger link)")
                            PlumbChipFlowRow {
                                data.accounts.forEach { acct ->
                                    PlumbChip(
                                        label = acct.name,
                                        selected = selectedAccount?.id == acct.id,
                                        onClick = {
                                            selectedAccount = acct
                                            val refreshed = PdfStatementParser.applyDuplicateDetection(
                                                drafts = statement.drafts,
                                                existingTransactions = data.allTransactions,
                                                selectedAccount = acct
                                            )
                                            parsedStatement = statement.copy(drafts = refreshed)
                                        }
                                    )
                                }
                            }
                        }

                        // Bulk actions row
                        val unflaggedPending = activeDrafts.count { it.duplicateMatch == null && it.decision != DraftDecision.ACCEPT }
                        val dupCount = activeDrafts.count { it.duplicateMatch != null }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${acceptedCount}/${activeDrafts.size} to import" +
                                    if (dupCount > 0) " · $dupCount duplicate?" else "",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            TextButton(
                                onClick = {
                                    val updated = statement.drafts.map { d ->
                                        if (d.decision != DraftDecision.DISCARDED && d.duplicateMatch == null) {
                                            d.copy(decision = DraftDecision.ACCEPT)
                                        } else d
                                    }
                                    parsedStatement = statement.copy(drafts = updated)
                                },
                                modifier = Modifier.testTag("pdf_accept_all_unflagged_button")
                            ) {
                                Text(
                                    text = if (unflaggedPending > 0) "Accept unflagged ($unflaggedPending)" else "Accept all unflagged",
                                    color = c.brand,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

                        // Staging Draft Rows
                        activeDrafts.forEach { draft ->
                            val isIncome = draft.direction == EntryType.INCOME
                            val sign = when (draft.direction) {
                                EntryType.INCOME -> "+"
                                EntryType.EXPENSE -> "−"
                                EntryType.TRANSFER -> ""
                            }
                            val catPool = when (draft.direction) {
                                EntryType.INCOME -> FinTrackConstants.INCOME_CATEGORIES
                                EntryType.TRANSFER -> listOf("Transfer")
                                EntryType.EXPENSE -> data.allExpenseCategories
                            }

                            PlumbCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_draft_card_${draft.rowIndex}"),
                                cornerRadius = PlumbRadius.Card,
                                borderColor = when {
                                    draft.balanceBreak != null -> c.bad.copy(alpha = 0.45f)
                                    draft.duplicateMatch != null -> c.warnLine
                                    draft.decision == DraftDecision.ACCEPT -> c.lineStrong
                                    else -> c.line
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(PlumbSpace.Md),
                                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = draft.merchant,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${draft.dateDisplay} · ${if (isIncome) "Credit" else if (draft.direction == EntryType.TRANSFER) "Transfer" else "Debit"}" +
                                                    if (draft.reference.isNotBlank()) " · #${draft.reference}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.inkSecondary
                                            )
                                        }
                                        Text(
                                            text = "$sign${PdfStatementParser.formatIndianAmount(draft.amount, currency)}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isIncome) c.good else c.ink
                                        )
                                    }

                                    Text(
                                        text = draft.narration,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    // Provenance line (page, row, raw statement snippet)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(PlumbRadius.SmallShape)
                                            .background(c.field)
                                            .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xxs)
                                    ) {
                                        Text(
                                            text = "Page ${draft.pageNumber} · Row ${draft.rowIndex} · ${draft.rawStatementLine}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = c.inkSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Category chips per row
                                    PlumbChipFlowRow {
                                        catPool.take(6).let { base ->
                                            if (draft.category in base) base else (listOf(draft.category) + base).distinct().take(6)
                                        }.forEach { cat ->
                                            PlumbChip(
                                                label = cat,
                                                selected = draft.category == cat,
                                                onClick = {
                                                    val next = statement.drafts.map { d ->
                                                        if (d.id == draft.id) d.copy(category = cat) else d
                                                    }
                                                    parsedStatement = statement.copy(drafts = next)
                                                }
                                            )
                                        }
                                    }

                                    if (draft.balanceBreak != null) {
                                        PlumbTinyBadge(
                                            text = "Balance mismatch: expected ${PdfStatementParser.formatIndianAmount(draft.balanceBreak.expectedBalance, currency)} vs ${PdfStatementParser.formatIndianAmount(draft.balanceBreak.actualBalance, currency)}",
                                            bg = c.bad.copy(alpha = 0.10f),
                                            border = c.bad.copy(alpha = 0.35f),
                                            fg = c.bad
                                        )
                                    }

                                    // Duplicate warning + explicit Keep / Skip choice
                                    if (draft.duplicateMatch != null) {
                                        PlumbCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("pdf_dup_warning_${draft.rowIndex}"),
                                            backgroundColor = c.warnBg,
                                            borderColor = c.warnLine
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(PlumbSpace.Sm),
                                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                            ) {
                                                Text(
                                                    text = "Possible duplicate · ${draft.duplicateMatch.matchedReason}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = c.warn
                                                )
                                                PlumbSegmentedControl(
                                                    items = listOf(DraftDecision.SKIP to "Skip", DraftDecision.ACCEPT to "Keep"),
                                                    selectedItem = if (draft.decision == DraftDecision.ACCEPT) {
                                                        DraftDecision.ACCEPT to "Keep"
                                                    } else {
                                                        DraftDecision.SKIP to "Skip"
                                                    },
                                                    labelFor = { it.second },
                                                    onSelect = { (choice, _) ->
                                                        val next = statement.drafts.map { d ->
                                                            if (d.id == draft.id) d.copy(decision = choice) else d
                                                        }
                                                        parsedStatement = statement.copy(drafts = next)
                                                    },
                                                    itemTestTag = { (choice, _) ->
                                                        "pdf_dup_${choice.name.lowercase(Locale.US)}_${draft.rowIndex}"
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Row Accept / Skip / Edit / Discard controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (draft.duplicateMatch == null) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.clickable {
                                                    val nextDecision = if (draft.decision == DraftDecision.ACCEPT) DraftDecision.SKIP else DraftDecision.ACCEPT
                                                    val next = statement.drafts.map { d ->
                                                        if (d.id == draft.id) d.copy(decision = nextDecision) else d
                                                    }
                                                    parsedStatement = statement.copy(drafts = next)
                                                }
                                            ) {
                                                Checkbox(
                                                    checked = draft.decision == DraftDecision.ACCEPT,
                                                    onCheckedChange = { checked ->
                                                        val next = statement.drafts.map { d ->
                                                            if (d.id == draft.id) {
                                                                d.copy(decision = if (checked) DraftDecision.ACCEPT else DraftDecision.SKIP)
                                                            } else d
                                                        }
                                                        parsedStatement = statement.copy(drafts = next)
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = c.brand)
                                                )
                                                Text(
                                                    text = if (draft.decision == DraftDecision.ACCEPT) "Accept" else "Skipped",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (draft.decision == DraftDecision.ACCEPT) c.brand else c.inkSecondary
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.size(1.dp))
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                                            IconButton(
                                                onClick = { editingDraft = draft },
                                                modifier = Modifier.testTag("pdf_edit_row_${draft.rowIndex}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Edit statement row",
                                                    tint = c.inkSecondary,
                                                    modifier = Modifier.size(PlumbIcon.Md)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val next = statement.drafts.map { d ->
                                                        if (d.id == draft.id) d.copy(decision = DraftDecision.DISCARDED) else d
                                                    }
                                                    parsedStatement = statement.copy(drafts = next)
                                                },
                                                modifier = Modifier.testTag("pdf_discard_row_${draft.rowIndex}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Discard statement row",
                                                    tint = c.bad,
                                                    modifier = Modifier.size(PlumbIcon.Md)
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

    val draftToEdit = editingDraft
    if (draftToEdit != null && parsedStatement != null) {
        PdfDraftEditDialog(
            draft = draftToEdit,
            expenseCategories = data.allExpenseCategories,
            onSave = { updated ->
                val cur = parsedStatement ?: return@PdfDraftEditDialog
                parsedStatement = cur.copy(
                    drafts = cur.drafts.map { if (it.id == updated.id) updated else it }
                )
                editingDraft = null
            },
            onDismiss = { editingDraft = null }
        )
    }
}

@Composable
private fun PdfDraftEditDialog(
    draft: PdfStatementDraft,
    expenseCategories: List<String>,
    onSave: (PdfStatementDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var merchant by remember(draft) { mutableStateOf(draft.merchant) }
    var amountText by remember(draft) { mutableStateOf(draft.amount.toPlainString()) }
    var direction by remember(draft) { mutableStateOf(draft.direction) }
    var category by remember(draft) { mutableStateOf(draft.category) }
    var dateIso by remember(draft) { mutableStateOf(draft.dateIso) }
    var ref by remember(draft) { mutableStateOf(draft.reference) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    PlumbAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit row ${draft.rowIndex} (Page ${draft.pageNumber})",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                PlumbSegmentedControl(
                    items = EntryType.entries,
                    selectedItem = direction,
                    labelFor = { it.label },
                    onSelect = { next ->
                        direction = next
                        category = when (next) {
                            EntryType.INCOME -> FinTrackConstants.INCOME_CATEGORIES.first()
                            EntryType.TRANSFER -> "Transfer"
                            EntryType.EXPENSE -> expenseCategories.firstOrNull() ?: "Other"
                        }
                    }
                )
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(80) },
                    label = { Text("Merchant / Payee") },
                    singleLine = true,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) amountText = cleaned
                    },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it.take(10) },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it.take(40) },
                    label = { Text("Reference / Txn ID") },
                    singleLine = true,
                    colors = plumbOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                val catPool = when (direction) {
                    EntryType.INCOME -> FinTrackConstants.INCOME_CATEGORIES
                    EntryType.TRANSFER -> listOf("Transfer")
                    EntryType.EXPENSE -> expenseCategories
                }
                PlumbChipFlowRow {
                    catPool.forEach { cat ->
                        PlumbChip(
                            label = cat,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = c.bad)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val bd = runCatching { BigDecimal(amountText).setScale(2, RoundingMode.HALF_UP) }.getOrNull()
                    val parsedDate = PdfStatementParser.parseStatementDate(dateIso)
                    when {
                        merchant.trim().isEmpty() -> errorMsg = "Enter a merchant name."
                        bd == null || bd <= BigDecimal.ZERO -> errorMsg = "Enter a valid positive amount."
                        parsedDate == null -> errorMsg = "Use YYYY-MM-DD date format."
                        else -> {
                            onSave(
                                draft.copy(
                                    merchant = merchant.trim(),
                                    amount = bd,
                                    direction = direction,
                                    category = category,
                                    dateIso = parsedDate.first,
                                    dateDisplay = parsedDate.second,
                                    reference = ref.trim(),
                                    decision = DraftDecision.ACCEPT
                                )
                            )
                        }
                    }
                }
            ) {
                Text("Save row", color = c.brand, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.inkSecondary)
            }
        }
    )
}
