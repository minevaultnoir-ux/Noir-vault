package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.VaultSortOption
import com.example.ui.theme.AccentColorPreference
import com.example.ui.theme.FontScalePreference
import com.example.ui.theme.ThemeModePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noirPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "noir_vault_prefs")

enum class AutoLockOption(val label: String, val seconds: Int) {
    IMMEDIATELY("Immediately", 0),
    THIRTY_SECONDS("30 seconds", 30),
    ONE_MINUTE("1 minute", 60),
    TWO_MINUTES("2 minutes", 120),
    FIVE_MINUTES("5 minutes", 300),
    TEN_MINUTES("10 minutes", 600),
    NEVER("Never", -1);

    companion object {
        fun fromSeconds(seconds: Int): AutoLockOption =
            entries.firstOrNull { it.seconds == seconds } ?: TWO_MINUTES
    }
}

enum class ClipboardClearOption(val label: String, val seconds: Int) {
    FIFTEEN_SECONDS("15 seconds", 15),
    THIRTY_SECONDS("30 seconds", 30),
    ONE_MINUTE("1 minute", 60),
    TWO_MINUTES("2 minutes", 120),
    NEVER("Never", 0);

    companion object {
        fun fromSeconds(seconds: Int): ClipboardClearOption =
            entries.firstOrNull { it.seconds == seconds } ?: THIRTY_SECONDS
    }
}

