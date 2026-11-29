package com.example.a1lab.data.storage

import com.example.a1lab.domain.JokeCard
import com.google.gson.Gson

/** Чистый кодек формата .txt отделён от Android API и проверяется unit-тестами. */
object JokeBackupCodec {
    private val gson = Gson()

    fun encode(jokes: List<JokeCard>): String = buildString {
        appendLine("Punchline backup")
        appendLine("created=${System.currentTimeMillis()}")
        appendLine("count=${jokes.size}")
        appendLine("data:")
        append(gson.toJson(jokes))
        appendLine()
    }

    fun decode(bytes: ByteArray): List<JokeCard> {
        val text = bytes.toString(Charsets.UTF_8)
        val payload = text.substringAfter("data:", "").trim()
        require(payload.isNotBlank()) { "Backup payload is missing" }
        return gson.fromJson(payload, Array<JokeCard>::class.java)?.toList().orEmpty()
    }

    fun normalizeFileName(requestedName: String): String {
        val safe = requestedName.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace("..", "_")
            .ifBlank { DEFAULT_FILE_NAME }
        return if (safe.endsWith(".txt", ignoreCase = true)) safe else "$safe.txt"
    }

    const val DEFAULT_FILE_NAME = "punchline_backup.txt"
}
