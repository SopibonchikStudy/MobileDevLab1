package com.example.a1lab

import com.example.a1lab.domain.AppSettings
import com.example.a1lab.data.storage.JokeBackupCodec
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import com.example.a1lab.domain.LanguageMode
import com.example.a1lab.domain.PasswordVerifier
import com.example.a1lab.domain.PunchlineState
import com.example.a1lab.domain.ThemeMode
import com.example.a1lab.domain.UserProfile
import com.example.a1lab.domain.Validation
import com.example.a1lab.domain.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainUnitTest {

    @Test
    fun loginValidation_acceptsLoginAndEmailButRejectsMalformedEmail() {
        assertEquals(ValidationResult.Valid, Validation.login("standup_42"))
        assertEquals(ValidationResult.Valid, Validation.login("user@example.com"))
        assertTrue(Validation.login("user@invalid") is ValidationResult.Invalid)
    }

    @Test
    fun registrationValidation_rejectsShortPasswordAndMismatchedConfirmation() {
        assertTrue(Validation.password("12345".toCharArray()) is ValidationResult.Invalid)
        assertEquals(
            ValidationResult.Valid,
            Validation.password("secret1".toCharArray())
        )
        assertTrue(
            Validation.confirmation(
                "secret1".toCharArray(),
                "secret2".toCharArray()
            ) is ValidationResult.Invalid
        )
    }

    @Test
    fun passwordVerifier_acceptsOnlyOriginalPasswordAndUsesDifferentSalts() {
        val password = "correct horse".toCharArray()
        val first = PasswordVerifier.register(password)
        val second = PasswordVerifier.register(password)

        assertTrue(PasswordVerifier.matches("correct horse".toCharArray(), first))
        assertFalse(PasswordVerifier.matches("wrong horse".toCharArray(), first))
        assertNotEquals(first.saltHex, second.saltHex)
        assertFalse(PasswordVerifier.matches(password, first.copy(hashHex = "invalid")))
    }

    @Test
    fun punchlineState_changesProfileSettingsAndJokesIndependently() {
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

        assertEquals("Alice", initial.profile.displayName)
        assertEquals("Alice Cooper", updatedProfile.profile.displayName)
        assertEquals(ThemeMode.DARK, updatedSettings.settings.themeMode)
        assertEquals(1f, initial.settings.fontScale)
    }

    @Test
    fun jokeBackupCodec_roundTripsCardsAndNormalizesUnsafeFileName() {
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

        val restored = JokeBackupCodec.decode(
            JokeBackupCodec.encode(listOf(joke)).toByteArray()
        )

        assertEquals(listOf(joke), restored)
        assertEquals("backup_15.txt", JokeBackupCodec.normalizeFileName("backup/15"))
        assertEquals("backup.txt", JokeBackupCodec.normalizeFileName("backup.txt"))
    }
}
