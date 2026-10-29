package mega.privacy.android.navigation.contract

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MainNavigationBarReconcilerTest {

    private val underTest = MainNavigationBarReconciler()

    private val homeItem = navItem(id = "home", preferredSlot = PreferredSlot.First)
    private val driveItem = navItem(id = "drive", preferredSlot = PreferredSlot.Ordered(1))
    private val mediaItem = navItem(id = "media", preferredSlot = PreferredSlot.Ordered(2))
    private val menuItem = navItem(id = "menu", preferredSlot = PreferredSlot.Last)
    private val offlineItem = navItem(id = "offline", preferredSlot = PreferredSlot.None)
    private val chatItem = navItem(id = "chat", preferredSlot = PreferredSlot.None)
    private val favouritesItem = navItem(id = "favourites", preferredSlot = PreferredSlot.None)

    private val enabledItems =
        setOf(mediaItem, menuItem, offlineItem, homeItem, driveItem, chatItem, favouritesItem)

    @Test
    fun `test that invoke returns the default bar when the flag is disabled`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("media", "offline"),
            isCustomisationEnabled = false,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, driveItem, mediaItem, menuItem)
            .inOrder()
        assertThat(actual.startDestination).isNull()
        assertThat(actual.isCustomised).isFalse()
    }

    @Test
    fun `test that invoke excludes items with no default slot from the default bar when the flag is disabled`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = null,
            isCustomisationEnabled = false,
        )

        assertThat(actual.items).doesNotContain(offlineItem)
    }

    @Test
    fun `test that invoke returns the default bar with the first item as start destination when the preference is null`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = null,
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, driveItem, mediaItem, menuItem)
            .inOrder()
        assertThat(actual.startDestination).isEqualTo(homeItem.destination)
        assertThat(actual.isCustomised).isFalse()
    }

    @Test
    fun `test that invoke returns the pinned items around the preferred items when the flag is enabled`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("media", "offline"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, mediaItem, offlineItem, menuItem)
            .inOrder()
        assertThat(actual.isCustomised).isTrue()
    }

    @Test
    fun `test that invoke returns the first pinned item as start destination when the flag is enabled`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("media", "drive"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.startDestination).isEqualTo(homeItem.destination)
    }

    @Test
    fun `test that invoke adds the first pinned item before the saved items when the saved items do not contain it`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("chat", "drive", "favourites"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, chatItem, driveItem, favouritesItem, menuItem)
            .inOrder()
    }

    @Test
    fun `test that invoke drops the saved items after the limit when the saved items do not contain the first pinned item`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("chat", "drive", "favourites", "media"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, chatItem, driveItem, favouritesItem, menuItem)
            .inOrder()
    }

    @Test
    fun `test that invoke moves the first pinned item to the start when its id is in the preference`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("drive", "home", "media"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, driveItem, mediaItem, menuItem)
            .inOrder()
        assertThat(actual.startDestination).isEqualTo(homeItem.destination)
    }

    @Test
    fun `test that invoke pins the last item to the end when its id is in the preference`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("menu", "media", "drive"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, mediaItem, driveItem, menuItem)
            .inOrder()
    }

    @Test
    fun `test that invoke skips preferred ids without a matching enabled item when the flag is enabled`() {
        val actual = underTest(
            enabledItems = setOf(homeItem, driveItem, menuItem),
            savedItemIds = listOf("media", "drive"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items).containsExactly(homeItem, driveItem, menuItem).inOrder()
    }

    @Test
    fun `test that invoke counts the limit after it skips ids without a matching enabled item`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("unknown", "chat", "drive", "favourites", "media"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, chatItem, driveItem, favouritesItem, menuItem)
            .inOrder()
    }

    @Test
    fun `test that invoke returns only the pinned items when the preference contains only pinned ids`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = emptyList(),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items).containsExactly(homeItem, menuItem).inOrder()
        assertThat(actual.isCustomised).isTrue()
    }

    @Test
    fun `test that invoke returns the default bar when no preferred id matches an enabled item`() {
        val actual = underTest(
            enabledItems = enabledItems,
            savedItemIds = listOf("unknown", "alsoUnknown"),
            isCustomisationEnabled = true,
        )

        assertThat(actual.items)
            .containsExactly(homeItem, driveItem, mediaItem, menuItem)
            .inOrder()
        assertThat(actual.startDestination).isEqualTo(homeItem.destination)
        assertThat(actual.isCustomised).isFalse()
    }

    private fun navItem(id: String, preferredSlot: PreferredSlot) = mock<MainNavItem> {
        on { this.id } doReturn id
        on { this.preferredSlot } doReturn preferredSlot
        on { this.destination } doReturn TestNavKey(id)
    }

    @Serializable
    private data class TestNavKey(val id: String) : MainNavItemNavKey
}
