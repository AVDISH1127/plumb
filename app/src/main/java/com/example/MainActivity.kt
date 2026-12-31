package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.onGoogleSignInClicked
import com.example.auth.requestGoogleIdToken
import com.example.auth.signOut
import com.example.data.AppearancePreferencesStore
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.FeatureTogglesStore
import com.example.data.FinTrackConstants
import com.example.data.FinTrackRepository
import com.example.data.LedgerRepository
import com.example.data.LocalGuestRepository
import com.example.data.ModuleAccessResult
import com.example.data.PlumbAccent
import com.example.data.PlumbLocalProfile
import com.example.data.ProfileStore
import com.example.data.SavingsGoal
import com.example.data.Transaction
import com.example.data.UserPersona
import com.example.data.resolveModuleAccess
import com.example.data.withToggle
import com.example.pdf.BankProfileStore
import com.example.pdf.PdfFileMetadata
import com.example.pdf.PdfStatementParser
import com.example.ui.components.PdfStatementImportSheet
import com.example.domain.EncryptedShareResult
import com.example.domain.PLUMB_PC_WEB_URL
import com.example.domain.PdfReportConfig
import com.example.domain.PlumbBackupCodec
import com.example.domain.PlumbPdfReportGenerator
import com.example.domain.SupabaseSyncClient
import com.example.domain.SyncDirection
import com.example.domain.SyncHistoryEntry
import com.example.domain.SyncStatus
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NotificationTarget
import com.example.notifications.PlumbNotificationManager
import com.example.notifications.PlumbWorkScheduler
import com.example.ui.components.AccountsNetWorthSheet
import com.example.ui.components.AddEditGoalSheet
import com.example.ui.components.AddEditProfileSheet
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.components.AppInfoSection
import com.example.ui.components.AppInfoSheet
import com.example.ui.components.BackupRestoreSheet
import com.example.ui.components.BulkImportSheet
import com.example.ui.components.CategoryLimitDialog
import com.example.ui.components.ClearSampleDataDialog
import com.example.ui.components.CustomMixDialog
import com.example.ui.components.DeleteTransactionDialog
import com.example.ui.components.DisabledModuleSheet
import com.example.ui.components.FinancialToolkitSheet
import com.example.ui.components.FundGoalDialog
import com.example.ui.components.GoalTransferDialog
import com.example.ui.components.HealthScoreDetailSheet
import com.example.ui.components.MonthSelectorSheet
import com.example.ui.components.PdfReportBuilderSheet
import com.example.ui.components.PersonaOnboardingSheet
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.platform.LocalView
import com.example.BuildConfig
import com.example.data.PlumbReleaseStore
import com.example.feedback.PlumbFeedbackController
import com.example.feedback.PlumbFeedbackPreferencesStore
import com.example.ui.components.PlumbBottomDock
import com.example.ui.components.PlumbDashboardSkeleton
import com.example.ui.components.PlumbSuccessBurst
import com.example.ui.components.PlumbSuccessEvent
import com.example.ui.components.PlumbTab
import com.example.ui.components.PlumbTopHeader
import com.example.ui.components.PlumbWhatsNewModal
import com.example.ui.components.ProfileLockScreen
import com.example.ui.components.ProfileSwitcherSheet
import com.example.ui.components.ProfileUnlockDialog
import com.example.ui.components.QuickSpotlightSheet
import com.example.ui.components.SmartAutoRulesSheet
import com.example.ui.components.SplitsAndIousSheet
import com.example.ui.components.SpotlightJump
import com.example.sms.DeviceSmsScanOutcome
import com.example.sms.DeviceSmsScanner
import com.example.sms.SmsCaptureParser
import com.example.sms.SmsParsedDraft
import com.example.sms.SmsReviewQueueStore
import com.example.ui.components.SubscriptionRadarSheet
import com.example.ui.components.SupabaseSheetTab
import com.example.ui.components.SupabaseSyncSheet
import com.example.ui.components.ColorsAndBackgroundSheet
import com.example.ui.components.ToolkitTab
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmsInboxScreen
import com.example.ui.theme.LocalPlumbBackdrop
import com.example.ui.theme.PlumbAppBackground
import com.example.ui.theme.PlumbAppTheme
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.ProvidePlumbSharedTransitionScopes
import com.example.ui.theme.recordPlumbScreenBackdrop
import com.example.ui.theme.rememberPlumbBackdropState
import com.example.ui.theme.rememberPlumbTabBackStack
import com.example.viewmodel.CategoryBudgetRow
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.FinTrackViewModel
import com.example.viewmodel.ThemePreference
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val pendingNotificationTarget = mutableStateOf<NotificationTarget?>(null)
    private val pendingModuleDeepLink = mutableStateOf<FeatureKey?>(null)
    // Ephemeral in-memory buffer for Share-to-Plumb text; parsed and cleared immediately, never persisted or logged.
    private val pendingSharedSmsText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlumbNotificationManager.createChannels(this)
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            PlumbRoot(
                pendingNotificationTarget = pendingNotificationTarget.value,
                onConsumeNotificationTarget = { pendingNotificationTarget.value = null },
                pendingModuleDeepLink = pendingModuleDeepLink.value,
                onConsumeModuleDeepLink = { pendingModuleDeepLink.value = null },
                pendingSharedSmsText = pendingSharedSmsText.value,
                onConsumeSharedSmsText = { pendingSharedSmsText.value = null },
                onDarkModeChanged = { isDark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        }
                    )
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                pendingSharedSmsText.value = shared
            }
            return
        }
        val notifTarget = NotificationTarget.fromExtra(intent.getStringExtra(NotificationTarget.EXTRA_KEY))
        if (notifTarget != null) {
            pendingNotificationTarget.value = notifTarget
        }
        val moduleKeyRaw = intent.getStringExtra(EXTRA_MODULE_KEY)
            ?: intent.data?.lastPathSegment
        if (!moduleKeyRaw.isNullOrBlank()) {
            val matched = FeatureKey.entries.firstOrNull {
                it.name.equals(moduleKeyRaw, ignoreCase = true) ||
                    it.prefKey.equals(moduleKeyRaw, ignoreCase = true)
            }
            if (matched != null) {
                pendingModuleDeepLink.value = matched
            }
        }
    }

    companion object {
        const val EXTRA_MODULE_KEY = "plumb_module_key"
    }
}

