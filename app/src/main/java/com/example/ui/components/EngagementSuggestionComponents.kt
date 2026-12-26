package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppEventRecord
import com.example.data.AvailableUpdateInfo
import com.example.data.EngagementState
import com.example.data.PromptDecision
import com.example.data.SuggestionType
import java.text.DateFormat
import java.util.Date

@Composable
fun AutoSuggestionDialog(
    decision: PromptDecision,
    availableUpdate: AvailableUpdateInfo?,
    onAccept: () -> Unit,
    onSnooze: () -> Unit,
    onNeverAsk: () -> Unit
) {
    val (icon, title, body, acceptLabel) = when (decision.type) {
        SuggestionType.UPDATE -> Quadruple(
            Icons.Rounded.SystemUpdate,
            stringResource(R.string.suggestion_update_title),
            stringResource(R.string.suggestion_update_body, availableUpdate?.availableVersionCode ?: 0),
            stringResource(R.string.suggestion_update_accept)
        )
        SuggestionType.RATE_APP -> Quadruple(
            Icons.Rounded.Star,
            stringResource(R.string.suggestion_rate_title),
            stringResource(R.string.suggestion_rate_body),
            stringResource(R.string.suggestion_rate_accept)
        )
        SuggestionType.SHARE_APP -> Quadruple(
            Icons.Rounded.Share,
            stringResource(R.string.suggestion_share_title),
            stringResource(R.string.suggestion_share_body),
            stringResource(R.string.suggestion_share_accept)
        )
    }

    AlertDialog(
        onDismissRequest = onSnooze,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onNeverAsk,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("suggestion_never_ask_button")
                ) {
                    Text(
                        text = stringResource(R.string.suggestion_never_ask),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("suggestion_accept_button")
            ) {
                Text(acceptLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSnooze,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("suggestion_snooze_button")
            ) {
                Text(stringResource(R.string.suggestion_maybe_later))
            }
        },
        modifier = Modifier.testTag("suggestion_dialog")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppFeedbackAndActivityCard(
    engagementState: EngagementState,
    recentEvents: List<AppEventRecord>,
    isCheckingUpdate: Boolean,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onCheckUpdates: () -> Unit,
    onClearEventLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedLog by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_growth_activity_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Analytics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.settings_growth_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Text(
                text = stringResource(R.string.settings_growth_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(
                        R.string.settings_growth_stats,
                        engagementState.appOpenCount,
                        engagementState.completedChecksCount,
                        recentEvents.size
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onShareApp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_share_app_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_share_app_button))
                }

                OutlinedButton(
                    onClick = onRateApp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_rate_app_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_rate_app_button))
                }

                OutlinedButton(
                    onClick = onCheckUpdates,
                    enabled = !isCheckingUpdate,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isCheckingUpdate) {
                            stringResource(R.string.settings_checking_updates)
                        } else {
                            stringResource(R.string.settings_check_updates_button)
                        }
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { expandedLog = !expandedLog },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_toggle_event_log_button")
                ) {
                    Text(
                        if (expandedLog) {
                            stringResource(R.string.settings_hide_activity_log)
                        } else {
                            stringResource(R.string.settings_view_activity_log, recentEvents.size)
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expandedLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (recentEvents.isNotEmpty()) {
                    TextButton(
                        onClick = onClearEventLog,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_event_log_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.settings_clear_activity_log))
                    }
                }
            }

            AnimatedVisibility(visible = expandedLog) {
                if (recentEvents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_activity_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else {
                    val timeFmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        recentEvents.take(25).forEach { record ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = record.type.code.replace('_', ' '),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (record.detail.isNotBlank()) {
                                            Text(
                                                text = record.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = timeFmt.format(Date(record.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
