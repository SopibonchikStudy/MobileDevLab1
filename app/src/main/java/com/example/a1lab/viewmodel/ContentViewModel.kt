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
    private var initialRoomCheckCompleted = false
    private var lastRequestedPage = -1

    init {
        observeDatabase()
    }

    private fun observeDatabase() {
        mutable.value = mutable.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            repository.jokes.collect { jokes ->
                snapshot = snapshot.copy(jokes = jokes)
                mutable.value = mutable.value.copy(jokes = jokes)
                if (!initialRoomCheckCompleted) {
                    initialRoomCheckCompleted = true
                    if (jokes.isEmpty()) requestPortion(0, "Загружена первая порция шуток")
                    else mutable.value = mutable.value.copy(isLoading = false)
                }
            }
        }
    }

    fun refresh() {
        if (mutable.value.isLoading) return
        mutable.value = mutable.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            requestPortion(lastRequestedPage.coerceAtLeast(0), "Список обновлён из сети")
        }
    }

    fun loadNextPage() {
        if (mutable.value.isLoading) return
        mutable.value = mutable.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val nextPage = maxOf(
                lastRequestedPage + 1,
                mutable.value.jokes.maxOfOrNull { it.id / PAGE_SIZE + 1 } ?: 0
            )
            requestPortion(nextPage, "Загружена новая порция шуток")
        }
    }

    private suspend fun requestPortion(pageIndex: Int, successMessage: String) {
        val result = repository.fetchPortion(PAGE_SIZE, pageIndex)

        if (result.jokes.isNotEmpty() && result.error == null) {
            lastRequestedPage = pageIndex
            mutable.value = mutable.value.copy(isLoading = false, isOffline = false, error = null)
            messages.trySend(successMessage)
        } else if (result.usedCache) {
            mutable.value = mutable.value.copy(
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

    fun replaceState(updated: PunchlineState) {
        val currentJokes = mutable.value.jokes
        val merged = updated.copy(jokes = currentJokes)
        if (merged == snapshot) return
        snapshot = merged
        mutable.value = merged.toUiState().copy(
            isLoading = mutable.value.isLoading,
            isOffline = mutable.value.isOffline,
            error = mutable.value.error
        )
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
