package mega.privacy.android.feature.photos.presentation.timeline

import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.feature.photos.model.FilterMediaSource
import mega.privacy.android.feature.photos.model.MediaType
import mega.privacy.android.feature.photos.model.PhotosNodeContentItemV2
import mega.privacy.android.feature.photos.model.PhotosNodeContentType
import mega.privacy.android.feature.photos.model.TimelineGridSize
import mega.privacy.android.feature.photos.presentation.CUStatusUiState
import mega.privacy.android.feature.photos.presentation.MediaCameraUploadUiState
import mega.privacy.android.feature.photos.presentation.component.PHOTOS_NODE_BODY_IMAGE_NODE_TAG
import mega.privacy.android.feature.photos.presentation.timeline.component.ENABLE_CAMERA_UPLOADS_CONTENT_ENABLE_BUTTON_TAG
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod
import mega.privacy.android.navigation.destination.LegacySettingsCameraUploadsActivityNavKey
import mega.privacy.android.navigation.destination.UpgradeAccountNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TimelineTabScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val analyticsTracker = mock<AnalyticsTracker>()

    @Before
    fun setUp() {
        Analytics.initialise(analyticsTracker)
    }

    @After
    fun tearDown() {
        Analytics.initialise(null)
    }

    @Test
    fun `test that by default the sort dialog is not displayed`() {
        composeRuleScope {
            setScreen()

            onNodeWithTag(TIMELINE_TAB_SCREEN_SORT_DIALOG_TAG).assertDoesNotExist()
        }
    }

    @Test
    fun `test that the sort dialog is successfully displayed`() {
        composeRuleScope {
            setScreen(showTimelineSortDialog = true)

            // The internal implementation of BasicRadioDialog uses the parent modifier for two different
            // components. Therefore, in this test, we only need to verify the first node.
            onAllNodesWithTag(TIMELINE_TAB_SCREEN_SORT_DIALOG_TAG)
                .onFirst()
                .assertIsDisplayed()
        }
    }

    @Test
    fun `test that the enable camera uploads content is successfully displayed when should enable the CU page`() {
        composeRuleScope {
            setScreen(
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    enableCameraUploadPageShowing = true,
                ),
                timelineFilterUiState = TimelineFilterUiState(
                    mediaSource = FilterMediaSource.CameraUpload
                )
            )

            onNodeWithTag(TIMELINE_TAB_SCREEN_ENABLE_CU_CONTENT_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the enable camera uploads content shows the new description without the onboarding text and the enable button when should enable the CU page`() {
        composeRuleScope {
            setScreen(
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    enableCameraUploadPageShowing = true,
                ),
                timelineFilterUiState = TimelineFilterUiState(
                    mediaSource = FilterMediaSource.CameraUpload
                )
            )

            onNodeWithText(context.getString(sharedR.string.timeline_tab_enable_camera_uploads_description))
                .performScrollTo()
                .assertIsDisplayed()
            onNodeWithText(context.getString(sharedR.string.camera_backup_permission_screen_description))
                .assertDoesNotExist()
            onNodeWithTag(ENABLE_CAMERA_UPLOADS_CONTENT_ENABLE_BUTTON_TAG)
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextEquals(context.getString(sharedR.string.camera_backup_permission_enable_button_text))
        }
    }

    @Test
    fun `test that the user is navigated to the settings CU when the enable button is clicked`() {
        composeRuleScope {
            val onNavigateToCameraUploadsSettings =
                mock<(key: LegacySettingsCameraUploadsActivityNavKey) -> Unit>()
            setScreen(
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    enableCameraUploadPageShowing = true,
                ),
                timelineFilterUiState = TimelineFilterUiState(
                    mediaSource = FilterMediaSource.CameraUpload
                ),
                onNavigateToCameraUploadsSettings = onNavigateToCameraUploadsSettings
            )

            onNodeWithTag(ENABLE_CAMERA_UPLOADS_CONTENT_ENABLE_BUTTON_TAG)
                .performScrollTo()
                .performClick()

            verify(onNavigateToCameraUploadsSettings).invoke(
                LegacySettingsCameraUploadsActivityNavKey()
            )
        }
    }

    @Test
    fun `test that the loading view is displayed`() {
        composeRuleScope {
            setScreen(
                uiState = TimelineTabUiState(isLoading = true)
            )

            onNodeWithTag(TIMELINE_TAB_SCREEN_LOADING_SKELETON_VIEW_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the empty view is displayed`() {
        composeRuleScope {
            setScreen(
                uiState = TimelineTabUiState(isLoading = false),
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    status = CUStatusUiState.None
                )
            )

            onNodeWithTag(TIMELINE_TAB_SCREEN_EMPTY_BODY_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the CU page enable is requested`() {
        composeRuleScope {
            val setEnableCUPage = mock<(Boolean) -> Unit>()
            setScreen(
                uiState = TimelineTabUiState(isLoading = false),
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    status = CUStatusUiState.Disabled()
                ),
                timelineFilterUiState = TimelineFilterUiState(
                    mediaSource = FilterMediaSource.CameraUpload
                ),
                setEnableCUPage = setEnableCUPage
            )

            verify(setEnableCUPage).invoke(true)
        }
    }

    @Test
    fun `test that the grid view is displayed when the selected time period is All`() {
        composeRuleScope {
            val selectedTimePeriod = MediaTimePeriod.All
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -1L,
                            contentType = PhotosNodeContentType.Header,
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
                            isSensitive = false
                        )
                    )
                ),
                selectedPhotoIds = setOf(),
                selectedTimePeriod = selectedTimePeriod
            )

            onNodeWithTag(TIMELINE_TAB_CONTENT_GRID_VIEW_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the grid view is displayed when the selected time period is not All`() {
        composeRuleScope {
            val selectedTimePeriod = MediaTimePeriod.Years
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -1L,
                            contentType = PhotosNodeContentType.Header,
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
                            isSensitive = false
                        )
                    )
                ),
                selectedPhotoIds = setOf(),
                selectedTimePeriod = selectedTimePeriod
            )

            onNodeWithTag(TIMELINE_TAB_CONTENT_LIST_VIEW_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the photo modification time period selector is displayed when no photos are selected`() {
        composeRuleScope {
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -1L,
                            contentType = PhotosNodeContentType.Header,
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
                            isSensitive = false
                        )
                    )
                ),
                selectedPhotoIds = setOf(),
            )

            onNodeWithTag(TIMELINE_TAB_CONTENT_MEDIA_TIME_PERIOD_SELECTOR_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the photo modification time period selector is not displayed when we have selection`() {
        composeRuleScope {
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -1L,
                            contentType = PhotosNodeContentType.Header,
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
                            isSensitive = false
                        )
                    ),
                ),
                selectedPhotoIds = setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L),
            )

            onNodeWithTag(TIMELINE_TAB_CONTENT_MEDIA_TIME_PERIOD_SELECTOR_TAG).assertDoesNotExist()
        }
    }

    @Test
    fun `test that the time period selector height is reported when the selector is shown`() {
        composeRuleScope {
            var reportedHeight: Dp? = null
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(photoNode(id = 1L)),
                ),
                onTimePeriodSelectorHeightChanged = { reportedHeight = it },
            )

            waitForIdle()
            assertThat(reportedHeight).isNotNull()
            assertThat(reportedHeight!!).isGreaterThan(0.dp)
        }
    }

    @Test
    fun `test that the time period selector height is reported as 0 when photos are selected`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            var reportedHeight: Dp? = null
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(photoNode(id = 1L)),
                ),
                selectedPhotoIds = selectedIds,
                onTimePeriodSelectorHeightChanged = { reportedHeight = it },
            )
            waitForIdle()
            assertThat(reportedHeight!!).isGreaterThan(0.dp)

            selectedIds.add(1L)
            waitForIdle()

            assertThat(reportedHeight).isEqualTo(0.dp)
        }
    }

    @Test
    fun `test that the camera upload complete message is successfully cleared`() {
        composeRuleScope {
            val clearCameraUploadsCompletedMessage = mock<() -> Unit>()
            setScreen(
                mediaCameraUploadUiState = MediaCameraUploadUiState(
                    uploadComplete = triggered(content = 5)
                ),
                clearCameraUploadsCompletedMessage = clearCameraUploadsCompletedMessage
            )

            verify(clearCameraUploadsCompletedMessage).invoke()
        }
    }

    @Test
    fun `test that the photo is successfully clicked`() {
        val photoId = 1L
        composeRuleScope {
            val onPhotoClick = mock<(id: Long) -> Unit>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -photoId,
                            contentType = PhotosNodeContentType.PhotoNode,
                            id = photoId,
                            mediaType = MediaType.Image,
                            day = 1,
                            month = 1,
                            year = 1,
                            fullModificationTime = ZonedDateTime.now().toEpochSecond(),
                            thumbnailFilePath = null,
                            previewFilePath = null,
                            extension = "",
                            isFavourite = false,
                            isSensitive = false
                        )
                    )
                ),
                onPhotoClick = onPhotoClick,
            )

            onNodeWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .performScrollTo()
                .performClick()

            verify(onPhotoClick).invoke(photoId)
        }
    }

    @Test
    fun `test that the photo time period is successfully selected`() {
        composeRuleScope {
            val onMediaTimePeriodSelected = mock<(MediaTimePeriod) -> Unit>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        PhotosNodeContentItemV2(
                            key = -1L,
                            contentType = PhotosNodeContentType.Header,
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
                            isSensitive = false
                        )
                    ),
                ),
                selectedPhotoIds = setOf(),
                onMediaTimePeriodSelected = onMediaTimePeriodSelected
            )

            MediaTimePeriod.entries.forEach {
                val text = context.getString(it.stringResId)
                onNodeWithText(text, useUnmergedTree = true).performClick()

                verify(onMediaTimePeriodSelected).invoke(it)
            }
        }
    }

    @Test
    fun `test that drag selection extends over the photo range when dragging after a long press`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    up()
                }

            assertThat(selectedIds).containsExactly(1L, 2L, 3L)
        }
    }

    @Test
    fun `test that drag selection shrinks when dragging back towards the anchor`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    moveBy(Offset(-width.toFloat(), 0f))
                    up()
                }

            assertThat(selectedIds).containsExactly(1L, 2L)
        }
    }

    @Test
    fun `test that drag selection extends across rows when dragging vertically`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..6L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(0f, height.toFloat()))
                    up()
                }

            assertThat(selectedIds).containsExactly(1L, 2L, 3L, 4L)
        }
    }

    @Test
    fun `test that a long press without dragging only selects the pressed photo`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    up()
                }

            assertThat(selectedIds).containsExactly(1L)
        }
    }

    @Test
    fun `test that a photo selected before the drag is deselected when the range retreats over it`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf(2L, 3L)
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    moveBy(Offset(-width.toFloat(), 0f))
                    up()
                }

            assertThat(selectedIds).containsExactly(1L, 2L)
        }
    }

    @Test
    fun `test that dragging from a selected anchor deselects the swept range`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf(1L, 2L, 3L)
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    up()
                }

            assertThat(selectedIds).isEmpty()
        }
    }

    @Test
    fun `test that a deselecting drag restores cells the range retreats from`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf(1L, 2L, 3L)
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = (1L..3L).map { photoNode(id = it) },
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    moveBy(Offset(-width.toFloat(), 0f))
                    up()
                }

            assertThat(selectedIds).containsExactly(3L)
        }
    }

    @Test
    fun `test that taken down photos are excluded from the drag selection`() {
        composeRuleScope {
            val selectedIds = mutableStateSetOf<Long>()
            setScreen(
                uiState = TimelineTabUiState(
                    isLoading = false,
                    displayedPhotos = listOf(
                        photoNode(id = 1L),
                        photoNode(id = 2L, isTakenDown = true),
                        photoNode(id = 3L),
                    ),
                ),
                selectedPhotoIds = selectedIds,
                onPhotoSelected = { selectedIds.toggle(it) },
            )

            onAllNodesWithTag(PHOTOS_NODE_BODY_IMAGE_NODE_TAG)
                .onFirst()
                .performTouchInput {
                    down(center)
                    advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
                    moveBy(Offset(width.toFloat() * 2, 0f))
                    up()
                }

            assertThat(selectedIds).containsExactly(1L, 3L)
        }
    }

    private fun MutableSet<Long>.toggle(id: Long) {
        if (id in this) remove(id) else add(id)
    }

    private fun photoNode(
        id: Long,
        isTakenDown: Boolean = false,
    ) = PhotosNodeContentItemV2(
        key = -id,
        contentType = PhotosNodeContentType.PhotoNode,
        id = id,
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
        isTakenDown = isTakenDown,
    )

    private fun composeRuleScope(block: ComposeContentTestRule.() -> Unit) {
        with(composeRule) {
            block()
        }
    }

    private fun ComposeContentTestRule.setScreen(
        uiState: TimelineTabUiState = TimelineTabUiState(),
        mediaCameraUploadUiState: MediaCameraUploadUiState = MediaCameraUploadUiState(),
        timelineFilterUiState: TimelineFilterUiState = TimelineFilterUiState(),
        selectedPhotoIds: Set<Long> = setOf(),
        showTimelineSortDialog: Boolean = false,
        selectedTimePeriod: MediaTimePeriod = MediaTimePeriod.All,
        clearCameraUploadsCompletedMessage: () -> Unit = {},
        onNavigateToCameraUploadsSettings: (key: LegacySettingsCameraUploadsActivityNavKey) -> Unit = {},
        setEnableCUPage: (Boolean) -> Unit = {},
        onGridSizeChange: (value: TimelineGridSize) -> Unit = {},
        onSortDialogDismissed: () -> Unit = {},
        onSortOptionChange: (value: TimelineTabSortOptions) -> Unit = {},
        onPhotoClick: (id: Long) -> Unit = {},
        onPhotoSelected: (id: Long) -> Unit = {},
        handleCameraUploadsPermissionsResult: () -> Unit = {},
        handleNotificationPermissionResult: () -> Unit = {},
        onCUBannerDismissRequest: (status: CUStatusUiState) -> Unit = {},
        onNavigateToUpgradeAccount: (key: UpgradeAccountNavKey) -> Unit = {},
        onMediaTimePeriodSelected: (MediaTimePeriod) -> Unit = {},
        onTimePeriodSelectorHeightChanged: (Dp) -> Unit = {},
    ) {
        setContent {
            TimelineTabScreen(
                uiState = uiState,
                mediaCameraUploadUiState = mediaCameraUploadUiState,
                timelineFilterUiState = timelineFilterUiState,
                selectedPhotoIds = selectedPhotoIds,
                showTimelineSortDialog = showTimelineSortDialog,
                selectedTimePeriod = selectedTimePeriod,
                clearCameraUploadsCompletedMessage = clearCameraUploadsCompletedMessage,
                onNavigateToCameraUploadsSettings = onNavigateToCameraUploadsSettings,
                setEnableCUPage = setEnableCUPage,
                onGridSizeChange = onGridSizeChange,
                onSortDialogDismissed = onSortDialogDismissed,
                onSortOptionChange = onSortOptionChange,
                onPhotoClick = onPhotoClick,
                onPhotoSelected = onPhotoSelected,
                handleCameraUploadsPermissionsResult = handleCameraUploadsPermissionsResult,
                handleNotificationPermissionResult = handleNotificationPermissionResult,
                onCUBannerDismissRequest = onCUBannerDismissRequest,
                onNavigateToUpgradeAccount = onNavigateToUpgradeAccount,
                onMediaTimePeriodSelected = onMediaTimePeriodSelected,
                onTimePeriodSelectorHeightChanged = onTimePeriodSelectorHeightChanged,
            )
        }
    }
}
