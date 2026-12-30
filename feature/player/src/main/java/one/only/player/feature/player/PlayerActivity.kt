package one.only.player.feature.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.graphics.createBitmap
import androidx.core.util.Consumer
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import one.only.player.core.common.Logger
import one.only.player.core.common.PlaybackProgressLog
import one.only.player.core.common.extensions.applyPrivacyProtection
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.common.extensions.getFilenameFromUri
import one.only.player.core.common.extensions.getMediaContentUri
import one.only.player.core.common.extensions.isAudioExtension
import one.only.player.core.common.extensions.isSubtitleExtension
import one.only.player.core.common.extensions.scanFileForContentUri
import one.only.player.core.common.extensions.toDocumentTreeRootUri
import one.only.player.core.common.extensions.toPrivateLogSummary
import one.only.player.core.common.storagePermission
import one.only.player.core.datastore.readPersistedApplicationPreferences
import one.only.player.core.media.container.isMpegTsStream
import one.only.player.core.media.sync.MediaSynchronizer
import one.only.player.core.model.AppScale
import one.only.player.core.model.PictureInPictureMode
import one.only.player.core.model.StoragePath
import one.only.player.core.model.ThemeConfig
import one.only.player.core.ui.components.AppDialogHost
import one.only.player.core.ui.extensions.scaledAppContext
import one.only.player.core.ui.theme.OnlyPlayerTheme
import one.only.player.feature.player.extensions.OpenDocumentWithInitialUri
import one.only.player.feature.player.extensions.copy
import one.only.player.feature.player.extensions.isAtEndOfCurrentMediaItem
import one.only.player.feature.player.extensions.isCurrentMediaItemLast
import one.only.player.feature.player.extensions.isExplicitPlaybackQueue
import one.only.player.feature.player.extensions.registerForSuspendActivityResult
import one.only.player.feature.player.extensions.rememberedActivityOrientation
import one.only.player.feature.player.extensions.setExtras
import one.only.player.feature.player.extensions.toActivityOrientation
import one.only.player.feature.player.extensions.toOnlineSubtitleMessageResId
import one.only.player.feature.player.extensions.uriToSubtitleConfiguration
import one.only.player.feature.player.service.CustomCommands
import one.only.player.feature.player.service.PlayerService
import one.only.player.feature.player.service.VideoFormatInfo
import one.only.player.feature.player.service.addAudioTrack
import one.only.player.feature.player.service.addSubtitleTrack
import one.only.player.feature.player.service.hideCustomPictureInPicture
import one.only.player.feature.player.service.removeAudioTrack
import one.only.player.feature.player.service.removeSubtitleTrack
import one.only.player.feature.player.service.showCustomPictureInPicture
import one.only.player.feature.player.service.stopPlayerSession
import one.only.player.feature.player.state.OnlineSubtitleEvent
import one.only.player.feature.player.subtitle.EmptyOnlineSubtitleException
import one.only.player.feature.player.subtitle.InvalidOnlineSubtitleException
import one.only.player.feature.player.subtitle.OnlineSubtitleRepository
import one.only.player.feature.player.subtitle.OnlineSubtitleTooLargeException
import one.only.player.feature.player.ui.NotificationPermissionDialog
import one.only.player.feature.player.ui.SubtitleSaveConflictDialog
import one.only.player.feature.player.utils.PlayerApi

internal data class PlaybackPlaylist(
    val items: List<String>,
    val currentIndex: Int,
)

internal data class PlaybackTarget(
    val sourceUriString: String,
    val playbackUriString: String,
    val currentPath: StoragePath?,
)

internal fun PlaybackPlaylist.limitSizeAroundCurrent(maxSize: Int): PlaybackPlaylist {
    require(maxSize > 0)
    if (items.size <= maxSize) return this

    val safeCurrentIndex = currentIndex.coerceIn(0, items.lastIndex)
    val startIndex = (safeCurrentIndex - maxSize / 2).coerceIn(0, items.size - maxSize)
    val windowItems = items.subList(startIndex, startIndex + maxSize).toList()
    return PlaybackPlaylist(
        items = windowItems,
        currentIndex = safeCurrentIndex - startIndex,
    )
}

internal fun buildPlaybackPlaylistFromItems(
    playlistItems: List<String>,
    playbackTarget: PlaybackTarget,
): PlaybackPlaylist {
    if (playlistItems.isEmpty()) {
        return PlaybackPlaylist(
            items = listOf(playbackTarget.playbackUriString),
            currentIndex = 0,
        )
    }

    val currentIndex = playlistItems.indexOfFirst { uriString ->
        uriString == playbackTarget.playbackUriString ||
            uriString == playbackTarget.sourceUriString
    }
    if (currentIndex >= 0) {
        return PlaybackPlaylist(
            items = playlistItems,
            currentIndex = currentIndex,
        )
    }

    return PlaybackPlaylist(
        items = listOf(playbackTarget.playbackUriString) + playlistItems,
        currentIndex = 0,
    )
}

