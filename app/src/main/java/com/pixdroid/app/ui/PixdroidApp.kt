package com.pixdroid.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.pixdroid.app.core.designsystem.PixdroidTheme
import com.pixdroid.app.core.designsystem.LocalPixMotion
import com.pixdroid.app.ui.icons.PixIcon
import com.pixdroid.app.ui.icons.PixSymbols
import com.pixdroid.app.ui.navigation.BottomTabs
import com.pixdroid.app.ui.navigation.Routes
import com.pixdroid.app.ui.screens.LockScreen
import com.pixdroid.app.ui.screens.AboutScreen
import com.pixdroid.app.ui.screens.CompareScreen
import com.pixdroid.app.ui.screens.CreateBatchScreen
import com.pixdroid.app.ui.screens.CreateEnhanceScreen
import com.pixdroid.app.ui.screens.CreateHubScreen
import com.pixdroid.app.ui.screens.CreateReferenceScreen
import com.pixdroid.app.ui.screens.CreateSingleScreen
import com.pixdroid.app.ui.screens.HelpScreen
import com.pixdroid.app.ui.screens.HomeScreen
import com.pixdroid.app.ui.screens.OnboardingScreen
import com.pixdroid.app.ui.screens.PresetsScreen
import com.pixdroid.app.ui.screens.ProcessingScreen
import com.pixdroid.app.ui.screens.BatchDetailScreen
import com.pixdroid.app.ui.screens.CollectionsScreen
import com.pixdroid.app.ui.screens.CollectionDetailScreen
import com.pixdroid.app.ui.screens.ExportScreen
import com.pixdroid.app.ui.screens.LogsScreen
import com.pixdroid.app.ui.screens.QueueScreen
import com.pixdroid.app.ui.screens.ResultsScreen
import com.pixdroid.app.ui.screens.ViewerScreen
import com.pixdroid.app.ui.screens.StartupUpdateBanner
import com.pixdroid.app.R
import kotlinx.coroutines.delay
import com.pixdroid.app.ui.screens.settings.AdvancedScreen
import com.pixdroid.app.ui.screens.settings.ApiConfigScreen
import com.pixdroid.app.ui.screens.settings.AppearanceScreen
import com.pixdroid.app.ui.screens.settings.BackgroundScreen
import com.pixdroid.app.ui.screens.settings.BatchSettingsScreen
import com.pixdroid.app.ui.screens.settings.CreditsScreen
import com.pixdroid.app.ui.screens.settings.DeveloperScreen
import com.pixdroid.app.ui.screens.settings.EnhancementSettingsScreen
import com.pixdroid.app.ui.screens.settings.ExportSettingsScreen
import com.pixdroid.app.ui.screens.settings.GallerySettingsScreen
import com.pixdroid.app.ui.screens.settings.GenerationScreen
import com.pixdroid.app.ui.screens.settings.ImportExportScreen
import com.pixdroid.app.ui.screens.settings.NetworkScreen
import com.pixdroid.app.ui.screens.settings.NotificationsScreen
import com.pixdroid.app.ui.screens.settings.PresetsSettingsScreen
import com.pixdroid.app.ui.screens.settings.PrivacyScreen
import com.pixdroid.app.ui.screens.settings.ProfileScreen
import com.pixdroid.app.ui.screens.settings.ReferenceSettingsScreen
import com.pixdroid.app.ui.screens.settings.SettingsHomeScreen
import com.pixdroid.app.ui.screens.settings.StatisticsScreen
import com.pixdroid.app.ui.screens.settings.StorageScreen

