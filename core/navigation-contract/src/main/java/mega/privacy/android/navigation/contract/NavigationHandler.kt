package mega.privacy.android.navigation.contract

import androidx.navigation3.runtime.NavKey
import kotlin.reflect.KClass

/**
 * Interface providing comprehensive navigation capabilities for feature destinations.
 * This replaces the previous function-based navigation approach with a more structured interface.
 */
interface NavigationHandler : NavigationResultsHandler {
    /**
     * Navigate back to the previous screen in the back stack.
     */
    fun back()

    /**
     * Remove a specific destination from the back stack.
     * @param navKey The destination to remove
     */
    fun remove(navKey: NavKey)

    /**
     * Remove every destination that is an instance of [navKeyClass] from the back stack.
     * @param navKeyClass The class of the destinations to remove
     */
    fun removeAll(navKeyClass: KClass<out NavKey>)

    /**
     * Navigate to a specific destination.
     *
     * Note: Animation options in [NavOptions] (enter/exit transitions) are not supported
     * by this NavigationHandler. Only back stack manipulation options (e.g. popUpTo) are handled.
     *
     * @param destination The destination to navigate to
     * @param navOptions Optional navigation options for customizing navigation behavior
     */
    fun navigate(destination: NavKey, navOptions: NavOptions? = null)

    /**
     * Navigate to a specific destination within a hierarchy
     *
     * Note: Animation options in [NavOptions] (enter/exit transitions) are not supported
     * by this NavigationHandler. Only back stack manipulation options (e.g. popUpTo) are handled.
     *
     * @param destinations
     * @param navOptions Optional navigation options for customizing navigation behavior
     */
    fun navigate(destinations: List<NavKey>, navOptions: NavOptions? = null)

    /**
     * Pop back stack to a specific destination.
     *
     * @param destination The destination to pop back to
     * @param inclusive Whether to include the destination in the pop operation
     */
    fun backTo(destination: NavKey, inclusive: Boolean = false)

    /**
     * Clear the entire back stack and navigate to a destination.
     *
     * @param destination The destination to navigate to
     * @param navOptions Optional navigation options for customizing navigation behavior
     */
    fun navigateAndClearBackStack(destination: NavKey, navOptions: NavOptions? = null)

    /**
     * Navigate to a destination and clear the back stack up to a new parent destination.
     *
     * @param destination The destination to navigate to
     * @param newParent The new parent destination to set in the back stack
     * @param inclusive Whether to include the new parent in the pop operation
     * @param navOptions Optional navigation options for customizing navigation behavior
     */
    fun navigateAndClearTo(
        destination: NavKey,
        newParent: NavKey,
        inclusive: Boolean = false,
        navOptions: NavOptions? = null,
    ) =
        navigateAndClearTo(listOf(destination), newParent, inclusive, navOptions)

    /**
     * Navigate to a destination and clear the back stack up to a new parent destination.
     *
     * @param destination The destinations to navigate to
     * @param newParent The new parent destination to set in the back stack
     * @param inclusive Whether to include the new parent in the pop operation
     * @param navOptions Optional navigation options for customizing navigation behavior
     */
    fun navigateAndClearTo(
        destination: List<NavKey>,
        newParent: NavKey,
        inclusive: Boolean = false,
        navOptions: NavOptions? = null,
    )

    /**
     * Lets a destination that shows its own back stack, such as the home screens, show
     * destinations that this handler would otherwise add on top of that destination.
     *
     * While [host] is the top entry of this handler's back stack, each navigation without
     * [NavOptions.popUpTo] is offered to [navigate] first. When [navigate] returns true, the nested back stack shows the
     * destinations and this handler does not add them. When it returns false, this handler
     * navigates as usual.
     *
     * The default implementation ignores the request, because a handler without nested back stacks
     * has nothing to give to them.
     *
     * @param host the entry of this handler's back stack that shows the nested back stack
     * @param navigate shows the destinations in the nested back stack and returns true, or returns
     * false when the nested back stack cannot show them
     * @return the attachment, which the host must close when it leaves the composition
     */
    fun attachNestedNavigation(
        host: NavKey,
        navigate: (List<NavKey>) -> Boolean,
    ): AutoCloseable = AutoCloseable {}
}
