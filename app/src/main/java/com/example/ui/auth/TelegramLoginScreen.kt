package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.telegram.TdAuthState
import com.example.data.telegram.TdConnectionState
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.VaultDeepSlate
import com.example.ui.theme.VaultMidnight
import com.example.ui.theme.VaultObsidian
import com.example.viewmodel.TelegramAuthViewModel

@Composable
fun TelegramLoginScreen(
    viewModel: TelegramAuthViewModel
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val phoneInput by viewModel.phoneInput.collectAsStateWithLifecycle()
    val otpInput by viewModel.otpInput.collectAsStateWithLifecycle()
    val passwordInput by viewModel.passwordInput.collectAsStateWithLifecycle()
    val resendCooldown by viewModel.resendCooldownSeconds.collectAsStateWithLifecycle()
    val customApiId by viewModel.customApiIdInput.collectAsStateWithLifecycle()
    val customApiHash by viewModel.customApiHashInput.collectAsStateWithLifecycle()
    val showApiSetupDialog by viewModel.showApiSetupDialog.collectAsStateWithLifecycle()
    val apiSetupError by viewModel.apiSetupErrorMessage.collectAsStateWithLifecycle()

    if (showApiSetupDialog) {
        TelegramApiSetupDialog(
            apiIdInput = customApiId,
            apiHashInput = customApiHash,
            errorMessage = apiSetupError,
            onApiIdChange = { viewModel.updateCustomApiId(it) },
            onApiHashChange = { viewModel.updateCustomApiHash(it) },
            onSave = { viewModel.saveCustomApiCredentials() },
            onClear = { viewModel.clearCustomApiCredentials() },
            onDismiss = { viewModel.setShowApiSetupDialog(false) }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultObsidian)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_vault_1795921170236),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VaultObsidian.copy(alpha = 0.42f),
                            VaultMidnight.copy(alpha = 0.92f),
                            VaultObsidian
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = VaultDeepSlate.copy(alpha = 0.9f),
                    border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.65f)),
                    shadowElevation = 14.dp,
                    modifier = Modifier.size(86.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_televault_logo_1795921167074),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(26.dp))
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.auth_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.telegram_login_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB5CCE2),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (authState !is TdAuthState.MissingApiCredentials) {
                        ConnectionStatusBadge(connectionState = connectionState)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    AssistChip(
                        onClick = { viewModel.setShowApiSetupDialog(true) },
                        label = { Text("Telegram API Setup", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Configure Telegram API Credentials",
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = VaultMidnight.copy(alpha = 0.7f),
                            labelColor = ElectricCyan
                        ),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("open_api_credentials_dialog_button")
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = VaultDeepSlate.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = authState,
                        label = "telegram_auth_step",
                        modifier = Modifier.padding(20.dp)
                    ) { state ->
                        when (state) {
                            is TdAuthState.MissingApiCredentials -> {
                                MissingCredentialsCard(
                                    apiIdInput = customApiId,
                                    apiHashInput = customApiHash,
                                    errorMessage = apiSetupError,
                                    onApiIdChange = { viewModel.updateCustomApiId(it) },
                                    onApiHashChange = { viewModel.updateCustomApiHash(it) },
                                    onSaveCredentials = { viewModel.saveCustomApiCredentials() },
                                    onRetry = { viewModel.retryInitialization() }
                                )
                            }
                            is TdAuthState.Initializing,
                            is TdAuthState.LoggingOut -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = ElectricCyan)
                                    Text(
                                        text = if (state is TdAuthState.LoggingOut)
                                            "Closing Telegram session securely…"
                                        else
                                            "Connecting to Telegram MTProto network…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFD5E6F5)
                                    )
                                }
                            }
                            is TdAuthState.WaitPhoneNumber -> {
                                PhoneStepContent(
                                    phoneInput = phoneInput,
                                    onPhoneChange = { viewModel.updatePhoneInput(it) },
                                    onSelectPrefix = { viewModel.applyCountryPrefix(it) },
                                    isSubmitting = isSubmitting,
                                    errorMessage = state.errorMessage,
                                    onSubmitPhone = { viewModel.submitPhoneNumber() }
                                )
                            }
                            is TdAuthState.WaitOtpCode -> {
                                OtpStepContent(
                                    state = state,
                                    otpInput = otpInput,
                                    onOtpChange = { viewModel.updateOtpInput(it) },
                                    isSubmitting = isSubmitting,
                                    resendCooldownSeconds = resendCooldown,
                                    onVerifyOtp = { viewModel.submitOtpCode() },
                                    onResendOtp = { viewModel.resendOtpCode() },
                                    onChangePhone = { viewModel.changePhoneNumber() }
                                )
                            }
                            is TdAuthState.WaitPassword -> {
                                PasswordStepContent(
                                    state = state,
                                    passwordInput = passwordInput,
                                    onPasswordChange = { viewModel.updatePasswordInput(it) },
                                    isSubmitting = isSubmitting,
                                    onSubmitPassword = { viewModel.submitCloudPassword() }
                                )
                            }
                            is TdAuthState.Error -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Connection Error",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFFFB4AB)
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD5E6F5),
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { viewModel.retryInitialization() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ElectricCyan,
                                            contentColor = VaultObsidian
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("telegram_retry_connect_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Retry Connection", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            is TdAuthState.Ready -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = EmeraldSync)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoginFeaturePill(
                        icon = Icons.Default.CloudUpload,
                        label = "Auto Telegram Backup",
                        modifier = Modifier.weight(1f)
                    )
                    LoginFeaturePill(
                        icon = Icons.Default.DocumentScanner,
                        label = stringResource(R.string.auth_feature_scanner),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoginFeaturePill(
                        icon = Icons.Default.TableChart,
                        label = stringResource(R.string.auth_feature_converter),
                        modifier = Modifier.weight(1f)
                    )
                    LoginFeaturePill(
                        icon = Icons.Default.Lock,
                        label = stringResource(R.string.auth_feature_offline),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBadge(connectionState: TdConnectionState) {
    val dotColor = when (connectionState) {
        TdConnectionState.READY -> EmeraldSync
        TdConnectionState.WAITING_FOR_NETWORK -> Color(0xFFFFB4AB)
        TdConnectionState.CONNECTING, TdConnectionState.UPDATING -> AmberAudio
    }
    Surface(
        shape = CircleShape,
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("tdlib_connection_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = "TDLib MTProto • ${connectionState.label}",
                style = MaterialTheme.typography.labelSmall,
                color = dotColor
            )
        }
    }
}

@Composable
private fun PhoneStepContent(
    phoneInput: String,
    onPhoneChange: (String) -> Unit,
    onSelectPrefix: (String) -> Unit,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmitPhone: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = ElectricCyan.copy(alpha = 0.16f), shape = CircleShape) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Sign in with Telegram",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Enter your Telegram number to receive an official OTP in your Telegram app",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9EB9D4)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("+880" to "BD +880", "+91" to "IN +91", "+1" to "US +1", "+44" to "UK +44").forEach { (prefix, label) ->
                AssistChip(
                    onClick = { onSelectPrefix(prefix) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (phoneInput.startsWith(prefix)) ElectricCyan.copy(alpha = 0.2f) else VaultMidnight,
                        labelColor = if (phoneInput.startsWith(prefix)) ElectricCyan else Color(0xFFD0E3F5)
                    )
                )
            }
        }

        OutlinedTextField(
            value = phoneInput,
            onValueChange = onPhoneChange,
            label = { Text("Telegram Phone Number (E.164)") },
            placeholder = { Text("+88017XXXXXXXX") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = ElectricCyan) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = Color(0xFF3E5A78),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = ElectricCyan,
                unfocusedLabelColor = Color(0xFF9EB9D4)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_login_phone_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFFB4AB)
            )
        }

        Button(
            onClick = onSubmitPhone,
            enabled = !isSubmitting && phoneInput.trim().length >= 7,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = VaultObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("telegram_login_send_otp_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = VaultObsidian
                )
                Spacer(modifier = Modifier.width(10.dp))
            } else {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = "Send Telegram OTP",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OtpStepContent(
    state: TdAuthState.WaitOtpCode,
    otpInput: String,
    onOtpChange: (String) -> Unit,
    isSubmitting: Boolean,
    resendCooldownSeconds: Int,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onChangePhone: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = EmeraldSync.copy(alpha = 0.16f), shape = CircleShape) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = EmeraldSync,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Verify Telegram OTP",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "${state.phoneNumber} • Code sent via ${state.deliveryMethod}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSync
                )
            }
        }

        OutlinedTextField(
            value = otpInput,
            onValueChange = onOtpChange,
            label = { Text("${state.codeLength}-Digit Telegram Code") },
            placeholder = { Text("12345") },
            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = EmeraldSync) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmeraldSync,
                unfocusedBorderColor = Color(0xFF3E5A78),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = EmeraldSync,
                unfocusedLabelColor = Color(0xFF9EB9D4)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_login_otp_input")
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFFB4AB)
            )
        }

        Button(
            onClick = onVerifyOtp,
            enabled = !isSubmitting && otpInput.length >= 4,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldSync,
                contentColor = VaultObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("telegram_login_verify_otp_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = VaultObsidian)
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = "Verify & Connect Drive",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = onChangePhone,
                enabled = !isSubmitting,
                modifier = Modifier.testTag("telegram_change_phone_button")
            ) {
                Text("Change Number", color = Color(0xFFB5CCE2))
            }
            TextButton(
                onClick = onResendOtp,
                enabled = !isSubmitting && resendCooldownSeconds == 0,
                modifier = Modifier.testTag("telegram_resend_otp_button")
            ) {
                Text(
                    text = if (resendCooldownSeconds > 0) "Resend in ${resendCooldownSeconds}s" else "Resend Code",
                    color = if (resendCooldownSeconds > 0) Color(0xFF7D99B5) else ElectricCyan
                )
            }
        }
    }
}

