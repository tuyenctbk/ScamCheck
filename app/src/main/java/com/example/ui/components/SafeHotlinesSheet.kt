package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HotlineCategory
import com.example.data.RegionPreset
import com.example.data.SafeHotlineEntry
import com.example.data.SafeHotlinesRepository
import com.example.data.ShareHelper
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalVerdictColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeHotlinesSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isVi = remember(preferences.verdictLanguage) {
        preferences.verdictLanguage.resolveEffective() == VerdictLanguage.VI
    }
    var selectedRegion by remember(preferences.region, isVi) {
        mutableStateOf(SafeHotlinesRepository.defaultRegionForSheet(preferences.region, isVi))
    }
    val hotlines = remember(selectedRegion) {
        SafeHotlinesRepository.hotlinesFor(selectedRegion)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val verdictColors = LocalVerdictColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("safe_hotlines_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.hotlines_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.hotlines_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hotlines_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_dismiss)
                    )
                }
            }

            // Region selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SafeHotlinesRepository.supportedRegions.forEach { region ->
                    FilterChip(
                        selected = selectedRegion == region,
                        onClick = { selectedRegion = region },
                        label = { Text(stringResource(region.displayNameRes())) },
                        modifier = Modifier.testTag("hotlines_region_${region.code.lowercase()}")
                    )
                }
            }

            // Golden Bank-Card Safety Reminder
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = verdictColors.yellowContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, verdictColors.yellowSolid.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreditCard,
                        contentDescription = null,
                        tint = verdictColors.yellowOnContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.hotlines_bank_card_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = verdictColors.yellowOnContainer
                    )
                }
            }

            // Hotline cards
            hotlines.forEach { entry ->
                HotlineCard(
                    entry = entry,
                    isVi = isVi,
                    onCall = { number -> ShareHelper.dialNumber(context, number) },
                    onOpenUrl = { url -> ShareHelper.openSafeUrl(context, url) }
                )
            }

            // Trusted Family Quick Call Shortcut (if configured)
            if (preferences.familyName.isNotBlank() || preferences.familyPhone.isNotBlank()) {
                OutlinedButton(
                    onClick = { ShareHelper.dialFamily(context, preferences.familyPhone) },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("hotlines_call_family_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (preferences.familyName.isNotBlank()) {
                            stringResource(R.string.recovery_call_family, preferences.familyName)
                        } else {
                            stringResource(R.string.recovery_call_family_default)
                        }
                    )
                }
            }

            // Anti-recovery-scam note
            Text(
                text = stringResource(R.string.hotlines_footer_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HotlineCard(
    entry: SafeHotlineEntry,
    isVi: Boolean,
    onCall: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val verdictColors = LocalVerdictColors.current
    val (icon, bg, fg) = when (entry.category) {
        HotlineCategory.EMERGENCY -> Triple(
            Icons.Rounded.LocalPolice,
            verdictColors.redContainer,
            verdictColors.redOnContainer
        )
        HotlineCategory.BANK -> Triple(
            Icons.Rounded.AccountBalance,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        HotlineCategory.FRAUD_REPORT -> Triple(
            Icons.Rounded.Shield,
            verdictColors.greenContainer,
            verdictColors.greenOnContainer
        )
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hotline_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(bg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = entry.title(isVi),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    val displayTarget = entry.number ?: entry.url?.removePrefix("https://").orEmpty()
                    if (displayTarget.isNotBlank()) {
                        Text(
                            text = displayTarget,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = entry.note(isVi),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.number != null) {
                Button(
                    onClick = { onCall(entry.number) },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (entry.category == HotlineCategory.EMERGENCY) {
                            verdictColors.redSolid
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hotline_call_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.hotlines_action_call, entry.number))
                }
            } else if (entry.url != null) {
                OutlinedButton(
                    onClick = { onOpenUrl(entry.url) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hotline_open_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.hotlines_action_open))
                }
            }
        }
    }
}
