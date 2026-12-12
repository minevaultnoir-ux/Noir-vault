package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.security.BiometricKeystoreHelper
import com.example.security.PasswordGenerator
import com.example.security.PasswordStrengthLevel
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald

@Composable
fun MasterSetupScreen(
    userEmail: String,
    isBusy: Boolean,
    errorMessage: String?,
    onSetupComplete: (masterPassword: String, recoveryEmail: String?, recoveryPhone: String?, enableBio: Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val bioAvailable = remember { BiometricKeystoreHelper.canUseBiometrics(context) }

    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var recoveryEmail by remember { mutableStateOf(userEmail) }
    var recoveryPhone by remember { mutableStateOf("") }
    var enableBiometric by remember { mutableStateOf(bioAvailable) }
    var localError by remember { mutableStateOf<String?>(null) }

    val analysis = remember(password) { PasswordGenerator.evaluateStrength(password) }
    val strengthColor = when (analysis.level) {
        PasswordStrengthLevel.CRITICAL, PasswordStrengthLevel.WEAK -> SentinelCrimson
        PasswordStrengthLevel.FAIR -> SentinelAmber
        PasswordStrengthLevel.STRONG, PasswordStrengthLevel.FORTRESS -> SentinelEmerald
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        val outerPadding = if (maxHeight < 680.dp) 16.dp else 24.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("Initialize Master Password", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "Your Master Password derives your local AES-256 vault key via PBKDF2-HMAC-SHA256. It is never stored in plaintext or sent to servers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; localError = null },
                label = { Text("Master Password (min 10 chars)") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("master_setup_password")
            )

            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { analysis.level.scoreFraction },
                color = strengthColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Strength: ${analysis.level.label}", style = MaterialTheme.typography.labelMedium, color = strengthColor)
                Text("${analysis.entropyBits} bits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it; localError = null },
                label = { Text("Confirm Master Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().testTag("master_setup_confirm")
            )

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = recoveryEmail,
                onValueChange = { recoveryEmail = it },
                label = { Text("Recovery Email (Optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = recoveryPhone,
                onValueChange = { recoveryPhone = it },
                label = { Text("Recovery Phone (Optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            if (bioAvailable) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Biometric Unlock", style = MaterialTheme.typography.labelLarge)
                            Text("Use fingerprint/biometrics for fast local unlock", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = enableBiometric, onCheckedChange = { enableBiometric = it })
                    }
                }
            }

            val err = localError ?: errorMessage
            if (err != null) {
                Spacer(Modifier.height(12.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    when {
                        password.length < 10 -> localError = "Master Password must be at least 10 characters."
                        password != confirm -> localError = "Master Passwords do not match."
                        else -> onSetupComplete(password, recoveryEmail, recoveryPhone, enableBiometric)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("master_setup_submit")
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text("Create Encrypted Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSignOut) {
                Text("Switch Google Account")
            }
        }
        }
    }
}

@Composable
fun RecoveryKeyDisplayDialog(
    recoveryKey: String,
    onCopy: (String) -> Unit,
    onConfirmedSaved: () -> Unit
) {
    var acknowledged by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Save Your 256-Bit Recovery Key") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Store this Recovery Key offline in a safe place. Email or phone verification alone cannot decrypt your vault without your Master Password or this Recovery Key.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = recoveryKey,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onCopy(recoveryKey) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy recovery key")
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
                    Text("I have securely saved this Recovery Key.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmedSaved,
                enabled = acknowledged,
                modifier = Modifier.testTag("confirm_recovery_key_saved")
            ) {
                Text("Continue to Vault")
            }
        }
    )
}

@Composable
fun MasterUnlockScreen(
    email: String,
    hasBiometric: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onUnlockPassword: (String) -> Unit,
    onUnlockBiometric: () -> Unit,
    onRecoverWithKey: (recoveryKey: String, newMasterPass: String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var bioError by remember { mutableStateOf<String?>(null) }

    fun triggerBiometric() {
        val activity = context.findActivity() as? FragmentActivity
        if (activity == null) {
            bioError = "Biometric prompt requires a FragmentActivity host."
            return
        }
        BiometricKeystoreHelper.promptBiometric(
            activity = activity,
            title = "Unlock Noir Vault",
            subtitle = "Verify identity for $email",
            negativeButtonText = "Use Master Password",
            onSuccess = onUnlockBiometric,
            onError = { msg -> bioError = msg }
        )
    }

    LaunchedEffect(hasBiometric) {
        if (hasBiometric) triggerBiometric()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        val outerPadding = if (maxHeight < 680.dp) 16.dp else 24.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = "Locked Vault", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("NOIR VAULT LOCKED", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Master Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle visibility"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("master_unlock_input")
            )

            val err = bioError ?: errorMessage
            if (err != null) {
                Spacer(Modifier.height(10.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onUnlockPassword(password) },
                enabled = !isBusy && password.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("master_unlock_button")
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text("Unlock Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (hasBiometric) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { triggerBiometric() },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("biometric_unlock_button")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Unlock with Biometrics")
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { showRecoveryDialog = true }) {
                    Text("Recover Vault")
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign Out")
                }
            }
        }
        }
    }

    if (showRecoveryDialog) {
        var recKey by remember { mutableStateOf("") }
        var newMaster by remember { mutableStateOf("") }
        var errText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text("Cryptographic Vault Recovery") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your 256-bit Recovery Key to unwrap your vault encryption key and set a new Master Password. If all recovery credentials are lost, encrypted items cannot be decrypted.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = recKey,
                        onValueChange = { recKey = it; errText = null },
                        label = { Text("Recovery Key (XXXX-XXXX-...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newMaster,
                        onValueChange = { newMaster = it; errText = null },
                        label = { Text("New Master Password (min 10 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errText != null) {
                        Text(errText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newMaster.length < 10) {
                        errText = "New Master Password must be at least 10 characters."
                    } else {
                        showRecoveryDialog = false
                        onRecoverWithKey(recKey, newMaster)
                    }
                }) {
                    Text("Recover & Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryDialog = false }) { Text("Cancel") }
            }
        )
    }
}