@Composable
private fun PasswordStepContent(
    state: TdAuthState.WaitPassword,
    passwordInput: String,
    onPasswordChange: (String) -> Unit,
    isSubmitting: Boolean,
    onSubmitPassword: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = AmberAudio.copy(alpha = 0.16f), shape = CircleShape) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = AmberAudio,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Two-Step Verification (2FA)",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = if (state.passwordHint.isNotBlank())
                        "Hint: ${state.passwordHint}"
                    else
                        "Enter your Telegram cloud password",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB5CCE2)
                )
            }
        }

        OutlinedTextField(
            value = passwordInput,
            onValueChange = onPasswordChange,
            label = { Text("Telegram 2FA Password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmberAudio,
                unfocusedBorderColor = Color(0xFF3E5A78),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = AmberAudio,
                unfocusedLabelColor = Color(0xFF9EB9D4)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_login_password_input")
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFFB4AB)
            )
        }

        Button(
            onClick = onSubmitPassword,
            enabled = !isSubmitting && passwordInput.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = VaultObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("telegram_login_verify_password_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = VaultObsidian)
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text("Unlock Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MissingCredentialsCard(
    apiIdInput: String,
    apiHashInput: String,
    errorMessage: String?,
    onApiIdChange: (String) -> Unit,
    onApiHashChange: (String) -> Unit,
    onSaveCredentials: () -> Unit,
    onRetry: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = AmberAudio.copy(alpha = 0.16f), shape = CircleShape) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = AmberAudio,
                    modifier = Modifier.padding(10.dp).size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Configure Telegram API",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Enter your custom API credentials or configure secrets",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD5E6F5)
                )
            }
        }

        Text(
            text = "To connect to MTProto Telegram servers, enter your Telegram API ID and API Hash obtained from https://my.telegram.org (under API development tools).",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFB5CCE2)
        )

        OutlinedTextField(
            value = apiIdInput,
            onValueChange = onApiIdChange,
            label = { Text("Telegram API ID") },
            placeholder = { Text("e.g. 12345678") },
            leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricCyan) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = Color(0xFF3E5A78),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = ElectricCyan,
                unfocusedLabelColor = Color(0xFF9EB9D4)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_api_id_input")
        )

        OutlinedTextField(
            value = apiHashInput,
            onValueChange = onApiHashChange,
            label = { Text("Telegram API Hash") },
            placeholder = { Text("e.g. 0123456789abcdef0123456789abcdef") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricCyan) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = Color(0xFF3E5A78),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedLabelColor = ElectricCyan,
                unfocusedLabelColor = Color(0xFF9EB9D4)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_api_hash_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFFB4AB)
            )
        }

        Button(
            onClick = onSaveCredentials,
            enabled = apiIdInput.isNotBlank() && apiHashInput.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = VaultObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_custom_api_credentials_button")
        ) {
            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Save & Connect to Telegram",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = onRetry,
            border = BorderStroke(1.dp, Color(0xFF3E5A78)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("retry_credentials_check_button")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFB5CCE2), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Check Build Environment Secrets", color = Color(0xFFB5CCE2))
        }
    }
}

