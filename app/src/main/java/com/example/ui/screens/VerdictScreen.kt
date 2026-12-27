package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AnalysisSource
import com.example.data.AppEventType
import com.example.data.GuardianPinHelper
import com.example.data.LinkFinding
import com.example.data.MessagingResult
import com.example.data.RecoveryChecklist
import com.example.data.RepeatScammerMatch
import com.example.data.RiskHighlighter
import com.example.data.ScanReport
import com.example.data.ScamRulesEngine
import com.example.data.ShareHelper
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.data.VerdictLevel
import com.example.data.VerdictSpeaker
import com.example.ui.components.RepeatScammerBanner
import com.example.ui.components.SafeReplyScriptsCard
import com.example.ui.components.VerdictFollowUpCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVerdictColors
import com.example.viewmodel.AnalysisStage
import com.example.viewmodel.AnalysisUiState
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerdictScreen(
    state: AnalysisUiState,
    preferences: UserPreferences,
    followUpAnswer: String?,
    isAskingFollowUp: Boolean,
    onAskFollowUp: (ScanReport, String) -> Unit,
    onBack: () -> Unit,
    onRetryAi: (Boolean) -> Unit,
    onFlagReport: (ScanReport, String, String) -> Unit,
    onAddSafeListItem: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onTrackEvent: (AppEventType, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val speaker = remember { VerdictSpeaker(context) }
    var isSpeaking by remember { mutableStateOf(false) }
    var lastAutoSpokenKey by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        speaker.onSpeakingChanged = { speaking -> isSpeaking = speaking }
        onDispose { speaker.release() }
    }

    LaunchedEffect(state, preferences.autoReadWarnings, preferences.verdictLanguage, preferences.slowSpeech) {
        if (state is AnalysisUiState.Ready &&
            state.isFreshResult &&
            preferences.autoReadWarnings &&
            (state.report.verdict == VerdictLevel.RED || state.report.verdict == VerdictLevel.YELLOW)
        ) {
            val key = "${state.report.id}_${state.report.timestampMs}"
            if (lastAutoSpokenKey != key) {
                lastAutoSpokenKey = key
                val r = state.report
                val speechText = buildString {
                    append(r.headline).append(". ")
                    append(r.summary).append(" ")
                    if (r.redFlags.isNotEmpty()) {
                        append(r.redFlags.take(2).joinToString(". ")).append(". ")
                    }
                    if (r.nextSteps.isNotEmpty()) {
                        append(r.nextSteps.take(2).joinToString(". "))
                    }
                }
                speaker.speak(
                    text = speechText,
                    rate = if (preferences.slowSpeech) 0.85f else 1.0f,
                    languageTag = preferences.verdictLanguage.effectiveTag()
                )
            }
        }
    }

    BackHandler {
        speaker.stop()
        onBack()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // Simple Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        speaker.stop()
                        onBack()
                    },
                    modifier = Modifier.testTag("verdict_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
                Text(
                    text = stringResource(R.string.verdict_screen_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            when (state) {
                AnalysisUiState.Idle -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(onClick = onBack) {
                            Text(stringResource(R.string.action_new_check))
                        }
                    }
                }

                is AnalysisUiState.Analyzing -> {
                    AnalyzingView(stage = state.stage, previewText = state.previewText)
                }

                is AnalysisUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onBack,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("error_back_button")
                        ) {
                            Text(stringResource(R.string.action_new_check))
                        }
                    }
                }

                is AnalysisUiState.Ready -> {
                    var useBackupContact by rememberSaveable(state.report.id) { mutableStateOf(false) }
                    val canUseBackup = preferences.hasBackupFamilyContact
                    val activeBackup = useBackupContact && canUseBackup
                    val activeFamilyName = if (activeBackup) preferences.backupFamilyName else preferences.familyName
                    val activeFamilyPhone = if (activeBackup) preferences.backupFamilyPhone else preferences.familyPhone

                    val whyLabel = stringResource(R.string.section_why)
                    val nextLabel = stringResource(R.string.section_next_steps)
                    val whatsappMissingToast = stringResource(R.string.verdict_whatsapp_missing_toast)
                    val whatsappFailedToast = stringResource(R.string.verdict_whatsapp_failed_toast)
                    val smsMissingToast = stringResource(R.string.verdict_sms_missing_toast)
                    val promptCopiedToast = stringResource(R.string.verdict_prompt_copied_toast)
                    val promptLabel = stringResource(R.string.verdict_prompt_label)

                    ReportContent(
                        report = state.report,
                        repeatMatch = state.repeatMatch,
                        preferences = preferences,
                        followUpAnswer = followUpAnswer,
                        isAskingFollowUp = isAskingFollowUp,
                        onAskFollowUp = { q -> onAskFollowUp(state.report, q) },
                        onSpeakAnswer = { answer ->
                            speaker.speak(
                                text = answer,
                                rate = if (preferences.slowSpeech) 0.85f else 1.0f,
                                languageTag = preferences.verdictLanguage.effectiveTag()
                            )
                        },
                        onCopyReply = { script ->
                            ShareHelper.copyToClipboard(context, script.label, script.replyText)
                            onTrackEvent(AppEventType.SAFE_REPLY_COPIED, script.id)
                        },
                        onShowMessage = onShowMessage,
                        activeFamilyName = activeFamilyName,
                        activeFamilyPhone = activeFamilyPhone,
                        useBackupContact = activeBackup,
                        onSelectBackupContact = { useBackupContact = it },
                        isSpeaking = isSpeaking,
                        onToggleSpeak = {
                            if (isSpeaking) {
                                speaker.stop()
                            } else {
                                val r = state.report
                                val speechText = buildString {
                                    append(r.headline).append(". ")
                                    append(r.summary).append(" ")
                                    if (r.redFlags.isNotEmpty()) {
                                        append(whyLabel).append(": ")
                                        append(r.redFlags.take(3).joinToString(". ")).append(". ")
                                    }
                                    if (r.nextSteps.isNotEmpty()) {
                                        append(nextLabel).append(": ")
                                        append(r.nextSteps.take(3).joinToString(". "))
                                    }
                                }
                                speaker.speak(
                                    text = speechText,
                                    rate = if (preferences.slowSpeech) 0.85f else 1.0f,
                                    languageTag = preferences.verdictLanguage.effectiveTag()
                                )
                            }
                        },
                        onWhatsAppFamily = {
                            when (
                                ShareHelper.sendViaWhatsApp(
                                    context = context,
                                    report = state.report,
                                    familyName = activeFamilyName,
                                    familyPhone = activeFamilyPhone,
                                    language = preferences.verdictLanguage
                                )
                            ) {
                                MessagingResult.Opened -> onTrackEvent(AppEventType.FAMILY_SHARED, "whatsapp")
                                MessagingResult.AppNotFound -> {
                                    onShowMessage(whatsappMissingToast)
                                    ShareHelper.shareToFamily(
                                        context,
                                        state.report,
                                        activeFamilyName,
                                        activeFamilyPhone,
                                        preferences.verdictLanguage
                                    )
                                    onTrackEvent(AppEventType.FAMILY_SHARED, "share_sheet")
                                }
                                MessagingResult.Failed -> {
                                    onShowMessage(whatsappFailedToast)
                                }
                            }
                        },
                        onSmsFamily = {
                            when (
                                ShareHelper.sendViaSms(
                                    context = context,
                                    report = state.report,
                                    familyName = activeFamilyName,
                                    familyPhone = activeFamilyPhone,
                                    language = preferences.verdictLanguage
                                )
                            ) {
                                MessagingResult.Opened -> onTrackEvent(AppEventType.FAMILY_SHARED, "sms")
                                MessagingResult.AppNotFound, MessagingResult.Failed -> {
                                    onShowMessage(smsMissingToast)
                                    ShareHelper.shareToFamily(
                                        context,
                                        state.report,
                                        activeFamilyName,
                                        activeFamilyPhone,
                                        preferences.verdictLanguage
                                    )
                                    onTrackEvent(AppEventType.FAMILY_SHARED, "share_sheet")
                                }
                            }
                        },
                        onShareFamily = {
                            ShareHelper.shareToFamily(
                                context = context,
                                report = state.report,
                                familyName = activeFamilyName,
                                familyPhone = activeFamilyPhone,
                                language = preferences.verdictLanguage
                            )
                            onTrackEvent(AppEventType.FAMILY_SHARED, "share_sheet")
                        },
                        onCopyPrompt = {
                            val prompt = ScamRulesEngine.buildManualPrompt(
                                report = state.report,
                                region = preferences.region,
                                language = preferences.verdictLanguage
                            )
                            ShareHelper.copyToClipboard(context, promptLabel, prompt)
                            onShowMessage(promptCopiedToast)
                        },
                        onRetryAi = onRetryAi,
                        onFlagReport = onFlagReport,
                        onAddSafeListItem = onAddSafeListItem,
                        onOpenSettings = onOpenSettings,
                        onNewCheck = {
                            speaker.stop()
                            onBack()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyzingView(
    stage: AnalysisStage,
    previewText: String
) {
    val infinite = rememberInfiniteTransition(label = "shield_radar")
    val pulseScale by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse_scale"
    )
    val ripple1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "ripple_1"
    )
    val ripple2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = androidx.compose.animation.core.StartOffset(900)
        ),
        label = "ripple_2"
    )

    val stageIndex = when (stage) {
        AnalysisStage.READING_IMAGE -> 0
        AnalysisStage.TRACING_LINKS -> 1
        AnalysisStage.RUNNING_AI, AnalysisStage.SWITCHING_BACKUP -> 2
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(156.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        val s = 1f + ripple1 * 0.55f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - ripple1) * 0.28f
                    }
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        val s = 1f + ripple2 * 0.55f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - ripple2) * 0.28f
                    }
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
            Box(
                modifier = Modifier
                    .scale(pulseScale)
                    .size(104.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(104.dp),
                    strokeWidth = 4.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.analyzing_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "analyzing_stage_text"
        ) { currentStage ->
            Text(
                text = when (currentStage) {
                    AnalysisStage.READING_IMAGE -> stringResource(R.string.analyzing_ocr)
                    AnalysisStage.TRACING_LINKS -> stringResource(R.string.analyzing_links)
                    AnalysisStage.RUNNING_AI -> stringResource(R.string.analyzing_ai)
                    AnalysisStage.SWITCHING_BACKUP -> stringResource(R.string.analyzing_fallback)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        // Clean 3-step visual progress dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                stringResource(R.string.analyzing_step_ocr),
                stringResource(R.string.analyzing_step_links),
                stringResource(R.string.analyzing_step_check)
            ).forEachIndexed { idx, label ->
                val active = idx <= stageIndex
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == stageIndex) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
        if (previewText.isNotBlank()) {
            Spacer(modifier = Modifier.height(20.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"${previewText.trim()}…\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportContent(
    report: ScanReport,
    repeatMatch: RepeatScammerMatch?,
    preferences: UserPreferences,
    followUpAnswer: String?,
    isAskingFollowUp: Boolean,
    onAskFollowUp: (String) -> Unit,
    onSpeakAnswer: (String) -> Unit,
    onCopyReply: (com.example.data.SafeReplyScript) -> Unit,
    onShowMessage: (String) -> Unit,
    activeFamilyName: String,
    activeFamilyPhone: String,
    useBackupContact: Boolean,
    onSelectBackupContact: (Boolean) -> Unit,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onWhatsAppFamily: () -> Unit,
    onSmsFamily: () -> Unit,
    onShareFamily: () -> Unit,
    onCopyPrompt: () -> Unit,
    onRetryAi: (Boolean) -> Unit,
    onFlagReport: (ScanReport, String, String) -> Unit,
    onAddSafeListItem: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onNewCheck: () -> Unit
) {
    val isVi = preferences.verdictLanguage.resolveEffective() == VerdictLanguage.VI
    val safeAddedToast = stringResource(R.string.safe_list_added_toast)
    val safeReplyCopiedToast = stringResource(R.string.safe_reply_copied_toast)
    val verdictColors = LocalVerdictColors.current
    val (solid, container, onContainer, icon) = when (report.verdict) {
        VerdictLevel.RED -> VerdictPalette(
            verdictColors.redSolid,
            verdictColors.redContainer,
            verdictColors.redOnContainer,
            Icons.Rounded.Dangerous
        )
        VerdictLevel.YELLOW -> VerdictPalette(
            verdictColors.yellowSolid,
            verdictColors.yellowContainer,
            verdictColors.yellowOnContainer,
            Icons.Rounded.Warning
        )
        VerdictLevel.GREEN -> VerdictPalette(
            verdictColors.greenSolid,
            verdictColors.greenContainer,
            verdictColors.greenOnContainer,
            Icons.Rounded.VerifiedUser
        )
    }

    var showExtracted by remember { mutableStateOf(report.verdict != VerdictLevel.GREEN && report.extractedText.isNotBlank()) }
    var showRawText by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showRecovery by remember { mutableStateOf(report.verdict == VerdictLevel.RED) }
    var showHotlinesSheet by remember { mutableStateOf(false) }
    val checkedRecoverySteps = remember(report.id) { androidx.compose.runtime.mutableStateMapOf<Int, Boolean>() }
    val recoverySteps = remember(report.id, preferences.verdictLanguage) {
        RecoveryChecklist.stepsFor(report, preferences.verdictLanguage)
    }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Bright "Seen Before" Repeat-Scammer Alert Banner
        if (repeatMatch != null) {
            RepeatScammerBanner(match = repeatMatch)
        }

        // 1. Traffic-Light Hero Verdict Card with spring entrance + subtle alert pulse on RED
        val entranceScale = remember(report.id, report.timestampMs) { Animatable(0.94f) }
        val entranceAlpha = remember(report.id, report.timestampMs) { Animatable(0f) }
        LaunchedEffect(report.id, report.timestampMs) {
            entranceAlpha.animateTo(1f, tween(220))
        }
        LaunchedEffect(report.id, report.timestampMs) {
            entranceScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        val redPulse = rememberInfiniteTransition(label = "red_icon_pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "red_scale"
        )
        val redIconScale = if (report.verdict == VerdictLevel.RED) redPulse.value else 1f

        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = container),
            border = BorderStroke(2.dp, solid.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = entranceScale.value
                    scaleY = entranceScale.value
                    alpha = entranceAlpha.value
                }
                .testTag("verdict_banner_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = solid
                    ) {
                        Text(
                            text = when (report.verdict) {
                                VerdictLevel.RED -> stringResource(R.string.verdict_badge_red)
                                VerdictLevel.YELLOW -> stringResource(R.string.verdict_badge_yellow)
                                VerdictLevel.GREEN -> stringResource(R.string.verdict_badge_green)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.surface,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = verdictColors.offlineBadgeBg
                    ) {
                        Text(
                            text = stringResource(report.source.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            color = verdictColors.offlineBadgeText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = report.verdict.storageValue,
                        tint = solid,
                        modifier = Modifier
                            .size(48.dp)
                            .scale(redIconScale)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.headline,
                            style = MaterialTheme.typography.headlineSmall,
                            color = onContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = report.scamType,
                            style = MaterialTheme.typography.labelMedium,
                            color = onContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = onContainer
                )
            }
        }

        // 2. Senior-Friendly Primary Actions: Read Aloud + Send to Family
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleSpeak,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("read_aloud_button")
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSpeaking) {
                        stringResource(R.string.action_stop_reading)
                    } else {
                        stringResource(R.string.action_read_aloud)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Direct Family Escalation Card (WhatsApp, SMS, and Share Screenshot)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("family_escalation_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FamilyRestroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (activeFamilyName.isNotBlank()) {
                            stringResource(R.string.verdict_double_check_named, activeFamilyName)
                        } else {
                            stringResource(R.string.verdict_double_check_default)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (preferences.hasBackupFamilyContact) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val primaryLabel = if (preferences.familyName.isNotBlank()) {
                            stringResource(R.string.verdict_contact_primary, preferences.familyName)
                        } else {
                            stringResource(R.string.verdict_contact_primary_fallback)
                        }
                        val backupLabel = if (preferences.backupFamilyName.isNotBlank()) {
                            stringResource(R.string.verdict_contact_backup, preferences.backupFamilyName)
                        } else {
                            stringResource(R.string.verdict_contact_backup_fallback)
                        }
                        FilterChip(
                            selected = !useBackupContact,
                            onClick = { onSelectBackupContact(false) },
                            label = { Text(primaryLabel) },
                            modifier = Modifier.testTag("family_switch_primary")
                        )
                        FilterChip(
                            selected = useBackupContact,
                            onClick = { onSelectBackupContact(true) },
                            label = { Text(backupLabel) },
                            modifier = Modifier.testTag("family_switch_backup")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onWhatsAppFamily,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = verdictColors.greenSolid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("whatsapp_family_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeFamilyName.isNotBlank()) {
                                stringResource(R.string.action_whatsapp_family, activeFamilyName)
                            } else {
                                stringResource(R.string.action_whatsapp_default)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onSmsFamily,
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("sms_family_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeFamilyName.isNotBlank()) {
                                stringResource(R.string.action_sms_family, activeFamilyName)
                            } else {
                                stringResource(R.string.action_sms_default)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onShareFamily,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ask_family_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_more_share))
                }
            }
        }

        // 3. Graceful Fallback & User Options Card (shown for offline/fallback/error transparency)
        if (report.fallbackNotice != null || report.aiErrorDetail != null || report.source == AnalysisSource.OFFLINE_RULES) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fallback_options_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (report.aiErrorDetail != null) {
                            stringResource(R.string.verdict_ai_unreachable_title)
                        } else {
                            stringResource(R.string.section_ai_notice)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    report.fallbackNotice?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    report.aiErrorDetail?.let { detail ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.verdict_error_details, detail),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onRetryAi(false) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retry_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_retry_ai))
                        }

                        OutlinedButton(
                            onClick = { onRetryAi(true) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retry_privacy_text_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.verdict_redacted_text_ai))
                        }

                        OutlinedButton(
                            onClick = onCopyPrompt,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_prompt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_copy_prompt))
                        }

                        TextButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("fallback_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.verdict_modes_button))
                        }
                    }
                }
            }
        }

        // 4. Why We Flagged This
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_why),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                report.redFlags.forEach { flag ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(9.dp)
                                .background(solid, CircleShape)
                        )
                        Text(
                            text = flag,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 5. What You Should Do Next
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_next_steps),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                report.nextSteps.forEachIndexed { idx, step ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5b. Copyable Safe Reply Scripts (for RED & YELLOW verdicts)
        if (report.verdict != VerdictLevel.GREEN) {
            SafeReplyScriptsCard(
                report = report,
                language = preferences.verdictLanguage,
                onCopyReply = { script ->
                    onCopyReply(script)
                    onShowMessage(safeReplyCopiedToast)
                }
            )
        }

        // 5c. Still Unsure? Smart Verdict Follow-Up Q&A
        VerdictFollowUpCard(
            report = report,
            language = preferences.verdictLanguage,
            followUpAnswer = followUpAnswer,
            isAskingFollowUp = isAskingFollowUp,
            onAskFollowUp = onAskFollowUp,
            onSpeakAnswer = onSpeakAnswer
        )

        // 6. Links & QR Codes Forensics
        if (report.links.isNotEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_links_qr),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    report.links.forEach { link ->
                        LinkFindingRow(
                            link = link,
                            trustedSafeItems = preferences.trustedSafeItems,
                            onTrustHost = { host -> onAddSafeListItem(host, safeAddedToast) }
                        )
                    }
                }
            }
        }

        // 6b. "Already clicked, replied, or paid?" Calm Emergency Recovery Checklist
        if (report.verdict != VerdictLevel.GREEN) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (report.verdict == VerdictLevel.RED) {
                        verdictColors.redContainer.copy(alpha = 0.55f)
                    } else {
                        verdictColors.yellowContainer.copy(alpha = 0.55f)
                    }
                ),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (report.verdict == VerdictLevel.RED) {
                        verdictColors.redSolid.copy(alpha = 0.45f)
                    } else {
                        verdictColors.yellowSolid.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recovery_checklist_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRecovery = !showRecovery }
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = solid,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.recovery_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = onContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.recovery_card_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = onContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = if (showRecovery) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = stringResource(
                                if (showRecovery) R.string.verdict_collapse_recovery_desc
                                else R.string.verdict_expand_recovery_desc
                            ),
                            tint = onContainer
                        )
                    }

                    AnimatedVisibility(visible = showRecovery) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 18.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recoverySteps.forEachIndexed { index, stepText ->
                                val checked = checkedRecoverySteps[index] ?: false
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { checkedRecoverySteps[index] = !checked }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { checkedRecoverySteps[index] = it }
                                        )
                                        Text(
                                            text = stepText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 12.dp, end = 8.dp, bottom = 6.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { ShareHelper.dialFamily(context, activeFamilyPhone) },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(containerColor = solid),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("recovery_call_family_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (activeFamilyName.isNotBlank()) {
                                        stringResource(R.string.recovery_call_family, activeFamilyName)
                                    } else {
                                        stringResource(R.string.recovery_call_family_default)
                                    }
                                )
                            }

                            OutlinedButton(
                                onClick = { showHotlinesSheet = true },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.2.dp, solid.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("recovery_safe_hotlines_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneInTalk,
                                    contentDescription = null,
                                    tint = solid,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.hotlines_recovery_button),
                                    color = onContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Collapsible Screenshot + Inline Highlighted OCR Text (with PII mask status)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val noTextFound = stringResource(R.string.verdict_no_text_found)
                val activeText = if (showRawText) {
                    report.extractedText.ifBlank { noTextFound }
                } else {
                    report.redactedText.ifBlank { noTextFound }
                }
                val (highlighted, highlightCount) = remember(activeText, report.links, verdictColors) {
                    RiskHighlighter.buildHighlightedText(
                        text = activeText,
                        links = report.links,
                        redBg = verdictColors.redContainer,
                        redFg = verdictColors.redOnContainer,
                        yellowBg = verdictColors.yellowContainer,
                        yellowFg = verdictColors.yellowOnContainer
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showExtracted = !showExtracted }
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.section_extracted_text),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (highlightCount > 0) {
                            Text(
                                text = stringResource(R.string.verdict_highlights_count, highlightCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = verdictColors.redSolid
                            )
                        } else if (report.piiMaskedCount > 0) {
                            Text(
                                text = stringResource(R.string.verdict_pii_masked_count, report.piiMaskedCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = verdictColors.greenSolid
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showExtracted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(
                            if (showExtracted) R.string.verdict_collapse_desc
                            else R.string.verdict_expand_desc
                        )
                    )
                }

                AnimatedVisibility(visible = showExtracted) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val file = report.screenshotCachePath?.let { File(it) }?.takeIf { it.exists() }
                        if (file != null) {
                            AsyncImage(
                                model = file,
                                contentDescription = stringResource(R.string.verdict_checked_screenshot_desc),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                        if (highlightCount > 0) {
                            Text(
                                text = stringResource(R.string.clues_highlight_legend),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (report.piiMaskedCount > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showRawText,
                                    onClick = { showRawText = false },
                                    label = { Text(stringResource(R.string.verdict_masked_copy)) }
                                )
                                FilterChip(
                                    selected = showRawText,
                                    onClick = { showRawText = true },
                                    label = { Text(stringResource(R.string.verdict_original_copy)) }
                                )
                            }
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("highlighted_message_text")
                        ) {
                            Text(
                                text = highlighted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // 8. Footer: New Check, In-App Report Button (Play AI Policy), & Disclaimer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onNewCheck,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("new_check_button")
            ) {
                Text(stringResource(R.string.action_new_check))
            }

            OutlinedButton(
                onClick = { showReportDialog = true },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .height(50.dp)
                    .testTag("report_ai_button")
            ) {
                Icon(
                    imageVector = if (report.isReported) Icons.Rounded.CheckCircle else Icons.Outlined.Flag,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (report.isReported) {
                        stringResource(R.string.verdict_flagged_button)
                    } else {
                        stringResource(R.string.action_report_ai)
                    }
                )
            }
        }

        Text(
            text = stringResource(R.string.disclaimer_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showReportDialog) {
        FlagResultDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, note ->
                showReportDialog = false
                onFlagReport(report, reason, note)
            }
        )
    }

    if (showHotlinesSheet) {
        com.example.ui.components.SafeHotlinesSheet(
            preferences = preferences,
            onDismiss = { showHotlinesSheet = false }
        )
    }
}

private data class VerdictPalette(
    val solid: androidx.compose.ui.graphics.Color,
    val container: androidx.compose.ui.graphics.Color,
    val onContainer: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
private fun LinkFindingRow(
    link: LinkFinding,
    trustedSafeItems: List<String>,
    onTrustHost: (String) -> Unit
) {
    val verdictColors = LocalVerdictColors.current
    val badgeColor = when (link.riskLevel) {
        VerdictLevel.RED -> verdictColors.redSolid
        VerdictLevel.YELLOW -> verdictColors.yellowSolid
        VerdictLevel.GREEN -> verdictColors.greenSolid
    }
    val effectiveUrlForTrust = link.resolvedUrl ?: link.value
    val effectiveRiskForTrust = link.resolvedRiskLevel ?: link.riskLevel
    val host = remember(effectiveUrlForTrust) { ScamRulesEngine.extractHost(effectiveUrlForTrust) }
    val canOfferTrust = effectiveRiskForTrust != VerdictLevel.RED &&
        !ScamRulesEngine.isShortenerHost(host) &&
        host.length >= 4 &&
        host.contains('.') &&
        (!link.isQrCode || effectiveUrlForTrust.startsWith("http", ignoreCase = true))
    val alreadyTrusted = remember(host, trustedSafeItems) {
        canOfferTrust && trustedSafeItems.any { saved ->
            val clean = GuardianPinHelper.normalizeSafeItem(saved)
                .lowercase(java.util.Locale.ROOT)
                .removePrefix("www.")
            clean.length >= 3 && (host == clean || host.endsWith(".$clean"))
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (link.isQrCode) Icons.Outlined.QrCode2 else Icons.Outlined.Link,
                    contentDescription = stringResource(
                        if (link.isQrCode) R.string.verdict_qr_icon_desc
                        else R.string.verdict_link_icon_desc
                    ),
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
                val kindLabel = if (link.isQrCode) {
                    stringResource(R.string.verdict_qr_label)
                } else {
                    stringResource(R.string.verdict_link_label)
                }
                Text(
                    text = "$kindLabel • ${stringResource(link.riskLevel.labelRes())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = link.value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = link.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!link.resolvedUrl.isNullOrBlank()) {
                val resolvedRisk = link.resolvedRiskLevel ?: VerdictLevel.YELLOW
                val (resolvedAccent, resolvedBg, resolvedFg) = when (resolvedRisk) {
                    VerdictLevel.RED -> Triple(
                        verdictColors.redSolid,
                        verdictColors.redContainer.copy(alpha = 0.7f),
                        verdictColors.redOnContainer
                    )
                    VerdictLevel.YELLOW -> Triple(
                        verdictColors.yellowSolid,
                        verdictColors.yellowContainer.copy(alpha = 0.7f),
                        verdictColors.yellowOnContainer
                    )
                    VerdictLevel.GREEN -> Triple(
                        verdictColors.greenSolid,
                        verdictColors.greenContainer.copy(alpha = 0.7f),
                        verdictColors.greenOnContainer
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = resolvedBg,
                    border = BorderStroke(1.dp, resolvedAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resolved_destination_card")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.verdict_revealed_destination_label)} • ${stringResource(resolvedRisk.labelRes())}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = resolvedAccent
                        )
                        Text(
                            text = "→ ${link.resolvedUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = resolvedFg
                        )
                        link.resolvedReason?.let { destReason ->
                            Text(
                                text = destReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = resolvedFg.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
            if (canOfferTrust) {
                if (alreadyTrusted) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = verdictColors.greenContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = verdictColors.greenSolid,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.verdict_trusted_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = verdictColors.greenOnContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { onTrustHost(host) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("trust_link_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = verdictColors.greenSolid,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.verdict_trust_link_button, host),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlagResultDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    val reasons = listOf(
        stringResource(R.string.report_reason_missed_scam),
        stringResource(R.string.report_reason_false_alarm),
        stringResource(R.string.report_reason_offensive),
        stringResource(R.string.report_reason_link_error)
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.report_dialog_body),
                    style = MaterialTheme.typography.bodyMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.report_note_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, note) },
                modifier = Modifier.testTag("submit_flag_report_button")
            ) {
                Text(stringResource(R.string.report_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_dismiss))
            }
        }
    )
}
