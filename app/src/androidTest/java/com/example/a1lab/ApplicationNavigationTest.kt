package com.example.a1lab

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ApplicationNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun successfulRegistration_returnsToAuthenticatedStartScreen() {
        composeRule.onNodeWithText("Создать аккаунт").performClick()
        composeRule.onNodeWithText("Отображаемое имя").performTextInput("Новый")
        composeRule.onNodeWithText("Логин или e-mail").performTextInput("newcomer")
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Повторите пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Зарегистрироваться").performClick()

        composeRule.onNodeWithText("С возвращением, Новый!").assertIsDisplayed()
        composeRule.onNodeWithText("Продолжить").assertIsDisplayed()
    }

    @Test
    fun registrationThenAuthentication_opensContentAndLetsUserOpenSettings() {
        registerNewUser()
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Продолжить").performClick()

        composeRule.onNodeWithText("Моя коллекция шуток").assertIsDisplayed()
        composeRule.onNodeWithText("Настройки").performClick()
        composeRule.onNodeWithText("Профиль").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_changesThemeAndReturnsToContent() {
        registerNewUser()
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Продолжить").performClick()
        composeRule.onNodeWithText("Настройки").performClick()

        composeRule.onNodeWithText("Dark").performClick()
        composeRule.onNodeWithText("Назад").performClick()

        composeRule.onNodeWithText("Моя коллекция шуток").assertIsDisplayed()
    }

    private fun registerNewUser() {
        composeRule.onNodeWithText("Создать аккаунт").performClick()
        composeRule.onNodeWithText("Отображаемое имя").performTextInput("Новый")
        composeRule.onNodeWithText("Логин или e-mail").performTextInput("newcomer")
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Повторите пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Зарегистрироваться").performClick()
        composeRule.onNodeWithText("С возвращением, Новый!").assertIsDisplayed()
    }
}
