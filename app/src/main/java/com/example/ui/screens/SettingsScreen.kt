package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AutoLockOption
import com.example.data.local.ClipboardClearOption
import com.example.data.local.UserPreferencesState
import com.example.data.local.UserVaultConfigEntity
import com.example.domain.model.DeviceSessionModel
import com.example.security.BiometricKeystoreHelper
import com.example.ui.components.ReauthVerificationDialog
import com.example.ui.theme.AccentColorPreference
import com.example.ui.theme.FontScalePreference
import com.example.ui.theme.ThemeModePreference

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String,
    userDisplayName: String,
    prefs: UserPreferencesState,
    vaultConfig: UserVaultConfigEntity?,
    deviceSessions: List<DeviceSessionModel>,
    conflictCount: Int,
    verifyMasterPassword: suspend (String) -> Boolean,
    onChangeMasterPassword: (oldPass: String, newPass: String, (Boolean) -> Unit) -> Unit,
    onRegenerateRecoveryKey: () -> Unit,
    onUpdateRecoveryPrefs: (email: String, phone: String) -> Unit,
    onSetAutoLockSeconds: (Int) -> Unit,
    onSetClipboardSeconds: (Int) -> Unit,
    onSetBiometricEnabled: (Boolean) -> Unit,
    onSetAutoSync: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onSetTrashRetentionDays: (Int) -> Unit,
    onSetThemeMode: (ThemeModePreference) -> Unit,
    onSetAccentColor: (AccentColorPreference) -> Unit,
    onSetFontScale: (FontScalePreference) -> Unit,
    onSetNotifPref: (
        security: Boolean?, recovery: Boolean?, emergency: Boolean?,
        invites: Boolean?, sharedActivity: Boolean?, sync: Boolean?
    ) -> Unit,
    onSetDefaultSharePrefs: (viewOnly: Boolean, allowCopy: Boolean, expiryHours: Int) -> Unit,
    onSetScreenshotProtection: (Boolean) -> Unit,
    onSetHideSensitiveInPreviews: (Boolean) -> Unit,
    onSetRequireReauthForSensitive: (Boolean) -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSharingEmergency: () -> Unit,
    onLockVault: () -> Unit,
    onSignOut: () -> Unit,
    onWipeAccountAndDelete: () -> Unit
) {
    val context = LocalContext.current
    val bioAvailable = remember { BiometricKeystoreHelper.canUseBiometrics(context) }

    var showChangeMasterDialog by remember { mutableStateOf(false) }
    var showRecoveryPrefsDialog by remember { mutableStateOf(false) }
    var showDevicesDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountStep1 by remember { mutableStateOf(false) }
    var showDeleteAccountStep2 by remember { mutableStateOf(false) }
    var showNeverAutoLockWarn by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        // 1. Account Profile Card
        item {
            SettingsCard(title = "10. Account", icon = Icons.Filled.VerifiedUser) {
                Text(userDisplayName.ifBlank { "Noir Vault Owner" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onLockVault, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.weight(1f).testTag("settings_sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // 2. Security Section
        item {
            SettingsCard(title = "1. Security & Keys", icon = Icons.Filled.Security) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showChangeMasterDialog = true }, modifier = Modifier.weight(1f).testTag("change_master_pw_btn")) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Change Master")
                    }
                    OutlinedButton(onClick = onRegenerateRecoveryKey, modifier = Modifier.weight(1f)) {
                        Text("New Recovery Key")
                    }
                }
                OutlinedButton(onClick = { showRecoveryPrefsDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Recovery Email / Phone (${vaultConfig?.recoveryEmail ?: "Not set"})")
                }

                if (bioAvailable) {
                    SettingsSwitchRow(
                        label = "Biometric Unlock",
                        subtitle = "Keystore-backed fingerprint / face authentication",
                        checked = prefs.biometricEnabled,
                        onCheckedChange = onSetBiometricEnabled
                    )
                }

                Text("Auto-Lock Timeout", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AutoLockOption.entries.forEach { opt ->
                        FilterChip(
                            selected = prefs.autoLockSeconds == opt.seconds,
                            onClick = {
                                if (opt == AutoLockOption.NEVER) showNeverAutoLockWarn = true
                                else onSetAutoLockSeconds(opt.seconds)
                            },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Text("Clipboard Auto-Clear", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClipboardClearOption.entries.forEach { opt ->
                        FilterChip(
                            selected = prefs.clipboardClearSeconds == opt.seconds,
                            onClick = { onSetClipboardSeconds(opt.seconds) },
                            label = { Text(opt.label) }
                        )
                    }
                }

                OutlinedButton(onClick = onOpenSecurityCenter, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Security Audit, Duplicates & Breach Scanner")
                }
            }
        }

        // 3. Vaults & Trash
        item {
            SettingsCard(title = "2. Vaults & Trash", icon = Icons.Filled.Lock) {
                Text("Trash Auto-Purge Retention: ${prefs.trashRetentionDays} days", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 14, 30, 60, 90).forEach { days ->
                        FilterChip(
                            selected = prefs.trashRetentionDays == days,
                            onClick = { onSetTrashRetentionDays(days) },
                            label = { Text("${days}d") }
                        )
                    }
                }
                OutlinedButton(onClick = onOpenTrash, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Trash Bin & Deletion History")
                }
            }
        }

        // 4. Sync & Devices
        item {
            SettingsCard(title = "3. Cloud Sync & Devices", icon = Icons.Filled.Sync) {
                SettingsSwitchRow(
                    label = "Auto-Sync (E2EE)",
                    subtitle = "Automatically push encrypted changes in background",
                    checked = prefs.autoSyncEnabled,
                    onCheckedChange = onSetAutoSync
                )
                Text(
                    "Last Sync: ${formatTimestamp(prefs.lastSyncEpochMs)} • Conflicts: $conflictCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSyncNow, modifier = Modifier.weight(1f)) { Text("Sync Now") }
                    OutlinedButton(onClick = { showDevicesDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Devices (${deviceSessions.size})")
                    }
                }
            }
        }

        // 5 & 6. Emergency & Sharing Defaults
        item {
            SettingsCard(title = "4 & 5. Sharing & Emergency Access", icon = Icons.Filled.Share) {
                SettingsSwitchRow(
                    label = "Default Share: View-Only",
                    subtitle = "Disable copy/download on newly created shares",
                    checked = prefs.defaultShareViewOnly,
                    onCheckedChange = { onSetDefaultSharePrefs(it, prefs.defaultShareAllowCopy, prefs.defaultShareExpiryHours) }
                )
                SettingsSwitchRow(
                    label = "Default Share: Allow Copy",
                    subtitle = "Permit recipients to copy shared fields",
                    checked = prefs.defaultShareAllowCopy,
                    onCheckedChange = { onSetDefaultSharePrefs(prefs.defaultShareViewOnly, it, prefs.defaultShareExpiryHours) }
                )
                OutlinedButton(onClick = onOpenSharingEmergency, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manage Shares & Emergency Contacts")
                }
            }
        }

        // 7. Appearance
        item {
            SettingsCard(title = "6. Appearance", icon = Icons.Filled.Palette) {
                Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeModePreference.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentColorPreference.entries.forEach { acc ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(acc.darkPrimary)
                                .border(if (prefs.accentColor == acc) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { onSetAccentColor(acc) }
                        )
                    }
                }

                Text("Typography Scale", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontScalePreference.entries.forEach { scale ->
                        FilterChip(
                            selected = prefs.fontScale == scale,
                            onClick = { onSetFontScale(scale) },
                            label = { Text(scale.label) }
                        )
                    }
                }
            }
        }

        // 8. Notifications
        item {
            SettingsCard(title = "7. Notifications", icon = Icons.Filled.Notifications) {
                SettingsSwitchRow("Security Alerts", "Weak/breached warnings & lockouts", prefs.notifSecurityAlerts) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(it, null, null, null, null, null)
                }
                SettingsSwitchRow("Recovery Updates", "Key rotation & recovery alerts", prefs.notifRecovery) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(null, it, null, null, null, null)
                }
                SettingsSwitchRow("Emergency Access", "Incoming & waiting-period requests", prefs.notifEmergencyAccess) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(null, null, it, null, null, null)
                }
                SettingsSwitchRow("Shared Vault Invites", "New collaboration invitations", prefs.notifSharedInvites) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(null, null, null, it, null, null)
                }
                SettingsSwitchRow("Shared Activity", "Edits & access revocations", prefs.notifSharedActivity) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(null, null, null, null, it, null)
                }
                SettingsSwitchRow("Cloud Sync Alerts", "Confirmations & sync failures", prefs.notifSync) {
                    if (it) ensureNotifPermission()
                    onSetNotifPref(null, null, null, null, null, it)
                }
            }
        }

        // 9. Privacy & Danger Zone
        item {
            SettingsCard(title = "8 & 9. Privacy & Danger Zone", icon = Icons.Filled.PrivacyTip) {
                SettingsSwitchRow(
                    label = "Screenshot Protection (FLAG_SECURE)",
                    subtitle = "Blocks screenshots & screen recording on vault screens",
                    checked = prefs.screenshotProtection,
                    onCheckedChange = onSetScreenshotProtection
                )
                SettingsSwitchRow(
                    label = "Hide Sensitive Content in App Switcher",
                    subtitle = "Masks recent app thumbnail preview",
                    checked = prefs.hideSensitiveInPreviews,
                    onCheckedChange = onSetHideSensitiveInPreviews
                )
                SettingsSwitchRow(
                    label = "Require Reauthentication for Sensitive Actions",
                    subtitle = "Verify Master Password/Biometrics before copying secrets",
                    checked = prefs.requireReauthForSensitive,
                    onCheckedChange = onSetRequireReauthForSensitive
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("About NOIR VAULT & Security Model")
                }
                Button(
                    onClick = { showDeleteAccountStep1 = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("delete_account_btn")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Noir Vault Account & Data")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showNeverAutoLockWarn) {
        AlertDialog(
            onDismissRequest = { showNeverAutoLockWarn = false },
            title = { Text("Disable Auto-Lock?") },
            text = { Text("Keeping Auto-Lock set to Never reduces physical device protection if your phone is left unlocked. Enable anyway?") },
            confirmButton = {
                Button(onClick = { onSetAutoLockSeconds(-1); showNeverAutoLockWarn = false }) { Text("Set Never") }
            },
            dismissButton = { TextButton(onClick = { showNeverAutoLockWarn = false }) { Text("Cancel") } }
        )
    }

    if (showChangeMasterDialog) {
        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangeMasterDialog = false },
            title = { Text("Change Master Password") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = oldPass, onValueChange = { oldPass = it; err = null }, label = { Text("Current Master Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPass, onValueChange = { newPass = it; err = null }, label = { Text("New Master Password (min 10)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = confirmPass, onValueChange = { confirmPass = it; err = null }, label = { Text("Confirm New Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        newPass.length < 10 -> err = "New Master Password must be at least 10 characters."
                        newPass != confirmPass -> err = "Passwords do not match."
                        else -> onChangeMasterPassword(oldPass, newPass) { ok -> if (ok) showChangeMasterDialog = false }
                    }
                }) { Text("Rotate Key") }
            },
            dismissButton = { TextButton(onClick = { showChangeMasterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRecoveryPrefsDialog) {
        var email by remember { mutableStateOf(vaultConfig?.recoveryEmail ?: "") }
        var phone by remember { mutableStateOf(vaultConfig?.recoveryPhone ?: "") }
        AlertDialog(
            onDismissRequest = { showRecoveryPrefsDialog = false },
            title = { Text("Recovery Contact Preferences") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Note: Email and phone contacts assist notifications & verification, but never weaken zero-knowledge encryption.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Recovery Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Recovery Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateRecoveryPrefs(email, phone); showRecoveryPrefsDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRecoveryPrefsDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDevicesDialog) {
        AlertDialog(
            onDismissRequest = { showDevicesDialog = false },
            title = { Text("Active Device Sessions") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (deviceSessions.isEmpty()) {
                        Text("No device sessions recorded yet.")
                    } else {
                        deviceSessions.forEach { s ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${s.deviceName} ${if (s.isCurrentDevice) "(This Device)" else ""}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            "${s.osVersion} • ${if (s.active) "Active" else "Signed Out"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!s.isCurrentDevice && s.active) {
                                        TextButton(onClick = { onRevokeSession(s.id) }) { Text("Sign Out") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDevicesDialog = false }) { Text("Close") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About NOIR VAULT v1.0") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Architecture: Zero-Knowledge Offline-First E2EE Vault", fontWeight = FontWeight.Bold)
                    Text("• Key Derivation: PBKDF2-HMAC-SHA256 (120,000 iterations, random 16-byte salt)")
                    Text("• Vault Encryption: AES-256-GCM authenticated encryption at rest & before cloud transmission")
                    Text("• Collaboration: ECDH P-256 + HKDF-SHA256 key exchange with automatic key rotation on member revocation")
                    Text("• Breach Monitoring: Privacy-preserving SHA-1 k-Anonymity prefix lookup")
                }
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }

    if (showDeleteAccountStep1) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountStep1 = false },
            title = { Text("Delete Account & Wipe All Vaults?") },
            text = { Text("This will permanently destroy all encrypted vaults, items, shared vault memberships, shares, and cloud backups.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteAccountStep1 = false; showDeleteAccountStep2 = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountStep1 = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteAccountStep2) {
        ReauthVerificationDialog(
            title = "Authorize Permanent Account Wipe",
            description = "Confirm Master Password or Biometrics to permanently erase your Noir Vault account.",
            biometricAllowed = prefs.biometricEnabled,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = { showDeleteAccountStep2 = false; onWipeAccountAndDelete() },
            onDismiss = { showDeleteAccountStep2 = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
