package com.example.a1lab.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.a1lab.data.network.JokeApi
import com.example.a1lab.data.network.JokeApiClient
import com.example.a1lab.data.network.JokeResponse
import com.example.a1lab.data.storage.room.RoomJokeRepository
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.Response

enum class JokeLoadError { NO_INTERNET, EMPTY_RESPONSE, SERVER, UNKNOWN }

data class JokeLoadResult(
    val jokes: List<JokeCard>,
    val usedCache: Boolean = false,
    val error: JokeLoadError? = null
)

interface JokeRepository {
    val jokes: Flow<List<JokeCard>>

    suspend fun getAll(): List<JokeCard>
    suspend fun fetchPortion(amount: Int, pageIndex: Int): JokeLoadResult
    suspend fun replaceAll(jokes: List<JokeCard>)
    suspend fun clearAll()
}

class RemoteJokeRepository(
    context: Context,
    private val api: JokeApi = JokeApiClient.service,
    private val room: RoomJokeRepository
) : JokeRepository {
    private val appContext = context.applicationContext

    init {
        appContext.deleteSharedPreferences(LEGACY_CACHE_PREFERENCES)
    }

    override val jokes: Flow<List<JokeCard>> = room.observeAll()

    override suspend fun getAll(): List<JokeCard> = withContext(Dispatchers.IO) { room.getAll() }

    override suspend fun fetchPortion(amount: Int, pageIndex: Int): JokeLoadResult = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext cachedFailure(JokeLoadError.NO_INTERNET)

        try {
            val portionSize = amount.coerceIn(1, MAX_PORTION_SIZE)
            val startId = pageIndex.coerceAtLeast(0) * portionSize
            val idRange = "$startId-${startId + portionSize - 1}"
            val response = api.getJokes(portionSize, idRange)
            if (!response.isSuccessful) return@withContext cachedFailure(JokeLoadError.SERVER, response)

            val body = response.body() ?: return@withContext cachedFailure(JokeLoadError.EMPTY_RESPONSE)
            if (body.error) return@withContext cachedFailure(JokeLoadError.SERVER, response)

            val received = body.jokes.orEmpty().mapNotNull(JokeResponse::toJokeCard)
            if (received.isEmpty()) return@withContext cachedFailure(JokeLoadError.EMPTY_RESPONSE)

            room.insertAll(received)
            JokeLoadResult(received)
        } catch (error: IOException) {
            cachedFailure(JokeLoadError.NO_INTERNET)
        } catch (error: Exception) {
            cachedFailure(JokeLoadError.UNKNOWN)
        }
    }

    override suspend fun replaceAll(jokes: List<JokeCard>) = withContext(Dispatchers.IO) {
        room.replaceAll(jokes)
    }

    override suspend fun clearAll() = withContext(Dispatchers.IO) {
        room.clear()
    }

    private suspend fun cachedFailure(
        reason: JokeLoadError,
        response: Response<*>? = null
    ): JokeLoadResult {
        val actualReason = when {
            response?.code() in 500..599 -> JokeLoadError.SERVER
            response != null -> JokeLoadError.SERVER
            else -> reason
        }
        val cached = room.getAll()
        return JokeLoadResult(
            jokes = cached,
            usedCache = cached.isNotEmpty(),
            error = actualReason
        )
    }

    private fun isOnline(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private companion object {
        const val MAX_PORTION_SIZE = 10
        const val LEGACY_CACHE_PREFERENCES = "joke_api_cache"
    }
}

internal fun JokeResponse.toJokeCard(): JokeCard? {
    val jokeId = id ?: return null
    val isSingle = type == "single"
    val text = if (isSingle) joke else setup
    if (text.isNullOrBlank()) return null

    return JokeCard(
        id = jokeId,
        category = category.toJokeCategory(),
        type = if (isSingle) JokeType.SINGLE else JokeType.TWOPART,
        setup = text,
        punchline = if (isSingle) null else delivery,
        safe = safe ?: true,
        language = language ?: "en",
        wordCount = "$text ${delivery.orEmpty()}".split(Regex("\\s+")).count(String::isNotBlank)
    )
}

private fun String?.toJokeCategory(): JokeCategory = when (this?.lowercase()) {
    "programming" -> JokeCategory.PROGRAMMING
    "misc" -> JokeCategory.MISC
    "dark" -> JokeCategory.DARK
    "pun" -> JokeCategory.PUN
    "spooky" -> JokeCategory.SPOOKY
    "christmas" -> JokeCategory.CHRISTMAS
    else -> JokeCategory.UNKNOWN
}
