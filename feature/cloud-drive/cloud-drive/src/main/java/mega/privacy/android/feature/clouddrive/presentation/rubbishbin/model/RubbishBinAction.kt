package mega.privacy.android.feature.clouddrive.presentation.rubbishbin.model

import mega.privacy.android.shared.nodes.model.NodeSortConfiguration

/**
 * UI actions of the rubbish bin screen
 */
sealed interface RubbishBinAction {

    data object ChangeViewTypeClicked : RubbishBinAction

    /**
     * @property sortConfiguration the sort order picked in the sort sheet
     */
    data class SetSortOrder(val sortConfiguration: NodeSortConfiguration) : RubbishBinAction

    data object ClearRubbishBinClicked : RubbishBinAction

    data object MessageShown : RubbishBinAction
}
