package mega.privacy.android.shared.nodes.dialog.batchrename

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.batchrename.BatchRenameTextPosition
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameInput
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameMode
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameTextField
import mega.privacy.android.shared.nodes.dialog.batchrename.model.BatchRenameUiState

class BatchRenameDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogAddTextEmpty() {
        Dialog(BatchRenameUiState(itemCount = 5))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogAddTextReady() {
        Dialog(addTextReadyState)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogAddTextBeforeName() {
        Dialog(
            addTextReadyState.copy(
                input = addTextReadyState.input.copy(
                    addText = "2026_",
                    addTextPosition = BatchRenameTextPosition.BeforeName,
                ),
                example = "2026_Holiday beach.jpg",
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogReplaceText() {
        Dialog(replaceTextState)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogReplaceTextRemove() {
        Dialog(
            replaceTextState.copy(
                input = replaceTextState.input.copy(replaceWithText = ""),
                example = "beach.jpg",
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogInvalidCharacters() {
        Dialog(
            BatchRenameUiState(
                itemCount = 5,
                input = BatchRenameInput(addText = "a/b"),
                example = "Holiday beacha/b.jpg",
                fieldsWithInvalidCharacters = setOf(BatchRenameTextField.AddText),
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogExtensionChangeOneFile() {
        Dialog(replaceTextState.copy(extensionChangeCount = 1), showExtensionConfirmation = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BatchRenameDialogExtensionChangeFiles() {
        Dialog(replaceTextState.copy(extensionChangeCount = 3), showExtensionConfirmation = true)
    }

    /**
     * The phone height in landscape is close to the height that is left when the keyboard is
     * open in portrait, so the fields must scroll between the fixed title and buttons.
     */
    @PreviewTest
    @Preview(device = "spec:width=914dp,height=411dp,orientation=landscape")
    @Composable
    fun BatchRenameDialogAddTextLandscape() {
        Dialog(addTextReadyState)
    }

    @PreviewTest
    @Preview(device = "spec:width=914dp,height=411dp,orientation=landscape")
    @Composable
    fun BatchRenameDialogReplaceTextLandscape() {
        Dialog(replaceTextState)
    }

    @Composable
    private fun Dialog(
        uiState: BatchRenameUiState,
        showExtensionConfirmation: Boolean = false,
    ) {
        AndroidThemeForPreviews {
            BatchRenameDialogView(
                uiState = uiState,
                onModeSelected = {},
                onAddTextChanged = {},
                onAddTextPositionSelected = {},
                onFindTextChanged = {},
                onReplaceWithTextChanged = {},
                onRename = {},
                onCancel = {},
                initialShowExtensionConfirmation = showExtensionConfirmation,
            )
        }
    }

    private val addTextReadyState = BatchRenameUiState(
        itemCount = 5,
        input = BatchRenameInput(addText = "_Curaçao 2026"),
        example = "Holiday beach_Curaçao 2026.jpg",
        isRenameEnabled = true,
    )

    private val replaceTextState = BatchRenameUiState(
        itemCount = 5,
        input = BatchRenameInput(
            mode = BatchRenameMode.ReplaceText,
            findText = "holiday",
            replaceWithText = "Trip",
        ),
        example = "Trip beach.jpg",
        isRenameEnabled = true,
    )
}
