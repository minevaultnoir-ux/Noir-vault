package com.example

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.UserPreferencesState
import com.example.data.repository.VaultLockState
import com.example.domain.model.VaultCategory
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.MasterSetupScreen
import com.example.ui.auth.MasterUnlockScreen
import com.example.ui.auth.RecoveryKeyDisplayDialog
import com.example.ui.auth.signOutUser
import com.example.ui.components.PasswordGeneratorBottomSheet
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ItemDetailContent
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.ItemFormScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharedVaultsScreen
import com.example.ui.screens.SharingAndEmergencyScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.screens.VaultListScreen
import com.example.ui.theme.NoirVaultTheme
import com.example.ui.viewmodel.NoirVaultViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable data object RouteHome
@Serializable data object RouteVault
@Serializable data object RouteFavorites
@Serializable data object RouteSharedVaults
@Serializable data object RouteSettings
@Serializable data class RouteItemDetail(val itemId: String)
@Serializable data class RouteItemForm(val itemId: String? = null, val categoryName: String = VaultCategory.PASSWORDS_LOGINS.name)
@Serializable data object RouteTrash
@Serializable data object RouteSecurityCenter
@Serializable data class RouteSharingEmergency(val preselectItemId: String? = null)

private fun isRunningOnEmulator(): Boolean {
    return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
        Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.startsWith("unknown") ||
        Build.FINGERPRINT.contains("vsoc") ||
        Build.FINGERPRINT.contains("emulator") ||
        Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.HARDWARE.contains("cutf", ignoreCase = true) ||
        Build.HARDWARE.contains("cuttlefish", ignoreCase = true) ||
        Build.HARDWARE.contains("vbox86", ignoreCase = true) ||
        Build.DEVICE.contains("vsoc", ignoreCase = true) ||
        Build.DEVICE.contains("emu64", ignoreCase = true) ||
        Build.DEVICE.contains("emulator", ignoreCase = true) ||
        Build.MODEL.contains("google_sdk", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.MODEL.contains("Cuttlefish", ignoreCase = true) ||
        Build.MODEL.contains("Android SDK", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk_gphone", ignoreCase = true) ||
        Build.PRODUCT.contains("cf_", ignoreCase = true) ||
        Build.PRODUCT.contains("aosp_cf", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk", ignoreCase = true) ||
        Build.PRODUCT.contains("vbox86p", ignoreCase = true) ||
        Build.PRODUCT.contains("emulator", ignoreCase = true) ||
        Build.PRODUCT.contains("simulator", ignoreCase = true) ||
        Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true) ||
        Build.DEVICE.contains("robolectric", ignoreCase = true)
}

class MainActivity : FragmentActivity() {
    private var backgroundedAtMs: Long = 0L

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NoirVaultApplication
        if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
            runCatching { com.google.firebase.FirebaseApp.initializeApp(this) }
        }
        runCatching { com.example.data.sync.VaultSyncWorker.schedulePeriodicSync(applicationContext) }

        setContent {
            val prefs by app.preferencesRepository.preferences.collectAsStateWithLifecycle(initialValue = UserPreferencesState())
            val windowSizeClass = calculateWindowSizeClass(this)
            val isEmulator = remember { isRunningOnEmulator() }

            // Apply FLAG_SECURE on physical devices for screenshot protection, without blacking out
            // virtual streaming emulator displays used for previewing the UI.
            LaunchedEffect(prefs.screenshotProtection, prefs.hideSensitiveInPreviews, isEmulator) {
                if (prefs.screenshotProtection && !isEmulator) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!prefs.hideSensitiveInPreviews)
                }
            }

            NoirVaultTheme(
                themeMode = prefs.themeMode,
                accentPreference = prefs.accentColor,
                fontScalePreference = prefs.fontScale
            ) {
                NoirVaultRoot(
                    app = app,
                    prefs = prefs,
                    isMediumOrExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact,
                    isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded,
                    lastBackgroundedMsProvider = { backgroundedAtMs }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAtMs = System.currentTimeMillis()
    }
}

@Composable
private fun NoirVaultRoot(
    app: NoirVaultApplication,
    prefs: UserPreferencesState,
    isMediumOrExpanded: Boolean,
    isExpanded: Boolean,
    lastBackgroundedMsProvider: () -> Long
) {
    val firebaseReady = remember {
        com.google.firebase.FirebaseApp.getApps(app).isNotEmpty() ||
            runCatching { com.google.firebase.FirebaseApp.initializeApp(app) != null }.getOrDefault(false)
    }
    var currentUser by remember {
        mutableStateOf(if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null)
    }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {
            currentUser = if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        })
    } else {
        key(user.uid) {
            AuthenticatedVaultHost(
                app = app,
                user = user,
                prefs = prefs,
                isMediumOrExpanded = isMediumOrExpanded,
                isExpanded = isExpanded,
                lastBackgroundedMsProvider = lastBackgroundedMsProvider
            )
        }
    }
}

