package mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.android.core.ui.model.LocalizedText

/**
 * @property messageEvent the outcome of emptying the rubbish bin, to show as a snackbar
 */
data class RubbishBinActionUiState(
    val messageEvent: StateEventWithContent<LocalizedText> = consumed(),
)
