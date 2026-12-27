package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiOutcome
import com.example.data.AppEventRecord
import com.example.data.AppEventType
import com.example.data.AppGrowthHelper
import com.example.data.AvailableUpdateInfo
import com.example.data.EngineMode
import com.example.data.EngagementRepository
import com.example.data.EngagementState
import com.example.data.GuardianPinHelper
import com.example.data.LocalOcrScanner
import com.example.data.PreferencesRepository
import com.example.data.PromptDecision
import com.example.data.PromptOpportunity
import com.example.data.PromptOutcome
import com.example.data.PromptSchedulerEngine
import com.example.data.RegionPreset
import com.example.data.RepeatScammerDetector
import com.example.data.RepeatScammerMatch
import com.example.data.ScanHistoryDatabase
import com.example.data.ScanHistoryRepository
import com.example.data.ScanReport
import com.example.data.ScamAiAnalyzer
import com.example.data.ScamRulesEngine
import com.example.data.UrlUnshortener
import com.example.data.UserPreferences
import com.example.data.VerdictFollowUpAdvisor
import com.example.data.VerdictLanguage
import com.example.data.VerdictLevel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Analyzing(val stage: AnalysisStage, val previewText: String = "") : AnalysisUiState
    data class Ready(
        val report: ScanReport,
        val isFreshResult: Boolean = false,
        val repeatMatch: RepeatScammerMatch? = null
    ) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

enum class AnalysisStage {
    READING_IMAGE,
    TRACING_LINKS,
    RUNNING_AI,
    SWITCHING_BACKUP
}

class ScamCheckViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val historyRepo = ScanHistoryRepository(ScanHistoryDatabase.getInstance(application).dao())
    private val engagementRepo = EngagementRepository(application)
    private val aiAnalyzer = ScamAiAnalyzer()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    val engagementState: StateFlow<EngagementState> = engagementRepo.engagementState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EngagementState()
    )

    val recentEvents: StateFlow<List<AppEventRecord>> = engagementRepo.recentEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _availableUpdate = MutableStateFlow<AvailableUpdateInfo?>(null)
    val availableUpdate: StateFlow<AvailableUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _activeSuggestion = MutableStateFlow<PromptDecision?>(null)
    val activeSuggestion: StateFlow<PromptDecision?> = _activeSuggestion.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _hasLoadedPreferences = MutableStateFlow(false)
    val hasLoadedPreferences: StateFlow<Boolean> = _hasLoadedPreferences.asStateFlow()

    private val _forceWizardOpen = MutableStateFlow(false)
    val forceWizardOpen: StateFlow<Boolean> = _forceWizardOpen.asStateFlow()

    val history: StateFlow<List<ScanReport>> = historyRepo.history
        .map { entities -> entities.map { historyRepo.entityToModel(it) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _textInput = MutableStateFlow("")
    val textInput: StateFlow<String> = _textInput.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _followUpAnswer = MutableStateFlow<String?>(null)
    val followUpAnswer: StateFlow<String?> = _followUpAnswer.asStateFlow()

    private val _isAskingFollowUp = MutableStateFlow(false)
    val isAskingFollowUp: StateFlow<Boolean> = _isAskingFollowUp.asStateFlow()

    private var activeJob: Job? = null
    private var followUpJob: Job? = null
    private var lastBitmapPath: String? = null
    private var lastQrValues: List<String> = emptyList()
    private var shownPromptThisSession = false

    private fun localizedString(
        language: VerdictLanguage,
        resId: Int,
        vararg formatArgs: Any
    ): String {
        val app = getApplication<Application>()
        val locale = language.toUiLocale()
        val cfg = android.content.res.Configuration(app.resources.configuration).apply {
            setLocale(locale)
        }
        val res = app.createConfigurationContext(cfg).resources
        return if (formatArgs.isEmpty()) {
            res.getString(resId)
        } else {
            res.getString(resId, *formatArgs)
        }
    }

    init {
        viewModelScope.launch {
            prefsRepo.preferences.first()
            _hasLoadedPreferences.value = true
        }
        viewModelScope.launch {
            engagementRepo.loadInitialEvents()
            // Log app launch engagement once per process ViewModel — never trigger a popup on APP_START
            engagementRepo.recordEvent(AppEventType.APP_OPEN)
        }
        viewModelScope.launch {
            _availableUpdate.value = AppGrowthHelper.checkAvailablePlayUpdate(application)
        }
    }

    fun updateTextInput(value: String) {
        _textInput.value = value
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun reopenSetupWizard() {
        _forceWizardOpen.value = true
    }

    fun skipSetupWizard() {
        _forceWizardOpen.value = false
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun completeSetupWizard(
        familyName: String,
        familyPhone: String,
        backupFamilyName: String,
        backupFamilyPhone: String,
        region: RegionPreset,
        verdictLanguage: VerdictLanguage
    ) {
        _forceWizardOpen.value = false
        viewModelScope.launch {
            prefsRepo.completeOnboarding(
                familyName = familyName,
                familyPhone = familyPhone,
                backupFamilyName = backupFamilyName,
                backupFamilyPhone = backupFamilyPhone,
                region = region,
                verdictLanguage = verdictLanguage
            )
            _snackbarMessage.value = if (familyName.isNotBlank()) {
                localizedString(
                    verdictLanguage,
                    com.example.R.string.vm_setup_complete_named,
                    familyName.trim()
                )
            } else {
                localizedString(
                    verdictLanguage,
                    com.example.R.string.vm_setup_complete_default
                )
            }
        }
    }

    fun openHistoryReport(report: ScanReport) {
        followUpJob?.cancel()
        _followUpAnswer.value = null
        _isAskingFollowUp.value = false
        lastBitmapPath = report.screenshotCachePath
        lastQrValues = report.links.filter { it.isQrCode }.map { it.value }
        val priorHistory = history.value.filter { it.id != report.id && it.timestampMs <= report.timestampMs }
        val repeatMatch = RepeatScammerDetector.findRepeatMatch(
            extractedText = report.extractedText,
            links = report.links,
            history = priorHistory,
            excludeReportId = report.id
        )
        _analysisState.value = AnalysisUiState.Ready(
            report = report,
            isFreshResult = false,
            repeatMatch = repeatMatch
        )
    }

    fun resetAnalysis() {
        activeJob?.cancel()
        followUpJob?.cancel()
        _followUpAnswer.value = null
        _isAskingFollowUp.value = false
        _analysisState.value = AnalysisUiState.Idle
    }

    fun checkScreenshot(uri: Uri) {
        checkScreenshots(listOf(uri))
    }

    fun checkScreenshots(uris: List<Uri>, sourceLabel: String = "screenshots") {
        val limited = uris.distinct().take(com.example.data.MAX_SCREENSHOTS_PER_CHECK)
        if (limited.isEmpty()) return
        activeJob?.cancel()
        followUpJob?.cancel()
        _followUpAnswer.value = null
        _isAskingFollowUp.value = false
        activeJob = viewModelScope.launch {
            engagementRepo.recordEvent(AppEventType.CHECK_STARTED, "$sourceLabel:${limited.size}")
            _analysisState.value = AnalysisUiState.Analyzing(AnalysisStage.READING_IMAGE)
            val context = getApplication<Application>()
            val prefs = prefsRepo.preferences.first()
            val extraction = LocalOcrScanner.extractFromUris(context, limited)
            if (extraction.bitmaps.isEmpty()) {
                engagementRepo.recordEvent(AppEventType.CHECK_ERROR, "ocr_empty")
                _analysisState.value = AnalysisUiState.Error(
                    localizedString(prefs.verdictLanguage, com.example.R.string.vm_ocr_empty_error)
                )
                return@launch
            }
            lastBitmapPath = extraction.cachedFilePath
            lastQrValues = extraction.qrValues

            val baseline = ScamRulesEngine.analyzeOffline(
                extractedText = extraction.extractedText,
                qrValues = extraction.qrValues,
                region = prefs.region,
                language = prefs.verdictLanguage,
                trustedSafeItems = prefs.trustedSafeItems,
                screenshotCachePath = extraction.cachedFilePath
            )

            runTieredAnalysis(
                bitmaps = extraction.bitmaps,
                baseline = baseline,
                prefs = prefs,
                forceTextOnly = prefs.engineMode == EngineMode.PRIVACY_TEXT_ONLY
            )
        }
    }

    fun checkText(rawText: String) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) {
            _snackbarMessage.value = localizedString(
                preferences.value.verdictLanguage,
                com.example.R.string.vm_enter_text_first
            )
            return
        }
        activeJob?.cancel()
        followUpJob?.cancel()
        _followUpAnswer.value = null
        _isAskingFollowUp.value = false
        activeJob = viewModelScope.launch {
            engagementRepo.recordEvent(AppEventType.CHECK_STARTED, "text")
            lastBitmapPath = null
            lastQrValues = emptyList()
            val prefs = prefsRepo.preferences.first()
            val baseline = ScamRulesEngine.analyzeOffline(
                extractedText = cleaned,
                qrValues = emptyList(),
                region = prefs.region,
                language = prefs.verdictLanguage,
                trustedSafeItems = prefs.trustedSafeItems,
                screenshotCachePath = null
            )
            runTieredAnalysis(
                bitmaps = emptyList(),
                baseline = baseline,
                prefs = prefs,
                forceTextOnly = true
            )
        }
    }

    fun retryCurrentWithAi(forceTextOnly: Boolean) {
        val current = (_analysisState.value as? AnalysisUiState.Ready)?.report ?: return
        activeJob?.cancel()
        followUpJob?.cancel()
        _followUpAnswer.value = null
        _isAskingFollowUp.value = false
        activeJob = viewModelScope.launch {
            val prefs = prefsRepo.preferences.first()
            val bitmap = if (!forceTextOnly) {
                LocalOcrScanner.decodeCachedBitmap(current.screenshotCachePath ?: lastBitmapPath)
            } else {
                null
            }
            val baseline = ScamRulesEngine.analyzeOffline(
                extractedText = current.extractedText,
                qrValues = lastQrValues,
                region = prefs.region,
                language = prefs.verdictLanguage,
                trustedSafeItems = prefs.trustedSafeItems,
                screenshotCachePath = current.screenshotCachePath ?: lastBitmapPath
            )
            runTieredAnalysis(
                bitmaps = listOfNotNull(bitmap),
                baseline = baseline,
                prefs = prefs,
                forceTextOnly = forceTextOnly,
                ignoreOfflineSetting = true,
                existingReportId = current.id
            )
        }
    }

    private suspend fun runTieredAnalysis(
        bitmaps: List<android.graphics.Bitmap>,
        baseline: ScanReport,
        prefs: UserPreferences,
        forceTextOnly: Boolean,
        ignoreOfflineSetting: Boolean = false,
        existingReportId: Long = 0L
    ) {
        val isVi = prefs.verdictLanguage.resolveEffective() == VerdictLanguage.VI
        val canUseNetwork = prefs.engineMode != EngineMode.OFFLINE_ONLY || ignoreOfflineSetting
        val hasShortenedLinks = baseline.links.any { ScamRulesEngine.isShortenerUrl(it.value) }
        val unshortenedBaseline = if (canUseNetwork && hasShortenedLinks) {
            _analysisState.value = AnalysisUiState.Analyzing(
                stage = AnalysisStage.TRACING_LINKS,
                previewText = baseline.extractedText.take(120)
            )
            val resolutions = UrlUnshortener.resolveShortenedLinks(baseline.links)
            ScamRulesEngine.applyUnshortenedLinks(
                report = baseline,
                resolutions = resolutions,
                trustedSafeItems = prefs.trustedSafeItems,
                isVi = isVi
            )
        } else {
            baseline
        }

        val priorHistory = runCatching {
            historyRepo.history.first().map { historyRepo.entityToModel(it) }
        }.getOrDefault(emptyList())
        val repeatMatch = RepeatScammerDetector.findRepeatMatch(
            extractedText = unshortenedBaseline.extractedText,
            links = unshortenedBaseline.links,
            history = priorHistory,
            excludeReportId = existingReportId
        )
        val escalatedBaseline = RepeatScammerDetector.applyRepeatEscalation(
            report = unshortenedBaseline,
            match = repeatMatch,
            isVi = isVi
        ).let { report ->
            if (existingReportId > 0L) report.copy(id = existingReportId) else report
        }

        if (prefs.engineMode == EngineMode.OFFLINE_ONLY && !ignoreOfflineSetting) {
            val offlineMsg = localizedString(
                prefs.verdictLanguage,
                com.example.R.string.vm_offline_mode_notice
            )
            val saved = saveAndReturn(escalatedBaseline.copy(fallbackNotice = offlineMsg))
            recordCompletedVerdictEvent(saved)
            _analysisState.value = AnalysisUiState.Ready(
                report = saved,
                isFreshResult = true,
                repeatMatch = repeatMatch
            )
            return
        }

        _analysisState.value = AnalysisUiState.Analyzing(
            stage = AnalysisStage.RUNNING_AI,
            previewText = escalatedBaseline.extractedText.take(120)
        )

        val outcome = aiAnalyzer.analyze(
            bitmaps = bitmaps,
            baseline = escalatedBaseline,
            region = prefs.region,
            language = prefs.verdictLanguage,
            textOnlyPrivacyMode = forceTextOnly,
            redactPii = prefs.redactPiiBeforeCloud,
            onSwitchingToBackup = {
                _analysisState.value = AnalysisUiState.Analyzing(
                    stage = AnalysisStage.SWITCHING_BACKUP,
                    previewText = escalatedBaseline.extractedText.take(120)
                )
            }
        )

        val rawFinalReport = when (outcome) {
            is AiOutcome.Success -> outcome.report
            is AiOutcome.Unavailable -> {
                val unavailableMsg = localizedString(
                    prefs.verdictLanguage,
                    com.example.R.string.vm_ai_unavailable_notice
                )
                escalatedBaseline.copy(
                    fallbackNotice = unavailableMsg,
                    aiErrorDetail = outcome.reason
                )
            }
        }
        val finalReport = RepeatScammerDetector.applyRepeatEscalation(
            report = rawFinalReport,
            match = repeatMatch,
            isVi = isVi
        ).let { report ->
            if (existingReportId > 0L) report.copy(id = existingReportId) else report
        }

        val saved = saveAndReturn(finalReport)
        recordCompletedVerdictEvent(saved)
        _analysisState.value = AnalysisUiState.Ready(
            report = saved,
            isFreshResult = true,
            repeatMatch = repeatMatch
        )
    }

    private suspend fun recordCompletedVerdictEvent(report: ScanReport) {
        val type = when (report.verdict) {
            VerdictLevel.GREEN -> AppEventType.CHECK_COMPLETED_GREEN
            VerdictLevel.YELLOW -> AppEventType.CHECK_COMPLETED_YELLOW
            VerdictLevel.RED -> AppEventType.CHECK_COMPLETED_RED
        }
        engagementRepo.recordEvent(type, report.source.name)
    }

    private suspend fun saveAndReturn(report: ScanReport): ScanReport {
        val id = runCatching { historyRepo.saveReport(report) }.getOrDefault(0L)
        return report.copy(id = id)
    }

    fun flagReport(report: ScanReport, reason: String, note: String) {
        viewModelScope.launch {
            historyRepo.flagResult(report, reason, note)
            engagementRepo.recordEvent(AppEventType.REPORT_FLAGGED_BAD, reason)
            val currentReady = _analysisState.value as? AnalysisUiState.Ready
            if (currentReady != null && currentReady.report.id == report.id) {
                _analysisState.value = currentReady.copy(
                    report = currentReady.report.copy(isReported = true)
                )
            }
            val prefs = prefsRepo.preferences.first()
            _snackbarMessage.value = localizedString(
                prefs.verdictLanguage,
                com.example.R.string.report_saved_toast
            )
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            historyRepo.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepo.clearAll()
            val prefs = prefsRepo.preferences.first()
            _snackbarMessage.value = localizedString(
                prefs.verdictLanguage,
                com.example.R.string.vm_history_cleared
            )
        }
    }

    fun saveFamilyContact(
        name: String,
        phone: String,
        backupName: String,
        backupPhone: String
    ) {
        viewModelScope.launch {
            prefsRepo.saveFamilyContact(name, phone, backupName, backupPhone)
            val prefs = prefsRepo.preferences.first()
            _snackbarMessage.value = if (name.isNotBlank()) {
                localizedString(
                    prefs.verdictLanguage,
                    com.example.R.string.vm_saved_contact_named,
                    name.trim()
                )
            } else {
                localizedString(
                    prefs.verdictLanguage,
                    com.example.R.string.vm_saved_contact_default
                )
            }
        }
    }

    fun setEngineMode(mode: EngineMode) {
        viewModelScope.launch {
            prefsRepo.setEngineMode(mode)
        }
    }

    fun setRedactPii(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setRedactPii(enabled)
        }
    }

    fun setRegion(region: RegionPreset) {
        viewModelScope.launch {
            prefsRepo.setRegion(region)
        }
    }

    fun setVerdictLanguage(language: VerdictLanguage) {
        viewModelScope.launch {
            prefsRepo.setVerdictLanguage(language)
        }
    }

    fun setSlowSpeech(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSlowSpeech(enabled)
        }
    }

    fun setAutoReadWarnings(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoReadWarnings(enabled)
        }
    }

    fun setSeniorComfortMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSeniorComfortMode(enabled)
        }
    }

    fun setGuardianPin(pin: String, toastMessage: String? = null) {
        if (!GuardianPinHelper.isValidPinFormat(pin)) return
        viewModelScope.launch {
            prefsRepo.setGuardianPinHash(GuardianPinHelper.hashPin(pin))
            if (!toastMessage.isNullOrBlank()) {
                _snackbarMessage.value = toastMessage
            }
        }
    }

    fun clearGuardianPin(toastMessage: String? = null) {
        viewModelScope.launch {
            prefsRepo.setGuardianPinHash("")
            if (!toastMessage.isNullOrBlank()) {
                _snackbarMessage.value = toastMessage
            }
        }
    }

    fun addSafeListItem(rawItem: String, addedToast: String? = null) {
        viewModelScope.launch {
            if (prefsRepo.addTrustedSafeItem(rawItem) && !addedToast.isNullOrBlank()) {
                _snackbarMessage.value = addedToast
            }
        }
    }

    fun removeSafeListItem(item: String) {
        viewModelScope.launch {
            prefsRepo.removeTrustedSafeItem(item)
        }
    }

    fun askVerdictFollowUp(report: ScanReport, rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isBlank()) return
        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            engagementRepo.recordEvent(AppEventType.FOLLOW_UP_ASKED)
            val prefs = prefsRepo.preferences.first()
            if (prefs.engineMode == EngineMode.OFFLINE_ONLY) {
                _followUpAnswer.value = VerdictFollowUpAdvisor.answerOffline(
                    report = report,
                    question = question,
                    language = prefs.verdictLanguage
                )
                return@launch
            }
            _isAskingFollowUp.value = true
            val aiAnswer = aiAnalyzer.answerFollowUp(
                report = report,
                question = question,
                region = prefs.region,
                language = prefs.verdictLanguage,
                redactPii = prefs.redactPiiBeforeCloud
            )
            _followUpAnswer.value = aiAnswer ?: VerdictFollowUpAdvisor.answerOffline(
                report = report,
                question = question,
                language = prefs.verdictLanguage
            )
            _isAskingFollowUp.value = false
        }
    }

    fun trackEvent(type: AppEventType, detail: String = "") {
        viewModelScope.launch {
            engagementRepo.recordEvent(type, detail)
        }
    }

    fun evaluatePromptOpportunity(
        opportunity: PromptOpportunity,
        isOnboardingOrBusy: Boolean = false
    ) {
        if (opportunity == PromptOpportunity.APP_START) return
        if (shownPromptThisSession || _activeSuggestion.value != null) return
        viewModelScope.launch {
            if (shownPromptThisSession || _activeSuggestion.value != null) return@launch
            val prefs = prefsRepo.preferences.first()
            val currentAnalysis = _analysisState.value
            val busy = isOnboardingOrBusy ||
                _forceWizardOpen.value ||
                !prefs.onboardingCompleted ||
                currentAnalysis is AnalysisUiState.Analyzing ||
                currentAnalysis is AnalysisUiState.Error

            val state = engagementRepo.engagementState.first()
            val decision = PromptSchedulerEngine.evaluate(
                state = state,
                opportunity = opportunity,
                availableUpdate = _availableUpdate.value,
                shownInCurrentSession = shownPromptThisSession,
                isOnboardingOrBusy = busy,
                nowMs = System.currentTimeMillis()
            )
            if (decision != null) {
                shownPromptThisSession = true
                engagementRepo.recordPromptShown(
                    type = decision.type,
                    updateVersionCode = _availableUpdate.value?.availableVersionCode ?: 0
                )
                _activeSuggestion.value = decision
            }
        }
    }

    fun respondToSuggestion(decision: PromptDecision, outcome: PromptOutcome) {
        _activeSuggestion.value = null
        viewModelScope.launch {
            engagementRepo.recordPromptOutcome(
                type = decision.type,
                outcome = outcome,
                updateVersionCode = _availableUpdate.value?.availableVersionCode ?: 0
            )
        }
    }

    fun manualCheckForUpdate(onResult: (AvailableUpdateInfo?) -> Unit) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            val info = AppGrowthHelper.checkAvailablePlayUpdate(getApplication())
            _availableUpdate.value = info
            _isCheckingUpdate.value = false
            onResult(info)
        }
    }

    fun clearEventLog(toastMessage: String? = null) {
        viewModelScope.launch {
            engagementRepo.clearEventLog()
            if (!toastMessage.isNullOrBlank()) {
                _snackbarMessage.value = toastMessage
            }
        }
    }
}
