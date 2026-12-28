package one.only.player

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.navigation.NavHostController
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import one.only.player.core.common.Logger
import one.only.player.core.common.createManageExternalStorageAccessIntent
import one.only.player.core.common.extensions.applyPrivacyProtection
import one.only.player.core.common.extensions.resolvePrivacyPreviewScrim
import one.only.player.core.common.hasManageExternalStorageAccess
import one.only.player.core.common.storagePermission
import one.only.player.core.datastore.readPersistedApplicationPreferences
import one.only.player.core.media.services.MediaService
import one.only.player.core.media.sync.MediaSynchronizer
import one.only.player.core.model.AppScale
import one.only.player.core.model.AppUpdateDownloadState
import one.only.player.core.model.AppUpdateDownloadStatus
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.model.PopupMenuStyle
import one.only.player.core.model.ThemeConfig
import one.only.player.core.model.TopBarStyle
import one.only.player.core.ui.R as UiR
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppUpdateDialog
import one.only.player.core.ui.components.LocalPopupMenuStyle
import one.only.player.core.ui.components.LocalTopBarBlur
import one.only.player.core.ui.components.LocalTopBarStyle
import one.only.player.core.ui.composables.rememberRuntimePermissionState
import one.only.player.core.ui.extensions.scaledAppContext
import one.only.player.core.ui.navigation.MiuixNavHost
import one.only.player.core.ui.navigation.miuixComposable
import one.only.player.core.ui.navigation.popBackStackWithTransition
import one.only.player.core.ui.navigation.rememberMiuixNavController
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.crash.StartupRecovery
import one.only.player.crash.StartupStage
import one.only.player.feature.player.PlayerActivity
import one.only.player.feature.videopicker.navigation.navigateToHistory
import one.only.player.feature.videopicker.navigation.navigateToPlaylists
import one.only.player.feature.videopicker.navigation.navigateToRecycleBinScreen
import one.only.player.feature.videopicker.navigation.navigateToSearch
import one.only.player.navigation.CloudRootPage
import one.only.player.navigation.DEBUG_ACTION_OPEN_PAGE
import one.only.player.navigation.DEBUG_ACTION_OPEN_PLAYER
import one.only.player.navigation.DEBUG_EXTRA_PAGE
import one.only.player.navigation.DebugPageRoute
import one.only.player.navigation.FavoritesRootPage
import one.only.player.navigation.MediaRootPage
import one.only.player.navigation.NavigationBarColorEffect
import one.only.player.navigation.RootDestination
import one.only.player.navigation.RootNavigationState
import one.only.player.navigation.RootPagerRoute
import one.only.player.navigation.RootScaffold
import one.only.player.navigation.SettingsRootPage
import one.only.player.navigation.cloudDetailNavGraph
import one.only.player.navigation.mediaDetailNavGraph
import one.only.player.navigation.rememberRootNavigationState
import one.only.player.navigation.rememberVisibleRootDestinations
import one.only.player.navigation.settingsDetailNavGraph
import one.only.player.settings.navigation.navigateToAboutPreferences
import one.only.player.settings.navigation.navigateToAppearancePreferences
import one.only.player.settings.navigation.navigateToAudioPreferences
import one.only.player.settings.navigation.navigateToDecoderPreferences
import one.only.player.settings.navigation.navigateToFolderPreferencesScreen
import one.only.player.settings.navigation.navigateToGeneralPreferences
import one.only.player.settings.navigation.navigateToGesturePreferences
import one.only.player.settings.navigation.navigateToLibraries
import one.only.player.settings.navigation.navigateToLogs
import one.only.player.settings.navigation.navigateToMcpPreferences
import one.only.player.settings.navigation.navigateToMediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToPlayerControlsCustomize
import one.only.player.settings.navigation.navigateToPlayerPreferences
import one.only.player.settings.navigation.navigateToSubtitlePreferences
import one.only.player.settings.navigation.navigateToThumbnailPreferencesScreen
import one.only.player.settings.screens.about.AppUpdateUiEvent
import one.only.player.settings.screens.about.AppUpdateViewModel
import one.only.player.update.AppUpdateInstaller
import one.only.player.update.AppUpdateNotificationPermission
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private var appliedAppScale = AppScale.DEFAULT

    override fun attachBaseContext(newBase: Context) {
        appliedAppScale = AppScale.quantize(newBase.readPersistedApplicationPreferences().appScale)
        super.attachBaseContext(scaledAppContext(newBase, appliedAppScale))
        Logger.info("AppScale", "MainActivity scale=$appliedAppScale densityDpi=${resources.configuration.densityDpi} fontScale=${resources.configuration.fontScale}")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (appliedAppScale != AppScale.DEFAULT) recreate()
    }

    @Inject
    lateinit var synchronizer: Lazy<MediaSynchronizer>

    @Inject
    lateinit var mediaService: MediaService

    @Inject
    lateinit var appUpdateInstaller: AppUpdateInstaller

    private val viewModel: MainViewModel by viewModels()
    private val appUpdateViewModel: AppUpdateViewModel by viewModels()
    private val updateNotificationPermission = AppUpdateNotificationPermission(this) { appUpdateInstaller.refreshNotification() }
    private var pendingDebugPageRoute by mutableStateOf<DebugPageRoute?>(null)
    private var pendingDebugPlayerIntent by mutableStateOf<Intent?>(null)

    override fun onDestroy() {
        if (isFinishing && isTaskRoot) LocalMcpService.setEnabled(this, false)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDebugIntent(intent)
        consumeUpdateIntent(intent)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        StartupRecovery.begin(application, StartupStage.MAIN_ACTIVITY)

        val persistedStartupPreferences = StartupPreferencesCache.consume(context = this)
        val bootstrapTheme = resolveBootstrapTheme(
            themeConfig = persistedStartupPreferences.themeConfig,
            isSystemDarkTheme = isSystemDarkTheme(resources.configuration),
        )
        setTheme(resolveBootstrapSplashThemeStyle(shouldUseDarkTheme = bootstrapTheme.shouldUseDarkTheme))
        installSplashScreen().setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        applyPrivacyProtection(
            shouldPreventScreenshots = persistedStartupPreferences.shouldPreventScreenshots,
            shouldHideInRecents = persistedStartupPreferences.shouldHideInRecents,
        )
        mediaService.initialize(this@MainActivity)
        applySystemBars(
            shouldHideInRecents = persistedStartupPreferences.shouldHideInRecents,
            shouldUseDarkTheme = bootstrapTheme.shouldUseDarkTheme,
        )

        // 只投影根壳层依赖的外观与隐私字段，排序、播放进度等偏好写入只影响各自读取处。
        var shellPreferences by mutableStateOf(persistedStartupPreferences.toMainShellPreferences())
        var hasLoadedPreferences by mutableStateOf(false)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .map { state ->
                        when (state) {
                            MainActivityUiState.Loading -> null
                            is MainActivityUiState.Success -> state.preferences.toMainShellPreferences()
                        }
                    }
                    .distinctUntilChanged()
                    .collect { nextShellPreferences ->
                        if (nextShellPreferences != null) {
                            shellPreferences = nextShellPreferences
                            hasLoadedPreferences = true
                        }
                    }
            }
        }

        consumeDebugIntent(intent)
        consumeUpdateIntent(intent)

        setContent {
            val shouldUseDarkTheme = resolveBootstrapTheme(
                themeConfig = shellPreferences.themeConfig,
                isSystemDarkTheme = isSystemInDarkTheme(),
            ).shouldUseDarkTheme
            val shouldUseDynamicColor = shellPreferences.shouldUseDynamicColors

            LaunchedEffect(hasLoadedPreferences, shellPreferences.appScale) {
                if (!hasLoadedPreferences) return@LaunchedEffect
                if (AppScale.quantize(shellPreferences.appScale) != appliedAppScale) recreate()
            }
            val shouldPreventScreenshots = shellPreferences.shouldPreventScreenshots
            val shouldHideInRecents = shellPreferences.shouldHideInRecents
            val shouldBlurTopBar = shellPreferences.shouldBlurTopBar
            LaunchedEffect(hasLoadedPreferences, shouldPreventScreenshots, shouldHideInRecents) {
                if (!hasLoadedPreferences) return@LaunchedEffect
                this@MainActivity.applyPrivacyProtection(
                    shouldPreventScreenshots = shouldPreventScreenshots,
                    shouldHideInRecents = shouldHideInRecents,
                )
            }

            LaunchedEffect(shouldHideInRecents, shouldUseDarkTheme) {
                applySystemBars(
                    shouldHideInRecents = shouldHideInRecents,
                    shouldUseDarkTheme = shouldUseDarkTheme,
                )
            }

            OnlyPlayerTheme(
                shouldUseDarkTheme = shouldUseDarkTheme,
                shouldUseDynamicColor = shouldUseDynamicColor,
            ) {
                CompositionLocalProvider(
                    LocalTopBarBlur provides shouldBlurTopBar,
                    LocalTopBarStyle provides shellPreferences.topBarStyle,
                    LocalPopupMenuStyle provides shellPreferences.popupMenuStyle,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MiuixTheme.colorScheme.surface,
                    ) {
                        MainAppContent(
                            navigationBarStyle = shellPreferences.navigationBarStyle,
                            hyperOsBottomBarWidthPercent = shellPreferences.hyperOsBottomBarWidthPercent,
                            hyperOsBottomBarHeightDp = shellPreferences.hyperOsBottomBarHeightDp,
                            shouldBlurNavigationBar = shellPreferences.shouldBlurNavigationBar,
                            shouldShowCloudTab = shellPreferences.shouldShowCloudTab,
                            shouldEnablePredictiveBack = persistedStartupPreferences.shouldEnablePredictiveBack,
                            onMediaAccessAvailable = { synchronizer.get().startSync() },
                            onAllFilesAccessGranted = {
                                lifecycleScope.launch {
                                    synchronizer.get().refresh()
                                }
                            },
                        )
                    }
                }
            }
        }

        window.decorView.doOnPreDraw {
            window.decorView.post {
                StartupRecovery.markReady()
            }
        }
    }

    private fun consumeUpdateIntent(intent: Intent?) {
        val action = intent?.action
        if (action != AppUpdateInstaller.ACTION_INSTALL_UPDATE && action != AppUpdateInstaller.ACTION_SHOW_UPDATE) return
        intent?.action = null
        lifecycleScope.launch {
            appUpdateViewModel.refreshDownload()
            lifecycle.withResumed {
                if (action == AppUpdateInstaller.ACTION_INSTALL_UPDATE) {
                    appUpdateInstaller.requestInstallation()
                } else {
                    appUpdateViewModel.showDownloadedUpdate()
                }
            }
        }
    }

    private fun consumeDebugIntent(intent: Intent?) {
        consumeDebugPageRoute(intent)
        consumeDebugPlayerIntent(intent)
    }

    private fun consumeDebugPageRoute(intent: Intent?) {
        if (intent?.action != DEBUG_ACTION_OPEN_PAGE) return

        // Provider 可能先于 Compose 导航树启动，先暂存到首帧后执行。
        pendingDebugPageRoute = DebugPageRoute.from(intent.getStringExtra(DEBUG_EXTRA_PAGE))
        intent.action = null
    }

    private fun consumeDebugPlayerIntent(intent: Intent?) {
        if (intent?.action != DEBUG_ACTION_OPEN_PLAYER) return
        val uri = intent.data ?: return

        pendingDebugPlayerIntent = Intent(this, PlayerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = uri
            replaceExtras(intent.extras)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        intent.action = null
    }

    private fun navigateToDebugPage(
        navController: NavHostController,
        rootNavigationState: RootNavigationState,
        pageRoute: DebugPageRoute,
    ) {
        navController.popBackStack(RootPagerRoute, inclusive = false)
        when (pageRoute) {
            DebugPageRoute.HOME -> rootNavigationState.jumpTo(RootDestination.HOME)
            DebugPageRoute.SEARCH -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navController.navigateToSearch()
            }
            DebugPageRoute.RECYCLE_BIN -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navController.navigateToRecycleBinScreen()
            }
            DebugPageRoute.FAVORITES -> rootNavigationState.jumpTo(RootDestination.FAVORITES)
            DebugPageRoute.PLAYLISTS -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navController.navigateToPlaylists()
            }
            DebugPageRoute.HISTORY -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navController.navigateToHistory()
            }
            DebugPageRoute.CLOUD -> rootNavigationState.jumpTo(RootDestination.CLOUD)
            DebugPageRoute.SETTINGS -> rootNavigationState.jumpTo(RootDestination.SETTINGS)
            DebugPageRoute.SETTINGS_APPEARANCE -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToAppearancePreferences()
            }
            DebugPageRoute.SETTINGS_MEDIA_LIBRARY -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToMediaLibraryPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_FOLDERS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToFolderPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_THUMBNAILS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToThumbnailPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_PLAYER -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToPlayerPreferences()
            }
            DebugPageRoute.SETTINGS_PLAYER_CONTROLS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToPlayerControlsCustomize()
            }
            DebugPageRoute.SETTINGS_GESTURES -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToGesturePreferences()
            }
            DebugPageRoute.SETTINGS_DECODER -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToDecoderPreferences()
            }
            DebugPageRoute.SETTINGS_AUDIO -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToAudioPreferences()
            }
            DebugPageRoute.SETTINGS_SUBTITLE -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToSubtitlePreferences()
            }
            DebugPageRoute.SETTINGS_MCP -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToMcpPreferences()
            }
            DebugPageRoute.SETTINGS_GENERAL -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToGeneralPreferences()
            }
            DebugPageRoute.SETTINGS_ABOUT -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToAboutPreferences()
            }
            DebugPageRoute.SETTINGS_LIBRARIES -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToLibraries()
            }
            DebugPageRoute.SETTINGS_LOGS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navController.navigateToLogs()
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun MainAppContent(
        navigationBarStyle: NavigationBarStyle,
        hyperOsBottomBarWidthPercent: Int,
        hyperOsBottomBarHeightDp: Int,
        shouldBlurNavigationBar: Boolean,
        shouldShowCloudTab: Boolean,
        shouldEnablePredictiveBack: Boolean,
        onMediaAccessAvailable: () -> Unit,
        onAllFilesAccessGranted: () -> Unit,
    ) {
        var hasFinishedStoragePrompt by rememberSaveable { mutableStateOf(false) }
        var hasRequestedStoragePermission by rememberSaveable { mutableStateOf(false) }
        var hasDismissedAllFilesAccessDialog by rememberSaveable { mutableStateOf(false) }
        val storagePermissionState = rememberRuntimePermissionState(
            permission = storagePermission,
            onPermissionResult = { hasFinishedStoragePrompt = true },
        )
        var hasAllFilesAccess by remember {
            mutableStateOf(hasManageExternalStorageAccess())
        }

        LifecycleEventEffect(event = Lifecycle.Event.ON_START) {
            if (storagePermissionState.isGranted || hasRequestedStoragePermission) {
                hasFinishedStoragePrompt = true
                return@LifecycleEventEffect
            }
            hasRequestedStoragePermission = true
            storagePermissionState.launchPermissionRequest()
        }

        LaunchedEffect(storagePermissionState.isGranted, hasAllFilesAccess) {
            if (!storagePermissionState.isGranted && !hasAllFilesAccess) return@LaunchedEffect
            onMediaAccessAvailable()
        }

        LifecycleEventEffect(event = Lifecycle.Event.ON_RESUME) {
            val hasAccess = hasManageExternalStorageAccess()
            val didGainAllFilesAccess = !hasAllFilesAccess && hasAccess
            hasAllFilesAccess = hasAccess
            if (storagePermissionState.isGranted || hasAccess) {
                onMediaAccessAvailable()
            }
            if (didGainAllFilesAccess) {
                onAllFilesAccessGranted()
            }
        }

        val surfaceColor = MiuixTheme.colorScheme.surface
        val shouldUseTransparentNavigationBar = navigationBarStyle.canBlurBackground && shouldBlurNavigationBar && isRuntimeShaderSupported()
        NavigationBarColorEffect(
            activity = this@MainActivity,
            color = if (shouldUseTransparentNavigationBar) Color.Transparent else surfaceColor,
            shouldUseDarkIcons = surfaceColor.luminance() > 0.5f,
        )

        val shouldShowAllFilesAccessDialog = hasFinishedStoragePrompt &&
            !hasAllFilesAccess &&
            !hasDismissedAllFilesAccessDialog
        AppDialogHost(dialog = Unit.takeIf { shouldShowAllFilesAccessDialog }) {
            AllFilesAccessDialog(
                onDismissClick = { hasDismissedAllFilesAccessDialog = true },
                onGrantClick = {
                    startActivity(createManageExternalStorageAccessIntent(this@MainActivity))
                },
            )
        }

        AppUpdateDialogHost(
            viewModel = appUpdateViewModel,
            onInstallRequest = appUpdateInstaller::requestInstallation,
            onDownloadStarted = updateNotificationPermission::requestOnce,
        )

        val mainNavController = rememberMiuixNavController()
        val rootDestinations = rememberVisibleRootDestinations(shouldShowCloudTab = shouldShowCloudTab)
        // 返回栈会保留页面内容，捕获 State 以便根页即时响应外观设置。
        val rootNavigationState by rememberUpdatedState(rememberRootNavigationState(destinations = rootDestinations))
        val rootNavigationBarStyle by rememberUpdatedState(navigationBarStyle)
        val rootHyperOsWidthPercent by rememberUpdatedState(hyperOsBottomBarWidthPercent)
        val rootHyperOsHeightDp by rememberUpdatedState(hyperOsBottomBarHeightDp)
        val shouldBlurRootNavigationBar by rememberUpdatedState(shouldBlurNavigationBar)
        LaunchedEffect(mainNavController, rootNavigationState, pendingDebugPageRoute) {
            val pageRoute = pendingDebugPageRoute ?: return@LaunchedEffect
            navigateToDebugPage(
                navController = mainNavController,
                rootNavigationState = rootNavigationState,
                pageRoute = pageRoute,
            )
            pendingDebugPageRoute = null
        }
        LaunchedEffect(pendingDebugPlayerIntent) {
            val playerIntent = pendingDebugPlayerIntent ?: return@LaunchedEffect
            pendingDebugPlayerIntent = null
            startActivity(playerIntent)
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    testTagsAsResourceId = true
                },
            color = MiuixTheme.colorScheme.surface,
        ) {
            MiuixNavHost(
                modifier = Modifier.fillMaxSize(),
                navController = mainNavController,
                startDestination = RootPagerRoute,
                shouldEnablePredictiveBack = shouldEnablePredictiveBack,
            ) {
                miuixComposable<RootPagerRoute> {
                    RootScaffold(
                        rootNavigationState = rootNavigationState,
                        navigationBarStyle = rootNavigationBarStyle,
                        shouldBlurNavigationBar = shouldBlurRootNavigationBar,
                        hyperOsBottomBarWidthPercent = rootHyperOsWidthPercent,
                        hyperOsBottomBarHeightDp = rootHyperOsHeightDp,
                    ) { destination ->
                        when (destination) {
                            RootDestination.HOME -> MediaRootPage(
                                context = this@MainActivity,
                                navController = mainNavController,
                                onRootSelected = { target ->
                                    mainNavController.popBackStack(RootPagerRoute, inclusive = false)
                                    rootNavigationState.animateTo(target)
                                },
                            )
                            RootDestination.CLOUD -> CloudRootPage(navController = mainNavController)
                            RootDestination.FAVORITES -> FavoritesRootPage(
                                context = this@MainActivity,
                                navController = mainNavController,
                            )
                            RootDestination.SETTINGS -> SettingsRootPage(navController = mainNavController)
                        }
                    }
                }
                mediaDetailNavGraph(
                    context = this@MainActivity,
                    navController = mainNavController,
                    onRootSelected = { destination ->
                        rootNavigationState.jumpTo(destination)
                        if (destination == RootDestination.HOME) {
                            mainNavController.popBackStackWithTransition(RootPagerRoute)
                        } else {
                            mainNavController.popBackStack(RootPagerRoute, inclusive = false)
                        }
                    },
                )
                cloudDetailNavGraph(
                    context = this@MainActivity,
                    navController = mainNavController,
                )
                settingsDetailNavGraph(
                    navController = mainNavController,
                    appUpdateViewModel = appUpdateViewModel,
                )
            }
        }
    }

    private fun applySystemBars(
        shouldHideInRecents: Boolean,
        shouldUseDarkTheme: Boolean,
    ) {
        val systemBarScrim = resolvePrivacyPreviewScrim(shouldHideInRecents)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = systemBarScrim,
                darkScrim = systemBarScrim,
                detectDarkMode = { shouldUseDarkTheme },
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = systemBarScrim,
                darkScrim = systemBarScrim,
                detectDarkMode = { shouldUseDarkTheme },
            ),
        )
    }
}

