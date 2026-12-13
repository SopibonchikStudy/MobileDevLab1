package com.example.a1lab

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.ui.PunchlineTheme
import com.example.a1lab.ui.RegistrationFragment
import com.example.a1lab.viewmodel.RegistrationViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RegistrationScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun registrationPage_withoutInput_displaysRequiredFieldErrors() {
        val model = RegistrationViewModel()
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                RegistrationFragment(model = model, onBack = {}, onRegistered = {})
            }
        }

        composeRule.onNodeWithText("Новый стендапер").assertIsDisplayed()
        composeRule.onNodeWithText("Отображаемое имя").assertIsDisplayed()
        composeRule.onNodeWithText("Зарегистрироваться").performClick()
        composeRule.onNodeWithText("Укажите имя длиной от 2 до 40 символов").assertIsDisplayed()
        composeRule.onNodeWithText("Введите корректный логин или e-mail").assertIsDisplayed()
        composeRule.onNodeWithText("Пароль должен содержать от 6 до 64 символов").assertIsDisplayed()
    }

    @Test
    fun registrationPage_withPartialInput_showsOnlyMissingRequiredFields() {
        val model = RegistrationViewModel()
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                RegistrationFragment(model = model, onBack = {}, onRegistered = {})
            }
        }

        composeRule.onNodeWithText("Отображаемое имя").performTextInput("Алиса")
        composeRule.onNodeWithText("Зарегистрироваться").performClick()
        composeRule.onNodeWithText("Алиса").assertIsDisplayed()
        composeRule.onNodeWithText("Введите корректный логин или e-mail").assertIsDisplayed()
        composeRule.onNodeWithText("Пароль должен содержать от 6 до 64 символов").assertIsDisplayed()
    }

    @Test
    fun registrationPage_withMalformedEmail_showsValidationError() {
        val model = RegistrationViewModel()
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                RegistrationFragment(model = model, onBack = {}, onRegistered = {})
            }
        }

        composeRule.onNodeWithText("Отображаемое имя").performTextInput("Алиса")
        composeRule.onNodeWithText("Логин или e-mail").performTextInput("alice@invalid")
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Повторите пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Зарегистрироваться").performClick()
        composeRule.onNodeWithText("alice@invalid").assertIsDisplayed()
        composeRule.onNodeWithText("Введите корректный логин или e-mail").assertIsDisplayed()
    }
}
