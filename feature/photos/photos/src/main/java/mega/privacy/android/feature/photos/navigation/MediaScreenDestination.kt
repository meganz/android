package mega.privacy.android.feature.photos.navigation

import android.annotation.SuppressLint
import android.content.Intent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.core.sharedcomponents.extension.truncateMiddle
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.videosection.PlaylistType
import mega.privacy.android.feature.photos.downloader.PhotoDownloaderViewModel
import mega.privacy.android.feature.photos.model.AlbumFlow
import mega.privacy.android.feature.photos.presentation.MediaMainRoute
import mega.privacy.android.feature.photos.presentation.albums.content.AlbumContentScreen
import mega.privacy.android.feature.photos.presentation.albums.content.AlbumContentViewModel
import mega.privacy.android.feature.photos.presentation.albums.coverselection.AlbumCoverSelectionScreen
import mega.privacy.android.feature.photos.presentation.albums.coverselection.AlbumCoverSelectionViewModel
import mega.privacy.android.feature.photos.presentation.albums.decryptionkey.AlbumDecryptionKeyScreen
import mega.privacy.android.feature.photos.presentation.albums.getlink.AlbumGetLinkScreen
import mega.privacy.android.feature.photos.presentation.albums.getlink.AlbumGetLinkViewModel
import mega.privacy.android.feature.photos.presentation.albums.getmultiplelinks.AlbumGetMultipleLinksScreen
import mega.privacy.android.feature.photos.presentation.albums.getmultiplelinks.AlbumGetMultipleLinksViewModel
import mega.privacy.android.feature.photos.presentation.albums.importlink.AlbumImportScreen
import mega.privacy.android.feature.photos.presentation.albums.importlink.AlbumImportViewModel
import mega.privacy.android.feature.photos.presentation.albums.photosselection.AlbumPhotosSelectionScreen
import mega.privacy.android.feature.photos.presentation.albums.photosselection.AlbumPhotosSelectionViewModel
import mega.privacy.android.feature.photos.presentation.cuprogress.CameraUploadsProgressRoute
import mega.privacy.android.feature.photos.presentation.mediadiscovery.CloudDriveMediaDiscoveryRoute
import mega.privacy.android.feature.photos.presentation.mediadiscovery.CloudDriveMediaDiscoveryViewModel
import mega.privacy.android.feature.photos.presentation.playlists.detail.VideoPlaylistDetailRoute
import mega.privacy.android.feature.photos.presentation.playlists.detail.VideoPlaylistDetailViewModel
import mega.privacy.android.feature.photos.presentation.playlists.videoselect.SelectVideosForPlaylistRoute
import mega.privacy.android.feature.photos.presentation.playlists.videoselect.SelectVideosForPlaylistViewModel
import mega.privacy.android.feature.photos.presentation.playlists.videoselect.SelectVideosSearchViewModel
import mega.privacy.android.feature.photos.presentation.playlists.videoselect.view.SelectVideosSearchRoute
import mega.privacy.android.feature.photos.presentation.search.MediaSearchScreenM3
import mega.privacy.android.feature.photos.presentation.search.PhotosSearchViewModel
import mega.privacy.android.feature.photos.presentation.videos.VideoRecentlyWatchedRoute
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.AddVideoToPlaylistNavKey
import mega.privacy.android.navigation.destination.AlbumContentNavKey
import mega.privacy.android.navigation.destination.AlbumCoverSelectionNavKey
import mega.privacy.android.navigation.destination.AlbumDecryptionKeyNavKey
import mega.privacy.android.navigation.destination.AlbumGetLinkNavKey
import mega.privacy.android.navigation.destination.AlbumGetMultipleLinksNavKey
import mega.privacy.android.navigation.destination.AlbumImportNavKey
import mega.privacy.android.navigation.destination.AlbumImportPreviewNavKey
import mega.privacy.android.navigation.destination.AlbumImportSlideshowNavKey
import mega.privacy.android.navigation.destination.ShareLinkNavKey
import mega.privacy.android.navigation.destination.CameraUploadsProgressNavKey
import mega.privacy.android.navigation.destination.CloudDriveMediaDiscoveryNavKey
import mega.privacy.android.navigation.destination.CreateAlbumDialogNavKey
import mega.privacy.android.navigation.destination.CreateAlbumDialogResult
import mega.privacy.android.navigation.destination.FileExplorerNavKey
import mega.privacy.android.navigation.destination.ImportAlbumNavKey
import mega.privacy.android.navigation.destination.LegacyAlbumCoverSelectionNavKey
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.navigation.destination.MediaMainNavKey
import mega.privacy.android.navigation.destination.MediaSearchNavKey
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.navigation.destination.PhotosSelectionNavKey
import mega.privacy.android.navigation.destination.SelectVideosForPlaylistNavKey
import mega.privacy.android.navigation.destination.SelectVideosSearchNavKey
import mega.privacy.android.navigation.destination.UpgradeAccountNavKey
import mega.privacy.android.navigation.destination.VideoPlaylistDetailNavKey
import mega.privacy.android.navigation.destination.VideoRecentlyWatchedNavKey
import mega.privacy.android.shared.resources.R as sharedR

