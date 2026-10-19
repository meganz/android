package mega.privacy.android.app.appstate.content.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries

/**
 * Decorates the entries of every stack of [backStack] and returns the entries that must be shown:
 * the start stack beneath the selected stack, the same keys as [TopLevelBackStack.backStack].
 *
 * Each stack has its own [rememberDecoratedNavEntries] call and its own decorators from
 * [entryDecorators]. A [rememberDecoratedNavEntries] call removes the state of an entry (saved
 * state, ViewModels, retained values) when the entry is no longer in the list given to that call.
 * If only the shown entries were decorated, a switch to another top level would remove the state
 * of every entry of the previous stack. With one call per stack, the entries of an inactive stack
 * stay in their call, so their state is removed only when they are removed from their stack.
 *
 * @param entryDecorators Creates the decorators of one stack. It is called once for each stack,
 * so that a pop in one stack cannot remove the state of an equal key in another stack.
 */
@Composable
internal fun <T : NavKey, U : T> rememberTopLevelNavEntries(
    backStack: TopLevelBackStack<T, U>,
    entryDecorators: @Composable () -> List<NavEntryDecorator<T>>,
    entryProvider: (T) -> NavEntry<T>,
): List<NavEntry<T>> {
    val entriesByTopLevelKey = backStack.topLevelBackStacks.mapValues { (topLevelKey, stack) ->
        key(topLevelKey) {
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = entryDecorators(),
                entryProvider = entryProvider.providingTopLevelNavKeyClass(topLevelKey),
            )
        }
    }
    return backStack.visible(
        stackOf = { entriesByTopLevelKey[it].orEmpty() },
        identity = { it.contentKey },
    )
}
