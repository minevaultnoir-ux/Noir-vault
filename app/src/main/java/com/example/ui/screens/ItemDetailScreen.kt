package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomFieldType
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.VaultAttachment
import com.example.domain.model.VaultCategory
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.ReauthVerificationDialog
import com.example.ui.components.SensitiveFieldRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    item: DecryptedVaultItem?,
    vaults: List<PersonalVaultModel>,
    biometricAllowed: Boolean,
    requireReauthForSensitive: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onMarkAccessed: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onEdit: (DecryptedVaultItem) -> Unit,
    onDuplicate: (DecryptedVaultItem) -> Unit,
    onMoveVault: (DecryptedVaultItem, String) -> Unit,
    onShareItem: (DecryptedVaultItem) -> Unit,
    onMoveToTrash: (DecryptedVaultItem) -> Unit,
    onCopySensitive: (String, String) -> Unit,
    onBack: () -> Unit
) {
    if (item == null) {
        Scaffold(
            contentWindowInsets = WindowInsets(0.dp),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets(0.dp),
                    title = { Text("Item Not Found") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("This item is unavailable or locked.")
            }
        }
        return
    }

    LaunchedEffect(item.id) {
        onMarkAccessed(item.id)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text(item.category.displayName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (item.sharedVaultId == null) {
                        IconButton(onClick = { onToggleFavorite(item.id) }) {
                            Icon(
                                if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = "Favorite",
                                tint = if (item.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (item.canEdit) {
                        IconButton(onClick = { onEdit(item) }, modifier = Modifier.testTag("detail_edit_button")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Item")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ItemDetailContent(
                item = item,
                vaults = vaults,
                biometricAllowed = biometricAllowed,
                requireReauthForSensitive = requireReauthForSensitive,
                verifyMasterPassword = verifyMasterPassword,
                onEdit = onEdit,
                onDuplicate = onDuplicate,
                onMoveVault = onMoveVault,
                onShareItem = onShareItem,
                onMoveToTrash = onMoveToTrash,
                onCopySensitive = onCopySensitive
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailContent(
    item: DecryptedVaultItem,
    vaults: List<PersonalVaultModel>,
    biometricAllowed: Boolean,
    requireReauthForSensitive: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onEdit: (DecryptedVaultItem) -> Unit,
    onDuplicate: (DecryptedVaultItem) -> Unit,
    onMoveVault: (DecryptedVaultItem, String) -> Unit,
    onShareItem: (DecryptedVaultItem) -> Unit,
    onMoveToTrash: (DecryptedVaultItem) -> Unit,
    onCopySensitive: (String, String) -> Unit
) {
    // 5-Step Delete Protection State (Step 1: Delete tap, Step 2: Warning, Step 3: Exact Title match, Step 4: Strong Reauth, Step 5: Move to Trash)
    var deleteStep by remember(item.id) { mutableIntStateOf(0) }
    var typedTitleConfirmation by remember(item.id) { mutableStateOf("") }
    var showMoveDialog by remember { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<VaultAttachment?>(null) }
    var sensitiveUnlocked by remember(item.id) { mutableStateOf(!requireReauthForSensitive) }
    var promptSensitiveReauth by remember { mutableStateOf(false) }

    val p = item.payload

    fun guardedCopy(label: String, value: String) {
        if (!item.canCopy) return
        if (!sensitiveUnlocked) {
            promptSensitiveReauth = true
        } else {
            onCopySensitive(label, value)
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
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // Hero Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CategoryAvatar(item.category, sizeDp = 54)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.primaryTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(item.category.displayName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        val vaultName = vaults.firstOrNull { it.id == item.vaultId }?.name
                        if (vaultName != null) {
                            Text("Vault: $vaultName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (!sensitiveUnlocked) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { promptSensitiveReauth = true }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reauthenticate before copying high-sensitivity secrets", style = MaterialTheme.typography.labelLarge)
                        Text("Verify", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Action Buttons Row
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.canEdit) {
                    OutlinedButton(onClick = { onEdit(item) }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
                if (item.sharedVaultId == null) {
                    OutlinedButton(onClick = { onDuplicate(item) }) {
                        Icon(Icons.Filled.FileCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Duplicate")
                    }
                    if (vaults.size > 1) {
                        OutlinedButton(onClick = { showMoveDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Move Vault")
                        }
                    }
                }
                if (item.canShare) {
                    OutlinedButton(onClick = { onShareItem(item) }) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
                if (item.canDelete) {
                    OutlinedButton(
                        onClick = { deleteStep = 2 },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }
        }

        // Category-specific & Populated Fields
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SensitiveFieldRow("Platform", p.platformName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Service / Website", p.serviceName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Login URL", p.loginUrl, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Profile URL", p.profileUrl, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Email Provider", p.emailProvider, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Account Title", p.accountTitle, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Username", p.username, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Email", p.email, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Phone Number", p.phoneNumber, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Password", p.password, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("2FA / Authenticator Info", p.twoFactorInfo, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Recovery Email", p.recoveryEmail, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Recovery Phone", p.recoveryPhone, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Account Recovery Info", p.accountRecoveryInfo, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("IMAP Info", p.imapInfo, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("SMTP Info", p.smtpInfo, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Security Info", p.securityInfo, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)

                // Bank & Cards
                SensitiveFieldRow("Bank Name", p.bankName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Account Holder", p.accountHolderName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Account Type", p.accountType, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Account Number", p.accountNumber, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Branch Name", p.branchName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Routing Number", p.routingNumber, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Card Type", p.cardType, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Cardholder Name", p.cardholderName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Card Number", p.cardNumber, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Expiration Date", p.expirationDate, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("CVV", p.cvv, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("PIN", p.pin, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Billing Address", p.billingAddress, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Customer Support", p.customerSupportInfo, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)

                // Personal Documents
                SensitiveFieldRow("Document Type", p.documentType, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Full Name", p.fullName, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Document Number", p.documentNumber, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Issuing Authority", p.issuingAuthority, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Issue Date", p.issueDate, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Expiry Date", p.expiryDate, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                SensitiveFieldRow("Country", p.country, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)

                // Wi-Fi
                if (item.category == VaultCategory.WIFI) {
                    SensitiveFieldRow("Wi-Fi SSID", p.wifiSsid, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Wi-Fi Password", p.wifiPassword, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Security Type", p.wifiSecurityType, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Router Username", p.routerUsername, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Router Password", p.routerPassword, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Router IP Address", p.routerIpAddress, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("MAC Address", p.macAddress, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    SensitiveFieldRow("Network Location", p.networkLocation, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                }

                // Private Note Body
                if (p.noteContent.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Private Note Content", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.canCopy) {
                                    IconButton(onClick = { guardedCopy("Note", p.noteContent) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy note")
                                    }
                                }
                            }
                            RichMarkdownNoteView(p.noteContent)
                        }
                    }
                }

                // Security Questions
                p.securityQuestions.forEachIndexed { i, qa ->
                    if (qa.question.isNotBlank() || qa.answer.isNotBlank()) {
                        SensitiveFieldRow("Security Question #${i + 1}: ${qa.question}", qa.answer, isSecret = true, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                    }
                }

                // Custom Fields
                p.customFields.forEach { cf ->
                    SensitiveFieldRow(
                        label = cf.name.ifBlank { "Custom Field" },
                        value = cf.value,
                        isSecret = cf.type == CustomFieldType.PASSWORD,
                        allowCopy = item.canCopy,
                        onCopy = ::guardedCopy
                    )
                }

                // Notes
                if (p.notes.isNotBlank()) {
                    SensitiveFieldRow("Notes", p.notes, isSecret = false, allowCopy = item.canCopy, onCopy = ::guardedCopy)
                }
            }
        }

        // Tags
        if (p.tags.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.tags.forEach { t ->
                        AssistChip(onClick = {}, label = { Text("#$t") })
                    }
                }
            }
        }

        // Attachments
        if (p.attachments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Encrypted Attachments", style = MaterialTheme.typography.titleMedium)
                    p.attachments.forEach { att ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable(enabled = item.canDownload) { previewAttachment = att }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.fileName, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${att.role.name} • ${(att.sizeBytes / 1024).coerceAtLeast(1)} KB • ${if (item.canDownload) "Tap to preview" else "Download restricted"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Timestamps Metadata
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Created: ${formatTimestamp(item.createdAtEpochMs)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Modified: ${formatTimestamp(item.updatedAtEpochMs)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Last Accessed: ${formatTimestamp(item.lastAccessedEpochMs)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Sync Version: v${item.version}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { Spacer(Modifier.height(48.dp)) }
        }
    }

    // 5-Step Delete Protection Dialog Chain
    when (deleteStep) {
        2 -> AlertDialog(
            onDismissRequest = { deleteStep = 0 },
            title = { Text("Delete '${item.primaryTitle}'?") },
            text = {
                Text("Step 1 of 3: Deleting will move '${item.primaryTitle}' to Trash. It will be auto-purged after your configured Trash retention window unless restored.")
            },
            confirmButton = {
                Button(
                    onClick = { typedTitleConfirmation = ""; deleteStep = 3 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("delete_step2_continue")
                ) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { deleteStep = 0 }) { Text("Cancel") } }
        )

        3 -> AlertDialog(
            onDismissRequest = { deleteStep = 0 },
            title = { Text("Confirm Exact Item Name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Step 2 of 3: Type the exact item title below to verify intentional deletion:")
                    Text("\"${item.primaryTitle}\"", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = typedTitleConfirmation,
                        onValueChange = { typedTitleConfirmation = it },
                        label = { Text("Type exact item title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("delete_step3_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { deleteStep = 4 },
                    enabled = typedTitleConfirmation.trim() == item.primaryTitle.trim(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("delete_step3_confirm")
                ) { Text("Confirm Match") }
            },
            dismissButton = { TextButton(onClick = { deleteStep = 0 }) { Text("Cancel") } }
        )

        4 -> ReauthVerificationDialog(
            title = "Authorize Item Deletion",
            description = "Step 3 of 3: Authenticate with Master Password or Biometrics to move '${item.primaryTitle}' to Trash.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = {
                deleteStep = 0
                onMoveToTrash(item)
            },
            onDismiss = { deleteStep = 0 }
        )
    }

    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move Item to Another Vault") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    vaults.filter { it.id != item.vaultId && !it.locked }.forEach { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onMoveVault(item, target.id)
                                showMoveDialog = false
                            }
                        ) {
                            Text(target.name, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") } }
        )
    }

    previewAttachment?.let { att ->
        val bitmap = remember(att.id) {
            if (att.mimeType.startsWith("image/")) {
                runCatching {
                    val bytes = Base64.decode(att.base64Data, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            } else null
        }
        AlertDialog(
            onDismissRequest = { previewAttachment = null },
            title = { Text(att.fileName) },
            text = {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = att.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("Encrypted ${att.mimeType} file (${(att.sizeBytes / 1024).coerceAtLeast(1)} KB) decrypted in memory.")
                }
            },
            confirmButton = { TextButton(onClick = { previewAttachment = null }) { Text("Close") } }
        )
    }

    if (promptSensitiveReauth) {
        ReauthVerificationDialog(
            title = "Unlock Sensitive Actions",
            description = "Verify your identity before copying sensitive credentials.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = { sensitiveUnlocked = true; promptSensitiveReauth = false },
            onDismiss = { promptSensitiveReauth = false }
        )
    }
}
