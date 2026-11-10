package mega.privacy.android.feature.chat.sharedfiles.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.node.NameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileOpening
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesActionResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.feature.chat.sharedfiles.view.SharedFilesPreviewData
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SharedFilesEventsTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler> {
        on { monitorResult<Any>(any()) } doReturn emptyFlow()
    }
    private val transferHandler = mock<TransferHandler>()
    private val onShowOptions = mock<(Long) -> Unit>()
    private val onLaunchNameCollisions = mock<(List<NameCollision>) -> Unit>()
    private val onTransferEventConsumed = mock<() -> Unit>()
    private val onNameCollisionEventConsumed = mock<() -> Unit>()
    private val onActionResultEventConsumed = mock<() -> Unit>()
    private val onPaywallEventConsumed = mock<() -> Unit>()
    private val onOpenFileEventConsumed = mock<() -> Unit>()
    private val snackbarHostState = SnackbarHostState()

    @Test
    fun `test that the entry goes back when the chat is unavailable`() {
        setEvents(SharedFilesUiState.Unavailable)

        composeRule.runOnIdle { verify(navigationHandler).back() }
    }

    @Test
    fun `test that a download is handed to the transfer handler`() {
        val event = mock<TransferTriggerEvent.StartDownloadNode>()

        setEvents(SharedFilesPreviewData.data().copy(transferEvent = triggered(event)))

        composeRule.runOnIdle {
            verify(transferHandler).setTransferEvent(event)
            verify(onTransferEventConsumed).invoke()
        }
    }

    @Test
    fun `test that name collisions open the name collision screen`() {
        val collisions = listOf(mock<NodeNameCollision.Chat>())

        setEvents(SharedFilesPreviewData.data().copy(nameCollisionEvent = triggered(collisions)))

        composeRule.runOnIdle {
            verify(onLaunchNameCollisions).invoke(collisions)
            verify(onNameCollisionEventConsumed).invoke()
        }
    }

    @Test
    fun `test that the paywall opens when an action is over the storage quota`() {
        setEvents(SharedFilesPreviewData.data().copy(paywallEvent = triggered))

        composeRule.runOnIdle {
            verify(navigationHandler).navigate(OverDiskQuotaPaywallWarningNavKey, null)
            verify(onPaywallEventConsumed).invoke()
        }
    }

    @Test
    fun `test that a file opens in its viewer`() {
        val viewer = LegacyTextEditorNavKey(chatId = 1L, messageId = 2L)

        setEvents(
            SharedFilesPreviewData.data()
                .copy(openFileEvent = triggered(SharedFileOpening.Viewer(viewer)))
        )

        composeRule.runOnIdle {
            verify(navigationHandler).navigate(viewer, null)
            verify(onOpenFileEventConsumed).invoke()
        }
    }

    @Test
    fun `test that the options show when no viewer opens the file`() {
        setEvents(
            SharedFilesPreviewData.data()
                .copy(openFileEvent = triggered(SharedFileOpening.Options(2L)))
        )

        composeRule.runOnIdle {
            verify(onShowOptions).invoke(2L)
            verify(onOpenFileEventConsumed).invoke()
        }
    }

    @Test
    fun `test that a snackbar shows when the files are already available offline`() {
        setEvents(actionResult(SharedFilesActionResult.AlreadyAvailableOffline))

        assertSnackbar(fromId(sharedR.string.file_already_exists))
        composeRule.runOnIdle { verify(onActionResultEventConsumed).invoke() }
    }

    @Test
    fun `test that a snackbar reports the copied files when the import succeeds`() {
        setEvents(
            actionResult(
                SharedFilesActionResult.Imported(
                    MoveRequestResult.GeneralMovement(count = 2, errorCount = 0)
                )
            )
        )

        assertSnackbar(fromPluralId(sharedR.plurals.copy_node_general_snackbar_success, 2))
    }

    @Test
    fun `test that a snackbar shows when the import fails`() {
        setEvents(actionResult(SharedFilesActionResult.ImportFailed))

        assertSnackbar(fromId(sharedR.string.import_success_error))
    }

    @Test
    fun `test that a snackbar shows when the forward fails`() {
        setEvents(actionResult(SharedFilesActionResult.ForwardFailed))

        assertSnackbar(fromId(sharedR.string.general_text_error))
    }

    @Test
    fun `test that a snackbar shows when the delete fails`() {
        setEvents(actionResult(SharedFilesActionResult.DeleteFailed))

        assertSnackbar(fromId(sharedR.string.general_text_error))
    }

    @Test
    fun `test that the forward snackbar opens the chat that received the messages`() {
        setEvents(
            actionResult(
                SharedFilesActionResult.Forwarded(ForwardMessagesResult.AllSucceeded(CHAT_ID, 1))
            )
        )

        composeRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        val snackbar = requireNotNull(snackbarHostState.currentSnackbarData)
        assertThat(snackbar.visuals.message).isEqualTo("Message forwarded")
        assertThat(snackbar.visuals.actionLabel)
            .isEqualTo(fromId(sharedR.string.general_view_button))

        snackbar.performAction()

        composeRule.runOnIdle {
            verify(navigationHandler).navigate(ShowChatMessagesNavKey(CHAT_ID), null)
        }
    }

    @Test
    fun `test that the forward snackbar has no action when the messages went to several chats`() {
        setEvents(
            actionResult(
                SharedFilesActionResult.Forwarded(ForwardMessagesResult.AllSucceeded(null, 2))
            )
        )

        composeRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo("Messages forwarded")
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.actionLabel).isNull()
    }

    private fun actionResult(result: SharedFilesActionResult) =
        SharedFilesPreviewData.data().copy(actionResultEvent = triggered(result))

    private fun assertSnackbar(message: String) {
        composeRule.waitUntil { snackbarHostState.currentSnackbarData != null }
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message).isEqualTo(message)
    }

    private fun setEvents(uiState: SharedFilesUiState) {
        composeRule.setContent {
            CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                SharedFilesEvents(
                    uiState = uiState,
                    navigationHandler = navigationHandler,
                    transferHandler = transferHandler,
                    onShowOptions = onShowOptions,
                    onLaunchNameCollisions = onLaunchNameCollisions,
                    onTransferEventConsumed = onTransferEventConsumed,
                    onNameCollisionEventConsumed = onNameCollisionEventConsumed,
                    onActionResultEventConsumed = onActionResultEventConsumed,
                    onPaywallEventConsumed = onPaywallEventConsumed,
                    onOpenFileEventConsumed = onOpenFileEventConsumed,
                )
            }
        }
    }

    private companion object {
        const val CHAT_ID = 10L
    }
}
