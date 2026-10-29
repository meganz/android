package mega.privacy.android.navigation.contract

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class MainNavItemOrderingTest {

    private val homeItem = navItem(id = "home", preferredSlot = PreferredSlot.First)
    private val driveItem = navItem(id = "drive", preferredSlot = PreferredSlot.Ordered(1))
    private val mediaItem = navItem(id = "media", preferredSlot = PreferredSlot.Ordered(2))
    private val menuItem = navItem(id = "menu", preferredSlot = PreferredSlot.Last)
    private val offlineItem = navItem(id = "offline", preferredSlot = PreferredSlot.None)

    private val allItems = listOf(mediaItem, menuItem, homeItem, driveItem)

    @Test
    fun `test that orderedByUserPreference returns items in user order when all ids are present`() {
        val actual = allItems.orderedByUserPreference(listOf("media", "drive"))

        assertThat(actual).containsExactly(homeItem, mediaItem, driveItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference falls back to preferred slot order when preference is empty`() {
        val actual = allItems.orderedByUserPreference(emptyList())

        assertThat(actual).containsExactly(homeItem, driveItem, mediaItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference appends unmatched items in preferred slot order when preference is partial`() {
        val actual = allItems.orderedByUserPreference(listOf("media", "unknown"))

        assertThat(actual).containsExactly(homeItem, mediaItem, driveItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference pins the last slot item to the end when its id is in the preference`() {
        val actual = allItems.orderedByUserPreference(listOf("menu", "drive", "media"))

        assertThat(actual).containsExactly(homeItem, driveItem, mediaItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference pins the first slot item to the start when its id is in the preference`() {
        val actual = allItems.orderedByUserPreference(listOf("drive", "media", "home"))

        assertThat(actual).containsExactly(homeItem, driveItem, mediaItem, menuItem).inOrder()
    }

    @Test
    fun `test that sortedByPreferredSlot puts the first slot item before the ordered items`() {
        val actual = listOf(menuItem, driveItem, mediaItem, homeItem).sortedByPreferredSlot()

        assertThat(actual).containsExactly(homeItem, driveItem, mediaItem, menuItem).inOrder()
    }

    @Test
    fun `test that sortedByPreferredSlot excludes items with no default slot`() {
        val actual = (allItems + offlineItem).sortedByPreferredSlot()

        assertThat(actual).containsExactly(homeItem, driveItem, mediaItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference excludes items with no default slot when their id is not in the preference`() {
        val actual = (allItems + offlineItem).orderedByUserPreference(listOf("media"))

        assertThat(actual).containsExactly(homeItem, mediaItem, driveItem, menuItem).inOrder()
    }

    @Test
    fun `test that orderedByUserPreference includes items with no default slot when their id is in the preference`() {
        val actual = (allItems + offlineItem)
            .orderedByUserPreference(listOf("offline"))

        assertThat(actual)
            .containsExactly(homeItem, offlineItem, driveItem, mediaItem, menuItem)
            .inOrder()
    }

    private fun navItem(id: String, preferredSlot: PreferredSlot) = mock<MainNavItem> {
        on { this.id } doReturn id
        on { this.preferredSlot } doReturn preferredSlot
    }
}
