package com.example.a1lab

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.a1lab.data.JokeLoadError
import com.example.a1lab.data.JokeLoadResult
import com.example.a1lab.data.JokeRepository
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.JokeCard
import com.example.a1lab.domain.JokeCategory
import com.example.a1lab.domain.JokeType
import com.example.a1lab.domain.PunchlineState
import com.example.a1lab.domain.ThemeMode
import com.example.a1lab.domain.UserProfile
import com.example.a1lab.ui.PunchlineTheme
import com.example.a1lab.ui.SettingsFragment
import com.example.a1lab.ui.StartFragment
import com.example.a1lab.viewmodel.ContentViewModel
import com.example.a1lab.viewmodel.SettingsViewModel
import com.example.a1lab.viewmodel.StartViewModel
import com.example.a1lab.data.storage.JokeBackupRepository
import com.example.a1lab.data.storage.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppScenarioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startScreen_attemptToSignInWithoutAccount_showsAuthenticationError() {
        val model = StartViewModel()
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                StartFragment(onRegister = {}, onAuthenticated = {}, model = model)
            }
        }

        composeRule.onNodeWithText("Логин или e-mail").performTextInput("new_user")
        composeRule.onNodeWithText("Пароль").performTextInput("secret1")
        composeRule.onNodeWithText("Войти").performClick()

        composeRule.onNodeWithText(
            "Аккаунт не найден. Создайте новый или повторите регистрацию."
        ).assertIsDisplayed()
    }

    @Test
    fun content_whenOffline_restoresDisplayedJokesFromBackup() {
        val repository = TestJokeRepository(
            initialJokes = listOf(joke(1, "Сохранённая шутка")),
            networkResult = JokeLoadResult(
                jokes = emptyList(),
                usedCache = true,
                error = JokeLoadError.NO_INTERNET
            )
        )
        val initial = state(jokes = listOf(joke(1, "Сохранённая шутка")))
        val model = ContentViewModel(initial = initial, repository = repository)

        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                com.example.a1lab.ui.ContentFragment(
                    model = model,
                    routeState = initial,
                    onOpenSettings = {},
                    onExit = {}
                )
            }
        }
        composeRule.onNodeWithText("Сохранённая шутка").assertIsDisplayed()
        composeRule.onNodeWithText("Загрузить шутки").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(
                "Проверьте подключение к интернету. Если шутки уже загружались, они останутся доступны из локального кэша."
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Сохранённая шутка").assertIsDisplayed()

        kotlinx.coroutines.runBlocking {
            val backup = com.example.a1lab.data.storage.JokeBackupCodec.encode(model.state.value.jokes)
            val restored = com.example.a1lab.data.storage.JokeBackupCodec.decode(backup.toByteArray())
            org.junit.Assert.assertEquals(1, restored.size)
        }
    }

    @Test
    fun content_withoutCacheAndNetwork_exposesNetworkError() {
        val repository = TestJokeRepository(
            initialJokes = emptyList(),
            networkResult = JokeLoadResult(
                jokes = emptyList(),
                usedCache = false,
                error = JokeLoadError.NO_INTERNET
            )
        )
        val model = ContentViewModel(initial = state(), repository = repository)

        waitForState(model.state) { !it.isLoading && it.error == JokeLoadError.NO_INTERNET }
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                com.example.a1lab.ui.ContentFragment(
                    model = model,
                    routeState = state(),
                    onOpenSettings = {},
                    onExit = {}
                )
            }
        }
        composeRule.onNodeWithText("Не удалось загрузить шутки").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Проверьте подключение к интернету. Если шутки уже загружались, они останутся доступны из локального кэша."
        ).assertIsDisplayed()
    }

    @Test
    fun settingsE2e_changesThemeAndProfileAndSavesSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = TestJokeRepository()
        val settingsRepository = SettingsRepository(context)
        runBlocking {
            settingsRepository.saveTheme(ThemeMode.LIGHT)
            settingsRepository.saveProfile(UserProfile("tester", "Начальное имя"))
        }
        val model = SettingsViewModel(
            initial = state(),
            settingsRepository = settingsRepository,
            backupRepository = JokeBackupRepository(context),
            jokeRepository = repository
        )
        composeRule.setContent {
            PunchlineTheme(AppSettings()) {
                SettingsFragment(model = model, onStateChanged = {}, onBack = {})
            }
        }

        composeRule.waitUntil(10_000) {
            model.state.value.settings.themeMode == ThemeMode.LIGHT &&
                model.state.value.profile.displayName == "Начальное имя"
        }
        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitUntil(5_000) { model.state.value.settings.themeMode == ThemeMode.DARK }
        composeRule.onNode(hasSetTextAction() and hasText("Начальное имя"))
            .performTextClearance()
        composeRule.onNode(hasSetTextAction() and hasText("Отображаемое имя"))
            .performTextInput("Новое имя")
        composeRule.onNodeWithText("Сохранить профиль").performClick()

        composeRule.waitUntil(10_000) {
            model.state.value.profile.displayName == "Новое имя" &&
                composeRule.onAllNodesWithText("Новое имя").fetchSemanticsNodes().isNotEmpty()
        }
        org.junit.Assert.assertEquals(
            ThemeMode.DARK,
            model.state.value.settings.themeMode
        )
    }

    private fun joke(id: Int, setup: String) = JokeCard(
        id = id,
        category = JokeCategory.PROGRAMMING,
        type = JokeType.SINGLE,
        setup = setup,
        punchline = null,
        safe = true,
        language = "ru",
        wordCount = 2
    )

    private fun state(jokes: List<JokeCard> = emptyList()) = PunchlineState(
        profile = UserProfile("tester", "Тестовый профиль"),
        settings = AppSettings(),
        jokes = jokes
    )

    private fun <T> waitForState(flow: StateFlow<T>, timeoutMillis: Long = 5_000, predicate: (T) -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            composeRule.waitForIdle()
            if (predicate(flow.value)) return
            Thread.sleep(25)
        }
        fail("State did not reach expected value: ${flow.value}")
    }
}

private class TestJokeRepository(
    initialJokes: List<JokeCard> = emptyList(),
    private val networkResult: JokeLoadResult = JokeLoadResult(initialJokes)
) : JokeRepository {
    private val storage = MutableStateFlow(initialJokes)
    override val jokes = storage
    override suspend fun getAll() = storage.value
    override suspend fun fetchPortion(amount: Int, pageIndex: Int): JokeLoadResult {
        if (networkResult.jokes.isNotEmpty()) storage.value = networkResult.jokes
        return networkResult
    }
    override suspend fun replaceAll(jokes: List<JokeCard>) { storage.value = jokes }
    override suspend fun clearAll() { storage.value = emptyList() }
}