class PixNavigator(private val nav: NavHostController) {
    fun to(route: String) = nav.navigate(route) { launchSingleTop = true }
    fun back() {
        if (!nav.popBackStack()) nav.navigate(Routes.HOME) { launchSingleTop = true }
    }
    fun replace(route: String) {
        val currentId = nav.currentDestination?.id
        nav.navigate(route) {
            if (currentId != null) popUpTo(currentId) { inclusive = true }
            launchSingleTop = true
        }
    }
    fun tab(route: String) {
        nav.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

@Composable
fun PixdroidApp(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val navigator = remember(nav) { PixNavigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var foregroundCount by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) foregroundCount++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(settings.privacy.appLock) {
        if (!settings.privacy.appLock) viewModel.container.secure.lockDeveloperSession()
    }
    LaunchedEffect(Unit) {
        if (settings.background.resumeOnStart) viewModel.container.queue.kick()
    }

    PixdroidTheme(settings) {
        var appUnlocked by remember { mutableStateOf(!settings.privacy.appLock) }
        LaunchedEffect(settings.privacy.appLock) {
            if (!settings.privacy.appLock) appUnlocked = true
        }
        if (!appUnlocked) {
            LockScreen(viewModel) { appUnlocked = true }
            return@PixdroidTheme
        }
        val backStack by nav.currentBackStackEntryAsState()
        val currentRoute = backStack?.destination?.route
        val showTabs = currentRoute in BottomTabs.map { it.route }
        val start = remember { if (settings.onboardingComplete) Routes.HOME else Routes.ONBOARDING }
        val motion = LocalPixMotion.current.scale
        val duration = (200 * motion).toInt().coerceIn(0, 300)

        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (showTabs) PixBottomBar(currentRoute, navigator)
            },
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (settings.onboardingComplete) StartupUpdateBanner()
                NavHost(
                    navController = nav,
                    startDestination = start,
                    enterTransition = { if (duration == 0) EnterTransition.None else slideInHorizontally(tween(duration)) { it / 6 } + fadeIn(tween(duration)) },
                    exitTransition = { if (duration == 0) ExitTransition.None else slideOutHorizontally(tween(duration)) { -it / 12 } + fadeOut(tween(duration / 2)) },
                    popEnterTransition = { if (duration == 0) EnterTransition.None else slideInHorizontally(tween(duration)) { -it / 10 } },
                    popExitTransition = { if (duration == 0) ExitTransition.None else slideOutHorizontally(tween(duration)) { it / 4 } },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(viewModel) {
                            viewModel.setOnboardingComplete()
                            nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                        }
                    }
                    composable(Routes.HOME) { HomeScreen(viewModel, navigator) }
                    composable(Routes.CREATE) { CreateHubScreen(viewModel, navigator) }
                    composable(Routes.RESULTS) { ResultsScreen(viewModel, navigator) }
                    composable(Routes.SETTINGS) { SettingsHomeScreen(viewModel, navigator) }

                    composable(Routes.SINGLE) { CreateSingleScreen(viewModel, navigator) }
                    composable(Routes.BATCH) { CreateBatchScreen(viewModel, navigator) }
                    composable(Routes.REFERENCE) { CreateReferenceScreen(viewModel, navigator) }
                    composable(Routes.ENHANCE) { CreateEnhanceScreen(viewModel, navigator) }
                    composable(Routes.PRESETS) { PresetsScreen(viewModel, navigator, pickForUse = false) }
                    composable(Routes.SETTINGS_PRESETS) { PresetsSettingsScreen(viewModel, navigator) }
                    composable(
                        Routes.PRESET_EDITOR,
                        arguments = listOf(navArgument("presetId") { type = NavType.StringType; defaultValue = "" })
                    ) { entry ->
                        com.pixdroid.app.ui.screens.PresetEditorScreen(
                            viewModel, navigator, entry.arguments?.getString("presetId").orEmpty()
                        )
                    }

                    composable(Routes.VIEWER, arguments = listOf(navArgument("resultId") { type = NavType.StringType })) { entry ->
                        ViewerScreen(viewModel, navigator, entry.arguments?.getString("resultId").orEmpty())
                    }
                    composable(Routes.COMPARE, arguments = listOf(navArgument("resultId") { type = NavType.StringType })) { entry ->
                        CompareScreen(viewModel, navigator, entry.arguments?.getString("resultId").orEmpty())
                    }
                    composable(Routes.COLLECTIONS) { CollectionsScreen(viewModel, navigator) }
                    composable(Routes.COLLECTION, arguments = listOf(navArgument("collectionId") { type = NavType.StringType })) { entry ->
                        CollectionDetailScreen(viewModel, navigator, entry.arguments?.getString("collectionId").orEmpty())
                    }
                    composable(Routes.EXPORT) { ExportScreen(viewModel, navigator) }

                    composable(Routes.PROCESSING) { ProcessingScreen(viewModel, navigator) }
                    composable(Routes.QUEUE) { QueueScreen(viewModel, navigator) }
                    composable(Routes.LOGS) { LogsScreen(viewModel, navigator) }
                    composable(Routes.BATCH_DETAIL, arguments = listOf(navArgument("batchId") { type = NavType.StringType })) { entry ->
                        BatchDetailScreen(viewModel, navigator, entry.arguments?.getString("batchId").orEmpty())
                    }

                    composable(Routes.APPEARANCE) { AppearanceScreen(viewModel, navigator) }
                    composable(Routes.GENERATION) { GenerationScreen(viewModel, navigator) }
                    composable(Routes.BATCH_SETTINGS) { BatchSettingsScreen(viewModel, navigator) }
                    composable(Routes.REFERENCE_SETTINGS) { ReferenceSettingsScreen(viewModel, navigator) }
                    composable(Routes.ENHANCEMENT_SETTINGS) { EnhancementSettingsScreen(viewModel, navigator) }
                    composable(Routes.STORAGE) { StorageScreen(viewModel, navigator) }
                    composable(Routes.GALLERY) { GallerySettingsScreen(viewModel, navigator) }
                    composable(Routes.EXPORT_SETTINGS) { ExportSettingsScreen(viewModel, navigator) }
                    composable(Routes.NOTIFICATIONS) { NotificationsScreen(viewModel, navigator) }
                    composable(Routes.BACKGROUND) { BackgroundScreen(viewModel, navigator) }
                    composable(Routes.NETWORK) { NetworkScreen(viewModel, navigator) }
                    composable(Routes.PRIVACY) { PrivacyScreen(viewModel, navigator) }
                    composable(Routes.CREDITS) { CreditsScreen(viewModel, navigator) }
                    composable(Routes.ADVANCED) { AdvancedScreen(viewModel, navigator) }
                    composable(Routes.DEVELOPER) { DeveloperScreen(viewModel, navigator) }
                    composable(Routes.API_CONFIG) { ApiConfigScreen(viewModel, navigator) }
                    composable(Routes.ABOUT) { AboutScreen(viewModel, navigator) }
                    composable(Routes.STATISTICS) { StatisticsScreen(viewModel, navigator) }
                    composable(Routes.PROFILE) { ProfileScreen(viewModel, navigator) }
                    composable(Routes.IMPORT_EXPORT) { ImportExportScreen(viewModel, navigator) }
                    composable(Routes.HELP) { HelpScreen(viewModel, navigator) }
                }
            }
            AppLaunchOverlay(motion, foregroundCount)
            }
        }
    }
}