fun EntryProviderScope<NavKey>.mediaMainRoute(
    navigationHandler: NavigationHandler,
    setNavigationItemVisibility: (Boolean) -> Unit,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<MediaMainNavKey> {
        val createAlbumResult by navigationHandler
            .monitorResult<CreateAlbumDialogResult?>(CreateAlbumDialogNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(null) }
            )

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )

        LaunchedEffect(createAlbumResult) {
            createAlbumResult?.let { result ->
                navigationHandler.navigate(
                    PhotosSelectionNavKey(
                        albumId = result.albumId,
                        selectionMode = AlbumFlow.Creation.ordinal,
                    )
                )

                navigationHandler.clearResult(CreateAlbumDialogNavKey.RESULT)
            }
        }

        MediaMainRoute(
            navigationHandler = navigationHandler,
            setNavigationItemVisibility = setNavigationItemVisibility,
            onNavigateToTimelinePhotoPreview = navigationHandler::navigate,
            onNavigateToCameraUploadsSettings = navigationHandler::navigate,
            onNavigateToUpgradeAccount = navigationHandler::navigate,
            onNavigateToCameraUploadsProgressScreen = {
                navigationHandler.navigate(destination = CameraUploadsProgressNavKey)
            },
        )
    }
}

fun EntryProviderScope<NavKey>.albumContentScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    resultFlow: (String) -> Flow<String?>,
) {
    entry<AlbumContentNavKey> { args ->
        val albumCoverSelectionResult by resultFlow(LegacyAlbumCoverSelectionNavKey.MESSAGE)
            .collectAsStateWithLifecycle(null)
        val viewModel = hiltViewModel<AlbumContentViewModel, AlbumContentViewModel.Factory>(
            creationCallback = { it.create(args) }
        )
        val coroutineScope = rememberCoroutineScope()
        val snackbarHostState = LocalSnackBarHostState.current

        LaunchedEffect(albumCoverSelectionResult) {
            coroutineScope.launch {
                albumCoverSelectionResult?.let {
                    snackbarHostState?.showSnackbar(it)
                    navigationHandler.clearResult(LegacyAlbumCoverSelectionNavKey.MESSAGE)
                }
            }
        }

        AlbumContentScreen(
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
            viewModel = viewModel,
        )
    }
}

fun EntryProviderScope<NavKey>.videoPlaylistDetailScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    resultFlow: (String) -> Flow<Int?>,
) {
    entry<VideoPlaylistDetailNavKey> { key ->
        val numberOfAddedVideos by resultFlow(SelectVideosForPlaylistNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        val addedVideoIds by navigationHandler
            .monitorResult<List<NodeId>>(AddVideoToPlaylistNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        val viewModel =
            hiltViewModel<VideoPlaylistDetailViewModel, VideoPlaylistDetailViewModel.Factory> { factory ->
                factory.create(
                    VideoPlaylistDetailViewModel.Args(
                        playlistHandle = key.playlistHandle,
                        type = key.type,
                    )
                )
            }

        val nodeOptionsActionViewModel: NodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(null) }
            )
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )

        VideoPlaylistDetailRoute(
            numberOfAddedVideos = numberOfAddedVideos,
            addedVideoIds = addedVideoIds,
            isNewlyCreated = key.isNewlyCreated,
            clearResult = navigationHandler::clearResult,
            navigate = navigationHandler::navigate,
            onBack = navigationHandler::back,
            viewModel = viewModel
        )
    }
}

