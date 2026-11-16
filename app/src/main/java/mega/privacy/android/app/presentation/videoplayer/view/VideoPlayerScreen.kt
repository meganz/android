package mega.privacy.android.app.presentation.videoplayer.view

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import android.content.res.Configuration.ORIENTATION_PORTRAIT
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.Environment.DIRECTORY_DCIM
import android.os.Environment.getExternalStoragePublicDirectory
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidViewBinding
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_BUFFERING
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
import androidx.media3.ui.PlayerView
import androidx.media3.ui.R as Media3R
import coil3.load
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.palm.composestateevents.EventEffect
import timber.log.Timber
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.databinding.VideoPlayerRevampPlayerViewBinding
import mega.privacy.android.app.mediaplayer.model.NavigationBarInsets
import mega.privacy.android.app.mediaplayer.queue.audio.AudioQueueFragment.Companion.SINGLE_PLAYLIST_SIZE
import mega.privacy.android.app.presentation.videoplayer.VideoPlayerController
import mega.privacy.android.app.presentation.videoplayer.VideoPlayerViewModelV2
import mega.privacy.android.app.presentation.videoplayer.model.MediaPlaybackState
import mega.privacy.android.app.presentation.videoplayer.model.PlayerErrorType
import mega.privacy.android.app.presentation.videoplayer.model.SubtitleSelectedStatus
import mega.privacy.android.app.presentation.videoplayer.model.VideoPlayerMoreOption
import mega.privacy.android.app.presentation.videoplayer.model.VideoSpeedPlaybackMenuAction
import mega.privacy.android.app.utils.Constants.AUDIO_PLAYER_TOOLBAR_INIT_HIDE_DELAY_MS
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.mediaplayer.RepeatToggleMode
import mega.privacy.android.domain.entity.mediaplayer.SubtitleFileInfo
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.original.core.ui.controls.dialogs.MegaAlertDialog
import mega.privacy.android.shared.original.core.ui.utils.rememberPermissionState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AddSubtitleDialogEvent
import mega.privacy.mobile.analytics.event.AddSubtitlesOptionPressedEvent
import mega.privacy.mobile.analytics.event.AutoMatchSubtitleOptionPressedEvent
import mega.privacy.mobile.analytics.event.LoopButtonPressedEvent
import mega.privacy.mobile.analytics.event.SnapshotButtonPressedEvent
import mega.privacy.mobile.analytics.event.SpeedSelectedDialogEvent

