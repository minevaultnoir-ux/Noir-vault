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
import com.example.ui.theme.NoirVaultTheme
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
    private lateinit var repo: VaultRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoirVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = UserPreferencesRepository(context)
        val remote = FirestoreSyncDataSource(context)
        val session = VaultSessionStore(context, db.vaultDao(), remote, prefs)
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
}
