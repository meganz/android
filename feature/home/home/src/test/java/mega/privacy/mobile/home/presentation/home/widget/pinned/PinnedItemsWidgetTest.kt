package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.PinnedItemsViewAllButtonPressedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetAddPinButtonPressedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetFileItemSelectedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetFolderItemSelectedEvent
import mega.privacy.mobile.home.presentation.home.widget.common.HOME_WIDGET_EMPTY_ACTION_TEST_TAG
import mega.privacy.mobile.home.presentation.home.widget.common.HOME_WIDGET_HEADER_CHEVRON_TEST_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class PinnedItemsWidgetTest {

    private val composeRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val folderItem = PinnedItemUiItem(
        nodeId = NodeId(1L),
        node = previewTypedFolderNode(id = 1L, name = "Clients"),
        iconRes = IconPackR.drawable.ic_folder_medium_solid,
    )

    private val fileItem = PinnedItemUiItem(
        nodeId = NodeId(2L),
        node = mock<TypedFileNode> {
            on { id } doReturn NodeId(2L)
            on { name } doReturn "Invoice.pdf"
        },
        iconRes = IconPackR.drawable.ic_generic_medium_solid,
    )

    private val unavailableItem = PinnedItemUiItem(
        nodeId = NodeId(3L),
        node = null,
        iconRes = IconPackR.drawable.ic_generic_medium_solid,
    )

    @Test
    fun `test that opening a folder tracks PinnedItemsWidgetFolderItemSelectedEvent`() {
        var opened: PinnedItemUiItem? = null
        setContent(items = listOf(folderItem, fileItem), onItemClicked = { opened = it })

        composeRule.onNodeWithText("Clients").performClick()

        assertThat(opened).isEqualTo(folderItem)
        assertThat(analyticsRule.events).containsExactly(PinnedItemsWidgetFolderItemSelectedEvent)
    }

    @Test
    fun `test that opening a file tracks PinnedItemsWidgetFileItemSelectedEvent`() {
        var opened: PinnedItemUiItem? = null
        setContent(items = listOf(folderItem, fileItem), onItemClicked = { opened = it })

        composeRule.onNodeWithText("Invoice.pdf").performClick()

        assertThat(opened).isEqualTo(fileItem)
        assertThat(analyticsRule.events).containsExactly(PinnedItemsWidgetFileItemSelectedEvent)
    }

    @Test
    fun `test that tapping an unavailable item tracks nothing`() {
        var unavailable: PinnedItemUiItem? = null
        setContent(items = listOf(unavailableItem), onUnavailableItemClicked = { unavailable = it })

        composeRule
            .onNodeWithText(context.getString(sharedR.string.home_pinned_unavailable_item_title))
            .performClick()

        assertThat(unavailable).isEqualTo(unavailableItem)
        assertThat(analyticsRule.events).isEmpty()
    }

    @Test
    fun `test that the header tracks PinnedItemsViewAllButtonPressedEvent`() {
        var viewAllClicked = false
        setContent(items = listOf(folderItem), onViewAllClicked = { viewAllClicked = true })

        composeRule.onNodeWithTag(HOME_WIDGET_HEADER_CHEVRON_TEST_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(viewAllClicked).isTrue()
        assertThat(analyticsRule.events).containsExactly(PinnedItemsViewAllButtonPressedEvent)
    }

    @Test
    fun `test that Add pin in the empty state tracks PinnedItemsWidgetAddPinButtonPressedEvent`() {
        var chooseClicked = false
        setContent(items = emptyList(), onChooseItemsClicked = { chooseClicked = true })

        composeRule.onNodeWithTag(HOME_WIDGET_EMPTY_ACTION_TEST_TAG).performClick()

        assertThat(chooseClicked).isTrue()
        assertThat(analyticsRule.events)
            .containsExactly(PinnedItemsWidgetAddPinButtonPressedEvent)
    }

    private fun setContent(
        items: List<PinnedItemUiItem>,
        onChooseItemsClicked: () -> Unit = {},
        onViewAllClicked: () -> Unit = {},
        onItemClicked: (PinnedItemUiItem) -> Unit = {},
        onUnavailableItemClicked: (PinnedItemUiItem) -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                PinnedItemsView(
                    uiState = PinnedItemsUiState(items = items, isLoading = false),
                    onChooseItemsClicked = onChooseItemsClicked,
                    onViewAllClicked = onViewAllClicked,
                    onItemClicked = onItemClicked,
                    onUnavailableItemClicked = onUnavailableItemClicked,
                )
            }
        }
    }
}
