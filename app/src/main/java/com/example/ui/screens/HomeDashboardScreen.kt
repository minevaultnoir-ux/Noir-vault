package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ConflictResolution
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecurityAuditReport
import com.example.domain.model.SyncConflict
import com.example.domain.model.SyncStatus
import com.example.domain.model.VaultCategory
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.categoryColor
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeDashboardScreen(
    userDisplayName: String,
    activeItems: List<DecryptedVaultItem>,
    vaults: List<PersonalVaultModel>,
    selectedVaultId: String?,
    audit: SecurityAuditReport,
    syncStatus: SyncStatus,
    conflicts: List<SyncConflict>,
    trashedCount: Int,
    onSelectVault: (String?) -> Unit,
    onSearchTap: () -> Unit,
    onAddItem: (VaultCategory?) -> Unit,
    onOpenGenerator: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenSharingEmergency: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockVault: () -> Unit,
    onOpenCategory: (VaultCategory) -> Unit,
    onOpenItem: (String) -> Unit,
    onResolveConflict: (SyncConflict, ConflictResolution) -> Unit
) {
    var showVaultPicker by remember { mutableStateOf(false) }
    var activeConflict by remember { mutableStateOf<SyncConflict?>(null) }

    val nonTrashed = remember(activeItems) { activeItems.filter { !it.trashed } }
    val scopedItems = remember(nonTrashed, selectedVaultId) {
        if (selectedVaultId.isNullOrBlank()) nonTrashed else nonTrashed.filter { it.vaultId == selectedVaultId }
    }
    val recentlyAdded = remember(scopedItems) { scopedItems.sortedByDescending { it.createdAtEpochMs }.take(6) }
    val recentlyAccessed = remember(scopedItems) { scopedItems.sortedByDescending { it.lastAccessedEpochMs }.take(6) }
    val favorites = remember(scopedItems) { scopedItems.filter { it.favorite }.take(6) }
    val selectedVaultName = vaults.firstOrNull { it.id == selectedVaultId }?.name ?: "All Personal Vaults"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // 1. Header Bar with Branding, Lock & Settings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = "Noir Vault Logo", tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "NOIR VAULT",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Zero-Knowledge • ${userDisplayName.ifBlank { "Vault Owner" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SyncStatusBadge(syncStatus = syncStatus, onClick = onSyncNow)
                    IconButton(
                        onClick = onLockVault,
                        modifier = Modifier.testTag("dashboard_lock_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock Vault Immediately", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 2. Search & Vault Selector Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable(onClick = onSearchTap)
                        .testTag("dashboard_search_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Search passwords, cards, notes, Wi-Fi...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .clickable { showVaultPicker = true }
                            .testTag("dashboard_vault_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                selectedVaultName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(Icons.Filled.ExpandMore, contentDescription = "Switch Vault", modifier = Modifier.size(18.dp))
                        }
                    }

                    TextButton(onClick = onOpenSettings) {
                        Text("Account & Privacy", maxLines = 1)
                    }
                }
            }
        }

        // Conflict Banner if detected during cloud sync
        if (conflicts.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeConflict = conflicts.first() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${conflicts.size} Sync Conflict(s) Detected", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                            Text("Tap to choose Local, Cloud, or Keep Both.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // 3. Total Saved Items & Security Overview Dual Hero
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("TOTAL ITEMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${scopedItems.size}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${vaults.size} vault(s) • ${favorites.size} starred",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val scoreColor = when {
                    audit.healthScore >= 80 -> SentinelEmerald
                    audit.healthScore >= 55 -> SentinelAmber
                    else -> SentinelCrimson
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .border(1.dp, scoreColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenSecurityCenter)
                        .testTag("dashboard_security_card")
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("VAULT HEALTH", style = MaterialTheme.typography.labelSmall, color = scoreColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.Security, contentDescription = null, tint = scoreColor, modifier = Modifier.size(16.dp))
                        }
                        Text("${audit.healthScore}%", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = scoreColor)
                        LinearProgressIndicator(
                            progress = { audit.healthScore / 100f },
                            color = scoreColor,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                        val alerts = audit.weakItems.size + audit.reusedGroups.size + audit.compromisedItemIds.size
                        Text(
                            if (alerts == 0) "All credentials strong" else "$alerts security alert(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Quick Action Bar
        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill(Icons.Filled.Add, "New Item", tag = "quick_add_item") { onAddItem(null) }
                }
                item {
                    QuickActionPill(Icons.Filled.Casino, "Generator", tag = "quick_generator", onClick = onOpenGenerator)
                }
                item {
                    QuickActionPill(Icons.Filled.Security, "Security Audit", tag = "quick_security", onClick = onOpenSecurityCenter)
                }
                item {
                    QuickActionPill(Icons.Filled.Share, "Share & Emergency", tag = "quick_share", onClick = onOpenSharingEmergency)
                }
                item {
                    QuickActionPill(Icons.Filled.Sync, "Sync E2EE", tag = "quick_sync", onClick = onSyncNow)
                }
                item {
                    QuickActionPill(Icons.Filled.DeleteOutline, "Trash ($trashedCount)", tag = "quick_trash", onClick = onOpenTrash)
                }
            }
        }

        // 5. Category Shortcuts (7 + 1)
        item {
            Text("Vault Categories", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val categories = VaultCategory.entries
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth < 330.dp -> 1
                    maxWidth < 600.dp -> 2
                    maxWidth < 820.dp -> 3
                    else -> 4
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categories.chunked(columns).forEach { rowCats ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowCats.forEach { cat ->
                                val count = scopedItems.count { it.category == cat }
                                CategoryShortcutCard(
                                    category = cat,
                                    count = count,
                                    onClick = { onOpenCategory(cat) },
                                    onQuickCreate = { onAddItem(cat) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowCats.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 6. Favorites Strip
        if (favorites.isNotEmpty()) {
            item {
                HorizontalItemSection(
                    title = "Favorites",
                    icon = Icons.Filled.Star,
                    items = favorites,
                    onItemClick = onOpenItem
                )
            }
        }

        // 7. Recently Added
        if (recentlyAdded.isNotEmpty()) {
            item {
                HorizontalItemSection(
                    title = "Recently Added",
                    icon = Icons.Filled.Add,
                    items = recentlyAdded,
                    onItemClick = onOpenItem
                )
            }
        }

        // 8. Recently Accessed
        if (recentlyAccessed.isNotEmpty()) {
            item {
                HorizontalItemSection(
                    title = "Recently Accessed",
                    icon = Icons.Filled.Lock,
                    items = recentlyAccessed,
                    onItemClick = onOpenItem
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showVaultPicker) {
        AlertDialog(
            onDismissRequest = { showVaultPicker = false },
            title = { Text("Select Active Vault") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (selectedVaultId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            onSelectVault(null); showVaultPicker = false
                        }
                    ) {
                        Text("All Personal Vaults (${nonTrashed.size})", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.labelLarge)
                    }
                    vaults.forEach { v ->
                        val active = v.id == selectedVaultId
                        Surface(
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSelectVault(v.id); showVaultPicker = false
                            }
                        ) {
                            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(v.name, style = MaterialTheme.typography.labelLarge)
                                if (v.locked) Icon(Icons.Filled.Lock, contentDescription = "Locked", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVaultPicker = false }) { Text("Close") }
            }
        )
    }

    activeConflict?.let { conflict ->
        @OptIn(ExperimentalLayoutApi::class)
        AlertDialog(
            onDismissRequest = { activeConflict = null },
            title = { Text("Resolve Sync Conflict") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("'${conflict.localTitle}' was modified on another device while offline.", style = MaterialTheme.typography.bodyMedium)
                    Text("Local v${conflict.localVersion} (${formatTimestamp(conflict.localUpdatedAt)})", style = MaterialTheme.typography.labelMedium)
                    Text("Cloud v${conflict.cloudVersion} (${formatTimestamp(conflict.cloudUpdatedAt)})", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onResolveConflict(conflict, ConflictResolution.KEEP_LOCAL); activeConflict = null }) {
                        Text("Keep Local")
                    }
                    OutlinedButton(onClick = { onResolveConflict(conflict, ConflictResolution.KEEP_CLOUD); activeConflict = null }) {
                        Text("Keep Cloud")
                    }
                    Button(onClick = { onResolveConflict(conflict, ConflictResolution.KEEP_BOTH); activeConflict = null }) {
                        Text("Keep Both")
                    }
                }
            }
        )
    }
}

@Composable
private fun SyncStatusBadge(syncStatus: SyncStatus, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("sync_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (syncStatus) {
                SyncStatus.Syncing -> {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text("Syncing", style = MaterialTheme.typography.labelSmall)
                }
                is SyncStatus.Synced -> {
                    Icon(Icons.Filled.CloudDone, contentDescription = "Synced", tint = SentinelEmerald, modifier = Modifier.size(16.dp))
                    Text("E2EE", style = MaterialTheme.typography.labelSmall, color = SentinelEmerald)
                }
                is SyncStatus.Error -> {
                    Icon(Icons.Filled.CloudOff, contentDescription = "Sync offline", tint = SentinelAmber, modifier = Modifier.size(16.dp))
                    Text("Retry", style = MaterialTheme.typography.labelSmall, color = SentinelAmber)
                }
                SyncStatus.Idle -> {
                    Icon(Icons.Filled.CloudSync, contentDescription = "Sync now", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text("Sync", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CategoryShortcutCard(
    category: VaultCategory,
    count: Int,
    onClick: () -> Unit,
    onQuickCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryColor(category)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("category_card_${category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryAvatar(category, sizeDp = 38)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    category.shortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$count saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            IconButton(
                onClick = onQuickCreate,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add ${category.displayName}", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun HorizontalItemSection(
    title: String,
    icon: ImageVector,
    items: List<DecryptedVaultItem>,
    onItemClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .width(205.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable { onItemClick(item.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            CategoryAvatar(item.category, sizeDp = 34)
                            if (item.favorite) {
                                Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(item.primaryTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            item.primarySubtitle.ifBlank { item.category.displayName },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Never"
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))
}
