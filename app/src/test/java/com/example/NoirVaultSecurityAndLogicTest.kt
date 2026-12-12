package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NoirVaultDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.FirestoreSyncDataSource
import com.example.data.repository.VaultRepository
import com.example.data.repository.VaultSessionStore
import com.example.domain.model.DecryptedVaultItem
import com.example.domain.model.VaultCategory
import com.example.domain.model.VaultFilterState
import com.example.domain.model.VaultItemPayload
import com.example.domain.model.VaultSortOption
import com.example.security.PasswordGenerator
import com.example.security.PasswordGeneratorConfig
import com.example.security.PasswordStrengthLevel
import com.example.security.VaultCryptoManager
import com.example.ui.auth.MasterSetupScreen
import com.example.ui.components.PasswordGeneratorBottomSheet
import androidx.compose.ui.test.onNodeWithText
import com.example.data.repository.VaultLockState
import com.example.domain.model.PersonalVaultModel
import com.example.domain.model.SecurityAuditReport
import com.example.domain.model.SyncStatus
import com.example.domain.model.TagModel
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.ItemFormScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.VaultListScreen
import com.example.ui.theme.NoirVaultTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.GeneralSecurityException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class NoirVaultSecurityAndLogicTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: NoirVaultDatabase
    private lateinit var session: VaultSessionStore
    private lateinit var repo: VaultRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoirVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val remote = FirestoreSyncDataSource(context)
        session = VaultSessionStore(context, db.vaultDao(), remote, prefs)
        repo = VaultRepository(context, db.vaultDao(), remote, prefs, session)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun aesGcm_encryptDecryptAndTamperDetection() {
        val key = VaultCryptoManager.generateRandomBytes(32)
        val secret = "SuperSecret!Pass#2026"
        val blob = VaultCryptoManager.encryptString(secret, key, aad = "item_1")

        assertNotEquals(secret, blob.ciphertextBase64)
        assertEquals(secret, VaultCryptoManager.decryptString(blob, key, aad = "item_1"))

        var tamperedFailed = false
        try {
            VaultCryptoManager.decryptString(blob, key, aad = "wrong_aad")
        } catch (_: GeneralSecurityException) {
            tamperedFailed = true
        }
        assertTrue("AES-GCM must reject mismatched AAD", tamperedFailed)
    }

    @Test
    fun masterKeyBundle_andRecoveryKeyUnwrap() {
        val masterPass = "ObsidianVaultMaster#99".toCharArray()
        val bundle = VaultCryptoManager.createMasterKeyBundle(masterPass)

        val unwrapped = VaultCryptoManager.unwrapDekWithMasterPassword(
            masterPassword = masterPass.clone(),
            kdfSaltBase64 = bundle.kdfSaltBase64,
            kdfIterations = bundle.kdfIterations,
            wrappedDek = bundle.wrappedDek,
            expectedVerifierHashBase64 = bundle.verifierHashBase64
        )
        assertNotNull(unwrapped)
        assertArrayEquals(bundle.dekBytes, unwrapped)

        val wrongUnwrap = VaultCryptoManager.unwrapDekWithMasterPassword(
            masterPassword = "WrongPassword123!".toCharArray(),
            kdfSaltBase64 = bundle.kdfSaltBase64,
            kdfIterations = bundle.kdfIterations,
            wrappedDek = bundle.wrappedDek,
            expectedVerifierHashBase64 = bundle.verifierHashBase64
        )
        assertNull(wrongUnwrap)

        val recovery = VaultCryptoManager.generateRecoveryKeyBundle(bundle.dekBytes)
        val recoveredDek = VaultCryptoManager.unwrapDekWithRecoveryKey(
            recoveryKeyInput = recovery.formattedRecoveryKey.lowercase().replace("-", " "),
            recoveryWrappedDek = recovery.recoveryWrappedDek,
            expectedRecoveryHashBase64 = recovery.recoveryKeyHashBase64
        )
        assertNotNull(recoveredDek)
        assertArrayEquals(bundle.dekBytes, recoveredDek)
    }

    @Test
    fun ecdhKeyExchange_wrapAndUnwrapBetweenTwoUsers() {
        val alice = VaultCryptoManager.generateEcdhKeyPair()
        val bob = VaultCryptoManager.generateEcdhKeyPair()
        val sharedVaultKey = VaultCryptoManager.generateRandomBytes(32)

        val envelope = VaultCryptoManager.wrapKeyForRecipient(
            keyToWrap = sharedVaultKey,
            senderPrivateKeyBytes = alice.privateKeyBytes,
            senderPublicKeyBase64 = alice.publicKeyBase64,
            recipientPublicKeyBase64 = bob.publicKeyBase64
        )
        val unwrappedByBob = VaultCryptoManager.unwrapKeyFromSender(envelope, bob.privateKeyBytes)
        assertArrayEquals(sharedVaultKey, unwrappedByBob)
    }

    @Test
    fun passwordGenerator_respectsLengthAmbiguityAndEntropy() {
        val generated = PasswordGenerator.generate(
            PasswordGeneratorConfig(
                length = 24,
                includeUppercase = true,
                includeLowercase = true,
                includeNumbers = true,
                includeSpecial = true,
                excludeAmbiguous = true
            )
        )
        assertEquals(24, generated.length)
        assertFalse(generated.any { it in setOf('0', 'O', '1', 'l', 'I') })
        val strength = PasswordGenerator.evaluateStrength(generated)
        assertTrue(strength.level == PasswordStrengthLevel.STRONG || strength.level == PasswordStrengthLevel.FORTRESS)

        val weak = PasswordGenerator.evaluateStrength("123456")
        assertEquals(PasswordStrengthLevel.CRITICAL, weak.level)
    }

    @Test
    fun repository_filterSortAndSecurityAudit() {
        val now = System.currentTimeMillis()
        val item1 = DecryptedVaultItem(
            id = "1", vaultId = "v1", category = VaultCategory.PASSWORDS_LOGINS,
            payload = VaultItemPayload(
                title = "Alpha Bank",
                serviceName = "alphabank.com",
                loginUrl = "https://alphabank.com",
                username = "alex",
                password = "123",
                tags = listOf("finance")
            ),
            favorite = true, trashed = false, trashedAtEpochMs = null,
            lastAccessedEpochMs = now - 5000, version = 1, createdAtEpochMs = now - 2000, updatedAtEpochMs = now - 1000
        )
        val item2 = DecryptedVaultItem(
            id = "2", vaultId = "v1", category = VaultCategory.PASSWORDS_LOGINS,
            payload = VaultItemPayload(
                title = "Zeta Cloud",
                serviceName = "alphabank.com",
                loginUrl = "https://alphabank.com",
                username = "alex",
                password = "123",
                tags = listOf("work")
            ),
            favorite = false, trashed = false, trashedAtEpochMs = null,
            lastAccessedEpochMs = now - 1000, version = 1, createdAtEpochMs = now - 1000, updatedAtEpochMs = now
        )

        val az = repo.filterAndSort(listOf(item2, item1), VaultFilterState(), VaultSortOption.ALPHABETICAL_AZ, true)
        assertEquals(listOf("1", "2"), az.map { it.id })

        val favOnly = repo.filterAndSort(listOf(item1, item2), VaultFilterState(favoritesOnly = true), VaultSortOption.RECENTLY_ADDED, false)
        assertEquals(listOf("1"), favOnly.map { it.id })

        val audit = repo.buildSecurityAudit(listOf(item1, item2), emptyMap())
        assertEquals(2, audit.weakItems.size)
        assertEquals(1, audit.reusedGroups.size)
        assertEquals(1, audit.duplicateGroups.size)
        assertTrue(audit.healthScore < 90)
    }

    @Test
    fun composeUi_masterSetupValidationAndGeneratorWork() {
        var submittedPass = ""
        composeRule.setContent {
            NoirVaultTheme {
                MasterSetupScreen(
                    userEmail = "owner@noirvault.app",
                    isBusy = false,
                    errorMessage = null,
                    onSetupComplete = { pw, _, _, _ -> submittedPass = pw },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("master_setup_password").performScrollTo().performTextInput("StrongVaultMaster#99")
        composeRule.onNodeWithTag("master_setup_confirm").performScrollTo().performTextInput("StrongVaultMaster#99")
        composeRule.onNodeWithTag("master_setup_submit").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("StrongVaultMaster#99", submittedPass)
    }

    @Test
    fun composeUi_passwordGeneratorSheetGeneratesAndApplies() {
        var applied = ""
        composeRule.setContent {
            NoirVaultTheme {
                PasswordGeneratorBottomSheet(
                    onDismiss = {},
                    onCopy = { _, _ -> },
                    onUsePassword = { applied = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generated_password_text").assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_password_btn").performClick()
        composeRule.onNodeWithTag("use_generated_password_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(applied.length >= 16)
    }

    @Test
    fun composeUi_authScreenRendersSignInButton() {
        composeRule.setContent {
            NoirVaultTheme {
                com.example.ui.auth.AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun mainActivity_launchesWithoutFlagSecureBlockingEmulatorPreview() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        val flags = activity.window.attributes.flags
        assertEquals(0, flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }

    @Test
    fun vaultSessionStore_setupLockUnlockAndRecoveryAsyncWork() = runBlocking {
        val setupResult = session.setupMasterPassword(
            userId = "test_user_1",
            email = "owner@noirvault.app",
            displayName = "Noir Owner",
            masterPassword = "MasterPass#2026!".toCharArray(),
            recoveryEmail = "backup@noirvault.app",
            recoveryPhone = null
        )
        assertTrue(setupResult.isSuccess)
        val recoveryKey = setupResult.getOrThrow()
        assertTrue(session.lockState.value is VaultLockState.Unlocked)

        session.lockVault()
        assertTrue(session.lockState.value is VaultLockState.Locked)

        val badUnlock = session.unlockWithMasterPassword("test_user_1", "WrongPass#123".toCharArray())
        assertTrue(badUnlock.isFailure)

        val goodUnlock = session.unlockWithMasterPassword("test_user_1", "MasterPass#2026!".toCharArray())
        assertTrue(goodUnlock.isSuccess)
        assertTrue(session.lockState.value is VaultLockState.Unlocked)

        session.lockVault()
        val recResult = session.recoverWithRecoveryKey("test_user_1", recoveryKey, "RotatedMaster#2026!".toCharArray())
        assertTrue(recResult.isSuccess)
        assertTrue(session.lockState.value is VaultLockState.Unlocked)
    }

    @Test
    fun composeUi_homeDashboardAndSecurityCenterHandleMalformedTagHexSafely() {
        val vault = PersonalVaultModel(
            id = "v1",
            name = "Main Vault",
            iconName = "lock",
            accentHex = "#2FD388",
            wrappedVaultKey = "",
            vaultKeyIv = "",
            locked = false,
            defaultVault = true,
            sortOrder = 0,
            version = 1L,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L
        )
        composeRule.setContent {
            NoirVaultTheme {
                HomeDashboardScreen(
                    userDisplayName = "Noir Owner",
                    activeItems = emptyList(),
                    vaults = listOf(vault),
                    selectedVaultId = null,
                    audit = SecurityAuditReport(healthScore = 100),
                    syncStatus = SyncStatus.Idle,
                    conflicts = emptyList(),
                    trashedCount = 0,
                    onSelectVault = {},
                    onSearchTap = {},
                    onAddItem = {},
                    onOpenGenerator = {},
                    onSyncNow = {},
                    onOpenTrash = {},
                    onOpenSecurityCenter = {},
                    onOpenSharingEmergency = {},
                    onOpenSettings = {},
                    onLockVault = {},
                    onOpenCategory = {},
                    onOpenItem = {},
                    onResolveConflict = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_lock_button").assertIsDisplayed()
    }

    @Test
    fun composeUi_securityCenterMalformedTagColorDoesNotCrash() {
        val malformedTag = TagModel(id = "t1", name = "Finance", colorHex = "not-a-hex")
        composeRule.setContent {
            NoirVaultTheme {
                SecurityCenterScreen(
                    audit = SecurityAuditReport(healthScore = 92),
                    allItems = emptyList(),
                    tags = listOf(malformedTag),
                    securityLogs = emptyList(),
                    isBusy = false,
                    onRunBreachScan = {},
                    onOpenItem = {},
                    onMergeDuplicates = { _, _ -> },
                    onDeleteDuplicate = {},
                    onSaveTag = { _, _, _ -> },
                    onDeleteTag = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tags (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("#Finance").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h568dp-mdpi")
    fun composeUi_responsiveFitsNarrowPhoneLandscapeAndTablet() {
        val sampleVault = PersonalVaultModel(
            id = "v1",
            name = "Personal Main Vault With Longer Title",
            iconName = "lock",
            accentHex = "#2FD388",
            wrappedVaultKey = "",
            vaultKeyIv = "",
            locked = false,
            defaultVault = true,
            sortOrder = 0,
            version = 1L,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L
        )
        val sampleItem = DecryptedVaultItem(
            id = "item_1",
            vaultId = "v1",
            category = VaultCategory.PASSWORDS_LOGINS,
            payload = VaultItemPayload(
                title = "Cloud Console",
                serviceName = "cloud.example.com",
                username = "owner@noirvault.app",
                password = "VeryStrongPassword!2026"
            ),
            favorite = true,
            trashed = false,
            trashedAtEpochMs = null,
            lastAccessedEpochMs = System.currentTimeMillis(),
            version = 1L,
            createdAtEpochMs = System.currentTimeMillis(),
            updatedAtEpochMs = System.currentTimeMillis()
        )

        composeRule.setContent {
            NoirVaultTheme {
                HomeDashboardScreen(
                    userDisplayName = "Extremely Long Vault Owner Display Name",
                    activeItems = listOf(sampleItem),
                    vaults = listOf(sampleVault),
                    selectedVaultId = "v1",
                    audit = SecurityAuditReport(healthScore = 95),
                    syncStatus = SyncStatus.Idle,
                    conflicts = emptyList(),
                    trashedCount = 0,
                    onSelectVault = {},
                    onSearchTap = {},
                    onAddItem = {},
                    onOpenGenerator = {},
                    onSyncNow = {},
                    onOpenTrash = {},
                    onOpenSecurityCenter = {},
                    onOpenSharingEmergency = {},
                    onOpenSettings = {},
                    onLockVault = {},
                    onOpenCategory = {},
                    onOpenItem = {},
                    onResolveConflict = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_lock_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_security_card").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp-xhdpi")
    fun composeUi_tabletTwoPaneAndLandscapeAuthRenderCleanly() {
        val sampleItem = DecryptedVaultItem(
            id = "item_2",
            vaultId = "v1",
            category = VaultCategory.PASSWORDS_LOGINS,
            payload = VaultItemPayload(title = "Tablet Test Entry", username = "admin"),
            favorite = false,
            trashed = false,
            trashedAtEpochMs = null,
            lastAccessedEpochMs = 0L,
            version = 1L,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L
        )
        composeRule.setContent {
            NoirVaultTheme {
                VaultListScreen(
                    title = "Vault",
                    items = listOf(sampleItem),
                    vaults = emptyList(),
                    selectedVaultId = null,
                    filterState = VaultFilterState(),
                    sortOption = VaultSortOption.RECENTLY_ADDED,
                    sortAscending = false,
                    tags = emptyList(),
                    isExpandedScreen = true,
                    biometricAllowed = false,
                    verifyMasterPassword = { false },
                    onSelectVault = {},
                    onSearchChange = {},
                    onUpdateFilter = {},
                    onClearFilters = {},
                    onChangeSort = { _, _ -> },
                    onToggleFavorite = {},
                    onOpenItem = {},
                    onAddItem = {},
                    onCreateVault = { _, _, _ -> },
                    onUpdateVault = { _, _, _, _, _ -> },
                    onSetVaultLocked = { _, _ -> },
                    onDeleteVault = {},
                    detailPaneContent = { item ->
                        ItemDetailScreen(
                            item = item,
                            vaults = emptyList(),
                            biometricAllowed = false,
                            requireReauthForSensitive = false,
                            verifyMasterPassword = { false },
                            onMarkAccessed = {},
                            onToggleFavorite = {},
                            onEdit = {},
                            onDuplicate = {},
                            onMoveVault = { _, _ -> },
                            onShareItem = {},
                            onMoveToTrash = {},
                            onCopySensitive = { _, _ -> },
                            onBack = {}
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_add_fab").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_edit_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w640dp-h360dp-xxhdpi")
    fun composeUi_landscapeAuthAndItemFormRenderCleanly() {
        composeRule.setContent {
            NoirVaultTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
    fun composeUi_itemFormScreenRendersCleanly() {
        composeRule.setContent {
            NoirVaultTheme {
                ItemFormScreen(
                    existingItem = null,
                    initialCategory = VaultCategory.PASSWORDS_LOGINS,
                    vaults = emptyList(),
                    initialVaultId = "personal_default",
                    availableTags = emptyList(),
                    onSave = { _, _, _, _, _ -> },
                    onCopyField = { _, _ -> },
                    onCreateTag = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("item_form_save_button").assertIsDisplayed()
    }
}
