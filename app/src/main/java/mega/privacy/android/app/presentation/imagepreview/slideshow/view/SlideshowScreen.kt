package mega.privacy.android.app.presentation.imagepreview.slideshow.view

import android.view.TextureView
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.BottomAppBar
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.ContentAlpha
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.request.ImageRequest
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableImageState
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R.string
import mega.privacy.android.app.presentation.imagepreview.slideshow.SlideshowSecureTutorialRoute
import mega.privacy.android.app.presentation.imagepreview.slideshow.SlideshowSettingsRoute
import mega.privacy.android.app.presentation.imagepreview.slideshow.SlideshowViewModel
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.ImageResultStatus
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowMenuAction.SettingOptionsMenuAction
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowMenuAction.SettingTutorialMenuAction
import mega.privacy.android.app.presentation.imagepreview.slideshow.model.SlideshowState
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.SlideshowVideoPlaybackState
import mega.privacy.android.app.presentation.imagepreview.slideshow.video.isVideo
import mega.privacy.android.domain.entity.imageviewer.ImageResult
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.original.core.ui.controls.appbar.AppBarType
import mega.privacy.android.shared.original.core.ui.controls.appbar.MegaAppBar
import mega.privacy.android.shared.original.core.ui.controls.layouts.MegaScaffold
import mega.privacy.android.shared.original.core.ui.controls.layouts.navigationBarsLandscapePadding
import mega.privacy.android.shared.original.core.ui.theme.extensions.black_white
import mega.privacy.android.shared.original.core.ui.theme.extensions.white_alpha_070_grey_alpha_070
import mega.privacy.mobile.analytics.event.SlideShowScreenEvent
import mega.privacy.mobile.analytics.event.SlideshowTutorialMenuItemEvent
import kotlin.math.absoluteValue