data class UserPreferencesState(
    val themeMode: ThemeModePreference = ThemeModePreference.DARK,
    val accentColor: AccentColorPreference = AccentColorPreference.GOLD,
    val fontScale: FontScalePreference = FontScalePreference.STANDARD,
    val autoLockSeconds: Int = 120,
    val clipboardClearSeconds: Int = 30,
    val biometricEnabled: Boolean = false,
    val screenshotProtection: Boolean = true,
    val hideSensitiveInPreviews: Boolean = true,
    val requireReauthForSensitive: Boolean = true,
    val trashRetentionDays: Int = 30,
    val autoSyncEnabled: Boolean = true,
    val defaultVaultId: String = "personal_default",
    val sortOption: VaultSortOption = VaultSortOption.RECENTLY_MODIFIED,
    val sortAscending: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val failedMasterAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L,
    val notifSecurityAlerts: Boolean = true,
    val notifRecovery: Boolean = true,
    val notifEmergencyAccess: Boolean = true,
    val notifSharedInvites: Boolean = true,
    val notifSharedActivity: Boolean = true,
    val notifSync: Boolean = false,
    val defaultShareViewOnly: Boolean = false,
    val defaultShareAllowCopy: Boolean = true,
    val defaultShareExpiryHours: Int = 24
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val AUTO_LOCK_SEC = intPreferencesKey("auto_lock_seconds")
        val CLIPBOARD_SEC = intPreferencesKey("clipboard_clear_seconds")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val SCREENSHOT_PROT = booleanPreferencesKey("screenshot_protection")
        val HIDE_PREVIEWS = booleanPreferencesKey("hide_sensitive_previews")
        val REAUTH_SENSITIVE = booleanPreferencesKey("require_reauth_sensitive")
        val TRASH_DAYS = intPreferencesKey("trash_retention_days")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync_enabled")
        val DEFAULT_VAULT_ID = stringPreferencesKey("default_vault_id")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ASC = booleanPreferencesKey("sort_ascending")
        val LAST_SYNC = longPreferencesKey("last_sync_epoch_ms")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_master_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until_epoch_ms")
        val NOTIF_SECURITY = booleanPreferencesKey("notif_security")
        val NOTIF_RECOVERY = booleanPreferencesKey("notif_recovery")
        val NOTIF_EMERGENCY = booleanPreferencesKey("notif_emergency")
        val NOTIF_INVITES = booleanPreferencesKey("notif_invites")
        val NOTIF_SHARED_ACT = booleanPreferencesKey("notif_shared_activity")
        val NOTIF_SYNC = booleanPreferencesKey("notif_sync")
        val SHARE_VIEW_ONLY = booleanPreferencesKey("default_share_view_only")
        val SHARE_ALLOW_COPY = booleanPreferencesKey("default_share_allow_copy")
        val SHARE_EXPIRY_HOURS = intPreferencesKey("default_share_expiry_hours")
        val DEVICE_SESSION_ID = stringPreferencesKey("device_session_id")
    }

    val preferences: Flow<UserPreferencesState> = context.noirPrefsDataStore.data.map { prefs ->
        UserPreferencesState(
            themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                ThemeModePreference.entries.firstOrNull { it.name == raw }
            } ?: ThemeModePreference.DARK,
            accentColor = prefs[Keys.ACCENT_COLOR]?.let { raw ->
                AccentColorPreference.entries.firstOrNull { it.name == raw }
            } ?: AccentColorPreference.GOLD,
            fontScale = prefs[Keys.FONT_SCALE]?.let { raw ->
                FontScalePreference.entries.firstOrNull { it.name == raw }
            } ?: FontScalePreference.STANDARD,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SEC] ?: 120,
            clipboardClearSeconds = prefs[Keys.CLIPBOARD_SEC] ?: 30,
            biometricEnabled = prefs[Keys.BIOMETRIC] ?: false,
            screenshotProtection = prefs[Keys.SCREENSHOT_PROT] ?: true,
            hideSensitiveInPreviews = prefs[Keys.HIDE_PREVIEWS] ?: true,
            requireReauthForSensitive = prefs[Keys.REAUTH_SENSITIVE] ?: true,
            trashRetentionDays = prefs[Keys.TRASH_DAYS] ?: 30,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true,
            defaultVaultId = prefs[Keys.DEFAULT_VAULT_ID] ?: "personal_default",
            sortOption = prefs[Keys.SORT_OPTION]?.let { raw ->
                VaultSortOption.entries.firstOrNull { it.name == raw }
            } ?: VaultSortOption.RECENTLY_MODIFIED,
            sortAscending = prefs[Keys.SORT_ASC] ?: false,
            lastSyncEpochMs = prefs[Keys.LAST_SYNC] ?: 0L,
            failedMasterAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilEpochMs = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
            notifSecurityAlerts = prefs[Keys.NOTIF_SECURITY] ?: true,
            notifRecovery = prefs[Keys.NOTIF_RECOVERY] ?: true,
            notifEmergencyAccess = prefs[Keys.NOTIF_EMERGENCY] ?: true,
            notifSharedInvites = prefs[Keys.NOTIF_INVITES] ?: true,
            notifSharedActivity = prefs[Keys.NOTIF_SHARED_ACT] ?: true,
            notifSync = prefs[Keys.NOTIF_SYNC] ?: false,
            defaultShareViewOnly = prefs[Keys.SHARE_VIEW_ONLY] ?: false,
            defaultShareAllowCopy = prefs[Keys.SHARE_ALLOW_COPY] ?: true,
            defaultShareExpiryHours = prefs[Keys.SHARE_EXPIRY_HOURS] ?: 24
        )
    }

    val deviceSessionId: Flow<String?> = context.noirPrefsDataStore.data.map { it[Keys.DEVICE_SESSION_ID] }

    suspend fun setDeviceSessionId(id: String) {
        context.noirPrefsDataStore.edit { it[Keys.DEVICE_SESSION_ID] = id }
    }

    suspend fun setThemeMode(mode: ThemeModePreference) {
        context.noirPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(accent: AccentColorPreference) {
        context.noirPrefsDataStore.edit { it[Keys.ACCENT_COLOR] = accent.name }
    }

    suspend fun setFontScale(scale: FontScalePreference) {
        context.noirPrefsDataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.noirPrefsDataStore.edit { it[Keys.AUTO_LOCK_SEC] = seconds }
    }

    suspend fun setClipboardClearSeconds(seconds: Int) {
        context.noirPrefsDataStore.edit { it[Keys.CLIPBOARD_SEC] = seconds }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.BIOMETRIC] = enabled }
    }

    suspend fun setScreenshotProtection(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.SCREENSHOT_PROT] = enabled }
    }

    suspend fun setHideSensitiveInPreviews(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.HIDE_PREVIEWS] = enabled }
    }

    suspend fun setRequireReauthForSensitive(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.REAUTH_SENSITIVE] = enabled }
    }

    suspend fun setTrashRetentionDays(days: Int) {
        context.noirPrefsDataStore.edit { it[Keys.TRASH_DAYS] = days.coerceIn(1, 365) }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun setDefaultVaultId(vaultId: String) {
        context.noirPrefsDataStore.edit { it[Keys.DEFAULT_VAULT_ID] = vaultId }
    }

    suspend fun setSorting(option: VaultSortOption, ascending: Boolean) {
        context.noirPrefsDataStore.edit {
            it[Keys.SORT_OPTION] = option.name
            it[Keys.SORT_ASC] = ascending
        }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.noirPrefsDataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }

    suspend fun recordFailedAttempt(attempts: Int, lockoutUntilEpochMs: Long) {
        context.noirPrefsDataStore.edit {
            it[Keys.FAILED_ATTEMPTS] = attempts
            it[Keys.LOCKOUT_UNTIL] = lockoutUntilEpochMs
        }
    }

    suspend fun clearFailedAttempts() {
        context.noirPrefsDataStore.edit {
            it[Keys.FAILED_ATTEMPTS] = 0
            it[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setNotificationPref(
        security: Boolean? = null,
        recovery: Boolean? = null,
        emergency: Boolean? = null,
        invites: Boolean? = null,
        sharedActivity: Boolean? = null,
        sync: Boolean? = null
    ) {
        context.noirPrefsDataStore.edit { prefs ->
            security?.let { prefs[Keys.NOTIF_SECURITY] = it }
            recovery?.let { prefs[Keys.NOTIF_RECOVERY] = it }
            emergency?.let { prefs[Keys.NOTIF_EMERGENCY] = it }
            invites?.let { prefs[Keys.NOTIF_INVITES] = it }
            sharedActivity?.let { prefs[Keys.NOTIF_SHARED_ACT] = it }
            sync?.let { prefs[Keys.NOTIF_SYNC] = it }
        }
    }

    suspend fun setDefaultSharingPrefs(viewOnly: Boolean, allowCopy: Boolean, expiryHours: Int) {
        context.noirPrefsDataStore.edit {
            it[Keys.SHARE_VIEW_ONLY] = viewOnly
            it[Keys.SHARE_ALLOW_COPY] = allowCopy
            it[Keys.SHARE_EXPIRY_HOURS] = expiryHours
        }
    }
}
