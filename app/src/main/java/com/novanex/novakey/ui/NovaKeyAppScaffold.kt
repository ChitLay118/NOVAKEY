package com.novanex.novakey.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.novanex.novakey.ui.theme.NovaKeyAppTheme
import com.novanex.novakey.data.models.AppThemeMode
import com.novanex.novakey.ui.dashboard.HomeDashboardScreen
import com.novanex.novakey.ui.emotes.EmotesStudioScreen
import com.novanex.novakey.ui.languages.LanguagesScreen
import com.novanex.novakey.ui.onboarding.OnboardingWizardScreen
import com.novanex.novakey.ui.settings.AboutNovanexScreen
import com.novanex.novakey.ui.settings.PrivacyPolicyScreen
import com.novanex.novakey.ui.settings.SettingsScreen
import com.novanex.novakey.ui.themes.ThemesStudioScreen
import com.novanex.novakey.ui.update.MandatoryUpdateBlockingScreen
import com.novanex.novakey.ui.update.UpdateDetailsDialog
import com.novanex.novakey.update.UpdateCheckState

enum class NovaRoute(val route: String, val label: String, val icon: ImageVector?) {
    HOME("home", "Home", Icons.Default.Home),
    THEMES("themes", "Themes", Icons.Default.Palette),
    LANGUAGES("languages", "Languages", Icons.Default.Language),
    EMOTES("emotes", "Emotes", Icons.Default.EmojiEmotions),
    SETTINGS("settings", "Settings", Icons.Default.Settings),
    ONBOARDING("onboarding", "Setup", null),
    PRIVACY("privacy", "Privacy", null),
    ABOUT("about", "About", null)
}