private val VIDEO_NOT_RENDERED_TEXT_OFFSET_Y = 44.dp
internal val SNACKBAR_BOTTOM_PADDING_PORTRAIT = 86.dp
internal val SNACKBAR_BOTTOM_PADDING_LANDSCAPE = 50.dp

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(
    ExperimentalComposeUiApi::class,
    ExperimentalPermissionsApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
internal fun VideoPlayerScreen(
    viewModel: VideoPlayerViewModelV2,
    player: ExoPlayer?,
    playQueueButtonClicked: () -> Unit,
    onMoreActionsClicked: () -> Unit,
    onRetry: () -> Unit,
    onFinish: () -> Unit,
    onEnterPip: () -> Unit,
    navigateToTransfers: () -> Unit,
) {
    val context = LocalContext.current
    val resource = LocalResources.current
    val density = LocalDensity.current

    val configuration = LocalConfiguration.current
    val orientation = configuration.orientation

    // The Android window layout pass (triggered by rotation inside key(orientation)) resets
    // isNavigationBarContrastEnforced after onConfigurationChanged returns. Re-apply here so the
    // Compose frame — which runs after the layout pass — wins the race and keeps the scrim off.
    DisposableEffect(configuration) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (context as? Activity)?.window?.isNavigationBarContrastEnforced = false
        }
        onDispose {}
    }

    var videoPlayerController by remember { mutableStateOf<VideoPlayerController?>(null) }
    var isSpeedOptionsShown by rememberSaveable { mutableStateOf(false) }

    val systemUiController = rememberSystemUiController()
    var isControllerViewVisible by rememberSaveable { mutableStateOf(true) }

    val view = LocalView.current
    val rootView: View = (context as? Activity)?.window?.decorView ?: view
    val navBarInsets = rememberRevampNavigationBarInsets(rootView, orientation, density)
    val navigationBarBottomPx = with(density) { navBarInsets.bottom.toPx().toInt() }
    // The display cutout contributes a side inset of its own in landscape, independent of
    // where the navigation bar sits, so each side clears whichever inset is larger. Portrait
    // keeps the sides flush — waterfall edges report cutout insets there too, and the bar
    // has never inset for them.
    val safeAreaLeftPx = if (orientation == ORIENTATION_LANDSCAPE) {
        with(density) { maxOf(navBarInsets.left, navBarInsets.cutoutLeft).toPx().toInt() }
    } else {
        0
    }
    val safeAreaRightPx = if (orientation == ORIENTATION_LANDSCAPE) {
        with(density) { maxOf(navBarInsets.right, navBarInsets.cutoutRight).toPx().toInt() }
    } else {
        0
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showBlockedDialog by rememberSaveable { mutableStateOf(false) }
    var showRetryFailedDialog by rememberSaveable { mutableStateOf(false) }

    EventEffect(
        event = uiState.blockedError,
        onConsumed = { viewModel.onBlockedErrorConsumed() },
    ) {
        showBlockedDialog = true
    }

    EventEffect(
        event = uiState.retryEvent,
        onConsumed = { viewModel.onRetryConsumed() },
    ) {
        onRetry()
    }

    EventEffect(
        event = uiState.retryFailedEvent,
        onConsumed = { viewModel.onRetryFailedConsumed() },
    ) {
        showRetryFailedDialog = true
    }

    var subtitleSheetMatchedInfo by remember { mutableStateOf<SubtitleFileInfo?>(null) }

    val subtitleSheetRows = remember(
        uiState.addedSubtitleInfo?.name,
        subtitleSheetMatchedInfo,
    ) {
        buildSubtitleSheetRows(
            uiState.addedSubtitleInfo?.name,
            subtitleSheetMatchedInfo,
        )
    }

    val subtitleSheetState = key(subtitleSheetRows.size) {
        rememberModalBottomSheetState(skipPartiallyExpanded = true)
    }

    val localSnackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackBarMessage) {
        uiState.snackBarMessage?.let { message ->
            localSnackbarHostState.showSnackbar(message)
            viewModel.updateSnackBarMessage(null)
        }
    }

    LaunchedEffect(uiState.showSubTitlesOptions) {
        if (uiState.showSubTitlesOptions) {
            subtitleSheetMatchedInfo = viewModel.getMatchedSubtitleFileInfo()
            Analytics.tracker.trackEvent(AddSubtitleDialogEvent)
        }
    }

    LaunchedEffect(uiState.showSubTitlesOptions, subtitleSheetRows.size) {
        if (uiState.showSubTitlesOptions) {
            subtitleSheetState.show()
        }
    }

    val isShowSubtitleIcon = viewModel.isShowSubtitleIcon()
    val isShowPlaylistOption = uiState.items.size > SINGLE_PLAYLIST_SIZE
    val isShowPIP = uiState.isPipEnabled
    val moreOptionActions = remember(isShowSubtitleIcon, isShowPlaylistOption, isShowPIP) {
        buildList {
            add(VideoPlayerMoreOption.Snapshot)
            if (isShowSubtitleIcon) {
                add(VideoPlayerMoreOption.Subtitle)
            }
            if (isShowPlaylistOption) {
                add(VideoPlayerMoreOption.Playlist)
            }
            add(VideoPlayerMoreOption.Lock)
            if (isShowPIP) {
                add(VideoPlayerMoreOption.PIP)
            }
        }
    }

    var playbackState by rememberSaveable { mutableIntStateOf(STATE_IDLE) }
    var isPlaying by rememberSaveable { mutableStateOf(false) }
    val playerEventListener = remember {
        object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
    }

    val moreOptionsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val coroutineScope = rememberCoroutineScope()
    var autoHideJob by remember { mutableStateOf<Job?>(null) }

    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    // Consume back presses while the player is locked to prevent accidental navigation
    BackHandler(enabled = uiState.isLocked) {}

    var resizedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScreenshotVisible by remember { mutableStateOf(false) }
    val scale = remember { Animatable(1f) }

    val screenWidth = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val screenHeight = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    var playerView by remember { mutableStateOf<PlayerView?>(null) }

    val scheduleAutoHide = remember(coroutineScope, systemUiController) {
        { hideSystemBars: Boolean ->
            autoHideJob?.cancel()
            autoHideJob = coroutineScope.launch {
                delay(AUDIO_PLAYER_TOOLBAR_INIT_HIDE_DELAY_MS)
                isControllerViewVisible = false
                if (hideSystemBars) {
                    systemUiController.isSystemBarsVisible = false
                }
                playerView?.hideWithFade()
            }
        }
    }

    var snapshotScreen by rememberSaveable { mutableStateOf(false) }
    val writeStoragePermission = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        rememberPermissionState(Manifest.permission.WRITE_EXTERNAL_STORAGE) { granted ->
            snapshotScreen = granted
        }
    } else {
        null
    }
    LaunchedEffect(snapshotScreen) {
        if (snapshotScreen) {
            val rootPath =
                getExternalStoragePublicDirectory(DIRECTORY_DCIM).absolutePath
            playerView?.videoSurfaceView?.let { surfaceView ->
                viewModel.screenshotWhenVideoPlaying(
                    rootPath = rootPath,
                    captureView = surfaceView
                ) { bitmap ->
                    Analytics.tracker.trackEvent(SnapshotButtonPressedEvent)
                    val (width, height) =
                        if (orientation == ORIENTATION_LANDSCAPE && bitmap.height > bitmap.width) {
                            (screenHeight * bitmap.width / bitmap.height) to screenHeight
                        } else {
                            screenWidth to (screenWidth * bitmap.height / bitmap.width)
                        }
                    val scaledBitmap =
                        bitmap.scale(width.toInt(), height.toInt(), false)
                    bitmap.recycle()
                    withContext(Dispatchers.Main.immediate) {
                        resizedBitmap = scaledBitmap
                        isScreenshotVisible = true
                    }
                }
            }
            snapshotScreen = false
        }
    }

    LaunchedEffect(isScreenshotVisible) {
        if (isScreenshotVisible) {
            scale.snapTo(1f)
            scale.animateTo(if (orientation == ORIENTATION_LANDSCAPE) 0.3f else 0.4f, tween(1000))
            coroutineScope.launch {
                localSnackbarHostState.showSnackbar(resource.getString(R.string.media_player_video_snackbar_screenshot_saved))
            }
            delay(1000)
            resizedBitmap?.recycle()
            resizedBitmap = null
            isScreenshotVisible = false
        }
    }

    LaunchedEffect(
        isPlaying,
        uiState.showSubTitlesOptions,
        uiState.isMoreOptionShown,
        isSpeedOptionsShown
    ) {
        if (uiState.isLocked) return@LaunchedEffect
        autoHideJob?.cancel()
        if (isPlaying && !uiState.showSubTitlesOptions && !uiState.isMoreOptionShown && !isSpeedOptionsShown && isControllerViewVisible) {
            scheduleAutoHide(true)
        }
    }

    LaunchedEffect(uiState.items) {
        videoPlayerController?.updatePlayQueueOverflowMenuItems(uiState.items.size)
        viewModel.unshuffleTooSmallQueue(uiState.items)
        videoPlayerController?.updateShuffleAllowed(uiState.items.size, uiState.isShuffleEnabled)
    }

    LaunchedEffect(uiState.isFullscreen) {
        videoPlayerController?.updateFullscreenButtonIcon(uiState.isFullscreen)
    }

    LaunchedEffect(uiState.currentPlayingHandle) {
        videoPlayerController?.resetZoom()
    }

    LaunchedEffect(uiState.isLocked) {
        videoPlayerController?.updateLockView(uiState.isLocked)
    }

    LaunchedEffect(uiState.isInPipMode) {
        if (uiState.isInPipMode) {
            // The pan offsets are sized for the full screen — clear them so the tiny
            // PiP window doesn't show a frame translated out of view.
            videoPlayerController?.resetZoom()
            autoHideJob?.cancel()
            isControllerViewVisible = false
            systemUiController.isSystemBarsVisible = false
            playerView?.hideController()
        } else {
            isControllerViewVisible = true
            playerView?.showController()
        }
    }

    LaunchedEffect(uiState.currentSpeedPlayback) {
        videoPlayerController?.updateSpeedPlaybackButtonIcon(uiState.currentSpeedPlayback.text)
        videoPlayerController?.updateCurrentSpeedPlayback(uiState.currentSpeedPlayback)
    }

    LaunchedEffect(uiState.repeatToggleMode) {
        videoPlayerController?.updateRepeatToggleButtonUI(context, uiState.repeatToggleMode)
    }

    LaunchedEffect(uiState.isShuffleFeatureEnabled) {
        videoPlayerController?.updateShuffleFeatureEnabled(
            enabled = uiState.isShuffleFeatureEnabled,
            shuffleEnabled = uiState.isShuffleEnabled,
        )
    }

    LaunchedEffect(uiState.isShuffleEnabled) {
        if (uiState.isShuffleFeatureEnabled) {
            videoPlayerController?.updateShuffleToggleButtonUI(context, uiState.isShuffleEnabled)
        }
    }

    LaunchedEffect(uiState.isGesturesEnabled) {
        videoPlayerController?.updateGesturesEnabled(uiState.isGesturesEnabled)
    }

    DisposableEffect(Unit) {
        playbackState = player?.playbackState ?: STATE_IDLE
        isPlaying = player?.isPlaying ?: false

        player?.addListener(playerEventListener)
        onDispose {
            player?.removeListener(playerEventListener)
        }
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                testTagsAsResourceId = true
            },
        // Queue-driven messages (hide/unhide results, download started, …) are rendered by the
        // host inside the content Box below, lifted above the player controls; the default
        // bottom-anchored slot would draw them over the seekbar and shares the same
        // SnackbarHostState, so leaving it in place would also duplicate every snackbar.
        snackbarHost = {},
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            key(orientation) {
                // Tracks the poster file the over-quota ImageView last requested, so update
                // passes don't restart the image request and an item switch refreshes the image.
                val requestedOverQuotaPosterPath = remember { mutableStateOf<String?>(null) }
                AndroidViewBinding(
                    modifier = Modifier.fillMaxSize(),
                    factory = { inflater, parent, attachToParent ->
                        VideoPlayerRevampPlayerViewBinding.inflate(inflater, parent, attachToParent)
                            .apply {
                                playerView = playerComposeView
                                playerComposeView.resizeMode = RESIZE_MODE_FIT

                                fun applyPlayPauseIcon() {
                                    playerComposeView.findViewById<ImageButton>(Media3R.id.exo_play_pause)
                                        ?.setImageDrawable(
                                            ContextCompat.getDrawable(
                                                context,
                                                if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
                                            )
                                        )
                                }

                                val prevDrawable = checkNotNull(
                                    ContextCompat.getDrawable(
                                        context,
                                        R.drawable.media_player_prev
                                    )
                                )
                                val rewDrawable = checkNotNull(
                                    ContextCompat.getDrawable(
                                        context,
                                        R.drawable.media_player_15_minus
                                    )
                                )
                                val nextDrawable = checkNotNull(
                                    ContextCompat.getDrawable(
                                        context,
                                        R.drawable.media_player_next
                                    )
                                )
                                val ffwdDrawable = checkNotNull(
                                    ContextCompat.getDrawable(
                                        context,
                                        R.drawable.media_player_15_plus
                                    )
                                )

                                fun applyControlIcons() {
                                    playerComposeView.apply {
                                        findViewById<ImageButton>(R.id.exo_prev)?.setImageDrawable(
                                            prevDrawable
                                        )
                                        findViewById<ImageButton>(R.id.exo_rew)?.setImageDrawable(
                                            rewDrawable
                                        )
                                        findViewById<ImageButton>(R.id.exo_next)?.setImageDrawable(
                                            nextDrawable
                                        )
                                        findViewById<ImageButton>(R.id.exo_ffwd)?.setImageDrawable(
                                            ffwdDrawable
                                        )
                                    }
                                }

                                videoPlayerController = VideoPlayerController(
                                    context = context,
                                    uiState = uiState,
                                    container = root,
                                    updateRepeatToggleMode = {
                                        val repeatToggleMode =
                                            uiState.repeatToggleMode.let { repeatToggleMode ->
                                                if (repeatToggleMode == RepeatToggleMode.REPEAT_NONE) {
                                                    Analytics.tracker.trackEvent(
                                                        LoopButtonPressedEvent
                                                    )
                                                    RepeatToggleMode.REPEAT_ONE

                                                } else {
                                                    RepeatToggleMode.REPEAT_NONE
                                                }
                                            }
                                        viewModel.setRepeatToggleModeForPlayer(repeatToggleMode)
                                    },
                                    updateShuffleEnabled = { viewModel.toggleShuffleEnabled() },
                                    updateIsVideoOptionPopupShown = { value ->
                                        viewModel.updateIsMoreOptionShown(value)
                                    },
                                    updateIsSpeedOptionsShown = { value ->
                                        isSpeedOptionsShown = value
                                    },
                                    updateLockStatus = { isLock ->
                                        viewModel.updateLockStatus(isLock)
                                    },
                                    fullscreenClickedCallback = { isFullscreen ->
                                        viewModel.updateFullscreen(isFullscreen)
                                    },
                                    lockStateChanged = { isLock ->
                                        autoHideJob?.cancel()
                                        if (isLock) {
                                            isControllerViewVisible = true
                                            systemUiController.isSystemBarsVisible = false
                                            playerComposeView.showWithFade()
                                            scheduleAutoHide(false)
                                        } else {
                                            isControllerViewVisible = true
                                            systemUiController.isSystemBarsVisible = true
                                            playerComposeView.showWithFade()
                                            if (isPlaying) {
                                                scheduleAutoHide(true)
                                            }
                                        }
                                    },
                                    playerViewClicked = {
                                        autoHideJob?.cancel()
                                        if (isControllerViewVisible) {
                                            isControllerViewVisible = false
                                            if (!uiState.isLocked) {
                                                systemUiController.isSystemBarsVisible = false
                                            }
                                            playerComposeView.hideWithFade()
                                        } else {
                                            isControllerViewVisible = true
                                            if (!uiState.isLocked) {
                                                systemUiController.isSystemBarsVisible = true
                                            }
                                            playerComposeView.showWithFade()
                                            if (uiState.isLocked) {
                                                scheduleAutoHide(false)
                                            } else if (isPlaying) {
                                                scheduleAutoHide(true)
                                            }
                                        }
                                    },
                                    onSnapshotSelected = {
                                        writeStoragePermission?.launchPermissionRequest() ?: run {
                                            snapshotScreen = true
                                        }
                                    },
                                    resetAutoHideTimer = {
                                        if (isPlaying && isControllerViewVisible && !uiState.isLocked) {
                                            scheduleAutoHide(true)
                                        }
                                    },
                                    onLongPressSpeedChange = { item ->
                                        viewModel.updateCurrentSpeedPlaybackItem(item)
                                    },
                                    onLongPressActivated = {
                                        autoHideJob?.cancel()
                                        if (isControllerViewVisible) {
                                            isControllerViewVisible = false
                                            if (!uiState.isLocked) {
                                                systemUiController.isSystemBarsVisible = false
                                            }
                                            playerComposeView.hideWithFade()
                                        }
                                    },
                                    onBrightnessChange = { applyScreenBrightness(context, it) },
                                    onVolumeChange = { applyStreamVolume(context, it) },
                                ).also { controller ->
                                    playerComposeView.tag = controller
                                }

                                playerComposeView.setControllerVisibilityListener(
                                    PlayerView.ControllerVisibilityListener { visibility ->
                                        if (visibility == View.VISIBLE) {
                                            applyPlayPauseIcon()
                                            applyControlIcons()
                                        }
                                    }
                                )

                                playerComposeView.player = player
                                applyControlIcons()
                                playerComposeView.controllerShowTimeoutMs = 0

                                autoHideJob?.cancel()
                                if (isControllerViewVisible) {
                                    systemUiController.isSystemBarsVisible = true
                                    playerComposeView.showWithFade()
                                    if (isPlaying && !uiState.isLocked) {
                                        scheduleAutoHide(true)
                                    }
                                }

                                playerComposeView.controllerAutoShow = false
                            }
                    },
                    onRelease = {
                        (playerComposeView.tag as? VideoPlayerController)?.release()
                        if (uiState.isMoreOptionShown) {
                            viewModel.updateIsMoreOptionShown(false)
                        }
                    }
                ) {
                    val controllerView = root.findViewById<View>(R.id.controls_view)

                    playerComposeView.keepScreenOn =
                        uiState.mediaPlaybackState == MediaPlaybackState.Playing

                    updateControllerViewPadding(
                        controllerView = controllerView,
                        bottomPx = navigationBarBottomPx,
                        leftPx = safeAreaLeftPx,
                        rightPx = safeAreaRightPx,
                    )
                    root.findViewById<View>(R.id.navigation_bar_bg).isVisible =
                        orientation != ORIENTATION_PORTRAIT

                    // A decoder failure still leaves the video track selected, so PlayerView keeps
                    // showing the surface, which still holds the previous item's last frame.
                    playerComposeView.videoSurfaceView?.isInvisible = uiState.isVideoNotRendered

                    // While streaming is paused for over quota, show the paused controls instead
                    // of the loading indicator: buffering can never finish, and the play button
                    // is the way to re-request the stream (which re-raises the quota warning).
                    val isLoading = playbackState <= STATE_BUFFERING &&
                            !uiState.isStreamingPausedForOverQuota
                    root.findViewById<View>(R.id.loading_video_player_controller_view).isVisible =
                        isLoading

                    (playerComposeView.findViewById<View>(Media3R.id.exo_progress) as? PulsingTimeBar)
                        ?.setSeekBuffering(isLoading)

                    root.findViewById<View>(R.id.exo_play_pause).isVisible = !isLoading
                    root.findViewById<ImageButton>(Media3R.id.exo_play_pause)
                        ?.setImageDrawable(
                            ContextCompat.getDrawable(
                                context,
                                if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
                            )
                        )

                    // Poster standing in for the first frame while over quota: real media bytes
                    // are unavailable (the streaming proxy closes the body with zero bytes), but
                    // the preview attribute is served over a channel the quota does not limit.
                    playerComposeView.overlayFrameLayout?.let { overlay ->
                        updateOverQuotaPoster(
                            overlay = overlay,
                            posterPath = uiState.overQuotaPosterPath
                                .takeIf { uiState.isStreamingPausedForOverQuota },
                            requestedPath = requestedOverQuotaPosterPath,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isControllerViewVisible && !uiState.isLocked,
                    enter = fadeIn(
                        animationSpec = tween(
                            CONTROLLER_FADE_DURATION_MS.toInt(),
                            easing = LinearEasing
                        )
                    ),
                    exit = fadeOut(
                        animationSpec = tween(
                            CONTROLLER_FADE_DURATION_MS.toInt(),
                            easing = LinearEasing
                        )
                    ),
                ) {
                    // In landscape the bar stops before the navigation bar column rather than
                    // running under it. windowInsetsPadding also consumes that inset, so the top
                    // app bar, which insets its content by systemBars ∪ displayCutout itself, does
                    // not inset a second time; gesture zones and the display cutout are left to it.
                    VideoPlayerTopBar(
                        modifier = Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)
                        ),
                        title = uiState.metadata.title ?: uiState.metadata.nodeName,
                        onBackPressed = { backDispatcher?.onBackPressed() },
                        onMoreActionsClicked = onMoreActionsClicked,
                        trailingContent = {
                            TransfersToolbarWidget {
                                navigateToTransfers()
                            }
                        },
                    )
                }

                if (uiState.isVideoNotRendered) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        MegaText(
                            text = stringResource(sharedR.string.video_player_video_not_rendered),
                            textColor = if (isControllerViewVisible) TextColor.Secondary else TextColor.Primary,
                            modifier = Modifier.offset(y = VIDEO_NOT_RENDERED_TEXT_OFFSET_Y),
                        )
                    }
                }

                resizedBitmap?.let {
                    if (isScreenshotVisible) {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Screenshot Animation",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale.value,
                                    scaleY = scale.value,
                                    transformOrigin =
                                        if (orientation == ORIENTATION_LANDSCAPE)
                                            TransformOrigin(0.9f, 0.9f)
                                        else {
                                            TransformOrigin(0.9f, 0.8f)
                                        }
                                )
                        )
                    }
                }

                if (isSpeedOptionsShown) {
                    LaunchedEffect(Unit) {
                        Analytics.tracker.trackEvent(SpeedSelectedDialogEvent)
                    }
                    val speedSheetState =
                        rememberModalBottomSheetState(skipPartiallyExpanded = false)
                    MegaModalBottomSheet(
                        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
                        sheetState = speedSheetState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                        onDismissRequest = { isSpeedOptionsShown = false },
                    ) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            VideoSpeedPlaybackMenuAction.entries.forEach { action ->
                                val isSelected = action.playbackItem == uiState.currentSpeedPlayback
                                FlexibleLineListItem(
                                    modifier = Modifier.testTag(action.testTag),
                                    title = action.getDescription(),
                                    trailingElement = {
                                        if (isSelected) {
                                            MegaIcon(
                                                modifier = Modifier.size(24.dp),
                                                painter = rememberVectorPainter(
                                                    IconPack.Small.Thin.Outline.Check
                                                ),
                                                contentDescription = null,
                                                tint = IconColor.Secondary,
                                            )
                                        }
                                    },
                                    onClickListener = {
                                        Analytics.tracker.trackEvent(action.speedOptionPressedEvent)
                                        viewModel.updateCurrentSpeedPlaybackItem(action.playbackItem)
                                        coroutineScope.launch {
                                            speedSheetState.hide()
                                            isSpeedOptionsShown = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (uiState.showSubTitlesOptions) {
                    MegaModalBottomSheet(
                        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
                        sheetState = subtitleSheetState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                        windowInsets = WindowInsets.navigationBars,
                        onDismissRequest = {
                            viewModel.updateShowSubtitleDialog(false)
                        },
                    ) {
                        VideoPlayerSubtitleBottomSheetContent(
                            rows = subtitleSheetRows,
                            selectOptionState = uiState.subtitleSelectedStatus.id,
                            onOffClicked = {
                                viewModel.updateSubtitleSelectedStatus(SubtitleSelectedStatus.Off)
                            },
                            onAddedSubtitleClicked = {
                                viewModel.updateSubtitleSelectedStatus(SubtitleSelectedStatus.AddSubtitleItem)
                            },
                            onAutoMatch = { info ->
                                if (info.url == null) {
                                    coroutineScope.launch {
                                        localSnackbarHostState.showSnackbar(
                                            resource.getString(R.string.media_player_video_message_adding_subtitle_failed)
                                        )
                                    }
                                } else {
                                    Analytics.tracker.trackEvent(AutoMatchSubtitleOptionPressedEvent)
                                    viewModel.updateSubtitleSelectedStatus(
                                        SubtitleSelectedStatus.SelectMatchedItem,
                                        info
                                    )
                                }
                            },
                            onToSelectSubtitle = {
                                Analytics.tracker.trackEvent(AddSubtitlesOptionPressedEvent)
                                viewModel.navigateToSelectSubtitle()
                            },
                        )
                    }
                }

                if (uiState.isMoreOptionShown) {
                    MegaModalBottomSheet(
                        modifier = Modifier.fillMaxWidth(),
                        sheetState = moreOptionsSheetState,
                        bottomSheetBackground = MegaModalBottomSheetBackground.PageBackground,
                        onDismissRequest = {
                            // Called after a swipe/outside-tap gesture — the sheet is already
                            // animating away, so just sync the ViewModel state.
                            viewModel.updateIsMoreOptionShown(false)
                        },
                        content = {
                            moreOptionActions.forEach { action ->
                                NodeActionListTile(
                                    modifier = Modifier.testTag(action.testTag),
                                    menuAction = action,
                                    onActionClicked = {
                                        // Animate the sheet away first, then perform the action
                                        // so the hide animation is not skipped.
                                        coroutineScope.launch {
                                            moreOptionsSheetState.hide()
                                        }.invokeOnCompletion { cause ->
                                            if (cause == null && !moreOptionsSheetState.isVisible) {
                                                when (action) {
                                                    VideoPlayerMoreOption.Snapshot ->
                                                        videoPlayerController?.onSnapshotOptionSelected()

                                                    VideoPlayerMoreOption.Subtitle ->
                                                        viewModel.updateShowSubtitleDialog(true)

                                                    VideoPlayerMoreOption.Playlist -> {
                                                        autoHideJob?.cancel()
                                                        playQueueButtonClicked()
                                                    }

                                                    VideoPlayerMoreOption.Lock ->
                                                        videoPlayerController?.onLockOptionSelected()

                                                    VideoPlayerMoreOption.PIP -> onEnterPip()
                                                }
                                                viewModel.updateIsMoreOptionShown(false)
                                            }
                                        }
                                    },
                                )
                            }
                        },
                    )
                }
            }

            val snackbarBottomPadding =
                if (orientation == ORIENTATION_LANDSCAPE) SNACKBAR_BOTTOM_PADDING_LANDSCAPE
                else SNACKBAR_BOTTOM_PADDING_PORTRAIT
            val snackbarModifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navBarInsets.bottom + snackbarBottomPadding)
            SnackbarHost(
                hostState = localSnackbarHostState,
                modifier = snackbarModifier,
            )
            LocalSnackBarHostState.current?.let { globalSnackbarHostState ->
                SnackbarHost(
                    hostState = globalSnackbarHostState,
                    modifier = snackbarModifier,
                )
            }
        }
    }

    if (showBlockedDialog) {
        MegaAlertDialog(
            title = resource.getString(R.string.error_file_not_available),
            body = resource.getString(R.string.error_takendown_file),
            confirmButtonText = resource.getString(sharedR.string.general_dismiss_dialog),
            cancelButtonText = null,
            onConfirm = {
                showBlockedDialog = false
                if (!viewModel.removeBlockedItemAndNavigate()) {
                    onFinish()
                }
            },
            onDismiss = {},
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
            cancelEnabled = false,
        )
    }

    if (showRetryFailedDialog) {
        val (title, message) = when (uiState.playerErrorType) {
            PlayerErrorType.FILE_NOT_SUPPORTED ->
                sharedR.string.error_file_not_supported_title to sharedR.string.error_file_not_supported_message

            PlayerErrorType.NO_NETWORK ->
                sharedR.string.error_no_internet_title to sharedR.string.error_no_internet_message

            else ->
                sharedR.string.error_fail_to_play_video_title to sharedR.string.error_fail_to_play_video_message
        }
        MegaAlertDialog(
            title = resource.getString(title),
            text = resource.getString(message),
            confirmButtonText = resource.getString(sharedR.string.error_dialog_confirm_button),
            cancelButtonText = null,
            onConfirm = {
                showRetryFailedDialog = false
                onFinish()
            },
            onDismiss = {},
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
        )
    }
}

