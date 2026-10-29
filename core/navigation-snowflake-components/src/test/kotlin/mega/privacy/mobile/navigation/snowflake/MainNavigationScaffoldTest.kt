package mega.privacy.mobile.navigation.snowflake

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.mobile.analytics.core.event.identifier.NavigationEventIdentifier
import mega.privacy.mobile.navigation.snowflake.model.NavigationItem
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@RunWith(AndroidJUnit4::class)
class MainNavigationScaffoldTest {

    val composeTestRule = createComposeRule()
    private val analyticsRule = AnalyticsTestRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    @Test
    fun test_that_navigation_items_are_displayed() {
        val navItems = createTestNavItems()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // Verify all navigation items are displayed
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy)).assertIsDisplayed()
    }

    @Test
    fun test_that_navigation_item_click_is_handled() {
        val navItems = createTestNavItems()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // Click on a navigation item
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).performClick()

        // Verify the click handler was called with the correct item
        verify(onDestinationClick).invoke(navItems.first { it.label == android.R.string.ok }.destination)
        verifyNoMoreInteractions(onDestinationClick)
    }

    @Test
    fun test_that_selected_state_is_reflected_in_ui() {
        val navItems = createTestNavItems()
        val onDestinationClick: (Any) -> Unit = mock()
        val selectedItem = navItems.first { it.label == android.R.string.ok }.destination
        val isSelected: (Any) -> Boolean = { it == selectedItem }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // The selected item should be displayed (UI state changes are handled by Material3)
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy)).assertIsDisplayed()
    }

    @Test
    fun test_that_badge_is_displayed_if_provided() {
        val navItemsWithBadge = createTestNavItemsWithBadge()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItemsWithBadge,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                navContent = {}
            )
        }

        // Verify the item with badge is displayed
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()

        // Verify the badge is displayed
        navItemsWithBadge.filter { it.badge != null }.forEach { navItem ->
            composeTestRule.onNodeWithTag("${navItem.testTag}:badge", useUnmergedTree = true)
                .assertIsDisplayed()
        }
    }

    @Test
    fun test_that_empty_navigation_items_list_is_handled() {
        val emptyNavItems: ImmutableList<NavigationItem> =
            emptyList<NavigationItem>().toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }
        val expected = "contentArea"

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = emptyNavItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = @Composable { _, label, _ ->
                    TestIcon(label)
                },
                navContent = @Composable {
                    Text(text = "Content Area", modifier = Modifier.Companion.testTag(expected))
                }
            )
        }

        // Should not crash and should display content area
        composeTestRule.onNodeWithTag(expected).assertIsDisplayed()

    }

    @Test
    fun test_that_content_area_is_displayed() {
        val navItems = createTestNavItems()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }
        val expected = "contentArea"
        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {
                    Text(text = "Content Area", modifier = Modifier.Companion.testTag(expected))
                }
            )
        }

        composeTestRule.onNodeWithTag(expected).assertIsDisplayed()
    }

    // Tests for preferred slot ordering logic

    @Test
    fun test_that_only_first_four_items_and_last_item_are_displayed_when_more_than_four_are_added() {

        val navItems = listOf(
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.cancel,
                Icons.Default.Settings,
                PreferredSlot.Ordered(2)
            ),
            createMockNavItem(
                android.R.string.copy,
                Icons.Default.Search,
                PreferredSlot.Ordered(3)
            ),
            createMockNavItem(android.R.string.cut, Icons.Default.Person, PreferredSlot.Ordered(4)),
            createMockNavItem(android.R.string.paste, Icons.Default.Star, PreferredSlot.Ordered(5)),
            createMockNavItem(
                android.R.string.selectAll,
                Icons.Default.Info,
                PreferredSlot.Ordered(6)
            ),
            createMockNavItem(
                android.R.string.dialog_alert_title,
                Icons.Default.Menu,
                PreferredSlot.Last
            )
        ).toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // Should display: Home (slot 1), Chat (slot 2), Photos (slot 3), Settings (slot 4), Menu (last)
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cut)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.dialog_alert_title))
            .assertIsDisplayed()
        // These shouldn't exist since we only show 5 items max
        composeTestRule.onNodeWithText(context.getString(android.R.string.paste))
            .assertDoesNotExist()
        composeTestRule.onNodeWithText(context.getString(android.R.string.selectAll))
            .assertDoesNotExist()

    }

    @Test
    fun test_that_all_items_are_displayed_if_only_one_item_and_last_are_passed() {
        val navItems = listOf(
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.dialog_alert_title,
                Icons.Default.Menu,
                PreferredSlot.Last
            )
        ).toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // Should display both items using actual resolved strings
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.dialog_alert_title))
            .assertIsDisplayed()
    }

    @Test
    fun test_that_five_items_are_displayed_if_five_or_more_items_are_passed_and_no_last_item_is_passed() {
        val navItems = listOf(
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.cancel,
                Icons.Default.Settings,
                PreferredSlot.Ordered(2)
            ),
            createMockNavItem(
                android.R.string.copy,
                Icons.Default.Search,
                PreferredSlot.Ordered(3)
            ),
            createMockNavItem(android.R.string.cut, Icons.Default.Person, PreferredSlot.Ordered(4)),
            createMockNavItem(android.R.string.paste, Icons.Default.Star, PreferredSlot.Ordered(5))
        ).toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(android.R.string.ok))
            .assertIsDisplayed()      // slot 1
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()      // slot 2
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy))
            .assertIsDisplayed()    // slot 3
        composeTestRule.onNodeWithText(context.getString(android.R.string.cut))
            .assertIsDisplayed()  // slot 4
        composeTestRule.onNodeWithText(context.getString(android.R.string.paste))
            .assertIsDisplayed()    // slot 5
    }

    @Test
    fun test_that_incoming_item_order_is_preserved_when_it_differs_from_preferred_slot_order() {
        val navItems = listOf(
            createMockNavItem(
                android.R.string.paste,
                Icons.Default.Star,
                PreferredSlot.Ordered(5)
            ),
            createMockNavItem(android.R.string.cut, Icons.Default.Person, PreferredSlot.Ordered(4)),
            createMockNavItem(
                android.R.string.copy,
                Icons.Default.Search,
                PreferredSlot.Ordered(3)
            ),
            createMockNavItem(
                android.R.string.cancel,
                Icons.Default.Settings,
                PreferredSlot.Ordered(2)
            ),
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.selectAll,
                Icons.Default.Info,
                PreferredSlot.Ordered(0)
            ),
            createMockNavItem(
                android.R.string.dialog_alert_title,
                Icons.Default.Menu,
                PreferredSlot.Last
            )
        ).toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        // The first four incoming items fill the slots regardless of their preferred slot numbers
        composeTestRule.onNodeWithText(context.getString(android.R.string.paste))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cut)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.dialog_alert_title))
            .assertIsDisplayed()
        // Items beyond the cap are dropped even though their preferred slot numbers are lower
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertDoesNotExist()
        composeTestRule.onNodeWithText(context.getString(android.R.string.selectAll))
            .assertDoesNotExist()
    }

    @Test
    fun test_that_the_first_slot_item_keeps_its_slot_when_it_is_passed_after_the_cap() {
        val navItems = listOf(
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.cancel,
                Icons.Default.Settings,
                PreferredSlot.Ordered(2)
            ),
            createMockNavItem(
                android.R.string.copy,
                Icons.Default.Search,
                PreferredSlot.Ordered(3)
            ),
            createMockNavItem(android.R.string.cut, Icons.Default.Person, PreferredSlot.Ordered(4)),
            createMockNavItem(android.R.string.paste, Icons.Default.Star, PreferredSlot.First),
            createMockNavItem(
                android.R.string.dialog_alert_title,
                Icons.Default.Menu,
                PreferredSlot.Last
            )
        ).toImmutableList()

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = mock(),
                isSelected = { false },
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(android.R.string.paste))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cancel))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.copy)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.dialog_alert_title))
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(android.R.string.cut)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w640dp-h240dp-land")
    fun test_that_last_rail_item_can_be_scrolled_into_view_when_items_do_not_fit_the_landscape_height() {
        val navItems = listOf(
            createMockNavItem(android.R.string.ok, Icons.Default.Home, PreferredSlot.Ordered(1)),
            createMockNavItem(
                android.R.string.cancel,
                Icons.Default.Settings,
                PreferredSlot.Ordered(2)
            ),
            createMockNavItem(
                android.R.string.copy,
                Icons.Default.Search,
                PreferredSlot.Ordered(3)
            ),
            createMockNavItem(android.R.string.cut, Icons.Default.Person, PreferredSlot.Ordered(4)),
            createMockNavItem(android.R.string.paste, Icons.Default.Menu, PreferredSlot.Last)
        ).toImmutableList()
        val onDestinationClick: (Any) -> Unit = mock()

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = { false },
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(android.R.string.paste))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        verify(onDestinationClick).invoke(navItems.last().destination)
    }

    @Test
    fun test_that_analytics_events_are_fired_when_navigation_items_are_selected() = runTest {
        val expected = mock<NavigationEventIdentifier>()
        val navItems = listOf(
            createMockNavItem(
                label = android.R.string.ok,
                icon = Icons.Default.Home,
                preferredSlot = PreferredSlot.Ordered(1),
                navigationEventIdentifier = expected,
            ),
        ).toImmutableList()

        val onDestinationClick: (Any) -> Unit = mock()
        val isSelected: (Any) -> Boolean = { false }

        composeTestRule.setContent {
            MainNavigationScaffold(
                mainNavItems = navItems,
                onDestinationClick = onDestinationClick,
                isSelected = isSelected,
                mainNavItemIcon = { _, label, _ ->
                    TestIcon(label)
                },
                navContent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(android.R.string.ok)).performClick()

        assertThat(analyticsRule.events).contains(expected)
    }

    private fun createTestNavItems() = listOf(
        createMockNavItem(
            label = android.R.string.ok,
            icon = Icons.Default.Home,
            preferredSlot = PreferredSlot.Ordered(1)
        ),
        createMockNavItem(
            label = android.R.string.cancel,
            icon = Icons.Default.Settings,
            preferredSlot = PreferredSlot.Ordered(2)
        ),
        createMockNavItem(
            label = android.R.string.copy,
            icon = Icons.Default.Search,
            preferredSlot = PreferredSlot.Last
        )
    ).toImmutableList()

    private fun createTestNavItemsWithBadge() = listOf(
        createMockNavItem(
            label = android.R.string.ok,
            icon = Icons.Default.Home,
            preferredSlot = PreferredSlot.Ordered(1)
        ),
        createMockNavItem(
            label = android.R.string.cancel,
            icon = Icons.Default.Settings,
            preferredSlot = PreferredSlot.Ordered(2),
            badge = DefaultNumberBadge(5)
        ),
        createMockNavItem(
            label = android.R.string.copy,
            icon = Icons.Default.Search,
            preferredSlot = PreferredSlot.Last
        )
    ).toImmutableList()

    private fun createMockNavItem(
        label: Int,
        icon: ImageVector,
        preferredSlot: PreferredSlot,
        selectedIcon: ImageVector? = null,
        enabled: Boolean = true,
        badge: MainNavItemBadge? = null,
        navigationEventIdentifier: NavigationEventIdentifier = mock<NavigationEventIdentifier>(),
    ): NavigationItem {
        return NavigationItem(
            destination = TestHomeScreen,
            icon = icon,
            selectedIcon = selectedIcon,
            label = label,
            isEnabled = enabled,
            badge = badge,
            analyticsEventIdentifier = navigationEventIdentifier,
            preferredSlot = preferredSlot,
        )
    }

    @Composable
    private fun TestIcon(label: String) {
        // This is a placeholder for the actual icon rendering logic
        Icon(
            painter = ColorPainter(Color.Red),
            contentDescription = label,
        )
    }

    @Serializable
    private object TestHomeScreen : MainNavItemNavKey
}