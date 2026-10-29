package mega.privacy.android.navigation.contract

import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import javax.inject.Inject

/**
 * Resolves the navigation bar items and start destination from the enabled [MainNavItem]s,
 * the item ids that the user saved and the customisation feature flag.
 *
 * Every screen that must agree with the navigation bar uses this class, so that all of them
 * apply the same rules to the saved item ids.
 */
class MainNavigationBarReconciler @Inject constructor() {

    /**
     * Reconciles the navigation bar.
     *
     * When customisation is disabled, the bar shows the default items: the pinned
     * [PreferredSlot.First] item, the [PreferredSlot.Ordered] items by slot and the pinned
     * [PreferredSlot.Last] item, excluding [PreferredSlot.None] items. The start destination is
     * null, so that the start screen preference selects it.
     *
     * When customisation is enabled, the bar shows the pinned [PreferredSlot.First] item, at most
     * [MaxOrderableMainNavItems] orderable items and the pinned [PreferredSlot.Last] item. The
     * orderable items are the saved ids that match an enabled orderable item, in preference
     * order. Saved ids of pinned items and ids without a matching enabled item are skipped, and
     * saved ids after the limit are not shown. When no preference is saved, or when the saved
     * orderable ids do not match an enabled item, the default orderable items are used instead.
     * The start destination is always the first bar item, because the pinned first item must be
     * the start screen and the start screen preference must not select another item.
     *
     * @param enabledItems the enabled [MainNavItem]s
     * @param savedItemIds the item ids of the saved navigation items preference, in preference
     * order, null if no preference is saved
     * @param isCustomisationEnabled the customisable bottom navigation feature flag value
     * @return the resolved [MainNavigationBar]
     */
    operator fun invoke(
        enabledItems: Set<MainNavItem>,
        savedItemIds: List<String>?,
        isCustomisationEnabled: Boolean,
    ): MainNavigationBar {
        val defaultItems = enabledItems.sortedByPreferredSlot()
        if (!isCustomisationEnabled) {
            return MainNavigationBar(
                items = defaultItems,
                startDestination = null,
                isCustomised = false,
            )
        }
        val savedOrderableItems = savedItemIds?.let { savedOrderableItems(enabledItems, it) }
        val orderableItems = savedOrderableItems
            ?: defaultItems.filterNot { it.preferredSlot.isPinned }
        val items = enabledItems.filter { it.preferredSlot is PreferredSlot.First } +
                orderableItems.take(MaxOrderableMainNavItems) +
                enabledItems.filter { it.preferredSlot is PreferredSlot.Last }
        return MainNavigationBar(
            items = items,
            startDestination = items.firstOrNull()?.destination,
            isCustomised = savedOrderableItems != null,
        )
    }

    /**
     * The enabled orderable items of [savedItemIds] in preference order, or null when
     * [savedItemIds] has orderable ids but none of them matches an enabled item. An empty list means
     * that the user selected only the pinned items.
     */
    private fun savedOrderableItems(
        enabledItems: Set<MainNavItem>,
        savedItemIds: List<String>,
    ): List<MainNavItem>? {
        val pinnedIds = enabledItems.filter { it.preferredSlot.isPinned }.map { it.id }.toSet()
        val orderableItemsById = enabledItems
            .filterNot { it.preferredSlot.isPinned }
            .associateBy { it.id }
        val savedOrderableIds = savedItemIds.filterNot { it in pinnedIds }
        val items = savedOrderableIds.mapNotNull { orderableItemsById[it] }
        return items.takeUnless { it.isEmpty() && savedOrderableIds.isNotEmpty() }
    }
}

/**
 * The resolved navigation bar.
 *
 * @property items the items shown in the navigation bar, in display order
 * @property startDestination the destination of the start item, null when the start screen
 * preference selects the start screen
 * @property isCustomised true when the items come from the user's saved preference
 */
data class MainNavigationBar(
    val items: List<MainNavItem>,
    val startDestination: MainNavItemNavKey?,
    val isCustomised: Boolean,
)
