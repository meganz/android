package mega.privacy.android.navigation.contract.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * A row that a feature contributes to a settings screen.
 *
 * The item owns its row, its state, its analytics event and its navigation. A settings screen
 * only groups the items by [section], sorts them by [preferredOrdinal] and renders them, so it does
 * not know which feature contributed an item.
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
     * Section of the screen that shows the item.
     *
     * The section must belong to the screen that the item is bound to, for example a
     * [SecuritySettingsSection] for an item bound with [SecuritySettings]. A screen does not show an
     * item of a section of another screen.
     */
    val section: SettingsSection

    /**
     * Returns true if the screen must show the row of the item.
     *
     * A screen calls this function before it draws the rows of a section, so that the dividers and
     * the card of the section include only the visible rows. A screen does not show a section if no
     * item of the section is visible. The default is true, so an item that is always available does
     * not override this function.
     *
     * The function is composable, so that an item can read its visibility from its own ViewModel,
     * for example with `hiltViewModel(key = key)`. The function must not draw content, because the
     * screen calls it outside of the row.
     */
    @Composable
    fun isVisible(): Boolean = true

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
