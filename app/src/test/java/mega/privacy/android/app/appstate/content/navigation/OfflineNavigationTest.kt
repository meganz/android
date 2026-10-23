package mega.privacy.android.app.appstate.content.navigation

import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.mobile.home.presentation.home.Home
import org.junit.jupiter.api.Test

class OfflineNavigationTest {

    private data object Shares : MainNavItemNavKey
    private data object Chat : MainNavItemNavKey
    private data object Favourites : MainNavItemNavKey
    private data object Offline : MainNavItemNavKey
    private data object Media : MainNavItemNavKey
    private data object Menu : MainNavItemNavKey
    private data object SharesFolder : NavKey
    private data object Settings : NavKey

    private val customisedBar = listOf(Shares, Chat, Favourites, Offline, Menu)
    private val defaultBar = listOf(Home, Media, Offline, Menu)
    private val offlineCapable = setOf(Home::class, Offline::class, Menu::class)

    @Test
    fun `test that offlineNavigation switches to the first offline capable item when Home is not in the bar`() {
        val result = offlineNavigation(
            topLevelKey = Shares,
            currentStack = listOf(Shares, SharesFolder),
            barDestinations = customisedBar,
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(OfflineNavigation.SwitchTopLevel(Offline))
    }

    @Test
    fun `test that offlineNavigation switches to the first offline capable item in bar order`() {
        val result = offlineNavigation(
            topLevelKey = Media,
            currentStack = listOf(Media),
            barDestinations = defaultBar,
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(OfflineNavigation.SwitchTopLevel(Home))
    }

    @Test
    fun `test that offlineNavigation stays when the current section is offline capable`() {
        val result = offlineNavigation(
            topLevelKey = Menu,
            currentStack = listOf(Menu, Settings),
            barDestinations = customisedBar,
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(OfflineNavigation.Stay)
    }

    @Test
    fun `test that offlineNavigation trims the stack below a pushed section that is not offline capable`() {
        val result = offlineNavigation(
            topLevelKey = Menu,
            currentStack = listOf(Menu, Settings, Shares, SharesFolder),
            barDestinations = defaultBar,
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(OfflineNavigation.TrimStack(listOf(Settings)))
    }

    @Test
    fun `test that offlineNavigation stays when a pushed section is offline capable`() {
        val result = offlineNavigation(
            topLevelKey = Menu,
            currentStack = listOf(Menu, Offline),
            barDestinations = customisedBar,
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(OfflineNavigation.Stay)
    }

    @Test
    fun `test that firstOfflineCapableDestination returns Home when no bar item is offline capable`() {
        val result = firstOfflineCapableDestination(
            barDestinations = listOf(Shares, Chat),
            offlineCapableDestinations = offlineCapable,
        )

        assertThat(result).isEqualTo(Home)
    }
}