internal fun buildPlaybackPlaylist(
    playlistVideos: List<one.only.player.core.model.Video>,
    playbackTarget: PlaybackTarget,
): PlaybackPlaylist {
    if (playlistVideos.isEmpty()) {
        return PlaybackPlaylist(
            items = listOf(playbackTarget.playbackUriString),
            currentIndex = 0,
        )
    }

    val currentIndex = playlistVideos.indexOfFirst { video ->
        video.uriString == playbackTarget.playbackUriString ||
            video.uriString == playbackTarget.sourceUriString ||
            (playbackTarget.currentPath != null && StoragePath.of(video.path) == playbackTarget.currentPath)
    }
    if (currentIndex >= 0) {
        return PlaybackPlaylist(
            items = playlistVideos.map { video -> video.uriString },
            currentIndex = currentIndex,
        )
    }

    return buildPlaybackPlaylistFromItems(
        playlistItems = playlistVideos.map { video -> video.uriString },
        playbackTarget = playbackTarget,
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
@AndroidEntryPoint
open class PlayerActivity : AppCompatActivity() {

    private var appliedAppScale = AppScale.DEFAULT

    override fun attachBaseContext(newBase: Context) {
        appliedAppScale = AppScale.quantize(newBase.readPersistedApplicationPreferences().appScale)
        super.attachBaseContext(scaledAppContext(newBase, appliedAppScale))
        Logger.info("AppScale", "PlayerActivity scale=$appliedAppScale densityDpi=${resources.configuration.densityDpi} fontScale=${resources.configuration.fontScale}")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (appliedAppScale != AppScale.DEFAULT) recreateForAppScale()
    }

    private fun recreateForAppScale() {
        // 在 Controller 断开前撤销旧 Surface；重建后 prepare 沿用队列、位置和播放意图。
        mediaController?.run {
            clearVideoSurface()
            stop()
        }
        recreate()
    }

    companion object {
        private const val TAG = "PlayerActivity"
        private const val MAX_MEDIA3_PLAYLIST_ITEMS = 500
        const val EXTRA_LAUNCH_ORIENTATION = "one.only.player.extra.LAUNCH_ORIENTATION"
        private var activeInstanceRef: WeakReference<PlayerActivity>? = null

        private val SUBTITLE_DOCUMENT_MIME_TYPES = arrayOf(
            "application/octet-stream",
            "application/ttml+xml",
            "application/x-ass",
            "application/x-subrip",
            "application/x-ssa",
            "audio/aac",
            "text/*",
            "text/plain",
            "text/srt",
            "text/vtt",
            "text/x-ass",
            "text/x-ssa",
        )

        private val AUDIO_DOCUMENT_MIME_TYPES = arrayOf(
            "audio/*",
            "application/ogg",
            "application/x-flac",
            "application/octet-stream",
        )
    }

    @Inject
    lateinit var mediaSynchronizer: MediaSynchronizer

    @Inject
    lateinit var onlineSubtitleRepository: OnlineSubtitleRepository

    private val viewModel: PlayerViewModel by viewModels()
    private val subtitlePanelViewModel: SubtitlePanelViewModel by viewModels()
    val playerPreferences get() = viewModel.uiState.value.playerPreferences

    private val onWindowAttributesChangedListener = CopyOnWriteArrayList<Consumer<WindowManager.LayoutParams?>>()

    private var isPlaybackFinished = false
    private var hasPausedAtEndOfQueue = false
    private var shouldPlayInBackground: Boolean = false
    private var isReplacedByNewInstance = false

    @Volatile
    private var isPreparingNewMedia = false
    private var isIntentNew: Boolean = true
    private var keyboardEventHandler: ((KeyEvent) -> Boolean)? = null

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var videoOutputGeneration by mutableLongStateOf(0L)
    private lateinit var playerApi: PlayerApi

    private val playbackStateListener: Player.Listener = playbackStateListener()

    private val subtitleFileSuspendLauncher = registerForSuspendActivityResult(OpenDocumentWithInitialUri())
    private val audioFileSuspendLauncher = registerForSuspendActivityResult(OpenDocumentWithInitialUri())
    private val subtitleFontsLauncher = registerForActivityResult(OpenMultipleDocuments()) { subtitlePanelViewModel.importFonts(it) }
    private val subtitleFontDirectoryLauncher = registerForActivityResult(OpenDocumentTree()) { subtitlePanelViewModel.importFontDirectory(it) }
    private val subtitleDirectoryLauncher = registerForActivityResult(OpenDocumentTree()) { subtitlePanelViewModel.selectDirectory(it) }
    private val subtitleExportLauncher = registerForActivityResult(
        object : CreateDocument("application/octet-stream") {
            override fun createIntent(context: Context, input: String): Intent = super.createIntent(context, input).apply {
                type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(input.substringAfterLast('.').lowercase())
                    ?: "application/octet-stream"
            }
        },
    ) { destination ->
        viewModel.finishSubtitleExport(destination)
    }
    private val notificationPermission = PlayerNotificationPermission(this)
    private val mediaPermissionLauncher = registerForActivityResult(RequestPermission()) { isGranted ->
        if (!isGranted) return@registerForActivityResult

        lifecycleScope.launch {
            maybeInitControllerFuture()
            mediaController = controllerFuture?.await()
            mediaController?.hideCustomPictureInPicture()
            mediaController?.run {
                updateKeepScreenOnFlag()
                addListener(playbackStateListener)
                startPlayback()
            }
            notificationPermission.requestOnce()
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        isIntentNew = savedInstanceState == null
        val launchOrientation = intent.launchOrientationExtra().takeIf { savedInstanceState == null }
        launchOrientation?.let(::applyRequestedOrientation)
        super.onCreate(savedInstanceState)
        // 单播放会话只保留一个活跃播放页，跨任务栈切换后输出始终由唯一活跃播放页持有。
        val previousInstance = activeInstanceRef?.get()
        if (previousInstance != null && previousInstance !== this && !previousInstance.isFinishing && !previousInstance.isDestroyed) {
            previousInstance.finishAsReplaced()
        }
        activeInstanceRef = WeakReference(this)
        applyPrivacyProtection(
            shouldPreventScreenshots = viewModel.uiState.value.shouldPreventScreenshots,
            shouldHideInRecents = viewModel.uiState.value.shouldHideInRecents,
        )
        if (savedInstanceState == null && launchOrientation == null) {
            applyConfiguredOrientation()
        }
        // 播放页系统栏保持全透明；最近任务隐藏由 TaskDescription 承载，API 35+ 的黑条由此消除。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(subtitlePanelViewModel) {
                subtitlePanelViewModel.messages.collect { showToast(it) }
            }
            LaunchedEffect(uiState.applicationPreferences.appScale) {
                if (AppScale.quantize(uiState.applicationPreferences.appScale) != appliedAppScale) recreateForAppScale()
            }
            var player by remember { mutableStateOf<MediaController?>(null) }
            var isTakingScreenshot by remember { mutableStateOf(false) }

            LifecycleStartEffect(
                uiState.shouldPreventScreenshots,
                uiState.shouldHideInRecents,
            ) {
                this@PlayerActivity.applyPrivacyProtection(
                    shouldPreventScreenshots = uiState.shouldPreventScreenshots,
                    shouldHideInRecents = uiState.shouldHideInRecents,
                )
                onStopOrDispose {}
            }

            LifecycleStartEffect(Unit) {
                maybeInitControllerFuture()
                lifecycleScope.launch {
                    val controller = controllerFuture?.await()
                    controller?.hideCustomPictureInPicture()
                    videoOutputGeneration = controller?.sessionExtras?.getLong(CustomCommands.VIDEO_OUTPUT_GENERATION_KEY) ?: 0L
                    player = controller
                }

                onStopOrDispose {
                    player = null
                }
            }

            LaunchedEffect(Unit) {
                viewModel.subtitleExportResults.collect { isSaved ->
                    showToast(
                        if (isSaved) one.only.player.core.ui.R.string.subtitle_saved else one.only.player.core.ui.R.string.subtitle_save_failed,
                    )
                }
            }

            LaunchedEffect(player) {
                val activePlayer = player ?: return@LaunchedEffect
                viewModel.onlineSubtitleEvents.collect { event ->
                    if (activePlayer.currentMediaItem?.mediaId != event.mediaId) return@collect
                    val messageResId = when (event) {
                        is OnlineSubtitleEvent.Saved -> attachOnlineSubtitle(event.uri, event.mediaId)
                        is OnlineSubtitleEvent.Failed -> event.cause.toOnlineSubtitleMessageResId()
                    }
                    showToast(messageResId)
                }
            }

            OnlyPlayerTheme(
                shouldUseDarkTheme = when (uiState.applicationPreferences.themeConfig) {
                    ThemeConfig.SYSTEM -> isSystemInDarkTheme()
                    ThemeConfig.OFF -> false
                    ThemeConfig.ON -> true
                },
                shouldUseDynamicColor = uiState.applicationPreferences.shouldUseDynamicColors,
            ) {
                MediaPlayerScreen(
                    modifier = Modifier.semantics {
                        testTagsAsResourceId = true
                    },
                    player = player,
                    videoOutputGeneration = videoOutputGeneration,
                    viewModel = viewModel,
                    subtitlePanelViewModel = subtitlePanelViewModel,
                    playerPreferences = uiState.playerPreferences ?: return@OnlyPlayerTheme,
                    externalSubtitleFontSource = uiState.externalSubtitleFontSource,
                    onSelectSubtitleClick = ::chooseLocalSubtitle,
                    onSelectAudioTrackClick = ::chooseLocalAudioTrack,
                    onRemoveAudioTrackClick = ::removeAddedAudioTrack,
                    onAddOnlineSubtitleClick = ::addOnlineSubtitle,
                    onSaveSubtitleClick = ::saveSubtitle,
                    onRemoveSubtitleClick = ::removeAddedSubtitle,
                    onUndoSubtitleRemoval = ::undoSubtitleRemoval,
                    onSaveSubtitleToLibrary = { subtitlePanelViewModel.saveToDirectory(it, onChooseDirectory = ::chooseSubtitleDirectory) },
                    onImportSubtitleFonts = {
                        subtitlePanelViewModel.setPickerOpen(true)
                        subtitleFontsLauncher.launch(arrayOf("*/*"))
                    },
                    onImportSubtitleFontDirectory = {
                        subtitlePanelViewModel.setPickerOpen(true)
                        subtitleFontDirectoryLauncher.launch(null)
                    },
                    onSelectSubtitleDirectory = ::chooseSubtitleDirectory,
                    onBackClick = { finishAndStopPlayerSession() },
                    onPlayInBackgroundClick = {
                        notificationPermission.playInBackground {
                            shouldPlayInBackground = true
                            finish()
                        }
                    },
                    isTakingScreenshot = isTakingScreenshot,
                    onScreenshotClick = screenshotClick@{
                        if (isTakingScreenshot) return@screenshotClick
                        lifecycleScope.launch {
                            isTakingScreenshot = true
                            try {
                                val messageResId = runCatching {
                                    if (saveCurrentFrameScreenshot()) {
                                        one.only.player.core.ui.R.string.screenshot_saved
                                    } else {
                                        one.only.player.core.ui.R.string.screenshot_failed
                                    }
                                }.getOrElse {
                                    Logger.error(TAG, "Failed to take screenshot", it)
                                    one.only.player.core.ui.R.string.screenshot_failed
                                }
                                Toast.makeText(this@PlayerActivity, messageResId, Toast.LENGTH_SHORT).show()
                            } finally {
                                isTakingScreenshot = false
                            }
                        }
                    },
                    onKeyboardEventHandlerChanged = { handler ->
                        keyboardEventHandler = handler
                    },
                )
                SubtitleSaveConflictDialog(subtitlePanelViewModel, ::chooseSubtitleDirectory)
                AppDialogHost(dialog = Unit.takeIf { notificationPermission.isSettingsDialogVisible }) {
                    NotificationPermissionDialog(
                        onOpenSettings = notificationPermission::openSettings,
                        onDismissRequest = notificationPermission::dismissDialog,
                    )
                }
            }
        }

        playerApi = PlayerApi(this)
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch(Dispatchers.IO) {
            onlineSubtitleRepository.migrateCachedSubtitles()
        }
        lifecycleScope.launch {
            if (!ensureMediaPermission()) return@launch

            maybeInitControllerFuture()
            mediaController = controllerFuture?.await()
            mediaController?.hideCustomPictureInPicture()

            mediaController?.run {
                updateKeepScreenOnFlag()
                addListener(playbackStateListener)
                startPlayback()
            }
            notificationPermission.requestOnce()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        maybeEnterCustomPictureInPicture()
    }

    override fun onStop() {
        keyboardEventHandler = null
        mediaController?.run {
            viewModel.shouldPlayWhenReady = playWhenReady
            removeListener(playbackStateListener)
        }
        if (!isReplacedByNewInstance) {
            val shouldPlayInBackground = shouldPlayInBackground || playerPreferences?.shouldAutoPlayInBackground == true
            if (isChoosingExternalFile || !shouldPlayInBackground) {
                mediaController?.pause()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode) {
                finish()
                if (!shouldPlayInBackground) {
                    mediaController?.stopPlayerSession()
                }
            }
        }

        if (!isChoosingExternalFile) releaseController()
        super.onStop()
    }

    override fun onDestroy() {
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        releaseController()
        super.onDestroy()
    }

    private val isChoosingExternalFile: Boolean
        get() = subtitleFileSuspendLauncher.isAwaitingResult ||
            audioFileSuspendLauncher.isAwaitingResult ||
            subtitlePanelViewModel.isPickerOpen ||
            viewModel.isChoosingSubtitleDestination

    private fun releaseController() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        mediaController = null
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyboardEventHandler?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun maybeInitControllerFuture() {
        if (controllerFuture == null) {
            val sessionToken = SessionToken(applicationContext, ComponentName(applicationContext, PlayerService::class.java))
            controllerFuture = MediaController.Builder(applicationContext, sessionToken)
                .setListener(object : MediaController.Listener {
                    override fun onExtrasChanged(
                        controller: MediaController,
                        extras: Bundle,
                    ) {
                        videoOutputGeneration = extras.getLong(CustomCommands.VIDEO_OUTPUT_GENERATION_KEY)
                    }
                })
                .buildAsync()
        }
    }

    private fun addOnlineSubtitle(subtitleUrl: String) {
        if (subtitleUrl.isBlank()) {
            showToast(one.only.player.core.ui.R.string.online_subtitle_empty)
            return
        }

        lifecycleScope.launch {
            Logger.debug(TAG, "Add online subtitle requested: ${subtitleUrl.toLogSummary()}")
            val messageResId = try {
                maybeInitControllerFuture()
                val controller = controllerFuture?.await() ?: error("MediaController is unavailable")
                val mediaId = controller.currentMediaItem?.mediaId ?: return@launch
                val downloadedSubtitle = withContext(Dispatchers.IO) {
                    onlineSubtitleRepository.downloadSubtitle(subtitleUrl)
                }
                attachOnlineSubtitle(downloadedSubtitle.uri, mediaId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: InvalidOnlineSubtitleException) {
                one.only.player.core.ui.R.string.online_subtitle_unsupported_url
            } catch (exception: OnlineSubtitleTooLargeException) {
                one.only.player.core.ui.R.string.online_subtitle_too_large
            } catch (exception: EmptyOnlineSubtitleException) {
                one.only.player.core.ui.R.string.online_subtitle_empty
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to add online subtitle", exception)
                one.only.player.core.ui.R.string.online_subtitle_download_failed
            }
            showToast(messageResId)
        }
    }

    private suspend fun attachOnlineSubtitle(
        uri: Uri,
        mediaId: String,
    ): Int = try {
        maybeInitControllerFuture()
        val controller = controllerFuture?.await() ?: error("MediaController is unavailable")
        val result = controller.addSubtitleTrack(uri, mediaId).await()
        check(result.resultCode == androidx.media3.session.SessionResult.RESULT_SUCCESS)
        subtitlePanelViewModel.saveOnlineSubtitle(uri)
        one.only.player.core.ui.R.string.online_subtitle_added
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Logger.error(TAG, "Failed to attach searched subtitle", exception)
        one.only.player.core.ui.R.string.online_subtitle_download_failed
    }

    private fun chooseLocalSubtitle() {
        lifecycleScope.launch {
            val mediaId = mediaController?.currentMediaItem?.mediaId ?: return@launch
            try {
                val uri = subtitleFileSuspendLauncher.launch(
                    OpenDocumentWithInitialUri.Input(
                        mimeTypes = SUBTITLE_DOCUMENT_MIME_TYPES,
                        initialUri = playerPreferences?.subtitleDirectory?.takeIf { it.shouldOpenFromDirectory }?.uri?.let(Uri::parse)?.toDocumentTreeRootUri()
                            ?: IntentCompat.getParcelableExtra(intent, "initial_subtitle_directory_uri", Uri::class.java),
                    ),
                ) ?: return@launch
                if (!isSupportedSubtitleDocument(uri)) {
                    showToast(one.only.player.core.ui.R.string.local_subtitle_unsupported)
                    return@launch
                }
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                maybeInitControllerFuture()
                val controller = controllerFuture?.await() ?: return@launch
                val result = controller.addSubtitleTrack(uri, mediaId).await()
                check(result.resultCode == SessionResult.RESULT_SUCCESS) { "Unable to attach selected subtitle" }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to add local subtitle", exception)
                showToast(one.only.player.core.ui.R.string.subtitle_load_failed)
            }
        }
    }

    private fun chooseLocalAudioTrack() {
        lifecycleScope.launch {
            val mediaId = mediaController?.currentMediaItem?.mediaId ?: return@launch
            try {
                val uri = audioFileSuspendLauncher.launch(
                    OpenDocumentWithInitialUri.Input(
                        mimeTypes = AUDIO_DOCUMENT_MIME_TYPES,
                        initialUri = null,
                    ),
                ) ?: return@launch
                if (!isSupportedAudioDocument(uri)) {
                    showToast(one.only.player.core.ui.R.string.local_audio_unsupported)
                    return@launch
                }
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.onFailure { exception ->
                    Logger.debug(TAG, "Persistable read permission unavailable for external audio: ${exception.message}")
                }
                val label = getFilenameFromUri(uri).ifBlank { uri.lastPathSegment.orEmpty() }
                maybeInitControllerFuture()
                val controller = controllerFuture?.await() ?: return@launch
                val result = controller.addAudioTrack(uri, label, mediaId).await()
                check(result.resultCode == SessionResult.RESULT_SUCCESS) { "Unable to attach selected audio track" }
                showToast(one.only.player.core.ui.R.string.audio_track_added)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to add local audio track", exception)
                showToast(one.only.player.core.ui.R.string.audio_track_load_failed)
            }
        }
    }

    private fun removeAddedAudioTrack(audioTrackId: String) {
        lifecycleScope.launch {
            try {
                maybeInitControllerFuture()
                val controller = controllerFuture?.await() ?: return@launch
                val mediaId = controller.currentMediaItem?.mediaId ?: return@launch
                val result = controller.removeAudioTrack(audioTrackId, mediaId).await()
                check(result.resultCode == SessionResult.RESULT_SUCCESS) { "Unable to remove selected audio track" }
                showToast(one.only.player.core.ui.R.string.audio_track_removed)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to remove external audio track", exception)
                showToast(one.only.player.core.ui.R.string.audio_track_remove_failed)
            }
        }
    }

    private fun chooseSubtitleDirectory() {
        subtitlePanelViewModel.setPickerOpen(true)
        subtitleDirectoryLauncher.launch(playerPreferences?.subtitleDirectory?.uri?.let(Uri::parse)?.toDocumentTreeRootUri())
    }

    private fun saveSubtitle(subtitleId: String) {
        lifecycleScope.launch {
            try {
                val filename = viewModel.prepareSubtitleExport(subtitleId) ?: return@launch
                subtitleExportLauncher.launch(filename)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                viewModel.finishSubtitleExport(null)
                Logger.error(TAG, "Failed to open subtitle export destination", exception)
                showToast(one.only.player.core.ui.R.string.subtitle_save_failed)
            }
        }
    }

    private fun removeAddedSubtitle(subtitleId: String) {
        lifecycleScope.launch {
            try {
                maybeInitControllerFuture()
                val controller = controllerFuture?.await() ?: return@launch
                val mediaId = controller.currentMediaItem?.mediaId ?: return@launch
                val result = controller.removeSubtitleTrack(subtitleId, mediaId).await()
                check(result.resultCode == androidx.media3.session.SessionResult.RESULT_SUCCESS)
                subtitlePanelViewModel.rememberRemoval(mediaId, subtitleId)
                showToast(one.only.player.core.ui.R.string.subtitle_removed)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to remove external subtitle", exception)
                showToast(one.only.player.core.ui.R.string.subtitle_remove_failed)
            }
        }
    }

    private fun undoSubtitleRemoval() {
        val removed = subtitlePanelViewModel.state.value.removedSubtitle ?: return
        lifecycleScope.launch {
            try {
                val controller = controllerFuture?.await() ?: return@launch
                val result = controller.addSubtitleTrack(Uri.parse(removed.subtitleId), removed.mediaId).await()
                check(result.resultCode == SessionResult.RESULT_SUCCESS) { "Unable to restore subtitle" }
                subtitlePanelViewModel.clearRemoval()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Logger.error(TAG, "Failed to restore removed subtitle", exception)
                showToast(one.only.player.core.ui.R.string.subtitle_load_failed)
            }
        }
    }

    private fun showToast(messageResId: Int) {
        Toast.makeText(this@PlayerActivity, messageResId, Toast.LENGTH_SHORT).show()
    }

    private fun isSupportedSubtitleDocument(uri: Uri): Boolean {
        val fileName = getFilenameFromUri(uri)
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        return extension.isSubtitleExtension()
    }

    private fun isSupportedAudioDocument(uri: Uri): Boolean {
        val mimeType = contentResolver.getType(uri)
        if (mimeType?.startsWith("audio/") == true) return true
        val fileName = getFilenameFromUri(uri)
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
        return extension.isAudioExtension()
    }

    private fun String.toLogSummary(): String {
        val uri = Uri.parse(this)
        val extension = uri.lastPathSegment?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase().orEmpty()
        return "scheme=${uri.scheme.orEmpty()} host=${uri.host.orEmpty()} extension=$extension"
    }

    private fun startPlayback() {
        val uri = intent.data ?: return

        val isReturningFromBackground = !isIntentNew && mediaController?.currentMediaItem != null
        val isNewUriTheCurrentMediaItem = mediaController?.currentMediaItem?.localConfiguration?.uri.toString() == uri.toString()
        val hasExplicitPlaylist = playerApi.getPlaylist().isNotEmpty()

        if (isReturningFromBackground || (isNewUriTheCurrentMediaItem && !hasExplicitPlaylist)) {
            Logger.info(
                TAG,
                "startPlayback reused current item returning=$isReturningFromBackground same=$isNewUriTheCurrentMediaItem uri=${uri.toPrivateLogSummary()}",
            )
            mediaController?.prepare()
            if (isReturningFromBackground) {
                mediaController?.playWhenReady = viewModel.shouldPlayWhenReady
            }
            return
        }

        isIntentNew = false
        isPreparingNewMedia = true

        lifecycleScope.launch {
            playVideo(uri)
        }
    }

    private suspend fun playVideo(uri: Uri) = withContext(Dispatchers.Default) {
        val t0 = System.currentTimeMillis()
        Logger.info(TAG, "playVideo start uri=${uri.toPrivateLogSummary()}")

        val playbackTarget: PlaybackTarget
        val requestHeaders: Map<String, String>
        try {
            val playbackUri = resolvePlaybackUri(uri)
            requestHeaders = buildRequestHeadersFromIntent()
            val t1 = System.currentTimeMillis()
            Logger.info(TAG, "playVideo resolveUri=${t1 - t0}ms resolved=${playbackUri.toPrivateLogSummary()}")

            playbackTarget = PlaybackTarget(
                sourceUriString = uri.toString(),
                playbackUriString = playbackUri.toString(),
                currentPath = playbackUri.path?.takeIf { playbackUri.scheme == "file" }
                    ?.canonicalPathOrSelf()?.let(StoragePath::of),
            )
            val currentMediaItem = buildMediaItem(
                uriString = playbackUri.toString(),
                requestHeaders = requestHeaders,
                isCurrentItem = true,
                localParentPath = null,
            )

            withContext(Dispatchers.Main) {
                mediaController?.run {
                    // 显式从索引 0 设置媒体，MediaController 从新队列起点解析，旧队列索引 >= 1 的越界误判与同步 STATE_ENDED 由此排除。
                    setMediaItems(listOf(currentMediaItem), 0, playerApi.position?.toLong() ?: C.TIME_UNSET)
                    playWhenReady = viewModel.shouldPlayWhenReady
                    prepare()
                    Logger.info(TAG, "playVideo prepare total=${System.currentTimeMillis() - t0}ms")
                }
            }
        } finally {
            isPreparingNewMedia = false
        }

        if (uri.scheme == "file") {
            uri.path?.let { path ->
                lifecycleScope.launch(Dispatchers.IO) {
                    mediaSynchronizer.registerManualVideoPath(path)
                    Logger.info(TAG, "playVideo registeredManualPath=${path.toPrivateLogSummary()}")
                }
            }
        }

        appendPlaylistAfterCurrent(
            playbackTarget = playbackTarget,
            requestHeaders = requestHeaders,
            startedAtMs = t0,
            playlistStartedAtMs = System.currentTimeMillis(),
        )
    }

    private suspend fun appendPlaylistAfterCurrent(
        playbackTarget: PlaybackTarget,
        requestHeaders: Map<String, String>,
        startedAtMs: Long,
        playlistStartedAtMs: Long,
    ) {
        val apiPlaylist = playerApi.getPlaylist()
        val apiPlaylistRemotePaths = playerApi.getPlaylistRemotePaths()
        val remotePathByUri = apiPlaylist
            .zip(apiPlaylistRemotePaths)
            .toMap()
        val folderPlaylist = if (apiPlaylist.isEmpty()) {
            viewModel.getPlaylistFromUri(Uri.parse(playbackTarget.playbackUriString))
        } else {
            emptyList()
        }
        val playbackPlaylist = if (apiPlaylist.isNotEmpty()) {
            buildPlaybackPlaylistFromItems(
                playlistItems = apiPlaylist,
                playbackTarget = playbackTarget,
            )
        } else {
            buildPlaybackPlaylist(
                playlistVideos = folderPlaylist,
                playbackTarget = playbackTarget,
            )
        }
        val playlist = playbackPlaylist.items
        val media3Playlist = playbackPlaylist.limitSizeAroundCurrent(MAX_MEDIA3_PLAYLIST_ITEMS)
        Logger.info(
            TAG,
            "playVideo playlist=${System.currentTimeMillis() - playlistStartedAtMs}ms size=${playlist.size} media3Size=${media3Playlist.items.size}",
        )
        if (media3Playlist.items.size <= 1) return

        val currentIndex = media3Playlist.currentIndex
        val videosByUri = folderPlaylist.associateBy { it.uriString }
        val currentLocalParentPath = videosByUri[playbackTarget.playbackUriString]?.parentPath
            ?: videosByUri[playbackTarget.sourceUriString]?.parentPath
            ?: folderPlaylist.firstOrNull { StoragePath.of(it.path) == playbackTarget.currentPath }?.parentPath
        val beforeItems = media3Playlist.items.take(currentIndex).map { uriString ->
            buildMediaItem(
                uriString = uriString,
                requestHeaders = requestHeaders,
                isCurrentItem = false,
                localParentPath = videosByUri[uriString]?.parentPath,
                remoteFilePath = remotePathByUri[uriString],
            )
        }
        val afterItems = media3Playlist.items.drop(currentIndex + 1).map { uriString ->
            buildMediaItem(
                uriString = uriString,
                requestHeaders = requestHeaders,
                isCurrentItem = false,
                localParentPath = videosByUri[uriString]?.parentPath,
                remoteFilePath = remotePathByUri[uriString],
            )
        }

        withContext(Dispatchers.Main) {
            mediaController?.run {
                val currentItem = currentMediaItem ?: return@run
                if (currentItem.localConfiguration?.uri.toString() != playbackTarget.playbackUriString) return@run
                if (mediaItemCount != 1) return@run

                if (currentLocalParentPath != null) {
                    replaceMediaItem(
                        currentMediaItemIndex,
                        currentItem.copy(localParentPath = currentLocalParentPath),
                    )
                }
                if (beforeItems.isNotEmpty()) addMediaItems(0, beforeItems)
                if (afterItems.isNotEmpty()) addMediaItems(currentMediaItemIndex + 1, afterItems)
                Logger.info(TAG, "playVideo appendPlaylist total=${System.currentTimeMillis() - startedAtMs}ms")
            }
        }
    }

    private suspend fun buildMediaItem(
        uriString: String,
        requestHeaders: Map<String, String>,
        isCurrentItem: Boolean,
        localParentPath: String?,
        remoteFilePath: String? = null,
    ): MediaItem = MediaItem.Builder().apply {
        val uri = Uri.parse(uriString)
        setUri(uriString)
        setMediaId(uriString)
        if (isCurrentItem && withContext(Dispatchers.IO) { uri.isMpegTsStream(applicationContext) }) {
            setMimeType(MimeTypes.VIDEO_MP2T)
            Logger.info(TAG, "playVideo detectedMpegTs uri=${uri.toPrivateLogSummary()}")
        }
        val remoteServerId = requestHeaders["_remote_server_id"]?.toLongOrNull()
        val remoteProtocol = requestHeaders["_remote_protocol"]
        val hasRemoteMetadata = remoteServerId != null && remoteProtocol != null
        // 显式队列的本地项可能无远程元数据与父目录，metadata 仍需携带队列标记，保证关闭自动播放时的队列连贯。
        val isExplicitPlaybackQueue = playerApi.getPlaylist().isNotEmpty()
        if (isCurrentItem || hasRemoteMetadata || localParentPath != null || isExplicitPlaybackQueue) {
            val filePath = if (isCurrentItem) {
                requestHeaders["_remote_file_path"]
            } else {
                remoteFilePath
            }
            val itemRequestHeaders = filePath?.let { requestHeaders + ("_remote_file_path" to it) } ?: requestHeaders
            setMediaMetadata(
                MediaMetadata.Builder().apply {
                    if (isCurrentItem) setTitle(playerApi.title)
                    val remoteDirectoryPath = filePath
                        ?.substringBeforeLast('/', missingDelimiterValue = "")
                        ?.ifBlank { "/" }
                    setExtras(
                        positionMs = if (isCurrentItem) playerApi.position?.toLong() else null,
                        requestHeaders = itemRequestHeaders,
                        remoteServerId = remoteServerId,
                        remoteFilePath = filePath,
                        remoteProtocol = remoteProtocol,
                        localParentPath = localParentPath,
                        remoteDirectoryPath = remoteDirectoryPath,
                        isExplicitPlaybackQueue = isExplicitPlaybackQueue,
                    )
                }.build(),
            )
        }
        if (isCurrentItem) {
            val apiSubs = playerApi.getSubs().map { subtitle ->
                uriToSubtitleConfiguration(
                    uri = subtitle.uri,
                    subtitleEncoding = playerPreferences?.subtitleTextEncoding ?: "",
                    isSelected = subtitle.isSelected,
                )
            }
            setSubtitleConfigurations(apiSubs)
        }
    }.build()

    private fun ensureMediaPermission(): Boolean {
        if (hasMediaReadPermission()) return true

        mediaPermissionLauncher.launch(storagePermission)
        return false
    }

    // file:// URI 在 scoped storage 下无法直接读取，需要逐级回退解析
    private suspend fun resolvePlaybackUri(uri: Uri): Uri {
        val t0 = System.currentTimeMillis()

        // file:// 已有路径，直接跳过 MediaStore 查询，ContentResolver 阻塞就此省去
        if (uri.scheme == "file") {
            val rawPath = uri.path ?: return uri
            val canonicalPath = rawPath.canonicalPathOrSelf()
            Logger.info(TAG, "resolveUri canonical=${System.currentTimeMillis() - t0}ms path=${canonicalPath.toPrivateLogSummary()}")

            if (File(canonicalPath).exists()) {
                Logger.info(TAG, "resolveUri fileFallback=${System.currentTimeMillis() - t0}ms")
                return Uri.fromFile(File(canonicalPath))
            }

            if (hasMediaReadPermission()) {
                scanFileForContentUri(path = canonicalPath, timeoutMs = 800L)?.let {
                    Logger.info(TAG, "resolveUri scanFile=${System.currentTimeMillis() - t0}ms result=${it.toPrivateLogSummary()}")
                    return it
                }
                Logger.info(TAG, "resolveUri scanFileMiss=${System.currentTimeMillis() - t0}ms")
            } else {
                Logger.info(TAG, "resolveUri skipMediaStore noReadPermission=true")
            }
            return uri
        }

        if (hasMediaReadPermission()) {
            getMediaContentUri(uri)?.let {
                Logger.info(TAG, "resolveUri contentUri=${System.currentTimeMillis() - t0}ms")
                return it
            }
        }

        return uri
    }

    private fun buildRequestHeadersFromIntent(): Map<String, String> {
        val headerBundle = intent.getBundleExtra("headers") ?: return emptyMap()
        return buildMap {
            for (key in headerBundle.keySet()) {
                val value = headerBundle.getString(key).orEmpty()
                if (value.isNotEmpty()) put(key, value)
            }
        }
    }

    private fun hasMediaReadPermission(): Boolean = ContextCompat.checkSelfPermission(this, storagePermission) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun playbackStateListener() = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            super.onTimelineChanged(timeline, reason)
            if (!hasPausedAtEndOfQueue || !timeline.isEmpty) return

            hasPausedAtEndOfQueue = false
            isPlaybackFinished = true
            updateKeepScreenOnFlag()
            finish()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            super.onMediaItemTransition(mediaItem, reason)
            hasPausedAtEndOfQueue = false
            intent.data = mediaItem?.localConfiguration?.uri
            updateKeepScreenOnFlag()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            super.onIsPlayingChanged(isPlaying)
            updateKeepScreenOnFlag()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            super.onPlaybackStateChanged(playbackState)
            updateKeepScreenOnFlag()
            when (playbackState) {
                Player.STATE_ENDED -> {
                    if (isPreparingNewMedia || viewModel.abLoopState.isActive) return
                    val controller = mediaController
                    if (controller != null && !hasPausedAtEndOfQueue && controller.shouldPauseAtEndOfCurrentMediaItem()) {
                        hasPausedAtEndOfQueue = true
                        isPlaybackFinished = true
                        controller.pause()
                        return
                    }
                    if (controller?.playWhenReady == false && hasPausedAtEndOfQueue) {
                        return
                    }
                    isPlaybackFinished = mediaController?.playbackState == Player.STATE_ENDED
                    finishAndStopPlayerSession()
                }

                else -> {}
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            super.onPositionDiscontinuity(oldPosition, newPosition, reason)
            val controller = mediaController ?: return
            if (!hasPausedAtEndOfQueue || reason != Player.DISCONTINUITY_REASON_SEEK) return
            if (controller.playWhenReady || controller.isAtEndOfCurrentMediaItem()) return

            hasPausedAtEndOfQueue = false
            updateKeepScreenOnFlag()
        }

        override fun onPlayWhenReadyChanged(shouldPlayWhenReady: Boolean, reason: Int) {
            super.onPlayWhenReadyChanged(shouldPlayWhenReady, reason)
            updateKeepScreenOnFlag()

            if (reason != Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                val controller = mediaController ?: return
                if (shouldPlayWhenReady && hasPausedAtEndOfQueue && controller.repeatMode == Player.REPEAT_MODE_OFF && controller.isCurrentMediaItemLast()) {
                    hasPausedAtEndOfQueue = false
                    isPlaybackFinished = true
                    finishAndStopPlayerSession()
                    return
                }
                if (shouldPlayWhenReady && hasPausedAtEndOfQueue) {
                    hasPausedAtEndOfQueue = false
                }
                return
            }

            if (isPreparingNewMedia || viewModel.abLoopState.isActive || mediaController?.repeatMode != Player.REPEAT_MODE_OFF) return
            val controller = mediaController ?: return
            if (controller.shouldPauseAtEndOfCurrentMediaItem()) {
                hasPausedAtEndOfQueue = true
                isPlaybackFinished = true
                return
            }
            hasPausedAtEndOfQueue = false
            isPlaybackFinished = true
            finishAndStopPlayerSession()
        }
    }

    private fun MediaController.shouldPauseAtEndOfCurrentMediaItem(): Boolean = playerPreferences?.let { preferences ->
        preferences.shouldPauseAtEndOfQueue &&
            !hasPausedAtEndOfQueue &&
            repeatMode == Player.REPEAT_MODE_OFF &&
            (isCurrentMediaItemLast() || (!preferences.shouldAutoPlay && currentMediaItem?.mediaMetadata?.isExplicitPlaybackQueue != true))
    } == true

    private fun finishAsReplaced() {
        isReplacedByNewInstance = true
        finish()
    }

    override fun finish() {
        if (!isReplacedByNewInstance && ::playerApi.isInitialized && playerApi.shouldReturnResult) {
            val result = playerApi.getResult(
                isPlaybackFinished = isPlaybackFinished,
                duration = mediaController?.duration ?: C.TIME_UNSET,
                position = mediaController?.currentPosition ?: C.TIME_UNSET,
            )
            setResult(RESULT_OK, result)
        }
        if (isTaskRoot) {
            super.finishAndRemoveTask()
        } else {
            super.finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.data != null) {
            applyLaunchOrientation(intent)
            setIntent(intent)
            isIntentNew = true
            mediaController?.hideCustomPictureInPicture()
            if (mediaController != null) {
                startPlayback()
            }
        }
    }

    // 播放意图存续期间保持常亮;暂停、播完或空闲时允许熄屏
    private fun updateKeepScreenOnFlag() {
        val controller = mediaController
        val shouldKeepScreenOn = controller != null &&
            controller.playWhenReady &&
            controller.playbackState != Player.STATE_IDLE &&
            controller.playbackState != Player.STATE_ENDED
        if (shouldKeepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private suspend fun saveCurrentFrameScreenshot(): Boolean = withContext(Dispatchers.Main) {
        val videoView = findPlayerVideoView() ?: return@withContext false
        val videoFormat = mediaController.getSurfacePixelCopyVideoFormat()
        val bitmap = when (videoView) {
            is SurfaceView -> copySurfaceView(videoView, videoFormat)
            is TextureView -> copyTextureView(videoView, videoFormat)
            else -> null
        } ?: return@withContext false

        try {
            withContext(Dispatchers.IO) {
                saveScreenshotBitmap(bitmap)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun copySurfaceView(
        surfaceView: SurfaceView,
        videoFormat: VideoFormatInfo?,
    ): Bitmap? {
        if (surfaceView.width <= 0 || surfaceView.height <= 0) return null
        if (!surfaceView.holder.surface.isValid) return null

        val shouldUseBt709ColorSpace = videoFormat.shouldUseBt709ForSurfacePixelCopy()
        val bitmap = createHdrScreenshotBitmap(surfaceView.width, surfaceView.height, videoFormat)
            ?: createSurfacePixelCopyBitmap(
                width = surfaceView.width,
                height = surfaceView.height,
                shouldUseBt709ColorSpace = shouldUseBt709ColorSpace,
            )
        return suspendCancellableCoroutine { continuation ->
            try {
                PixelCopy.request(
                    surfaceView,
                    bitmap,
                    { result ->
                        if (result == PixelCopy.SUCCESS) {
                            bitmap.finalizeSurfacePixelCopyColorSpace(shouldUseBt709ColorSpace)
                            continuation.resume(bitmap) { _, undelivered, _ -> undelivered?.recycle() }
                        } else {
                            bitmap.recycle()
                            if (continuation.isActive) continuation.resume(null)
                        }
                    },
                    Handler(mainLooper),
                )
            } catch (e: IllegalArgumentException) {
                bitmap.recycle()
                Logger.error(TAG, "Failed to copy surface frame for screenshot", e)
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun copyTextureView(
        textureView: TextureView,
        videoFormat: VideoFormatInfo?,
    ): Bitmap? {
        if (textureView.width <= 0 || textureView.height <= 0) return null

        val bitmap = createHdrScreenshotBitmap(textureView.width, textureView.height, videoFormat)
            ?: createBitmap(textureView.width, textureView.height)
        return textureView.getBitmap(bitmap)
    }

    private fun findPlayerVideoView(): View? {
        val rootView = window.decorView.rootView ?: return null
        return findVideoView(rootView)
    }

    private fun findVideoView(view: View): View? {
        if (view is SurfaceView || view is TextureView) return view
        val group = view as? android.view.ViewGroup ?: return null
        for (index in 0 until group.childCount) {
            findVideoView(group.getChildAt(index))?.let { return it }
        }
        return null
    }

    private fun saveScreenshotBitmap(bitmap: android.graphics.Bitmap): Boolean {
        val fileName = buildScreenshotFileName()
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val contentValues = android.content.ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = contentResolver.insert(collection, contentValues) ?: return false
        return try {
            contentResolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Failed to compress screenshot")
                }
            } ?: throw IOException("Failed to open screenshot output stream")

            contentResolver.update(
                uri,
                android.content.ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                },
                null,
                null,
            ) > 0
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            Logger.error(TAG, "Failed to save screenshot", e)
            false
        }
    }

    private fun buildScreenshotFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return "Screenshot-$timestamp.png"
    }

    private fun finishAndStopPlayerSession() {
        val controller = mediaController
        PlaybackProgressLog.event(
            "activity.exit",
            "mediaId=${PlaybackProgressLog.mediaId(controller?.currentMediaItem?.mediaId)} " +
                "positionMs=${controller?.currentPosition} playbackState=${controller?.playbackState} " +
                "isPlaying=${controller?.isPlaying} hasController=${controller != null}",
        )
        finish()
        mediaController?.stopPlayerSession()
    }

    private fun maybeEnterCustomPictureInPicture() {
        if (isChoosingExternalFile) return
        val preferences = playerPreferences ?: return
        if (preferences.pictureInPictureMode != PictureInPictureMode.CUSTOM) return
        if (!preferences.shouldAutoEnterPip) return
        if (!Settings.canDrawOverlays(this)) return
        val controller = mediaController ?: return
        if (!controller.isPlaying) return

        shouldPlayInBackground = true
        lifecycleScope.launch {
            val result = controller.showCustomPictureInPicture().await()
            if (result.resultCode == SessionResult.RESULT_SUCCESS) {
                finish()
                return@launch
            }
            shouldPlayInBackground = false
        }
    }

    override fun onWindowAttributesChanged(params: WindowManager.LayoutParams?) {
        super.onWindowAttributesChanged(params)
        for (listener in onWindowAttributesChangedListener) {
            listener.accept(params)
        }
    }

    fun addOnWindowAttributesChangedListener(listener: Consumer<WindowManager.LayoutParams?>) {
        onWindowAttributesChangedListener.add(listener)
    }

    fun removeOnWindowAttributesChangedListener(listener: Consumer<WindowManager.LayoutParams?>) {
        onWindowAttributesChangedListener.remove(listener)
    }

    // 启动参数是播放器首屏方向的唯一前置来源。
    private fun applyLaunchOrientation(launchIntent: Intent) {
        launchIntent.launchOrientationExtra()?.let {
            applyRequestedOrientation(it)
            return
        }

        applyConfiguredOrientation()
    }

    private fun applyConfiguredOrientation() {
        val prefs = playerPreferences ?: return
        val orientation = prefs.rememberedActivityOrientation() ?: prefs.playerScreenOrientation.toActivityOrientation()
        if (orientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) applyRequestedOrientation(orientation)
    }

    private fun Intent.launchOrientationExtra(): Int? = getIntExtra(
        EXTRA_LAUNCH_ORIENTATION,
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
    ).takeIf { it != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }

    private fun applyRequestedOrientation(orientation: Int) {
        if (requestedOrientation != orientation) {
            requestedOrientation = orientation
        }
    }
}

class LandscapePlayerActivity : PlayerActivity()

class PortraitPlayerActivity : PlayerActivity()
