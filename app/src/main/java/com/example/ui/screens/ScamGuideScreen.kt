package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ScamPracticeQuizCatalog
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.data.VerdictSpeaker
import com.example.ui.theme.LocalVerdictColors

private data class ScamGuideCardData(
    val titleRes: Int,
    val bodyRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val bg: Color
)

@Composable
fun ScamGuideScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onQuizCompleted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val speaker = remember { VerdictSpeaker(context) }
    var isSpeaking by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 5 Signs, 1 = 5-Card Practice

    DisposableEffect(Unit) {
        speaker.onSpeakingChanged = { speaking -> isSpeaking = speaking }
        onDispose { speaker.release() }
    }

    BackHandler {
        speaker.stop()
        onBack()
    }

    val verdictColors = LocalVerdictColors.current
    val isVi = preferences.verdictLanguage.resolveEffective() == VerdictLanguage.VI
    val speechRate = if (preferences.slowSpeech) 0.85f else 1.0f
    val languageTag = preferences.verdictLanguage.effectiveTag()

    val cards = listOf(
        ScamGuideCardData(
            titleRes = R.string.guide_card_1_title,
            bodyRes = R.string.guide_card_1_body,
            icon = Icons.Rounded.Schedule,
            accent = verdictColors.yellowSolid,
            bg = verdictColors.yellowContainer
        ),
        ScamGuideCardData(
            titleRes = R.string.guide_card_2_title,
            bodyRes = R.string.guide_card_2_body,
            icon = Icons.Rounded.Password,
            accent = verdictColors.redSolid,
            bg = verdictColors.redContainer
        ),
        ScamGuideCardData(
            titleRes = R.string.guide_card_3_title,
            bodyRes = R.string.guide_card_3_body,
            icon = Icons.Rounded.LinkOff,
            accent = MaterialTheme.colorScheme.primary,
            bg = MaterialTheme.colorScheme.primaryContainer
        ),
        ScamGuideCardData(
            titleRes = R.string.guide_card_4_title,
            bodyRes = R.string.guide_card_4_body,
            icon = Icons.Rounded.CardGiftcard,
            accent = verdictColors.yellowSolid,
            bg = verdictColors.yellowContainer
        ),
        ScamGuideCardData(
            titleRes = R.string.guide_card_5_title,
            bodyRes = R.string.guide_card_5_body,
            icon = Icons.Rounded.PhoneLocked,
            accent = verdictColors.redSolid,
            bg = verdictColors.redContainer
        )
    )

    val fullSpeechText = buildString {
        append(stringResource(R.string.guide_screen_title)).append(". ")
        cards.forEach { card ->
            append(stringResource(card.titleRes)).append(". ")
            append(stringResource(card.bodyRes)).append(" ")
        }
        append(stringResource(R.string.guide_remember_footer))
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
                .fillMaxSize()
        ) {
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
                    modifier = Modifier.testTag("guide_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
                Text(
                    text = stringResource(R.string.guide_screen_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            // Segmented mode toggle: 5 Warning Signs | Practice (5)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GuideTabButton(
                        label = stringResource(R.string.guide_tab_signs),
                        selected = selectedTab == 0,
                        onClick = {
                            speaker.stop()
                            selectedTab = 0
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("guide_tab_signs")
                    )
                    GuideTabButton(
                        label = stringResource(R.string.guide_tab_quiz),
                        selected = selectedTab == 1,
                        onClick = {
                            speaker.stop()
                            selectedTab = 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("guide_tab_quiz")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(150)))
                        } else {
                            (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(150)))
                        }
                    },
                    label = "guide_tab_transition"
                ) { activeTab ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (activeTab == 0) {
                    Text(
                        text = stringResource(R.string.guide_screen_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            if (isSpeaking) {
                                speaker.stop()
                            } else {
                                speaker.speak(
                                    text = fullSpeechText,
                                    rate = speechRate,
                                    languageTag = languageTag
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guide_read_all_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSpeaking) {
                                stringResource(R.string.action_stop_reading)
                            } else {
                                stringResource(R.string.guide_read_all)
                            }
                        )
                    }

                    cards.forEachIndexed { idx, card ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guide_card_${idx + 1}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(card.bg, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = card.icon,
                                        contentDescription = null,
                                        tint = card.accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = stringResource(card.titleRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(card.bodyRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = verdictColors.greenContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, verdictColors.greenSolid.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = verdictColors.greenSolid,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = stringResource(R.string.guide_remember_footer),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = verdictColors.greenOnContainer
                            )
                        }
                    }
                        } else {
                            PracticeQuizContent(
                                isVi = isVi,
                                isSpeaking = isSpeaking,
                                onToggleSpeak = { text ->
                                    if (isSpeaking) {
                                        speaker.stop()
                                    } else {
                                        speaker.speak(
                                            text = text,
                                            rate = speechRate,
                                            languageTag = languageTag
                                        )
                                    }
                                },
                                onStopSpeech = { speaker.stop() },
                                onQuizCompleted = onQuizCompleted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun GuideTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PracticeQuizContent(
    isVi: Boolean,
    isSpeaking: Boolean,
    onToggleSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onQuizCompleted: () -> Unit
) {
    val questions = ScamPracticeQuizCatalog.cards
    val verdictColors = LocalVerdictColors.current

    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var correctCount by rememberSaveable { mutableIntStateOf(0) }
    var answeredSafeChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var quizCompleted by rememberSaveable { mutableStateOf(false) }

    if (quizCompleted) {
        val trophyScale = remember { Animatable(0.7f) }
        LaunchedEffect(Unit) {
            trophyScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = verdictColors.greenContainer.copy(alpha = 0.7f)),
            border = BorderStroke(1.5.dp, verdictColors.greenSolid.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = trophyScale.value
                    scaleY = trophyScale.value
                }
                .testTag("quiz_completed_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(verdictColors.greenSolid.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = verdictColors.greenSolid,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.quiz_done_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = verdictColors.greenOnContainer,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.quiz_done_score, correctCount, questions.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = verdictColors.greenOnContainer,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.quiz_done_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = verdictColors.greenOnContainer.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onStopSpeech()
                        currentIndex = 0
                        correctCount = 0
                        answeredSafeChoice = null
                        quizCompleted = false
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(containerColor = verdictColors.greenSolid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("quiz_restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.quiz_restart_button))
                }
            }
        }
        return
    }

    val card = questions[currentIndex.coerceIn(0, questions.lastIndex)]
    val scenarioText = card.scenario(isVi)
    val explanationText = card.explanation(isVi)
    val isAnswered = answeredSafeChoice != null
    val userWasCorrect = answeredSafeChoice?.let { choseSafe ->
        val choseScam = !choseSafe
        choseScam == card.isScam
    } ?: false

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.quiz_progress, currentIndex + 1, questions.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.quiz_prompt_header),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    LinearProgressIndicator(
        progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
    )

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_scenario_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = scenarioText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedButton(
                onClick = { onToggleSpeak("$scenarioText. ${if (isAnswered) explanationText else ""}") },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quiz_read_aloud_button")
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (isSpeaking) {
                        stringResource(R.string.action_stop_reading)
                    } else {
                        stringResource(R.string.quiz_read_question)
                    }
                )
            }

            if (!isAnswered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onStopSpeech()
                            answeredSafeChoice = true
                            if (!card.isScam) {
                                correctCount += 1
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.5.dp, verdictColors.greenSolid),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("quiz_choice_safe")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = verdictColors.greenSolid,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.quiz_choice_safe),
                            color = verdictColors.greenSolid,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = {
                            onStopSpeech()
                            answeredSafeChoice = false
                            if (card.isScam) {
                                correctCount += 1
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = verdictColors.redSolid),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("quiz_choice_scam")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.quiz_choice_scam),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(visible = isAnswered) {
        val feedbackBg = if (userWasCorrect) {
            verdictColors.greenContainer
        } else {
            verdictColors.yellowContainer
        }
        val feedbackFg = if (userWasCorrect) {
            verdictColors.greenOnContainer
        } else {
            verdictColors.yellowOnContainer
        }
        val feedbackAccent = if (userWasCorrect) {
            verdictColors.greenSolid
        } else {
            verdictColors.yellowSolid
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = feedbackBg),
            border = BorderStroke(1.5.dp, feedbackAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quiz_feedback_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (userWasCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = feedbackAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = if (userWasCorrect) {
                            stringResource(R.string.quiz_feedback_good_spot)
                        } else {
                            stringResource(R.string.quiz_feedback_careful)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = feedbackFg
                    )
                }

                Text(
                    text = explanationText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = feedbackFg
                )

                Button(
                    onClick = {
                        onStopSpeech()
                        if (currentIndex + 1 >= questions.size) {
                            quizCompleted = true
                            onQuizCompleted()
                        } else {
                            currentIndex += 1
                            answeredSafeChoice = null
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("quiz_next_button")
                ) {
                    Text(
                        text = if (currentIndex + 1 >= questions.size) {
                            stringResource(R.string.quiz_finish_button)
                        } else {
                            stringResource(R.string.quiz_next_button)
                        }
                    )
                }
            }
        }
    }
}