@Composable
private fun PixBottomBar(currentRoute: String?, navigator: PixNavigator) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationBar(
            modifier = Modifier.weight(1f).height(68.dp).clip(RoundedCornerShape(34.dp)),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp
        ) {
            BottomTabs.filter { it.route != Routes.CREATE }.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { if (!selected) navigator.tab(tab.route) },
                    icon = {
                        PixIcon(tab.symbol, tab.label, size = 24.dp, filled = selected)
                    },
                    label = {
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        }
        FloatingActionButton(
            onClick = { navigator.tab(Routes.CREATE) },
            containerColor = if (currentRoute == Routes.CREATE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (currentRoute == Routes.CREATE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(24.dp)
        ) {
            PixIcon(PixSymbols.Add, "Create", size = 28.dp, filled = true)
        }
    }
}

@Composable
private fun AppLaunchOverlay(motionScale: Float, launchKey: Int) {
    var visible by remember { mutableStateOf(true) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(launchKey) {
        visible = true
        rotation.snapTo(0f)
        if (motionScale > 0f) rotation.animateTo(360f, tween(780, easing = FastOutSlowInEasing))
        else delay(180)
        visible = false
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(180)) + scaleOut(tween(220), targetScale = .9f),
        modifier = Modifier.fillMaxSize().zIndex(20f)
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.pixdroid_logo),
                contentDescription = "Pixdroid",
                modifier = Modifier.size(112.dp).clip(CircleShape).graphicsLayer { rotationZ = rotation.value }
            )
        }
    }
}



