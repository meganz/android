package mega.privacy.android.app.appstate.content.navigation

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.destination.AboutSettingsNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegacyActivityNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var navigation: LegacyActivityNavigation
    private var onEmptyBackStackCalls = 0

    @Test
    fun `test that rememberLegacyActivityNavigation starts the back stack with all initial keys in order`() {
        setContent(listOf(SettingsHomeNavKey, SecuritySettingsNavKey))

        assertThat(navigation.backStack)
            .containsExactly(SettingsHomeNavKey, SecuritySettingsNavKey)
            .inOrder()
    }

    @Test
    fun `test that back pops the initial keys in order when the back stack has several initial keys`() {
        setContent(listOf(SettingsHomeNavKey, SecuritySettingsNavKey))

        composeTestRule.runOnIdle { navigation.handler.back() }

        composeTestRule.runOnIdle {
            assertThat(navigation.backStack).containsExactly(SettingsHomeNavKey)
            assertThat(onEmptyBackStackCalls).isEqualTo(0)
        }

        composeTestRule.runOnIdle { navigation.handler.back() }

        composeTestRule.runOnIdle {
            assertThat(navigation.backStack).containsExactly(SettingsHomeNavKey)
            assertThat(onEmptyBackStackCalls).isEqualTo(1)
        }
    }

    @Test
    fun `test that the restored back stack keeps its keys instead of the initial keys when state is restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            navigation = rememberLegacyActivityNavigation(
                initialKeys = listOf(SettingsHomeNavKey, SecuritySettingsNavKey),
                navigationResultManager = NavigationResultManager(),
            )
        }
        composeTestRule.runOnIdle {
            navigation.handler.back()
            navigation.handler.navigate(AboutSettingsNavKey)
        }

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.runOnIdle {
            assertThat(navigation.backStack)
                .containsExactly(SettingsHomeNavKey, AboutSettingsNavKey)
                .inOrder()
        }
    }

    private fun setContent(initialKeys: List<NavKey>) {
        composeTestRule.setContent {
            navigation = rememberLegacyActivityNavigation(
                initialKeys = initialKeys,
                navigationResultManager = NavigationResultManager(),
                onEmptyBackStack = { onEmptyBackStackCalls++ },
            )
        }
        composeTestRule.waitForIdle()
    }
}
