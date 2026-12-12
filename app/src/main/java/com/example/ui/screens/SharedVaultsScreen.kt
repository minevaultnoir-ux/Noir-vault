package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.SharedVaultInviteModel
import com.example.domain.model.SharedVaultLogModel
import com.example.domain.model.SharedVaultMemberModel
import com.example.domain.model.SharedVaultModel
import com.example.domain.model.SharedVaultRole
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultItemPayload
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.SensitiveFieldRow
import com.example.ui.theme.SentinelEmerald
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedVaultsScreen(
    currentUserId: String,
    sharedVaults: List<SharedVaultModel>,
    selectedSharedVaultId: String?,
    members: List<SharedVaultMemberModel>,
    sharedItems: List<DecryptedVaultItem>,
    logs: List<SharedVaultLogModel>,
    incomingInvites: List<SharedVaultInviteModel>,
    onSelectSharedVault: (String?) -> Unit,
    onCreateSharedVault: (name: String, maxMembers: Int, accentHex: String) -> Unit,
    onInviteMember: (SharedVaultModel, email: String, role: SharedVaultRole) -> Unit,
    onRespondInvite: (SharedVaultInviteModel, Boolean) -> Unit,
    onSaveSharedItem: (SharedVaultModel, String?, VaultCategory, VaultItemPayload) -> Unit,
    onDeleteSharedItem: (SharedVaultModel, DecryptedVaultItem) -> Unit,
    onUpdateMemberPermissions: (SharedVaultModel, SharedVaultMemberModel) -> Unit,
    onRevokeOrLeave: (SharedVaultModel, String) -> Unit,
    onTransferOwnership: (SharedVaultModel, String) -> Unit,
    onDeleteSharedVault: (String) -> Unit,
    onCopySensitive: (String, String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var inspectItem by remember { mutableStateOf<DecryptedVaultItem?>(null) }
    var editingMember by remember { mutableStateOf<SharedVaultMemberModel?>(null) }
    var confirmDeleteVault by remember { mutableStateOf(false) }
    var confirmLeaveVault by remember { mutableStateOf(false) }

    val selectedVault = sharedVaults.firstOrNull { it.id == selectedSharedVaultId }

    BackHandler(enabled = selectedVault != null) {
        onSelectSharedVault(null)
    }

    if (selectedVault == null) {
        Scaffold(
            contentWindowInsets = WindowInsets(0.dp),
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("create_shared_vault_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create Shared Vault")
                }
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
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                item {
                    Text("Shared Vaults", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "End-to-end encrypted spaces for 2–10 members via ECDH P-256 key wrapping.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (incomingInvites.isNotEmpty()) {
                    item {
                        Text("Pending Invitations (${incomingInvites.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    items(incomingInvites, key = { it.id }) { invite ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(invite.vaultName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Invited by ${invite.inviterEmail} • Role: ${invite.role.label}", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { onRespondInvite(invite, false) }, modifier = Modifier.weight(1f)) { Text("Decline") }
                                    Button(onClick = { onRespondInvite(invite, true) }, modifier = Modifier.weight(1f)) { Text("Accept & Join") }
                                }
                            }
                        }
                    }
                }

                if (sharedVaults.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                                Text("No Shared Vaults Yet", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Create a shared vault for family, partners, or teams with granular role permissions and automatic key rotation on revocation.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { showCreateDialog = true }) { Text("Create Shared Vault") }
                            }
                        }
                    }
                } else {
                    items(sharedVaults, key = { it.id }) { sv ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .clickable { onSelectSharedVault(sv.id) }
                                .testTag("shared_vault_card_${sv.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sv.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${sv.memberCount}/${sv.maxMembers} members • Key v${sv.keyVersion}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    if (sv.ownerUid == currentUserId) "Owner" else "Member",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SentinelEmerald
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
            }
        }
    } else {
        // Selected Shared Vault Workspace
        var tabIndex by remember { mutableIntStateOf(0) }
        val myMember = members.firstOrNull { it.uid == currentUserId }
        val isOwner = selectedVault.ownerUid == currentUserId
        val isAdminOrOwner = isOwner || currentUserId in selectedVault.adminUids
        val canAddEdit = isOwner || (myMember?.canEdit == true)

        Scaffold(
            contentWindowInsets = WindowInsets(0.dp),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets(0.dp),
                    title = {
                        Column {
                            Text(selectedVault.name)
                            Text(
                                "${members.size}/${selectedVault.maxMembers} members • E2EE Key v${selectedVault.keyVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { onSelectSharedVault(null) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (isAdminOrOwner && selectedVault.memberCount < selectedVault.maxMembers) {
                            IconButton(onClick = { showInviteDialog = true }, modifier = Modifier.testTag("shared_invite_button")) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = "Invite Member")
                            }
                        }
                        if (isOwner) {
                            IconButton(onClick = { confirmDeleteVault = true }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Shared Vault", tint = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            IconButton(onClick = { confirmLeaveVault = true }) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave Vault")
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (tabIndex == 0 && canAddEdit) {
                    FloatingActionButton(
                        onClick = { showAddItemDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add Shared Item")
                    }
                }
            }
        ) { innerPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background)) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Items (${sharedItems.size})") })
                    Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Members (${members.size})") })
                    Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Activity") })
                }

                when (tabIndex) {
                    0 -> {
                        if (myMember?.canView == false) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Your role currently restricts viewing items in this vault.")
                            }
                        } else if (sharedItems.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No shared items yet. Tap + to encrypt an entry for your team.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(sharedItems, key = { it.id }) { item ->
                                    VaultItemRowCard(
                                        item = item,
                                        onToggleFavorite = {},
                                        onClick = { inspectItem = item }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(members, key = { it.uid }) { m ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                ) {
                                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.displayName.ifBlank { m.email }, style = MaterialTheme.typography.titleMedium)
                                            Text("${m.email} • ${m.role.label}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                            val perms = buildList {
                                                if (m.canView) add("View")
                                                if (m.canEdit) add("Edit")
                                                if (m.canCopy) add("Copy")
                                                if (m.canShare) add("Share")
                                                if (m.canDelete) add("Delete")
                                                if (m.canDownload) add("Download")
                                            }.joinToString(" • ")
                                            Text(perms, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (isAdminOrOwner && m.uid != selectedVault.ownerUid && m.uid != currentUserId) {
                                            Row {
                                                IconButton(onClick = { editingMember = m }) {
                                                    Icon(Icons.Filled.Security, contentDescription = "Permissions")
                                                }
                                                if (isOwner) {
                                                    IconButton(onClick = { onTransferOwnership(selectedVault, m.uid) }) {
                                                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Transfer Ownership")
                                                    }
                                                }
                                                IconButton(onClick = { onRevokeOrLeave(selectedVault, m.uid) }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Revoke Access", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(logs, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text("${log.action}: ${log.targetName}", style = MaterialTheme.typography.labelLarge)
                                            Text("${log.actorEmail} • ${formatTimestamp(log.createdAtEpochMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var maxMembers by remember { mutableIntStateOf(5) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Shared Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shared Vault Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Maximum Members: $maxMembers (2–10)", style = MaterialTheme.typography.labelLarge)
                    Slider(value = maxMembers.toFloat(), onValueChange = { maxMembers = it.roundToInt() }, valueRange = 2f..10f, steps = 7)
                }
            },
            confirmButton = {
                Button(onClick = { onCreateSharedVault(name.trim(), maxMembers, "#2FD388"); showCreateDialog = false }, enabled = name.isNotBlank()) {
                    Text("Create")
                }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showInviteDialog && selectedVault != null) {
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(SharedVaultRole.MEMBER) }
        var showRoleMenu by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Invite Member (ECDH Key Wrap)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recipient must have signed in to Noir Vault to register their public key.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Noir Vault Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Box {
                        OutlinedButton(onClick = { showRoleMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Role: ${role.label}") }
                        DropdownMenu(expanded = showRoleMenu, onDismissRequest = { showRoleMenu = false }) {
                            listOf(SharedVaultRole.ADMIN, SharedVaultRole.MEMBER, SharedVaultRole.VIEWER).forEach { r ->
                                DropdownMenuItem(text = { Text(r.label) }, onClick = { role = r; showRoleMenu = false })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onInviteMember(selectedVault, email.trim(), role); showInviteDialog = false }, enabled = email.contains("@")) {
                    Text("Send Encrypted Invite")
                }
            },
            dismissButton = { TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddItemDialog && selectedVault != null) {
        var title by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var secret by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(VaultCategory.PASSWORDS_LOGINS) }
        var showCatMenu by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text("Add Encrypted Shared Item") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { showCatMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(cat.displayName) }
                        DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
                            VaultCategory.entries.forEach { c ->
                                DropdownMenuItem(text = { Text(c.displayName) }, onClick = { cat = c; showCatMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Identifier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text("Password / Secret") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSharedItem(
                            selectedVault,
                            null,
                            cat,
                            VaultItemPayload(title = title.trim(), serviceName = title.trim(), username = username, password = secret, wifiSsid = title.trim(), wifiPassword = secret, noteContent = notes, notes = notes)
                        )
                        showAddItemDialog = false
                    },
                    enabled = title.isNotBlank()
                ) { Text("Encrypt & Share") }
            },
            dismissButton = { TextButton(onClick = { showAddItemDialog = false }) { Text("Cancel") } }
        )
    }

    inspectItem?.let { item ->
        AlertDialog(
            onDismissRequest = { inspectItem = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryAvatar(item.category, sizeDp = 36)
                    Text(item.primaryTitle)
                }
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SensitiveFieldRow("Username", item.payload.username, isSecret = false, allowCopy = item.canCopy, onCopy = onCopySensitive)
                    SensitiveFieldRow("Password", item.payload.password, isSecret = true, allowCopy = item.canCopy, onCopy = onCopySensitive)
                    SensitiveFieldRow("Notes", item.payload.notes, isSecret = false, allowCopy = item.canCopy, onCopy = onCopySensitive)
                    if (!item.canCopy) {
                        Text("Copy permission restricted for your role.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                if (item.canDelete && selectedVault != null) {
                    TextButton(
                        onClick = { onDeleteSharedItem(selectedVault, item); inspectItem = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete") }
                }
                TextButton(onClick = { inspectItem = null }) { Text("Close") }
            }
        )
    }

    editingMember?.let { member ->
        if (selectedVault != null) {
            var draft by remember(member) { mutableStateOf(member) }
            var showRoleMenu by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { editingMember = null },
                title = { Text("Permissions: ${member.email}") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box {
                            OutlinedButton(onClick = { showRoleMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Role: ${draft.role.label}") }
                            DropdownMenu(expanded = showRoleMenu, onDismissRequest = { showRoleMenu = false }) {
                                listOf(SharedVaultRole.ADMIN, SharedVaultRole.MEMBER, SharedVaultRole.VIEWER).forEach { r ->
                                    DropdownMenuItem(text = { Text(r.label) }, onClick = { draft = draft.copy(role = r); showRoleMenu = false })
                                }
                            }
                        }
                        PermissionSwitchRow("Can View Items", draft.canView) { draft = draft.copy(canView = it) }
                        PermissionSwitchRow("Can Edit Items", draft.canEdit) { draft = draft.copy(canEdit = it) }
                        PermissionSwitchRow("Can Copy Secrets", draft.canCopy) { draft = draft.copy(canCopy = it) }
                        PermissionSwitchRow("Can Share Items", draft.canShare) { draft = draft.copy(canShare = it) }
                        PermissionSwitchRow("Can Delete Items", draft.canDelete) { draft = draft.copy(canDelete = it) }
                        PermissionSwitchRow("Can Download Attachments", draft.canDownload) { draft = draft.copy(canDownload = it) }
                    }
                },
                confirmButton = {
                    Button(onClick = { onUpdateMemberPermissions(selectedVault, draft); editingMember = null }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editingMember = null }) { Text("Cancel") } }
            )
        }
    }

    if (confirmDeleteVault && selectedVault != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteVault = false },
            title = { Text("Delete '${selectedVault.name}'?") },
            text = { Text("This shared vault and all its items will be deleted for all members.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteSharedVault(selectedVault.id); confirmDeleteVault = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Shared Vault") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteVault = false }) { Text("Cancel") } }
        )
    }

    if (confirmLeaveVault && selectedVault != null) {
        AlertDialog(
            onDismissRequest = { confirmLeaveVault = false },
            title = { Text("Leave '${selectedVault.name}'?") },
            text = { Text("You will lose decryption access to shared items in this vault.") },
            confirmButton = {
                Button(onClick = { onRevokeOrLeave(selectedVault, currentUserId); confirmLeaveVault = false }) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { confirmLeaveVault = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PermissionSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
