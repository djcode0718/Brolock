package com.tableguard.app.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class TableMode {
    MANUAL,
    RANDOM
}

@Immutable
data class AdminSettings(
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val tableSelectionMode: TableMode = TableMode.MANUAL,
    val manualTables: Set<Int> = setOf(3),
    val randomTableCount: Int = 1,
    val timeLimitEnabled: Boolean = false,
    val timeLimitSeconds: Int = 45,
    val unblockDurationMinutes: Int = 0, // 0 = Unlimited for active slot
    val settingsGuardEnabled: Boolean = true,
    val lastTamperBypassUntilMs: Long = 0L
) {
    val isPasswordSet: Boolean
        get() = passwordHash.isNotEmpty() && passwordSalt.isNotEmpty()

    companion object {
        val ALLOWED_TABLES: IntRange = 3..9
        val ALLOWED_RANDOM_COUNT: IntRange = 1..7
        val TIME_LIMIT_PRESETS: List<Int> = listOf(20, 30, 45, 60, 90)
        val UNBLOCK_DURATION_PRESETS: List<Int> = listOf(0, 15, 30, 45, 60)
    }
}

private val Context.adminSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tableguard_admin_settings"
)

class AdminSettingsStore(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.adminSettingsDataStore)

    val settingsFlow: Flow<AdminSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[KEY_TABLE_MODE] ?: TableMode.MANUAL.name
            val mode = TableMode.entries.firstOrNull { it.name == modeName } ?: TableMode.MANUAL

            val parsedManualTables = prefs[KEY_MANUAL_TABLES]
                ?.mapNotNull { it.toIntOrNull() }
                ?.filter { it in AdminSettings.ALLOWED_TABLES }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(3)

            AdminSettings(
                passwordHash = prefs[KEY_PASSWORD_HASH] ?: "",
                passwordSalt = prefs[KEY_PASSWORD_SALT] ?: "",
                tableSelectionMode = mode,
                manualTables = parsedManualTables,
                randomTableCount = (prefs[KEY_RANDOM_TABLE_COUNT] ?: 1)
                    .coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT),
                timeLimitEnabled = prefs[KEY_TIME_LIMIT_ENABLED] ?: false,
                timeLimitSeconds = (prefs[KEY_TIME_LIMIT_SECONDS] ?: 45).coerceIn(10, 300),
                unblockDurationMinutes = (prefs[KEY_UNBLOCK_DURATION_MINUTES] ?: 0).coerceAtLeast(0),
                settingsGuardEnabled = prefs[KEY_SETTINGS_GUARD_ENABLED] ?: true,
                lastTamperBypassUntilMs = prefs[KEY_LAST_TAMPER_BYPASS_UNTIL_MS] ?: 0L
            )
        }

    suspend fun setPasswordHash(hash: String, salt: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PASSWORD_HASH] = hash
            prefs[KEY_PASSWORD_SALT] = salt
        }
    }

    suspend fun setTableSelectionMode(mode: TableMode) {
        dataStore.edit { prefs ->
            prefs[KEY_TABLE_MODE] = mode.name
        }
    }

    suspend fun setManualTables(tables: Set<Int>) {
        val valid = tables.filter { it in AdminSettings.ALLOWED_TABLES }.toSet()
        if (valid.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[KEY_MANUAL_TABLES] = valid.map { it.toString() }.toSet()
        }
    }

    suspend fun setRandomTableCount(count: Int) {
        val clamped = count.coerceIn(AdminSettings.ALLOWED_RANDOM_COUNT)
        dataStore.edit { prefs ->
            prefs[KEY_RANDOM_TABLE_COUNT] = clamped
        }
    }

    suspend fun setTimeLimit(enabled: Boolean, seconds: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_TIME_LIMIT_ENABLED] = enabled
            prefs[KEY_TIME_LIMIT_SECONDS] = seconds.coerceIn(10, 300)
        }
    }

    suspend fun setUnblockDurationMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_UNBLOCK_DURATION_MINUTES] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setSettingsGuardEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SETTINGS_GUARD_ENABLED] = enabled
        }
    }

    suspend fun setLastTamperBypassUntilMs(untilMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_TAMPER_BYPASS_UNTIL_MS] = untilMs
        }
    }

    private companion object {
        val KEY_PASSWORD_HASH = stringPreferencesKey("password_hash")
        val KEY_PASSWORD_SALT = stringPreferencesKey("password_salt")
        val KEY_TABLE_MODE = stringPreferencesKey("table_selection_mode")
        val KEY_MANUAL_TABLES = stringSetPreferencesKey("manual_tables")
        val KEY_RANDOM_TABLE_COUNT = intPreferencesKey("random_table_count")
        val KEY_TIME_LIMIT_ENABLED = booleanPreferencesKey("time_limit_enabled")
        val KEY_TIME_LIMIT_SECONDS = intPreferencesKey("time_limit_seconds")
        val KEY_UNBLOCK_DURATION_MINUTES = intPreferencesKey("unblock_duration_minutes")
        val KEY_SETTINGS_GUARD_ENABLED = booleanPreferencesKey("settings_guard_enabled")
        val KEY_LAST_TAMPER_BYPASS_UNTIL_MS = longPreferencesKey("last_tamper_bypass_until_ms")
    }
}
