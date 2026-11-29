package com.example.a1lab.data

import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import com.google.gson.Gson
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class JokeCardJsonTest {
    @Test
    fun fileCacheJsonRoundTripKeepsJokes() {
        val expected = listOf(
            JokeCard(
                id = 7,
                category = JokeCategory.PROGRAMMING,
                type = JokeType.TWOPART,
                setup = "Why?",
                punchline = "Because.",
                safe = true,
                language = "en",
                wordCount = 2
            )
        )
        val file = Files.createTempFile("jokes_cache", ".json").toFile()
        try {
            val gson = Gson()
            file.writeText(gson.toJson(expected))
            val restored = gson.fromJson(file.readText(), Array<JokeCard>::class.java).toList()
            assertEquals(expected, restored)
        } finally {
            file.delete()
        }
    }
}
