package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kuriPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "temple_kuri_prefs")

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"),
    ML("ml", "മലയാളം")
}

enum class ThemePreference(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark")
}

data class UserPrefsState(
    val language: AppLanguage = AppLanguage.EN,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val largeText: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val biometricEnabled: Boolean = false,
    val seenWelcome: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME = stringPreferencesKey("app_theme")
        val LARGE_TEXT = booleanPreferencesKey("large_text_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val SEEN_WELCOME = booleanPreferencesKey("seen_welcome")
    }

    val prefsFlow: Flow<UserPrefsState> = context.kuriPrefsDataStore.data.map { prefs ->
        UserPrefsState(
            language = if (prefs[Keys.LANGUAGE] == AppLanguage.ML.code) AppLanguage.ML else AppLanguage.EN,
            theme = ThemePreference.entries.firstOrNull { it.code == prefs[Keys.THEME] } ?: ThemePreference.SYSTEM,
            largeText = prefs[Keys.LARGE_TEXT] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            seenWelcome = prefs[Keys.SEEN_WELCOME] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.kuriPrefsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.kuriPrefsDataStore.edit { it[Keys.THEME] = theme.code }
    }

    suspend fun setLargeText(enabled: Boolean) {
        context.kuriPrefsDataStore.edit { it[Keys.LARGE_TEXT] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.kuriPrefsDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.kuriPrefsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setSeenWelcome(seen: Boolean) {
        context.kuriPrefsDataStore.edit { it[Keys.SEEN_WELCOME] = seen }
    }
}