internal data class BootstrapThemeResolution(
    val shouldUseDarkTheme: Boolean,
)

@Immutable
private data class MainShellPreferences(
    val themeConfig: ThemeConfig,
    val shouldUseDynamicColors: Boolean,
    val appScale: Float,
    val shouldPreventScreenshots: Boolean,
    val shouldHideInRecents: Boolean,
    val shouldBlurTopBar: Boolean,
    val topBarStyle: TopBarStyle,
    val navigationBarStyle: NavigationBarStyle,
    val popupMenuStyle: PopupMenuStyle,
    val hyperOsBottomBarWidthPercent: Int,
    val hyperOsBottomBarHeightDp: Int,
    val shouldBlurNavigationBar: Boolean,
    val shouldShowCloudTab: Boolean,
)

private fun ApplicationPreferences.toMainShellPreferences(): MainShellPreferences = MainShellPreferences(
    themeConfig = themeConfig,
    shouldUseDynamicColors = shouldUseDynamicColors,
    appScale = appScale,
    shouldPreventScreenshots = shouldPreventScreenshots,
    shouldHideInRecents = shouldHideInRecents,
    shouldBlurTopBar = shouldBlurTopBar,
    topBarStyle = topBarStyle,
    navigationBarStyle = navigationBarStyle,
    popupMenuStyle = popupMenuStyle,
    hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
    hyperOsBottomBarHeightDp = hyperOsBottomBarHeightDp,
    shouldBlurNavigationBar = shouldBlurNavigationBar,
    shouldShowCloudTab = shouldShowCloudTab,
)

