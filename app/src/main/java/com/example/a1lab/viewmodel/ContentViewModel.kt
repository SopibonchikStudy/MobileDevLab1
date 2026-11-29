package com.example.a1lab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.a1lab.data.JokeLoadError
import com.example.a1lab.data.JokeRepository
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.PunchlineState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class ContentUiState(
    val userName: String = "",
    val avatar: String = "smile",
    val jokes: List<JokeCard> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val error: JokeLoadError? = null
)

class ContentViewModel(
    initial: PunchlineState,
    private val repository: JokeRepository
) : ViewModel() {
    private var snapshot = initial
    private val mutable = MutableStateFlow(initial.toUiState())
    val state: StateFlow<ContentUiState> = mutable.asStateFlow()
    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()

    init {
        loadStartupPortion()
    }

    private fun loadStartupPortion() {
        if (mutable.value.isLoading) return
        mutable.value = mutable.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val cached = repository.loadCached()
            if (cached.isNotEmpty()) {
                snapshot = snapshot.copy(jokes = cached)
                mutable.value = snapshot.toUiState().copy(isLoading = true)
            }
            requestPortion()
        }
    }

    fun loadNextPage() {
        if (mutable.value.isLoading) return
        mutable.value = mutable.value.copy(isLoading = true, error = null)
        viewModelScope.launch { requestPortion() }
    }

    private suspend fun requestPortion() {
        val result = repository.fetchPortion(PAGE_SIZE)

        if (result.jokes.isNotEmpty() && result.error == null) {
            val merged = (snapshot.jokes + result.jokes).distinctBy(JokeCard::id)
            snapshot = snapshot.copy(jokes = merged)
            mutable.value = snapshot.toUiState()
            messages.trySend("Загружена новая порция шуток")
        } else if (result.usedCache) {
            if (snapshot.jokes.isEmpty()) snapshot = snapshot.copy(jokes = result.jokes)
            mutable.value = snapshot.toUiState().copy(
                isLoading = false,
                isOffline = result.error == JokeLoadError.NO_INTERNET,
                error = result.error
            )
            messages.trySend(
                if (result.error == JokeLoadError.NO_INTERNET) {
                    "Нет соединения. Показаны сохранённые шутки"
                } else {
                    "Сервер недоступен. Показаны сохранённые шутки"
                }
            )
        } else {
            mutable.value = mutable.value.copy(
                isLoading = false,
                isOffline = result.error == JokeLoadError.NO_INTERNET,
                error = result.error
            )
        }
    }

    fun restoreBackup(): Boolean {
        val restored = snapshot.backup ?: return false
        snapshot = snapshot.copy(jokes = restored)
        mutable.value = snapshot.toUiState().copy(error = null, isOffline = false)
        messages.trySend("Шутки восстановлены")
        return true
    }

    fun replaceState(updated: PunchlineState) {
        snapshot = updated
        mutable.value = updated.toUiState()
    }

    fun snapshot() = snapshot

    private fun PunchlineState.toUiState() = ContentUiState(
        userName = profile.displayName,
        avatar = profile.avatar,
        jokes = jokes,
        settings = settings
    )

    private companion object {
        const val PAGE_SIZE = 10
    }
}