fun EntryProviderScope<NavKey>.mediaSearchScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<MediaSearchNavKey> { args ->
        val photoDownloaderViewModel: PhotoDownloaderViewModel = hiltViewModel()
        val photosSearchViewModel: PhotosSearchViewModel = hiltViewModel()
        val nodeOptionsActionViewModel: NodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(null) }
            )
        val state by photosSearchViewModel.state.collectAsStateWithLifecycle()

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )

        MediaSearchScreenM3(
            state = state,
            photoDownloaderViewModel = photoDownloaderViewModel,
            onOpenAlbum = navigationHandler::navigate,
            onOpenImagePreviewScreen = { photo ->
                navigationHandler.navigate(
                    LegacyImageViewerNavKey(
                        nodeHandle = photo.id,
                        parentNodeHandle = -1L,
                        nodeIds = state.photos.map { it.id },
                    )
                )
            },
            onShowMoreMenu = { nodeId ->
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = nodeId.longValue,
                        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                        partiallyExpand = true
                    )
                )
            },
            updateQuery = photosSearchViewModel::updateQuery,
            updateSelectedQuery = {
                photosSearchViewModel.updateSelectedQuery(null)
            },
            updateRecentQueries = photosSearchViewModel::updateRecentQueries,
            searchPhotos = photosSearchViewModel::search,
            onLoadMorePhotos = photosSearchViewModel::loadMorePhotos,
            onCloseScreen = { navigationHandler.remove(args) },
        )
    }
}

fun EntryProviderScope<NavKey>.albumCoverSelectionScreen(
    navigationHandler: NavigationHandler,
) {
    entry<AlbumCoverSelectionNavKey> { args ->
        val snackbarEventQueue = rememberSnackBarQueue()
        val coroutineScope = rememberCoroutineScope()
        val viewModel =
            hiltViewModel<AlbumCoverSelectionViewModel, AlbumCoverSelectionViewModel.Factory>(
                creationCallback = { it.create(args.albumId) }
            )

        AlbumCoverSelectionScreen(
            viewModel = viewModel,
            onBackClicked = navigationHandler::back,
            onCompletion = { message ->
                coroutineScope.launch {
                    snackbarEventQueue.queueMessage(message)
                    navigationHandler.remove(args)
                }
            },
        )
    }
}

fun EntryProviderScope<NavKey>.albumPhotosSelectionScreen(
    navigationHandler: NavigationHandler,
) {
    entry<PhotosSelectionNavKey> { args ->
        val snackbarEventQueue = rememberSnackBarQueue()
        val coroutineScope = rememberCoroutineScope()
        val resources = LocalResources.current
        val viewModel =
            hiltViewModel<AlbumPhotosSelectionViewModel, AlbumPhotosSelectionViewModel.Factory>(
                creationCallback = { it.create(args.albumId, args.selectionMode) }
            )

        AlbumPhotosSelectionScreen(
            viewModel = viewModel,
            onBackClicked = navigationHandler::back,
            onCompletion = { album, numCommittedPhotos ->
                if (numCommittedPhotos > 0) {
                    coroutineScope.launch {
                        snackbarEventQueue.queueMessage(
                            resources.getQuantityString(
                                sharedR.plurals.album_photos_selection_success_message,
                                numCommittedPhotos,
                                numCommittedPhotos,
                                album.title.truncateMiddle()
                            )
                        )
                    }
                }

                val isNewAlbumFlow = args.selectionMode == AlbumFlow.Creation.ordinal
                if (isNewAlbumFlow && numCommittedPhotos > 0) {
                    navigationHandler.navigateAndClearTo(
                        destination = AlbumContentNavKey(
                            id = album.id.id,
                            type = "custom",
                            isNewlyCreated = true,
                        ),
                        newParent = args,
                        inclusive = true,
                    )
                } else {
                    navigationHandler.back()
                }
            },
        )
    }
}

fun EntryProviderScope<NavKey>.albumDecryptionKey(
    navigationHandler: NavigationHandler,
) {
    entry<AlbumDecryptionKeyNavKey> {
        AlbumDecryptionKeyScreen(
            modifier = Modifier.fillMaxSize(),
            onBack = navigationHandler::back
        )
    }
}

