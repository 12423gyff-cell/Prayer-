package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MonthlyTimetableScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PrayerDetailScreen
import com.example.ui.screens.PrayerLibraryScreen
import com.example.ui.screens.QiblaCompassScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeIntroOverlay
import com.example.ui.theme.RafiqTheme
import com.example.ui.theme.rafiqColors

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import com.example.ui.components.APP_TOUR_STEPS
import com.example.ui.components.AppTourOverlay
import com.example.ui.components.IslamicIcons
import com.example.ui.components.LocalTourAnchorRegistry
import com.example.ui.components.RafiqBotanicalWatermarkBackground
import com.example.ui.components.TourAnchorIds
import com.example.ui.components.TourAnchorRegistry
import com.example.ui.components.tourAnchor
import com.example.ui.screens.PermissionsActivationScreen
import com.example.ui.screens.SettingsSubPage

object RafiqRoutes {
    const val HOME = "home"
    const val MY_LIST = "my_list"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val QIBLA_COMPASS = "qibla_compass"
    const val MONTHLY_TIMETABLE = "monthly_timetable"
    const val FASTING_SETTINGS = "fasting_settings"
    const val PRAYER_DETAIL = "prayer_detail/{prayerId}"

    fun prayerDetail(prayerId: String) = "prayer_detail/$prayerId"
}

private data class BottomNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val BOTTOM_NAV_ITEMS = listOf(
    BottomNavItem(RafiqRoutes.HOME, R.string.nav_home, IslamicIcons.Mosque, IslamicIcons.Mosque, "nav_home"),
    BottomNavItem(RafiqRoutes.MY_LIST, R.string.nav_my_list, IslamicIcons.PrayerRug, IslamicIcons.PrayerRug, "nav_my_list"),
    BottomNavItem(RafiqRoutes.LIBRARY, R.string.nav_library, IslamicIcons.QuranRehal, IslamicIcons.QuranRehal, "nav_library"),
    BottomNavItem(RafiqRoutes.SETTINGS, R.string.nav_settings, IslamicIcons.RubElHizb, IslamicIcons.RubElHizb, "nav_settings")
)

