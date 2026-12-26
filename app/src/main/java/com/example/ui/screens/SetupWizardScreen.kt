package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ContactPickerHelper
import com.example.data.RegionPreset
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage
import com.example.widget.PinWidgetResult
import com.example.widget.ScamCheckWidgetProvider
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupWizardScreen(
    initialPreferences: UserPreferences,
    onSkip: () -> Unit,
    onComplete: (
        familyName: String,
        familyPhone: String,
        backupFamilyName: String,
        backupFamilyPhone: String,
        region: RegionPreset,
        verdictLanguage: VerdictLanguage,
        runSampleAfter: Boolean
    ) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(1) }
    var familyName by remember { mutableStateOf(initialPreferences.familyName) }
    var familyPhone by remember { mutableStateOf(initialPreferences.familyPhone) }
    var backupFamilyName by remember { mutableStateOf(initialPreferences.backupFamilyName) }
    var backupFamilyPhone by remember { mutableStateOf(initialPreferences.backupFamilyPhone) }
    var showBackupFields by remember {
        mutableStateOf(initialPreferences.backupFamilyName.isNotBlank() || initialPreferences.backupFamilyPhone.isNotBlank())
    }
    var selectedRegion by remember { mutableStateOf(initialPreferences.region) }
    var selectedLanguage by remember { mutableStateOf(initialPreferences.verdictLanguage) }

    val detectedLangName = remember {
        VerdictLanguage.AUTO.resolveEffective(Locale.getDefault()).displayName
    }
    val pinRequestedToast = stringResource(R.string.pin_widget_requested_toast)
    val pinManualToast = stringResource(R.string.pin_widget_manual_toast)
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
                    context.getString(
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
                    context.getString(
                        R.string.pick_contact_loaded_toast,
                        picked.name.ifBlank { picked.phone }
                    )
                )
            } else {
                onShowMessage(pickContactFailedToast)
            }
        }
    }

    BackHandler(enabled = step > 1) {
        step = 1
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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Top bar: step indicator + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (step == 1) {
                            stringResource(R.string.setup_step_one_label)
                        } else {
                            stringResource(R.string.setup_step_two_label)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier.testTag("setup_skip_button")
                ) {
                    Text(stringResource(R.string.setup_skip))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { if (step == 1) 0.5f else 1f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "setup_step_transition",
                modifier = Modifier.weight(1f)
            ) { activeStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (activeStep == 1) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FamilyRestroom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.setup_step_one_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.setup_step_one_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = familyName,
                                    onValueChange = { familyName = it },
                                    label = { Text(stringResource(R.string.settings_family_name)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setup_family_name_input")
                                )
                                OutlinedTextField(
                                    value = familyPhone,
                                    onValueChange = { familyPhone = it },
                                    label = { Text(stringResource(R.string.settings_family_phone)) },
                                    supportingText = { Text(stringResource(R.string.setup_phone_hint)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setup_family_phone_input")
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
                                        .testTag("setup_pick_primary_contact_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Contacts,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.pick_from_contacts))
                                }
                                TextButton(
                                    onClick = { showBackupFields = !showBackupFields },
                                    modifier = Modifier.testTag("setup_toggle_backup_button")
                                ) {
                                    Text(stringResource(R.string.settings_backup_family_header))
                                }
                                if (showBackupFields) {
                                    OutlinedTextField(
                                        value = backupFamilyName,
                                        onValueChange = { backupFamilyName = it },
                                        label = { Text(stringResource(R.string.settings_backup_family_name)) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("setup_backup_name_input")
                                    )
                                    OutlinedTextField(
                                        value = backupFamilyPhone,
                                        onValueChange = { backupFamilyPhone = it },
                                        label = { Text(stringResource(R.string.settings_backup_family_phone)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("setup_backup_phone_input")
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
                                            .testTag("setup_pick_backup_contact_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Contacts,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.pick_from_contacts))
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Preview on verdict screen: " + if (familyName.isNotBlank()) {
                                    "big buttons for \"WhatsApp ${familyName.trim()}\" and \"Text ${familyName.trim()}\"."
                                } else {
                                    "you can leave this blank and add someone anytime in Family & AI."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.setup_step_two_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.setup_step_two_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Verdict & Voice Language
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Translate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_language_section),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = "Detected phone language: $detectedLangName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    VerdictLanguage.entries.forEach { lang ->
                                        FilterChip(
                                            selected = selectedLanguage == lang,
                                            onClick = { selectedLanguage = lang },
                                            label = { Text(lang.displayName) },
                                            modifier = Modifier.testTag("setup_lang_${lang.code.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        // Local Scam Region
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_region_section),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RegionPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = selectedRegion == preset,
                                            onClick = { selectedRegion = preset },
                                            label = { Text(preset.displayName) },
                                            modifier = Modifier.testTag("setup_region_${preset.code.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        // One-Tap Pin Home Widget card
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Widgets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.pin_widget_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.pin_widget_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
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
                                        .height(48.dp)
                                        .testTag("pin_widget_wizard_button")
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
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Bottom Navigation Buttons
            Spacer(modifier = Modifier.height(12.dp))
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("setup_next_button")
                ) {
                    Text(
                        text = stringResource(R.string.setup_next),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            onComplete(
                                familyName,
                                familyPhone,
                                backupFamilyName,
                                backupFamilyPhone,
                                selectedRegion,
                                selectedLanguage,
                                false
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("setup_finish_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.setup_finish),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { step = 1 },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("setup_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.setup_back))
                        }
                        OutlinedButton(
                            onClick = {
                                onComplete(
                                    familyName,
                                    familyPhone,
                                    backupFamilyName,
                                    backupFamilyPhone,
                                    selectedRegion,
                                    selectedLanguage,
                                    true
                                )
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("setup_finish_try_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.setup_finish_try))
                        }
                    }
                }
            }
        }
    }
}