fun EntryProviderScope<NavKey>.cameraUploadsProgressRoute(
    onNavigateUp: () -> Unit,
    onNavigateToCameraUploadsSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    entry<CameraUploadsProgressNavKey> { args ->
        CameraUploadsProgressRoute(
            modifier = modifier,
            onNavigateUp = onNavigateUp,
            onNavigateToCameraUploadsSettings = onNavigateToCameraUploadsSettings
        )
    }
}

/**
 * Registers the album "Get link" entry.
 *
 * Gated behind [ApiFeatures.ShareLinkRevamp]: when the flag is enabled the entry removes itself and
 * redirects to the revamped [ShareLinkNavKey], carrying the album id as the subject. When it is
 * disabled the existing screen below is shown. Unlike the node flow the fallback stays in-process,
 * because this screen is already Compose — there is no legacy activity to launch.
 *
 * The gate is here rather than at the call sites because a click handler cannot read a suspend
 * flag; see `feature/share-link/CLAUDE.md`. Only a [NavKey] declared in `:navigation` is
 * referenced, so no dependency on `:feature:share-link` is introduced.
 */
fun EntryProviderScope<NavKey>.albumGetLink(
    navigationHandler: NavigationHandler,
) {
    entry<AlbumGetLinkNavKey> { args ->
        FeatureFlagGate(
            feature = ApiFeatures.ShareLinkRevamp,
            disabled = {
                val context = LocalContext.current
                val albumGetLinkViewModel =
                    hiltViewModel<AlbumGetLinkViewModel, AlbumGetLinkViewModel.Factory> {
                        it.create(args.albumId)
                    }
                AlbumGetLinkScreen(
                    albumGetLinkViewModel = albumGetLinkViewModel,
                    onBack = navigationHandler::back,
                    onLearnMore = {
                        navigationHandler.navigate(AlbumDecryptionKeyNavKey)
                    },
                    onShareLink = { album, link ->
                        with(context) {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, album?.title.orEmpty())
                                putExtra(Intent.EXTRA_TEXT, link)
                            }
                            val shareIntent = Intent.createChooser(
                                intent,
                                getString(sharedR.string.general_share)
                            )
                            startActivity(shareIntent)
                        }
                    },
                )
            },
        ) {
            LaunchedEffect(Unit) {
                navigationHandler.remove(args)
                navigationHandler.navigate(ShareLinkNavKey(albumId = args.albumId))
            }
        }
    }
}

fun EntryProviderScope<NavKey>.albumGetMultipleLinks(
    navigationHandler: NavigationHandler,
) {
    entry<AlbumGetMultipleLinksNavKey> { args ->
        val context = LocalContext.current
        val albumGetMultipleLinksViewModel =
            hiltViewModel<AlbumGetMultipleLinksViewModel, AlbumGetMultipleLinksViewModel.Factory> {
                it.create(albumIds = args.albumIds.toLongArray())
            }
        AlbumGetMultipleLinksScreen(
            viewModel = albumGetMultipleLinksViewModel,
            onBack = navigationHandler::back,
            onShareLinks = { links ->
                with(context) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        val linksText = links.joinToString(System.lineSeparator()) { it.link }
                        putExtra(Intent.EXTRA_TEXT, linksText)
                    }
                    val shareIntent = Intent.createChooser(
                        intent,
                        getString(sharedR.string.general_share)
                    )
                    startActivity(shareIntent)
                }
            },
        )
    }
}

fun EntryProviderScope<NavKey>.selectVideosForPlaylistScreen(
    navigationHandler: NavigationHandler,
) {
    entry<SelectVideosForPlaylistNavKey> { key ->
        val viewModel =
            hiltViewModel<SelectVideosForPlaylistViewModel, SelectVideosForPlaylistViewModel.Factory> {
                it.create(
                    SelectVideosForPlaylistViewModel.Args(
                        nodeHandle = key.nodeHandle,
                        nodeName = key.nodeName,
                        playlistHandle = key.playlistHandle,
                        isNewlyCreated = key.isNewlyCreated
                    )
                )
            }
        SelectVideosForPlaylistRoute(
            nodeHandle = key.nodeHandle,
            nodeName = key.nodeName,
            isNewlyCreated = key.isNewlyCreated,
            playlistHandle = key.playlistHandle,
            navigate = navigationHandler::navigate,
            returnResult = { key, numberOfAddedVideos ->
                navigationHandler.returnResult(key, numberOfAddedVideos)
            },
            onBack = navigationHandler::back,
            navigateAndClearTo = {
                navigationHandler.navigateAndClearTo(
                    destination = VideoPlaylistDetailNavKey(
                        playlistHandle = key.playlistHandle,
                        type = PlaylistType.User
                    ),
                    newParent = SelectVideosForPlaylistNavKey(
                        playlistHandle = key.playlistHandle,
                        isNewlyCreated = key.isNewlyCreated
                    ),
                    inclusive = true
                )
            },
            viewModel = viewModel
        )
    }
}

