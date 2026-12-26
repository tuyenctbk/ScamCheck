package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GuardianPinHelper
import com.example.data.UserPreferences
import com.example.ui.theme.LocalVerdictColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrustedSafeListCard(
    trustedItems: List<String>,
    onAddItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftItem by remember { mutableStateOf("") }
    val verdictColors = LocalVerdictColors.current

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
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
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = verdictColors.greenSolid
                )
                Text(
                    text = stringResource(R.string.safe_list_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Text(
                text = stringResource(R.string.safe_list_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draftItem,
                    onValueChange = { draftItem = it },
                    label = { Text(stringResource(R.string.safe_list_input_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("safe_list_input")
                )
                Button(
                    onClick = {
                        val cleaned = GuardianPinHelper.normalizeSafeItem(draftItem)
                        if (cleaned.isNotBlank()) {
                            onAddItem(cleaned)
                            draftItem = ""
                        }
                    },
                    enabled = GuardianPinHelper.normalizeSafeItem(draftItem).isNotBlank(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("safe_list_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.safe_list_add_button))
                }
            }

            if (trustedItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.safe_list_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    trustedItems.forEachIndexed { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = verdictColors.greenContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, verdictColors.greenSolid.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("safe_list_chip_$idx")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 14.dp, end = 2.dp)
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = verdictColors.greenOnContainer
                                )
                                IconButton(
                                    onClick = { onRemoveItem(item) },
                                    modifier = Modifier.testTag("safe_list_remove_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.safe_list_remove_desc, item),
                                        tint = verdictColors.greenOnContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.safe_list_hard_rule_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
fun GuardianLockSettingsCard(
    hasGuardianPin: Boolean,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPinDialog by remember { mutableStateOf(false) }
    val verdictColors = LocalVerdictColors.current

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (hasGuardianPin) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = if (hasGuardianPin) verdictColors.greenSolid else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.guardian_lock_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (hasGuardianPin) {
                        verdictColors.greenContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (hasGuardianPin) {
                            stringResource(R.string.guardian_lock_status_on)
                        } else {
                            stringResource(R.string.guardian_lock_status_off)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (hasGuardianPin) {
                            verdictColors.greenOnContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.guardian_lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!hasGuardianPin) {
                OutlinedButton(
                    onClick = { showPinDialog = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("guardian_set_pin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.guardian_set_pin_button))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPinDialog = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("guardian_change_pin_button")
                    ) {
                        Text(stringResource(R.string.guardian_change_pin_button))
                    }
                    OutlinedButton(
                        onClick = onDisablePin,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("guardian_remove_pin_button")
                    ) {
                        Text(stringResource(R.string.guardian_remove_pin_button))
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        SetGuardianPinDialog(
            isChanging = hasGuardianPin,
            onDismiss = { showPinDialog = false },
            onConfirmPin = { pin ->
                showPinDialog = false
                onSetPin(pin)
            }
        )
    }
}

@Composable
private fun SetGuardianPinDialog(
    isChanging: Boolean,
    onDismiss: () -> Unit,
    onConfirmPin: (String) -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isChanging) {
                    stringResource(R.string.guardian_dialog_change_title)
                } else {
                    stringResource(R.string.guardian_dialog_set_title)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = pin1,
                    onValueChange = {
                        pin1 = it.filter { ch -> ch.isDigit() }.take(4)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.guardian_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guardian_pin_input")
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = {
                        pin2 = it.filter { ch -> ch.isDigit() }.take(4)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.guardian_pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guardian_pin_confirm_input")
                )
                errorRes?.let { err ->
                    Text(
                        text = stringResource(err),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !GuardianPinHelper.isValidPinFormat(pin1) -> {
                            errorRes = R.string.guardian_pin_error_digits
                        }
                        pin1 != pin2 -> {
                            errorRes = R.string.guardian_pin_error_mismatch
                        }
                        else -> onConfirmPin(pin1)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("guardian_save_pin_button")
            ) {
                Text(stringResource(R.string.guardian_save_pin))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_dismiss))
            }
        }
    )
}

@Composable
fun SettingsLockGate(
    preferences: UserPreferences,
    onUnlocked: () -> Unit,
    onResetPinCleared: () -> Unit,
    onOpenScamGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    var enteredPin by remember { mutableStateOf("") }
    var wrongPinError by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.guardian_gate_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.guardian_gate_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = {
                            enteredPin = it.filter { ch -> ch.isDigit() }.take(4)
                            wrongPinError = false
                        },
                        label = { Text(stringResource(R.string.guardian_pin_label)) },
                        singleLine = true,
                        isError = wrongPinError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guardian_unlock_pin_input")
                    )
                    if (wrongPinError) {
                        Text(
                            text = stringResource(R.string.guardian_wrong_pin),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = {
                            if (GuardianPinHelper.verifyPin(enteredPin, preferences.guardianPinHash)) {
                                enteredPin = ""
                                wrongPinError = false
                                onUnlocked()
                            } else {
                                wrongPinError = true
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("guardian_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.guardian_unlock_button))
                    }

                    TextButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guardian_forgot_pin_button")
                    ) {
                        Text(
                            text = stringResource(R.string.guardian_forgot_pin_button),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenScamGuide,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("guardian_open_guide_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.guardian_open_guide_button))
            }
        }
    }

    if (showResetDialog) {
        ResetGuardianPinDialog(
            preferences = preferences,
            onDismiss = { showResetDialog = false },
            onResetSuccess = {
                showResetDialog = false
                onResetPinCleared()
            }
        )
    }
}

@Composable
private fun ResetGuardianPinDialog(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onResetSuccess: () -> Unit
) {
    val hasPhone = GuardianPinHelper.hasResetPhoneAvailable(preferences)
    var last4 by remember { mutableStateOf("") }
    var mismatchError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.guardian_reset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (hasPhone) {
                        stringResource(R.string.guardian_reset_phone_body)
                    } else {
                        stringResource(R.string.guardian_reset_no_phone_body)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (hasPhone) {
                    OutlinedTextField(
                        value = last4,
                        onValueChange = {
                            last4 = it.filter { ch -> ch.isDigit() }.take(4)
                            mismatchError = false
                        },
                        label = { Text(stringResource(R.string.guardian_reset_last4_label)) },
                        singleLine = true,
                        isError = mismatchError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guardian_reset_last4_input")
                    )
                    if (mismatchError) {
                        Text(
                            text = stringResource(R.string.guardian_reset_wrong_last4),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!hasPhone || GuardianPinHelper.matchesResetPhoneLast4(last4, preferences)) {
                        onResetSuccess()
                    } else {
                        mismatchError = true
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("guardian_reset_confirm_button")
            ) {
                Text(stringResource(R.string.guardian_reset_confirm_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_dismiss))
            }
        }
    )
}
