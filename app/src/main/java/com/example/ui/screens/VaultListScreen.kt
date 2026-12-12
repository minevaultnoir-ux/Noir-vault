package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.TagModel
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultFilterState
import com.example.domain.model.VaultSortOption
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.ReauthVerificationDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultListScreen(
    title: String,
    items: List<DecryptedVaultItem>,
    vaults: List<PersonalVaultModel>,
    selectedVaultId: String?,
    filterState: VaultFilterState,
    sortOption: VaultSortOption,
    sortAscending: Boolean,
    tags: List<TagModel>,
    isExpandedScreen: Boolean,
    favoritesTabMode: Boolean = false,
    biometricAllowed: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onSelectVault: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onUpdateFilter: ((VaultFilterState) -> VaultFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onChangeSort: (VaultSortOption, Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onAddItem: () -> Unit,
    onCreateVault: (name: String, iconName: String, accentHex: String) -> Unit,
    onUpdateVault: (vaultId: String, name: String, iconName: String, accentHex: String, setDefault: Boolean) -> Unit,
    onSetVaultLocked: (vaultId: String, locked: Boolean) -> Unit,
    onDeleteVault: (vaultId: String) -> Unit,
    detailPaneContent: (@Composable (DecryptedVaultItem) -> Unit)? = null
) {
    var showSortSheet by remember { mutableStateOf(false) }
    var showVaultsSheet by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }
    var selectedTabletItemId by remember { mutableStateOf<String?>(null) }
    var pendingUnlockVault by remember { mutableStateOf<PersonalVaultModel?>(null) }

    val activeVault = vaults.firstOrNull { it.id == selectedVaultId }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        floatingActionButton = {
            if (!favoritesTabMode) {
                FloatingActionButton(
                    onClick = onAddItem,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("vault_add_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Vault Item")
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            horizontalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .then(
                        if (isExpandedScreen) Modifier.weight(1f)
                        else Modifier.widthIn(max = 840.dp).fillMaxWidth()
                    )
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${items.size} item(s) • ${sortOption.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!favoritesTabMode) {
                            OutlinedButton(
                                onClick = { showVaultsSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.widthIn(max = 156.dp).testTag("manage_vaults_button")
                            ) {
                                Icon(Icons.Filled.FolderSpecial, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(activeVault?.name ?: "All Vaults", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconButton(
                            onClick = { showSortSheet = true },
                            modifier = Modifier.testTag("sort_options_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort Items")
                        }
                    }
                }

                // Search bar
                if (!favoritesTabMode) {
                    OutlinedTextField(
                        value = filterState.searchQuery,
                        onValueChange = onSearchChange,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (filterState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        placeholder = { Text("Search title, username, URL, tag, field...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("vault_search_input")
                    )

                    // Combinable Filters
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Box {
                                FilterChip(
                                    selected = filterState.category != null,
                                    onClick = { showCategoryMenu = true },
                                    label = { Text(filterState.category?.shortLabel ?: "Category") }
                                )
                                DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("All Categories") },
                                        onClick = { onUpdateFilter { it.copy(category = null) }; showCategoryMenu = false }
                                    )
                                    VaultCategory.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat.displayName) },
                                            onClick = { onUpdateFilter { it.copy(category = cat) }; showCategoryMenu = false }
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            FilterChip(
                                selected = filterState.favoritesOnly,
                                onClick = { onUpdateFilter { it.copy(favoritesOnly = !it.favoritesOnly) } },
                                label = { Text("Favorites") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterState.recentlyAddedOnly,
                                onClick = { onUpdateFilter { it.copy(recentlyAddedOnly = !it.recentlyAddedOnly) } },
                                label = { Text("Recent") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterState.recentlyAccessedOnly,
                                onClick = { onUpdateFilter { it.copy(recentlyAccessedOnly = !it.recentlyAccessedOnly) } },
                                label = { Text("Accessed") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterState.modifiedRecentlyOnly,
                                onClick = { onUpdateFilter { it.copy(modifiedRecentlyOnly = !it.modifiedRecentlyOnly) } },
                                label = { Text("Modified") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = filterState.sharedOnly,
                                onClick = { onUpdateFilter { it.copy(sharedOnly = !it.sharedOnly) } },
                                label = { Text("Shared") }
                            )
                        }
                        if (tags.isNotEmpty()) {
                            item {
                                Box {
                                    FilterChip(
                                        selected = filterState.tag != null,
                                        onClick = { showTagMenu = true },
                                        label = { Text(filterState.tag ?: "Tags") }
                                    )
                                    DropdownMenu(expanded = showTagMenu, onDismissRequest = { showTagMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Any Tag") },
                                            onClick = { onUpdateFilter { it.copy(tag = null) }; showTagMenu = false }
                                        )
                                        tags.forEach { t ->
                                            DropdownMenuItem(
                                                text = { Text(t.name) },
                                                onClick = { onUpdateFilter { it.copy(tag = t.name) }; showTagMenu = false }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (filterState.activeFilterCount > 0) {
                            item {
                                TextButton(onClick = onClearFilters) {
                                    Text("Clear (${filterState.activeFilterCount})")
                                }
                            }
                        }
                    }
                }

                // Locked vault warning
                if (activeVault?.locked == true) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
                            Text("'${activeVault.name}' is Locked", style = MaterialTheme.typography.titleLarge)
                            Text("Verify Master Password or Biometrics to decrypt its items.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                            Button(onClick = { pendingUnlockVault = activeVault }) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Unlock '${activeVault.name}'")
                            }
                        }
                    }
                } else if (items.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_vault),
                                contentDescription = "Empty Vault",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(130.dp).clip(RoundedCornerShape(24.dp))
                            )
                            Text(
                                if (favoritesTabMode) "No Favorite Items Yet" else "No Matching Vault Items",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                if (favoritesTabMode) "Star important passwords, cards, or notes for rapid access."
                                else "Tap + to encrypt and store a new item or clear active filters.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (!favoritesTabMode) {
                                Button(onClick = onAddItem) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Vault Item")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            val isSelected = isExpandedScreen && selectedTabletItemId == item.id
                            VaultItemRowCard(
                                item = item,
                                selected = isSelected,
                                onToggleFavorite = { onToggleFavorite(item.id) },
                                onClick = {
                                    if (isExpandedScreen && detailPaneContent != null) {
                                        selectedTabletItemId = item.id
                                    } else {
                                        onOpenItem(item.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Adaptive Tablet Two-Pane Detail Column
            if (isExpandedScreen && detailPaneContent != null) {
                VerticalDivider()
                val detailItem = items.firstOrNull { it.id == selectedTabletItemId } ?: items.firstOrNull()
                Box(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
                    if (detailItem != null) {
                        detailPaneContent(detailItem)
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Select an encrypted item to inspect details", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sort Vault Items", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = { onChangeSort(sortOption, !sortAscending) }) {
                        Icon(
                            if (sortAscending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                            contentDescription = "Direction",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (sortAscending) "Ascending" else "Descending")
                    }
                }
                Spacer(Modifier.height(6.dp))
                VaultSortOption.entries.forEach { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onChangeSort(opt, sortAscending)
                                showSortSheet = false
                            }
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = opt == sortOption, onClick = {
                            onChangeSort(opt, sortAscending)
                            showSortSheet = false
                        })
                        Spacer(Modifier.width(8.dp))
                        Text(opt.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    if (showVaultsSheet) {
        PersonalVaultsManagerDialog(
            vaults = vaults,
            selectedVaultId = selectedVaultId,
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onSelectVault = { onSelectVault(it); showVaultsSheet = false },
            onCreateVault = onCreateVault,
            onUpdateVault = onUpdateVault,
            onSetVaultLocked = onSetVaultLocked,
            onDeleteVault = onDeleteVault,
            onDismiss = { showVaultsSheet = false }
        )
    }

    pendingUnlockVault?.let { vault ->
        ReauthVerificationDialog(
            title = "Unlock '${vault.name}'",
            description = "Authenticate to unlock this personal vault.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = {
                onSetVaultLocked(vault.id, false)
                pendingUnlockVault = null
            },
            onDismiss = { pendingUnlockVault = null }
        )
    }
}

@Composable
fun VaultItemRowCard(
    item: DecryptedVaultItem,
    selected: Boolean = false,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag("vault_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryAvatar(item.category, sizeDp = 44)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.primaryTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    item.primarySubtitle.ifBlank { item.category.displayName },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.payload.tags.isNotEmpty()) {
                    Text(
                        item.payload.tags.joinToString(" • ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.sharedVaultId == null) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (item.favorite) "Remove favorite" else "Mark favorite",
                        tint = if (item.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalVaultsManagerDialog(
    vaults: List<PersonalVaultModel>,
    selectedVaultId: String?,
    biometricAllowed: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onSelectVault: (String?) -> Unit,
    onCreateVault: (name: String, iconName: String, accentHex: String) -> Unit,
    onUpdateVault: (vaultId: String, name: String, iconName: String, accentHex: String, setDefault: Boolean) -> Unit,
    onSetVaultLocked: (vaultId: String, locked: Boolean) -> Unit,
    onDeleteVault: (vaultId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var editingVault by remember { mutableStateOf<PersonalVaultModel?>(null) }
    var deletingVault by remember { mutableStateOf<PersonalVaultModel?>(null) }
    var unlockTarget by remember { mutableStateOf<PersonalVaultModel?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personal Vaults") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = if (selectedVaultId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectVault(null) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("All Personal Vaults", style = MaterialTheme.typography.labelLarge)
                        if (selectedVaultId == null) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                vaults.forEach { vault ->
                    Surface(
                        color = if (vault.id == selectedVaultId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onSelectVault(vault.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vault.name, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    buildString {
                                        if (vault.defaultVault) append("Default • ")
                                        append(if (vault.locked) "Locked" else "Unlocked")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                if (vault.locked) unlockTarget = vault else onSetVaultLocked(vault.id, true)
                            }) {
                                Icon(
                                    if (vault.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = if (vault.locked) "Unlock vault" else "Lock vault"
                                )
                            }
                            IconButton(onClick = { editingVault = vault }) {
                                Icon(Icons.Filled.Tune, contentDescription = "Edit vault")
                            }
                            if (vaults.size > 1) {
                                IconButton(onClick = { deletingVault = vault }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete vault", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Personal Vault")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    if (showCreate || editingVault != null) {
        val target = editingVault
        var name by remember(target) { mutableStateOf(target?.name ?: "") }
        var accent by remember(target) { mutableStateOf(target?.accentHex ?: "#D4AF37") }
        var isDefault by remember(target) { mutableStateOf(target?.defaultVault ?: false) }

        AlertDialog(
            onDismissRequest = { showCreate = false; editingVault = null },
            title = { Text(if (target == null) "Create Personal Vault" else "Edit Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Vault Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("#D4AF37", "#38BDF8", "#2FD388", "#F05252").forEach { hex ->
                            val swatchColor = runCatching { Color(hex.toColorInt()) }.getOrDefault(MaterialTheme.colorScheme.primary)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(if (accent == hex) 2.5.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { accent = hex }
                            )
                        }
                    }
                    if (target != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Set as Default Vault")
                            Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (target == null) onCreateVault(name.trim(), "shield", accent)
                        else onUpdateVault(target.id, name.trim(), target.iconName, accent, isDefault)
                        showCreate = false
                        editingVault = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false; editingVault = null }) { Text("Cancel") }
            }
        )
    }

    deletingVault?.let { vault ->
        ReauthVerificationDialog(
            title = "Delete '${vault.name}'?",
            description = "All items inside this personal vault will be permanently deleted. Verify to confirm.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = {
                onDeleteVault(vault.id)
                deletingVault = null
            },
            onDismiss = { deletingVault = null }
        )
    }

    unlockTarget?.let { vault ->
        ReauthVerificationDialog(
            title = "Unlock '${vault.name}'",
            description = "Verify Master Password or Biometrics to unlock this vault.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = {
                onSetVaultLocked(vault.id, false)
                unlockTarget = null
            },
            onDismiss = { unlockTarget = null }
        )
    }
}