fun EntryProviderScope<NavKey>.albumImports(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<AlbumImportNavKey> { args ->
        val fileExplorerResultFlow by navigationHandler
            .monitorResult<Long?>(FileExplorerNavKey.RESULT_FOLDER_HANDLE)
            .collectAsStateWithLifecycle(null)
        // Single-activity import folder picker result (new cloud explorer).
        val importAlbumResult by navigationHandler
            .monitorResult<NodeId?>(ImportAlbumNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        val context = LocalContext.current
        val albumImportViewModel: AlbumImportViewModel =
            hiltViewModel<AlbumImportViewModel, AlbumImportViewModel.Factory> {
                it.create(albumLink = args.link, autoplay = args.autoplay)
            }
        val uiState by albumImportViewModel.stateFlow.collectAsStateWithLifecycle()

        LaunchedEffect(fileExplorerResultFlow) {
            fileExplorerResultFlow?.let {
                albumImportViewModel.importAlbum(NodeId(it))
            }
        }

        LaunchedEffect(importAlbumResult) {
            importAlbumResult?.let {
                albumImportViewModel.importAlbum(it)
            }
        }

        var isAutoplayStarted by rememberSaveable { mutableStateOf(false) }
        val autoplay = args.autoplay
        val isSlideshowAvailable = uiState.isAutoplaySlideshowAvailable
        LaunchedEffect(isSlideshowAvailable) {
            if (autoplay != null && isSlideshowAvailable && !isAutoplayStarted) {
                isAutoplayStarted = true
                navigationHandler.navigate(
                    AlbumImportSlideshowNavKey(albumLink = args.link, autoplay = autoplay)
                )
            }
        }

        EventEffect(
            event = uiState.addToCloudDriveFinishedEvent,
            onConsumed = albumImportViewModel::resetAlbumSelectionFinishedEvent,
            action = {
                navigationHandler.clearResult(FileExplorerNavKey.RESULT_FOLDER_HANDLE)
                navigationHandler.clearResult(ImportAlbumNavKey.RESULT)
            }
        )

        AlbumImportScreen(
            albumImportViewModel = albumImportViewModel,
            onShareLink = { link ->
                if (uiState.storageState == StorageState.PayWall) {
                    navigationHandler.navigate(OverDiskQuotaPaywallWarningNavKey)
                } else {
                    with(context) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, link)
                        }
                        val shareIntent = Intent.createChooser(
                            intent,
                            getString(sharedR.string.general_share)
                        )
                        startActivity(shareIntent)
                    }
                }
            },
            onPreviewPhoto = {
                navigationHandler.navigate(AlbumImportPreviewNavKey(photoId = it.id, albumLink = args.link))
            },
            onNavigateFileExplorer = {
                if (uiState.isCloudExplorerAvailable) {
                    navigationHandler.navigate(ImportAlbumNavKey)
                } else {
                    navigationHandler.navigate(
                        FileExplorerNavKey(action = "ACTION_IMPORT_ALBUM")
                    )
                }
            },
            onUpgradeAccount = {
                navigationHandler.navigate(UpgradeAccountNavKey())
            },
            onBack = navigationHandler::back,
            onTransfer = onTransfer,
            showOverDiskQuotaPaywallWarning = {
                navigationHandler.navigate(OverDiskQuotaPaywallWarningNavKey)
            }
        )
    }
}

fun EntryProviderScope<NavKey>.videoRecentlyWatchedScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<VideoRecentlyWatchedNavKey> {
        val nodeOptionsActionViewModel: NodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(null) }
            )

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )
        VideoRecentlyWatchedRoute(
            onBack = navigationHandler::back,
            navigate = navigationHandler::navigate
        )
    }
}

/**
 * Entry for Cloud Drive Media Discovery Screen
 * @param navigationHandler Navigation handler to handle navigation actions
 * @param onTransfer Callback to handle transfer events
 */