@Composable
private fun rememberRevampNavigationBarInsets(
    root: View,
    orientation: Int,
    density: Density,
): NavigationBarInsets {
    var navInsets by remember { mutableStateOf(NavigationBarInsets()) }

    DisposableEffect(root, orientation) {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
            val tappable = insets.getInsets(WindowInsetsCompat.Type.tappableElement())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())

            val bottomPx = maxOf(systemBars.bottom, gestures.bottom, tappable.bottom)
            val leftPx = maxOf(systemBars.left, gestures.left, tappable.left)
            val rightPx = maxOf(systemBars.right, gestures.right, tappable.right)

            navInsets = NavigationBarInsets(
                bottom = with(density) { bottomPx.toDp() },
                left = with(density) { leftPx.toDp() },
                right = with(density) { rightPx.toDp() },
                cutoutLeft = with(density) { cutout.left.toDp() },
                cutoutRight = with(density) { cutout.right.toDp() },
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)

        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(root, null)
        }
    }

    return navInsets
}

private const val CONTROLLER_FADE_DURATION_MS = 300L
private const val OVER_QUOTA_POSTER_TAG = "over_quota_poster"

/**
 * Shows [posterPath] as a poster in the PlayerView overlay, or removes the poster when the path
 * is null. Rendered in the overlayFrameLayout — above the empty surface, below the controls —
 * because the artwork mechanism hides itself whenever the player has no tracks, which is exactly
 * the over-quota failed-to-load state. [requestedPath] keeps the last requested file so update
 * passes do not restart the image request and a path change (item switch) refreshes the image.
 */
