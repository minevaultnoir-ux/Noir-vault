package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.repository.DecryptedShareBundle
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.EmergencyGrantModel
import com.example.domain.model.EmergencyScope
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecureShareModel
import com.example.ui.components.SensitiveFieldRow
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharingAndEmergencyScreen(
    personalItems: List<DecryptedVaultItem>,
    vaults: List<PersonalVaultModel>,
    ownedShares: List<SecureShareModel>,
    receivedShares: List<SecureShareModel>,
    openedShareBundle: Pair<SecureShareModel, DecryptedShareBundle>?,
    ownedEmergencyGrants: List<EmergencyGrantModel>,
    incomingEmergencyGrants: List<EmergencyGrantModel>,
    openedEmergencyBundle: DecryptedShareBundle?,
    defaultShareViewOnly: Boolean,
    defaultShareAllowCopy: Boolean,
    defaultShareExpiryHours: Int,
    initialPreselectedItemId: String? = null,
    onCreateShare: (
        recipientEmail: String?,
        title: String,
        items: List<DecryptedVaultItem>,
        includeAttachments: Boolean,
        viewOnly: Boolean,
        allowCopy: Boolean,
        allowDownload: Boolean,
        expiryHours: Int,
        oneTime: Boolean,
        passcode: String?
    ) -> Unit,
    onOpenShare: (shareId: String, passcode: String?) -> Unit,
    onCloseOpenedShare: () -> Unit,
    onRevokeShare: (String) -> Unit,
    onCreateEmergencyGrant: (
        contactEmail: String,
        scope: EmergencyScope,
        vaultId: String,
        selectedItems: List<DecryptedVaultItem>,
        waitingHours: Int
    ) -> Unit,
    onRequestEmergency: (EmergencyGrantModel) -> Unit,
    onRespondEmergency: (String, String) -> Unit,
    onDecryptEmergency: (EmergencyGrantModel) -> Unit,
    onCloseEmergencyBundle: () -> Unit,
    onCopySensitive: (String, String) -> Unit,
    onBack: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var showCreateShare by remember(initialPreselectedItemId) { mutableStateOf(initialPreselectedItemId != null) }
    var showOpenShareDialog by remember { mutableStateOf(false) }
    var showCreateEmergency by remember { mutableStateOf(false) }
    var targetOpenShareId by remember { mutableStateOf("") }
    var targetOpenNeedsPass by remember { mutableStateOf(true) }

    val activeItems = remember(personalItems) { personalItems.filter { !it.trashed } }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text("Secure Sharing & Emergency") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Secure Sharing") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Emergency Access") })
            }

            if (tabIndex == 0) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showCreateShare = true },
                                modifier = Modifier.weight(1f).testTag("create_secure_share_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Share Items")
                            }
                            OutlinedButton(
                                onClick = {
                                    targetOpenShareId = ""
                                    targetOpenNeedsPass = true
                                    showOpenShareDialog = true
                                },
                                modifier = Modifier.weight(1f).testTag("open_share_code_btn")
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Open Code")
                            }
                        }
                    }

                    item { Text("Shared by You (${ownedShares.size})", style = MaterialTheme.typography.titleMedium) }
                    if (ownedShares.isEmpty()) {
                        item { Text("No active outgoing shares.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(ownedShares, key = { it.id }) { share ->
                            ShareCard(
                                share = share,
                                isOwner = true,
                                onOpen = {
                                    targetOpenShareId = share.id
                                    targetOpenNeedsPass = share.passwordProtected
                                    if (!share.passwordProtected) onOpenShare(share.id, null)
                                    else showOpenShareDialog = true
                                },
                                onCopyCode = { onCopySensitive("Share Code", share.id) },
                                onRevoke = { onRevokeShare(share.id) }
                            )
                        }
                    }

                    item { Text("Shared with You (${receivedShares.size})", style = MaterialTheme.typography.titleMedium) }
                    if (receivedShares.isEmpty()) {
                        item { Text("No incoming shares yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(receivedShares, key = { it.id }) { share ->
                            ShareCard(
                                share = share,
                                isOwner = false,
                                onOpen = {
                                    targetOpenShareId = share.id
                                    targetOpenNeedsPass = share.passwordProtected
                                    if (!share.passwordProtected) onOpenShare(share.id, null)
                                    else showOpenShareDialog = true
                                },
                                onCopyCode = { onCopySensitive("Share Code", share.id) },
                                onRevoke = {}
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Button(
                            onClick = { showCreateEmergency = true },
                            modifier = Modifier.fillMaxWidth().testTag("designate_emergency_btn")
                        ) {
                            Icon(Icons.Filled.HealthAndSafety, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Designate Trusted Emergency Contact")
                        }
                    }

                    item { Text("Trusted Contacts You Designated (${ownedEmergencyGrants.size})", style = MaterialTheme.typography.titleMedium) }
                    items(ownedEmergencyGrants, key = { it.id }) { grant ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(grant.contactEmail, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Scope: ${grant.scope.label} • Wait: ${grant.waitingPeriodHours}h • Status: ${grant.status}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (grant.status == "REQUESTED") SentinelAmber else MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (grant.status == "REQUESTED") {
                                        Button(onClick = { onRespondEmergency(grant.id, "APPROVED") }) { Text("Approve") }
                                        OutlinedButton(onClick = { onRespondEmergency(grant.id, "REJECTED") }) { Text("Reject") }
                                    }
                                    if (grant.status != "REVOKED") {
                                        OutlinedButton(
                                            onClick = { onRespondEmergency(grant.id, "REVOKED") },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) { Text("Revoke") }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Emergency Access Granted to You (${incomingEmergencyGrants.size})", style = MaterialTheme.typography.titleMedium) }
                    items(incomingEmergencyGrants, key = { it.id }) { grant ->
                        val eligibleNow = grant.status == "APPROVED" ||
                            (grant.status == "REQUESTED" && grant.unlockEligibleAtEpochMs != null && System.currentTimeMillis() >= grant.unlockEligibleAtEpochMs)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("From: ${grant.ownerEmail}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Scope: ${grant.scope.label} • Wait: ${grant.waitingPeriodHours}h • Status: ${grant.status}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (grant.unlockEligibleAtEpochMs != null && grant.status == "REQUESTED") {
                                    Text(
                                        "Unlocks: ${formatTimestamp(grant.unlockEligibleAtEpochMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SentinelAmber
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (grant.status == "ACTIVE") {
                                        Button(onClick = { onRequestEmergency(grant) }) { Text("Request Emergency Access") }
                                    }
                                    if (grant.status == "REQUESTED") {
                                        OutlinedButton(onClick = { onRespondEmergency(grant.id, "CANCELLED") }) { Text("Cancel Request") }
                                    }
                                    if (eligibleNow) {
                                        Button(onClick = { onDecryptEmergency(grant) }) { Text("Open Emergency Bundle") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Share Dialog
    if (showCreateShare) {
        var title by remember { mutableStateOf("Encrypted Share") }
        var recipientEmail by remember { mutableStateOf("") }
        var passcode by remember { mutableStateOf("") }
        var selectedIds by remember(initialPreselectedItemId) {
            mutableStateOf(
                if (initialPreselectedItemId != null) setOf(initialPreselectedItemId)
                else activeItems.firstOrNull()?.let { setOf(it.id) } ?: emptySet()
            )
        }
        var viewOnly by remember { mutableStateOf(defaultShareViewOnly) }
        var allowCopy by remember { mutableStateOf(defaultShareAllowCopy) }
        var allowDownload by remember { mutableStateOf(false) }
        var includeAttachments by remember { mutableStateOf(false) }
        var oneTime by remember { mutableStateOf(false) }
        var expiryHours by remember { mutableIntStateOf(defaultShareExpiryHours) }

        AlertDialog(
            onDismissRequest = { showCreateShare = false },
            title = { Text("Create Encrypted Share") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Share Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = recipientEmail,
                        onValueChange = { recipientEmail = it },
                        label = { Text("Recipient Noir Vault Email (optional if passcode)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        label = { Text("Share Passcode (required if no recipient)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Select Items (${selectedIds.size})", style = MaterialTheme.typography.labelLarge)
                    activeItems.take(15).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.id in selectedIds,
                                onCheckedChange = { c -> selectedIds = if (c) selectedIds + item.id else selectedIds - item.id }
                            )
                            Text(item.primaryTitle, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text("Expiration", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "1h", 24 to "24h", 72 to "3d", 168 to "7d").forEach { (h, lbl) ->
                            FilterChip(selected = expiryHours == h, onClick = { expiryHours = h }, label = { Text(lbl) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("View-Only (No Copy/Download)")
                        Switch(checked = viewOnly, onCheckedChange = { viewOnly = it })
                    }
                    if (!viewOnly) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Allow Copy")
                            Switch(checked = allowCopy, onCheckedChange = { allowCopy = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Allow Attachments Download")
                            Switch(checked = allowDownload, onCheckedChange = { allowDownload = it })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Include Attachments")
                        Switch(checked = includeAttachments, onCheckedChange = { includeAttachments = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("One-Time Access")
                        Switch(checked = oneTime, onCheckedChange = { oneTime = it })
                    }
                }
            },
            confirmButton = {
                val chosen = activeItems.filter { it.id in selectedIds }
                Button(
                    onClick = {
                        onCreateShare(
                            recipientEmail.takeIf { it.isNotBlank() },
                            title.ifBlank { "Secure Share" },
                            chosen,
                            includeAttachments,
                            viewOnly,
                            allowCopy,
                            allowDownload,
                            expiryHours,
                            oneTime,
                            passcode.takeIf { it.isNotBlank() }
                        )
                        showCreateShare = false
                    },
                    enabled = chosen.isNotEmpty() && (recipientEmail.isNotBlank() || passcode.isNotBlank())
                ) { Text("Encrypt & Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateShare = false }) { Text("Cancel") } }
        )
    }

    // Open Share Dialog
    if (showOpenShareDialog) {
        var code by remember(targetOpenShareId) { mutableStateOf(targetOpenShareId) }
        var pass by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showOpenShareDialog = false },
            title = { Text("Decrypt Secure Share") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Share Code (sh_...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (targetOpenNeedsPass) {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Passcode (if password-protected)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onOpenShare(code, pass.takeIf { it.isNotBlank() })
                    showOpenShareDialog = false
                }, enabled = code.isNotBlank()) { Text("Open & Decrypt") }
            },
            dismissButton = { TextButton(onClick = { showOpenShareDialog = false }) { Text("Cancel") } }
        )
    }

    // Create Emergency Grant Dialog
    if (showCreateEmergency) {
        var contactEmail by remember { mutableStateOf("") }
        var scope by remember { mutableStateOf(EmergencyScope.SELECTED_ITEMS) }
        var fullVaultConfirmed by remember { mutableStateOf(false) }
        var selectedVaultId by remember { mutableStateOf(vaults.firstOrNull()?.id ?: "personal_default") }
        var selectedItemIds by remember { mutableStateOf(activeItems.take(1).map { it.id }.toSet()) }
        var waitingHours by remember { mutableIntStateOf(72) }

        AlertDialog(
            onDismissRequest = { showCreateEmergency = false },
            title = { Text("Designate Emergency Contact") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = contactEmail, onValueChange = { contactEmail = it }, label = { Text("Trusted Contact Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Access Scope", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scope = EmergencyScope.SELECTED_ITEMS }) {
                        RadioButton(selected = scope == EmergencyScope.SELECTED_ITEMS, onClick = { scope = EmergencyScope.SELECTED_ITEMS })
                        Text("Option A: Selected Items Only (Recommended)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { scope = EmergencyScope.FULL_VAULT }) {
                        RadioButton(selected = scope == EmergencyScope.FULL_VAULT, onClick = { scope = EmergencyScope.FULL_VAULT })
                        Text("Option B: Full Vault Access")
                    }

                    if (scope == EmergencyScope.SELECTED_ITEMS) {
                        activeItems.take(12).forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = item.id in selectedItemIds, onCheckedChange = { c ->
                                    selectedItemIds = if (c) selectedItemIds + item.id else selectedItemIds - item.id
                                })
                                Text(item.primaryTitle, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = fullVaultConfirmed, onCheckedChange = { fullVaultConfirmed = it })
                            Text("I explicitly authorize Full Vault cryptographic delegation after the waiting period.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    Text("Waiting Period", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24 to "24h", 72 to "3d", 168 to "7d", 720 to "30d").forEach { (h, lbl) ->
                            FilterChip(selected = waitingHours == h, onClick = { waitingHours = h }, label = { Text(lbl) })
                        }
                    }
                }
            },
            confirmButton = {
                val valid = contactEmail.contains("@") &&
                    (scope == EmergencyScope.SELECTED_ITEMS && selectedItemIds.isNotEmpty() ||
                        scope == EmergencyScope.FULL_VAULT && fullVaultConfirmed)
                Button(
                    onClick = {
                        onCreateEmergencyGrant(
                            contactEmail.trim(),
                            scope,
                            selectedVaultId,
                            activeItems.filter { it.id in selectedItemIds },
                            waitingHours
                        )
                        showCreateEmergency = false
                    },
                    enabled = valid
                ) { Text("Save Grant") }
            },
            dismissButton = { TextButton(onClick = { showCreateEmergency = false }) { Text("Cancel") } }
        )
    }

    openedShareBundle?.let { (share, bundle) ->
        DecryptedBundleViewerDialog(
            bundle = bundle,
            allowCopy = !share.viewOnly && share.allowCopy,
            footer = if (share.viewOnly) "View-Only Mode enabled — copy & download disabled." else "Decrypted via E2EE Secure Share.",
            onCopySensitive = onCopySensitive,
            onDismiss = onCloseOpenedShare
        )
    }

    openedEmergencyBundle?.let { bundle ->
        DecryptedBundleViewerDialog(
            bundle = bundle,
            allowCopy = true,
            footer = "Unlocked Emergency Access Bundle.",
            onCopySensitive = onCopySensitive,
            onDismiss = onCloseEmergencyBundle
        )
    }
}

@Composable
private fun ShareCard(
    share: SecureShareModel,
    isOwner: Boolean,
    onOpen: () -> Unit,
    onCopyCode: () -> Unit,
    onRevoke: () -> Unit
) {
    val statusColor = when {
        share.revoked -> SentinelCrimson
        System.currentTimeMillis() > share.expiresAtEpochMs -> SentinelAmber
        else -> SentinelEmerald
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(share.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (share.revoked) "Revoked" else "${share.accessCount}/${share.maxAccessCount} views", style = MaterialTheme.typography.labelMedium, color = statusColor)
            }
            Text(
                "Code: ${share.id} • ${share.itemCount} item(s) • Expires ${formatTimestamp(share.expiresAtEpochMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpen) { Text("View") }
                IconButton(onClick = onCopyCode) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Share Code") }
                if (isOwner && !share.revoked) {
                    TextButton(onClick = onRevoke, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Revoke")
                    }
                }
            }
        }
    }
}

@Composable
private fun DecryptedBundleViewerDialog(
    bundle: DecryptedShareBundle,
    allowCopy: Boolean,
    footer: String,
    onCopySensitive: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bundle.title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(footer, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                bundle.entries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SensitiveFieldRow("Username", entry.payload.username, isSecret = false, allowCopy = allowCopy, onCopy = onCopySensitive)
                            SensitiveFieldRow("Email", entry.payload.email, isSecret = false, allowCopy = allowCopy, onCopy = onCopySensitive)
                            SensitiveFieldRow("Password", entry.payload.password, isSecret = true, allowCopy = allowCopy, onCopy = onCopySensitive)
                            SensitiveFieldRow("Wi-Fi Password", entry.payload.wifiPassword, isSecret = true, allowCopy = allowCopy, onCopy = onCopySensitive)
                            SensitiveFieldRow("Note", entry.payload.noteContent.ifBlank { entry.payload.notes }, isSecret = false, allowCopy = allowCopy, onCopy = onCopySensitive)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
