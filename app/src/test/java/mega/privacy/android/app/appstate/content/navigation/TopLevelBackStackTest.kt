package mega.privacy.android.app.appstate.content.navigation

import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class TopLevelBackStackTest {

    private lateinit var underTest: TopLevelBackStack<NavKey, MainNavItemNavKey>

    private data object StartKey : MainNavItemNavKey
    private data object TopLevelKey1 : MainNavItemNavKey
    private data object TopLevelKey2 : MainNavItemNavKey
    private data class ParameterisedTopLevelKey(val tab: String? = null) : MainNavItemNavKey
    private data object Destination1 : NavKey
    private data object Destination2 : NavKey
    private data object Destination3 : NavKey
    private data object Destination4 : NavKey

    @BeforeEach
    fun setUp() {
        underTest = TopLevelBackStack(StartKey)
    }

    @Test
    fun `test that initialization sets startKey correctly`() {
        assertThat(underTest.startKey).isEqualTo(StartKey)
    }

    @Test
    fun `test that initialization sets topLevelKey to startKey`() {
        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
    }

    @Test
    fun `test that initialization creates backStack with startKey`() {
        assertThat(underTest.backStack).containsExactly(StartKey)
    }

    @Test
    fun `test that add adds key to current top level stack`() {
        underTest.add(Destination1)
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1)
    }

    @Test
    fun `test that add adds multiple keys sequentially`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.add(Destination3)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            Destination2,
            Destination3
        )
    }

    @Test
    fun `test that backstack contains root and current top level`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        assertThat(underTest.topLevelKey).isEqualTo(TopLevelKey1)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            TopLevelKey1,
            Destination2
        )
    }

    @Test
    fun `test that switchTopLevel creates new top level if it does not exist`() {
        assertThat(underTest.topLevelBackStacks).hasSize(1)
        underTest.switchTopLevel(TopLevelKey1)
        assertThat(underTest.topLevelKey).isEqualTo(TopLevelKey1)
        assertThat(underTest.topLevelBackStacks).hasSize(2)
    }

    @Test
    fun `test that switchTopLevel preserves startKey stack when switching`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        assertThat(underTest.topLevelBackStacks[StartKey]).containsExactly(StartKey, Destination1)
    }

    @Test
    fun `test that switchTopLevel to startKey only shows startKey stack`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        underTest.switchTopLevel(StartKey)
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1)
    }

    @Test
    fun `test that switchAndAdd creates new top level and adds keys`() {
        assertThat(underTest.topLevelBackStacks).hasSize(1)
        underTest.switchAndAdd(TopLevelKey1, Destination1, Destination2)
        assertThat(underTest.topLevelKey).isEqualTo(TopLevelKey1)
        assertThat(underTest.topLevelBackStacks).hasSize(2)
        assertThat(underTest.topLevelBackStacks[TopLevelKey1]).containsExactly(
            TopLevelKey1,
            Destination1,
            Destination2
        )
    }

    @Test
    fun `test that switchAndAdd switches to existing top level and adds keys`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        assertThat(underTest.topLevelBackStacks).hasSize(2)
        underTest.add(Destination2)
        underTest.switchAndAdd(StartKey, Destination3, Destination4)
        assertThat(underTest.topLevelBackStacks).hasSize(2)
        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            Destination3,
            Destination4
        )
    }

    @Test
    fun `test that removeLast removes last item when stack has more than one item`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.removeLast()
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1)
    }

    @Test
    fun `test that removeLast switches to startKey when only one item in non-startKey stack`() {
        underTest.switchTopLevel(TopLevelKey1)
        underTest.removeLast()
        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
        assertThat(underTest.backStack).containsExactly(StartKey)
    }

    @Test
    fun `test that removeLast does nothing when stack is at startKey with only startKey`() {
        underTest.removeLast()
        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
        assertThat(underTest.backStack).containsExactly(StartKey)
    }

    @Test
    fun `test that replaceStack replaces current stack with new keys`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.replaceStack(Destination3, Destination4)
        assertThat(underTest.backStack).containsExactly(StartKey, Destination3, Destination4)
    }

    @Test
    fun `test that replaceStack with empty vararg creates a stack with only the start key`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.replaceStack()
        assertThat(underTest.backStack).containsExactly(StartKey)
    }

    @Test
    fun `test that addAll adds multiple destinations to current stack`() {
        underTest.addAll(listOf(Destination1, Destination2, Destination3))
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            Destination2,
            Destination3
        )
    }

    @Test
    fun `test that addAll adds to existing stack`() {
        underTest.add(Destination1)
        underTest.addAll(listOf(Destination2, Destination3))
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            Destination2,
            Destination3
        )
    }

    @Test
    fun `test that addAll moves existing destinations to the top instead of duplicating`() {
        underTest.add(Destination1)
        underTest.add(Destination2)

        underTest.addAll(listOf(Destination1, Destination3))

        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination2,
            Destination1,
            Destination3,
        ).inOrder()
        assertThat(underTest.backStack.count { it == Destination1 }).isEqualTo(1)
    }

    @Test
    fun `test that addAll reorders the whole stack when all destinations were already present`() {
        underTest.add(Destination1)
        underTest.add(Destination2)

        underTest.addAll(listOf(Destination2, Destination1))

        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination2,
            Destination1,
        ).inOrder()
    }

    @Test
    fun `test that addAll ignores the top level key when it appears in incoming destinations`() {
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)

        underTest.addAll(listOf(TopLevelKey1, Destination2))

        assertThat(underTest.topLevelBackStacks[TopLevelKey1])
            .containsExactly(TopLevelKey1, Destination1, Destination2)
            .inOrder()
    }

    @Test
    fun `test that switching between top levels preserves each stack independently`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        underTest.switchTopLevel(TopLevelKey2)
        underTest.add(Destination3)
        underTest.switchTopLevel(StartKey)
        val startStack = arrayOf(StartKey, Destination1)
        assertThat(underTest.backStack).containsExactly(*startStack)
        underTest.switchTopLevel(TopLevelKey1)
        assertThat(underTest.backStack).containsExactly(*startStack, TopLevelKey1, Destination2)
        underTest.switchTopLevel(TopLevelKey2)
        assertThat(underTest.backStack).containsExactly(*startStack, TopLevelKey2, Destination3)
    }

    @Test
    fun `test that backStack updates correctly when topLevelKey is startKey`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1, Destination2)
    }

    @Test
    fun `test that backStack updates correctly when topLevelKey is not startKey`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            TopLevelKey1,
            Destination2
        )
    }

    @Test
    fun `test that multiple switchTopLevel calls maintain correct state`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        underTest.switchTopLevel(TopLevelKey2)
        underTest.add(Destination3)
        underTest.switchTopLevel(StartKey)
        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1)
    }

    @Test
    fun `test that removeLast on startKey stack with multiple items removes last item`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.add(Destination3)
        underTest.removeLast()
        assertThat(underTest.backStack).containsExactly(StartKey, Destination1, Destination2)
    }

    @Test
    fun `test that replaceStack on non-startKey top level updates backStack correctly`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        underTest.replaceStack(Destination3, Destination4)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            TopLevelKey1,
            Destination3,
            Destination4
        )
    }

    @Test
    fun `test that addAll on non-startKey top level updates backStack correctly`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.addAll(listOf(Destination2, Destination3))
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            Destination1,
            TopLevelKey1,
            Destination2,
            Destination3
        )
    }

    @Test
    fun `test that updateBackStack keeps current tab occurrence when start and current tab share a key`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)
        underTest.add(Destination2)

        assertThat(underTest.backStack).containsExactly(
            StartKey,
            TopLevelKey1,
            Destination1,
            Destination2,
        ).inOrder()
    }

    @Test
    fun `test that updateBackStack does not duplicate keys shared by start and current tab stacks`() {
        underTest.add(Destination1)
        underTest.add(Destination2)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)

        assertThat(underTest.backStack).containsNoDuplicates()
    }

    @Test
    fun `test that switchTopLevel reuses the stack of an equal parameterised key`() {
        underTest.switchTopLevel(ParameterisedTopLevelKey())
        underTest.add(Destination1)
        underTest.switchTopLevel(StartKey)

        underTest.switchTopLevel(ParameterisedTopLevelKey())

        assertThat(underTest.topLevelBackStacks).hasSize(2)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            ParameterisedTopLevelKey(),
            Destination1,
        ).inOrder()
    }

    @Test
    fun `test that switchTopLevel creates a separate stack for a parameterised key with different arguments`() {
        underTest.switchTopLevel(ParameterisedTopLevelKey())
        underTest.add(Destination1)

        underTest.switchTopLevel(ParameterisedTopLevelKey(tab = "other"))

        assertThat(underTest.topLevelBackStacks).hasSize(3)
        assertThat(underTest.backStack).containsExactly(
            StartKey,
            ParameterisedTopLevelKey(tab = "other"),
        ).inOrder()
    }

    @Test
    fun `test that removeLast returns to startKey from a parameterised top level with a single entry`() {
        underTest.switchTopLevel(ParameterisedTopLevelKey())

        underTest.removeLast()

        assertThat(underTest.topLevelKey).isEqualTo(StartKey)
        assertThat(underTest.backStack).containsExactly(StartKey)
    }

    @Test
    fun `test that removeAll removes matching keys from all tab stacks`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)
        underTest.switchTopLevel(TopLevelKey2)
        underTest.add(Destination1)

        underTest.removeAll { it == Destination1 }

        assertThat(underTest.topLevelBackStacks[StartKey]).containsExactly(StartKey)
        assertThat(underTest.topLevelBackStacks[TopLevelKey1]).containsExactly(TopLevelKey1, Destination2)
        assertThat(underTest.topLevelBackStacks[TopLevelKey2]).containsExactly(TopLevelKey2)
    }

    @Test
    fun `test that visible returns only the start stack when the start key is selected`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.switchTopLevel(StartKey)

        val actual = underTest.visible(stackOf = { stackOf(it) }, identity = { it })

        assertThat(actual).containsExactly(StartKey, Destination1).inOrder()
    }

    @Test
    fun `test that visible returns the start stack beneath the selected stack`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination2)

        val actual = underTest.visible(stackOf = { stackOf(it) }, identity = { it })

        assertThat(actual)
            .containsExactly(StartKey, Destination1, TopLevelKey1, Destination2)
            .inOrder()
    }

    @Test
    fun `test that visible does not return the stacks of top levels that are not selected`() {
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey2)

        val actual = underTest.visible(stackOf = { stackOf(it) }, identity = { it })

        assertThat(actual).containsExactly(StartKey, TopLevelKey2).inOrder()
    }

    @Test
    fun `test that visible returns an item of both stacks once at the position of the selected stack`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)

        val actual = underTest.visible(stackOf = { stackOf(it) }, identity = { it })

        assertThat(actual).containsExactly(StartKey, TopLevelKey1, Destination1).inOrder()
    }

    @Test
    fun `test that visible compares items by identity`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)

        val actual = underTest.visible(
            stackOf = { topLevelKey -> stackOf(topLevelKey).map { topLevelKey to it } },
            identity = { it.second },
        )

        assertThat(actual).containsExactly(
            StartKey to StartKey,
            TopLevelKey1 to TopLevelKey1,
            TopLevelKey1 to Destination1,
        ).inOrder()
    }

    @Test
    fun `test that backStack contains the same keys as visible`() {
        underTest.add(Destination1)
        underTest.switchTopLevel(TopLevelKey1)
        underTest.add(Destination1)
        underTest.add(Destination2)

        val actual = underTest.visible(stackOf = { stackOf(it) }, identity = { it })

        assertThat(underTest.backStack).containsExactlyElementsIn(actual).inOrder()
    }

    private fun stackOf(topLevelKey: MainNavItemNavKey): List<NavKey> =
        underTest.topLevelBackStacks[topLevelKey].orEmpty()
}
