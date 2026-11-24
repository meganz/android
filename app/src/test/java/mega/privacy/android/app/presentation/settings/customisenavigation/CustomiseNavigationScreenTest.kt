package mega.privacy.android.app.presentation.settings.customisenavigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.app.presentation.settings.customisenavigation.model.CustomiseNavigationUiState
import mega.privacy.android.app.presentation.settings.customisenavigation.model.NavigationItemUiModel
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.core.event.identifier.EventIdentifier
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemAddedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemRemovedEvent
import mega.privacy.mobile.analytics.event.CustomiseNavigationItemsReorderedEvent
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w480dp-h1200dp")
class CustomiseNavigationScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val homeItem = NavigationItemUiModel(
        id = "home",
        label = sharedR.string.general_section_home,
        title = sharedR.string.general_section_home,
        icon = IconPack.Medium.Thin.Outline.Home,
    )
    private val driveItem = NavigationItemUiModel(
        id = "drive",
        label = sharedR.string.general_drive,
        title = sharedR.string.general_drive,
        icon = IconPack.Medium.Thin.Outline.Folder,
    )
    private val mediaItem = NavigationItemUiModel(
        id = "media",
        label = sharedR.string.media_feature_title,
        title = sharedR.string.media_feature_title,
        icon = IconPack.Medium.Thin.Outline.Image01,
    )
    private val chatItem = NavigationItemUiModel(
        id = "chat",
        label = sharedR.string.general_chat,
        title = sharedR.string.general_chat,
        icon = IconPack.Medium.Thin.Outline.MessageChatCircle,
    )
    private val sharesItem = NavigationItemUiModel(
        id = "shares",
        label = sharedR.string.navigation_label_shared,
        title = sharedR.string.video_section_videos_location_option_shared_items,
        icon = IconPack.Medium.Thin.Outline.FolderUsers,
    )
    private val favouritesItem = NavigationItemUiModel(
        id = "favourites",
        label = sharedR.string.system_album_favourites_title,
        title = sharedR.string.system_album_favourites_title,
        icon = IconPack.Medium.Thin.Outline.Heart,
    )
    private val menuItem = NavigationItemUiModel(
        id = "menu",
        label = sharedR.string.general_menu,
        title = sharedR.string.general_menu,
        icon = IconPack.Medium.Thin.Outline.Menu01,
    )

    private lateinit var analyticsTracker: AnalyticsTracker

    @Before
    fun setUp() {
        analyticsTracker = mock<AnalyticsTracker>()
        Analytics.initialise(analyticsTracker)
    }

    @Test
    fun `test that available item moves into your navigation before the menu row when its toggle is switched on`() {
        setScreenContent()

        toggleFor(chatItem.id).performScrollTo().performClick()

        rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, chatItem.id).assertExists()
        rowIn(CustomiseNavigationScreenTestTags.AVAILABLE_TO_ADD_CARD, chatItem.id)
            .assertDoesNotExist()
        assertYourNavigationOrder(
            homeItem.id,
            driveItem.id,
            mediaItem.id,
            chatItem.id,
            menuItem.id,
        )
    }

    @Test
    fun `test that item moves back to available to add when its toggle is switched off`() {
        setScreenContent()

        toggleFor(chatItem.id).performScrollTo().performClick()
        toggleFor(chatItem.id).performScrollTo().performClick()

        rowIn(CustomiseNavigationScreenTestTags.AVAILABLE_TO_ADD_CARD, chatItem.id).assertExists()
        rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, chatItem.id)
            .assertDoesNotExist()
        assertYourNavigationOrder(homeItem.id, driveItem.id, mediaItem.id, menuItem.id)
    }

    @Test
    fun `test that items counter shows the selected count including the pinned items`() {
        setScreenContent()

        composeTestRule.onNodeWithTag(
            CustomiseNavigationScreenTestTags.ITEMS_COUNTER,
            useUnmergedTree = true,
        ).assertTextEquals("4 out of 5")
    }

    @Test
    fun `test that items counter shows 5 out of 5 when three items are selected between the pinned items`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        composeTestRule.onNodeWithTag(
            CustomiseNavigationScreenTestTags.ITEMS_COUNTER,
            useUnmergedTree = true,
        ).assertTextEquals("5 out of 5")
    }

    @Test
    fun `test that items counter exceeds the maximum when a fourth item is added between the pinned items`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        toggleFor(sharesItem.id).performScrollTo().performClick()

        composeTestRule.onNodeWithTag(
            CustomiseNavigationScreenTestTags.ITEMS_COUNTER,
            useUnmergedTree = true,
        ).assertTextEquals("6 out of 5")
    }

    @Test
    fun `test that too many items warning replaces the preview bar when a fourth item is added between the pinned items`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        toggleFor(sharesItem.id).performScrollTo().performClick()

        tooManyItemsWarning().assertIsDisplayed()
        composeTestRule.onNodeWithText(tooManyItemsBody(excessItemCount = 1)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.PREVIEW_BAR)
            .assertDoesNotExist()
    }

    @Test
    fun `test that too many items warning shows the number of items to turn off when two items are over the maximum`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem, sharesItem),
            available = listOf(favouritesItem),
        )

        toggleFor(favouritesItem.id).performScrollTo().performClick()

        composeTestRule.onNodeWithText(tooManyItemsBody(excessItemCount = 2)).assertIsDisplayed()
    }

    @Test
    fun `test that too many items warning selects the plural form by the maximum when one item is over the maximum`() {
        val resources = composeTestRule.activity.resources
        val bodyForMaximum = resources.getQuantityString(
            sharedR.plurals.settings_customise_navigation_too_many_items_body,
            5,
            5,
            1,
        )
        val bodyForExcessItemCount = resources.getQuantityString(
            sharedR.plurals.settings_customise_navigation_too_many_items_body,
            1,
            5,
            1,
        )
        assertThat(bodyForMaximum).isNotEqualTo(bodyForExcessItemCount)
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        toggleFor(sharesItem.id).performScrollTo().performClick()

        composeTestRule.onNodeWithText(bodyForMaximum).assertIsDisplayed()
        composeTestRule.onNodeWithText(bodyForExcessItemCount).assertDoesNotExist()
    }

    @Test
    fun `test that too many items warning is not shown when the pending selection is within the maximum`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        tooManyItemsWarning().assertDoesNotExist()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.PREVIEW_BAR)
            .assertIsDisplayed()
    }

    @Test
    fun `test that preview bar is shown again when an item is turned off to return within the maximum`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        toggleFor(sharesItem.id).performScrollTo().performClick()
        toggleFor(chatItem.id).performScrollTo().performClick()

        tooManyItemsWarning().assertDoesNotExist()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.PREVIEW_BAR)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsEnabled()
    }

    @Test
    fun `test that save button is disabled when the pending selection is over the maximum`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )

        toggleFor(sharesItem.id).performScrollTo().performClick()

        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsNotEnabled()
    }

    @Test
    fun `test that your navigation card does not move when the too many items warning replaces the preview bar`() {
        setScreenContent(
            selected = listOf(driveItem, mediaItem, chatItem),
            available = listOf(sharesItem),
        )
        val cardTopBefore = yourNavigationCardTop()

        toggleFor(sharesItem.id).performClick()

        tooManyItemsWarning().assertIsDisplayed()
        assertThat(yourNavigationCardTop()).isEqualTo(cardTopBefore)
    }

    @Test
    fun `test that onSave is invoked when saving with only the pinned items`() {
        val savedIds = mutableListOf<List<String>>()
        setScreenContent(onSave = { savedIds += it })

        toggleFor(driveItem.id).performScrollTo().performClick()
        toggleFor(mediaItem.id).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .performClick()

        assertThat(savedIds).containsExactly(emptyList<String>())
        composeTestRule.onNodeWithTag(
            CustomiseNavigationScreenTestTags.ITEMS_COUNTER,
            useUnmergedTree = true,
        ).assertTextEquals("2 out of 5")
    }

    @Test
    fun `test that dragging a row down one position reorders the pending arrangement`() {
        setScreenContent()

        rowFor(driveItem.id).performScrollTo().performDragDownByRows(1f)

        assertYourNavigationOrder(homeItem.id, mediaItem.id, driveItem.id, menuItem.id)
    }

    @Test
    fun `test that the first row is not reorderable and its toggle is disabled`() {
        setScreenContent()

        composeTestRule.onNode(
            isToggleable() and hasAnyAncestor(
                hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(homeItem.id))
            ),
            useUnmergedTree = true,
        ).assertDoesNotExist()

        rowFor(homeItem.id).performScrollTo().performDragDownByRows(2f)

        assertYourNavigationOrder(homeItem.id, driveItem.id, mediaItem.id, menuItem.id)
    }

    @Test
    fun `test that menu row is not reorderable and its toggle is disabled`() {
        setScreenContent()

        composeTestRule.onNode(
            isToggleable() and hasAnyAncestor(
                hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(menuItem.id))
            ),
            useUnmergedTree = true,
        ).assertDoesNotExist()

        rowFor(menuItem.id).performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, -height * 2f))
            up()
        }

        assertYourNavigationOrder(homeItem.id, driveItem.id, mediaItem.id, menuItem.id)
    }

    @Test
    fun `test that start screen subtitle is shown on the first row only`() {
        setScreenContent()

        val startScreen =
            composeTestRule.activity.getString(sharedR.string.settings_customise_navigation_start_screen)
        rowFor(homeItem.id).assert(hasAnyDescendant(hasText(startScreen)))
        composeTestRule.onNode(
            hasText(startScreen) and hasAnyAncestor(
                hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(driveItem.id))
            ),
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun `test that start screen subtitle stays on the first row when the other rows are reordered`() {
        setScreenContent()

        rowFor(driveItem.id).performScrollTo().performDragDownByRows(1f)

        val startScreen =
            composeTestRule.activity.getString(sharedR.string.settings_customise_navigation_start_screen)
        rowFor(homeItem.id).assert(hasAnyDescendant(hasText(startScreen)))
        composeTestRule.onNode(
            hasText(startScreen) and hasAnyAncestor(
                hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(mediaItem.id))
            ),
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun `test that preview bar shows the pending items between the first item and the menu item`() {
        setScreenContent()

        assertPreviewBarOrder(homeItem.id, driveItem.id, mediaItem.id, menuItem.id)
        previewBarItemFor(chatItem.id).assertDoesNotExist()
    }

    @Test
    fun `test that rows show the title and the preview bar shows the label`() {
        setScreenContent(
            selected = listOf(driveItem, sharesItem),
            available = listOf(chatItem, mediaItem),
        )
        val title = composeTestRule.activity.getString(sharesItem.title)
        val label = composeTestRule.activity.getString(sharesItem.label)

        rowFor(sharesItem.id).assert(hasAnyDescendant(hasText(title)))
        previewBarItemFor(sharesItem.id).assert(hasAnyDescendant(hasText(label)))
    }

    @Test
    fun `test that preview bar reflects the pending selection when an item is added`() {
        setScreenContent()

        toggleFor(chatItem.id).performScrollTo().performClick()

        assertPreviewBarOrder(
            homeItem.id,
            driveItem.id,
            mediaItem.id,
            chatItem.id,
            menuItem.id,
        )
    }

    @Test
    fun `test that preview bar reflects the pending order when a row is reordered`() {
        setScreenContent()

        rowFor(driveItem.id).performScrollTo().performDragDownByRows(1f)

        assertPreviewBarOrder(homeItem.id, mediaItem.id, driveItem.id, menuItem.id)
    }

    @Test
    fun `test that save button is disabled when there are no pending changes`() {
        setScreenContent()

        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsNotEnabled()
    }

    @Test
    fun `test that save button is enabled when the pending arrangement changes`() {
        setScreenContent()

        toggleFor(chatItem.id).performScrollTo().performClick()

        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsEnabled()
    }

    @Test
    fun `test that onSave is invoked with the pending ordered ids excluding the pinned items when save is clicked`() {
        val savedIds = mutableListOf<List<String>>()
        setScreenContent(onSave = { savedIds += it })

        toggleFor(chatItem.id).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .performClick()

        assertThat(savedIds).containsExactly(
            listOf(driveItem.id, mediaItem.id, chatItem.id)
        )
    }

    @Test
    fun `test that reset restores the default arrangement without invoking onSave`() {
        val savedIds = mutableListOf<List<String>>()
        setScreenContent(onSave = { savedIds += it })

        toggleFor(chatItem.id).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.RESET_BUTTON)
            .performClick()

        rowIn(CustomiseNavigationScreenTestTags.AVAILABLE_TO_ADD_CARD, chatItem.id).assertExists()
        assertYourNavigationOrder(homeItem.id, driveItem.id, mediaItem.id, menuItem.id)
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsNotEnabled()
        assertThat(savedIds).isEmpty()
    }

    @Test
    fun `test that pending arrangement survives state restoration`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            AndroidThemeForPreviews {
                CustomiseNavigationScreen(
                    state = dataState(),
                    onBackPressed = {},
                    onSave = {},
                )
            }
        }
        toggleFor(chatItem.id).performScrollTo().performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, chatItem.id).assertExists()
        assertYourNavigationOrder(
            homeItem.id,
            driveItem.id,
            mediaItem.id,
            chatItem.id,
            menuItem.id,
        )
        composeTestRule.onNodeWithTag(CustomiseNavigationScreenTestTags.SAVE_BUTTON)
            .assertIsEnabled()
    }

    @Test
    fun `test that empty pending arrangement survives state restoration when all items are switched off`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            AndroidThemeForPreviews {
                CustomiseNavigationScreen(
                    state = dataState(),
                    onBackPressed = {},
                    onSave = {},
                )
            }
        }
        listOf(driveItem, mediaItem).forEach {
            toggleFor(it.id).performScrollTo().performClick()
        }

        restorationTester.emulateSavedInstanceStateRestore()

        listOf(driveItem, mediaItem).forEach {
            rowIn(CustomiseNavigationScreenTestTags.AVAILABLE_TO_ADD_CARD, it.id).assertExists()
            rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, it.id)
                .assertDoesNotExist()
        }
        rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, homeItem.id).assertExists()
    }

    @Test
    fun `test that an item added event with the mapped section is tracked when a toggle is switched on`() {
        setScreenContent()

        toggleFor(chatItem.id).performScrollTo().performClick()

        val event = trackedEvents().filterIsInstance<CustomiseNavigationItemAddedEvent>().single()
        assertThat(event.info["section"]).isEqualTo("chat")
    }

    @Test
    fun `test that an item removed event with the mapped section is tracked when a toggle is switched off`() {
        setScreenContent()

        toggleFor(mediaItem.id).performScrollTo().performClick()

        val event = trackedEvents().filterIsInstance<CustomiseNavigationItemRemovedEvent>().single()
        assertThat(event.info["section"]).isEqualTo("media")
    }

    @Test
    fun `test that a toggled item is tracked with its id even when the id is not a known section`() {
        val unknownItem = NavigationItemUiModel(
            id = "unknown",
            label = sharedR.string.general_menu,
            title = sharedR.string.general_menu,
            icon = IconPack.Medium.Thin.Outline.Menu01,
        )
        setScreenContent(available = listOf(chatItem, unknownItem))

        toggleFor(unknownItem.id).performScrollTo().performClick()

        val event = trackedEvents().filterIsInstance<CustomiseNavigationItemAddedEvent>().single()
        assertThat(event.info["section"]).isEqualTo("unknown")
    }

    @Test
    fun `test that a reordered event is tracked once when a drag changes the order`() {
        setScreenContent()

        rowFor(driveItem.id).performScrollTo().performDragDownByRows(1f)

        verify(analyticsTracker, times(1)).trackEvent(CustomiseNavigationItemsReorderedEvent)
    }

    @Test
    fun `test that no reordered event is tracked when a drag does not change the order`() {
        setScreenContent()

        rowFor(driveItem.id).performScrollTo().performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }

        verify(analyticsTracker, never()).trackEvent(CustomiseNavigationItemsReorderedEvent)
    }

    private fun trackedEvents(): List<EventIdentifier> = argumentCaptor<EventIdentifier>().run {
        verify(analyticsTracker, atLeastOnce()).trackEvent(capture())
        allValues
    }

    private fun dataState(
        selected: List<NavigationItemUiModel> = listOf(driveItem, mediaItem),
        available: List<NavigationItemUiModel> = listOf(chatItem, sharesItem),
    ) = CustomiseNavigationUiState.Data(
        baseArrangement = selected,
        availableItems = available,
        firstItem = homeItem,
        menuItem = menuItem,
        defaultArrangementIds = selected.map { it.id },
        savedEvent = consumed,
    )

    private fun setScreenContent(
        selected: List<NavigationItemUiModel> = listOf(driveItem, mediaItem),
        available: List<NavigationItemUiModel> = listOf(chatItem, sharesItem),
        onSave: (List<String>) -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CustomiseNavigationScreen(
                    state = dataState(selected = selected, available = available),
                    onBackPressed = {},
                    onSave = onSave,
                )
            }
        }
    }

    private fun rowFor(id: String) = composeTestRule.onNodeWithTag(
        CustomiseNavigationScreenTestTags.navigationItemRow(id),
        useUnmergedTree = true,
    )

    private fun rowIn(cardTag: String, id: String) = composeTestRule.onNode(
        hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(id)) and
                hasAnyAncestor(hasTestTag(cardTag)),
        useUnmergedTree = true,
    )

    private fun toggleFor(id: String) = composeTestRule.onNode(
        isToggleable() and hasAnyAncestor(
            hasTestTag(CustomiseNavigationScreenTestTags.navigationItemRow(id))
        ),
        useUnmergedTree = true,
    )

    private fun previewBarItemFor(id: String) = composeTestRule.onNodeWithTag(
        CustomiseNavigationScreenTestTags.previewBarItem(id),
        useUnmergedTree = true,
    )

    private fun tooManyItemsWarning() = composeTestRule.onNodeWithTag(
        CustomiseNavigationScreenTestTags.TOO_MANY_ITEMS_WARNING,
    )

    private fun tooManyItemsBody(excessItemCount: Int) =
        composeTestRule.activity.resources.getQuantityString(
            sharedR.plurals.settings_customise_navigation_too_many_items_body,
            5,
            5,
            excessItemCount,
        )

    private fun yourNavigationCardTop() = composeTestRule.onNodeWithTag(
        CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD,
    ).getUnclippedBoundsInRoot().top

    private fun SemanticsNodeInteraction.performDragDownByRows(rows: Float) =
        performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, height * rows))
            up()
        }

    private fun assertYourNavigationOrder(vararg ids: String) {
        val rowTops = ids.map { id ->
            rowIn(CustomiseNavigationScreenTestTags.YOUR_NAVIGATION_CARD, id)
                .getUnclippedBoundsInRoot().top
        }
        assertThat(rowTops).isInOrder()
    }

    private fun assertPreviewBarOrder(vararg ids: String) {
        val itemLefts = ids.map { id -> previewBarItemFor(id).getUnclippedBoundsInRoot().left }
        assertThat(itemLefts).isInOrder()
    }
}