@Composable
fun NovaKeyCompanionRoot(
    initialRoute: String? = null,
    openUpdateTrigger: Int = 0,
    openVoiceSettingsTrigger: Int = 0,
    viewModel: NovaKeyViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
    val allThemes by viewModel.allThemes.collectAsStateWithLifecycle()
    val emotes by viewModel.emotes.collectAsStateWithLifecycle()
    val personalWords by viewModel.personalWords.collectAsStateWithLifecycle()
    val imeStatus by viewModel.imeStatus.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val isUpdateDialogOpen by viewModel.isUpdateDialogOpen.collectAsStateWithLifecycle()
    val voiceDownloadState by viewModel.voiceDownloadState.collectAsStateWithLifecycle()
    val hasVoiceMicPermission by viewModel.hasVoiceMicPermission.collectAsStateWithLifecycle()
    val isSystemSpeechAvailable by viewModel.isSystemSpeechAvailable.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkForUpdates(force = false)
    }

    LaunchedEffect(openUpdateTrigger) {
        if (openUpdateTrigger > 0) {
            if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                viewModel.openUpdateDialog()
            } else {
                viewModel.checkForUpdates(force = true)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshImeStatus()
    }

    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            viewModel.refreshImeStatus()
        }
    }

    val darkTheme = when (settings.appThemeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val hostView = LocalView.current
    if (!hostView.isInEditMode) {
        SideEffect {
            val hostWindow = (hostView.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(hostWindow, hostView)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    NovaKeyAppTheme(darkTheme = darkTheme) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(uiMessage) {
            uiMessage?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearMessage()
            }
        }

        val startDest = remember(initialRoute, settings.onboardingCompleted) {
            when {
                initialRoute != null -> initialRoute
                !settings.onboardingCompleted -> NovaRoute.ONBOARDING.route
                else -> NovaRoute.HOME.route
            }
        }

        LaunchedEffect(openVoiceSettingsTrigger) {
            if (openVoiceSettingsTrigger > 0) {
                navController.navigate(NovaRoute.SETTINGS.route) {
                    launchSingleTop = true
                }
            }
        }

        val backEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backEntry?.destination?.route
        val topLevelTabs = listOf(
            NovaRoute.HOME,
            NovaRoute.THEMES,
            NovaRoute.LANGUAGES,
            NovaRoute.EMOTES,
            NovaRoute.SETTINGS
        )
        val showChrome = currentRoute in topLevelTabs.map { it.route }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp && showChrome

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showChrome && !useRail) {
                        NavigationBar {
                            topLevelTabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(NovaRoute.HOME.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon!!, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail) {
                        NavigationRail {
                            topLevelTabs.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(NovaRoute.HOME.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon!!, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = startDest
                        ) {
                            composable(NovaRoute.ONBOARDING.route) {
                                OnboardingWizardScreen(
                                    settings = settings,
                                    imeStatus = imeStatus,
                                    onSelectLanguage = viewModel::setActiveLanguage,
                                    onSelectTheme = viewModel::applyTheme,
                                    onFinish = {
                                        viewModel.completeOnboarding()
                                        navController.navigate(NovaRoute.HOME.route) {
                                            popUpTo(NovaRoute.ONBOARDING.route) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable(NovaRoute.HOME.route) {
                                HomeDashboardScreen(
                                    settings = settings,
                                    activeTheme = activeTheme,
                                    allThemes = allThemes,
                                    imeStatus = imeStatus,
                                    onApplyTheme = viewModel::applyTheme,
                                    onOpenThemes = { navController.navigate(NovaRoute.THEMES.route) },
                                    onOpenBackgrounds = { navController.navigate(NovaRoute.THEMES.route) },
                                    onOpenLanguages = { navController.navigate(NovaRoute.LANGUAGES.route) },
                                    onOpenEmotes = { navController.navigate(NovaRoute.EMOTES.route) },
                                    onOpenSettings = { navController.navigate(NovaRoute.SETTINGS.route) },
                                    onOpenPrivacy = { navController.navigate(NovaRoute.PRIVACY.route) },
                                    onOpenAbout = { navController.navigate(NovaRoute.ABOUT.route) },
                                    onOpenZawgyiTool = { navController.navigate(NovaRoute.LANGUAGES.route) },
                                    onRerunWizard = { navController.navigate(NovaRoute.ONBOARDING.route) },
                                    hasUpdateAvailable = updateCheckState is UpdateCheckState.UpdateAvailable,
                                    onOpenUpdate = viewModel::openUpdateDialog,
                                    voiceDownloadState = voiceDownloadState,
                                    hasVoiceMicPermission = hasVoiceMicPermission,
                                    isSystemSpeechAvailable = isSystemSpeechAvailable,
                                    onSelectVoiceEngine = viewModel::selectVoiceEngine,
                                    onStartVoiceDownload = viewModel::startVoiceModelDownload,
                                    onCancelVoiceDownload = viewModel::cancelVoiceModelDownload,
                                    onRetryVoiceDownload = viewModel::retryVoiceModelDownload,
                                    onDeleteVoicePackage = viewModel::deleteVoiceModelPackage,
                                    onVoiceMicPermissionUpdated = viewModel::onVoiceMicPermissionUpdated
                                )
                            }
                            composable(NovaRoute.THEMES.route) {
                                ThemesStudioScreen(
                                    settings = settings,
                                    activeTheme = activeTheme,
                                    allThemes = allThemes,
                                    onApplyTheme = viewModel::applyTheme,
                                    onDuplicateTheme = viewModel::duplicateTheme,
                                    onRenameTheme = viewModel::renameTheme,
                                    onDeleteTheme = viewModel::deleteTheme,
                                    onSaveCustomTheme = viewModel::saveCustomThemeFromCurrent,
                                    onImportThemeJson = viewModel::importThemeJson,
                                    onResetDefault = viewModel::resetThemeToDefault,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onPickBackgroundUri = viewModel::setCustomBackgroundFromUri,
                                    onClearBackground = viewModel::clearCustomBackground,
                                    onNotify = viewModel::showMessage
                                )
                            }
                            composable(NovaRoute.LANGUAGES.route) {
                                val availableLanguages = remember { viewModel.getAllAvailableLanguages() }
                                LanguagesScreen(
                                    settings = settings,
                                    personalWords = personalWords,
                                    availableLanguages = availableLanguages,
                                    onToggleLanguage = viewModel::toggleLanguageEnabled,
                                    onMoveLanguage = viewModel::moveLanguage,
                                    onSetActiveLanguage = viewModel::setActiveLanguage,
                                    onAddShortcut = { k, v -> viewModel.addShortcut(k, v) },
                                    onDeleteWord = viewModel::deletePersonalWord,
                                    onNotify = viewModel::showMessage
                                )
                            }
                            composable(NovaRoute.EMOTES.route) {
                                EmotesStudioScreen(
                                    emotes = emotes,
                                    onImportEmote = viewModel::importEmote,
                                    onUpdateEmote = viewModel::updateEmote,
                                    onToggleFavorite = viewModel::toggleEmoteFavorite,
                                    onDeleteEmote = viewModel::deleteEmote,
                                    onExportBackup = viewModel::exportEmotesBackup,
                                    onImportBackup = viewModel::importEmotesBackup,
                                    onNotify = viewModel::showMessage
                                )
                            }
                            composable(NovaRoute.SETTINGS.route) {
                                SettingsScreen(
                                    settings = settings,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onMoveToolbarItem = viewModel::moveToolbarItem,
                                    onOpenPrivacy = { navController.navigate(NovaRoute.PRIVACY.route) },
                                    onOpenAbout = { navController.navigate(NovaRoute.ABOUT.route) },
                                    updateCheckState = updateCheckState,
                                    downloadState = downloadState,
                                    onAutoCheckForUpdates = { viewModel.checkForUpdates(force = false) },
                                    onCheckForUpdates = { viewModel.checkForUpdates(force = true) },
                                    onOpenUpdateDetails = viewModel::openUpdateDialog,
                                    onOpenTelegramContact = viewModel::openTelegramContact,
                                    onOpenTelegramChannel = viewModel::openTelegramChannel,
                                    voiceDownloadState = voiceDownloadState,
                                    hasVoiceMicPermission = hasVoiceMicPermission,
                                    isSystemSpeechAvailable = isSystemSpeechAvailable,
                                    onSelectVoiceEngine = viewModel::selectVoiceEngine,
                                    onStartVoiceDownload = viewModel::startVoiceModelDownload,
                                    onCancelVoiceDownload = viewModel::cancelVoiceModelDownload,
                                    onRetryVoiceDownload = viewModel::retryVoiceModelDownload,
                                    onDeleteVoicePackage = viewModel::deleteVoiceModelPackage,
                                    onVoiceMicPermissionUpdated = viewModel::onVoiceMicPermissionUpdated
                                )
                            }
                            composable(NovaRoute.PRIVACY.route) {
                                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                            }
                            composable(NovaRoute.ABOUT.route) {
                                AboutNovanexScreen(onBack = { navController.popBackStack() })
                            }
                        }
                    }
                }
            }

            val availableUpdate = updateCheckState as? UpdateCheckState.UpdateAvailable
            if (availableUpdate != null && availableUpdate.info.forceUpdate) {
                MandatoryUpdateBlockingScreen(
                    updateState = availableUpdate,
                    downloadState = downloadState,
                    onStartDownload = viewModel::startUpdateDownload,
                    onCancelDownload = viewModel::cancelUpdateDownload,
                    onRetryDownload = viewModel::retryUpdateDownload,
                    onOpenTelegramContact = viewModel::openTelegramContact,
                    onOpenTelegramChannel = viewModel::openTelegramChannel,
                    onMessage = viewModel::showMessage,
                    onRecheckInstalled = viewModel::refreshImeStatus
                )
            } else if (availableUpdate != null && isUpdateDialogOpen) {
                UpdateDetailsDialog(
                    updateState = availableUpdate,
                    downloadState = downloadState,
                    onStartDownload = viewModel::startUpdateDownload,
                    onCancelDownload = viewModel::cancelUpdateDownload,
                    onRetryDownload = viewModel::retryUpdateDownload,
                    onDismiss = viewModel::dismissUpdateDialog,
                    onMessage = viewModel::showMessage,
                    onRecheckInstalled = viewModel::refreshImeStatus
                )
            }
        }
    }
}
