package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.graphics.toColorInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.DuplicateGroup
import com.example.domain.model.SecurityActivityModel
import com.example.domain.model.SecurityAuditReport
import com.example.domain.model.TagModel
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultItemPayload
import com.example.ui.components.CategoryAvatar
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    audit: SecurityAuditReport,
    allItems: List<DecryptedVaultItem>,
    tags: List<TagModel>,
    securityLogs: List<SecurityActivityModel>,
    isBusy: Boolean,
    onRunBreachScan: () -> Unit,
    onOpenItem: (String) -> Unit,
    onMergeDuplicates: (primary: DecryptedVaultItem, duplicate: DecryptedVaultItem) -> Unit,
    onDeleteDuplicate: (DecryptedVaultItem) -> Unit,
    onSaveTag: (tagId: String?, name: String, colorHex: String) -> Unit,
    onDeleteTag: (tagId: String) -> Unit,
    onBack: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var showTagDialog by remember { mutableStateOf(false) }
    var editTag by remember { mutableStateOf<TagModel?>(null) }

    val activeById = remember(allItems) { allItems.associateBy { it.id } }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text("Security & Hygiene Center") },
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
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Health") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Duplicates (${audit.duplicateGroups.size})") })
                Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Tags (${tags.size})") })
                Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Audit Log") })
            }

            when (tabIndex) {
                0 -> {
                    val scoreColor = when {
                        audit.healthScore >= 80 -> SentinelEmerald
                        audit.healthScore >= 55 -> SentinelAmber
                        else -> SentinelCrimson
                    }
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().border(1.dp, scoreColor.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            ) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("OVERALL SECURITY SCORE", style = MaterialTheme.typography.labelSmall, color = scoreColor)
                                            Text("${audit.healthScore} / 100", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = scoreColor)
                                        }
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = scoreColor, modifier = Modifier.size(44.dp))
                                    }
                                    LinearProgressIndicator(
                                        progress = { audit.healthScore / 100f },
                                        color = scoreColor,
                                        trackColor = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Button(
                                        onClick = onRunBreachScan,
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().testTag("run_breach_scan_button")
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Scanning k-Anonymity Hashes...")
                                        } else {
                                            Icon(Icons.Filled.Radar, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Run Privacy-Preserving Breach Scan")
                                        }
                                    }
                                    Text(
                                        "Uses SHA-1 k-Anonymity (only the first 5 hash characters are queried; passwords never leave this device).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (audit.compromisedItemIds.isNotEmpty()) {
                            item { Text("Compromised in Data Breaches (${audit.compromisedItemIds.size})", style = MaterialTheme.typography.titleMedium, color = SentinelCrimson) }
                            items(audit.compromisedItemIds.entries.toList(), key = { "b_${it.key}" }) { (id, count) ->
                                activeById[id]?.let { item ->
                                    SecurityIssueRow(item, "Exposed $count time(s) in breaches — change immediately", SentinelCrimson) {
                                        onOpenItem(item.id)
                                    }
                                }
                            }
                        }

                        item { Text("Weak Passwords (${audit.weakItems.size})", style = MaterialTheme.typography.titleMedium, color = SentinelCrimson) }
                        if (audit.weakItems.isEmpty()) {
                            item { Text("No weak passwords found.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(audit.weakItems, key = { "w_${it.id}" }) { item ->
                                SecurityIssueRow(item, "Low entropy — regenerate a stronger secret", SentinelCrimson) { onOpenItem(item.id) }
                            }
                        }

                        val reusedFlat = audit.reusedGroups.flatten()
                        item { Text("Reused Passwords (${reusedFlat.size})", style = MaterialTheme.typography.titleMedium, color = SentinelAmber) }
                        if (reusedFlat.isEmpty()) {
                            item { Text("Every account uses a unique password.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        } else {
                            items(reusedFlat, key = { "r_${it.id}" }) { item ->
                                SecurityIssueRow(item, "Shared across multiple logins", SentinelAmber) { onOpenItem(item.id) }
                            }
                        }

                        item { Text("Aging Passwords > 90 Days (${audit.oldPasswordItems.size})", style = MaterialTheme.typography.titleMedium) }
                        items(audit.oldPasswordItems, key = { "o_${it.id}" }) { item ->
                            SecurityIssueRow(item, "Consider rotating older credentials", SentinelAmber) { onOpenItem(item.id) }
                        }

                        item { Text("Missing 2FA / Recovery Info (${audit.incompleteSecurityItems.size})", style = MaterialTheme.typography.titleMedium) }
                        items(audit.incompleteSecurityItems, key = { "i_${it.id}" }) { item ->
                            SecurityIssueRow(item, "Add 2FA or recovery contact info", MaterialTheme.colorScheme.primary) { onOpenItem(item.id) }
                        }
                    }
                }

                1 -> {
                    if (audit.duplicateGroups.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No duplicate vault entries detected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(audit.duplicateGroups, key = { it.keyLabel }) { group ->
                                DuplicateGroupCard(
                                    group = group,
                                    onMerge = onMergeDuplicates,
                                    onDeleteDuplicate = onDeleteDuplicate,
                                    onInspect = { onOpenItem(it.id) }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(onClick = { editTag = null; showTagDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Create Custom Tag")
                            }
                        }
                        items(tags, key = { it.id }) { tag ->
                            val usageCount = allItems.count { !it.trashed && tag.name in it.payload.tags }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val tagColor = runCatching { Color(tag.colorHex.toColorInt()) }.getOrDefault(MaterialTheme.colorScheme.primary)
                                    Box(
                                        modifier = Modifier.size(16.dp).clip(CircleShape).background(tagColor)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("#${tag.name}", style = MaterialTheme.typography.titleMedium)
                                        Text("$usageCount item(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { editTag = tag; showTagDialog = true }) {
                                        Icon(Icons.Filled.Sell, contentDescription = "Rename tag")
                                    }
                                    IconButton(onClick = { onDeleteTag(tag.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete tag", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (securityLogs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No security events recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(securityLogs, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text(log.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                "${log.eventType} • ${log.deviceName} • ${formatTimestamp(log.createdAtEpochMs)}",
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
            }
        }
    }

    if (showTagDialog) {
        var name by remember(editTag) { mutableStateOf(editTag?.name ?: "") }
        var colorHex by remember(editTag) { mutableStateOf(editTag?.colorHex ?: "#D4AF37") }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(if (editTag == null) "New Custom Tag" else "Edit Tag") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tag Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("#D4AF37", "#38BDF8", "#2FD388", "#F05252", "#A78BFA").forEach { hex ->
                            val swatchColor = runCatching { Color(hex.toColorInt()) }.getOrDefault(MaterialTheme.colorScheme.primary)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(if (colorHex == hex) 2.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveTag(editTag?.id, name.trim().removePrefix("#"), colorHex); showTagDialog = false },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTagDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SecurityIssueRow(
    item: DecryptedVaultItem,
    issue: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryAvatar(item.category, sizeDp = 40)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.primaryTitle, style = MaterialTheme.typography.titleMedium)
                Text(issue, style = MaterialTheme.typography.labelMedium, color = accent)
            }
            Icon(Icons.Filled.Warning, contentDescription = null, tint = accent)
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    onMerge: (DecryptedVaultItem, DecryptedVaultItem) -> Unit,
    onDeleteDuplicate: (DecryptedVaultItem) -> Unit,
    onInspect: (DecryptedVaultItem) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(group.keyLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            val primary = group.items.first()
            group.items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onInspect(item) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.primaryTitle} ${if (idx == 0) "(Primary)" else "(Duplicate)"}", style = MaterialTheme.typography.bodyLarge)
                        Text("Modified ${formatTimestamp(item.updatedAtEpochMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (idx > 0) {
                        OutlinedButton(onClick = { onMerge(primary, item) }) {
                            Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Merge")
                        }
                        IconButton(onClick = { onDeleteDuplicate(item) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Move duplicate to Trash", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