private fun updateOverQuotaPoster(
    overlay: FrameLayout,
    posterPath: String?,
    requestedPath: MutableState<String?>,
) {
    val posterView = overlay.findViewWithTag<ImageView>(OVER_QUOTA_POSTER_TAG)
    if (posterPath != null) {
        val imageView = posterView ?: ImageView(overlay.context).apply {
            tag = OVER_QUOTA_POSTER_TAG
            scaleType = ImageView.ScaleType.FIT_CENTER
        }.also {
            overlay.addView(
                it,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        if (requestedPath.value != posterPath) {
            requestedPath.value = posterPath
            imageView.load(File(posterPath))
        }
    } else if (posterView != null) {
        overlay.removeView(posterView)
        requestedPath.value = null
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun PlayerView.showWithFade() {
    val controllerView = findViewById<View>(Media3R.id.exo_controller)
    controllerView?.apply {
        animate().cancel()
        alpha = 0f
    }
    showController()
    controllerView?.animate()?.alpha(1f)?.setDuration(CONTROLLER_FADE_DURATION_MS)?.start()
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun PlayerView.hideWithFade() {
    val controllerView = findViewById<View>(Media3R.id.exo_controller)
    if (controllerView != null) {
        controllerView.animate().cancel()
        controllerView.animate().alpha(0f).setDuration(CONTROLLER_FADE_DURATION_MS).withEndAction {
            if (isAttachedToWindow && controllerView.alpha == 0f) hideController()
        }.start()
    } else {
        hideController()
    }
}

// The insets are physical sides, so raw left/right margins are used rather than the
// RTL-aware start/end ones.
private fun updateControllerViewPadding(
    controllerView: View,
    bottomPx: Int,
    leftPx: Int,
    rightPx: Int,
) {
    val layoutParams = controllerView.layoutParams as ViewGroup.MarginLayoutParams
    controllerView.setPadding(0, 0, 0, bottomPx)
    layoutParams.bottomMargin = 0
    layoutParams.leftMargin = leftPx
    layoutParams.rightMargin = rightPx
    controllerView.layoutParams = layoutParams
}

/**
 * Used only by [VideoPlayerScreen] at the moment. Left `internal` rather than made private
 * because the revamped player, which shared it before its screen was removed for the
 * rebuild, needs it again for the brightness and volume gestures.
 */
internal fun applyScreenBrightness(context: Context, brightness: Float) {
    runCatching {
        val window = (context as? Activity)?.window ?: return
        val clamped = brightness.coerceIn(0f, 1f)
        window.attributes = window.attributes.also { it.screenBrightness = clamped }
    }.onFailure { Timber.e(it, "Failed to set screen brightness") }
}

/**
 * Used only by [VideoPlayerScreen] at the moment. Left `internal` rather than made private
 * because the revamped player, which shared it before its screen was removed for the
 * rebuild, needs it again for the brightness and volume gestures.
 */
internal fun applyStreamVolume(context: Context, volume: Float) {
    runCatching {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        // Flag 0 suppresses the system volume overlay UI; the player draws its own slider.
        am.setStreamVolume(AudioManager.STREAM_MUSIC, (volume * max).roundToInt(), 0)
    }.onFailure { Timber.e(it, "Failed to set stream volume") }
}
