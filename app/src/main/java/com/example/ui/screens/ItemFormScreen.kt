package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.AttachmentRole
import com.example.domain.model.CustomField
import com.example.domain.model.CustomFieldType
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecurityQuestionEntry
import com.example.domain.model.TagModel
import com.example.domain.model.VaultAttachment
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultItemPayload
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.PasswordGeneratorBottomSheet

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemFormScreen(
    existingItem: DecryptedVaultItem?,
    initialCategory: VaultCategory,
    vaults: List<PersonalVaultModel>,
    initialVaultId: String,
    availableTags: List<TagModel>,
    onSave: (itemId: String?, vaultId: String, category: VaultCategory, payload: VaultItemPayload, favorite: Boolean) -> Unit,
    onCopyField: (String, String) -> Unit,
    onCreateTag: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var category by remember(existingItem, initialCategory) {
        mutableStateOf(existingItem?.category ?: initialCategory)
    }
    var selectedVaultId by remember(existingItem, initialVaultId) {
        mutableStateOf(existingItem?.vaultId ?: vaults.firstOrNull { it.id == initialVaultId }?.id ?: vaults.firstOrNull()?.id ?: "personal_default")
    }
    var favorite by remember(existingItem) { mutableStateOf(existingItem?.favorite ?: false) }
    val initialPayload = remember(existingItem) { existingItem?.payload ?: VaultItemPayload() }
    var payload by remember(existingItem) { mutableStateOf(initialPayload) }

    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var passwordGeneratorTarget by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var pendingAttachmentRole by remember { mutableStateOf(AttachmentRole.ADDITIONAL) }
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showVaultDropdown by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var notePreviewMode by remember { mutableStateOf(false) }

    val hasUnsavedChanges = payload != initialPayload || favorite != (existingItem?.favorite ?: false)

    fun handleBackAttempt() {
        if (hasUnsavedChanges) showDiscardDialog = true else onBack()
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            readUriAsAttachment(context, uri, pendingAttachmentRole)?.let { att ->
                payload = payload.copy(attachments = payload.attachments + att)
            } ?: run {
                validationError = "Attachment exceeds 500 KB encrypted cloud limit."
            }
        }
    }

    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            readUriAsAttachment(context, uri, pendingAttachmentRole)?.let { att ->
                payload = payload.copy(attachments = payload.attachments + att)
            } ?: run {
                validationError = "Attachment exceeds 500 KB encrypted cloud limit."
            }
        }
    }

    fun validateAndSubmit() {
        val effectiveTitle = payload.title.ifBlank {
            when (category) {
                VaultCategory.SOCIAL_MEDIA -> payload.accountTitle.ifBlank { payload.platformName }
                VaultCategory.BANK_CARDS -> payload.bankName.ifBlank { payload.cardholderName }
                VaultCategory.PASSWORDS_LOGINS -> payload.serviceName.ifBlank { payload.loginUrl }
                VaultCategory.PERSONAL_DOCUMENTS -> payload.documentType.ifBlank { payload.fullName }
                VaultCategory.PRIVATE_NOTES -> ""
                VaultCategory.EMAIL -> payload.accountTitle.ifBlank { payload.emailProvider.ifBlank { payload.email } }
                VaultCategory.WIFI -> payload.wifiSsid
                VaultCategory.CUSTOM -> payload.customCategoryName
            }
        }
        if (effectiveTitle.isBlank()) {
            validationError = "Please enter a title or primary name for this ${category.displayName} entry."
            return
        }
        if (category == VaultCategory.BANK_CARDS && payload.cvv.isNotBlank() && payload.cvv.length !in 3..4) {
            validationError = "CVV must be 3 or 4 digits."
            return
        }
        val stampedPayload = if (existingItem != null && existingItem.payload.password != payload.password) {
            payload.copy(title = effectiveTitle, passwordLastChangedEpochMs = System.currentTimeMillis())
        } else {
            payload.copy(title = effectiveTitle)
        }
        onSave(existingItem?.id, selectedVaultId, category, stampedPayload, favorite)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text(if (existingItem == null) "New ${category.shortLabel}" else "Edit ${category.shortLabel}") },
                navigationIcon = {
                    IconButton(onClick = { handleBackAttempt() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { favorite = !favorite }) {
                        Icon(
                            if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { validateAndSubmit() },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp).testTag("item_form_save_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
            // Category & Vault Selectors
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable(enabled = existingItem == null) { showCategoryDropdown = true }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CategoryAvatar(category, sizeDp = 32)
                                Column {
                                    Text("Category", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(category.shortLabel, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        DropdownMenu(expanded = showCategoryDropdown, onDismissRequest = { showCategoryDropdown = false }) {
                            VaultCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.displayName) },
                                    onClick = { category = cat; showCategoryDropdown = false }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val vName = vaults.firstOrNull { it.id == selectedVaultId }?.name ?: "Personal Vault"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable { showVaultDropdown = true }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Target Vault", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(vName, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                        DropdownMenu(expanded = showVaultDropdown, onDismissRequest = { showVaultDropdown = false }) {
                            vaults.filter { !it.locked }.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text(v.name) },
                                    onClick = { selectedVaultId = v.id; showVaultDropdown = false }
                                )
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(validationError ?: "", color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Common Display Title
            item {
                FormTextField(
                    label = "Display Title",
                    value = payload.title,
                    onValueChange = { payload = payload.copy(title = it); validationError = null },
                    tag = "item_title_input"
                )
            }

            // Dedicated Category Form Fields (Part 04)
            item {
                when (category) {
                    VaultCategory.SOCIAL_MEDIA -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Platform Name (e.g. GitHub, X, Instagram)", payload.platformName, { payload = payload.copy(platformName = it) })
                        FormTextField("Account Title", payload.accountTitle, { payload = payload.copy(accountTitle = it) })
                        FormTextField("Username", payload.username, { payload = payload.copy(username = it) })
                        FormTextField("Email", payload.email, { payload = payload.copy(email = it) }, KeyboardType.Email)
                        FormTextField("Phone Number", payload.phoneNumber, { payload = payload.copy(phoneNumber = it) }, KeyboardType.Phone)
                        SecretFormField(
                            label = "Password",
                            value = payload.password,
                            onValueChange = { payload = payload.copy(password = it) },
                            onGenerate = { passwordGeneratorTarget = { gen -> payload = payload.copy(password = gen) } },
                            onCopy = { onCopyField("Password", payload.password) }
                        )
                        FormTextField("Profile URL", payload.profileUrl, { payload = payload.copy(profileUrl = it) }, KeyboardType.Uri)
                        FormTextField("Recovery Email", payload.recoveryEmail, { payload = payload.copy(recoveryEmail = it) }, KeyboardType.Email)
                        FormTextField("Recovery Phone", payload.recoveryPhone, { payload = payload.copy(recoveryPhone = it) }, KeyboardType.Phone)
                        FormTextField("2FA / Authenticator Backup Info", payload.twoFactorInfo, { payload = payload.copy(twoFactorInfo = it) })
                        SecurityQuestionsEditor(payload.securityQuestions) { payload = payload.copy(securityQuestions = it) }
                    }

                    VaultCategory.BANK_CARDS -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Bank Name", payload.bankName, { payload = payload.copy(bankName = it) })
                        FormTextField("Account Holder Name", payload.accountHolderName, { payload = payload.copy(accountHolderName = it) })
                        FormTextField("Account Type (Checking, Savings, Brokerage)", payload.accountType, { payload = payload.copy(accountType = it) })
                        SecretFormField("Account Number", payload.accountNumber, { payload = payload.copy(accountNumber = it) }, keyboardType = KeyboardType.Number, onCopy = { onCopyField("Account Number", payload.accountNumber) })
                        FormTextField("Branch Name", payload.branchName, { payload = payload.copy(branchName = it) })
                        FormTextField("Routing / SWIFT / IFSC Number", payload.routingNumber, { payload = payload.copy(routingNumber = it) })
                        FormTextField("Card Type (Visa, Mastercard, Amex)", payload.cardType, { payload = payload.copy(cardType = it) })
                        FormTextField("Cardholder Name", payload.cardholderName, { payload = payload.copy(cardholderName = it) })
                        SecretFormField("Card Number", payload.cardNumber, { payload = payload.copy(cardNumber = it) }, keyboardType = KeyboardType.Number, onCopy = { onCopyField("Card Number", payload.cardNumber) })
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f)) { FormTextField("Expiration (MM/YY)", payload.expirationDate, { payload = payload.copy(expirationDate = it) }) }
                            Box(Modifier.weight(1f)) { SecretFormField("CVV", payload.cvv, { payload = payload.copy(cvv = it.take(4)) }, keyboardType = KeyboardType.Number, onCopy = { onCopyField("CVV", payload.cvv) }) }
                        }
                        SecretFormField("PIN", payload.pin, { payload = payload.copy(pin = it) }, keyboardType = KeyboardType.Number, onCopy = { onCopyField("PIN", payload.pin) })
                        FormTextField("Billing Address", payload.billingAddress, { payload = payload.copy(billingAddress = it) })
                        FormTextField("Customer Support Info", payload.customerSupportInfo, { payload = payload.copy(customerSupportInfo = it) })
                    }

                    VaultCategory.PASSWORDS_LOGINS -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Service / Website Name", payload.serviceName, { payload = payload.copy(serviceName = it) }, tag = "login_service_input")
                        FormTextField("Login URL", payload.loginUrl, { payload = payload.copy(loginUrl = it) }, KeyboardType.Uri)
                        FormTextField("Username", payload.username, { payload = payload.copy(username = it) }, tag = "login_username_input")
                        FormTextField("Email", payload.email, { payload = payload.copy(email = it) }, KeyboardType.Email)
                        SecretFormField(
                            label = "Password",
                            value = payload.password,
                            onValueChange = { payload = payload.copy(password = it) },
                            onGenerate = { passwordGeneratorTarget = { gen -> payload = payload.copy(password = gen) } },
                            onCopy = { onCopyField("Password", payload.password) },
                            tag = "login_password_input"
                        )
                        FormTextField("Recovery Email", payload.recoveryEmail, { payload = payload.copy(recoveryEmail = it) }, KeyboardType.Email)
                        FormTextField("Account Recovery Information", payload.accountRecoveryInfo, { payload = payload.copy(accountRecoveryInfo = it) })
                        FormTextField("Two-Factor Authentication Info", payload.twoFactorInfo, { payload = payload.copy(twoFactorInfo = it) })
                        SecurityQuestionsEditor(payload.securityQuestions) { payload = payload.copy(securityQuestions = it) }
                    }

                    VaultCategory.PERSONAL_DOCUMENTS -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Document Type (Passport, License, National ID)", payload.documentType, { payload = payload.copy(documentType = it) })
                        FormTextField("Full Name on Document", payload.fullName, { payload = payload.copy(fullName = it) })
                        SecretFormField("Document Number", payload.documentNumber, { payload = payload.copy(documentNumber = it) }, onCopy = { onCopyField("Document Number", payload.documentNumber) })
                        FormTextField("Issuing Authority", payload.issuingAuthority, { payload = payload.copy(issuingAuthority = it) })
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f)) { FormTextField("Issue Date", payload.issueDate, { payload = payload.copy(issueDate = it) }) }
                            Box(Modifier.weight(1f)) { FormTextField("Expiry Date", payload.expiryDate, { payload = payload.copy(expiryDate = it) }) }
                        }
                        FormTextField("Country", payload.country, { payload = payload.copy(country = it) })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    pendingAttachmentRole = AttachmentRole.FRONT
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Front Photo")
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingAttachmentRole = AttachmentRole.BACK
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Back Photo")
                            }
                        }
                    }

                    VaultCategory.PRIVATE_NOTES -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { payload = payload.copy(noteContent = payload.noteContent + "**bold** ") }) {
                                    Icon(Icons.Filled.FormatBold, contentDescription = "Insert bold")
                                }
                                IconButton(onClick = { payload = payload.copy(noteContent = payload.noteContent + "_italic_ ") }) {
                                    Icon(Icons.Filled.FormatItalic, contentDescription = "Insert italic")
                                }
                                IconButton(onClick = { payload = payload.copy(noteContent = payload.noteContent + "\n# Heading\n") }) {
                                    Icon(Icons.Filled.Title, contentDescription = "Insert heading")
                                }
                                IconButton(onClick = { payload = payload.copy(noteContent = payload.noteContent + "\n• ") }) {
                                    Icon(Icons.Filled.FormatListBulleted, contentDescription = "Insert bullet")
                                }
                            }
                            FilterChip(
                                selected = notePreviewMode,
                                onClick = { notePreviewMode = !notePreviewMode },
                                leadingIcon = { Icon(Icons.Filled.Preview, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Preview") }
                            )
                        }
                        if (notePreviewMode) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            ) {
                                RichMarkdownNoteView(
                                    text = payload.noteContent.ifBlank { "_Empty note_" },
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = payload.noteContent,
                                onValueChange = { payload = payload.copy(noteContent = it) },
                                label = { Text("Private Note (Supports Markdown formatting)") },
                                minLines = 6,
                                modifier = Modifier.fillMaxWidth().testTag("private_note_input")
                            )
                        }
                    }

                    VaultCategory.EMAIL -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Email Provider (Gmail, Proton, Fastmail)", payload.emailProvider, { payload = payload.copy(emailProvider = it) })
                        FormTextField("Account Title", payload.accountTitle, { payload = payload.copy(accountTitle = it) })
                        FormTextField("Email Address", payload.email, { payload = payload.copy(email = it) }, KeyboardType.Email)
                        SecretFormField(
                            label = "Password / App Password",
                            value = payload.password,
                            onValueChange = { payload = payload.copy(password = it) },
                            onGenerate = { passwordGeneratorTarget = { gen -> payload = payload.copy(password = gen) } },
                            onCopy = { onCopyField("Email Password", payload.password) }
                        )
                        FormTextField("Recovery Email", payload.recoveryEmail, { payload = payload.copy(recoveryEmail = it) }, KeyboardType.Email)
                        FormTextField("Recovery Phone", payload.recoveryPhone, { payload = payload.copy(recoveryPhone = it) }, KeyboardType.Phone)
                        FormTextField("IMAP Server & Port", payload.imapInfo, { payload = payload.copy(imapInfo = it) })
                        FormTextField("SMTP Server & Port", payload.smtpInfo, { payload = payload.copy(smtpInfo = it) })
                        FormTextField("Security & 2FA Info", payload.securityInfo, { payload = payload.copy(securityInfo = it) })
                    }

                    VaultCategory.WIFI -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Network Name (SSID)", payload.wifiSsid, { payload = payload.copy(wifiSsid = it) }, tag = "wifi_ssid_input")
                        SecretFormField(
                            label = "Wi-Fi Password",
                            value = payload.wifiPassword,
                            onValueChange = { payload = payload.copy(wifiPassword = it) },
                            onGenerate = { passwordGeneratorTarget = { gen -> payload = payload.copy(wifiPassword = gen) } },
                            onCopy = { onCopyField("Wi-Fi Password", payload.wifiPassword) }
                        )
                        FormTextField("Security Type (WPA3, WPA2-PSK, Enterprise)", payload.wifiSecurityType, { payload = payload.copy(wifiSecurityType = it) })
                        FormTextField("Router Admin Username", payload.routerUsername, { payload = payload.copy(routerUsername = it) })
                        SecretFormField("Router Admin Password", payload.routerPassword, { payload = payload.copy(routerPassword = it) }, onCopy = { onCopyField("Router Password", payload.routerPassword) })
                        FormTextField("Router IP Address (e.g. 192.168.1.1)", payload.routerIpAddress, { payload = payload.copy(routerIpAddress = it) })
                        FormTextField("MAC Address", payload.macAddress, { payload = payload.copy(macAddress = it) })
                        FormTextField("Network Location", payload.networkLocation, { payload = payload.copy(networkLocation = it) })
                    }

                    VaultCategory.CUSTOM -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormTextField("Custom Category Label (e.g. Crypto Wallet, License Key)", payload.customCategoryName, { payload = payload.copy(customCategoryName = it) })
                        FormTextField("Identifier / Reference", payload.username, { payload = payload.copy(username = it) })
                        SecretFormField(
                            label = "Primary Secret / Key",
                            value = payload.password,
                            onValueChange = { payload = payload.copy(password = it) },
                            onGenerate = { passwordGeneratorTarget = { gen -> payload = payload.copy(password = gen) } },
                            onCopy = { onCopyField("Secret", payload.password) }
                        )
                    }
                }
            }

            // Common Notes
            item {
                OutlinedTextField(
                    value = payload.notes,
                    onValueChange = { payload = payload.copy(notes = it) },
                    label = { Text("Encrypted Notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Tags Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tags", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showNewTagDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Create Tag")
                        }
                    }
                    val allTagNames = (availableTags.map { it.name } + payload.tags).distinct()
                    if (allTagNames.isEmpty()) {
                        Text("No tags yet. Create a tag to organize items.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            allTagNames.forEach { tagName ->
                                val selected = tagName in payload.tags
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        payload = payload.copy(
                                            tags = if (selected) payload.tags - tagName else payload.tags + tagName
                                        )
                                    },
                                    label = { Text("#$tagName") }
                                )
                            }
                        }
                    }
                }
            }

            // Unlimited Custom Fields Section
            item {
                CustomFieldsEditor(
                    fields = payload.customFields,
                    onUpdate = { payload = payload.copy(customFields = it) }
                )
            }

            // Zero-Permission Photo Picker & Document SAF Attachments
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Encrypted Attachments", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pendingAttachmentRole = AttachmentRole.ADDITIONAL
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Image")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingAttachmentRole = AttachmentRole.ADDITIONAL
                                documentPicker.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add File")
                        }
                    }
                    payload.attachments.forEach { att ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.fileName, style = MaterialTheme.typography.labelLarge)
                                    Text("${att.role.name} • ${(att.sizeBytes / 1024).coerceAtLeast(1)} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    payload = payload.copy(attachments = payload.attachments.filterNot { it.id == att.id })
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove attachment", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(48.dp)) }
        }
        }
    }

    passwordGeneratorTarget?.let { onApply ->
        PasswordGeneratorBottomSheet(
            onDismiss = { passwordGeneratorTarget = null },
            onCopy = onCopyField,
            onUsePassword = onApply
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Unsaved Changes?") },
            text = { Text("You have unsaved encrypted changes. Discard and return?") },
            confirmButton = {
                Button(onClick = { showDiscardDialog = false; onBack() }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }

    if (showNewTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTagDialog = false },
            title = { Text("Create Custom Tag") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Tag Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = tagInput.trim().removePrefix("#")
                        if (clean.isNotBlank()) {
                            onCreateTag(clean)
                            payload = payload.copy(tags = (payload.tags + clean).distinct())
                        }
                        showNewTagDialog = false
                    },
                    enabled = tagInput.isNotBlank()
                ) { Text("Add Tag") }
            },
            dismissButton = { TextButton(onClick = { showNewTagDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    tag: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = if (tag != null) Modifier.fillMaxWidth().testTag(tag) else Modifier.fillMaxWidth()
    )
}

@Composable
private fun SecretFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Password,
    onGenerate: (() -> Unit)? = null,
    onCopy: () -> Unit,
    tag: String? = null
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false),
        trailingIcon = {
            Row {
                if (onGenerate != null) {
                    IconButton(onClick = onGenerate) {
                        Icon(Icons.Filled.Casino, contentDescription = "Generate $label", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle $label visibility")
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label")
                    }
                }
            }
        },
        modifier = if (tag != null) Modifier.fillMaxWidth().testTag(tag) else Modifier.fillMaxWidth()
    )
}

