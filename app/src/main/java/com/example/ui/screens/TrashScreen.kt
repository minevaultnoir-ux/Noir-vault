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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.DeleteHistoryModel
import com.example.domain.model.DeletionType
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.ReauthVerificationDialog
import com.example.ui.theme.SentinelAmber
import com.example.ui.theme.SentinelCrimson
import com.example.ui.theme.SentinelEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashedItems: List<DecryptedVaultItem>,
    deleteHistory: List<DeleteHistoryModel>,
    retentionDays: Int,
    biometricAllowed: Boolean,
    verifyMasterPassword: suspend (String) -> Boolean,
    onChangeRetentionDays: (Int) -> Unit,
    onRestore: (DecryptedVaultItem) -> Unit,
    onPermanentDelete: (DecryptedVaultItem) -> Unit,
    onEmptyAllTrash: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showRetentionMenu by remember { mutableStateOf(false) }
    var permDeleteStep1 by remember { mutableStateOf<DecryptedVaultItem?>(null) }
    var permDeleteStep2 by remember { mutableStateOf<DecryptedVaultItem?>(null) }
    var emptyStep1 by remember { mutableStateOf(false) }
    var emptyStep2 by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text("Trash & Deletion History") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Box {
                        TextButton(onClick = { showRetentionMenu = true }) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${retentionDays}d")
                        }
                        DropdownMenu(expanded = showRetentionMenu, onDismissRequest = { showRetentionMenu = false }) {
                            listOf(7, 14, 30, 60, 90).forEach { days ->
                                DropdownMenuItem(
                                    text = { Text("Auto-purge after $days days") },
                                    onClick = { onChangeRetentionDays(days); showRetentionMenu = false }
                                )
                            }
                        }
                    }
                    if (trashedItems.isNotEmpty() && selectedTab == 0) {
                        TextButton(
                            onClick = { emptyStep1 = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Empty")
                        }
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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Trash (${trashedItems.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History (${deleteHistory.size})") })
            }

            if (selectedTab == 0) {
                if (trashedItems.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Trash bin is empty. Deleted items stay recoverable for $retentionDays days.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(trashedItems, key = { it.id }) { item ->
                            val deletedMs = item.trashedAtEpochMs ?: item.updatedAtEpochMs
                            val purgeAt = deletedMs + retentionDays * 86_400_000L
                            val remainingDays = (((purgeAt - System.currentTimeMillis()) / 86_400_000L) + 1).coerceAtLeast(0L)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CategoryAvatar(item.category, sizeDp = 40)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.primaryTitle, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Deleted ${formatTimestamp(deletedMs)} • $remainingDays day(s) left",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SentinelAmber
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = { onRestore(item) },
                                            modifier = Modifier.weight(1f).testTag("restore_item_${item.id}")
                                        ) {
                                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Restore")
                                        }
                                        Button(
                                            onClick = { permDeleteStep1 = item },
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.weight(1f).testTag("perm_delete_${item.id}")
                                        ) {
                                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Erase Forever")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (deleteHistory.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No deletion history recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(deleteHistory, key = { it.id }) { entry ->
                            val badgeColor = when (entry.deletionType) {
                                DeletionType.RESTORED -> SentinelEmerald
                                DeletionType.TRASHED -> SentinelAmber
                                DeletionType.PERMANENT, DeletionType.AUTO_PURGED -> SentinelCrimson
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = badgeColor)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.itemName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${entry.category.displayName} • ${formatTimestamp(entry.deletedAtEpochMs)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        entry.restoredAtEpochMs?.let { rMs ->
                                            Text("Restored ${formatTimestamp(rMs)}", style = MaterialTheme.typography.labelSmall, color = SentinelEmerald)
                                        }
                                    }
                                    Text(entry.deletionType.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = badgeColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    permDeleteStep1?.let { item ->
        AlertDialog(
            onDismissRequest = { permDeleteStep1 = null },
            title = { Text("Permanent Deletion Is Irreversible") },
            text = { Text("'${item.primaryTitle}' will be cryptographically erased from local storage and cloud sync forever. Continue?") },
            confirmButton = {
                Button(
                    onClick = { permDeleteStep2 = item; permDeleteStep1 = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Proceed to Verification") }
            },
            dismissButton = { TextButton(onClick = { permDeleteStep1 = null }) { Text("Cancel") } }
        )
    }

    permDeleteStep2?.let { item ->
        ReauthVerificationDialog(
            title = "Authorize Permanent Erase",
            description = "Confirm Master Password or Biometrics to erase '${item.primaryTitle}' forever.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = { onPermanentDelete(item); permDeleteStep2 = null },
            onDismiss = { permDeleteStep2 = null }
        )
    }

    if (emptyStep1) {
        AlertDialog(
            onDismissRequest = { emptyStep1 = false },
            title = { Text("Empty All Trash?") },
            text = { Text("All ${trashedItems.size} item(s) in Trash will be permanently erased and cannot be recovered.") },
            confirmButton = {
                Button(
                    onClick = { emptyStep1 = false; emptyStep2 = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { emptyStep1 = false }) { Text("Cancel") } }
        )
    }

    if (emptyStep2) {
        ReauthVerificationDialog(
            title = "Authorize Empty Trash",
            description = "Enter Master Password or Biometrics to permanently erase all Trash items.",
            biometricAllowed = biometricAllowed,
            verifyMasterPassword = verifyMasterPassword,
            onVerified = { onEmptyAllTrash(); emptyStep2 = false },
            onDismiss = { emptyStep2 = false }
        )
    }
}
