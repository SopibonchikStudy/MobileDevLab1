package com.example.a1lab

import com.example.a1lab.domain.PasswordVerifier
import com.example.a1lab.domain.Validation
import com.example.a1lab.domain.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FunctionUnitTest {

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
}
