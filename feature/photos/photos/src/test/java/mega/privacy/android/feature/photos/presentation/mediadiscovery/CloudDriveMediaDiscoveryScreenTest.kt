package mega.privacy.android.feature.photos.presentation.mediadiscovery

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.core.transfers.widget.TransfersToolabarWidgetUiState
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidgetViewModel
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.photos.MediaListItem
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class CloudDriveMediaDiscoveryScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val transfersToolbarWidgetViewModel = mock<TransfersToolbarWidgetViewModel> {
        on { state } doReturn MutableStateFlow(TransfersToolabarWidgetUiState())
    }

    private val viewModelStore = mock<ViewModelStore> {
        on {
            get(argThat<String> {
                contains(TransfersToolbarWidgetViewModel::class.java.canonicalName.orEmpty())
            })
        } doReturn transfersToolbarWidgetViewModel
    }

    private val viewModelStoreOwner = mock<ViewModelStoreOwner> {
        on { viewModelStore } doReturn viewModelStore
    }

    private val snackbarHostState = SnackbarHostState()

    @Test
    fun `test that the snackbar is shown above the period selector when upload is not allowed`() {
        setScreen(hasWritePermission = false)

        assertSnackbarIsAbovePeriodSelector()
    }

    @Test
    fun `test that the snackbar is shown above the period selector when upload is allowed`() {
        setScreen(hasWritePermission = true)

        assertSnackbarIsAbovePeriodSelector()
    }

    @Test
    fun `test that the add content fab is not shown when fromFolderLink is true`() {
        setScreen(
            hasWritePermission = false,
            fromFolderLink = true,
            nodeSourceType = NodeSourceType.FOLDER_LINK,
        )

        composeRule.onNodeWithTag(MEDIA_DISCOVERY_FAB_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the add content fab is shown when upload is allowed`() {
        setScreen(hasWritePermission = true)

        composeRule.onNodeWithTag(MEDIA_DISCOVERY_FAB_TAG).assertIsDisplayed()
    }

    private fun setScreen(
        hasWritePermission: Boolean,
        fromFolderLink: Boolean = false,
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivity provides null,
                LocalViewModelStoreOwner provides viewModelStoreOwner,
                LocalSnackBarHostState provides snackbarHostState,
            ) {
                AndroidThemeForPreviews {
                    CloudDriveMediaDiscoveryScreen(
                        uiState = CloudDriveMediaDiscoveryUiState(
                            loadPhotosDone = true,
                            mediaListItemList = listOf(
                                MediaListItem.Separator(
                                    modificationTime = LocalDateTime.of(2026, 1, 1, 0, 0),
                                ),
                            ),
                            selectedPeriod = MediaTimePeriod.Years,
                            hasWritePermission = hasWritePermission,
                            fromFolderLink = fromFolderLink,
                            nodeSourceType = nodeSourceType,
                        ),
                        actionUiState = NodeActionState(),
                        multiNodeActionHandler = MultiNodeActionHandler { _, _ -> },
                        showUploadOptionsBottomSheet = false,
                        onBack = {},
                        onItemClicked = {},
                        onItemLongPressed = {},
                        selectAllItems = {},
                        deselectAllItems = {},
                        onMoreOptionsClicked = {},
                        onPeriodSelected = {},
                        onCardClick = {},
                        onFabClicked = {},
                        onUploadFilesClicked = {},
                        onUploadFolderClicked = {},
                        onScanDocumentClicked = {},
                        onCaptureClicked = {},
                        onNewFolderClicked = {},
                        onNewTextFileClicked = {},
                        onOpenLinkClicked = {},
                        onDismissUploadSheet = {},
                        onTransfersClicked = {},
                        onClickZoomIn = {},
                        onClickZoomOut = {},
                        onSetCurrentSort = {},
                        onSetCurrentMediaType = {},
                    )
                }
                LaunchedEffect(Unit) {
                    snackbarHostState.showSnackbar(
                        message = SNACKBAR_MESSAGE,
                        duration = SnackbarDuration.Indefinite,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun assertSnackbarIsAbovePeriodSelector() {
        val yearsChipText = composeRule.activity.getString(MediaTimePeriod.Years.stringResId)
        val snackbarBounds = composeRule.onNodeWithText(SNACKBAR_MESSAGE)
            .getUnclippedBoundsInRoot()
        val chipBounds = composeRule.onNodeWithText(yearsChipText, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()

        assertThat(snackbarBounds.bottom).isLessThan(chipBounds.top)
    }

    companion object {
        private const val SNACKBAR_MESSAGE = "2 items hidden"
    }
}
