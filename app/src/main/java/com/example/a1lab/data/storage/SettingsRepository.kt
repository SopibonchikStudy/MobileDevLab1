package com.example.a1lab.data.storage

import android.content.Context
import androidx.core.content.edit
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.LanguageMode
import com.example.a1lab.domain.ThemeMode
import com.example.a1lab.domain.UserProfile
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.punchlineDataStore: DataStore<Preferences> by preferencesDataStore(name = "punchline_settings")

data class StoredSettings(
    val appSettings: AppSettings = AppSettings(),
    val displayName: String? = null,
    val age: Int? = null,
    val avatar: String? = null
)

fun interface BackupFileNameProvider {
    fun read(): String
}

fun interface BackupPermissionGate {
    fun request(callback: () -> Unit)
}

/**
 * Профиль хранится в SharedPreferences, а параметры оформления — в Preferences DataStore.
 * Запись DataStore выполняется корутинами, поэтому методы изменения объявлены suspend.
 */
class SettingsRepository(
    context: Context,
    private val backupFileName: BackupFileNameProvider = BackupFileNameProvider {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BACKUP_FILE_NAME, null)
            ?: AppSettings().backupFileName
    }
) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    suspend fun load(): StoredSettings {
        val dataStoreSettings = loadAppSettings().first()
        return StoredSettings(
            appSettings = dataStoreSettings,
            displayName = preferences.getString(KEY_DISPLAY_NAME, null),
            age = if (preferences.contains(KEY_AGE)) preferences.getInt(KEY_AGE, 0) else null,
            avatar = preferences.getString(KEY_AVATAR, null)
        )
    }

    fun loadAppSettings(): Flow<AppSettings> = appContext.punchlineDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { values ->
            AppSettings(
                themeMode = ThemeMode.entries.getOrNull(values[KEY_THEME] ?: 0) ?: ThemeMode.SYSTEM,
                fontScale = (values[KEY_FONT_SCALE] ?: 1f).coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE),
                language = values[KEY_LANGUAGE]?.let { name ->
                    runCatching { LanguageMode.valueOf(name) }.getOrNull()
                } ?: LanguageMode.SYSTEM,
                backupFileName = backupFileName.read().ifBlank { AppSettings().backupFileName }
            )
        }

    suspend fun current(): AppSettings = loadAppSettings().first()

    suspend fun saveTheme(value: ThemeMode) {
        appContext.punchlineDataStore.edit { it[KEY_THEME] = value.ordinal }
    }

    suspend fun saveFontScale(value: Float) {
        appContext.punchlineDataStore.edit { it[KEY_FONT_SCALE] = value.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE) }
    }

    suspend fun saveLanguage(value: LanguageMode) {
        appContext.punchlineDataStore.edit { it[KEY_LANGUAGE] = value.name }
    }

    fun saveProfile(profile: UserProfile) {
        preferences.edit {
            putString(KEY_DISPLAY_NAME, profile.displayName)
            if (profile.age == null) remove(KEY_AGE) else putInt(KEY_AGE, profile.age)
            putString(KEY_AVATAR, profile.avatar)
        }
    }

    fun saveBackupFileName(fileName: String) {
        preferences.edit { putString(KEY_BACKUP_FILE_NAME, fileName) }
    }

    private companion object {
        const val PREFERENCES_NAME = "punchline_user_settings"
        const val KEY_DISPLAY_NAME = "profile_display_name"
        const val KEY_AGE = "profile_age"
        const val KEY_AVATAR = "profile_avatar"
        const val KEY_BACKUP_FILE_NAME = "backup_file_name"

        val KEY_THEME = intPreferencesKey("theme_mode")
        val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
        val KEY_LANGUAGE = stringPreferencesKey("language")

        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.3f
    }
}
