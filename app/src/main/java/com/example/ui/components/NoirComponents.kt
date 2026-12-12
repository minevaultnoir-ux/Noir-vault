package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.domain.model.VaultCategory
import com.example.security.BiometricKeystoreHelper
import com.example.security.PasswordGenerator
import com.example.security.PasswordGeneratorConfig
import com.example.security.PasswordStrengthLevel
import com.example.ui.auth.findActivity
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald
import com.example.ui.theme.SentinelSapphire
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

fun categoryIcon(category: VaultCategory): ImageVector = when (category) {
    VaultCategory.SOCIAL_MEDIA -> Icons.Filled.Public
    VaultCategory.BANK_CARDS -> Icons.Filled.AccountBalance
    VaultCategory.PASSWORDS_LOGINS -> Icons.Filled.Key
    VaultCategory.PERSONAL_DOCUMENTS -> Icons.Filled.Description
    VaultCategory.PRIVATE_NOTES -> Icons.Filled.Note
    VaultCategory.EMAIL -> Icons.Filled.Email
    VaultCategory.WIFI -> Icons.Filled.Wifi
    VaultCategory.CUSTOM -> Icons.Filled.Tune
}

fun categoryColor(category: VaultCategory): Color = when (category) {
    VaultCategory.SOCIAL_MEDIA -> Color(0xFF38BDF8)
    VaultCategory.BANK_CARDS -> Color(0xFFD4AF37)
    VaultCategory.PASSWORDS_LOGINS -> SentinelEmerald
    VaultCategory.PERSONAL_DOCUMENTS -> Color(0xFFA78BFA)
    VaultCategory.PRIVATE_NOTES -> Color(0xFFF59E0B)
    VaultCategory.EMAIL -> SentinelSapphire
    VaultCategory.WIFI -> Color(0xFF2DD4BF)
    VaultCategory.CUSTOM -> Color(0xFFF472B6)
}

@Composable
fun CategoryAvatar(category: VaultCategory, modifier: Modifier = Modifier, sizeDp: Int = 44) {
    val color = categoryColor(category)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.displayName,
            tint = color,
            modifier = Modifier.size((sizeDp * 0.52f).dp)
        )
    }
}

@Composable
fun SensitiveFieldRow(
    label: String,
    value: String,
    isSecret: Boolean = true,
    allowCopy: Boolean = true,
    onCopy: (String, String) -> Unit
) {
    if (value.isBlank()) return
    var revealed by remember(value) { mutableStateOf(!isSecret) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (revealed) value else "•".repeat(value.length.coerceIn(8, 18)),
                    style = if (isSecret) MonoCodeStyle else MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (isSecret) {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (revealed) "Hide $label" else "Reveal $label"
                    )
                }
            }
            if (allowCopy) {
                IconButton(onClick = { onCopy(label, value) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordGeneratorBottomSheet(
    onDismiss: () -> Unit,
    onCopy: (String, String) -> Unit,
    onUsePassword: ((String) -> Unit)? = null
) {
    var config by remember { mutableStateOf(PasswordGeneratorConfig()) }
    var generated by remember { mutableStateOf(PasswordGenerator.generate(config)) }
    val analysis = remember(generated) { PasswordGenerator.evaluateStrength(generated) }
    val strengthColor = when (analysis.level) {
        PasswordStrengthLevel.CRITICAL, PasswordStrengthLevel.WEAK -> SentinelCrimson
        PasswordStrengthLevel.FAIR -> SentinelAmber
        PasswordStrengthLevel.STRONG, PasswordStrengthLevel.FORTRESS -> SentinelEmerald
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Cryptographic Password Generator", style = MaterialTheme.typography.titleLarge)

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = generated,
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).testTag("generated_password_text")
                    )
                    IconButton(onClick = { generated = PasswordGenerator.generate(config) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Regenerate password")
                    }
                    IconButton(onClick = { onCopy("Generated Password", generated) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy generated password")
                    }
                }
            }

            LinearProgressIndicator(
                progress = { analysis.level.scoreFraction },
                color = strengthColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${analysis.level.label} • ${analysis.feedback}", style = MaterialTheme.typography.labelMedium, color = strengthColor)
                Text("${analysis.entropyBits} bits", style = MaterialTheme.typography.labelSmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Length: ${config.length}", style = MaterialTheme.typography.labelLarge)
                Text("8 – 64", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = config.length.toFloat(),
                onValueChange = { v ->
                    config = config.copy(length = v.roundToInt())
                    generated = PasswordGenerator.generate(config)
                },
                valueRange = 8f..64f
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                GeneratorCheckRow("Uppercase (A–Z)", config.includeUppercase) {
                    config = config.copy(includeUppercase = it); generated = PasswordGenerator.generate(config)
                }
                GeneratorCheckRow("Lowercase (a–z)", config.includeLowercase) {
                    config = config.copy(includeLowercase = it); generated = PasswordGenerator.generate(config)
                }
                GeneratorCheckRow("Numbers (0–9)", config.includeNumbers) {
                    config = config.copy(includeNumbers = it); generated = PasswordGenerator.generate(config)
                }
                GeneratorCheckRow("Special Symbols (!@#\$%)", config.includeSpecial) {
                    config = config.copy(includeSpecial = it); generated = PasswordGenerator.generate(config)
                }
                GeneratorCheckRow("Exclude Ambiguous (0, O, 1, l, I)", config.excludeAmbiguous) {
                    config = config.copy(excludeAmbiguous = it); generated = PasswordGenerator.generate(config)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { generated = PasswordGenerator.generate(config) },
                    modifier = Modifier.weight(1f).testTag("regenerate_password_btn")
                ) {
                    Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Regenerate")
                }
                if (onUsePassword != null) {
                    Button(
                        onClick = { onUsePassword(generated); onDismiss() },
                        modifier = Modifier.weight(1f).testTag("use_generated_password_btn")
                    ) {
                        Text("Use Password")
                    }
                } else {
                    Button(
                        onClick = { onCopy("Generated Password", generated); onDismiss() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy & Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratorCheckRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ReauthVerificationDialog(
    title: String,
    description: String,
    biometricAllowed: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onVerified: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(description, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Master Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().testTag("reauth_password_input")
                )
                if (biometricAllowed && BiometricKeystoreHelper.canUseBiometrics(context)) {
                    OutlinedButton(
                        onClick = {
                            val act = context.findActivity() as? FragmentActivity
                            if (act != null) {
                                BiometricKeystoreHelper.promptBiometric(
                                    activity = act,
                                    title = title,
                                    subtitle = "Confirm identity to proceed",
                                    negativeButtonText = "Cancel",
                                    onSuccess = onVerified,
                                    onError = { error = it }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Verify with Biometrics")
                    }
                }
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        checking = true
                        val ok = verifyMasterPassword(password)
                        checking = false
                        if (ok) onVerified() else error = "Incorrect Master Password."
                    }
                },
                enabled = !checking && password.isNotEmpty(),
                modifier = Modifier.testTag("reauth_confirm_button")
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
