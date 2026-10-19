package mega.privacy.android.app.appstate.content.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.retain.rememberRetainedValuesStoreNavEntryDecorator
import mega.privacy.android.navigation.contract.state.LocalTopLevelNavKeyClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.reflect.KClass

/**
 * Renders a real [NavDisplay] over a [TopLevelBackStack], with the decorators of the home screens,
 * and checks when the state of an entry is kept and when it is removed.
 */
@RunWith(AndroidJUnit4::class)
class TopLevelNavEntriesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var backStack: TopLevelBackStack<NavKey, MainNavItemNavKey>

    private val viewModels = mutableMapOf<String, MutableList<InstanceViewModel>>()
    private val retainedValues = mutableMapOf<String, MutableList<Any>>()
    private val topLevelNavKeyClasses = mutableMapOf<String, KClass<out NavKey>?>()

    @Test
    fun testThatSaveableStateOfANonStartRootIsKeptAfterASwitchAwayAndBack() {
        setContent()
        navigate { switchTopLevel(TabB) }
        increment(TAB_B)

        navigate { switchTopLevel(StartKey) }
        navigate { switchTopLevel(TabB) }

        assertCount(TAB_B, 1)
    }

    @Test
    fun testThatTheViewmodelOfANonStartRootIsKeptAfterASwitchAwayAndBack() {
        setContent()
        navigate { switchTopLevel(TabB) }
        val first = viewModels.getValue(TAB_B).last()

        navigate { switchTopLevel(StartKey) }
        navigate { switchTopLevel(TabB) }

        assertThat(first.isCleared).isFalse()
        assertThat(viewModels.getValue(TAB_B).last()).isSameInstanceAs(first)
    }

    @Test
    fun testThatARetainedValueOfANonStartRootIsKeptAfterASwitchAwayAndBack() {
        setContent()
        navigate { switchTopLevel(TabB) }
        val first = retainedValues.getValue(TAB_B).last()

        navigate { switchTopLevel(StartKey) }
        navigate { switchTopLevel(TabB) }

        assertThat(retainedValues.getValue(TAB_B).last()).isSameInstanceAs(first)
    }

    @Test
    fun testThatStateOfAPushedEntryInAnInactiveStackIsKeptAfterASwitchAwayAndBack() {
        setContent()
        navigate { switchAndAdd(TabB, Detail(1)) }
        increment(DETAIL_1)

        navigate { switchTopLevel(TabC) }
        navigate { switchTopLevel(TabB) }

        assertCount(DETAIL_1, 1)
    }

    @Test
    fun testThatStateOfTheStartRootIsKeptAfterASwitchAwayAndBack() {
        setContent()
        increment(START)

        navigate { switchTopLevel(TabB) }
        navigate { switchTopLevel(StartKey) }

        assertCount(START, 1)
    }

    @Test
    fun testThatStateIsRemovedWhenTheEntryIsPoppedWithRemoveLast() {
        setContent()
        navigate { switchAndAdd(TabB, Detail(1)) }
        increment(DETAIL_1)
        val first = viewModels.getValue(DETAIL_1).last()

        navigate { removeLast() }
        navigate { add(Detail(1)) }

        assertCount(DETAIL_1, 0)
        assertThat(first.isCleared).isTrue()
    }

    @Test
    fun testThatStateOfRemovedEntriesIsRemovedWhenReplaceStackResetsTheSelectedStack() {
        setContent()
        navigate { switchAndAdd(TabB, Detail(1)) }
        increment(DETAIL_1)
        val first = viewModels.getValue(DETAIL_1).last()

        navigate { replaceStack() }
        navigate { add(Detail(1)) }

        assertCount(DETAIL_1, 0)
        assertThat(first.isCleared).isTrue()
    }

    @Test
    fun testThatStateIsRemovedWhenRemoveAllRemovesAnEntryOfAnInactiveStack() {
        setContent()
        navigate { switchAndAdd(TabB, Detail(1)) }
        increment(DETAIL_1)
        val first = viewModels.getValue(DETAIL_1).last()
        navigate { switchTopLevel(TabC) }

        navigate { removeAll { it == Detail(1) } }
        navigate { switchAndAdd(TabB, Detail(1)) }

        assertCount(DETAIL_1, 0)
        assertThat(first.isCleared).isTrue()
    }

    @Test
    fun testThatLocalTopLevelNavKeyClassIsTheKeyOfTheStackThatHoldsTheEntry() {
        setContent()
        navigate { add(Detail(2)) }
        navigate { switchAndAdd(TabB, Detail(1)) }
        navigate { switchTopLevel(TabC) }
        navigate { switchTopLevel(TabB) }

        assertThat(topLevelNavKeyClasses[DETAIL_1]).isEqualTo(TabB::class)
        navigate { removeLast() }
        navigate { removeLast() }
        assertThat(topLevelNavKeyClasses[DETAIL_2]).isEqualTo(StartKey::class)
    }

    @Test
    fun testThatStateOfAnInactiveStackIsKeptAfterTheSavedStateIsRestored() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            backStack = rememberTopLevelBackStack(StartKey)
            HomeLikeNavDisplay()
        }
        navigate { switchAndAdd(TabB, Detail(1)) }
        increment(DETAIL_1)
        navigate { switchTopLevel(StartKey) }

        restorationTester.emulateSavedInstanceStateRestore()
        navigate { switchTopLevel(TabB) }

        assertCount(DETAIL_1, 1)
    }

    private fun setContent() {
        backStack = TopLevelBackStack(StartKey)
        composeRule.setContent { HomeLikeNavDisplay() }
        composeRule.waitForIdle()
    }

    @Composable
    private fun HomeLikeNavDisplay() {
        NavDisplay(
            entries = rememberTopLevelNavEntries(
                backStack = backStack,
                entryDecorators = {
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                        rememberRetainedValuesStoreNavEntryDecorator(),
                    )
                },
                entryProvider = entryProvider {
                    entry<StartKey> { EntryContent(START) }
                    entry<TabB> { EntryContent(TAB_B) }
                    entry<TabC> { EntryContent(TAB_C) }
                    entry<Detail> { EntryContent("detail-${it.id}") }
                },
            ),
            onBack = { backStack.removeLast() },
        )
    }

    @Composable
    private fun EntryContent(name: String) {
        var count by rememberSaveable { mutableIntStateOf(0) }
        val viewModel = viewModel { InstanceViewModel() }
        val retained = retain { Any() }
        val topLevelNavKeyClass = LocalTopLevelNavKeyClass.current
        viewModels.getOrPut(name) { mutableListOf() }.add(viewModel)
        retainedValues.getOrPut(name) { mutableListOf() }.add(retained)
        topLevelNavKeyClasses[name] = topLevelNavKeyClass
        Column {
            Text(text = count.toString(), modifier = Modifier.testTag("$name:count"))
            Button(onClick = { count++ }, modifier = Modifier.testTag("$name:increment")) {
                Text(text = "+")
            }
        }
    }

    private fun navigate(action: TopLevelBackStack<NavKey, MainNavItemNavKey>.() -> Unit) {
        composeRule.runOnIdle { backStack.action() }
        composeRule.waitForIdle()
    }

    private fun increment(name: String) {
        composeRule.onNodeWithTag("$name:increment").performClick()
        composeRule.waitForIdle()
    }

    private fun assertCount(name: String, expected: Int) {
        composeRule.onNodeWithTag("$name:count").assertTextEquals(expected.toString())
    }

    class InstanceViewModel : ViewModel() {
        var isCleared = false
            private set

        override fun onCleared() {
            isCleared = true
        }
    }

    @Serializable
    private data object StartKey : MainNavItemNavKey

    @Serializable
    private data object TabB : MainNavItemNavKey

    @Serializable
    private data object TabC : MainNavItemNavKey

    @Serializable
    private data class Detail(val id: Int) : NavKey

    private companion object {
        const val START = "start"
        const val TAB_B = "tabB"
        const val TAB_C = "tabC"
        const val DETAIL_1 = "detail-1"
        const val DETAIL_2 = "detail-2"
    }
}