internal fun resolveBootstrapTheme(
    themeConfig: ThemeConfig,
    isSystemDarkTheme: Boolean,
): BootstrapThemeResolution = when (themeConfig) {
    ThemeConfig.SYSTEM -> BootstrapThemeResolution(shouldUseDarkTheme = isSystemDarkTheme)
    ThemeConfig.OFF -> BootstrapThemeResolution(shouldUseDarkTheme = false)
    ThemeConfig.ON -> BootstrapThemeResolution(shouldUseDarkTheme = true)
}

private fun resolveBootstrapSplashThemeStyle(shouldUseDarkTheme: Boolean): Int = if (shouldUseDarkTheme) {
    one.only.player.R.style.Theme_OnlyPlayer_Splash_Dark
} else {
    one.only.player.R.style.Theme_OnlyPlayer_Splash_Light
}

private fun isSystemDarkTheme(configuration: Configuration): Boolean = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

@Composable
fun shouldUseDarkTheme(
    uiState: MainActivityUiState,
    bootstrapThemeConfig: ThemeConfig = ThemeConfig.SYSTEM,
): Boolean {
    val isSystemDarkTheme = isSystemInDarkTheme()
    val themeConfig = when (uiState) {
        MainActivityUiState.Loading -> bootstrapThemeConfig
        is MainActivityUiState.Success -> uiState.preferences.themeConfig
    }
    return resolveBootstrapTheme(
        themeConfig = themeConfig,
        isSystemDarkTheme = isSystemDarkTheme,
    ).shouldUseDarkTheme
}

