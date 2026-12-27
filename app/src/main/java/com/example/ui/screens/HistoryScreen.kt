package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RepeatScammerDetector
import com.example.data.ScanReport
import com.example.data.ShareHelper
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.data.VerdictLevel
import com.example.data.WeeklySummaryBuilder
import com.example.ui.theme.LocalVerdictColors
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    items: List<ScanReport>,
    preferences: UserPreferences,
    onOpenReport: (ScanReport) -> Unit,
    onDeleteReport: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    var selectedVerdictFilter by remember { mutableStateOf<VerdictLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val weeklyStats = remember(items) { WeeklySummaryBuilder.computeLast7Days(items) }
    val insights = remember(items) { RepeatScammerDetector.computeHistoryInsights(items) }
    val repeatReportIds = remember(items) { RepeatScammerDetector.buildRepeatEntityKeysForHistory(items) }
    val redCount = remember(items) { items.count { it.verdict == VerdictLevel.RED } }
    val yellowCount = remember(items) { items.count { it.verdict == VerdictLevel.YELLOW } }
    val greenCount = remember(items) { items.count { it.verdict == VerdictLevel.GREEN } }

    val filteredItems = remember(items, selectedVerdictFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        items.filter { report ->
            val matchesVerdict = selectedVerdictFilter == null || report.verdict == selectedVerdictFilter
            val matchesQuery = q.isEmpty() ||
                report.headline.lowercase().contains(q) ||
                report.scamType.lowercase().contains(q) ||
                report.extractedText.lowercase().contains(q) ||
                report.summary.lowercase().contains(q)
            matchesVerdict && matchesQuery
        }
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
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.testTag("history_clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.history_clear_all))
                    }
                }
            }

            if (items.isEmpty()) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_empty_history_1798277026328)
                } else {
                    null
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AsyncImage(
                        model = R.drawable.img_empty_history_1798277026328,
                        contentDescription = stringResource(R.string.history_empty_title),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(170.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.history_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.history_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Weekly Privacy-First Safety Check-In + Search + Verdict Filter Chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekly_summary_card")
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
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.weekly_summary_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.weekly_summary_counts,
                                    weeklyStats.total,
                                    weeklyStats.redCount,
                                    weeklyStats.yellowCount,
                                    weeklyStats.greenCount
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.weekly_summary_privacy),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val msg = WeeklySummaryBuilder.buildPrivacySafeMessage(
                                        stats = weeklyStats,
                                        familyName = preferences.familyName,
                                        language = preferences.verdictLanguage
                                    )
                                    ShareHelper.shareWeeklyCheckIn(
                                        context = context,
                                        summaryText = msg,
                                        familyName = preferences.familyName,
                                        language = preferences.verdictLanguage
                                    )
                                },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("share_weekly_summary_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.weekly_summary_share_button))
                            }
                        }
                    }

                    if (insights.threatsStopped > 0 || insights.repeatScammerEntities > 0) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_insights_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Insights,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.history_insights_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        R.string.history_insights_stopped,
                                        insights.threatsStopped,
                                        insights.totalChecks
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                insights.topScamType?.let { top ->
                                    Text(
                                        text = stringResource(R.string.history_insights_top_type, top),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (insights.repeatScammerEntities > 0) {
                                    Text(
                                        text = stringResource(
                                            R.string.history_insights_repeats,
                                            insights.repeatScammerEntities
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LocalVerdictColors.current.redSolid,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.history_search_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("history_clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.history_clear_search_desc)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedVerdictFilter == null,
                            onClick = { selectedVerdictFilter = null },
                            label = { Text(stringResource(R.string.history_filter_all, items.size)) },
                            modifier = Modifier.testTag("history_filter_all")
                        )
                        FilterChip(
                            selected = selectedVerdictFilter == VerdictLevel.RED,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VerdictLevel.RED) null else VerdictLevel.RED
                            },
                            label = { Text(stringResource(R.string.history_filter_red, redCount)) },
                            modifier = Modifier.testTag("history_filter_red")
                        )
                        FilterChip(
                            selected = selectedVerdictFilter == VerdictLevel.YELLOW,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VerdictLevel.YELLOW) null else VerdictLevel.YELLOW
                            },
                            label = { Text(stringResource(R.string.history_filter_yellow, yellowCount)) },
                            modifier = Modifier.testTag("history_filter_yellow")
                        )
                        FilterChip(
                            selected = selectedVerdictFilter == VerdictLevel.GREEN,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VerdictLevel.GREEN) null else VerdictLevel.GREEN
                            },
                            label = { Text(stringResource(R.string.history_filter_green, greenCount)) },
                            modifier = Modifier.testTag("history_filter_green")
                        )
                    }
                }

                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.history_filter_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = {
                                    selectedVerdictFilter = null
                                    searchQuery = ""
                                }
                            ) {
                                Text(stringResource(R.string.history_show_all))
                            }
                        }
                    }
                } else {
                    val isVi = preferences.verdictLanguage.resolveEffective() == VerdictLanguage.VI
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredItems, key = { it.id }) { report ->
                            HistoryRowCard(
                                report = report,
                                isVi = isVi,
                                isRepeatMatch = report.id in repeatReportIds,
                                onClick = { onOpenReport(report) },
                                onDelete = { onDeleteReport(report.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.history_clear_confirm_title)) },
            text = { Text(stringResource(R.string.history_clear_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.history_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        )
    }
}

@Composable
private fun HistoryRowCard(
    report: ScanReport,
    isVi: Boolean,
    isRepeatMatch: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val verdictColors = LocalVerdictColors.current
    val (solid, container) = when (report.verdict) {
        VerdictLevel.RED -> verdictColors.redSolid to verdictColors.redContainer
        VerdictLevel.YELLOW -> verdictColors.yellowSolid to verdictColors.yellowContainer
        VerdictLevel.GREEN -> verdictColors.greenSolid to verdictColors.greenContainer
    }
    val dateLabel = remember(report.timestampMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(report.timestampMs))
    }

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_item_${report.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(container, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(solid, CircleShape)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = container
                    ) {
                        Text(
                            text = stringResource(report.verdict.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            color = solid,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (isRepeatMatch) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = verdictColors.redContainer
                        ) {
                            Text(
                                text = stringResource(R.string.history_repeat_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = verdictColors.redSolid,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${report.scamType} • ${stringResource(report.source.labelRes())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_history_${report.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.history_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
