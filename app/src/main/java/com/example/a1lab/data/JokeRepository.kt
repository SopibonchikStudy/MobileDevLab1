package com.example.a1lab.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.a1lab.data.network.JokeApi
import com.example.a1lab.data.network.JokeApiClient
import com.example.a1lab.data.network.JokeResponse
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import com.google.gson.Gson
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response

enum class JokeLoadError { NO_INTERNET, EMPTY_RESPONSE, SERVER, UNKNOWN }

data class JokeLoadResult(
    val jokes: List<JokeCard>,
    val usedCache: Boolean = false,
    val error: JokeLoadError? = null
)

interface JokeRepository {
    suspend fun fetchPortion(amount: Int): JokeLoadResult
    suspend fun loadCached(): List<JokeCard>
}

class RemoteJokeRepository(
    context: Context,
    private val api: JokeApi = JokeApiClient.service
) : JokeRepository {
    private val appContext = context.applicationContext
    private val cache = JokeCache(appContext)

    override suspend fun fetchPortion(amount: Int): JokeLoadResult = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext cachedFailure(JokeLoadError.NO_INTERNET)

        try {
            val response = api.getJokes(amount.coerceIn(1, MAX_PORTION_SIZE))
            if (!response.isSuccessful) return@withContext cachedFailure(JokeLoadError.SERVER, response)

            val body = response.body() ?: return@withContext cachedFailure(JokeLoadError.EMPTY_RESPONSE)
            if (body.error) return@withContext cachedFailure(JokeLoadError.SERVER, response)

            val received = body.jokes.orEmpty().mapNotNull(JokeResponse::toJokeCard)
            if (received.isEmpty()) return@withContext cachedFailure(JokeLoadError.EMPTY_RESPONSE)

            cache.save((cache.load() + received).distinctBy(JokeCard::id))
            JokeLoadResult(received)
        } catch (error: IOException) {
            cachedFailure(JokeLoadError.NO_INTERNET)
        } catch (error: Exception) {
            cachedFailure(JokeLoadError.UNKNOWN)
        }
    }

    override suspend fun loadCached(): List<JokeCard> = withContext(Dispatchers.IO) {
        cache.load()
    }

    private fun cachedFailure(
        reason: JokeLoadError,
        response: Response<*>? = null
    ): JokeLoadResult {
        val actualReason = when {
            response?.code() in 500..599 -> JokeLoadError.SERVER
            response != null -> JokeLoadError.SERVER
            else -> reason
        }
        val cached = cache.load()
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
    }
}

private class JokeCache(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): List<JokeCard> = runCatching {
        preferences.getString(CACHE_KEY, null)
            ?.let { gson.fromJson(it, Array<JokeCard>::class.java)?.toList() }
            .orEmpty()
    }.getOrDefault(emptyList())

    fun save(jokes: List<JokeCard>) {
        preferences.edit().putString(CACHE_KEY, gson.toJson(jokes)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "joke_api_cache"
        const val CACHE_KEY = "jokes"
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
