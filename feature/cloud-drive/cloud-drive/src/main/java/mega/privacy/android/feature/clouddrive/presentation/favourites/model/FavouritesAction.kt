package mega.privacy.android.feature.clouddrive.presentation.favourites.model

/**
 * Favourites action
 * This interface defines the UI actions that can be performed in the Favourites screen.
 */
sealed interface FavouritesAction {
    /**
     * Change view type clicked action
     */
    data object ChangeViewTypeClicked : FavouritesAction
}
