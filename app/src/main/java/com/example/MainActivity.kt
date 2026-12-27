package com.example

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppEventType
import com.example.data.AppGrowthHelper
import com.example.data.MAX_SCREENSHOTS_PER_CHECK
import com.example.data.PromptOpportunity
import com.example.data.PromptOutcome
import com.example.data.SuggestionType
import com.example.data.VerdictLanguage
import com.example.data.configureAppCheck
import com.example.ui.components.AutoSuggestionDialog
import com.example.ui.components.SettingsLockGate
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ScamGuideScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.VerdictScreen
import com.example.ui.theme.ScamCheckTheme
import com.example.viewmodel.AnalysisUiState
import com.example.viewmodel.ScamCheckViewModel
import java.io.File
import java.util.Locale

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHECK(R.string.nav_check, Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_check"),
    HISTORY(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {

    private val viewModel: ScamCheckViewModel by viewModels()

    private var pendingShortcutAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        splashScreen.setKeepOnScreenCondition { !viewModel.hasLoadedPreferences.value }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            splashViewProvider.view.animate()
                .alpha(0f)
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(260L)
                .withEndAction { splashViewProvider.remove() }
                .start()
        }

        // STEP 1: Mandatory App Check init with launch intent BEFORE Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            ScamCheckTheme(highContrast = prefs.seniorComfortMode) {
                ScamCheckApp(
                    viewModel = viewModel,
                    pendingShortcutAction = pendingShortcutAction,
                    onConsumeShortcutAction = { pendingShortcutAction = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            "com.soloprono.scamcheck.ACTION_PICK_SCREENSHOT",
            "com.soloprono.scamcheck.ACTION_CHECK_CLIPBOARD",
            "com.soloprono.scamcheck.ACTION_OPEN_SETTINGS" -> {
                pendingShortcutAction = intent.action
            }
            Intent.ACTION_SEND -> {
                val mime = intent.type.orEmpty()
                when {
                    mime.startsWith("image/") -> {
                        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(Intent.EXTRA_STREAM)
                        }
                        if (uri != null) {
                            viewModel.checkScreenshot(uri)
                        }
                    }
                    mime.startsWith("text/") -> {
                        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                        if (sharedText.isNotBlank()) {
                            viewModel.updateTextInput(sharedText)
                            viewModel.checkText(sharedText)
                        }
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val mime = intent.type.orEmpty()
                if (mime.startsWith("image/")) {
                    val uris: List<Uri> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                    }.orEmpty().filterNotNull()
                    if (uris.isNotEmpty()) {
                        viewModel.checkScreenshots(uris)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScamCheckApp(
    viewModel: ScamCheckViewModel,
    pendingShortcutAction: String?,
    onConsumeShortcutAction: () -> Unit
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val hasLoadedPreferences by viewModel.hasLoadedPreferences.collectAsStateWithLifecycle()
    val forceWizardOpen by viewModel.forceWizardOpen.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val textInput by viewModel.textInput.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val followUpAnswer by viewModel.followUpAnswer.collectAsStateWithLifecycle()
    val isAskingFollowUp by viewModel.isAskingFollowUp.collectAsStateWithLifecycle()
    val engagementState by viewModel.engagementState.collectAsStateWithLifecycle()
    val recentEvents by viewModel.recentEvents.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val activeSuggestion by viewModel.activeSuggestion.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.CHECK) }
    var showScamGuide by remember { mutableStateOf(false) }
    var settingsUnlocked by remember { mutableStateOf(false) }
    var pendingPostQuizOpportunity by remember { mutableStateOf(false) }
    var verdictUsedFamilyHelp by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentTab, preferences.hasGuardianPin) {
        if (currentTab != AppTab.SETTINGS || !preferences.hasGuardianPin) {
            settingsUnlocked = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_SCREENSHOTS_PER_CHECK)
    ) { uris ->
        if (uris.isNotEmpty()) {
            currentTab = AppTab.CHECK
            showScamGuide = false
            viewModel.checkScreenshots(uris)
        }
    }

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        pendingCameraUriString = null
        if (success && uri != null) {
            currentTab = AppTab.CHECK
            showScamGuide = false
            viewModel.checkScreenshots(listOf(uri), sourceLabel = "camera")
        }
    }

    val context = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val baseResources = LocalResources.current

    val targetLocale = remember(preferences.verdictLanguage, baseConfig) {
        val deviceLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            baseConfig.locales.get(0) ?: Locale.getDefault()
        } else {
            @Suppress("DEPRECATION")
            baseConfig.locale ?: Locale.getDefault()
        }
        preferences.verdictLanguage.toUiLocale(deviceLocale)
    }

    val (localizedConfig, localizedResources) = remember(context, baseConfig, baseResources, targetLocale) {
        val currentConfigLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            baseConfig.locales.get(0)
        } else {
            @Suppress("DEPRECATION")
            baseConfig.locale
        }
        val configMatches = currentConfigLocale?.language.equals(targetLocale.language, ignoreCase = true) &&
            (targetLocale.country.isEmpty() || currentConfigLocale?.country.equals(targetLocale.country, ignoreCase = true))
        if (configMatches) {
            baseConfig to baseResources
        } else {
            val updatedConfig = Configuration(baseConfig).apply {
                setLocale(targetLocale)
                setLayoutDirection(targetLocale)
            }
            val localizedContext = context.createConfigurationContext(updatedConfig)
            updatedConfig to localizedContext.resources
        }
    }

    val targetLayoutDirection = remember(targetLocale) {
        if (android.text.TextUtils.getLayoutDirectionFromLocale(targetLocale) == android.view.View.LAYOUT_DIRECTION_RTL) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        }
    }

    LaunchedEffect(pendingShortcutAction) {
        when (pendingShortcutAction) {
            "com.soloprono.scamcheck.ACTION_PICK_SCREENSHOT" -> {
                viewModel.skipSetupWizard()
                currentTab = AppTab.CHECK
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
                onConsumeShortcutAction()
            }
            "com.soloprono.scamcheck.ACTION_CHECK_CLIPBOARD" -> {
                viewModel.skipSetupWizard()
                currentTab = AppTab.CHECK
                val text = com.example.data.ShareHelper.readClipboardText(context)
                if (text.isNotBlank()) {
                    viewModel.updateTextInput(text)
                    viewModel.checkText(text)
                } else {
                    viewModel.showMessage(localizedResources.getString(R.string.clipboard_empty_toast))
                }
                onConsumeShortcutAction()
            }
            "com.soloprono.scamcheck.ACTION_OPEN_SETTINGS" -> {
                viewModel.skipSetupWizard()
                currentTab = AppTab.SETTINGS
                showScamGuide = false
                onConsumeShortcutAction()
            }
        }
    }

    LaunchedEffect(analysisState) {
        if (analysisState is AnalysisUiState.Analyzing) {
            currentTab = AppTab.CHECK
            verdictUsedFamilyHelp = false
        } else if (analysisState is AnalysisUiState.Idle) {
            verdictUsedFamilyHelp = false
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Do not interrupt an incoming Share Sheet check with the first-launch wizard
    val showingSetupWizard = hasLoadedPreferences &&
        (forceWizardOpen || (!preferences.onboardingCompleted && analysisState is AnalysisUiState.Idle))

    val showingVerdict = analysisState !is AnalysisUiState.Idle && currentTab == AppTab.CHECK && !showScamGuide
    val showingScamGuide = showScamGuide

    BackHandler(enabled = currentTab != AppTab.CHECK && !showingSetupWizard && !showingScamGuide && !showingVerdict) {
        currentTab = AppTab.CHECK
    }
    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(baseDensity, preferences.seniorComfortMode) {
        if (preferences.seniorComfortMode) {
            Density(
                density = baseDensity.density,
                fontScale = maxOf(baseDensity.fontScale, 1.24f)
            )
        } else {
            baseDensity
        }
    }

    CompositionLocalProvider(
        LocalConfiguration provides localizedConfig,
        LocalResources provides localizedResources,
        LocalDensity provides effectiveDensity,
        LocalLayoutDirection provides targetLayoutDirection
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showingVerdict && !showingSetupWizard && !showingScamGuide) {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentTab = tab
                                            showScamGuide = false
                                            if (tab != AppTab.CHECK && analysisState is AnalysisUiState.Ready) {
                                                viewModel.resetAnalysis()
                                            }
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !showingVerdict && !showingSetupWizard && !showingScamGuide) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        currentTab = tab
                                        showScamGuide = false
                                        if (tab != AppTab.CHECK && analysisState is AnalysisUiState.Ready) {
                                            viewModel.resetAnalysis()
                                        }
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    val screenRouteKey = when {
                        showingSetupWizard -> "wizard"
                        showingScamGuide -> "guide"
                        currentTab == AppTab.CHECK && showingVerdict -> "verdict"
                        else -> currentTab.name
                    }

                    AnimatedContent(
                        targetState = screenRouteKey,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(240)) +
                                slideInVertically(animationSpec = tween(240)) { it / 28 }) togetherWith
                                fadeOut(animationSpec = tween(170))
                        },
                        label = "main_screen_transition",
                        modifier = Modifier.weight(1f)
                    ) { routeKey ->
                        when (routeKey) {
                            "wizard" -> {
                                SetupWizardScreen(
                                    initialPreferences = preferences,
                                    onSkip = {
                                        viewModel.skipSetupWizard()
                                    },
                                    onComplete = { familyName, familyPhone, backupName, backupPhone, region, lang ->
                                        currentTab = AppTab.CHECK
                                        viewModel.completeSetupWizard(
                                            familyName = familyName,
                                            familyPhone = familyPhone,
                                            backupFamilyName = backupName,
                                            backupFamilyPhone = backupPhone,
                                            region = region,
                                            verdictLanguage = lang
                                        )
                                    },
                                    onShowMessage = { msg -> viewModel.showMessage(msg) }
                                )
                            }
                            "guide" -> {
                                ScamGuideScreen(
                                    preferences = preferences,
                                    onBack = {
                                        showScamGuide = false
                                        if (pendingPostQuizOpportunity) {
                                            pendingPostQuizOpportunity = false
                                            viewModel.evaluatePromptOpportunity(
                                                opportunity = PromptOpportunity.POST_QUIZ_COMPLETION,
                                                isOnboardingOrBusy = showingSetupWizard
                                            )
                                        }
                                    },
                                    onQuizCompleted = {
                                        viewModel.trackEvent(AppEventType.GUIDE_QUIZ_COMPLETED)
                                        pendingPostQuizOpportunity = true
                                    }
                                )
                            }
                            "verdict" -> {
                                    VerdictScreen(
                                        state = analysisState,
                                        preferences = preferences,
                                        followUpAnswer = followUpAnswer,
                                        isAskingFollowUp = isAskingFollowUp,
                                        onAskFollowUp = { report, question ->
                                            viewModel.askVerdictFollowUp(report, question)
                                        },
                                        onBack = {
                                            val wasReady = analysisState is AnalysisUiState.Ready
                                            val usedFamily = verdictUsedFamilyHelp
                                            verdictUsedFamilyHelp = false
                                            viewModel.resetAnalysis()
                                            if (wasReady) {
                                                val opp = if (usedFamily) {
                                                    PromptOpportunity.POST_FAMILY_HELP
                                                } else {
                                                    PromptOpportunity.CALM_HOME_RETURN
                                                }
                                                viewModel.evaluatePromptOpportunity(
                                                    opportunity = opp,
                                                    isOnboardingOrBusy = showingSetupWizard
                                                )
                                            }
                                        },
                                        onRetryAi = { textOnly -> viewModel.retryCurrentWithAi(textOnly) },
                                        onFlagReport = { report, reason, note ->
                                            viewModel.flagReport(report, reason, note)
                                        },
                                        onAddSafeListItem = { item, toast ->
                                            viewModel.addSafeListItem(item, toast)
                                        },
                                        onOpenSettings = {
                                            verdictUsedFamilyHelp = false
                                            viewModel.resetAnalysis()
                                            currentTab = AppTab.SETTINGS
                                            showScamGuide = false
                                        },
                                        onShowMessage = { msg -> viewModel.showMessage(msg) },
                                        onTrackEvent = { type, detail ->
                                            if (type == AppEventType.FAMILY_SHARED) {
                                                verdictUsedFamilyHelp = true
                                            }
                                            viewModel.trackEvent(type, detail)
                                        }
                                    )
                                }
                            AppTab.HISTORY.name -> {
                                HistoryScreen(
                                    items = history,
                                    preferences = preferences,
                                    onOpenReport = { report ->
                                        viewModel.openHistoryReport(report)
                                        currentTab = AppTab.CHECK
                                        showScamGuide = false
                                    },
                                    onDeleteReport = { id -> viewModel.deleteHistoryItem(id) },
                                    onClearAll = { viewModel.clearAllHistory() }
                                )
                            }
                            AppTab.SETTINGS.name -> {
                                if (preferences.hasGuardianPin && !settingsUnlocked) {
                                    SettingsLockGate(
                                        preferences = preferences,
                                        onUnlocked = { settingsUnlocked = true },
                                        onResetPinCleared = {
                                            viewModel.clearGuardianPin(
                                                localizedResources.getString(R.string.guardian_reset_success_toast)
                                            )
                                        },
                                        onOpenScamGuide = { showScamGuide = true }
                                    )
                                } else {
                                    SettingsScreen(
                                        preferences = preferences,
                                        onSaveFamilyContact = { name, phone, bName, bPhone ->
                                            viewModel.saveFamilyContact(name, phone, bName, bPhone)
                                        },
                                        onSelectEngineMode = { viewModel.setEngineMode(it) },
                                        onToggleRedactPii = { viewModel.setRedactPii(it) },
                                        onSelectRegion = { viewModel.setRegion(it) },
                                        onSelectVerdictLanguage = { viewModel.setVerdictLanguage(it) },
                                        onToggleSlowSpeech = { viewModel.setSlowSpeech(it) },
                                        onToggleAutoReadWarnings = { viewModel.setAutoReadWarnings(it) },
                                        onToggleSeniorComfortMode = { viewModel.setSeniorComfortMode(it) },
                                        onAddSafeListItem = { item, toast -> viewModel.addSafeListItem(item, toast) },
                                        onRemoveSafeListItem = { viewModel.removeSafeListItem(it) },
                                        onSetGuardianPin = { pin, toast -> viewModel.setGuardianPin(pin, toast) },
                                        onDisableGuardianPin = { toast -> viewModel.clearGuardianPin(toast) },
                                        onOpenScamGuide = { showScamGuide = true },
                                        onOpenSetupWizard = { viewModel.reopenSetupWizard() },
                                        onShowMessage = { msg -> viewModel.showMessage(msg) },
                                        engagementState = engagementState,
                                        recentEvents = recentEvents,
                                        isCheckingUpdate = isCheckingUpdate,
                                        onShareApp = {
                                            AppGrowthHelper.shareApp(context, preferences.verdictLanguage)
                                        },
                                        onRateApp = {
                                            val act = context as? Activity
                                            if (act != null) {
                                                AppGrowthHelper.launchInAppReviewOrStore(
                                                    activity = act,
                                                    fallbackToStoreOnError = true
                                                ) { opened ->
                                                    if (opened) {
                                                        viewModel.showMessage(
                                                            localizedResources.getString(R.string.settings_rate_thanks_toast)
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onCheckUpdates = {
                                            viewModel.manualCheckForUpdate { updateInfo ->
                                                when {
                                                    updateInfo == null -> {
                                                        viewModel.showMessage(
                                                            localizedResources.getString(R.string.settings_update_unavailable_toast)
                                                        )
                                                    }
                                                    !updateInfo.isUpdateAvailable -> {
                                                        viewModel.showMessage(
                                                            localizedResources.getString(R.string.settings_update_latest_toast)
                                                        )
                                                    }
                                                    else -> {
                                                        viewModel.showMessage(
                                                            localizedResources.getString(
                                                                R.string.settings_update_available_toast,
                                                                updateInfo.availableVersionCode
                                                            )
                                                        )
                                                        AppGrowthHelper.openPlayStoreListing(context)
                                                    }
                                                }
                                            }
                                        },
                                        onClearEventLog = {
                                            viewModel.clearEventLog(
                                                localizedResources.getString(R.string.settings_activity_log_cleared_toast)
                                            )
                                        }
                                    )
                                }
                            }
                            else -> {
                                HomeScreen(
                                    preferences = preferences,
                                    textInput = textInput,
                                    onTextInputChange = { viewModel.updateTextInput(it) },
                                    onPickScreenshot = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onScanCamera = {
                                        runCatching {
                                            val scansDir = File(context.cacheDir, "scans").apply { mkdirs() }
                                            val captureFile = File(scansDir, "camera_${System.currentTimeMillis()}.jpg")
                                            val captureUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                captureFile
                                            )
                                            pendingCameraUriString = captureUri.toString()
                                            cameraLauncher.launch(captureUri)
                                        }.onFailure {
                                            pendingCameraUriString = null
                                            viewModel.showMessage(
                                                localizedResources.getString(R.string.camera_unavailable_toast)
                                            )
                                        }
                                    },
                                    onAnalyzeText = { viewModel.checkText(it) },
                                    onOpenScamGuide = { showScamGuide = true },
                                    onOpenSettings = {
                                        currentTab = AppTab.SETTINGS
                                        showScamGuide = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            activeSuggestion?.let { decision ->
                AutoSuggestionDialog(
                    decision = decision,
                    availableUpdate = availableUpdate,
                    onAccept = {
                        viewModel.respondToSuggestion(decision, PromptOutcome.ACCEPTED)
                        when (decision.type) {
                            SuggestionType.UPDATE -> AppGrowthHelper.openPlayStoreListing(context)
                            SuggestionType.RATE_APP -> {
                                val act = context as? Activity
                                if (act != null) {
                                    AppGrowthHelper.launchInAppReviewOrStore(
                                        activity = act,
                                        fallbackToStoreOnError = false
                                    ) {}
                                }
                            }
                            SuggestionType.SHARE_APP -> AppGrowthHelper.shareApp(context, preferences.verdictLanguage)
                        }
                    },
                    onSnooze = {
                        viewModel.respondToSuggestion(decision, PromptOutcome.SNOOZED)
                    },
                    onNeverAsk = {
                        viewModel.respondToSuggestion(decision, PromptOutcome.NEVER_ASK)
                    }
                )
            }
        }
    }
}
