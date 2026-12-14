package com.example.a1lab

import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import com.example.a1lab.domain.LanguageMode
import com.example.a1lab.domain.PunchlineState
import com.example.a1lab.domain.ThemeMode
import com.example.a1lab.domain.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class PunchlineStateUnitTest {

    @Test
    fun newState_containsInitialProfileAndSettings() {
        val state = PunchlineState(
            profile = UserProfile("alice", "Alice", 21),
            settings = AppSettings(),
            jokes = emptyList()
        )

        assertEquals("alice", state.profile.login)
        assertEquals("Alice", state.profile.displayName)
        assertEquals(ThemeMode.SYSTEM, state.settings.themeMode)
        assertEquals(0, state.jokes.size)
    }

    @Test
    fun copy_changesProfileAndSettingsWithoutMutatingOriginalState() {
        val initial = PunchlineState(
            profile = UserProfile("alice", "Alice", 21),
            settings = AppSettings(),
            jokes = emptyList()
        )
        val updatedProfile = initial.copy(
            profile = initial.profile.copy(displayName = "Alice Cooper", age = 22)
        )
        val updatedSettings = initial.copy(
            settings = initial.settings.copy(
                themeMode = ThemeMode.DARK,
                fontScale = 1.2f,
                language = LanguageMode.EN
            )
        )

        assertEquals("Alice Cooper", updatedProfile.profile.displayName)
        assertEquals(22, updatedProfile.profile.age)
        assertEquals(ThemeMode.DARK, updatedSettings.settings.themeMode)
        assertEquals(LanguageMode.EN, updatedSettings.settings.language)
        assertEquals("Alice", initial.profile.displayName)
        assertEquals(ThemeMode.SYSTEM, initial.settings.themeMode)
    }

    @Test
    fun copy_replacesJokesAndPreservesProfileAndSettings() {
        val joke = JokeCard(
            id = 15,
            category = JokeCategory.PROGRAMMING,
            type = JokeType.TWOPART,
            setup = "Why do programmers prefer dark mode?",
            punchline = "Because light attracts bugs.",
            safe = true,
            language = "en",
            wordCount = 11
        )
        val state = PunchlineState(
            profile = UserProfile("alice", "Alice"),
            settings = AppSettings(themeMode = ThemeMode.DARK),
            jokes = emptyList()
        )

        val updated = state.copy(jokes = listOf(joke))

        assertEquals(1, updated.jokes.size)
        assertEquals(joke, updated.jokes.single())
        assertEquals("Alice", updated.profile.displayName)
        assertEquals(ThemeMode.DARK, updated.settings.themeMode)
        assertEquals(0, state.jokes.size)
    }
}