@Composable
fun RafiqApp(
    viewModel: RafiqViewModel,
    initialPrayerId: String? = null,
    initialRoute: String? = null,
    openMonthWheelInitially: Boolean = false,
    onConsumeInitialPrayerId: () -> Unit = {},
    onConsumeInitialRoute: () -> Unit = {},
    onConsumeMonthWheelTrigger: () -> Unit = {}
) {
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryUiState.collectAsStateWithLifecycle()
    val myListState by viewModel.myListUiState.collectAsStateWithLifecycle()
    val allPrayers by viewModel.allPrayers.collectAsStateWithLifecycle()
    val audioManifest by viewModel.audioManifest.collectAsStateWithLifecycle()
    val audioPlayback by viewModel.audioPlayback.collectAsStateWithLifecycle()
    val voiceReminderState by viewModel.voiceReminderUiState.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val scheduledCount by viewModel.scheduledCount.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val appContext = androidx.compose.ui.platform.LocalContext.current
    var showWelcomeIntro by rememberSaveable {
        mutableStateOf(initialPrayerId.isNullOrBlank() && initialRoute.isNullOrBlank() && !openMonthWheelInitially)
    }
    var showHijriMonthWheelSheet by rememberSaveable { mutableStateOf(false) }
    var showPermissionsOnboarding by rememberSaveable { mutableStateOf(false) }
    var showPermissionsFromSettings by rememberSaveable { mutableStateOf(false) }
    var hasAutoPromptedPermissionsThisSession by rememberSaveable { mutableStateOf(false) }
    var isTourActive by rememberSaveable { mutableStateOf(false) }
    var tourStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var tourForcedSettingsSubPage by remember { mutableStateOf<SettingsSubPage?>(null) }
    var hasAutoPromptedTourThisSession by rememberSaveable { mutableStateOf(false) }
    val tourAnchorRegistry = remember { TourAnchorRegistry() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.undoEvents.collect { evt ->
            val result = snackbarHostState.showSnackbar(
                message = evt.message,
                actionLabel = evt.actionLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                evt.onUndo()
            }
        }
    }

    LaunchedEffect(initialPrayerId) {
        if (!initialPrayerId.isNullOrBlank()) {
            showWelcomeIntro = false
            showPermissionsOnboarding = false
            showPermissionsFromSettings = false
            isTourActive = false
            navController.navigate(RafiqRoutes.prayerDetail(initialPrayerId)) {
                launchSingleTop = true
            }
            onConsumeInitialPrayerId()
        }
    }

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank()) {
            showWelcomeIntro = false
            showPermissionsOnboarding = false
            showPermissionsFromSettings = false
            isTourActive = false
            navController.navigate(initialRoute) {
                launchSingleTop = true
            }
            onConsumeInitialRoute()
        }
    }

    LaunchedEffect(openMonthWheelInitially) {
        if (openMonthWheelInitially) {
            showWelcomeIntro = false
            showPermissionsOnboarding = false
            showPermissionsFromSettings = false
            isTourActive = false
            showHijriMonthWheelSheet = true
            onConsumeMonthWheelTrigger()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.route in setOf(
        RafiqRoutes.HOME, RafiqRoutes.MY_LIST, RafiqRoutes.LIBRARY, RafiqRoutes.SETTINGS
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Sequence on first launch:
    // 1) Welcome Intro -> 2) Permissions Activation Checklist -> 3) 12-Step Guided Tour
    LaunchedEffect(
        showWelcomeIntro,
        showPermissionsOnboarding,
        showPermissionsFromSettings,
        settings.hasCompletedPermissionsOnboarding,
        settings.hasCompletedOnboardingTour
    ) {
        if (showWelcomeIntro || showPermissionsOnboarding || showPermissionsFromSettings) return@LaunchedEffect
        if (!initialPrayerId.isNullOrBlank()) return@LaunchedEffect

        if (!settings.hasCompletedPermissionsOnboarding && !hasAutoPromptedPermissionsThisSession) {
            hasAutoPromptedPermissionsThisSession = true
            showPermissionsOnboarding = true
        } else if (settings.hasCompletedPermissionsOnboarding &&
            !settings.hasCompletedOnboardingTour &&
            !hasAutoPromptedTourThisSession
        ) {
            hasAutoPromptedTourThisSession = true
            tourStepIndex = 0
            isTourActive = true
        }
    }

    // Synchronize active screen & Settings subpage automatically as the tour advances
    LaunchedEffect(isTourActive, tourStepIndex) {
        if (isTourActive) {
            val step = APP_TOUR_STEPS[tourStepIndex.coerceIn(0, APP_TOUR_STEPS.lastIndex)]
            if (currentDestination?.route != step.route) {
                navigateTopLevel(step.route)
            }
            tourForcedSettingsSubPage = if (step.route == RafiqRoutes.SETTINGS) {
                step.settingsSubPage ?: SettingsSubPage.HUB
            } else {
                null
            }
        } else {
            tourForcedSettingsSubPage = null
        }
    }

    RafiqTheme(darkTheme = settings.darkThemeEnabled) {
        CompositionLocalProvider(LocalTourAnchorRegistry provides tourAnchorRegistry) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle, pale translucent botanical background across the entire app
            RafiqBotanicalWatermarkBackground(darkTheme = settings.darkThemeEnabled)

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            BOTTOM_NAV_ITEMS.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                val navTourAnchor = when (item.route) {
                                    RafiqRoutes.MY_LIST -> TourAnchorIds.NAV_MY_LIST
                                    RafiqRoutes.LIBRARY -> TourAnchorIds.NAV_LIBRARY
                                    RafiqRoutes.SETTINGS -> TourAnchorIds.NAV_SETTINGS
                                    else -> null
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    modifier = Modifier
                                        .testTag(item.testTag)
                                        .let { mod ->
                                            if (navTourAnchor != null) mod.tourAnchor(navTourAnchor) else mod
                                        },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.rafiqColors.softAccentBg,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = RafiqRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(RafiqRoutes.HOME) {
                        HomeScreen(
                            uiState = homeState,
                            onToggleFardReminder = viewModel::toggleFardReminder,
                            onToggleSunriseReminder = viewModel::setSunriseReminderEnabled,
                            onOpenPrayerDetails = { pid ->
                                navController.navigate(RafiqRoutes.prayerDetail(pid))
                            },
                            onOpenMuezzinSettings = { navigateTopLevel(RafiqRoutes.SETTINGS) },
                            onOpenLocationSettings = { navigateTopLevel(RafiqRoutes.SETTINGS) },
                            onOpenQiblaCompass = {
                                navController.navigate(RafiqRoutes.QIBLA_COMPASS)
                            },
                            onOpenMonthlyTimetable = {
                                navController.navigate(RafiqRoutes.MONTHLY_TIMETABLE)
                            }
                        )
                    }

                    composable(RafiqRoutes.MY_LIST) {
                        MyListScreen(
                            uiState = myListState,
                            onOpenPrayerDetails = { pid ->
                                navController.navigate(RafiqRoutes.prayerDetail(pid))
                            },
                            onToggleReminder = viewModel::setReminderEnabled,
                            onRemoveFromMyList = { pid -> viewModel.setInMyList(pid, false) },
                            onGoToLibrary = { navigateTopLevel(RafiqRoutes.LIBRARY) }
                        )
                    }

                    composable(RafiqRoutes.LIBRARY) {
                        PrayerLibraryScreen(
                            uiState = libraryState,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategoryFilter,
                            onToggleInMyList = viewModel::setInMyList,
                            onOpenPrayerDetails = { pid ->
                                navController.navigate(RafiqRoutes.prayerDetail(pid))
                            }
                        )
                    }

                    composable(RafiqRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            todaySchedule = homeState.todaySchedule,
                            audioManifest = audioManifest,
                            audioPlayback = audioPlayback,
                            permissionStatus = permissionStatus,
                            scheduledCount = scheduledCount,
                            totalDatabaseRecords = allPrayers.size,
                            onSelectCity = viewModel::selectCity,
                            onSetManualLocation = viewModel::setManualLocation,
                            onDetectGpsLocation = { viewModel.detectLocationFromDevice(false) },
                            onDetectGpsLocationAfterEnable = { viewModel.detectLocationFromDevice(afterSettingsResolution = true) },
                            onSelectCalculationMethod = viewModel::setCalculationMethod,
                            onSelectAsrMadhhab = viewModel::setAsrMadhhab,
                            onSaveMinuteAdjustments = viewModel::setMinuteAdjustments,
                            onSetIshraqOffsetMinutes = viewModel::setIshraqOffsetMinutes,
                            onSetIqamahEnabled = viewModel::setIqamahEnabled,
                            onSetIqamahSoundEnabled = viewModel::setIqamahSoundEnabled,
                            onSaveIqamahDurations = viewModel::setIqamahDurations,
                            onPreviewIqamahSound = viewModel::previewIqamahSound,
                            onSelectHighLatitudeRule = viewModel::setHighLatitudeRule,
                            onSetRamadanIshaPlus30 = viewModel::setRamadanIshaPlus30,
                            onSelectMuezzin = viewModel::selectMuezzin,
                            onSetAdhanEnabled = viewModel::setAdhanEnabled,
                            onSetAnnouncementsEnabled = viewModel::setAnnouncementsEnabled,
                            onSetPostAdhanDuaEnabled = viewModel::setPostAdhanDuaEnabled,
                            onSetSunriseReminderEnabled = viewModel::setSunriseReminderEnabled,
                            onPreviewAudio = viewModel::previewAudio,
                            onStopAudio = viewModel::stopAudio,
                            onImportAudio = viewModel::importAudioFromUri,
                            onRemoveImportedAudio = viewModel::removeImportedAudio,
                            onImportDatabaseJson = viewModel::importCustomDatabaseFromUri,
                            onSetUse24Hour = viewModel::setUse24Hour,
                            onSetHijriAdjustment = viewModel::setHijriAdjustment,
                            onSetDarkTheme = viewModel::setDarkTheme,
                            onSetUserName = viewModel::setUserName,
                            onReplayWelcomeIntro = { showWelcomeIntro = true },
                            onReplayOnboardingTour = {
                                viewModel.resetOnboardingTour()
                                tourStepIndex = 0
                                isTourActive = true
                                navigateTopLevel(RafiqRoutes.HOME)
                            },
                            onOpenPermissionsChecklist = {
                                viewModel.refreshPermissionStatus()
                                showPermissionsFromSettings = true
                            },
                            onRefreshPermissions = viewModel::refreshPermissionStatus,
                            onRescheduleNow = viewModel::refreshPermissionsAndReschedule,
                            onScheduleLiveTestAlarm = viewModel::scheduleLiveTestAlarm,
                            voiceReminderUiState = voiceReminderState,
                            onSetVoiceRemindersEnabled = viewModel::setVoiceRemindersEnabled,
                            onSetVoiceReminderScreenUnlockEnabled = viewModel::setVoiceReminderScreenUnlockEnabled,
                            onSetVoiceReminderBackgroundKeeperEnabled = viewModel::setVoiceReminderBackgroundKeeperEnabled,
                            onSetVoiceReminderIntervalMinutes = viewModel::setVoiceReminderIntervalMinutes,
                            onSetVoiceReminderQuietHoursEnabled = viewModel::setVoiceReminderQuietHoursEnabled,
                            onSetVoiceReminderQuietHours = viewModel::setVoiceReminderQuietHours,
                            onSetVoiceReminderOnlyWhenScreenOn = viewModel::setVoiceReminderOnlyWhenScreenOn,
                            onPreviewVoiceReminderClip = viewModel::previewVoiceReminderClip,
                            onTestVoiceReminderNow = viewModel::testVoiceReminderNow,
                            onOpenQiblaCompass = {
                                navController.navigate(RafiqRoutes.QIBLA_COMPASS)
                            },
                            onOpenMonthlyTimetable = {
                                navController.navigate(RafiqRoutes.MONTHLY_TIMETABLE)
                            },
                            onOpenFastingSettings = {
                                navController.navigate(RafiqRoutes.FASTING_SETTINGS)
                            },
                            onOpenWidgetStudio = {
                                val studioIntent = android.content.Intent(
                                    appContext,
                                    com.example.widget.WidgetConfigActivity::class.java
                                )
                                appContext.startActivity(studioIntent)
                            },
                            forcedSubPage = tourForcedSettingsSubPage
                        )
                    }

                    composable(RafiqRoutes.FASTING_SETTINGS) {
                        com.example.ui.screens.FastingReminderSettingsScreen(
                            settings = settings,
                            onSetFastingRemindersEnabled = viewModel::setFastingRemindersEnabled,
                            onSetMonThuEnabled = viewModel::setFastingMonThuEnabled,
                            onSetWhiteDaysEnabled = viewModel::setFastingWhiteDaysEnabled,
                            onSetSeasonalEnabled = viewModel::setFastingSeasonalEnabled,
                            onSetTriggerMode = viewModel::setFastingTriggerMode,
                            onSetTriggerOffsetMinutes = viewModel::setFastingTriggerOffsetMinutes,
                            onSetCustomTime = viewModel::setFastingCustomTime,
                            onSetSuhoorLeadMinutes = viewModel::setSuhoorLeadMinutesBeforeFajr,
                            onSetPlayVoiceWithNotification = viewModel::setPlayFastingVoiceWithNotification,
                            onSetHijriAdjustment = viewModel::setHijriAdjustment,
                            onPreviewFastingClip = viewModel::previewFastingVoiceClip,
                            onSendTestNotification = viewModel::sendTestFastingNotification,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(RafiqRoutes.QIBLA_COMPASS) {
                        QiblaCompassScreen(
                            cityName = homeState.cityName,
                            countryName = homeState.countryName,
                            latitude = homeState.latitude,
                            longitude = homeState.longitude,
                            qiblaBearingDegrees = homeState.qiblaDegrees,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(RafiqRoutes.MONTHLY_TIMETABLE) {
                        MonthlyTimetableScreen(
                            settings = settings,
                            onSetHijriAdjustment = viewModel::setHijriAdjustment,
                            onPreviewFastingClip = viewModel::previewFastingVoiceClip,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = RafiqRoutes.PRAYER_DETAIL,
                        arguments = listOf(navArgument("prayerId") { type = NavType.StringType })
                    ) { entry ->
                        val prayerId = entry.arguments?.getString("prayerId").orEmpty()
                        val detailPrayer by viewModel.observePrayer(prayerId)
                            .collectAsStateWithLifecycle(initialValue = null)

                        PrayerDetailScreen(
                            prayer = detailPrayer,
                            allPrayers = allPrayers,
                            audioManifest = audioManifest,
                            defaultMuezzinId = settings.selectedMuezzinId,
                            onNavigateBack = { navController.popBackStack() },
                            onOpenRelatedPrayer = { relatedId ->
                                navController.navigate(RafiqRoutes.prayerDetail(relatedId))
                            },
                            onToggleInMyList = viewModel::setInMyList,
                            onSaveReminderConfig = viewModel::savePrayerReminderConfig
                        )
                    }
                }
            }

            if (showWelcomeIntro) {
                WelcomeIntroOverlay(
                    savedUserName = settings.userName,
                    onSaveUserNameAndContinue = { newName ->
                        viewModel.setUserName(newName)
                    },
                    onDismissIntro = {
                        showWelcomeIntro = false
                    }
                )
            } else if (showPermissionsOnboarding || showPermissionsFromSettings) {
                val fromOnboarding = showPermissionsOnboarding
                PermissionsActivationScreen(
                    permissionStatus = permissionStatus,
                    confirmedManualSteps = settings.confirmedManualPermissionSteps,
                    isOnboardingFlow = fromOnboarding,
                    darkTheme = settings.darkThemeEnabled,
                    onRefreshPermissions = viewModel::refreshPermissionStatus,
                    onToggleManualStepConfirmed = viewModel::setManualPermissionStepConfirmed,
                    onContinue = {
                        viewModel.completePermissionsOnboarding()
                        showPermissionsOnboarding = false
                        showPermissionsFromSettings = false
                        if (fromOnboarding && !settings.hasCompletedOnboardingTour) {
                            hasAutoPromptedTourThisSession = true
                            tourStepIndex = 0
                            isTourActive = true
                        }
                    },
                    onSkip = {
                        if (fromOnboarding) {
                            viewModel.completePermissionsOnboarding()
                            showPermissionsOnboarding = false
                            if (!settings.hasCompletedOnboardingTour) {
                                hasAutoPromptedTourThisSession = true
                                tourStepIndex = 0
                                isTourActive = true
                            }
                        } else {
                            showPermissionsFromSettings = false
                        }
                    }
                )
            } else if (isTourActive) {
                AppTourOverlay(
                    currentStepIndex = tourStepIndex,
                    anchorRegistry = tourAnchorRegistry,
                    onNext = {
                        if (tourStepIndex < APP_TOUR_STEPS.lastIndex) {
                            tourStepIndex += 1
                        } else {
                            isTourActive = false
                            viewModel.completeOnboardingTour()
                        }
                    },
                    onPrevious = {
                        if (tourStepIndex > 0) {
                            tourStepIndex -= 1
                        }
                    },
                    onSkip = {
                        isTourActive = false
                        viewModel.completeOnboardingTour()
                    }
                )
            }

            if (showHijriMonthWheelSheet) {
                com.example.ui.screens.HijriMonthWheelSheet(
                    settings = settings,
                    onPreviewFastingClip = viewModel::previewFastingVoiceClip,
                    onOpenFastingSettings = {
                        navController.navigate(RafiqRoutes.FASTING_SETTINGS) { launchSingleTop = true }
                    },
                    onDismiss = { showHijriMonthWheelSheet = false }
                )
            }
        }
        }
    }
}
