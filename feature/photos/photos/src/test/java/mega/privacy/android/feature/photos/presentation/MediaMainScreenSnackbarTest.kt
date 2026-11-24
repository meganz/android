package mega.privacy.android.feature.photos.presentation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.domain.entity.media.MediaTimelineSection
import mega.privacy.android.feature.photos.model.MediaType
import mega.privacy.android.feature.photos.model.PhotosNodeContentItemV2
import mega.privacy.android.feature.photos.model.PhotosNodeContentType
import mega.privacy.android.feature.photos.presentation.albums.AlbumsTabUiState
import mega.privacy.android.feature.photos.presentation.albums.AlbumsTabViewModel
import mega.privacy.android.feature.photos.presentation.handler.MediaSelectionModeType
import mega.privacy.android.feature.photos.presentation.playlists.VideoPlaylistsTabUiState
import mega.privacy.android.feature.photos.presentation.timeline.TimelineFilterUiState
import mega.privacy.android.feature.photos.presentation.timeline.TimelineTabActionUiState
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod
import mega.privacy.android.feature.photos.presentation.timeline.revamp.TimelineRevampUiState
import mega.privacy.android.feature.photos.presentation.videos.VideosTabUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config
import java.time.ZonedDateTime

@Config(sdk = [33])
@RunWith(AndroidJUnit4::class)
class MediaMainScreenSnackbarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val mediaMainViewModel = mock<MediaMainViewModel>()
    private val albumsTabViewModel = mock<AlbumsTabViewModel>()

    private val viewModelFactory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return when (modelClass) {
                MediaMainViewModel::class.java -> mediaMainViewModel as T
                AlbumsTabViewModel::class.java -> albumsTabViewModel as T
                else -> throw IllegalArgumentException(
                    "Unknown ViewModel class: ${modelClass.name}"
                )
            }
        }
    }

    private val viewModelStore = ViewModelStore()

    private val viewModelStoreOwner = object : ViewModelStoreOwner {
        override val viewModelStore: ViewModelStore =
            this@MediaMainScreenSnackbarTest.viewModelStore
    }

    init {
        whenever(mediaMainViewModel.uiState).thenReturn(
            MutableStateFlow(MediaMainUiState())
        )
        whenever(albumsTabViewModel.uiState)
            .thenReturn(MutableStateFlow(AlbumsTabUiState()))
        ViewModelProvider(viewModelStoreOwner, viewModelFactory).apply {
            get(MediaMainViewModel::class.java)
            get(AlbumsTabViewModel::class.java)
        }
    }

    @Test
    fun `test that the snackbar is shown above the time period selector on the timeline tab`() {
        setComposeContent(snackbarMessage = SNACKBAR_MESSAGE)
        composeTestRule.waitForIdle()

        val selectorBounds = composeTestRule
            .onNodeWithTag(MEDIA_TIME_PERIOD_SELECTOR_TAG)
            .getUnclippedBoundsInRoot()
        val snackbarTextBounds = composeTestRule
            .onNodeWithText(SNACKBAR_MESSAGE)
            .getUnclippedBoundsInRoot()

        assertThat(selectorBounds.bottom.value).isGreaterThan(selectorBounds.top.value)
        assertThat(snackbarTextBounds.bottom.value).isAtMost(selectorBounds.top.value)
    }

    private fun setComposeContent(snackbarMessage: String) {
        val snackbarHostState = SnackbarHostState()
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides viewModelStoreOwner,
                LocalSnackBarHostState provides snackbarHostState,
            ) {
                LaunchedEffect(Unit) {
                    snackbarHostState.showSnackbar(
                        message = snackbarMessage,
                        duration = SnackbarDuration.Indefinite,
                    )
                }
                MediaMainScreen(
                    albumsTabUiState = AlbumsTabUiState(),
                    timelineRevampUiState = TimelineRevampUiState.Data(
                        sections = listOf(
                            MediaTimelineSection(
                                groupId = "May 2026",
                                startDate = 0L,
                                endDate = 0L,
                                count = 1L,
                            )
                        ),
                        sectionStartOffsets = listOf(0),
                        loadedNodes = mapOf(0 to photoNode()),
                    ),
                    onTimelineRevampVisibleRangeChanged = { _, _ -> },
                    onTimelineRevampCellSelectionChange = { _, _ -> },
                    onTimelineRevampRangeSelectionToggle = {},
                    onTimelineRevampDragSelectionEnded = {},
                    onTimelineRevampScrollingChanged = {},
                    onTimelineRevampGridSizeChange = {},
                    onTimelineRevampZoomIn = {},
                    onTimelineRevampZoomOut = {},
                    onTimelineRevampNodeClicked = {},
                    onTimelineRevampTakenDownDialogConsumed = {},
                    timelineRevampActionUiState = TimelineTabActionUiState(),
                    mediaCameraUploadUiState = MediaCameraUploadUiState(),
                    videosSelectionUiState = VideosTabUiState.Selection(),
                    playlistsSelectionUiState = VideoPlaylistsTabUiState.Selection(),
                    nodeActionUiState = NodeActionState(),
                    selectionModeType = MediaSelectionModeType.None,
                    selectedPhotosInTypedNode = { emptyList() },
                    multiNodeActionHandler = mock(),
                    navigationHandler = mock(),
                    onTimelineRevampSortOptionChange = {},
                    timelineRevampFilterUiState = TimelineFilterUiState(),
                    onTimelineRevampApplyFilterClick = {},
                    timelineRevampSelectedTimePeriod = MediaTimePeriod.All,
                    navigateToMediaSearch = {},
                    onTimelinePhotoSelected = {},
                    onClearTimelinePhotosSelection = {},
                    onNavigateToTimelinePhotoPreview = {},
                    clearCameraUploadsCompletedMessage = {},
                    onNavigateToCameraUploadsSettings = {},
                    handleCameraUploadsPermissionsResult = {},
                    onCUBannerDismissRequest = {},
                    onBackgroundRestrictionPromptDismiss = {},
                    onNavigateToUpgradeAccount = {},
                    onTimelineRevampMediaTimePeriodSelected = {},
                    onNavigateToCameraUploadsProgressScreen = {},
                    onUpdateVideosSearchQuery = {},
                    onUpdatePlaylistSearchQuery = {},
                    onCurrentVideosSearchQueryRequest = { "" },
                    updateSelectionModeAvailableActions = { _, _ -> },
                    onSelectAllVideos = {},
                    onClearVideosSelection = {},
                    onSelectAllPlaylists = {},
                    onClearPlaylistsSelection = {},
                    viewModel = mediaMainViewModel,
                    albumsTabViewModel = albumsTabViewModel,
                    showTimelineFilter = false,
                    onTimelineFilterVisibilityChange = {},
                    videoPlaylistsTabViewModel = mock(),
                    handleNotificationPermissionResult = {},
                    onCameraUploadsWarningClick = {},
                )
            }
        }
    }

    private fun photoNode() = PhotosNodeContentItemV2(
        key = -1L,
        contentType = PhotosNodeContentType.PhotoNode,
        id = 1L,
        mediaType = MediaType.Image,
        day = 1,
        month = 1,
        year = 1,
        fullModificationTime = ZonedDateTime.now().toEpochSecond(),
        thumbnailFilePath = null,
        previewFilePath = null,
        extension = "",
        isFavourite = false,
        isSensitive = false,
    )
}

private const val SNACKBAR_MESSAGE = "Snackbar message"
