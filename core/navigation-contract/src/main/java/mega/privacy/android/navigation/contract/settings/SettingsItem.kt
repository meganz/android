package mega.privacy.android.navigation.contract.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * A row that a feature contributes to a settings screen.
 *
 * The item owns its row, its state, its analytics event and its navigation. A settings screen
 * only sorts the items by [preferredOrdinal] and renders them, so it does not know which feature
 * contributed an item.
 *
 * A feature binds an item into the set of one settings screen with `@IntoSet` and the qualifier of
 * that screen, for example [SecuritySettings].
 */
interface SettingsItem {
    /**
     * Unique key of the item on its screen. Use it as the key of the row, for example in a lazy list.
     */
    val key: String

    /**
     * Position of the item on its screen. A screen shows items with a lower value first.
     */
    val preferredOrdinal: Int

    /**
     * Shows the row of the item.
     *
     * This is an intentional exception to the rule that a [NavigationHandler] is not passed to
     * child composables. The item is a self-contained contribution, not a reusable screen, so it
     * opens its own destination. A row must call the handler only from a user action.
     *
     * @param navigationHandler Handler that the item uses to open its destination
     * @param modifier Modifier that the screen applies to the row
     */
    @Composable
    fun Content(navigationHandler: NavigationHandler, modifier: Modifier)
}
