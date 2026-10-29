package mega.privacy.android.navigation.contract

/**
 * Defines the preferred slot for a navigation item
 */
sealed interface PreferredSlot {

    /**
     * True when the item has a fixed position that the user cannot change or remove.
     */
    val isPinned: Boolean
        get() = this is First || this is Last

    /**
     * Specifies that this item is pinned to the first slot.
     *
     * The first slot is non-removable and is the start screen when the navigation bar is
     * customisable; only one item may use it.
     */
    data object First : PreferredSlot

    /**
     * Specifies a specific slot number (0-based)
     */
    data class Ordered(val slot: Int) : PreferredSlot

    /**
     * Specifies that this item is pinned to the last slot.
     *
     * The last slot is non-removable and reserved for the Menu item; only one item may use it.
     */
    data object Last : PreferredSlot

    /**
     * Specifies that this item has no default slot.
     *
     * It never appears in the navigation bar unless the user explicitly adds it via the
     * navigation items preference.
     */
    data object None : PreferredSlot
}