@Composable
private fun PlumbRoot(
    pendingNotificationTarget: NotificationTarget?,
    onConsumeNotificationTarget: () -> Unit,
    pendingModuleDeepLink: FeatureKey?,
    onConsumeModuleDeepLink: () -> Unit,
    pendingSharedSmsText: String?,
    onConsumeSharedSmsText: () -> Unit,
    onDarkModeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember {
        mutableStateOf(LocalGuestRepository.isGuestSessionActive(context))
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                LocalGuestRepository.setGuestSessionActive(context, false)
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val rootModeKey = when {
        user != null -> "user:${user.uid}"
        isGuestMode -> "guest"
        else -> "auth"
    }

    AnimatedContent(
        targetState = rootModeKey,
        transitionSpec = { PlumbMotion.fadeThroughTransform() },
        label = "plumb_root_mode"
    ) { mode ->
        when {
            mode.startsWith("user:") && user != null -> {
                key(user.uid) {
                    PlumbAuthenticatedShell(
                        userId = user.uid,
                        displayName = user.displayName ?: "Plumb Member",
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        isGuestMode = false,
                        pendingNotificationTarget = pendingNotificationTarget,
                        onConsumeNotificationTarget = onConsumeNotificationTarget,
                        pendingModuleDeepLink = pendingModuleDeepLink,
                        onConsumeModuleDeepLink = onConsumeModuleDeepLink,
                        pendingSharedSmsText = pendingSharedSmsText,
                        onConsumeSharedSmsText = onConsumeSharedSmsText,
                        onExitGuestMode = {},
                        onDarkModeChanged = onDarkModeChanged
                    )
                }
            }
            mode == "guest" -> {
                key(LocalGuestRepository.GUEST_USER_ID) {
                    PlumbAuthenticatedShell(
                        userId = LocalGuestRepository.GUEST_USER_ID,
                        displayName = "Guest",
                        email = null,
                        photoUrl = null,
                        isGuestMode = true,
                        pendingNotificationTarget = pendingNotificationTarget,
                        onConsumeNotificationTarget = onConsumeNotificationTarget,
                        pendingModuleDeepLink = pendingModuleDeepLink,
                        onConsumeModuleDeepLink = onConsumeModuleDeepLink,
                        pendingSharedSmsText = pendingSharedSmsText,
                        onConsumeSharedSmsText = onConsumeSharedSmsText,
                        onExitGuestMode = {
                            LocalGuestRepository.setGuestSessionActive(context, false)
                            isGuestMode = false
                        },
                        onDarkModeChanged = onDarkModeChanged
                    )
                }
            }
            else -> {
                LaunchedEffect(Unit) { onDarkModeChanged(false) }
                PlumbAppTheme(darkTheme = false) {
                    AuthScreen(
                        onAuthSuccess = {
                            LocalGuestRepository.setGuestSessionActive(context, false)
                            isGuestMode = false
                            currentUser = Firebase.auth.currentUser
                        },
                        onContinueAsGuest = {
                            LocalGuestRepository.setGuestSessionActive(context, true)
                            isGuestMode = true
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlumbAuthenticatedShell(
    userId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isGuestMode: Boolean,
    pendingNotificationTarget: NotificationTarget?,
    onConsumeNotificationTarget: () -> Unit,
    pendingModuleDeepLink: FeatureKey?,
    onConsumeModuleDeepLink: () -> Unit,
    pendingSharedSmsText: String?,
    onConsumeSharedSmsText: () -> Unit,
    onExitGuestMode: () -> Unit,
    onDarkModeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val featureStore = remember(context) { FeatureTogglesStore(context) }
    val profileStore = remember(context) { ProfileStore(context) }
    val supabaseClient = remember(context) { SupabaseSyncClient(context) }
    val notificationStore = remember(context) { NotificationSettingsStore(context) }
    val smsQueueStore = remember(context) { SmsReviewQueueStore(context) }
    val appearanceStore = remember(context) { AppearancePreferencesStore(context) }
    val feedbackStore = remember(context) { PlumbFeedbackPreferencesStore(context) }
    val feedbackController = remember(context) { PlumbFeedbackController(context) }
    val releaseStore = remember(context) { PlumbReleaseStore(context) }
    val hostView = LocalView.current

    var feedbackPreferences by remember { mutableStateOf(feedbackStore.load()) }
    var pendingWhatsNew by remember { mutableStateOf(releaseStore.shouldShowFor(BuildConfig.VERSION_CODE)) }
    var successEventSeq by remember { mutableStateOf(0L) }
    var activeSuccessEvent by remember { mutableStateOf<PlumbSuccessEvent?>(null) }

    fun triggerSuccessFeedback(label: String, detail: String? = null) {
        successEventSeq += 1L
        activeSuccessEvent = PlumbSuccessEvent(id = successEventSeq, label = label, detail = detail)
        feedbackController.performSuccessFeedback(
            view = hostView,
            prefs = feedbackPreferences,
            scope = scope
        )
    }

    var profiles by remember(userId) {
        mutableStateOf(profileStore.loadProfiles(userId, displayName.ifBlank { "Personal" }))
    }
    var activeProfileId by remember(userId) {
        mutableStateOf(profileStore.getActiveProfileId(userId))
    }
    val activeProfile = remember(profiles, activeProfileId) {
        profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
    }
    var isProfileLockedOut by rememberSaveable(userId) {
        val initial = profileStore.loadProfiles(userId, displayName.ifBlank { "Personal" })
        val initActive = initial.firstOrNull { it.id == profileStore.getActiveProfileId(userId) } ?: initial.first()
        mutableStateOf(initActive.isLocked && initActive.lockOnLaunch)
    }

    val featureScopeKey = remember(userId, activeProfile.id) {
        if (activeProfile.id == ProfileStore.DEFAULT_PROFILE_ID) userId else "${userId}_${activeProfile.id}"
    }
    var currentPersona by remember(featureScopeKey) { mutableStateOf(featureStore.loadPersona(featureScopeKey)) }
    var features by remember(featureScopeKey) { mutableStateOf(featureStore.load(featureScopeKey)) }
    var smsPendingDrafts by remember(featureScopeKey) {
        mutableStateOf(smsQueueStore.loadPendingDrafts(featureScopeKey))
    }
    var showSmsInboxScreen by rememberSaveable { mutableStateOf(false) }
    var editingSmsDraft by remember { mutableStateOf<SmsParsedDraft?>(null) }
    var isScanningDeviceSms by remember { mutableStateOf(false) }
    var smsScanStatusMessage by remember { mutableStateOf<String?>(null) }

    var notificationSettings by remember(featureScopeKey) {
        mutableStateOf(notificationStore.loadSettings(featureScopeKey))
    }
    var notificationsPermissionGranted by remember {
        mutableStateOf(PlumbNotificationManager.hasNotificationPermission(context))
    }
    var notificationPermissionDeniedOnce by rememberSaveable { mutableStateOf(false) }
    var pendingSendTestAfterPermission by remember { mutableStateOf(false) }
    var disabledModulePromptName by rememberSaveable { mutableStateOf<String?>(null) }
    val disabledModulePrompt: FeatureKey? = remember(disabledModulePromptName) {
        disabledModulePromptName?.let { name -> FeatureKey.entries.firstOrNull { it.name == name } }
    }

    var isFirstLaunchPersona by rememberSaveable(userId) { mutableStateOf(!featureStore.hasCompletedSetup(userId)) }
    var showPersonaSheet by rememberSaveable(userId) { mutableStateOf(!featureStore.hasCompletedSetup(userId)) }

    var supabaseSession by remember(userId) { mutableStateOf(supabaseClient.loadSession(userId)) }
    var isSupabaseSyncing by remember { mutableStateOf(false) }
    var supabaseLastError by remember { mutableStateOf<String?>(null) }
    var syncHistory by remember(userId) { mutableStateOf(supabaseClient.loadSyncHistory(userId)) }
    var lastShareResult by remember { mutableStateOf<EncryptedShareResult?>(null) }
    var supabaseSheetTabName by rememberSaveable { mutableStateOf<String?>(null) }
    val supabaseSheetTab: SupabaseSheetTab? = remember(supabaseSheetTabName) {
        supabaseSheetTabName?.let { name -> SupabaseSheetTab.entries.firstOrNull { it.name == name } }
    }

    var showProfileSwitcherSheet by rememberSaveable { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<PlumbLocalProfile?>(null) }
    var showCreateProfileSheet by rememberSaveable { mutableStateOf(false) }
    var pendingUnlockTarget by remember { mutableStateOf<PlumbLocalProfile?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: FinTrackViewModel = viewModel(
        key = if (isGuestMode) "guest_$userId" else userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val savedStateHandle = createSavedStateHandle()
                val repository: LedgerRepository = if (isGuestMode) {
                    LocalGuestRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FinTrackRepository(db)
                }
                FinTrackViewModel(
                    repository = repository,
                    currentUserId = userId,
                    userDisplayName = displayName,
                    userEmail = email,
                    savedStateHandle = savedStateHandle,
                    appearanceStore = appearanceStore
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val themePref by viewModel.themePreference.collectAsStateWithLifecycle()
    val privacyBlur by viewModel.privacyBlurEnabled.collectAsStateWithLifecycle()
    val backgroundStyle by viewModel.backgroundStyle.collectAsStateWithLifecycle()
    val cardSurface by viewModel.cardSurface.collectAsStateWithLifecycle()
    val storedAccentId by viewModel.accentId.collectAsStateWithLifecycle()
    val customAccentHex by viewModel.customAccentHex.collectAsStateWithLifecycle()

    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themePref) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> systemDark
    }

    LaunchedEffect(isDarkTheme) {
        onDarkModeChanged(isDarkTheme)
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Predictable, saveable bottom-tab back stack + per-tab scroll position preservation
    val tabBackStack = rememberPlumbTabBackStack()
    val selectedTab = tabBackStack.currentTab
    fun selectTab(tab: PlumbTab) = tabBackStack.navigateTo(tab)

    val overviewListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val activityListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val budgetsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val settingsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var showAddEditSheet by rememberSaveable { mutableStateOf(false) }
    var editingTransactionId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTransactionTransient by remember { mutableStateOf<Transaction?>(null) }
    var pendingDeleteTransactionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearSampleConfirm by rememberSaveable { mutableStateOf(false) }
    var showMonthSelectorSheet by rememberSaveable { mutableStateOf(false) }
    var editingBudgetCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showGoalSheet by rememberSaveable { mutableStateOf(false) }
    var editingGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var fundingGoalPair by remember { mutableStateOf<Pair<SavingsGoal, Boolean>?>(null) }
    var transferFromGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showCustomMixDialog by rememberSaveable { mutableStateOf(false) }

    // Plumb v3 modal sheets & dialogs (restored across rotation & process death)
    var showSpotlightSheet by rememberSaveable { mutableStateOf(false) }
    var showThemeStudioSheet by rememberSaveable { mutableStateOf(false) }
    var showAccountsSheet by rememberSaveable { mutableStateOf(false) }
    var showSplitsSheet by rememberSaveable { mutableStateOf(false) }
    var activeToolkitTabName by rememberSaveable { mutableStateOf<String?>(null) }
    val activeToolkitTab: ToolkitTab? = remember(activeToolkitTabName) {
        activeToolkitTabName?.let { name -> ToolkitTab.entries.firstOrNull { it.name == name } }
    }
    var showHealthDetailSheet by rememberSaveable { mutableStateOf(false) }
    var showBulkImportSheet by rememberSaveable { mutableStateOf(false) }
    var showAutoRulesSheet by rememberSaveable { mutableStateOf(false) }
    var showSubRadarSheet by rememberSaveable { mutableStateOf(false) }
    var showPdfBuilderSheet by rememberSaveable { mutableStateOf(false) }
    var showBackupRestoreSheet by rememberSaveable { mutableStateOf(false) }
    var activeAppInfoSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    val activeAppInfoSection: AppInfoSection? = remember(activeAppInfoSectionName) {
        activeAppInfoSectionName?.let { name -> AppInfoSection.entries.firstOrNull { it.name == name } }
    }

    // Pending SAF payloads
    var pendingPdfConfig by remember { mutableStateOf<PdfReportConfig?>(null) }
    var pickedImportText by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showPdfImportSheet by remember { mutableStateOf(false) }
    var pickedPdfMetaAndBytes by remember { mutableStateOf<Pair<PdfFileMetadata, ByteArray>?>(null) }
    val bankProfileStore = remember { BankProfileStore(context) }

    val currentData: FinTrackDashboardData? = (uiState as? UiState.Success)?.data

    // Resolve saved entity IDs against live ledger data after rotation or process death
    val editingTransaction: Transaction? = remember(editingTransactionTransient, editingTransactionId, currentData) {
        editingTransactionTransient
            ?: editingTransactionId?.let { id -> currentData?.allTransactions?.firstOrNull { it.id == id } }
    }
    val pendingDeleteTransaction: Transaction? = remember(pendingDeleteTransactionId, currentData) {
        pendingDeleteTransactionId?.let { id -> currentData?.allTransactions?.firstOrNull { it.id == id } }
    }
    val editingBudgetRow: CategoryBudgetRow? = remember(editingBudgetCategory, currentData) {
        editingBudgetCategory?.let { cat -> currentData?.categoryBudgetRows?.firstOrNull { it.category == cat } }
    }
    val editingGoal: SavingsGoal? = remember(editingGoalId, currentData) {
        editingGoalId?.let { id -> currentData?.savingsGoals?.firstOrNull { it.id == id } }
    }

    // SAF Launchers (zero broad storage permissions)
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val data = currentData
        val config = pendingPdfConfig
        pendingPdfConfig = null
        if (uri != null && data != null && config != null) {
            scope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val (periodLabel, txns) = viewModel.filterTransactionsForReport(data, config.timeline)
                        val bytes = PlumbPdfReportGenerator.generatePdfBytes(
                            title = "Plumb Financial Report",
                            periodLabel = periodLabel,
                            currencySymbol = data.profile.currencySymbol,
                            transactions = txns,
                            budgetRows = data.categoryBudgetRows,
                            config = config
                        )
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: error("Could not open PDF destination.")
                    }
                }
                if (writeResult.isSuccess) {
                    snackbarHostState.showSnackbar("PDF report saved.")
                } else {
                    snackbarHostState.showSnackbar(
                        writeResult.exceptionOrNull()?.localizedMessage ?: "Failed to save PDF."
                    )
                }
            }
        }
    }

    val createBackupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val data = currentData
        if (uri != null && data != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = PlumbBackupCodec.exportToJson(data)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not write backup file.")
                    }
                }
                if (res.isSuccess) {
                    snackbarHostState.showSnackbar("Plumb JSON backup saved.")
                } else {
                    snackbarHostState.showSnackbar(
                        res.exceptionOrNull()?.localizedMessage ?: "Failed to save JSON backup."
                    )
                }
            }
        }
    }

    val openImportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) {
                    pickedImportText = text
                } else {
                    snackbarHostState.showSnackbar("Could not read selected file.")
                }
            }
        }
    }

    val openPdfStatementLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching { PdfStatementParser.readUriBytesAndMeta(context, uri) }
                }
                loaded.onSuccess { pair ->
                    pickedPdfMetaAndBytes = pair
                    showPdfImportSheet = true
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Could not read selected PDF.")
                }
            }
        }
    }

    val openBackupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) {
                    pendingRestoreJson = text
                    showBackupRestoreSheet = true
                } else {
                    snackbarHostState.showSnackbar("Could not read backup JSON file.")
                }
            }
        }
    }

    val enabledSpotlightJumps = remember(features) {
        buildSet {
            if (features.accountsNetWorth) add(SpotlightJump.ACCOUNTS)
            if (features.splitsAndQr) add(SpotlightJump.SPLITS)
            if (features.taxAndCalculators) {
                add(SpotlightJump.TAX)
                add(SpotlightJump.CALCULATORS)
            }
            if (features.importAndAutoRules) {
                add(SpotlightJump.IMPORT)
                add(SpotlightJump.RULES)
            }
            if (features.subscriptionRadar) add(SpotlightJump.RADAR)
            if (features.themeStudio) add(SpotlightJump.THEME)
            if (features.pdfAndBackup) {
                add(SpotlightJump.PDF)
                add(SpotlightJump.BACKUP)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val effectiveGranted = granted && PlumbNotificationManager.hasNotificationPermission(context)
        notificationsPermissionGranted = effectiveGranted
        if (!effectiveGranted) {
            notificationPermissionDeniedOnce = true
            pendingSendTestAfterPermission = false
            scope.launch {
                snackbarHostState.showSnackbar("Notifications are off. You can turn them on anytime in Android settings.")
            }
        } else {
            notificationPermissionDeniedOnce = false
            PlumbWorkScheduler.syncSchedules(context, featureScopeKey, notificationSettings)
            if (pendingSendTestAfterPermission) {
                pendingSendTestAfterPermission = false
                val sent = PlumbNotificationManager.sendTestNotification(context, privacyBlur)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (sent) "Test notification sent." else "Could not post notification."
                    )
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsPermissionGranted = PlumbNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(featureScopeKey, notificationSettings) {
        notificationStore.setActiveProfileScope(featureScopeKey)
        PlumbWorkScheduler.syncSchedules(context, featureScopeKey, notificationSettings)
    }

    LaunchedEffect(
        currentData,
        privacyBlur,
        featureScopeKey,
        notificationSettings.budgetAlertsEnabled,
        notificationSettings.monthlyComparisonEnabled
    ) {
        val data = currentData ?: return@LaunchedEffect
        val snapshot = NotificationSettingsStore.buildSnapshotFromDashboard(data, privacyBlur)
        notificationStore.saveSnapshot(featureScopeKey, snapshot)
        if (PlumbNotificationManager.hasNotificationPermission(context)) {
            if (notificationSettings.budgetAlertsEnabled) {
                PlumbNotificationManager.evaluateAndDispatchBudgetAlerts(context, featureScopeKey, snapshot)
            }
            if (notificationSettings.monthlyComparisonEnabled) {
                PlumbNotificationManager.evaluateAndDispatchMonthlyComparison(context, featureScopeKey, snapshot)
            }
        }
    }

    fun openModuleSafely(key: FeatureKey, open: () -> Unit) {
        when (features.resolveModuleAccess(key)) {
            ModuleAccessResult.Allowed -> open()
            is ModuleAccessResult.Disabled -> {
                disabledModulePromptName = key.name
            }
        }
    }

    fun handleSpotlightJump(jump: SpotlightJump) {
        when (jump) {
            SpotlightJump.ACCOUNTS -> openModuleSafely(FeatureKey.ACCOUNTS_NET_WORTH) { showAccountsSheet = true }
            SpotlightJump.SPLITS -> openModuleSafely(FeatureKey.SPLITS_AND_QR) { showSplitsSheet = true }
            SpotlightJump.TAX -> openModuleSafely(FeatureKey.TAX_AND_CALCULATORS) { activeToolkitTabName = ToolkitTab.TAX.name }
            SpotlightJump.CALCULATORS -> openModuleSafely(FeatureKey.TAX_AND_CALCULATORS) { activeToolkitTabName = ToolkitTab.EMI.name }
            SpotlightJump.IMPORT -> openModuleSafely(FeatureKey.IMPORT_AND_AUTO_RULES) { showBulkImportSheet = true }
            SpotlightJump.RADAR -> openModuleSafely(FeatureKey.SUBSCRIPTION_RADAR) { showSubRadarSheet = true }
            SpotlightJump.RULES -> openModuleSafely(FeatureKey.IMPORT_AND_AUTO_RULES) { showAutoRulesSheet = true }
            SpotlightJump.THEME -> openModuleSafely(FeatureKey.THEME_STUDIO) { showThemeStudioSheet = true }
            SpotlightJump.PDF -> openModuleSafely(FeatureKey.PDF_AND_BACKUP) { showPdfBuilderSheet = true }
            SpotlightJump.BACKUP -> openModuleSafely(FeatureKey.PDF_AND_BACKUP) { showBackupRestoreSheet = true }
        }
    }

    LaunchedEffect(pendingNotificationTarget) {
        val target = pendingNotificationTarget ?: return@LaunchedEffect
        when (target) {
            NotificationTarget.OVERVIEW -> selectTab(PlumbTab.OVERVIEW)
            NotificationTarget.BUDGETS -> selectTab(PlumbTab.BUDGETS)
            NotificationTarget.BILLS -> {
                selectTab(PlumbTab.BUDGETS)
                openModuleSafely(FeatureKey.SUBSCRIPTION_RADAR) { showSubRadarSheet = true }
            }
            NotificationTarget.SETTINGS_NOTIFICATIONS -> selectTab(PlumbTab.SETTINGS)
        }
        onConsumeNotificationTarget()
    }

    fun runDeviceSmsScan() {
        isScanningDeviceSms = true
        smsScanStatusMessage = null
        scope.launch {
            val rules = currentData?.autoRules.orEmpty()
            val txns = currentData?.allTransactions.orEmpty()
            val outcome = withContext(Dispatchers.IO) {
                DeviceSmsScanner.scanRecentInbox(
                    context = context,
                    autoRules = rules,
                    existingTransactions = txns
                )
            }
            isScanningDeviceSms = false
            when (outcome) {
                is DeviceSmsScanOutcome.Success -> {
                    val enqueued = smsQueueStore.enqueueDrafts(featureScopeKey, outcome.parsedDrafts)
                    smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                    smsScanStatusMessage = when {
                        enqueued.added.isNotEmpty() ->
                            "Scanned ${outcome.scannedCount} recent messages: added ${enqueued.added.size} new draft(s)."
                        enqueued.skippedDuplicates > 0 ->
                            "Scanned ${outcome.scannedCount} recent messages: all detected alerts were already reviewed."
                        else ->
                            "Scanned ${outcome.scannedCount} recent messages: no new bank or UPI alerts found."
                    }
                }
                DeviceSmsScanOutcome.PermissionMissing -> {
                    smsScanStatusMessage = "SMS permission wasn't granted. You can paste messages above or use Share to Plumb from Messages."
                }
                is DeviceSmsScanOutcome.Unavailable -> {
                    smsScanStatusMessage = outcome.reason
                }
            }
        }
    }

    val readSmsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runDeviceSmsScan()
        } else {
            smsScanStatusMessage = "SMS permission wasn't granted. You can still paste messages above or share from Messages."
        }
    }

    LaunchedEffect(features.smsCapture) {
        if (!features.smsCapture && showSmsInboxScreen) {
            showSmsInboxScreen = false
        }
    }

    LaunchedEffect(pendingSharedSmsText, currentData) {
        val sharedText = pendingSharedSmsText ?: return@LaunchedEffect
        val parsed = SmsCaptureParser.parseBatch(
            rawBatchText = sharedText,
            autoRules = currentData?.autoRules.orEmpty(),
            existingTransactions = currentData?.allTransactions.orEmpty()
        )
        // Immediately clear raw shared text from memory
        onConsumeSharedSmsText()
        openModuleSafely(FeatureKey.SMS_CAPTURE) {
            showSmsInboxScreen = true
            if (parsed.isEmpty()) {
                scope.launch {
                    snackbarHostState.showSnackbar("No bank or UPI transaction detected in the shared text.")
                }
            } else {
                val res = smsQueueStore.enqueueDrafts(featureScopeKey, parsed)
                smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                scope.launch {
                    val msg = if (res.added.isNotEmpty()) {
                        "Added ${res.added.size} draft(s) to From SMS."
                    } else {
                        "Shared alert was already reviewed or queued."
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    LaunchedEffect(pendingModuleDeepLink) {
        val moduleKey = pendingModuleDeepLink ?: return@LaunchedEffect
        when (moduleKey) {
            FeatureKey.QUICK_SPOTLIGHT -> openModuleSafely(moduleKey) { showSpotlightSheet = true }
            FeatureKey.PULSE_INSIGHTS -> openModuleSafely(moduleKey) { selectTab(PlumbTab.OVERVIEW) }
            FeatureKey.HEALTH_SCORE -> openModuleSafely(moduleKey) { showHealthDetailSheet = true }
            FeatureKey.ACCOUNTS_NET_WORTH -> openModuleSafely(moduleKey) { showAccountsSheet = true }
            FeatureKey.SPLITS_AND_QR -> openModuleSafely(moduleKey) { showSplitsSheet = true }
            FeatureKey.TAX_AND_CALCULATORS -> openModuleSafely(moduleKey) { activeToolkitTabName = ToolkitTab.TAX.name }
            FeatureKey.CHARTS_AND_HEATMAP -> openModuleSafely(moduleKey) { selectTab(PlumbTab.OVERVIEW) }
            FeatureKey.MERCHANTS_AND_GOALS -> openModuleSafely(moduleKey) { selectTab(PlumbTab.BUDGETS) }
            FeatureKey.BALANCE_MIX -> openModuleSafely(moduleKey) { selectTab(PlumbTab.BUDGETS) }
            FeatureKey.SUBSCRIPTION_RADAR -> openModuleSafely(moduleKey) { showSubRadarSheet = true }
            FeatureKey.REIMBURSEMENT_CLAIMS -> openModuleSafely(moduleKey) { selectTab(PlumbTab.ACTIVITY) }
            FeatureKey.IMPORT_AND_AUTO_RULES -> openModuleSafely(moduleKey) { showBulkImportSheet = true }
            FeatureKey.BATCH_SELECT -> openModuleSafely(moduleKey) { selectTab(PlumbTab.ACTIVITY) }
            FeatureKey.PDF_AND_BACKUP -> openModuleSafely(moduleKey) { showPdfBuilderSheet = true }
            FeatureKey.THEME_STUDIO -> openModuleSafely(moduleKey) { showThemeStudioSheet = true }
            FeatureKey.SMS_CAPTURE -> openModuleSafely(moduleKey) { showSmsInboxScreen = true }
        }
        onConsumeModuleDeepLink()
    }

    // Predictable system Back: steps strictly 1 level up through tab history (never jumps or exits prematurely)
    BackHandler(enabled = !showSmsInboxScreen && tabBackStack.canPopBack) {
        tabBackStack.popBack()
    }

    val rawAccentId = storedAccentId.ifBlank { currentData?.profile?.accentId ?: PlumbAccent.TEAL.id }
    val effectiveAccentId = if (features.themeStudio) rawAccentId else PlumbAccent.FOREST.id
    val activeAccent = PlumbAccent.fromId(effectiveAccentId)
    val backdropState = rememberPlumbBackdropState()

    PlumbAppTheme(
        darkTheme = isDarkTheme,
        accent = activeAccent,
        accentId = effectiveAccentId,
        backgroundStyle = backgroundStyle,
        cardSurface = cardSurface
    ) {
        val c = PlumbTheme.colors

        if (isProfileLockedOut && activeProfile.isLocked) {
            ProfileLockScreen(
                profile = activeProfile,
                hasMultipleProfiles = profiles.size > 1,
                onVerifySecret = { attempt -> profileStore.verifyProfileSecret(activeProfile, attempt) },
                onUnlocked = { isProfileLockedOut = false },
                onSwitchProfileClick = { showProfileSwitcherSheet = true }
            )
            if (showProfileSwitcherSheet) {
                ProfileSwitcherSheet(
                    profiles = profiles,
                    activeProfileId = activeProfile.id,
                    onSelectProfile = { target ->
                        showProfileSwitcherSheet = false
                        if (target.isLocked) {
                            pendingUnlockTarget = target
                        } else {
                            activeProfileId = target.id
                            profileStore.setActiveProfileId(userId, target.id)
                            isProfileLockedOut = false
                        }
                    },
                    onEditProfile = { target ->
                        showProfileSwitcherSheet = false
                        editingProfile = target
                    },
                    onAddProfile = {
                        showProfileSwitcherSheet = false
                        showCreateProfileSheet = true
                    },
                    onLockActiveNow = null,
                    onOpenSupabaseSync = { supabaseSheetTabName = SupabaseSheetTab.CLOUD_SYNC.name },
                    onDismiss = { showProfileSwitcherSheet = false }
                )
            }
            val unlockTarget = pendingUnlockTarget
            if (unlockTarget != null) {
                ProfileUnlockDialog(
                    profile = unlockTarget,
                    reason = "Enter your PIN or password to switch to ${unlockTarget.name}.",
                    onVerifySecret = { attempt -> profileStore.verifyProfileSecret(unlockTarget, attempt) },
                    onSuccess = {
                        activeProfileId = unlockTarget.id
                        profileStore.setActiveProfileId(userId, unlockTarget.id)
                        pendingUnlockTarget = null
                        isProfileLockedOut = false
                    },
                    onDismiss = { pendingUnlockTarget = null }
                )
            }
            return@PlumbAppTheme
        }

        CompositionLocalProvider(LocalPlumbBackdrop provides backdropState) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                PlumbAppBackground(modifier = Modifier.fillMaxSize())
                val useNavigationRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = if (c.isGlassSurface) c.glassChrome else c.surface,
                            contentColor = c.ink,
                            header = {
                                Spacer(modifier = Modifier.height(16.dp))
                                FloatingActionButton(
                                    onClick = {
                                        editingTransactionId = null
                                        editingTransactionTransient = null
                                        showAddEditSheet = true
                                    },
                                    containerColor = c.brand,
                                    contentColor = c.brandInk,
                                    shape = CircleShape
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.cd_add_transaction)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            PlumbTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = c.brand,
                                        selectedTextColor = c.brand,
                                        indicatorColor = if (c.isGlassSurface) c.glassNoteBg else c.noteBg,
                                        unselectedIconColor = c.inkSecondary,
                                        unselectedTextColor = c.inkSecondary
                                    )
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(if (c.isGlassSurface) c.glassBorder else c.line)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            topBar = {
                                PlumbTopHeader(
                                    monthLabel = currentData?.pace?.monthLabel ?: "Loading…",
                                    userName = activeProfile.name,
                                    avatarUrl = if (activeProfile.id == ProfileStore.DEFAULT_PROFILE_ID) photoUrl else null,
                                    privacyBlurEnabled = privacyBlur,
                                    isDarkTheme = isDarkTheme,
                                    showSpotlight = features.quickSpotlight,
                                    showThemeStudio = features.themeStudio,
                                    onOpenSpotlight = { showSpotlightSheet = true },
                                    onOpenThemeStudio = { showThemeStudioSheet = true },
                                    onTogglePrivacy = viewModel::togglePrivacyBlur,
                                    onToggleTheme = { viewModel.toggleLightDarkQuick(isDarkTheme) },
                                    onProfileClick = { showProfileSwitcherSheet = true },
                                    onPrevMonth = viewModel::prevMonth,
                                    onMonthClick = { showMonthSelectorSheet = true },
                                    onNextMonth = viewModel::nextMonth
                                )
                            },
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = if (useNavigationRail) 16.dp else 88.dp)
                                ) { data ->
                                    Snackbar(
                                        snackbarData = data,
                                        containerColor = c.ink,
                                        contentColor = c.surface,
                                        actionColor = c.brand,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .recordPlumbScreenBackdrop(backdropState)
                                    .padding(top = innerPadding.calculateTopPadding()),
                                contentAlignment = Alignment.TopCenter
                            ) {
                            val uiStateKind = when (uiState) {
                                is UiState.Loading -> 0
                                is UiState.Error -> 1
                                is UiState.Success -> 2
                            }
                            AnimatedContent(
                                targetState = uiStateKind,
                                transitionSpec = { PlumbMotion.fadeThroughTransform() },
                                label = "plumb_ui_state_transition"
                            ) { stateKind ->
                                when (stateKind) {
                                    0 -> {
                                        PlumbDashboardSkeleton(
                                            modifier = Modifier.padding(
                                                bottom = innerPadding.calculateBottomPadding()
                                            )
                                        )
                                    }

                                    1 -> {
                                        val errMsg = (uiState as? UiState.Error)?.message ?: "Unknown error"
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudOff,
                                                contentDescription = null,
                                                tint = c.bad,
                                                modifier = Modifier.size(44.dp)
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = "Unable to load ledger",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = c.ink
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = errMsg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.inkSecondary
                                            )
                                        }
                                    }

                                    else -> {
                                        val dashboardData = (uiState as? UiState.Success)?.data ?: return@AnimatedContent
                                        val contentBottomPadding = PaddingValues(
                                            bottom = innerPadding.calculateBottomPadding()
                                        )
                                        val currencyCode = dashboardData.profile.currencyCode ?: "INR"

                                        SharedTransitionLayout {
                                            val sharedLayoutScope = this
                                            AnimatedContent(
                                                targetState = selectedTab,
                                                transitionSpec = { PlumbMotion.fadeThroughTransform() },
                                                label = "plumb_tab_transition"
                                            ) { tab ->
                                                ProvidePlumbSharedTransitionScopes(
                                                    sharedTransitionScope = sharedLayoutScope,
                                                    animatedVisibilityScope = this
                                                ) {
                                                    when (tab) {
                                                        PlumbTab.OVERVIEW -> OverviewScreen(
                                                            data = dashboardData,
                                                            privacyBlur = privacyBlur,
                                                            features = features,
                                                            onRequestClearSampleData = { showClearSampleConfirm = true },
                                                            onCategoryClick = { cat ->
                                                                viewModel.filterByCategoryFromOverview(cat)
                                                                selectTab(PlumbTab.ACTIVITY)
                                                            },
                                                            onOpenBudgets = { selectTab(PlumbTab.BUDGETS) },
                                                            onOpenActivity = { selectTab(PlumbTab.ACTIVITY) },
                                                            onJumpTool = ::handleSpotlightJump,
                                                            onOpenHealthDetail = { showHealthDetailSheet = true },
                                                            onSelectMonth = viewModel::selectMonth,
                                                            onTransactionClick = { txn ->
                                                                editingTransactionTransient = null
                                                                editingTransactionId = txn.id
                                                                showAddEditSheet = true
                                                            },
                                                            onToggleTaxDeductible = viewModel::toggleTaxDeductible,
                                                            onMarkClaimed = viewModel::markClaimAsClaimed,
                                                            onRequestDeleteTransaction = { txn ->
                                                                pendingDeleteTransactionId = txn.id
                                                            },
                                                            onAddEntry = {
                                                                editingTransactionId = null
                                                                editingTransactionTransient = null
                                                                showAddEditSheet = true
                                                            },
                                                            bottomPadding = contentBottomPadding,
                                                            listState = overviewListState
                                                        )

                                                        PlumbTab.ACTIVITY -> HistoryScreen(
                                                            data = dashboardData,
                                                            privacyBlur = privacyBlur,
                                                            features = features,
                                                            smsPendingCount = smsPendingDrafts.size,
                                                            onOpenSmsInbox = {
                                                                openModuleSafely(FeatureKey.SMS_CAPTURE) {
                                                                    showSmsInboxScreen = true
                                                                }
                                                            },
                                                            onSearchQueryChange = viewModel::onSearchQueryChanged,
                                                            onClearSearch = viewModel::clearSearch,
                                                            onSelectScope = viewModel::setActivityScope,
                                                            onSelectTypeFilter = viewModel::setActivityTypeFilter,
                                                            onSelectCategoryFilter = viewModel::setCategoryFilter,
                                                            onSelectSort = viewModel::setSortOption,
                                                            onExportClick = {
                                                                shareCsvReport(
                                                                    context = context,
                                                                    monthLabel = dashboardData.pace.monthLabel,
                                                                    csvContent = viewModel.buildExportCsv(
                                                                        dashboardData.filteredTransactions,
                                                                        currencyCode
                                                                    )
                                                                )
                                                            },
                                                            onOpenPdfReport = { showPdfBuilderSheet = true },
                                                            onOpenBulkImport = { showBulkImportSheet = true },
                                                            onBatchMoveCategory = viewModel::batchMoveCategory,
                                                            onBatchDelete = { ids, onDone ->
                                                                val pairs = dashboardData.allTransactions
                                                                    .filter { it.id in ids }
                                                                    .map { it.id to it.refNumber }
                                                                supabaseClient.recordTombstones(userId, activeProfile.id, pairs)
                                                                viewModel.batchDeleteTransactions(ids, onDone)
                                                            },
                                                            onResetFilters = viewModel::resetActivityFilters,
                                                            onTransactionClick = { txn ->
                                                                editingTransactionTransient = null
                                                                editingTransactionId = txn.id
                                                                showAddEditSheet = true
                                                            },
                                                            onToggleTaxDeductible = viewModel::toggleTaxDeductible,
                                                            onMarkClaimed = viewModel::markClaimAsClaimed,
                                                            onMarkAllClaimsClaimed = viewModel::markAllClaimsClaimed,
                                                            onExportClaimsCsv = { claims ->
                                                                shareCsvReport(
                                                                    context = context,
                                                                    monthLabel = "Pending Claims",
                                                                    csvContent = viewModel.buildExportCsv(claims, currencyCode)
                                                                )
                                                            },
                                                            onRequestDeleteTransaction = { txn ->
                                                                pendingDeleteTransactionId = txn.id
                                                            },
                                                            onRequestClearSampleData = { showClearSampleConfirm = true },
                                                            onAddEntry = {
                                                                editingTransactionId = null
                                                                editingTransactionTransient = null
                                                                showAddEditSheet = true
                                                            },
                                                            bottomPadding = contentBottomPadding,
                                                            listState = activityListState
                                                        )

                                                        PlumbTab.BUDGETS -> AnalyticsScreen(
                                                            data = dashboardData,
                                                            privacyBlur = privacyBlur,
                                                            features = features,
                                                            onEditCategoryLimit = { row -> editingBudgetCategory = row.category },
                                                            onOpenCustomMix = { showCustomMixDialog = true },
                                                            onSuggestLimitsFromHistory = viewModel::suggestCategoryLimitsFromHistory,
                                                            onAddCustomCategory = viewModel::addCustomCategory,
                                                            onAddGoal = {
                                                                editingGoalId = null
                                                                showGoalSheet = true
                                                            },
                                                            onEditGoal = { goal ->
                                                                editingGoalId = goal.id
                                                                showGoalSheet = true
                                                            },
                                                            onFundGoal = { goal, isDeposit ->
                                                                fundingGoalPair = goal to isDeposit
                                                            },
                                                            onTransferGoal = { goal ->
                                                                transferFromGoal = goal
                                                            },
                                                            onLogRecurringAgain = viewModel::logRecurringAgain,
                                                            onOpenSubscriptionRadar = { showSubRadarSheet = true },
                                                            bottomPadding = contentBottomPadding,
                                                            listState = budgetsListState
                                                        )

                                                        PlumbTab.SETTINGS -> SettingsScreen(
                                                data = dashboardData,
                                                photoUrl = photoUrl,
                                                isGuestMode = isGuestMode,
                                                themePreference = themePref,
                                                privacyBlurEnabled = privacyBlur,
                                                currentPersona = currentPersona,
                                                features = features,
                                                activeProfile = activeProfile,
                                                profileCount = profiles.size,
                                                supabaseSession = supabaseSession,
                                                isSupabaseConfigured = supabaseClient.isConfigured(),
                                                latestSyncEvent = syncHistory.firstOrNull(),
                                                syncHistoryCount = syncHistory.size,
                                                notificationSettings = notificationSettings,
                                                notificationsPermissionGranted = notificationsPermissionGranted,
                                                notificationPermissionDeniedOnce = notificationPermissionDeniedOnce,
                                                smsPendingCount = smsPendingDrafts.size,
                                                isSaving = isSaving,
                                                onSignInWithGoogleFromGuest = {
                                                    onGoogleSignInClicked(
                                                        context = context,
                                                        credentialManager = credentialManager,
                                                        onAuthSuccess = {
                                                            LocalGuestRepository.setGuestSessionActive(context, false)
                                                        },
                                                        onAuthError = { msg ->
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(msg)
                                                            }
                                                        },
                                                        scope = scope,
                                                        onAuthCancelled = {}
                                                    )
                                                },
                                                onOpenSmsInbox = {
                                                    openModuleSafely(FeatureKey.SMS_CAPTURE) {
                                                        showSmsInboxScreen = true
                                                    }
                                                },
                                                onRequestNotificationPermission = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        openSystemNotificationSettings(context)
                                                    }
                                                },
                                                onOpenSystemNotificationSettings = {
                                                    openSystemNotificationSettings(context)
                                                },
                                                onUpdateNotificationSettings = { updated ->
                                                    val turnedSomethingOn =
                                                        (!notificationSettings.dailyCheckInEnabled && updated.dailyCheckInEnabled) ||
                                                            (!notificationSettings.weeklySummaryEnabled && updated.weeklySummaryEnabled) ||
                                                            (!notificationSettings.billRemindersEnabled && updated.billRemindersEnabled) ||
                                                            (!notificationSettings.budgetAlertsEnabled && updated.budgetAlertsEnabled) ||
                                                            (!notificationSettings.monthlyComparisonEnabled && updated.monthlyComparisonEnabled)
                                                    notificationSettings = updated
                                                    notificationStore.saveSettings(featureScopeKey, updated)
                                                    PlumbWorkScheduler.syncSchedules(context, featureScopeKey, updated)
                                                    if (turnedSomethingOn && !PlumbNotificationManager.hasNotificationPermission(context) &&
                                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                                    ) {
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                },
                                                onSendTestNotification = {
                                                    if (PlumbNotificationManager.hasNotificationPermission(context)) {
                                                        val sent = PlumbNotificationManager.sendTestNotification(context, privacyBlur)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                if (sent) "Test notification sent." else "Could not post notification."
                                                            )
                                                        }
                                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        pendingSendTestAfterPermission = true
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Notifications are off. Enable them in Android settings.")
                                                        }
                                                    }
                                                },
                                                onSelectTheme = viewModel::setThemePreference,
                                                onOpenThemeStudio = { showThemeStudioSheet = true },
                                                onSelectCurrency = viewModel::updateCurrency,
                                                onSelectLanguage = viewModel::updateLanguage,
                                                onSaveUpiId = { upi -> viewModel.updateUpiId(upi) },
                                                onTogglePrivacyBlur = viewModel::setPrivacyBlur,
                                                onOpenPersonaPicker = {
                                                    isFirstLaunchPersona = false
                                                    showPersonaSheet = true
                                                },
                                                onOpenProfileSwitcher = { showProfileSwitcherSheet = true },
                                                onLockProfileNow = if (activeProfile.isLocked) {
                                                    { isProfileLockedOut = true }
                                                } else null,
                                                onOpenSupabaseSheet = { tabToOpen ->
                                                    supabaseLastError = null
                                                    supabaseSheetTabName = tabToOpen.name
                                                },
                                                onOpenPcWebDirect = {
                                                    openExternalHttpsUrl(context, PLUMB_PC_WEB_URL)
                                                },
                                                onToggleFeature = { key: FeatureKey, enabled: Boolean ->
                                                    val updated = features.withToggle(key, enabled)
                                                    features = updated
                                                    currentPersona = UserPersona.CUSTOM
                                                    featureStore.save(featureScopeKey, UserPersona.CUSTOM, updated)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            "${key.title}: ${if (enabled) "Enabled" else "Hidden"}"
                                                        )
                                                    }
                                                },
                                                onSetAllFeatures = { preset ->
                                                    val nextPersona = if (preset == FeatureToggles.AllEnabled) {
                                                        UserPersona.EVERYTHING
                                                    } else {
                                                        UserPersona.CUSTOM
                                                    }
                                                    features = preset
                                                    currentPersona = nextPersona
                                                    featureStore.save(featureScopeKey, nextPersona, preset)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            if (preset == FeatureToggles.AllEnabled) {
                                                                "All ${FeatureToggles.TOTAL_FEATURES} features enabled."
                                                            } else {
                                                                "Minimal mode enabled (${preset.enabledCount} active)."
                                                            }
                                                        )
                                                    }
                                                },
                                                onUpdateFallbackBudget = { limit ->
                                                    viewModel.updateMonthlyBudgetLimit(limit)
                                                },
                                                onOpenBulkImport = { showBulkImportSheet = true },
                                                onOpenAutoRules = { showAutoRulesSheet = true },
                                                onOpenPdfReport = { showPdfBuilderSheet = true },
                                                onOpenBackupRestore = { showBackupRestoreSheet = true },
                                                onRestoreFromJsonDirect = {
                                                    openBackupJsonLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                                                },
                                                onExportCsv = {
                                                    shareCsvReport(
                                                        context = context,
                                                        monthLabel = dashboardData.pace.monthLabel,
                                                        csvContent = viewModel.buildExportCsv(
                                                            dashboardData.filteredTransactions,
                                                            currencyCode
                                                        )
                                                    )
                                                },
                                                onOpenAppInfo = { section -> activeAppInfoSectionName = section.name },
                                                onRequestClearSampleData = { showClearSampleConfirm = true },
                                                onSignOut = {
                                                    supabaseClient.saveSession(userId, null)
                                                    supabaseSession = null
                                                    if (isGuestMode) {
                                                        onExitGuestMode()
                                                    } else {
                                                        signOut(
                                                            credentialManager = credentialManager,
                                                            scope = scope
                                                        )
                                                    }
                                                },
                                                bottomPadding = contentBottomPadding,
                                                listState = settingsListState,
                                                activeAccentId = effectiveAccentId,
                                                backgroundStyle = backgroundStyle,
                                                cardSurface = cardSurface,
                                                feedbackPreferences = feedbackPreferences,
                                                onUpdateFeedbackPreferences = { next ->
                                                    feedbackPreferences = next
                                                    feedbackStore.save(next)
                                                },
                                                onPreviewFeedback = {
                                                    triggerSuccessFeedback(
                                                        label = "Feedback preview",
                                                        detail = if (feedbackPreferences.tonesEnabled) "Haptic + optional tone" else "Visual + haptic"
                                                    )
                                                }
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

                    if (!useNavigationRail) {
                        PlumbBottomDock(
                            selectedTab = selectedTab,
                            onSelectTab = ::selectTab,
                            onAddClick = {
                                editingTransactionId = null
                                editingTransactionTransient = null
                                showAddEditSheet = true
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            // Full-screen SMS Inbox overlay with smooth container enter/exit (kept below AddEditTransactionSheet so Edit works cleanly)
            AnimatedVisibility(
                visible = showSmsInboxScreen && features.smsCapture,
                enter = PlumbMotion.subScreenEnter(),
                exit = PlumbMotion.subScreenExit(),
                label = "sms_inbox_overlay"
            ) {
                SmsInboxScreen(
                    pendingDrafts = smsPendingDrafts,
                    existingTransactions = currentData?.allTransactions.orEmpty(),
                    autoRules = currentData?.autoRules.orEmpty(),
                    currencySymbol = currentData?.profile?.currencySymbol ?: "₹",
                    privacyBlur = privacyBlur,
                    isScanningMessages = isScanningDeviceSms,
                    scanStatusMessage = smsScanStatusMessage,
                    isSaving = isSaving,
                    isKnownFingerprint = { fp -> smsQueueStore.isKnownFingerprint(featureScopeKey, fp) },
                    onAcceptDraft = { draft ->
                        val txn = draft.toLedgerTransaction(userId = userId)
                        viewModel.addTransaction(txn) {
                            smsQueueStore.acceptDraft(featureScopeKey, draft.id)
                            smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                            triggerSuccessFeedback(
                                label = "Entry added",
                                detail = "${draft.merchant} from SMS"
                            )
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${draft.merchant} from SMS.")
                            }
                        }
                    },
                    onEditDraft = { draft ->
                        editingSmsDraft = draft
                        editingTransactionId = null
                        editingTransactionTransient = draft.toLedgerTransaction(userId = userId)
                        showAddEditSheet = true
                    },
                    onDiscardDraft = { draft ->
                        smsQueueStore.discardDraft(featureScopeKey, draft.id)
                        smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                        scope.launch {
                            snackbarHostState.showSnackbar("Discarded draft (${draft.merchant}).")
                        }
                    },
                    onAcceptAllDrafts = {
                        val toAccept = smsQueueStore.acceptAll(featureScopeKey)
                        smsPendingDrafts = emptyList()
                        toAccept.forEach { draft ->
                            viewModel.addTransaction(draft.toLedgerTransaction(userId = userId)) {}
                        }
                        if (toAccept.isNotEmpty()) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${toAccept.size} entries from SMS.")
                            }
                        }
                    },
                    onEnqueueBatchDrafts = { drafts ->
                        val res = smsQueueStore.enqueueDrafts(featureScopeKey, drafts)
                        smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                        scope.launch {
                            val msg = when {
                                res.added.isNotEmpty() && res.skippedDuplicates > 0 ->
                                    "Queued ${res.added.size} draft(s) (${res.skippedDuplicates} duplicate skipped)."
                                res.added.isNotEmpty() ->
                                    "Queued ${res.added.size} draft(s) for review."
                                else ->
                                    "All pasted alerts were already reviewed or queued."
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    },
                    onAcceptLiveDraft = { draft ->
                        viewModel.addTransaction(draft.toLedgerTransaction(userId = userId)) {
                            smsQueueStore.acceptDraft(featureScopeKey, draft.id)
                            smsQueueStore.markFingerprintAccepted(featureScopeKey, draft.fingerprint)
                            smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                            scope.launch {
                                snackbarHostState.showSnackbar("Added ${draft.merchant} from SMS.")
                            }
                        }
                    },
                    onEditLiveDraft = { draft ->
                        editingSmsDraft = draft
                        editingTransactionId = null
                        editingTransactionTransient = draft.toLedgerTransaction(userId = userId)
                        showAddEditSheet = true
                    },
                    onDiscardLiveDraft = { draft ->
                        smsQueueStore.discardDraft(featureScopeKey, draft.id)
                        smsQueueStore.markFingerprintDiscarded(featureScopeKey, draft.fingerprint)
                        smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                        scope.launch {
                            snackbarHostState.showSnackbar("Discarded ${draft.merchant}.")
                        }
                    },
                    onScanDeviceMessages = {
                        if (DeviceSmsScanner.hasReadSmsPermission(context)) {
                            runDeviceSmsScan()
                        } else {
                            readSmsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                        }
                    },
                    onClose = { showSmsInboxScreen = false }
                )
            }

            // Modal Bottom Sheets & Dialogs
            val currency = currentData?.profile?.currencySymbol ?: "₹"

            if (showAddEditSheet) {
                AddEditTransactionSheet(
                    existingTransaction = editingTransaction,
                    defaultMonthKey = currentData?.pace?.selectedMonthKey ?: FinTrackConstants.currentMonthKey(),
                    currencySymbol = currency,
                    allExpenseCategories = currentData?.allExpenseCategories ?: FinTrackConstants.EXPENSE_CATEGORIES,
                    accounts = if (features.accountsNetWorth) currentData?.accounts.orEmpty() else emptyList(),
                    recentTemplates = currentData?.allTransactions?.take(8).orEmpty(),
                    autoRules = if (features.importAndAutoRules) currentData?.autoRules.orEmpty() else emptyList(),
                    showTaxTag = features.taxAndCalculators,
                    showReimbursable = features.reimbursementClaims,
                    showRecurring = features.subscriptionRadar,
                    isSaving = isSaving,
                    onDismiss = {
                        showAddEditSheet = false
                        editingTransactionId = null
                        editingTransactionTransient = null
                        editingSmsDraft = null
                    },
                    onSave = { txn ->
                        val existing = editingTransaction
                        val activeSmsDraft = editingSmsDraft
                        if (existing != null && existing.id.isNotBlank()) {
                            viewModel.updateTransaction(existing.id, txn) {
                                triggerSuccessFeedback(
                                    label = "Entry updated",
                                    detail = txn.merchant.takeIf { it.isNotBlank() }
                                )
                                showAddEditSheet = false
                                editingTransactionId = null
                                editingTransactionTransient = null
                            }
                        } else {
                            viewModel.addTransaction(txn) {
                                if (activeSmsDraft != null) {
                                    smsQueueStore.acceptDraft(featureScopeKey, activeSmsDraft.id)
                                    smsQueueStore.markFingerprintAccepted(featureScopeKey, activeSmsDraft.fingerprint)
                                    smsPendingDrafts = smsQueueStore.loadPendingDrafts(featureScopeKey)
                                }
                                triggerSuccessFeedback(
                                    label = "Entry saved",
                                    detail = txn.merchant.takeIf { it.isNotBlank() }
                                )
                                showAddEditSheet = false
                                editingTransactionId = null
                                editingTransactionTransient = null
                                editingSmsDraft = null
                            }
                        }
                    },
                    onDelete = { txn ->
                        showAddEditSheet = false
                        editingTransactionId = null
                        editingTransactionTransient = null
                        editingSmsDraft = null
                        pendingDeleteTransactionId = txn.id
                    },
                    onOpenPdfImport = {
                        showAddEditSheet = false
                        editingTransactionId = null
                        editingTransactionTransient = null
                        showPdfImportSheet = true
                    },
                    onOpenSmsImport = {
                        showAddEditSheet = false
                        editingTransactionId = null
                        editingTransactionTransient = null
                        openModuleSafely(FeatureKey.SMS_CAPTURE) {
                            showSmsInboxScreen = true
                        }
                    },
                    onOpenBulkImport = {
                        showAddEditSheet = false
                        editingTransactionId = null
                        editingTransactionTransient = null
                        openModuleSafely(FeatureKey.IMPORT_AND_AUTO_RULES) {
                            showBulkImportSheet = true
                        }
                    }
                )
            }

            if (showMonthSelectorSheet && currentData != null) {
                MonthSelectorSheet(
                    selectedMonthKey = currentData.pace.selectedMonthKey,
                    monthOptions = currentData.availableMonthOptions,
                    onSelectMonth = viewModel::selectMonth,
                    onJumpCurrentMonth = viewModel::jumpToCurrentMonth,
                    onDismiss = { showMonthSelectorSheet = false }
                )
            }

            val budgetRow = editingBudgetRow
            if (budgetRow != null) {
                CategoryLimitDialog(
                    row = budgetRow,
                    currencySymbol = currency,
                    isSaving = isSaving,
                    onSaveLimit = { newLimit ->
                        viewModel.updateCategoryLimit(
                            category = budgetRow.category,
                            existingBudgetId = budgetRow.budgetDocId,
                            newLimit = newLimit
                        ) {
                            editingBudgetCategory = null
                        }
                    },
                    onDismiss = { editingBudgetCategory = null }
                )
            }

            if (showGoalSheet) {
                AddEditGoalSheet(
                    existingGoal = editingGoal,
                    currencySymbol = currency,
                    isSaving = isSaving,
                    onDismiss = {
                        showGoalSheet = false
                        editingGoalId = null
                    },
                    onSave = { goal ->
                        viewModel.saveGoal(editingGoal?.id, goal) {
                            showGoalSheet = false
                            editingGoalId = null
                        }
                    },
                    onDelete = { goal ->
                        viewModel.deleteGoal(goal) {
                            showGoalSheet = false
                            editingGoalId = null
                        }
                    }
                )
            }

            val fundTarget = fundingGoalPair
            if (fundTarget != null) {
                FundGoalDialog(
                    goal = fundTarget.first,
                    isDeposit = fundTarget.second,
                    currencySymbol = currency,
                    isSaving = isSaving,
                    onConfirm = { delta ->
                        viewModel.adjustGoalBalance(fundTarget.first, delta) {
                            fundingGoalPair = null
                        }
                    },
                    onDismiss = { fundingGoalPair = null }
                )
            }

            val fromGoal = transferFromGoal
            if (fromGoal != null && currentData != null) {
                GoalTransferDialog(
                    goals = currentData.savingsGoals,
                    initialFromGoal = fromGoal,
                    currencySymbol = currency,
                    isSaving = isSaving,
                    onConfirmTransfer = { source, dest, amount ->
                        viewModel.transferBetweenGoals(source, dest, amount) {
                            transferFromGoal = null
                        }
                    },
                    onDismiss = { transferFromGoal = null }
                )
            }

            if (showCustomMixDialog && currentData != null) {
                CustomMixDialog(
                    initialNeeds = currentData.mix503020.targetNeeds,
                    initialWants = currentData.mix503020.targetWants,
                    initialSaved = currentData.mix503020.targetSaved,
                    isSaving = isSaving,
                    onSaveMix = { n, w, s ->
                        viewModel.updateMixTargets(n, w, s) {
                            showCustomMixDialog = false
                        }
                    },
                    onDismiss = { showCustomMixDialog = false }
                )
            }

            val deleteTarget = pendingDeleteTransaction
            if (deleteTarget != null) {
                DeleteTransactionDialog(
                    transaction = deleteTarget,
                    currencySymbol = currency,
                    isSaving = isSaving,
                    onConfirmDelete = {
                        supabaseClient.recordTombstone(userId, activeProfile.id, deleteTarget.id, deleteTarget.refNumber)
                        viewModel.deleteTransaction(deleteTarget) {
                            pendingDeleteTransactionId = null
                        }
                    },
                    onDismiss = { pendingDeleteTransactionId = null }
                )
            }

            if (showClearSampleConfirm && currentData != null) {
                ClearSampleDataDialog(
                    sampleCount = currentData.totalSampleItems,
                    isSaving = isSaving,
                    onConfirmClear = {
                        viewModel.clearSampleData {
                            showClearSampleConfirm = false
                        }
                    },
                    onDismiss = { showClearSampleConfirm = false }
                )
            }

            // --- Plumb v3 Sheets ---

            if (showSpotlightSheet && currentData != null) {
                QuickSpotlightSheet(
                    data = currentData,
                    privacyBlur = privacyBlur,
                    enabledJumps = enabledSpotlightJumps,
                    onQuickAdd = { parsed, onDone ->
                        viewModel.quickAddFromSpotlight(parsed, onDone)
                    },
                    onSelectTransaction = { txn ->
                        editingTransactionTransient = null
                        editingTransactionId = txn.id
                        showAddEditSheet = true
                    },
                    onJumpTool = ::handleSpotlightJump,
                    onDismiss = { showSpotlightSheet = false }
                )
            }

            if (showThemeStudioSheet) {
                ColorsAndBackgroundSheet(
                    themePref = themePref,
                    activeAccentId = effectiveAccentId,
                    customAccentHex = customAccentHex,
                    backgroundStyle = backgroundStyle,
                    cardSurface = cardSurface,
                    onSelectTheme = viewModel::setThemePreference,
                    onSelectAccent = viewModel::updateAccent,
                    onSelectCustomAccent = viewModel::updateCustomAccent,
                    onSelectBackgroundStyle = viewModel::setBackgroundStyle,
                    onSelectCardSurface = viewModel::setCardSurface,
                    onDismiss = { showThemeStudioSheet = false }
                )
            }

            if (showAccountsSheet && currentData != null) {
                AccountsNetWorthSheet(
                    data = currentData,
                    privacyBlur = privacyBlur,
                    isSaving = isSaving,
                    onSaveAccount = viewModel::saveAccount,
                    onDeleteAccount = { acct, onDone ->
                        supabaseClient.recordTombstone(userId, activeProfile.id, acct.id)
                        viewModel.deleteAccount(acct, onDone)
                    },
                    onPayCardBill = viewModel::payCreditCardBill,
                    onDismiss = { showAccountsSheet = false }
                )
            }

            if (showSplitsSheet && currentData != null) {
                SplitsAndIousSheet(
                    data = currentData,
                    privacyBlur = privacyBlur,
                    isSaving = isSaving,
                    onAddSplit = viewModel::addSplit,
                    onSaveGroupSplits = viewModel::saveGroupSettlementSplits,
                    onSettleSplit = { split, logToLedger ->
                        supabaseClient.recordTombstone(userId, activeProfile.id, split.id)
                        viewModel.settleSplit(split, logToLedger)
                    },
                    onUpdateUpiId = viewModel::updateUpiId,
                    onShareWhatsApp = { text ->
                        sharePlainText(context, "Plumb Split Summary", text)
                    },
                    onDismiss = { showSplitsSheet = false }
                )
            }

            val toolkitTab = activeToolkitTab
            if (toolkitTab != null && currentData != null) {
                FinancialToolkitSheet(
                    data = currentData,
                    initialTab = toolkitTab,
                    currencySymbol = currency,
                    onDismiss = { activeToolkitTabName = null }
                )
            }

            if (showHealthDetailSheet && currentData != null) {
                HealthScoreDetailSheet(
                    health = currentData.healthScore,
                    netWorth = currentData.netWorth,
                    currencySymbol = currency,
                    privacyBlur = privacyBlur,
                    onOpenToolkitRunway = {
                        showHealthDetailSheet = false
                        openModuleSafely(FeatureKey.TAX_AND_CALCULATORS) {
                            activeToolkitTabName = ToolkitTab.RUNWAY.name
                        }
                    },
                    onDismiss = { showHealthDetailSheet = false }
                )
            }

            if (showBulkImportSheet && currentData != null) {
                BulkImportSheet(
                    data = currentData,
                    isSaving = isSaving,
                    onPickTextOrCsvFile = {
                        openImportFileLauncher.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
                    },
                    pickedFileContent = pickedImportText,
                    onClearPickedContent = { pickedImportText = null },
                    onImportRows = viewModel::importParsedRows,
                    onOpenPdfImport = {
                        showBulkImportSheet = false
                        pickedImportText = null
                        showPdfImportSheet = true
                    },
                    onDismiss = {
                        showBulkImportSheet = false
                        pickedImportText = null
                    }
                )
            }

            if (showPdfImportSheet && currentData != null) {
                PdfStatementImportSheet(
                    data = currentData,
                    initialFileMeta = pickedPdfMetaAndBytes?.first,
                    initialBytes = pickedPdfMetaAndBytes?.second,
                    bankProfileStore = bankProfileStore,
                    isSaving = isSaving,
                    onPickPdfDocument = {
                        openPdfStatementLauncher.launch(arrayOf("application/pdf"))
                    },
                    onOpenManualEntry = {
                        editingTransactionId = null
                        editingTransactionTransient = null
                        showAddEditSheet = true
                    },
                    onOpenBulkTextImport = {
                        showBulkImportSheet = true
                    },
                    onImportDrafts = { drafts, bankName, targetAccount, onDone ->
                        viewModel.importPdfDrafts(drafts, bankName, targetAccount, onDone)
                    },
                    onDismiss = {
                        showPdfImportSheet = false
                        pickedPdfMetaAndBytes = null
                    }
                )
            }

            if (showAutoRulesSheet && currentData != null) {
                SmartAutoRulesSheet(
                    data = currentData,
                    isSaving = isSaving,
                    onAddRule = viewModel::addAutoRule,
                    onDeleteRule = viewModel::deleteAutoRule,
                    onLearnFromHistory = viewModel::learnRulesFromHistory,
                    onApplyToExisting = viewModel::applyAutoRulesToExisting,
                    onDismiss = { showAutoRulesSheet = false }
                )
            }

            if (showSubRadarSheet && currentData != null) {
                SubscriptionRadarSheet(
                    data = currentData,
                    privacyBlur = privacyBlur,
                    onTrackCandidate = viewModel::trackDetectedSubscription,
                    onLogRecurringAgain = viewModel::logRecurringAgain,
                    onDismiss = { showSubRadarSheet = false }
                )
            }

            if (showPdfBuilderSheet && currentData != null) {
                PdfReportBuilderSheet(
                    data = currentData,
                    onExportPdf = { config ->
                        pendingPdfConfig = config
                        showPdfBuilderSheet = false
                        val safeName = "Plumb_Report_${currentData.pace.selectedMonthKey}.pdf"
                        createPdfLauncher.launch(safeName)
                    },
                    onDismiss = { showPdfBuilderSheet = false }
                )
            }

            if (showBackupRestoreSheet && currentData != null) {
                BackupRestoreSheet(
                    data = currentData,
                    isSaving = isSaving,
                    onExportJson = {
                        val safeName = "plumb_backup_${FinTrackConstants.currentMonthKey()}.json"
                        createBackupJsonLauncher.launch(safeName)
                    },
                    onPickBackupFile = {
                        openBackupJsonLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                    },
                    pendingRestoreJson = pendingRestoreJson,
                    onConfirmRestore = { json, replaceExisting, onDone ->
                        viewModel.restoreBackup(json, replaceExisting) { restoredCount ->
                            syncHistory = supabaseClient.appendSyncHistory(
                                userId,
                                SyncHistoryEntry(
                                    profileId = activeProfile.id,
                                    profileName = activeProfile.name,
                                    direction = SyncDirection.JSON_RESTORE,
                                    status = SyncStatus.SUCCESS,
                                    summary = "${if (replaceExisting) "Replaced & restored" else "Merged"} $restoredCount item(s) from JSON file"
                                )
                            )
                            pendingRestoreJson = null
                            onDone()
                        }
                    },
                    onClearPendingRestore = { pendingRestoreJson = null },
                    onDismiss = {
                        showBackupRestoreSheet = false
                        pendingRestoreJson = null
                    }
                )
            }

            if (showProfileSwitcherSheet) {
                ProfileSwitcherSheet(
                    profiles = profiles,
                    activeProfileId = activeProfile.id,
                    onSelectProfile = { target ->
                        showProfileSwitcherSheet = false
                        if (target.isLocked) {
                            pendingUnlockTarget = target
                        } else {
                            activeProfileId = target.id
                            profileStore.setActiveProfileId(userId, target.id)
                            scope.launch {
                                snackbarHostState.showSnackbar("Switched to profile: ${target.name}")
                            }
                        }
                    },
                    onEditProfile = { target ->
                        showProfileSwitcherSheet = false
                        editingProfile = target
                    },
                    onAddProfile = {
                        showProfileSwitcherSheet = false
                        showCreateProfileSheet = true
                    },
                    onLockActiveNow = if (activeProfile.isLocked) {
                        {
                            showProfileSwitcherSheet = false
                            isProfileLockedOut = true
                        }
                    } else null,
                    onOpenSupabaseSync = { supabaseSheetTabName = SupabaseSheetTab.CLOUD_SYNC.name },
                    onDismiss = { showProfileSwitcherSheet = false }
                )
            }

            if (showCreateProfileSheet || editingProfile != null) {
                AddEditProfileSheet(
                    existingProfile = editingProfile,
                    canDelete = editingProfile != null && profiles.size > 1 && editingProfile?.id != ProfileStore.DEFAULT_PROFILE_ID,
                    onSaveNew = { name, colorHex, persona, lockMode, secret, lockOnLaunch ->
                        val (nextList, created) = profileStore.createProfile(
                            userId = userId,
                            existing = profiles,
                            name = name,
                            avatarColorHex = colorHex,
                            persona = persona,
                            lockMode = lockMode,
                            secret = secret,
                            lockOnLaunch = lockOnLaunch
                        )
                        profiles = nextList
                        activeProfileId = created.id
                        profileStore.setActiveProfileId(userId, created.id)
                        val newScope = "${userId}_${created.id}"
                        featureStore.save(newScope, persona, persona.defaultToggles, markSetupComplete = true)
                        scope.launch {
                            snackbarHostState.showSnackbar("Profile \"${created.name}\" created and active.")
                        }
                    },
                    onSaveEdit = { updated ->
                        profiles = profileStore.updateProfile(userId, profiles, updated)
                        if (updated.id == activeProfile.id) {
                            currentPersona = updated.persona
                            val nextToggles = if (updated.persona == UserPersona.CUSTOM) features else updated.persona.defaultToggles
                            features = nextToggles
                            featureStore.save(featureScopeKey, updated.persona, nextToggles, markSetupComplete = true)
                        }
                        scope.launch {
                            snackbarHostState.showSnackbar("Profile \"${updated.name}\" saved.")
                        }
                    },
                    onDelete = { idToDelete ->
                        profiles = profileStore.deleteProfile(userId, profiles, idToDelete)
                        activeProfileId = profileStore.getActiveProfileId(userId)
                        scope.launch {
                            snackbarHostState.showSnackbar("Profile deleted.")
                        }
                    },
                    onDismiss = {
                        showCreateProfileSheet = false
                        editingProfile = null
                    }
                )
            }

            val unlockTarget = pendingUnlockTarget
            if (unlockTarget != null) {
                ProfileUnlockDialog(
                    profile = unlockTarget,
                    reason = "Enter PIN or password to switch to ${unlockTarget.name}.",
                    onVerifySecret = { attempt -> profileStore.verifyProfileSecret(unlockTarget, attempt) },
                    onSuccess = {
                        activeProfileId = unlockTarget.id
                        profileStore.setActiveProfileId(userId, unlockTarget.id)
                        pendingUnlockTarget = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Switched to profile: ${unlockTarget.name}")
                        }
                    },
                    onDismiss = { pendingUnlockTarget = null }
                )
            }

            val activeSbTab = supabaseSheetTab
            if (activeSbTab != null && currentData != null) {
                SupabaseSyncSheet(
                    initialTab = activeSbTab,
                    isSupabaseConfigured = supabaseClient.isConfigured(),
                    supabaseUrl = supabaseClient.supabaseUrl,
                    defaultEmail = email,
                    vaultProfileSlot = supabaseClient.resolveVaultProfileId(activeProfile.id),
                    session = supabaseSession,
                    activeProfile = activeProfile,
                    lastRev = supabaseClient.loadLastRev(userId, activeProfile.id),
                    isSyncing = isSupabaseSyncing,
                    lastError = supabaseLastError,
                    syncHistory = syncHistory,
                    lastShareResult = lastShareResult,
                    onLinkWithGoogle = {
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        requestGoogleIdToken(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onToken = { idToken, rawNonce ->
                                scope.launch {
                                    val res = supabaseClient.signInWithGoogleIdToken(userId, idToken, rawNonce)
                                    isSupabaseSyncing = false
                                    res.onSuccess { sess ->
                                        supabaseSession = sess
                                        snackbarHostState.showSnackbar("Linked Google account with Supabase (${sess.email ?: "connected"}). Tap Sync Now.")
                                    }.onFailure { err ->
                                        supabaseLastError = err.localizedMessage ?: "Google link failed."
                                    }
                                }
                            },
                            onError = { msg ->
                                isSupabaseSyncing = false
                                supabaseLastError = msg
                            },
                            onCancelled = {
                                isSupabaseSyncing = false
                            }
                        )
                    },
                    onOpenSupabaseProviders = {
                        openExternalHttpsUrl(context, supabaseClient.authProvidersDashboardUrl())
                    },
                    onEmailSignIn = { em, pw ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val res = supabaseClient.signInWithEmail(userId, em, pw)
                            isSupabaseSyncing = false
                            res.onSuccess { sess ->
                                supabaseSession = sess
                                snackbarHostState.showSnackbar("Signed in to Supabase as ${sess.email ?: em}.")
                            }.onFailure { err ->
                                supabaseLastError = err.localizedMessage ?: "Sign-in failed."
                            }
                        }
                    },
                    onEmailSignUp = { em, pw ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val res = supabaseClient.signUpWithEmail(userId, em, pw)
                            isSupabaseSyncing = false
                            res.onSuccess { msg ->
                                supabaseSession = supabaseClient.loadSession(userId)
                                snackbarHostState.showSnackbar(msg)
                            }.onFailure { err ->
                                supabaseLastError = err.localizedMessage ?: "Sign-up failed."
                            }
                        }
                    },
                    onSendMagicLink = { em ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val res = supabaseClient.sendMagicLink(em)
                            isSupabaseSyncing = false
                            res.onSuccess { msg ->
                                snackbarHostState.showSnackbar(msg)
                            }.onFailure { err ->
                                supabaseLastError = err.localizedMessage ?: "Could not send magic link."
                            }
                        }
                    },
                    onSupabaseSignOut = {
                        supabaseClient.saveSession(userId, null)
                        supabaseSession = null
                        lastShareResult = null
                        supabaseLastError = null
                        scope.launch { snackbarHostState.showSnackbar("Signed out of Supabase sync.") }
                    },
                    onSyncNow = { pass ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val outcome = supabaseClient.syncVault(
                                firebaseUid = userId,
                                profileId = activeProfile.id,
                                dashboardData = currentData,
                                e2eePassphrase = pass
                            )
                            outcome.onSuccess { syncRes ->
                                if (syncRes.remoteDeletedTxIds.isNotEmpty()) {
                                    viewModel.batchDeleteTransactions(syncRes.remoteDeletedTxIds.toList())
                                }
                                val remoteDelta = syncRes.remotePayloadToMerge
                                if (remoteDelta != null && remoteDelta.totalItemCount > 0) {
                                    viewModel.mergeParsedPayload(remoteDelta, replaceExisting = false) { mergeRes ->
                                        isSupabaseSyncing = false
                                        val detail = if (mergeRes.isSuccess) {
                                            "Saved ${mergeRes.getOrDefault(0)} cloud items to Android ledger."
                                        } else {
                                            mergeRes.exceptionOrNull()?.localizedMessage
                                        }
                                        syncHistory = supabaseClient.appendSyncHistory(
                                            userId,
                                            SyncHistoryEntry(
                                                profileId = activeProfile.id,
                                                profileName = activeProfile.name,
                                                direction = syncRes.direction,
                                                status = if (mergeRes.isSuccess) SyncStatus.SUCCESS else SyncStatus.FAILED,
                                                rev = syncRes.newRev,
                                                summary = syncRes.summary,
                                                detail = detail
                                            )
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar(syncRes.summary)
                                        }
                                    }
                                } else {
                                    isSupabaseSyncing = false
                                    syncHistory = supabaseClient.appendSyncHistory(
                                        userId,
                                        SyncHistoryEntry(
                                            profileId = activeProfile.id,
                                            profileName = activeProfile.name,
                                            direction = syncRes.direction,
                                            status = SyncStatus.SUCCESS,
                                            rev = syncRes.newRev,
                                            summary = syncRes.summary
                                        )
                                    )
                                    snackbarHostState.showSnackbar(syncRes.summary)
                                }
                            }.onFailure { err ->
                                isSupabaseSyncing = false
                                val msg = err.localizedMessage ?: "Supabase sync failed."
                                supabaseLastError = msg
                                syncHistory = supabaseClient.appendSyncHistory(
                                    userId,
                                    SyncHistoryEntry(
                                        profileId = activeProfile.id,
                                        profileName = activeProfile.name,
                                        direction = SyncDirection.ERROR,
                                        status = SyncStatus.FAILED,
                                        rev = supabaseClient.loadLastRev(userId, activeProfile.id),
                                        summary = "Sync failed",
                                        detail = msg
                                    )
                                )
                            }
                        }
                    },
                    onOpenPcWeb = { openExternalHttpsUrl(context, PLUMB_PC_WEB_URL) },
                    onCopyPcWebUrl = {
                        copyToClipboard(context, "Plumb Web URL", PLUMB_PC_WEB_URL)
                        scope.launch { snackbarHostState.showSnackbar("PC Web link copied.") }
                    },
                    onSharePcWebUrl = {
                        sharePlainText(
                            context,
                            "Plumb Web for PC",
                            "Open Plumb on your PC browser to sync with Android: $PLUMB_PC_WEB_URL"
                        )
                    },
                    onGenerateShareCode = { pass ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val res = supabaseClient.createEncryptedShareCode(userId, currentData, pass)
                            isSupabaseSyncing = false
                            res.onSuccess { shareRes ->
                                lastShareResult = shareRes
                                copyToClipboard(context, "Plumb Share Code", shareRes.code)
                                syncHistory = supabaseClient.appendSyncHistory(
                                    userId,
                                    SyncHistoryEntry(
                                        profileId = activeProfile.id,
                                        profileName = activeProfile.name,
                                        direction = SyncDirection.PC_SHARE,
                                        status = SyncStatus.SUCCESS,
                                        summary = "Generated 24h encrypted PC share code ${shareRes.code}"
                                    )
                                )
                                snackbarHostState.showSnackbar("Encrypted share code ${shareRes.code} copied.")
                            }.onFailure { err ->
                                supabaseLastError = err.localizedMessage ?: "Could not create share code."
                            }
                        }
                    },
                    onReceiveShareCode = { code, pass ->
                        supabaseLastError = null
                        isSupabaseSyncing = true
                        scope.launch {
                            val res = supabaseClient.receiveEncryptedShareCode(userId, code, pass)
                            res.onSuccess { payload ->
                                viewModel.mergeParsedPayload(payload, replaceExisting = false) { mergeRes ->
                                    isSupabaseSyncing = false
                                    mergeRes.onSuccess { count ->
                                        syncHistory = supabaseClient.appendSyncHistory(
                                            userId,
                                            SyncHistoryEntry(
                                                profileId = activeProfile.id,
                                                profileName = activeProfile.name,
                                                direction = SyncDirection.PC_SHARE,
                                                status = SyncStatus.SUCCESS,
                                                summary = "Received & merged $count item(s) from PC share"
                                            )
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Merged $count items from PC Web share.")
                                        }
                                    }.onFailure { e ->
                                        supabaseLastError = e.localizedMessage ?: "Failed to save shared snapshot."
                                    }
                                }
                            }.onFailure { err ->
                                isSupabaseSyncing = false
                                supabaseLastError = err.localizedMessage ?: "Could not decrypt share code."
                            }
                        }
                    },
                    onCopyText = { text, toastMsg ->
                        copyToClipboard(context, "Plumb", text)
                        scope.launch { snackbarHostState.showSnackbar(toastMsg) }
                    },
                    onClearHistory = {
                        supabaseClient.clearSyncHistory(userId)
                        syncHistory = emptyList()
                        scope.launch { snackbarHostState.showSnackbar("Sync history cleared.") }
                    },
                    onDismiss = { supabaseSheetTabName = null }
                )
            }

            val infoSection = activeAppInfoSection
            if (infoSection != null) {
                AppInfoSheet(
                    initialSection = infoSection,
                    onDismiss = { activeAppInfoSectionName = null }
                )
            }

            if (showPersonaSheet) {
                PersonaOnboardingSheet(
                    currentPersona = currentPersona,
                    currentToggles = features,
                    isFirstLaunchSetup = isFirstLaunchPersona,
                    onApplyPersona = { chosenPersona, chosenToggles ->
                        currentPersona = chosenPersona
                        features = chosenToggles
                        featureStore.save(featureScopeKey, chosenPersona, chosenToggles, markSetupComplete = true)
                        if (featureScopeKey != userId) {
                            featureStore.save(userId, chosenPersona, chosenToggles, markSetupComplete = true)
                        }
                        profiles = profileStore.updateProfile(
                            userId,
                            profiles,
                            activeProfile.copy(persona = chosenPersona)
                        )
                        isFirstLaunchPersona = false
                        showPersonaSheet = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Profile set to ${chosenPersona.title} (${chosenToggles.enabledCount} features active)."
                            )
                        }
                    },
                    onDismiss = { showPersonaSheet = false }
                )
            }
            val disabledModule = disabledModulePrompt
            if (disabledModule != null) {
                DisabledModuleSheet(
                    featureKey = disabledModule,
                    onOpenSettings = {
                        disabledModulePromptName = null
                        selectTab(PlumbTab.SETTINGS)
                    },
                    onDismiss = { disabledModulePromptName = null }
                )
            }
            if (pendingWhatsNew && uiState is UiState.Success && !showPersonaSheet && activeAppInfoSection == null) {
                PlumbWhatsNewModal(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    onDismiss = {
                        releaseStore.markVersionSeen(BuildConfig.VERSION_CODE)
                        pendingWhatsNew = false
                    }
                )
            }

            PlumbSuccessBurst(
                event = activeSuccessEvent,
                onFinished = { finishedId ->
                    if (activeSuccessEvent?.id == finishedId) {
                        activeSuccessEvent = null
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
            )
            }
        }
    }
}

private fun openSystemNotificationSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }
}

private fun openExternalHttpsUrl(context: Context, url: String) {
    if (!url.startsWith("https://")) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareCsvReport(
    context: Context,
    monthLabel: String,
    csvContent: String
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_SUBJECT, "Plumb Export - $monthLabel")
        putExtra(Intent.EXTRA_TEXT, csvContent)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Export Plumb CSV"))
}

private fun sharePlainText(
    context: Context,
    subject: String,
    text: String
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(shareIntent, subject))
}
