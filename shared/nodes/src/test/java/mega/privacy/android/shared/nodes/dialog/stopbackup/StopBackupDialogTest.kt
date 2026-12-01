package mega.privacy.android.shared.nodes.dialog.stopbackup

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class StopBackupDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private class TestLifecycleOwner(state: Lifecycle.State) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = state }
        override val lifecycle: Lifecycle
            get() = registry
    }

    private val navKey = StopBackupDialogNavKey(
        syncId = 3L,
        rootNodeId = NodeId(30L),
        folderName = "Backup",
    )

    private fun setContent(
        navKey: StopBackupDialogNavKey = this.navKey,
        uiState: StopBackupDialogUiState = StopBackupDialogUiState(),
        lifecycleState: Lifecycle.State = Lifecycle.State.RESUMED,
        onSelectDestination: (Boolean) -> Unit = {},
        onDismiss: () -> Unit = {},
    ): StopBackupDialogViewModel {
        val viewModel = mock<StopBackupDialogViewModel> {
            on { this.uiState } doReturn MutableStateFlow(uiState)
        }
        val lifecycleOwner = TestLifecycleOwner(lifecycleState)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                StopBackupDialog(
                    navKey = navKey,
                    onSelectDestination = onSelectDestination,
                    onDismiss = onDismiss,
                    viewModel = viewModel,
                )
            }
        }
        return viewModel
    }

    @Test
    fun `test that the dialog calls onShown when it is resumed`() {
        val viewModel = setContent()

        verify(viewModel).onShown(navKey)
    }

    @Test
    fun `test that the dialog does not call onShown when it is composed but not resumed`() {
        val viewModel = setContent(lifecycleState = Lifecycle.State.STARTED)

        verify(viewModel, never()).onShown(navKey)
    }

    @Test
    fun `test that the move button calls onMoveClicked`() {
        val viewModel = setContent()

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_stop_backup_confirm_dialog_move_cloud_drive)
        ).performClick()

        verify(viewModel).onMoveClicked()
    }

    @Test
    fun `test that the open picker event opens the picker that the event selects`() {
        val onSelectDestination = mock<(Boolean) -> Unit>()
        val viewModel = setContent(
            uiState = StopBackupDialogUiState(
                isSelectingDestination = true,
                openPickerEvent = triggered(true),
            ),
            onSelectDestination = onSelectDestination,
        )

        verify(onSelectDestination).invoke(true)
        verify(viewModel).onOpenPickerEventConsumed()
    }

    @Test
    fun `test that the delete button calls onDeleteClicked`() {
        val viewModel = setContent()

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_stop_backup_confirm_dialog_delete_permanently)
        ).performClick()

        verify(viewModel).onDeleteClicked(navKey)
    }

    @Test
    fun `test that the dialog shows the stop backup text when a backup uses the folder`() {
        setContent()

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_stop_backup_confirm_dialog_text)
        ).assertExists()
        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_remove_backup_folder_confirm_dialog_text)
        ).assertDoesNotExist()
    }

    @Test
    fun `test that the dialog shows the remove backup folder text when no backup uses the folder`() {
        setContent(navKey = navKey.copy(syncId = null))

        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_remove_backup_folder_confirm_dialog_title)
        ).assertExists()
        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_remove_backup_folder_confirm_dialog_text)
        ).assertExists()
        composeTestRule.onNodeWithText(
            context.getString(sharedR.string.sync_stop_backup_confirm_dialog_title)
        ).assertDoesNotExist()
    }

    @Test
    fun `test that the dialog is hidden while the destination is selected`() {
        setContent(uiState = StopBackupDialogUiState(isSelectingDestination = true))

        composeTestRule.onNodeWithTag(STOP_BACKUP_CONFIRMATION_DIALOG_BODY_TEST_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the close event dismisses the dialog`() {
        val onDismiss = mock<() -> Unit>()
        val viewModel = setContent(
            uiState = StopBackupDialogUiState(closeEvent = triggered),
            onDismiss = onDismiss,
        )

        verify(onDismiss).invoke()
        verify(viewModel).onCloseEventConsumed()
    }
}
