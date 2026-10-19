package mega.privacy.android.core.nodecomponents.dialog.delete

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.compose.ui.window.DialogProperties
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.destination.OverDiskQuotaPaywallWarningNavKey

/**
 * Navigation arguments for the move to rubbish or delete dialog
 *
 * @property isInRubbish Whether the nodes are already in rubbish bin
 * @property nodeHandles List of node handles to process
 */
@Serializable
data class MoveToRubbishOrDeleteDialogArgs(
    val isInRubbish: Boolean,
    val nodeHandles: List<Long>
) : NavKey {
    companion object {
        /** Result key published when the user confirms the positive action. */
        const val RESULT = "MoveToRubbishOrDeleteDialogArgs:result"
    }
}

/**
 * Result published by [MoveToRubbishOrDeleteNodeDialogM3] when the user clicks the
 * positive button. [isInRubbish] mirrors the dialog mode so subscribers can tell
 * apart a confirmed Move-to-Rubbish from a confirmed Delete-Permanently.
 */
@Serializable
data class MoveToRubbishOrDeleteDialogResult(val isInRubbish: Boolean)

/**
 * Navigation function to add the move to rubbish or delete dialog to the navigation graph
 *
 * @param onBack Callback when the dialog is dismissed without confirming (cancel or back press).
 *   It is NOT called on confirm — [returnResult] already pops the dialog off the back stack.
 *   It is also called before the over disk quota paywall opens.
 * @param navigate Callback to navigate to another destination, used to open the over disk quota
 *   paywall when the move to rubbish bin is blocked.
 * @param returnResult Callback to publish [MoveToRubbishOrDeleteDialogResult] when the user
 *   confirms; subscribers monitor [MoveToRubbishOrDeleteDialogArgs.RESULT].
 */
internal fun EntryProviderScope<NavKey>.moveToRubbishOrDeleteDialogM3(
    onBack: () -> Unit,
    navigate: (NavKey) -> Unit,
    returnResult: (String, MoveToRubbishOrDeleteDialogResult) -> Unit,
) {
    entry<MoveToRubbishOrDeleteDialogArgs>(
        metadata = DialogSceneStrategy.dialog(
            DialogProperties(
                windowTitle = "Move to Rubbish or Delete Dialog"
            )
        )
    ) { key ->
        MoveToRubbishOrDeleteNodeDialogM3(
            nodes = key.nodeHandles,
            isNodeInRubbish = key.isInRubbish,
            onDismiss = onBack,
            onConfirm = {
                // returnResult already pops this dialog off the back stack. Do NOT also call
                // onBack() here — that extra pop removed the screen behind the dialog (e.g. the
                // open shared folder, or the text editor), sending the user too far back. Screens
                // that need to close themselves after the move (e.g. the text editor) do so via
                // their own result monitor on MoveToRubbishOrDeleteDialogArgs.RESULT.
                returnResult(
                    MoveToRubbishOrDeleteDialogArgs.RESULT,
                    MoveToRubbishOrDeleteDialogResult(isInRubbish = key.isInRubbish),
                )
            },
            onOverDiskQuotaPaywall = {
                onBack()
                navigate(OverDiskQuotaPaywallWarningNavKey)
            },
        )
    }
}
