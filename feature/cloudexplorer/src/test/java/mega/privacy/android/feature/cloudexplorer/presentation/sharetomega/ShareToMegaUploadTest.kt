package mega.privacy.android.feature.cloudexplorer.presentation.sharetomega

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.cloudexplorer.presentation.uploadscanneddocument.UploadFlowTestApplication
import mega.privacy.android.shared.transfers.components.rememberUploadUrisEventState
import mega.privacy.android.shared.transfers.model.UploadFileUiState
import mega.privacy.android.shared.transfers.model.UploadFileViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = UploadFlowTestApplication::class)
internal class ShareToMegaUploadTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val startEvent = TransferTriggerEvent.StartUpload.Files(
        pathsAndNames = mapOf("content://zip/entry.txt" to null),
        destinationId = NodeId(7L),
        pitagTrigger = PitagTrigger.ShareFromApp,
    )

    @Test
    fun `test that the start event carries the upload started message when one is given`() {
        val startedEvents = mutableListOf<TransferTriggerEvent>()
        setContent(uploadStartedMessage = MESSAGE, onStartUpload = { startedEvents.add(it) })

        assertThat(startedEvents)
            .containsExactly(startEvent.copy(specificStartMessage = MESSAGE))
    }

    @Test
    fun `test that the start event is unchanged when no upload started message is given`() {
        val startedEvents = mutableListOf<TransferTriggerEvent>()
        setContent(uploadStartedMessage = null, onStartUpload = { startedEvents.add(it) })

        assertThat(startedEvents).containsExactly(startEvent)
    }

    @Test
    fun `test that the explorer closes when the upload starts with an upload started message`() {
        var closed = false
        setContent(uploadStartedMessage = MESSAGE, onCloseExplorerScreen = { closed = true })

        assertThat(closed).isTrue()
    }

    private fun setContent(
        uploadStartedMessage: String?,
        onStartUpload: (TransferTriggerEvent) -> Unit = {},
        onCloseExplorerScreen: () -> Unit = {},
    ) {
        val uploadFileViewModel = mock<UploadFileViewModel> {
            on { uiState } doReturn MutableStateFlow(
                UploadFileUiState(startUploadEvent = triggered(startEvent))
            )
        }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalSnackBarHostState provides SnackbarHostState()) {
                ShareToMegaUpload(
                    parentNodeId = NodeId(7L),
                    pitagTrigger = PitagTrigger.ShareFromApp,
                    uploadUrisEventState = rememberUploadUrisEventState(),
                    onStartUpload = onStartUpload,
                    onCloseExplorerScreen = onCloseExplorerScreen,
                    onNavigate = {},
                    viewModel = uploadFileViewModel,
                    uploadStartedMessage = uploadStartedMessage,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private companion object {
        const val MESSAGE = "Uploading 1 item to “Holiday photos”"
    }
}
