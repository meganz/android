package mega.privacy.android.navigation.contract

import kotlin.reflect.KClass

/**
 * Lightweight navigation options for back stack manipulation.
 *
 * Supports [launchSingleTop], [dropIfAlreadyShown], [bringToFront] and [popUpTo] operations.
 * Animation options are not supported as they are handled by the scene strategy.
 */
class NavOptions internal constructor(
    val launchSingleTop: Boolean,
    val dropIfAlreadyShown: Boolean,
    val bringToFront: Boolean,
    val popUpTo: PopUpTo?,
) {

    /**
     * Pop-up-to configuration specifying which destination to pop the back stack to.
     *
     * When [routeClass] is `null`, the pop targets the root of the back stack
     * (equivalent to `popUpTo(0)` in `androidx.navigation`).
     */
    class PopUpTo internal constructor(
        val routeClass: KClass<*>?,
        val inclusive: Boolean,
        val firstOccurrence: Boolean,
    ) {

        /**
         * Builder for constructing [PopUpTo] instances via DSL.
         */
        class Builder @PublishedApi internal constructor(
            private val routeClass: KClass<*>?,
        ) {
            /**
             * Whether the destination itself should be popped from the back stack.
             */
            var inclusive: Boolean = false

            /**
             * Whether to pop to the first (oldest) matching destination instead of the most
             * recent one. Use when the back stack can hold several instances of [routeClass]
             * and the whole cluster should be cleared, e.g. folder link screens stacked
             * through search results.
             */
            var firstOccurrence: Boolean = false

            fun build() = PopUpTo(routeClass, inclusive, firstOccurrence)
        }
    }

    /**
     * Builder for constructing [NavOptions] instances via DSL.
     */
    class Builder {
        /**
         * Whether the destination should be launched as single top.
         *
         * When `true`, an existing instance of the same destination at the top of the back stack
         * is removed and the new one is added in its place.
         */
        var launchSingleTop: Boolean = false

        /**
         * Whether the navigation should be dropped when the destination is already on the back stack.
         *
         * When `true`, if an instance of the same destination is already present anywhere on the
         * back stack, the navigation request is ignored and the existing instance is kept in place.
         * Unlike [launchSingleTop], no existing entry is removed or moved.
         */
        var dropIfAlreadyShown: Boolean = false

        /**
         * Whether an entry already on the back stack should be moved to the top instead of being
         * added a second time.
         *
         * Entries are matched by destination **type**, not by equality, so a destination whose
         * type is already on top is dropped even when its arguments differ, and the entry and the
         * state it holds are kept. Otherwise every entry of that type is removed and the new one
         * is added on top, which keeps the entries above it in place.
         *
         * Do not combine it with [launchSingleTop] or [popUpTo]: both are applied against a back
         * stack this option has already changed.
         */
        var bringToFront: Boolean = false

        @PublishedApi
        internal var popUpTo: PopUpTo? = null

        /**
         * Pop up to a destination identified by its reified type.
         */
        inline fun <reified T : Any> popUpTo(block: PopUpTo.Builder.() -> Unit = {}) {
            popUpTo = PopUpTo.Builder(routeClass = T::class).apply(block).build()
        }

        fun popUpTo(routeClass: KClass<*>, block: PopUpTo.Builder.() -> Unit = {}) {
            popUpTo = PopUpTo.Builder(routeClass = routeClass).apply(block).build()
        }

        /**
         * Pop up to the root of the back stack, equivalent to `popUpTo(0)` in
         * `androidx.navigation`.
         */
        fun popUpToRoot(block: PopUpTo.Builder.() -> Unit = {}) {
            popUpTo = PopUpTo.Builder(routeClass = null).apply(block).build()
        }

        fun build(): NavOptions {
            require(!(bringToFront && (launchSingleTop || popUpTo != null))) {
                "bringToFront cannot be combined with launchSingleTop or popUpTo"
            }
            return NavOptions(launchSingleTop, dropIfAlreadyShown, bringToFront, popUpTo)
        }
    }
}

/**
 * DSL function for building [NavOptions].
 *
 * Usage:
 * ```
 * navOptions {
 *     launchSingleTop = true
 * }
 *
 * navOptions {
 *     dropIfAlreadyShown = true
 * }
 *
 * navOptions {
 *     popUpTo<Destination> {
 *         inclusive = true
 *     }
 * }
 *
 * navOptions {
 *     popUpToRoot {
 *         inclusive = true
 *     }
 * }
 * ```
 */
inline fun navOptions(block: NavOptions.Builder.() -> Unit): NavOptions =
    NavOptions.Builder().apply(block).build()