@Composable
fun SlideshowScreen(
    onClickBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onFullScreenModeChanged: (Boolean) -> Unit,
    viewModel: SlideshowViewModel = hiltViewModel(),
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
) {
    val viewState by viewModel.state.collectAsStateWithLifecycle()
    val imageNodes = viewState.imageNodes
    var inFullScreenMode by rememberSaveable { mutableStateOf(true) }

    if (viewState.isInitialized && imageNodes.isEmpty()) {
        LaunchedEffect(Unit) {
            onClickBack()
        }
    }

    LaunchedEffect(inFullScreenMode) {
        onFullScreenModeChanged(inFullScreenMode)
    }

    LaunchedEffect(viewState.isSecureSlideshowTutorialShown) {
        if (viewState.isSecureSlideshowTutorialShown == false) {
            inFullScreenMode = false
            viewModel.updateIsPlaying(false)
            onNavigate(SlideshowSecureTutorialRoute)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                Analytics.tracker.trackEvent(SlideShowScreenEvent)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }


    val currentImageNodeIndex = viewState.currentImageNodeIndex
    val currentImageNode = viewState.currentImageNode
    currentImageNode?.let { node ->
        val zoomableStateMap = remember { mutableMapOf<NodeId, ZoomableState?>() }

        val scaffoldState = rememberScaffoldState()
        val coroutineScope = rememberCoroutineScope()
        val repeat = viewState.repeat
        val isPlaying = viewState.isPlaying
        val pagerState = key(viewState.order, viewState.includeVideos) {
            rememberPagerState(
                initialPage = currentImageNodeIndex,
                initialPageOffsetFraction = 0f,
                pageCount = { imageNodes.size },
            )
        }

        MegaScaffold(
            scaffoldState = scaffoldState,
            contentWindowInsets = WindowInsets.ime,
        ) { paddingValues ->
            SlideShowContent(
                modifier = Modifier
                    .background(Color.Black)
                    .padding(paddingValues),
                topBar = {
                    if (!inFullScreenMode) {
                        SlideshowTopBar(
                            onClickBack = onClickBack,
                            onClickSettingMenu = {
                                onNavigate(SlideshowSettingsRoute)
                                coroutineScope.launch {
                                    resetZoom(
                                        pagerState = pagerState,
                                        viewState = viewState,
                                        zoomableStateMap = zoomableStateMap
                                    )
                                }
                            },
                            onClickTutorialMenu = {
                                onNavigate(SlideshowSecureTutorialRoute)
                                Analytics.tracker.trackEvent(SlideshowTutorialMenuItemEvent)
                            },
                            modifier = Modifier
                                .navigationBarsLandscapePadding()
                                .statusBarsPadding()
                        )
                    }
                },
                bottomBar = {
                    if (!inFullScreenMode) {
                        SlideshowBottomBar(
                            isPlaying = viewState.isPlaying,
                            isVideoSoundVisible = viewState.includeVideos,
                            isVideoSoundEnabled = viewState.isVideoSoundEnabled,
                            isCurrentItemVideo = imageNodes
                                .getOrNull(pagerState.currentPage)?.isVideo == true,
                            onToggleVideoSound = viewModel::toggleVideoSound,
                            onPlayOrPauseSlideshow = {
                                if (viewState.isPlaying) {
                                    viewModel.updateIsPlaying(isPlaying = false)
                                } else {
                                    coroutineScope.launch {
                                        resetZoom(
                                            pagerState = pagerState,
                                            viewState = viewState,
                                            zoomableStateMap = zoomableStateMap
                                        )
                                        inFullScreenMode = true
                                        viewModel.updateIsPlaying(isPlaying = true)
                                    }
                                }
                            },
                        )
                    }
                },
                pagerState = pagerState,
                imageNodes = imageNodes,
                isPlaying = viewState.isPlaying,
                downloadImage = viewModel::monitorImageResult,
                getImagePath = viewModel::getHighestResolutionImagePath,
                getErrorImagePath = viewModel::getFallbackImagePath,
                onTapImage = {
                    inFullScreenMode = !inFullScreenMode
                },
                onImageZooming = { viewModel.updateIsPlaying(false) },
                onCacheImageState = { node, zoomState ->
                    zoomableStateMap[node.id] = zoomState
                },
                onImageDownloadStatus = { node, isDownloaded ->
                    viewModel.setNodeReady(node.id, isDownloaded)
                },
                video = viewState.video,
                onVideoSurfaceAvailable = viewModel::attachVideoSurface,
                onVideoSurfaceReleased = viewModel::clearVideoSurface,
            )
        }

        LaunchedEffect(pagerState.currentPage) {
            val page = pagerState.currentPage
            viewState.imageNodes.getOrNull(page)?.let { node ->
                viewModel.setCurrentImageNode(node)
                viewModel.setCurrentImageNodeIndex(page)
                viewModel.preloadImageNode(page + 1)
            }

            for (candidatePage in page - 1..page + 1) {
                viewState.imageNodes.getOrNull(candidatePage)?.let { node ->
                    coroutineScope.launch {
                        zoomableStateMap[node.id]?.resetZoom()
                    }
                }
            }
        }

        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }.collect { viewModel.onPageSettled(it) }
        }

        LaunchedEffect(pagerState.canScrollForward) {
            // Pause the slideshow on the last slide when repeat is off. If the last slide is a
            // video, the ViewModel pauses the slideshow after the video ends instead.
            if (!pagerState.canScrollForward && !repeat && isPlaying && !node.isVideo) {
                viewModel.updateIsPlaying(false)
            }
        }

        EventEffect(
            event = viewState.advanceToPage,
            onConsumed = viewModel::onAdvanceConsumed,
        ) { nextIdx ->
            coroutineScope.launch {
                if (nextIdx == 0) {
                    pagerState.scrollToPage(
                        page = 0,
                    )
                }
                pagerState.animateScrollToPage(
                    page = nextIdx,
                    animationSpec = tween(1500),
                )
            }
        }
    }

    LifecycleStartEffect(viewModel) {
        viewModel.onForeground()
        onStopOrDispose { viewModel.onBackground() }
    }
}

/**
 * Reset zoom for the current image
 *
 * @param pagerState The state of the pager.
 * @param viewState The current slideshow state.
 * @param zoomableStateMap A map of NodeId to ZoomableState.
 */
private suspend fun resetZoom(
    pagerState: PagerState,
    viewState: SlideshowState,
    zoomableStateMap: Map<NodeId, ZoomableState?>,
) {
    val currentPage = pagerState.currentPage
    (currentPage - 1..currentPage + 1)
        .mapNotNull { index ->
            viewState.imageNodes.getOrNull(index)?.id?.let { nodeId ->
                zoomableStateMap[nodeId]
            }
        }
        .filter { state -> (state.zoomFraction ?: 0f) > 0f }
        .forEach { it.resetZoom() }
}

