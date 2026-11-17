package mega.privacy.android.core.nodecomponents.action.eventhandler

/**
 * The menu surface that the user tapped a node action on.
 *
 * Each surface has its own analytics events, so that the usage of each surface can be counted
 * separately.
 */
enum class NodeMenuActionSource {
    /**
     * The node options bottom sheet of a single node.
     */
    BottomSheet,

    /**
     * The toolbar and its More menu in selection mode.
     */
    SelectionToolbar,
}
