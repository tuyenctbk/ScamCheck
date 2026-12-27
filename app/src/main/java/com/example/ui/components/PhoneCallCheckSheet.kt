package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.UserPreferences
import com.example.data.VerdictLanguage

data class CallerTacticChip(
    val id: String,
    val labelRes: Int,
    val labelEn: String,
    val labelVi: String,
    val analysisPhraseEn: String,
    val analysisPhraseVi: String
) {
    fun label(isVi: Boolean): String = if (isVi) labelVi else labelEn
    fun phrase(isVi: Boolean): String = if (isVi) analysisPhraseVi else analysisPhraseEn
}

object PhoneCallScriptBuilder {
    val tactics: List<CallerTacticChip> = listOf(
        CallerTacticChip(
            id = "police_gov",
            labelRes = R.string.tactic_police_gov,
            labelEn = "Claimed to be Police / Gov / VNeID",
            labelVi = "Tự xưng Công an / Tòa án / VNeID",
            analysisPhraseEn = "Caller claimed to be police, court, or government / VNeID officer threatening arrest or legal trouble.",
            analysisPhraseVi = "Người gọi tự xưng công an, viện kiểm sát, tòa án hoặc cán bộ VNeID hù dọa điều tra."
        ),
        CallerTacticChip(
            id = "bank_locked",
            labelRes = R.string.tactic_bank_locked,
            labelEn = "Claimed to be Bank / Locked Card",
            labelVi = "Tự xưng Ngân hàng / Khóa thẻ",
            analysisPhraseEn = "Caller claimed to be my bank warning my account or card is locked or hacked.",
            analysisPhraseVi = "Người gọi tự xưng nhân viên ngân hàng báo khóa tài khoản hoặc giao dịch lạ."
        ),
        CallerTacticChip(
            id = "otp_pin",
            labelRes = R.string.tactic_otp_pin,
            labelEn = "Asked for OTP / PIN / Password",
            labelVi = "Hỏi mã OTP / PIN / Mật khẩu",
            analysisPhraseEn = "Caller asked for a 6-digit OTP code, bank PIN, password, or biometric update.",
            analysisPhraseVi = "Người gọi hỏi mã OTP, mật khẩu ngân hàng hoặc yêu cầu cập nhật sinh trắc."
        ),
        CallerTacticChip(
            id = "safe_account",
            labelRes = R.string.tactic_safe_account,
            labelEn = "Move money to 'safe account'",
            labelVi = "Chuyển tiền sang 'tài khoản an toàn'",
            analysisPhraseEn = "Caller asked me to transfer money to a 'safe account' or 'verification account' for protection.",
            analysisPhraseVi = "Người gọi yêu cầu chuyển tiền sang tài khoản an toàn hoặc tài khoản tạm giữ để xác minh."
        ),
        CallerTacticChip(
            id = "remote_video",
            labelRes = R.string.tactic_remote_video,
            labelEn = "Asked to install app / video call",
            labelVi = "Bảo cài app lạ / gọi video",
            analysisPhraseEn = "Caller asked me to install AnyDesk/remote app or join a video call to show my face and ID.",
            analysisPhraseVi = "Người gọi bảo cài app điều khiển từ xa (AnyDesk) hoặc gọi video xác minh giấy tờ."
        ),
        CallerTacticChip(
            id = "stay_secret",
            labelRes = R.string.tactic_stay_secret,
            labelEn = "Told me not to hang up or tell family",
            labelVi = "Dặn giữ máy, không báo người thân",
            analysisPhraseEn = "Caller told me to stay on the line, do not hang up, and keep it secret from my family.",
            analysisPhraseVi = "Người gọi dặn không được cúp máy, giữ máy liên tục và không nói cho người thân."
        )
    )

    fun buildCompiledReportInput(
        callerNumber: String,
        selectedIds: Set<String>,
        notes: String,
        isVi: Boolean
    ): String {
        val selectedPhrases = tactics
            .filter { it.id in selectedIds }
            .map { it.phrase(isVi) }
        return buildString {
            appendLine(if (isVi) "Kiểm tra cuộc gọi lạ:" else "Phone Call Scam Check:")
            if (callerNumber.isNotBlank()) {
                appendLine(
                    if (isVi) "Số / tên người gọi: ${callerNumber.trim()}"
                    else "Caller number / ID: ${callerNumber.trim()}"
                )
            }
            if (selectedPhrases.isNotEmpty()) {
                selectedPhrases.forEach { appendLine("- $it") }
            }
            if (notes.isNotBlank()) {
                appendLine(
                    if (isVi) "Chi tiết người gọi nói: ${notes.trim()}"
                    else "What the caller said: ${notes.trim()}"
                )
            }
        }.trim()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhoneCallCheckSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onSubmitScript: (String) -> Unit
) {
    val context = LocalContext.current
    val isVi = remember(preferences.verdictLanguage) {
        preferences.verdictLanguage.resolveEffective() == VerdictLanguage.VI
    }
    var callerNumber by remember { mutableStateOf("") }
    var callerNotes by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    val speechIntent = remember(preferences.verdictLanguage) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferences.verdictLanguage.effectiveTag())
        }
    }
    val hasVoiceInput = remember(speechIntent) {
        speechIntent.resolveActivity(context.packageManager) != null
    }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            if (spoken.isNotBlank()) {
                callerNotes = if (callerNotes.isBlank()) spoken else "${callerNotes.trim()} $spoken"
            }
        }
    }

    val canSubmit = selectedIds.isNotEmpty() || callerNotes.isNotBlank() || callerNumber.isNotBlank()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("phone_call_check_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.call_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.call_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("call_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_dismiss)
                    )
                }
            }

            // Reassuring golden reminder
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.call_sheet_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            OutlinedTextField(
                value = callerNumber,
                onValueChange = { callerNumber = it },
                label = { Text(stringResource(R.string.call_number_label)) },
                placeholder = { Text(stringResource(R.string.call_number_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("call_number_input")
            )

            Text(
                text = stringResource(R.string.call_tactics_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PhoneCallScriptBuilder.tactics.forEach { tactic ->
                    val selected = tactic.id in selectedIds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) selectedIds.remove(tactic.id) else selectedIds.add(tactic.id)
                        },
                        label = { Text(stringResource(tactic.labelRes)) },
                        modifier = Modifier.testTag("call_tactic_${tactic.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.call_notes_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hasVoiceInput) {
                    TextButton(
                        onClick = { runCatching { voiceLauncher.launch(speechIntent) } },
                        modifier = Modifier.testTag("call_voice_input_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.call_voice_button))
                    }
                }
            }

            OutlinedTextField(
                value = callerNotes,
                onValueChange = { callerNotes = it },
                placeholder = { Text(stringResource(R.string.call_notes_hint)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("call_notes_input")
            )

            Button(
                onClick = {
                    val compiled = PhoneCallScriptBuilder.buildCompiledReportInput(
                        callerNumber = callerNumber,
                        selectedIds = selectedIds.toSet(),
                        notes = callerNotes,
                        isVi = isVi
                    )
                    onSubmitScript(compiled)
                },
                enabled = canSubmit,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("phone_call_submit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.call_submit_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
