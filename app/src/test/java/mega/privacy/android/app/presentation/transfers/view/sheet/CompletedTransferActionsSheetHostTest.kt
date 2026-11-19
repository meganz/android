package mega.privacy.android.app.presentation.transfers.view.sheet

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.presentation.transfers.model.completed.CompletedTransferActionsUiState
import mega.privacy.android.app.presentation.transfers.model.completed.CompletedTransferActionsViewModel
import mega.privacy.android.app.presentation.transfers.model.completed.ViewInFolderEvent
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w1080dp-h1920dp")
class CompletedTransferActionsSheetHostTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val transfer = CompletedTransfer(
        id = 5,
        fileName = "IMG_5.jpg",
        type = TransferType.GENERAL_UPLOAD,
        state = TransferState.STATE_COMPLETED,
        size = "2 KB",
        handle = 10L,
        path = "/storage/emulated/0/Sync",
        displayPath = "Sync",
        isOffline = false,
        timestamp = 1_760_538_420_000L,
        error = null,
        errorCode = null,
        originalPath = "/storage/emulated/0/Sync/IMG_5.jpg",
        parentHandle = 11L,
        appData = emptyList(),
    )
    private val uiState =
        MutableStateFlow(CompletedTransferActionsUiState(completedTransfer = transfer))
    private val viewModel = mock<CompletedTransferActionsViewModel> {
        on { this.uiState } doReturn uiState
    }
    private val viewModelStore = mock<ViewModelStore> {
        on {
            get(argThat<String> {
                contains(CompletedTransferActionsViewModel::class.java.canonicalName.orEmpty())
            })
        } doReturn viewModel
    }
    private val viewModelStoreOwner = mock<ViewModelStoreOwner> {
        on { this.viewModelStore } doReturn viewModelStore
    }
    private val navigationHandler = mock<NavigationHandler>()
    private val onClear = mock<() -> Unit>()
    private val onDismiss = mock<() -> Unit>()

    @Test
    fun `test that the clear item invokes the given callback and not the transfers clear`() {
        setHost()

        composeTestRule.onNodeWithTag(TEST_TAG_CLEAR_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onClear, times(1)).invoke()
        verify(viewModel, never()).clearTransfer(any())
        verify(onDismiss, times(1)).invoke()
    }

    @Test
    fun `test that the host checks the transfer and its uploaded local file when it is shown`() {
        setHost()

        verify(viewModel, times(1))
            .checkCompletedTransferActions(transfer, openUploadsFromLocalFile = true)
    }

    @Test
    fun `test that open with is shown for an upload when its local file can be opened`() {
        uiState.value = uiState.value.copy(canOpenUploadedFile = true)

        setHost()

        composeTestRule.onNodeWithTag(TEST_TAG_OPEN_WITH_ACTION).assertExists()
    }

    @Test
    fun `test that the host passes the navigation handler to the sheet`() {
        uiState.value = uiState.value.copy(
            viewInFolderEvent = triggered(
                ViewInFolderEvent.Upload(fileName = transfer.fileName, parentNodeId = NodeId(11L)),
            ),
        )

        setHost()

        verify(navigationHandler).navigate(
            CloudDriveNavKey(nodeHandle = 11L, highlightedNodeNames = listOf(transfer.fileName)),
            null,
        )
    }

    private fun setHost() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides viewModelStoreOwner) {
                CompletedTransferActionsSheetHost(
                    completedTransfer = transfer,
                    fileTypeResId = null,
                    previewUri = null,
                    navigationHandler = navigationHandler,
                    onClear = onClear,
                    onDismiss = onDismiss,
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
