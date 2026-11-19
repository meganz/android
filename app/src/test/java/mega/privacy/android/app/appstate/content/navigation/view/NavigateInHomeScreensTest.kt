package mega.privacy.android.app.appstate.content.navigation.view

import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import org.junit.jupiter.api.Test

class NavigateInHomeScreensTest {

    private val selectedTabs = mutableListOf<MainNavItemNavKey>()
    private val navigated = mutableListOf<NavKey>()

    @Test
    fun `test that navigateInHomeScreens selects the tab when the destination is a bar item`() {
        val result = navigateInHomeScreens(listOf(BarDestination))

        assertThat(result).isTrue()
        assertThat(selectedTabs).containsExactly(BarDestination)
        assertThat(navigated).isEmpty()
    }

    @Test
    fun `test that navigateInHomeScreens adds the destination when it is an enabled item that is not in the bar`() {
        val result = navigateInHomeScreens(listOf(HiddenDestination))

        assertThat(result).isTrue()
        assertThat(navigated).containsExactly(HiddenDestination)
        assertThat(selectedTabs).isEmpty()
    }

    @Test
    fun `test that navigateInHomeScreens declines the destination when its item is not enabled`() {
        val result = navigateInHomeScreens(listOf(DisabledDestination))

        assertThat(result).isFalse()
        assertThat(navigated).isEmpty()
        assertThat(selectedTabs).isEmpty()
    }

    @Test
    fun `test that navigateInHomeScreens declines the destination when it does not equal the item destination`() {
        val result = navigateInHomeScreens(listOf(ParameterisedDestination(2)))

        assertThat(result).isFalse()
        assertThat(navigated).isEmpty()
    }

    @Test
    fun `test that navigateInHomeScreens declines the destination when it is not a main nav item`() {
        val result = navigateInHomeScreens(listOf(OtherDestination))

        assertThat(result).isFalse()
        assertThat(navigated).isEmpty()
    }

    @Test
    fun `test that navigateInHomeScreens declines more than one destination`() {
        val result = navigateInHomeScreens(listOf(HiddenDestination, BarDestination))

        assertThat(result).isFalse()
        assertThat(navigated).isEmpty()
        assertThat(selectedTabs).isEmpty()
    }

    private fun navigateInHomeScreens(destinations: List<NavKey>) = navigateInHomeScreens(
        destinations = destinations,
        barDestinations = listOf(BarDestination),
        enabledDestinations = listOf(BarDestination, HiddenDestination, ParameterisedDestination(1)),
        selectTab = { selectedTabs.add(it) },
        navigate = { navigated.add(it) },
    )

    @Serializable
    private data object BarDestination : MainNavItemNavKey

    @Serializable
    private data object HiddenDestination : MainNavItemNavKey

    @Serializable
    private data object DisabledDestination : MainNavItemNavKey

    @Serializable
    private data class ParameterisedDestination(val id: Int) : MainNavItemNavKey

    @Serializable
    private data object OtherDestination : NavKey
}