@Composable
internal fun SlideshowBottomBar(
    isPlaying: Boolean,
    isVideoSoundVisible: Boolean,
    isVideoSoundEnabled: Boolean,
    isCurrentItemVideo: Boolean,
    onToggleVideoSound: () -> Unit,
    onPlayOrPauseSlideshow: () -> Unit,
) {
    Box(
        modifier = Modifier.background(MaterialTheme.colors.white_alpha_070_grey_alpha_070)
    ) {
        BottomAppBar(
            backgroundColor = Color.Transparent,
            elevation = 0.dp,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isVideoSoundVisible) {
                    IconButton(
                        onClick = onToggleVideoSound,
                        enabled = isCurrentItemVideo,
                        modifier = Modifier.testTag(SLIDESHOW_VIDEO_SOUND_BUTTON_TAG),
                    ) {
                        Icon(
                            painter = rememberVectorPainter(
                                if (isVideoSoundEnabled) {
                                    IconPack.Medium.Thin.Outline.VolumeMax
                                } else {
                                    IconPack.Medium.Thin.Outline.VolumeOff
                                }
                            ),
                            contentDescription = stringResource(
                                if (isVideoSoundEnabled) string.general_mute else string.general_unmute
                            ),
                            tint = MaterialTheme.colors.black_white.copy(
                                alpha = if (isCurrentItemVideo) {
                                    ContentAlpha.high
                                } else {
                                    ContentAlpha.disabled
                                }
                            ),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                IconButton(onClick = onPlayOrPauseSlideshow) {
                    Icon(
                        painter = rememberVectorPainter(
                            if (isPlaying) IconPack.Medium.Thin.Outline.Pause else IconPack.Medium.Thin.Outline.Play
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colors.black_white,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideshowTopBar(
    onClickBack: () -> Unit,
    onClickSettingMenu: () -> Unit,
    onClickTutorialMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = Modifier.background(MaterialTheme.colors.white_alpha_070_grey_alpha_070),
    ) {
        MegaAppBar(
            title = stringResource(string.action_slideshow),
            appBarType = AppBarType.BACK_NAVIGATION,
            elevation = 0.dp,
            backgroundAlpha = 0f,
            onNavigationPressed = {
                onClickBack()
            },
            actions = listOf(
                SettingOptionsMenuAction,
                SettingTutorialMenuAction
            ),
            onActionPressed = {
                when (it) {
                    SettingOptionsMenuAction -> onClickSettingMenu()
                    SettingTutorialMenuAction -> onClickTutorialMenu()
                }
            },
            modifier = modifier
        )
    }
}

@Composable
private fun SlideShowContent(
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    pagerState: PagerState,
    imageNodes: List<ImageNode>,
    isPlaying: Boolean,
    downloadImage: suspend (ImageNode) -> Flow<ImageResult>,
    getImagePath: suspend (ImageResult?) -> String?,
    getErrorImagePath: suspend (ImageResult?) -> String?,
    onTapImage: () -> Unit,
    onImageZooming: (ZoomableState) -> Unit,
    onCacheImageState: (ImageNode, ZoomableState) -> Unit,
    onImageDownloadStatus: (ImageNode, Boolean) -> Unit,
    video: SlideshowVideoPlaybackState,
    onVideoSurfaceAvailable: (TextureView) -> Unit,
    onVideoSurfaceReleased: (TextureView) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        HorizontalPager(
            modifier = Modifier
                .fillMaxSize(),
            state = pagerState,
            key = {
                imageNodes.getOrNull(it)?.id?.longValue?.toString() ?: "empty_$it"
            },
        ) { index ->
            val imageNode = imageNodes[index]
            val status by produceState(
                initialValue = ImageResultStatus(0, false, null, null),
                key1 = imageNode.id,
            ) {
                downloadImage(imageNode).collectLatest { imageResult ->
                    value = ImageResultStatus(
                        progress = imageResult.getProgressPercentage() ?: 0,
                        isFullyLoaded = imageResult.isFullyLoaded,
                        imagePath = getImagePath(imageResult),
                        errorImagePath = getErrorImagePath(imageResult)
                    )
                }
            }

            val (progress, isDownloaded, fullSizePath, errorImagePath) = status
            LaunchedEffect(imageNode.id, isDownloaded) {
                onImageDownloadStatus(imageNode, isDownloaded)
            }

            val zoomableState = rememberZoomableState(
                zoomSpec = ZoomSpec(maxZoomFactor = 10.0f)
            )
            val imageState = rememberZoomableImageState(zoomableState)
            onCacheImageState(imageNode, imageState.zoomableState)

            LaunchedEffect(zoomableState) {
                snapshotFlow { zoomableState.contentTransformation.scaleMetadata.userZoom }
                    .filter { it > 1f }
                    .collect { onImageZooming(zoomableState) }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (imageNode.isVideo) {
                    val isInFront = video.currentNodeId == imageNode.id
                    val isFirstFrameRendered = isInFront && video.isFirstFrameRendered
                    SlideshowVideoContent(
                        posterPath = errorImagePath ?: fullSizePath,
                        isInFront = isInFront,
                        isFirstFrameRendered = isFirstFrameRendered,
                        aspectRatio = video.aspectRatio.takeIf { isInFront },
                        onSurfaceAvailable = onVideoSurfaceAvailable,
                        onSurfaceReleased = onVideoSurfaceReleased,
                        onTap = onTapImage,
                        modifier = Modifier.slideshowPageTransition(pagerState, index),
                    )

                } else {
                    ImageContent(
                        imageState = imageState,
                        pagerState = pagerState,
                        index = index,
                        onTapImage = onTapImage,
                        fullSizePath = if (imageNode.serializedData == "localFile") imageNode.fullSizePath else fullSizePath,
                        errorImagePath = if (imageNode.serializedData == "localFile") imageNode.fullSizePath else errorImagePath,
                    )
                }

                val loadingModifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp)
                    .width(32.dp)
                val isVideoBuffering = imageNode.isVideo && isPlaying &&
                        video.currentNodeId == imageNode.id && video.isBuffering

                if (isVideoBuffering) {
                    CircularProgressIndicator(
                        modifier = loadingModifier,
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else if (isPlaying && progress < 100 && !isDownloaded) {
                    if (progress <= 0) {
                        CircularProgressIndicator(
                            modifier = loadingModifier,
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = progress.toFloat() / 100,
                            modifier = loadingModifier,
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .wrapContentSize()
                .align(Alignment.TopCenter),
            content = { topBar() },
        )

        Box(
            modifier = Modifier
                .wrapContentSize()
                .align(Alignment.BottomCenter),
            content = { bottomBar() },
        )
    }
}

@Composable
private fun ImageContent(
    imageState: ZoomableImageState,
    pagerState: PagerState,
    index: Int,
    onTapImage: () -> Unit,
    fullSizePath: String?,
    errorImagePath: String?,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        var imagePath by remember(fullSizePath) {
            mutableStateOf(fullSizePath)
        }

        val request = ImageRequest.Builder(LocalContext.current)
            .data(imagePath)
            .listener(
                onError = { _, _ ->
                    // when some image full size picture decoder throw exception, use preview/thumbnail instead
                    // detail see package coil.decode [BitmapFactoryDecoder] 79 line
                    imagePath = errorImagePath
                }
            )
            .build()

        ZoomableAsyncImage(
            model = request,
            state = imageState,
            contentDescription = "Image Preview",
            modifier = Modifier
                .fillMaxSize()
                .slideshowPageTransition(pagerState, index),
            onClick = { onTapImage() },
            onDoubleClick = DoubleClickToZoomListener.cycle(maxZoomFactor = 3f),
        )
    }
}

/**
 * Cross-fades the pages. The translation cancels the scroll of the pager, so a page stays in
 * place while its alpha follows the pager offset. Image slides and video slides both use this
 * modifier, so that they have the same transition.
 */
private fun Modifier.slideshowPageTransition(pagerState: PagerState, index: Int): Modifier =
    graphicsLayer {
        val pageOffset = pagerState.currentPage - index + pagerState.currentPageOffsetFraction

        alpha = lerp(
            start = 0f,
            stop = 1f,
            fraction = 1f - pageOffset.absoluteValue.coerceIn(0f, 1f),
        )

        translationX = lerp(
            start = size.width,
            stop = 0f,
            fraction = 1f - pageOffset,
        )
    }

internal const val SLIDESHOW_VIDEO_SOUND_BUTTON_TAG = "slideshow:button_video_sound"
