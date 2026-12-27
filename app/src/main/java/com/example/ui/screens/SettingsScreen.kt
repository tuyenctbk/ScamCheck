package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppEventRecord
import com.example.data.ContactPickerHelper
import com.example.data.EngagementState
import com.example.data.EngineMode
import com.example.data.RegionPreset
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.ui.components.AppFeedbackAndActivityCard
import com.example.ui.components.GuardianLockSettingsCard
import com.example.ui.components.TrustedSafeListCard
import com.example.widget.PinWidgetResult
import com.example.widget.ScamCheckWidgetProvider
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onSaveFamilyContact: (String, String, String, String) -> Unit,
    onSelectEngineMode: (EngineMode) -> Unit,
    onToggleRedactPii: (Boolean) -> Unit,
    onSelectRegion: (RegionPreset) -> Unit,
    onSelectVerdictLanguage: (VerdictLanguage) -> Unit,
    onToggleSlowSpeech: (Boolean) -> Unit,
    onToggleAutoReadWarnings: (Boolean) -> Unit,
    onToggleSeniorComfortMode: (Boolean) -> Unit,
    onAddSafeListItem: (String, String) -> Unit,
    onRemoveSafeListItem: (String) -> Unit,
    onSetGuardianPin: (String, String) -> Unit,
    onDisableGuardianPin: (String) -> Unit,
    onOpenScamGuide: () -> Unit,
    onOpenSetupWizard: () -> Unit,
    onShowMessage: (String) -> Unit,
    engagementState: EngagementState = EngagementState(),
    recentEvents: List<AppEventRecord> = emptyList(),
    isCheckingUpdate: Boolean = false,
    onShareApp: () -> Unit = {},
    onRateApp: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onClearEventLog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var familyName by remember { mutableStateOf(preferences.familyName) }
    var familyPhone by remember { mutableStateOf(preferences.familyPhone) }
    var backupFamilyName by remember { mutableStateOf(preferences.backupFamilyName) }
    var backupFamilyPhone by remember { mutableStateOf(preferences.backupFamilyPhone) }
    val detectedLangName = remember {
        VerdictLanguage.AUTO.resolveEffective(Locale.getDefault()).displayName
    }
    val pinRequestedToast = stringResource(R.string.pin_widget_requested_toast)
    val pinManualToast = stringResource(R.string.pin_widget_manual_toast)
    val safeAddedToast = stringResource(R.string.safe_list_added_toast)
    val pinEnabledToast = stringResource(R.string.guardian_pin_enabled_toast)
    val pinDisabledToast = stringResource(R.string.guardian_pin_disabled_toast)
    val pickContactFailedToast = stringResource(R.string.pick_contact_failed_toast)

    val primaryContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = ContactPickerHelper.extractFromUri(context, result.data?.data)
            if (picked != null) {
                if (picked.name.isNotBlank()) familyName = picked.name
                if (picked.phone.isNotBlank()) familyPhone = picked.phone
                onShowMessage(
                    resources.getString(
                        R.string.pick_contact_loaded_toast,
                        picked.name.ifBlank { picked.phone }
                    )
                )
            } else {
                onShowMessage(pickContactFailedToast)
            }
        }
    }

    val backupContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = ContactPickerHelper.extractFromUri(context, result.data?.data)
            if (picked != null) {
                if (picked.name.isNotBlank()) backupFamilyName = picked.name
                if (picked.phone.isNotBlank()) backupFamilyPhone = picked.phone
                onShowMessage(
                    resources.getString(
                        R.string.pick_contact_loaded_toast,
                        picked.name.ifBlank { picked.phone }
                    )
                )
            } else {
                onShowMessage(pickContactFailedToast)
            }
        }
    }

    LaunchedEffect(
        preferences.familyName,
        preferences.familyPhone,
        preferences.backupFamilyName,
        preferences.backupFamilyPhone
    ) {
        familyName = preferences.familyName
        familyPhone = preferences.familyPhone
        backupFamilyName = preferences.backupFamilyName
        backupFamilyPhone = preferences.backupFamilyPhone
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // 1. Trusted Family Contact
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FamilyRestroom,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_family_section),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_family_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = familyName,
                        onValueChange = { familyName = it },
                        label = { Text(stringResource(R.string.settings_family_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_name_input")
                    )
                    OutlinedTextField(
                        value = familyPhone,
                        onValueChange = { familyPhone = it },
                        label = { Text(stringResource(R.string.settings_family_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_phone_input")
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                primaryContactLauncher.launch(ContactPickerHelper.createPickPhoneIntent())
                            }.onFailure {
                                onShowMessage(pickContactFailedToast)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_primary_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.pick_from_contacts))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = stringResource(R.string.settings_backup_family_header),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = backupFamilyName,
                        onValueChange = { backupFamilyName = it },
                        label = { Text(stringResource(R.string.settings_backup_family_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_family_name_input")
                    )
                    OutlinedTextField(
                        value = backupFamilyPhone,
                        onValueChange = { backupFamilyPhone = it },
                        label = { Text(stringResource(R.string.settings_backup_family_phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_family_phone_input")
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                backupContactLauncher.launch(ContactPickerHelper.createPickPhoneIntent())
                            }.onFailure {
                                onShowMessage(pickContactFailedToast)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_backup_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.pick_from_contacts))
                    }

                    Button(
                        onClick = {
                            onSaveFamilyContact(
                                familyName,
                                familyPhone,
                                backupFamilyName,
                                backupFamilyPhone
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_family_contact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_save_contact))
                    }
                    OutlinedButton(
                        onClick = onOpenSetupWizard,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_setup_again_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_run_setup_again))
                    }
                }
            }

            // 1b. Trusted Safe List
            TrustedSafeListCard(
                trustedItems = preferences.trustedSafeItems,
                onAddItem = { item -> onAddSafeListItem(item, safeAddedToast) },
                onRemoveItem = onRemoveSafeListItem
            )

            // 1c. Guardian Lock PIN
            GuardianLockSettingsCard(
                hasGuardianPin = preferences.hasGuardianPin,
                onSetPin = { pin -> onSetGuardianPin(pin, pinEnabledToast) },
                onDisablePin = { onDisableGuardianPin(pinDisabledToast) }
            )

            // 2. AI & Fallback Engine Mode
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_ai_section),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    EngineModeOptionRow(
                        title = stringResource(R.string.settings_mode_auto),
                        description = stringResource(R.string.settings_mode_auto_desc),
                        selected = preferences.engineMode == EngineMode.AUTO,
                        onClick = { onSelectEngineMode(EngineMode.AUTO) },
                        testTag = "mode_auto_option"
                    )
                    EngineModeOptionRow(
                        title = stringResource(R.string.settings_mode_privacy),
                        description = stringResource(R.string.settings_mode_privacy_desc),
                        selected = preferences.engineMode == EngineMode.PRIVACY_TEXT_ONLY,
                        onClick = { onSelectEngineMode(EngineMode.PRIVACY_TEXT_ONLY) },
                        testTag = "mode_privacy_option"
                    )
                    EngineModeOptionRow(
                        title = stringResource(R.string.settings_mode_offline),
                        description = stringResource(R.string.settings_mode_offline_desc),
                        selected = preferences.engineMode == EngineMode.OFFLINE_ONLY,
                        onClick = { onSelectEngineMode(EngineMode.OFFLINE_ONLY) },
                        testTag = "mode_offline_option"
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_pii_toggle),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.settings_pii_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = preferences.redactPiiBeforeCloud,
                                onCheckedChange = onToggleRedactPii,
                                modifier = Modifier.testTag("pii_redaction_switch")
                            )
                        }
                    }
                }
            }

            // 3. Regional Scam Context
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_region_section),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_region_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RegionPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = preferences.region == preset,
                                onClick = { onSelectRegion(preset) },
                                label = { Text(stringResource(preset.displayNameRes())) },
                                modifier = Modifier.testTag("region_${preset.code.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = stringResource(preferences.region.contextHintRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3b. Verdict & Voice Language
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_language_section),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_language_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_detected_language, detectedLangName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VerdictLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = preferences.verdictLanguage == lang,
                                onClick = { onSelectVerdictLanguage(lang) },
                                label = {
                                    Text(
                                        if (lang == VerdictLanguage.AUTO) {
                                            stringResource(R.string.lang_auto_phone)
                                        } else {
                                            lang.displayName
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("settings_lang_${lang.code.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 4. Voice Readout Preference (Slow speech + Auto-read Red/Yellow)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_speech_section),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.settings_slow_speech),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.slowSpeech,
                            onCheckedChange = onToggleSlowSpeech,
                            modifier = Modifier.testTag("slow_speech_switch")
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_auto_read_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.settings_auto_read_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = preferences.autoReadWarnings,
                                onCheckedChange = onToggleAutoReadWarnings,
                                modifier = Modifier.testTag("auto_read_warnings_switch")
                            )
                        }
                    }
                }
            }

            // 4b. Display & Comfort (Extra-large text & high contrast)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextIncrease,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_comfort_section),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.settings_comfort_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.settings_comfort_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = preferences.seniorComfortMode,
                        onCheckedChange = onToggleSeniorComfortMode,
                        modifier = Modifier.testTag("senior_comfort_switch")
                    )
                }
            }

            // 4c. Home Screen Widget (One-Tap Pin)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.pin_widget_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.pin_widget_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val result = ScamCheckWidgetProvider.requestPinWidget(context)
                            onShowMessage(
                                if (result == PinWidgetResult.REQUESTED) pinRequestedToast else pinManualToast
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pin_widget_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.pin_widget_button))
                    }
                }
            }

            // 5. Calm 5-Card Scam Spotting Guide
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.guide_entry_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.guide_entry_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenScamGuide,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_scam_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.guide_open_button))
                    }
                }
            }

            // 6. Updates, Sharing & Privacy-Safe Activity Log
            AppFeedbackAndActivityCard(
                engagementState = engagementState,
                recentEvents = recentEvents,
                isCheckingUpdate = isCheckingUpdate,
                onShareApp = onShareApp,
                onRateApp = onRateApp,
                onCheckUpdates = onCheckUpdates,
                onClearEventLog = onClearEventLog
            )

            // Privacy pledge footer
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_pledge),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EngineModeOptionRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