@Composable
fun shouldUseDynamicTheming(
    uiState: MainActivityUiState,
    bootstrapShouldUseDynamicColors: Boolean = false,
): Boolean = when (uiState) {
    MainActivityUiState.Loading -> bootstrapShouldUseDynamicColors
    is MainActivityUiState.Success -> uiState.preferences.shouldUseDynamicColors
}

@Composable
private fun AllFilesAccessDialog(
    onDismissClick: () -> Unit,
    onGrantClick: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismissClick,
        title = stringResource(UiR.string.all_files_access_title),
        content = { Text(text = stringResource(UiR.string.all_files_access_required_desc)) },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("btn_all_files_access_cancel"),
                text = stringResource(UiR.string.cancel),
                onClick = onDismissClick,
            )
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("btn_all_files_access_grant"),
                text = stringResource(UiR.string.open_settings),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = onGrantClick,
            )
        },
    )
}

@Composable
private fun AppUpdateDialogHost(viewModel: AppUpdateViewModel, onInstallRequest: () -> Unit, onDownloadStarted: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    AppDialogHost(dialog = uiState.updateDialogInfo) { info ->
        val download = uiState.downloadState.takeIf { it.matchesPackage(info) } ?: AppUpdateDownloadState()
        LaunchedEffect(info) {
            if (info.downloadAsset == null) {
                Toast.makeText(context, UiR.string.update_download_missing_asset, Toast.LENGTH_LONG).show()
            }
        }
        AppUpdateDialog(
            info = info,
            downloadState = download,
            isStartingDownload = uiState.isStartingDownload,
            onUpdateClick = {
                when {
                    download.isReadyToInstall -> {
                        viewModel.dismissUpdate()
                        onInstallRequest()
                    }
                    download.downloadId >= 0L && download.status == AppUpdateDownloadStatus.DOWNLOADING -> {
                        viewModel.onEvent(AppUpdateUiEvent.CancelDownload(download.downloadId))
                    }
                    else -> {
                        viewModel.onEvent(AppUpdateUiEvent.DownloadUpdate)
                        onDownloadStarted()
                    }
                }
            },
            onIgnoreClick = { viewModel.onEvent(AppUpdateUiEvent.IgnoreUpdate) },
            onOpenReleaseClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.releaseUrl)))
                    viewModel.dismissUpdate()
                } catch (exception: Exception) {
                    Logger.error("AppUpdate", "Failed to open update release page", exception)
                    Toast.makeText(context, UiR.string.error_opening_link, Toast.LENGTH_SHORT).show()
                }
            },
            onDismissRequest = viewModel::dismissUpdate,
        )
    }
}
