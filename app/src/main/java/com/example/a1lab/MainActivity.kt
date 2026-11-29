package com.example.a1lab

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.a1lab.data.RemoteJokeRepository
import com.example.a1lab.data.storage.JokeBackupRepository
import com.example.a1lab.data.storage.SettingsRepository
import com.example.a1lab.data.storage.BackupPermissionGate
import com.example.a1lab.domain.RegisteredAccount
import com.example.a1lab.logging.LoggedActivity
import com.example.a1lab.navigation.ContentRoute
import com.example.a1lab.navigation.PunchlineRoute
import com.example.a1lab.navigation.RegistrationRoute
import com.example.a1lab.navigation.SettingsRoute
import com.example.a1lab.navigation.StartRoute
import com.example.a1lab.navigation.settings
import com.example.a1lab.ui.ContentFragment
import com.example.a1lab.ui.PunchlineTheme
import com.example.a1lab.ui.RegistrationFragment
import com.example.a1lab.ui.SettingsFragment
import com.example.a1lab.ui.StartFragment
import com.example.a1lab.viewmodel.ContentViewModel
import com.example.a1lab.viewmodel.RegistrationViewModel
import com.example.a1lab.viewmodel.SettingsViewModel
import com.example.a1lab.viewmodel.StartViewModel

class MainActivity : LoggedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val jokeRepository = RemoteJokeRepository(applicationContext)
        val settingsRepository = SettingsRepository(applicationContext)
        val backupRepository = JokeBackupRepository(applicationContext)
        val hasLegacyStoragePermission = Build.VERSION.SDK_INT > Build.VERSION_CODES.P ||
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
        setContent {
            val permissionGranted = remember { mutableStateOf(hasLegacyStoragePermission) }
            val pendingPermissionAction = remember { mutableStateOf<(() -> Unit)?>(null) }
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted -> permissionGranted.value = granted }
            val backupPermissionGate = remember {
                BackupPermissionGate { callback ->
                    if (Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.P &&
                        checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingPermissionAction.value = callback
                        permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        callback()
                    }
                }
            }
            LaunchedEffect(permissionGranted.value) {
                if (permissionGranted.value) {
                    pendingPermissionAction.value?.invoke()
                    pendingPermissionAction.value = null
                }
            }
            val persistentSettings by settingsRepository.loadAppSettings()
                .collectAsStateWithLifecycle(initialValue = com.example.a1lab.domain.AppSettings())
            val backStack = rememberNavBackStack(StartRoute())
            val current = requireNotNull(backStack.last() as? PunchlineRoute)
            PunchlineTheme(persistentSettings) {
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier,
                    onBack = {
                        if (backStack.size > 1) backStack.removeLastOrNull()
                        else finish()
                    },
                    entryProvider = entryProvider {
                        entry<StartRoute> { route ->
                            val model: StartViewModel = viewModel(
                                key = "start-${route.account?.profile?.login}",
                                factory = viewModelFactory {
                                    initializer { StartViewModel(persistentSettings, route.account) }
                                }
                            )
                            StartFragment(
                                onRegister = { backStack.add(RegistrationRoute(route.settings)) },
                                onAuthenticated = { state ->
                                    backStack[0] = ContentRoute(state)
                                },
                                model = model
                            )
                        }
                        entry<RegistrationRoute> { route ->
                            val model: RegistrationViewModel = viewModel(
                                key = "registration",
                                factory = viewModelFactory { initializer { RegistrationViewModel() } }
                            )
                            RegistrationFragment(
                                model = model,
                                onBack = { backStack.removeLastOrNull() },
                                onRegistered = { account -> returnToStart(backStack, route, account) }
                            )
                        }
                        entry<ContentRoute> { route ->
                            val model: ContentViewModel = viewModel(
                                key = "content-${route.state.hashCode()}",
                                factory = viewModelFactory {
                                    initializer { ContentViewModel(route.state, jokeRepository) }
                                }
                            )
                            ContentFragment(
                                model = model,
                                onOpenSettings = { state -> backStack.add(SettingsRoute(state)) },
                                onExit = ::finish
                            )
                        }
                        entry<SettingsRoute> { route ->
                            val model: SettingsViewModel = viewModel(
                                key = "settings-${route.state.hashCode()}",
                                factory = viewModelFactory {
                                    initializer {
                                        SettingsViewModel(
                                            route.state,
                                            settingsRepository,
                                            backupRepository,
                                            backupPermissionGate
                                        )
                                    }
                                }
                            )
                            SettingsFragment(
                                model = model,
                                onStateChanged = { state -> updateContent(backStack, state) },
                                onBack = { backStack.removeLastOrNull() }
                            )
                        }
                    }
                )
            }
        }
    }

    private fun returnToStart(
        backStack: MutableList<NavKey>,
        route: RegistrationRoute,
        account: RegisteredAccount
    ) {
        if (backStack.isEmpty()) return
        backStack[0] = StartRoute(route.settings, account)
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    private fun updateContent(backStack: MutableList<NavKey>, state: com.example.a1lab.domain.PunchlineState) {
        val index = backStack.indexOfLast { it is ContentRoute }
        if (index >= 0) backStack[index] = ContentRoute(state)
    }
}
