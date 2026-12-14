package one.only.player

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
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
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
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
import one.only.player.core.model.AppPaletteStyle
import one.only.player.core.model.AppScale
import one.only.player.core.model.ApplicationPreferences
import one.only.player.core.model.ColorSource
import one.only.player.core.model.CouiColorMode
import one.only.player.core.model.CouiMaterialStyle
import one.only.player.core.model.DesignSystem
import one.only.player.core.model.Material3NavigationBarStyle
import one.only.player.core.model.Material3TopBarStyle
import one.only.player.core.model.MiuixColorMode
import one.only.player.core.model.NavigationBarStyle
import one.only.player.core.model.ThemeConfig
import one.only.player.core.model.TopBarStyle
import one.only.player.core.model.resolveIsDark
import one.only.player.core.ui.R as UiR
import one.only.player.core.ui.components.AppDialog
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.components.AppUpdateDialog
import one.only.player.core.ui.components.LocalTopBarBlur
import one.only.player.core.ui.components.LocalTopBarStyle
import one.only.player.core.ui.composables.rememberRuntimePermissionState
import one.only.player.core.ui.designsystem.components.AppSurface
import one.only.player.core.ui.designsystem.components.AppText
import one.only.player.core.ui.designsystem.components.AppTextButton
import one.only.player.core.ui.designsystem.components.rememberAppColors
import one.only.player.core.ui.extensions.scaledAppContext
import one.only.player.core.ui.navigation.AppNavHost
import one.only.player.core.ui.navigation.AppNavRegistry
import one.only.player.core.ui.navigation.AppNavigator
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.core.ui.theme.ResolvedAppearance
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
import one.only.player.settings.navigation.navigateToMediaLibraryPreferencesScreen
import one.only.player.settings.navigation.navigateToPlayerControlsCustomize
import one.only.player.settings.navigation.navigateToPlayerPreferences
import one.only.player.settings.navigation.navigateToSubtitlePreferences
import one.only.player.settings.navigation.navigateToThumbnailPreferencesScreen
import one.only.player.settings.screens.about.AppUpdateViewModel
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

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

    private val viewModel: MainViewModel by viewModels()
    private val appUpdateViewModel: AppUpdateViewModel by viewModels()
    private var pendingDebugPageRoute by mutableStateOf<DebugPageRoute?>(null)
    private var pendingDebugPlayerIntent by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDebugIntent(intent)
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

        // 只投影根壳层依赖的外观与隐私字段，避免排序、播放进度等偏好写入触发根树重组。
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

        setContent {
            val shouldUseDarkTheme = resolveBootstrapTheme(
                themeConfig = shellPreferences.themeConfig,
                isSystemDarkTheme = isSystemInDarkTheme(),
            ).shouldUseDarkTheme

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

            // 回栈与根导航状态建在主题分支之上，切换设计系统不丢失当前页面
            val backStack = rememberNavBackStack(RootPagerRoute)
            val navigator = remember(backStack) { AppNavigator(backStack) }
            val rootDestinations = rememberVisibleRootDestinations(
                shouldShowCloudTab = shellPreferences.shouldShowCloudTab,
            )
            val rootNavigationState = rememberRootNavigationState(destinations = rootDestinations)

            OnlyPlayerTheme(
                appearance = ResolvedAppearance(
                    isDark = shouldUseDarkTheme,
                    colorSource = shellPreferences.colorSource,
                    seedColor = Color(shellPreferences.seedColor),
                    paletteStyle = shellPreferences.paletteStyle,
                    designSystem = shellPreferences.designSystem,
                    couiColorMode = shellPreferences.couiColorMode,
                    couiMaterialStyle = shellPreferences.couiMaterialStyle,
                    miuixColorMode = shellPreferences.miuixColorMode,
                    material3TopBarStyle = shellPreferences.material3TopBarStyle,
                    material3NavigationBarStyle = shellPreferences.material3NavigationBarStyle,
                ),
            ) {
                CompositionLocalProvider(
                    LocalTopBarBlur provides shouldBlurTopBar,
                    LocalTopBarStyle provides shellPreferences.topBarStyle,
                ) {
                    AppSurface(
                        modifier = Modifier.fillMaxSize(),
                        color = rememberAppColors().surface,
                    ) {
                        MainAppContent(
                            backStack = backStack,
                            navigator = navigator,
                            rootNavigationState = rootNavigationState,
                            navigationBarStyle = shellPreferences.navigationBarStyle,
                            hyperOsBottomBarWidthPercent = shellPreferences.hyperOsBottomBarWidthPercent,
                            hyperOsBottomBarHeightDp = shellPreferences.hyperOsBottomBarHeightDp,
                            shouldBlurNavigationBar = shellPreferences.shouldBlurNavigationBar,
                            shouldShowCloudTab = shellPreferences.shouldShowCloudTab,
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
        navigator: AppNavigator,
        rootNavigationState: RootNavigationState,
        pageRoute: DebugPageRoute,
    ) {
        navigator.popBackStack(RootPagerRoute, inclusive = false)
        when (pageRoute) {
            DebugPageRoute.HOME -> rootNavigationState.jumpTo(RootDestination.HOME)
            DebugPageRoute.SEARCH -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navigator.navigateToSearch()
            }
            DebugPageRoute.RECYCLE_BIN -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navigator.navigateToRecycleBinScreen()
            }
            DebugPageRoute.FAVORITES -> rootNavigationState.jumpTo(RootDestination.FAVORITES)
            DebugPageRoute.PLAYLISTS -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navigator.navigateToPlaylists()
            }
            DebugPageRoute.HISTORY -> {
                rootNavigationState.jumpTo(RootDestination.HOME)
                navigator.navigateToHistory()
            }
            DebugPageRoute.CLOUD -> rootNavigationState.jumpTo(RootDestination.CLOUD)
            DebugPageRoute.SETTINGS -> rootNavigationState.jumpTo(RootDestination.SETTINGS)
            DebugPageRoute.SETTINGS_APPEARANCE -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToAppearancePreferences()
            }
            DebugPageRoute.SETTINGS_MEDIA_LIBRARY -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToMediaLibraryPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_FOLDERS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToFolderPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_THUMBNAILS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToThumbnailPreferencesScreen()
            }
            DebugPageRoute.SETTINGS_PLAYER -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToPlayerPreferences()
            }
            DebugPageRoute.SETTINGS_PLAYER_CONTROLS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToPlayerControlsCustomize()
            }
            DebugPageRoute.SETTINGS_GESTURES -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToGesturePreferences()
            }
            DebugPageRoute.SETTINGS_DECODER -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToDecoderPreferences()
            }
            DebugPageRoute.SETTINGS_AUDIO -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToAudioPreferences()
            }
            DebugPageRoute.SETTINGS_SUBTITLE -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToSubtitlePreferences()
            }
            DebugPageRoute.SETTINGS_GENERAL -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToGeneralPreferences()
            }
            DebugPageRoute.SETTINGS_ABOUT -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToAboutPreferences()
            }
            DebugPageRoute.SETTINGS_LIBRARIES -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToLibraries()
            }
            DebugPageRoute.SETTINGS_LOGS -> {
                rootNavigationState.jumpTo(RootDestination.SETTINGS)
                navigator.navigateToLogs()
            }
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    private fun MainAppContent(
        backStack: NavBackStack<NavKey>,
        navigator: AppNavigator,
        rootNavigationState: RootNavigationState,
        navigationBarStyle: NavigationBarStyle,
        hyperOsBottomBarWidthPercent: Int,
        hyperOsBottomBarHeightDp: Int,
        shouldBlurNavigationBar: Boolean,
        shouldShowCloudTab: Boolean,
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

        val surfaceColor = rememberAppColors().surface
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

        AppUpdateDialogHost(viewModel = appUpdateViewModel)

        // 返回栈会保留页面内容，捕获 State 以便根页即时响应外观设置。
        val currentRootNavigationState by rememberUpdatedState(rootNavigationState)
        val rootNavigationBarStyle by rememberUpdatedState(navigationBarStyle)
        val rootHyperOsWidthPercent by rememberUpdatedState(hyperOsBottomBarWidthPercent)
        val rootHyperOsHeightDp by rememberUpdatedState(hyperOsBottomBarHeightDp)
        val shouldBlurRootNavigationBar by rememberUpdatedState(shouldBlurNavigationBar)
        val registry = remember(navigator) {
            AppNavRegistry().apply {
                settingsDetailNavGraph(navigator = navigator, appUpdateViewModel = appUpdateViewModel)
                cloudDetailNavGraph(
                    context = this@MainActivity,
                    navigator = navigator,
                )
                mediaDetailNavGraph(
                    context = this@MainActivity,
                    navigator = navigator,
                    onRootSelected = { destination ->
                        currentRootNavigationState.jumpTo(destination)
                        navigator.popBackStack(RootPagerRoute, inclusive = false)
                    },
                )
            }
        }
        LaunchedEffect(navigator, currentRootNavigationState, pendingDebugPageRoute) {
            val pageRoute = pendingDebugPageRoute ?: return@LaunchedEffect
            navigateToDebugPage(
                navigator = navigator,
                rootNavigationState = currentRootNavigationState,
                pageRoute = pageRoute,
            )
            pendingDebugPageRoute = null
        }
        LaunchedEffect(pendingDebugPlayerIntent) {
            val playerIntent = pendingDebugPlayerIntent ?: return@LaunchedEffect
            pendingDebugPlayerIntent = null
            startActivity(playerIntent)
        }

        AppSurface(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    testTagsAsResourceId = true
                },
            color = rememberAppColors().surface,
        ) {
            AppNavHost(
                backStack = backStack,
                modifier = Modifier.fillMaxSize(),
            ) { key ->
                if (key is RootPagerRoute) {
                    RootScaffold(
                        rootNavigationState = currentRootNavigationState,
                        navigationBarStyle = rootNavigationBarStyle,
                        shouldBlurNavigationBar = shouldBlurRootNavigationBar,
                        hyperOsBottomBarWidthPercent = rootHyperOsWidthPercent,
                        hyperOsBottomBarHeightDp = rootHyperOsHeightDp,
                        showHomeSearchIsland = currentRootNavigationState.selectedDestination == RootDestination.HOME &&
                            backStack.size == 1,
                        onHomeSearchIslandClick = { navigator.navigateToSearch() },
                    ) { destination ->
                        when (destination) {
                            RootDestination.HOME -> MediaRootPage(
                                context = this@MainActivity,
                                navigator = navigator,
                                onRootSelected = { target ->
                                    navigator.popBackStack(RootPagerRoute, inclusive = false)
                                    rootNavigationState.animateTo(target)
                                },
                            )
                            RootDestination.CLOUD -> CloudRootPage(navigator = navigator)
                            RootDestination.FAVORITES -> FavoritesRootPage(
                                context = this@MainActivity,
                                navigator = navigator,
                            )
                            RootDestination.SETTINGS -> SettingsRootPage(navigator = navigator)
                        }
                    }
                } else {
                    registry.Content(key)
                }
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
    val colorSource: ColorSource,
    val seedColor: Long,
    val paletteStyle: AppPaletteStyle,
    val appScale: Float,
    val shouldPreventScreenshots: Boolean,
    val shouldHideInRecents: Boolean,
    val shouldBlurTopBar: Boolean,
    val topBarStyle: TopBarStyle,
    val navigationBarStyle: NavigationBarStyle,
    val hyperOsBottomBarWidthPercent: Int,
    val hyperOsBottomBarHeightDp: Int,
    val shouldBlurNavigationBar: Boolean,
    val shouldShowCloudTab: Boolean,
    val designSystem: DesignSystem,
    val couiColorMode: CouiColorMode,
    val couiMaterialStyle: CouiMaterialStyle,
    val miuixColorMode: MiuixColorMode,
    val material3TopBarStyle: Material3TopBarStyle,
    val material3NavigationBarStyle: Material3NavigationBarStyle,
)

private fun ApplicationPreferences.toMainShellPreferences(): MainShellPreferences = MainShellPreferences(
    themeConfig = themeConfig,
    colorSource = colorSource,
    seedColor = seedColor,
    paletteStyle = paletteStyle,
    appScale = appScale,
    shouldPreventScreenshots = shouldPreventScreenshots,
    shouldHideInRecents = shouldHideInRecents,
    shouldBlurTopBar = shouldBlurTopBar,
    topBarStyle = topBarStyle,
    navigationBarStyle = navigationBarStyle,
    hyperOsBottomBarWidthPercent = hyperOsBottomBarWidthPercent,
    hyperOsBottomBarHeightDp = hyperOsBottomBarHeightDp,
    shouldBlurNavigationBar = shouldBlurNavigationBar,
    shouldShowCloudTab = shouldShowCloudTab,
    designSystem = designSystem,
    couiColorMode = couiColorMode,
    couiMaterialStyle = couiMaterialStyle,
    miuixColorMode = miuixColorMode,
    material3TopBarStyle = material3TopBarStyle,
    material3NavigationBarStyle = material3NavigationBarStyle,
)

internal fun resolveBootstrapTheme(
    themeConfig: ThemeConfig,
    isSystemDarkTheme: Boolean,
): BootstrapThemeResolution = BootstrapThemeResolution(
    shouldUseDarkTheme = themeConfig.resolveIsDark(isSystemDarkTheme),
)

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
private fun AllFilesAccessDialog(
    onDismissClick: () -> Unit,
    onGrantClick: () -> Unit,
) {
    AppDialog(
        onDismissRequest = onDismissClick,
        title = stringResource(UiR.string.all_files_access_title),
        content = { AppText(text = stringResource(UiR.string.all_files_access_required_desc)) },
        dismissButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_all_files_access_cancel"),
                text = stringResource(UiR.string.cancel),
                onClick = onDismissClick,
            )
        },
        confirmButton = {
            AppTextButton(
                modifier = Modifier.testTag("btn_all_files_access_grant"),
                text = stringResource(UiR.string.open_settings),
                isPrimary = true,
                onClick = onGrantClick,
            )
        },
    )
}

@Composable
private fun AppUpdateDialogHost(viewModel: AppUpdateViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    AppDialogHost(dialog = uiState.updateDialogInfo) { info ->
        AppUpdateDialog(
            info = info,
            onDismissRequest = viewModel::dismissUpdate,
        )
    }
}