@Composable
private fun SecurityQuestionsEditor(
    questions: List<SecurityQuestionEntry>,
    onUpdate: (List<SecurityQuestionEntry>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Security Questions", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { onUpdate(questions + SecurityQuestionEntry()) }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Q&A")
            }
        }
        questions.forEachIndexed { idx, entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Question #${idx + 1}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onUpdate(questions.filterIndexed { i, _ -> i != idx }) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete question", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    OutlinedTextField(
                        value = entry.question,
                        onValueChange = { q ->
                            onUpdate(questions.mapIndexed { i, e -> if (i == idx) e.copy(question = q) else e })
                        },
                        label = { Text("Question") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = entry.answer,
                        onValueChange = { a ->
                            onUpdate(questions.mapIndexed { i, e -> if (i == idx) e.copy(answer = a) else e })
                        },
                        label = { Text("Answer") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomFieldsEditor(
    fields: List<CustomField>,
    onUpdate: (List<CustomField>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Custom Fields", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onUpdate(fields + CustomField(name = "Custom Field ${fields.size + 1}")) }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Field")
            }
        }
        fields.forEachIndexed { idx, field ->
            var showTypeMenu by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = field.name,
                            onValueChange = { n -> onUpdate(fields.mapIndexed { i, f -> if (i == idx) f.copy(name = n) else f }) },
                            label = { Text("Field Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            OutlinedButton(onClick = { showTypeMenu = true }) { Text(field.type.label) }
                            DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                                CustomFieldType.entries.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t.label) },
                                        onClick = {
                                            onUpdate(fields.mapIndexed { i, f -> if (i == idx) f.copy(type = t) else f })
                                            showTypeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { onUpdate(fields.filterIndexed { i, _ -> i != idx }) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove custom field", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    OutlinedTextField(
                        value = field.value,
                        onValueChange = { v -> onUpdate(fields.mapIndexed { i, f -> if (i == idx) f.copy(value = v) else f }) },
                        label = { Text("Value") },
                        singleLine = field.type != CustomFieldType.MULTILINE,
                        minLines = if (field.type == CustomFieldType.MULTILINE) 3 else 1,
                        visualTransformation = if (field.type == CustomFieldType.PASSWORD) PasswordVisualTransformation() else VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when (field.type) {
                                CustomFieldType.NUMBER -> KeyboardType.Number
                                CustomFieldType.URL -> KeyboardType.Uri
                                CustomFieldType.PASSWORD -> KeyboardType.Password
                                else -> KeyboardType.Text
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun RichMarkdownNoteView(text: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        text.lines().forEach { line ->
            when {
                line.startsWith("# ") -> Text(line.removePrefix("# "), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                line.startsWith("## ") -> Text(line.removePrefix("## "), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                line.startsWith("**") && line.endsWith("**") && line.length > 4 ->
                    Text(line.removeSurrounding("**"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                line.startsWith("_") && line.endsWith("_") && line.length > 2 ->
                    Text(line.removeSurrounding("_"), style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
                else -> Text(line, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

private fun readUriAsAttachment(context: Context, uri: Uri, role: AttachmentRole): VaultAttachment? = runCatching {
    val maxBytes = 512_000
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    var name = "attachment_${System.currentTimeMillis()}"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = cursor.getString(idx) ?: name
        }
    }
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return@runCatching null
            out.write(buf, 0, read)
        }
        out.toByteArray()
    } ?: return@runCatching null
    VaultAttachment(
        fileName = name,
        mimeType = mime,
        sizeBytes = bytes.size.toLong(),
        base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
        role = role
    )
}.getOrNull()