fun EntryProviderScope<NavKey>.cloudDriveMediaDiscoveryScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<CloudDriveMediaDiscoveryNavKey>(
        metadata = NavDisplay.transitionSpec {
            EnterTransition.None togetherWith ExitTransition.None
        }
    ) { key ->
        MediaDiscoveryEntryContent(
            folderId = key.folderId,
            folderName = key.folderName,
            folderLinkUrl = null,
            fromFolderLink = key.fromFolderLink,
            nodeSourceType = key.nodeSourceType,
            nodeOptionsSourceType = null,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )
    }
}

/**
 * Media discovery content for a folder link. The folder link can be opened without a logged-in
 * session, so this content does not show upload options.
 *
 * @param folderId Handle of the folder link root folder
 * @param folderName Name of the folder link root folder
 * @param folderLinkUrl URL of the folder link, which the image viewer and the video player need
 * to open the link again after a logged-out user logs in
 * @param navigationHandler Navigation handler to handle navigation actions
 * @param onTransfer Callback to handle transfer events
 */
@Composable
fun FolderLinkMediaDiscoveryContent(
    folderId: Long,
    folderName: String,
    folderLinkUrl: String?,
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    MediaDiscoveryEntryContent(
        folderId = folderId,
        folderName = folderName,
        folderLinkUrl = folderLinkUrl,
        fromFolderLink = true,
        nodeSourceType = NodeSourceType.FOLDER_LINK,
        nodeOptionsSourceType = NodeSourceType.FOLDER_LINK,
        navigationHandler = navigationHandler,
        onTransfer = onTransfer,
    )
}

@SuppressLint("ComposeViewModelInjection")
@Composable
private fun MediaDiscoveryEntryContent(
    folderId: Long,
    folderName: String,
    folderLinkUrl: String?,
    fromFolderLink: Boolean,
    nodeSourceType: NodeSourceType,
    nodeOptionsSourceType: NodeSourceType?,
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    val viewModel =
        hiltViewModel<CloudDriveMediaDiscoveryViewModel, CloudDriveMediaDiscoveryViewModel.Factory>(
            creationCallback = {
                it.create(
                    folderId = folderId,
                    folderName = folderName,
                    fromFolderLink = fromFolderLink,
                    nodeSourceType = nodeSourceType
                )
            }
        )

    val nodeOptionsActionViewModel =
        hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
            creationCallback = { it.create(nodeOptionsSourceType) }
        )

    HandleNodeOptionsActionResult(
        nodeOptionsActionViewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler,
        onTransfer = onTransfer,
    )

    CloudDriveMediaDiscoveryRoute(
        viewModel = viewModel,
        nodeOptionsActionViewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler,
        onTransfer = onTransfer,
        folderLinkUrl = folderLinkUrl,
        onMoreOptionsClicked = {
            if (folderId != -1L) {
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = folderId,
                        nodeSourceType = nodeSourceType,
                    )
                )
            }
        },
    )
}

fun EntryProviderScope<NavKey>.selectVideosSearchScreen(
    navigationHandler: NavigationHandler,
) {
    entry<SelectVideosSearchNavKey> { key ->
        val viewModel =
            hiltViewModel<SelectVideosSearchViewModel, SelectVideosSearchViewModel.Factory> {
                it.create(
                    SelectVideosSearchViewModel.Args(
                        nodeHandle = key.nodeHandle,
                        nodeName = key.nodeName,
                        playlistHandle = key.playlistHandle,
                        isNewlyCreated = key.isNewlyCreated
                    )
                )
            }
        SelectVideosSearchRoute(
            isNewlyCreated = key.isNewlyCreated,
            playlistHandle = key.playlistHandle,
            navigate = navigationHandler::navigate,
            returnResult = navigationHandler::returnResult,
            onBack = navigationHandler::back,
            navigateAndClearTo = {
                navigationHandler.navigateAndClearTo(
                    destination = VideoPlaylistDetailNavKey(
                        playlistHandle = key.playlistHandle,
                        type = PlaylistType.User
                    ),
                    newParent = SelectVideosForPlaylistNavKey(
                        playlistHandle = key.playlistHandle,
                        isNewlyCreated = key.isNewlyCreated
                    ),
                    inclusive = true
                )
            },
            viewModel = viewModel
        )
    }
}