@Composable
fun TelegramApiSetupDialog(
    apiIdInput: String,
    apiHashInput: String,
    errorMessage: String?,
    onApiIdChange: (String) -> Unit,
    onApiHashChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VaultDeepSlate,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = ElectricCyan.copy(alpha = 0.16f), shape = CircleShape) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.padding(8.dp).size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Telegram API Configuration",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Obtain your API ID and API Hash from https://my.telegram.org -> API development tools. Credentials are encrypted and saved locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB5CCE2)
                )

                OutlinedTextField(
                    value = apiIdInput,
                    onValueChange = onApiIdChange,
                    label = { Text("API ID (numeric)") },
                    placeholder = { Text("12345678") },
                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricCyan) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = Color(0xFF3E5A78),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = ElectricCyan,
                        unfocusedLabelColor = Color(0xFF9EB9D4)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_custom_api_id_input")
                )

                OutlinedTextField(
                    value = apiHashInput,
                    onValueChange = onApiHashChange,
                    label = { Text("API Hash (32-character hex)") },
                    placeholder = { Text("abcdef0123456789abcdef0123456789") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricCyan) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = Color(0xFF3E5A78),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = ElectricCyan,
                        unfocusedLabelColor = Color(0xFF9EB9D4)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_custom_api_hash_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB4AB)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = VaultObsidian
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("dialog_save_api_credentials_button")
            ) {
                Text("Save & Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("dialog_clear_api_credentials_button")
                ) {
                    Text("Clear", color = Color(0xFFFFB4AB))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_cancel_api_credentials_button")
                ) {
                    Text("Cancel", color = Color(0xFFB5CCE2))
                }
            }
        }
    )
}

@Composable
private fun LoginFeaturePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = VaultDeepSlate.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Color(0xFF284361))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFE6F1FC),
                maxLines = 1
            )
        }
    }
}
