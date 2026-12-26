package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RepeatScammerMatch
import com.example.data.SafeReplyCatalog
import com.example.data.SafeReplyScript
import com.example.data.ScanReport
import com.example.data.VerdictFollowUpAdvisor
import com.example.data.VerdictLanguage
import com.example.data.VerdictLevel
import com.example.ui.theme.LocalVerdictColors
import java.text.DateFormat
import java.util.Date

@Composable
fun RepeatScammerBanner(
    match: RepeatScammerMatch,
    modifier: Modifier = Modifier
) {
    val verdictColors = LocalVerdictColors.current
    val isRed = match.matchedVerdict == VerdictLevel.RED
    val solid = if (isRed) verdictColors.redSolid else verdictColors.yellowSolid
    val container = if (isRed) verdictColors.redContainer else verdictColors.yellowContainer
    val onContainer = if (isRed) verdictColors.redOnContainer else verdictColors.yellowOnContainer
    val lastSeenDate = remember(match.lastSeenTimestampMs) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(match.lastSeenTimestampMs))
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = container,
        border = BorderStroke(2.dp, solid),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("repeat_scammer_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = solid,
                modifier = Modifier.size(28.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isRed) {
                        stringResource(R.string.repeat_banner_title_red)
                    } else {
                        stringResource(R.string.repeat_banner_title_yellow)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = onContainer,
                    fontWeight = FontWeight.ExtraBold
                )
                if (match.matchedArtifacts.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.repeat_banner_matched,
                            match.matchedArtifacts.joinToString(", ")
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = stringResource(R.string.repeat_banner_meta, match.matchCount, lastSeenDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
fun SafeReplyScriptsCard(
    report: ScanReport,
    language: VerdictLanguage,
    onCopyReply: (SafeReplyScript) -> Unit,
    modifier: Modifier = Modifier
) {
    val scripts = remember(report.id, report.scamType, report.extractedText, language) {
        SafeReplyCatalog.forReport(report, language)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("safe_reply_scripts_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.safe_reply_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = stringResource(R.string.safe_reply_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            scripts.forEach { script ->
                Surface(
                    onClick = { onCopyReply(script) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("safe_reply_chip_${script.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = script.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "\"${script.replyText}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.safe_reply_copy_action),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerdictFollowUpCard(
    report: ScanReport,
    language: VerdictLanguage,
    followUpAnswer: String?,
    isAskingFollowUp: Boolean,
    onAskFollowUp: (String) -> Unit,
    onSpeakAnswer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val suggestions = remember(report.id, report.links.size, language) {
        VerdictFollowUpAdvisor.suggestions(report, language)
    }
    var customQuestion by rememberSaveable(report.id) { mutableStateOf("") }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("verdict_followup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.followup_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = stringResource(R.string.followup_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { item ->
                    AssistChip(
                        onClick = { onAskFollowUp(item.question) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("followup_chip_${item.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { customQuestion = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.followup_input_hint),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("followup_question_input")
                )
                Button(
                    onClick = {
                        val trimmed = customQuestion.trim()
                        if (trimmed.isNotBlank()) {
                            onAskFollowUp(trimmed)
                            customQuestion = ""
                        }
                    },
                    enabled = customQuestion.isNotBlank() && !isAskingFollowUp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("followup_ask_button")
                ) {
                    if (isAskingFollowUp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.followup_ask_button),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.followup_ask_button))
                    }
                }
            }

            if (!followUpAnswer.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("followup_answer_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = followUpAnswer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onSpeakAnswer(followUpAnswer) },
                            modifier = Modifier.testTag("followup_speak_answer_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.followup_read_answer),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
