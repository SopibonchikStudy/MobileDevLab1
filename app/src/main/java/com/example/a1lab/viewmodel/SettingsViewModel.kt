package com.example.a1lab.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.a1lab.data.JokeRepository
import com.example.a1lab.data.storage.BackupState
import com.example.a1lab.data.storage.JokeBackupRepository
import com.example.a1lab.data.storage.SettingsRepository
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.LanguageMode
import com.example.a1lab.domain.PunchlineState
import com.example.a1lab.domain.ThemeMode
import com.example.a1lab.domain.UserProfile
import com.example.a1lab.domain.Validation
import com.example.a1lab.domain.ValidationResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val profile: UserProfile,
    val name: String,
    val age: String,
    val avatar: String,
    val nameError: String? = null,
    val ageError: String? = null,
    val settings: AppSettings,
    val backup: BackupState = BackupState(),
    val isDataOperationRunning: Boolean = false
)

class SettingsViewModel(
    initial: PunchlineState,
    private val settingsRepository: SettingsRepository,
    private val backupRepository: JokeBackupRepository,
    private val jokeRepository: JokeRepository,
    private val requestFileAccess: (() -> Unit) -> Unit = { it() }
) : ViewModel() {
    private var snapshot = initial
    private val mutable = MutableStateFlow(initial.toUiState())
    val state: StateFlow<SettingsUiState> = mutable.asStateFlow()
    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()

    init {
        loadPersistentSettings(initial)
    }

    fun name(value: String) = update { copy(name = value, nameError = null) }
    fun age(value: String) = update { copy(age = value, ageError = null) }
    fun avatar(value: String) = update { copy(avatar = value) }

    fun theme(value: ThemeMode) {
        updateSettings(snapshot.settings.copy(themeMode = value))
        viewModelScope.launch { settingsRepository.saveTheme(value) }
    }

    fun fontScale(value: Float) {
        val scale = value.coerceIn(.85f, 1.3f)
        updateSettings(snapshot.settings.copy(fontScale = scale))
        viewModelScope.launch { settingsRepository.saveFontScale(scale) }
    }

    fun language(value: LanguageMode) {
        updateSettings(snapshot.settings.copy(language = value))
        viewModelScope.launch { settingsRepository.saveLanguage(value) }
    }

    fun backupFileName(value: String) {
        updateSettings(snapshot.settings.copy(backupFileName = value.trim()))
        viewModelScope.launch {
            settingsRepository.saveBackupFileName(value.trim())
            mutable.value = mutable.value.copy(backup = backupRepository.inspect(value.trim()))
        }
    }

    fun saveProfile() {
        val current = mutable.value
        val nameCheck = Validation.name(current.name)
        val ageCheck = Validation.optionalAge(current.age)
        if (nameCheck is ValidationResult.Invalid || ageCheck is ValidationResult.Invalid) {
            update {
                copy(
                    nameError = (nameCheck as? ValidationResult.Invalid)?.message,
                    ageError = (ageCheck as? ValidationResult.Invalid)?.message
                )
            }
            return
        }
        val profile = current.profile.copy(
            displayName = current.name.trim(),
            age = current.age.toIntOrNull(),
            avatar = current.avatar
        )
        snapshot = snapshot.copy(profile = profile)
        update {
            copy(
                profile = profile,
                name = profile.displayName,
                settings = settings.copy(backupFileName = snapshot.settings.backupFileName)
            )
        }
        settingsRepository.saveProfile(profile)
        messages.trySend("Профиль сохранён")
    }

    fun createBackup() {
        requestFileAccess {
            runFileOperation(
                success = "Резервная копия сохранена в Downloads/Punchline",
                failure = "Не удалось создать файл резервной копии"
            ) {
                backupRepository.createBackup(snapshot.jokes, snapshot.settings.backupFileName)
                refreshBackupInfoInternal()
            }
        }
    }

    fun restoreBackup() {
        requestFileAccess {
            runFileOperation(
                success = "Файл восстановлен в Downloads/Punchline",
                failure = "Не удалось восстановить файл резервной копии"
            ) {
                val restored = backupRepository.restore(snapshot.settings.backupFileName)
                    ?: throw IllegalStateException("Резервная копия не найдена")
                jokeRepository.replaceAll(restored)
                snapshot = snapshot.copy(jokes = jokeRepository.getAll())
                update { copy(settings = snapshot.settings) }
                refreshBackupInfoInternal()
            }
        }
    }

    fun deleteBackup() {
        requestFileAccess {
            runFileOperation(
                success = "Внешняя копия удалена, внутренняя сохранена",
                failure = "Не удалось удалить внешний файл"
            ) {
                backupRepository.deleteExternalKeepingInternal(snapshot.settings.backupFileName)
                refreshBackupInfoInternal()
            }
        }
    }

    fun clearCatalog() {
        viewModelScope.launch {
            jokeRepository.clearAll()
            snapshot = snapshot.copy(jokes = emptyList())
            messages.trySend("Коллекция шуток очищена")
        }
    }

    fun snapshot() = snapshot

    private fun PunchlineState.toUiState() = SettingsUiState(
        profile = profile,
        name = profile.displayName,
        age = profile.age?.toString().orEmpty(),
        avatar = profile.avatar,
        settings = settings,
        backup = BackupState()
    )

    private fun update(block: SettingsUiState.() -> SettingsUiState) {
        mutable.value = mutable.value.block()
    }

    private fun loadPersistentSettings(initial: PunchlineState) {
        viewModelScope.launch {
            val stored = settingsRepository.load()
            val loaded = initial.copy(
                profile = initial.profile.copy(
                    displayName = stored.displayName ?: initial.profile.displayName,
                    age = stored.age ?: initial.profile.age,
                    avatar = stored.avatar ?: initial.profile.avatar
                ),
                settings = stored.appSettings
            )
            snapshot = loaded
            mutable.value = loaded.toUiState()
            refreshBackupInfoInternal()
        }
    }

    private suspend fun refreshBackupInfoInternal() {
        mutable.value = mutable.value.copy(
            backup = backupRepository.inspect(snapshot.settings.backupFileName)
        )
    }

    private fun runFileOperation(success: String, failure: String, block: suspend () -> Unit) {
        if (mutable.value.isDataOperationRunning) return
        update { copy(isDataOperationRunning = true) }
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { messages.trySend(success) }
                .onFailure { error ->
                    Log.e("PunchlineStorage", failure, error)
                    messages.trySend(failure)
                }
            update { copy(isDataOperationRunning = false) }
        }
    }

    private fun updateSettings(settings: AppSettings) {
        snapshot = snapshot.copy(settings = settings)
        update { copy(settings = settings) }
    }
}