@Composable
private fun AuthenticatedVaultHost(
    app: NoirVaultApplication,
    user: FirebaseUser,
    prefs: UserPreferencesState,
    isMediumOrExpanded: Boolean,
    isExpanded: Boolean,
    lastBackgroundedMsProvider: () -> Long
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: NoirVaultViewModel = viewModel(
        key = user.uid,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NoirVaultViewModel(
                    currentUserId = user.uid,
                    userEmail = user.email.orEmpty(),
                    userDisplayName = user.displayName.orEmpty(),
                    vaultRepo = app.vaultRepository,
                    collabRepo = app.collaborationRepository,
                    prefsRepo = app.preferencesRepository,
                    clipboardManager = app.clipboardManager
                ) as T
            }
        }
    )

    val lockState by vm.lockState.collectAsStateWithLifecycle()
    val recoveryKeyToDisplay by vm.generatedRecoveryKey.collectAsStateWithLifecycle()
    val uiMessage by vm.uiMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val clipboardState by vm.clipboardState.collectAsStateWithLifecycle()

    // Auto-Lock lifecycle check whenever app returns to foreground
    var lastHandledResumeAt by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, prefs.autoLockSeconds) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_START) {
                val bgMs = lastBackgroundedMsProvider()
                if (bgMs > 0L && bgMs != lastHandledResumeAt && prefs.autoLockSeconds >= 0) {
                    val elapsed = System.currentTimeMillis() - bgMs
                    if (elapsed >= prefs.autoLockSeconds * 1000L) {
                        lastHandledResumeAt = bgMs
                        vm.lockVault()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (val state = lockState) {
        VaultLockState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Initializing Noir Vault...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        VaultLockState.NeedsMasterSetup -> {
            MasterSetupScreen(
                userEmail = user.email.orEmpty(),
                isBusy = isBusy,
                errorMessage = uiMessage,
                onSetupComplete = { pw, recEmail, recPhone, bio ->
                    vm.setupMasterPassword(pw, recEmail, recPhone, bio)
                },
                onSignOut = {
                    vm.lockVault()
                    signOutUser(credentialManager, scope)
                }
            )
        }

        is VaultLockState.Locked -> {
            MasterUnlockScreen(
                email = state.email.ifBlank { user.email.orEmpty() },
                hasBiometric = state.hasBiometric,
                isBusy = isBusy,
                errorMessage = uiMessage,
                onUnlockPassword = vm::unlockWithMasterPassword,
                onUnlockBiometric = vm::unlockWithBiometrics,
                onRecoverWithKey = vm::recoverWithRecoveryKey,
                onSignOut = {
                    signOutUser(credentialManager, scope)
                }
            )
        }

        VaultLockState.Unlocked -> {
            UnlockedVaultScaffold(
                vm = vm,
                prefs = prefs,
                isBusy = isBusy,
                isMediumOrExpanded = isMediumOrExpanded,
                isExpanded = isExpanded,
                uiMessage = uiMessage,
                clipboardState = clipboardState,
                onSignOut = {
                    vm.lockVault()
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }

    recoveryKeyToDisplay?.let { key ->
        RecoveryKeyDisplayDialog(
            recoveryKey = key,
            onCopy = { vm.copySensitive("Recovery Key", it) },
            onConfirmedSaved = vm::markRecoveryKeySaved
        )
    }
}

@Composable
private fun UnlockedVaultScaffold(
    vm: NoirVaultViewModel,
    prefs: UserPreferencesState,
    isBusy: Boolean,
    isMediumOrExpanded: Boolean,
    isExpanded: Boolean,
    uiMessage: String?,
    clipboardState: com.example.security.ClipboardCountdownState,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showGeneratorSheet by remember { mutableStateOf(false) }

    val vaultConfig by vm.vaultConfig.collectAsStateWithLifecycle()
    val personalVaults by vm.personalVaults.collectAsStateWithLifecycle()
    val selectedVaultId by vm.selectedVaultId.collectAsStateWithLifecycle()
    val allItems by vm.allPersonalItems.collectAsStateWithLifecycle()
    val filteredItems by vm.filteredPersonalItems.collectAsStateWithLifecycle()
    val favoriteItems by vm.favoriteItems.collectAsStateWithLifecycle()
    val trashedItems by vm.trashedItems.collectAsStateWithLifecycle()
    val filterState by vm.filterState.collectAsStateWithLifecycle()
    val tags by vm.tags.collectAsStateWithLifecycle()
    val deleteHistory by vm.deleteHistory.collectAsStateWithLifecycle()
    val securityAudit by vm.securityAudit.collectAsStateWithLifecycle()
    val securityLogs by vm.securityLogs.collectAsStateWithLifecycle()
    val deviceSessions by vm.deviceSessions.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
    val syncConflicts by vm.syncConflicts.collectAsStateWithLifecycle()

    val sharedVaults by vm.sharedVaults.collectAsStateWithLifecycle()
    val selectedSharedVaultId by vm.selectedSharedVaultId.collectAsStateWithLifecycle()
    val sharedMembers by vm.sharedVaultMembers.collectAsStateWithLifecycle()
    val sharedItems by vm.sharedVaultItems.collectAsStateWithLifecycle()
    val sharedLogs by vm.sharedVaultLogs.collectAsStateWithLifecycle()
    val incomingInvites by vm.incomingInvites.collectAsStateWithLifecycle()

    val ownedShares by vm.ownedShares.collectAsStateWithLifecycle()
    val receivedShares by vm.receivedShares.collectAsStateWithLifecycle()
    val openedShareBundle by vm.openedShareBundle.collectAsStateWithLifecycle()
    val ownedEmergencyGrants by vm.ownedEmergencyGrants.collectAsStateWithLifecycle()
    val incomingEmergencyGrants by vm.incomingEmergencyGrants.collectAsStateWithLifecycle()
    val openedEmergencyBundle by vm.openedEmergencyBundle.collectAsStateWithLifecycle()

    LaunchedEffect(uiMessage) {
        if (uiMessage != null) {
            snackbarHostState.showSnackbar(uiMessage)
            vm.clearMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val showTopLevelNav = currentDest?.let { dest ->
        dest.hasRoute<RouteHome>() || dest.hasRoute<RouteVault>() || dest.hasRoute<RouteFavorites>() ||
            dest.hasRoute<RouteSharedVaults>() || dest.hasRoute<RouteSettings>()
    } ?: true

    val navItems = remember {
        listOf(
            Triple(RouteHome, "Home", Icons.Filled.Home),
            Triple(RouteVault, "Vault", Icons.Filled.Lock),
            Triple(RouteFavorites, "Favorites", Icons.Filled.Star),
            Triple(RouteSharedVaults, "Shared", Icons.Filled.Group),
            Triple(RouteSettings, "Settings", Icons.Filled.Settings)
        )
    }

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo<RouteHome> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showTopLevelNav && !isMediumOrExpanded) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    navItems.forEach { (route, label, icon) ->
                        val selected = currentDest?.hasRoute(route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(route) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("nav_${label.lowercase()}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            if (showTopLevelNav && isMediumOrExpanded) {
                NavigationRail(
                    windowInsets = WindowInsets(0.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    navItems.forEach { (route, label, icon) ->
                        val selected = currentDest?.hasRoute(route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(route) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Global Clipboard Protection Countdown Banner
                if (clipboardState.active) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (clipboardState.remainingSeconds > 0)
                                    "Clipboard (${clipboardState.label}) clears in ${clipboardState.remainingSeconds}s"
                                else
                                    "Warning: '${clipboardState.label}' exposed on clipboard (auto-clear disabled)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = { vm.clipboardManager.clearClipboardNow() }) {
                                Text("Clear Now")
                            }
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteHome,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    composable<RouteHome> {
                        HomeDashboardScreen(
                            userDisplayName = vm.userDisplayName,
                            activeItems = allItems,
                            vaults = personalVaults,
                            selectedVaultId = selectedVaultId,
                            audit = securityAudit,
                            syncStatus = syncStatus,
                            conflicts = syncConflicts,
                            trashedCount = trashedItems.size,
                            onSelectVault = vm::selectVault,
                            onSearchTap = { navigateTopTab(RouteVault) },
                            onAddItem = { cat ->
                                navController.navigate(RouteItemForm(null, (cat ?: VaultCategory.PASSWORDS_LOGINS).name))
                            },
                            onOpenGenerator = { showGeneratorSheet = true },
                            onSyncNow = vm::syncNow,
                            onOpenTrash = { navController.navigate(RouteTrash) },
                            onOpenSecurityCenter = { navController.navigate(RouteSecurityCenter) },
                            onOpenSharingEmergency = { navController.navigate(RouteSharingEmergency()) },
                            onOpenSettings = { navigateTopTab(RouteSettings) },
                            onLockVault = vm::lockVault,
                            onOpenCategory = { cat ->
                                vm.updateFilter { it.copy(category = cat) }
                                navigateTopTab(RouteVault)
                            },
                            onOpenItem = { id -> navController.navigate(RouteItemDetail(id)) },
                            onResolveConflict = vm::resolveConflict
                        )
                    }

                    composable<RouteVault> {
                        VaultListScreen(
                            title = "Vault",
                            items = filteredItems,
                            vaults = personalVaults,
                            selectedVaultId = selectedVaultId,
                            filterState = filterState,
                            sortOption = prefs.sortOption,
                            sortAscending = prefs.sortAscending,
                            tags = tags,
                            isExpandedScreen = isExpanded,
                            favoritesTabMode = false,
                            biometricAllowed = prefs.biometricEnabled,
                            verifyMasterPassword = vm::verifyMasterPassword,
                            onSelectVault = vm::selectVault,
                            onSearchChange = vm::updateSearchQuery,
                            onUpdateFilter = vm::updateFilter,
                            onClearFilters = vm::clearFilters,
                            onChangeSort = vm::setSorting,
                            onToggleFavorite = vm::toggleFavorite,
                            onOpenItem = { id -> navController.navigate(RouteItemDetail(id)) },
                            onAddItem = {
                                val cat = filterState.category ?: VaultCategory.PASSWORDS_LOGINS
                                navController.navigate(RouteItemForm(null, cat.name))
                            },
                            onCreateVault = vm::createPersonalVault,
                            onUpdateVault = vm::updatePersonalVault,
                            onSetVaultLocked = vm::setVaultLocked,
                            onDeleteVault = vm::deletePersonalVault,
                            detailPaneContent = { item ->
                                ItemDetailContent(
                                    item = item,
                                    vaults = personalVaults,
                                    biometricAllowed = prefs.biometricEnabled,
                                    requireReauthForSensitive = prefs.requireReauthForSensitive,
                                    verifyMasterPassword = vm::verifyMasterPassword,
                                    onEdit = { navController.navigate(RouteItemForm(it.id, it.category.name)) },
                                    onDuplicate = vm::duplicateItem,
                                    onMoveVault = vm::moveItemToVault,
                                    onShareItem = { navController.navigate(RouteSharingEmergency(it.id)) },
                                    onMoveToTrash = { vm.moveToTrash(it) },
                                    onCopySensitive = vm::copySensitive
                                )
                            }
                        )
                    }

                    composable<RouteFavorites> {
                        VaultListScreen(
                            title = "Favorites",
                            items = favoriteItems,
                            vaults = personalVaults,
                            selectedVaultId = null,
                            filterState = filterState,
                            sortOption = prefs.sortOption,
                            sortAscending = prefs.sortAscending,
                            tags = tags,
                            isExpandedScreen = isExpanded,
                            favoritesTabMode = true,
                            biometricAllowed = prefs.biometricEnabled,
                            verifyMasterPassword = vm::verifyMasterPassword,
                            onSelectVault = {},
                            onSearchChange = {},
                            onUpdateFilter = {},
                            onClearFilters = {},
                            onChangeSort = vm::setSorting,
                            onToggleFavorite = vm::toggleFavorite,
                            onOpenItem = { id -> navController.navigate(RouteItemDetail(id)) },
                            onAddItem = {},
                            onCreateVault = { _, _, _ -> },
                            onUpdateVault = { _, _, _, _, _ -> },
                            onSetVaultLocked = { _, _ -> },
                            onDeleteVault = {},
                            detailPaneContent = { item ->
                                ItemDetailContent(
                                    item = item,
                                    vaults = personalVaults,
                                    biometricAllowed = prefs.biometricEnabled,
                                    requireReauthForSensitive = prefs.requireReauthForSensitive,
                                    verifyMasterPassword = vm::verifyMasterPassword,
                                    onEdit = { navController.navigate(RouteItemForm(it.id, it.category.name)) },
                                    onDuplicate = vm::duplicateItem,
                                    onMoveVault = vm::moveItemToVault,
                                    onShareItem = { navController.navigate(RouteSharingEmergency(it.id)) },
                                    onMoveToTrash = { vm.moveToTrash(it) },
                                    onCopySensitive = vm::copySensitive
                                )
                            }
                        )
                    }

                    composable<RouteSharedVaults> {
                        SharedVaultsScreen(
                            currentUserId = vm.currentUserId,
                            sharedVaults = sharedVaults,
                            selectedSharedVaultId = selectedSharedVaultId,
                            members = sharedMembers,
                            sharedItems = sharedItems,
                            logs = sharedLogs,
                            incomingInvites = incomingInvites,
                            onSelectSharedVault = vm::selectSharedVault,
                            onCreateSharedVault = vm::createSharedVault,
                            onInviteMember = vm::inviteMemberToSharedVault,
                            onRespondInvite = vm::respondToInvite,
                            onSaveSharedItem = vm::saveSharedItem,
                            onDeleteSharedItem = vm::deleteSharedItem,
                            onUpdateMemberPermissions = vm::updateMemberPermissions,
                            onRevokeOrLeave = vm::revokeOrLeaveSharedVault,
                            onTransferOwnership = vm::transferSharedOwnership,
                            onDeleteSharedVault = vm::deleteSharedVault,
                            onCopySensitive = vm::copySensitive
                        )
                    }

                    composable<RouteSettings> {
                        SettingsScreen(
                            userEmail = vm.userEmail,
                            userDisplayName = vm.userDisplayName,
                            prefs = prefs,
                            vaultConfig = vaultConfig,
                            deviceSessions = deviceSessions,
                            conflictCount = syncConflicts.size,
                            verifyMasterPassword = vm::verifyMasterPassword,
                            onChangeMasterPassword = vm::changeMasterPassword,
                            onRegenerateRecoveryKey = vm::regenerateRecoveryKey,
                            onUpdateRecoveryPrefs = vm::updateRecoveryPreferences,
                            onSetAutoLockSeconds = vm::setAutoLockSeconds,
                            onSetClipboardSeconds = vm::setClipboardClearSeconds,
                            onSetBiometricEnabled = vm::setBiometricEnabled,
                            onSetAutoSync = vm::setAutoSyncEnabled,
                            onSyncNow = vm::syncNow,
                            onRevokeSession = vm::revokeRemoteSession,
                            onSetTrashRetentionDays = vm::setTrashRetentionDays,
                            onSetThemeMode = vm::setThemeMode,
                            onSetAccentColor = vm::setAccentColor,
                            onSetFontScale = vm::setFontScale,
                            onSetNotifPref = vm::setNotificationPref,
                            onSetDefaultSharePrefs = vm::setDefaultSharingPrefs,
                            onSetScreenshotProtection = vm::setScreenshotProtection,
                            onSetHideSensitiveInPreviews = vm::setHideSensitiveInPreviews,
                            onSetRequireReauthForSensitive = vm::setRequireReauthForSensitive,
                            onOpenSecurityCenter = { navController.navigate(RouteSecurityCenter) },
                            onOpenTrash = { navController.navigate(RouteTrash) },
                            onOpenSharingEmergency = { navController.navigate(RouteSharingEmergency()) },
                            onLockVault = vm::lockVault,
                            onSignOut = onSignOut,
                            onWipeAccountAndDelete = { vm.wipeAccountAndDelete(onSignOut) }
                        )
                    }

                    composable<RouteItemDetail> { entry ->
                        val route = entry.toRoute<RouteItemDetail>()
                        val item = allItems.firstOrNull { it.id == route.itemId }
                        ItemDetailScreen(
                            item = item,
                            vaults = personalVaults,
                            biometricAllowed = prefs.biometricEnabled,
                            requireReauthForSensitive = prefs.requireReauthForSensitive,
                            verifyMasterPassword = vm::verifyMasterPassword,
                            onMarkAccessed = vm::markAccessed,
                            onToggleFavorite = vm::toggleFavorite,
                            onEdit = { navController.navigate(RouteItemForm(it.id, it.category.name)) },
                            onDuplicate = vm::duplicateItem,
                            onMoveVault = vm::moveItemToVault,
                            onShareItem = { navController.navigate(RouteSharingEmergency(it.id)) },
                            onMoveToTrash = { target ->
                                vm.moveToTrash(target) { navController.popBackStack() }
                            },
                            onCopySensitive = vm::copySensitive,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteItemForm> { entry ->
                        val route = entry.toRoute<RouteItemForm>()
                        val existing = route.itemId?.let { id -> allItems.firstOrNull { it.id == id } }
                        val initialCat = VaultCategory.fromRaw(route.categoryName)
                        val defaultVaultId = selectedVaultId ?: personalVaults.firstOrNull { it.defaultVault }?.id
                            ?: personalVaults.firstOrNull()?.id ?: "personal_default"

                        ItemFormScreen(
                            existingItem = existing,
                            initialCategory = initialCat,
                            vaults = personalVaults,
                            initialVaultId = defaultVaultId,
                            availableTags = tags,
                            onSave = { id, vaultId, cat, payload, fav ->
                                vm.savePersonalItem(id, vaultId, cat, payload, fav) {
                                    navController.popBackStack()
                                }
                            },
                            onCopyField = vm::copySensitive,
                            onCreateTag = { name -> vm.saveTag(null, name, prefs.accentColor.hexCode) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteTrash> {
                        TrashScreen(
                            trashedItems = trashedItems,
                            deleteHistory = deleteHistory,
                            retentionDays = prefs.trashRetentionDays,
                            biometricAllowed = prefs.biometricEnabled,
                            verifyMasterPassword = vm::verifyMasterPassword,
                            onChangeRetentionDays = vm::setTrashRetentionDays,
                            onRestore = vm::restoreFromTrash,
                            onPermanentDelete = vm::permanentlyDeleteItem,
                            onEmptyAllTrash = vm::emptyAllTrash,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSecurityCenter> {
                        SecurityCenterScreen(
                            audit = securityAudit,
                            allItems = allItems,
                            tags = tags,
                            securityLogs = securityLogs,
                            isBusy = isBusy,
                            onRunBreachScan = vm::runBreachScan,
                            onOpenItem = { id -> navController.navigate(RouteItemDetail(id)) },
                            onMergeDuplicates = { primary, dup ->
                                val mergedTags = (primary.payload.tags + dup.payload.tags).distinct()
                                val mergedFields = (primary.payload.customFields + dup.payload.customFields).distinctBy { it.name to it.value }
                                val mergedNotes = listOf(primary.payload.notes, dup.payload.notes).filter { it.isNotBlank() }.distinct().joinToString("\n---\n")
                                vm.savePersonalItem(
                                    primary.id,
                                    primary.vaultId,
                                    primary.category,
                                    primary.payload.copy(tags = mergedTags, customFields = mergedFields, notes = mergedNotes),
                                    primary.favorite || dup.favorite
                                )
                                vm.moveToTrash(dup)
                            },
                            onDeleteDuplicate = { dup -> vm.moveToTrash(dup) },
                            onSaveTag = vm::saveTag,
                            onDeleteTag = vm::deleteTag,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<RouteSharingEmergency> { entry ->
                        val route = entry.toRoute<RouteSharingEmergency>()
                        SharingAndEmergencyScreen(
                            personalItems = allItems,
                            vaults = personalVaults,
                            ownedShares = ownedShares,
                            receivedShares = receivedShares,
                            openedShareBundle = openedShareBundle,
                            ownedEmergencyGrants = ownedEmergencyGrants,
                            incomingEmergencyGrants = incomingEmergencyGrants,
                            openedEmergencyBundle = openedEmergencyBundle,
                            defaultShareViewOnly = prefs.defaultShareViewOnly,
                            defaultShareAllowCopy = prefs.defaultShareAllowCopy,
                            defaultShareExpiryHours = prefs.defaultShareExpiryHours,
                            initialPreselectedItemId = route.preselectItemId,
                            onCreateShare = { recipient, title, items, att, vo, copy, dl, exp, one, pass ->
                                vm.createSecureShare(recipient, title, items, att, vo, copy, dl, exp, one, pass) {}
                            },
                            onOpenShare = vm::openSecureShare,
                            onCloseOpenedShare = vm::closeOpenedShare,
                            onRevokeShare = vm::revokeSecureShare,
                            onCreateEmergencyGrant = vm::createEmergencyGrant,
                            onRequestEmergency = vm::requestEmergencyAccess,
                            onRespondEmergency = vm::respondEmergencyGrant,
                            onDecryptEmergency = vm::decryptEmergencyGrant,
                            onCloseEmergencyBundle = vm::closeEmergencyBundle,
                            onCopySensitive = vm::copySensitive,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    if (showGeneratorSheet) {
        PasswordGeneratorBottomSheet(
            onDismiss = { showGeneratorSheet = false },
            onCopy = vm::copySensitive
        )
    }
}
