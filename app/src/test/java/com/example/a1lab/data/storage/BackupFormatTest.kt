package com.example.a1lab.data.storage

import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {
    private val joke = JokeCard(
        id = 42,
        category = JokeCategory.PROGRAMMING,
        type = JokeType.SINGLE,
        setup = "Why do programmers prefer dark mode?",
        punchline = null,
        safe = true,
        language = "en",
        wordCount = 6
    )

    @Test
    fun backupRoundTripKeepsJokeData() {
        val backup = JokeBackupCodec.encode(listOf(joke))
        val restored = JokeBackupCodec.decode(backup.toByteArray())

        assertEquals(listOf(joke), restored)
    }

    @Test
    fun backupFileHasTxtExtensionAndSafeName() {
        assertEquals("nickname.txt", JokeBackupCodec.normalizeFileName("nickname"))
        assertEquals("bad_name.txt", JokeBackupCodec.normalizeFileName("bad/name.txt"))
        assertTrue(JokeBackupCodec.normalizeFileName("..").endsWith(".txt"))
    }
}
