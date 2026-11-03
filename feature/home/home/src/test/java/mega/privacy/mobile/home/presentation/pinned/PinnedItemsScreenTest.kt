package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.PinnedItemsAddPinButtonPressedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinnedItemsScreenTest {

    private val composeRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val editState = PinnedItemsListUiState(
        items = listOf(item(1L, "First"), item(2L, "Second")),
        pinnedNodeIds = listOf(NodeId(1L), NodeId(2L)),
        isLoading = false,
        isEditMode = true,
    )

    @Test
    fun `test that the move up action reorders the rows and reports the new order`() {
        var reordered: List<NodeId>? = null
        setContent(editState, onReorder = { reordered = it })

        row(1).performCustomAction(context.getString(sharedR.string.home_pinned_move_up_action))

        assertThat(reordered).containsExactly(NodeId(2L), NodeId(1L)).inOrder()
        row(0).assert(hasText("Second"))
        row(1).assert(hasText("First"))
    }

    @Test
    fun `test that the rows fall back to the stored order when the reorder fails`() {
        var state by mutableStateOf(editState)
        composeRule.setContent {
            AndroidThemeForPreviews {
                PinnedItemsScreen(
                    uiState = state,
                    onItemClicked = {},
                    onAddPinClicked = {},
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = {},
                    onUnpin = {},
                    onBack = {},
                )
            }
        }
        row(1).performCustomAction(context.getString(sharedR.string.home_pinned_move_up_action))
        row(0).assert(hasText("Second"))

        state = state.copy(reorderFailedEvent = triggered)

        row(0).assert(hasText("First"))
        row(1).assert(hasText("Second"))
    }

    @Test
    fun `test that tapping an unavailable item opens the dialog and Unpin unpins it`() {
        var unpinned: NodeId? = null
        var opened: PinnedItemsListItem? = null
        setContent(
            PinnedItemsListUiState(
                items = listOf(unavailableItem(1L)),
                pinnedNodeIds = listOf(NodeId(1L)),
                isLoading = false,
            ),
            onItemClicked = { opened = it },
            onUnpin = { unpinned = it },
        )

        composeRule
            .onNodeWithText(context.getString(sharedR.string.home_pinned_unavailable_item_title))
            .performClick()
        composeRule.onNodeWithTag(UNAVAILABLE_PINNED_ITEM_DIALOG_TEST_TAG).assertExists()
        composeRule.onNodeWithText(context.getString(sharedR.string.home_pinned_unpin_button))
            .performClick()

        assertThat(unpinned).isEqualTo(NodeId(1L))
        assertThat(opened).isNull()
        composeRule.onNodeWithTag(UNAVAILABLE_PINNED_ITEM_DIALOG_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that tapping an available item opens it without a dialog`() {
        var opened: PinnedItemsListItem? = null
        setContent(
            PinnedItemsListUiState(
                items = listOf(item(1L, "Here")),
                pinnedNodeIds = listOf(NodeId(1L)),
                isLoading = false,
            ),
            onItemClicked = { opened = it },
        )

        composeRule.onNodeWithText("Here").performClick()

        assertThat(opened?.nodeId).isEqualTo(NodeId(1L))
        composeRule.onNodeWithTag(UNAVAILABLE_PINNED_ITEM_DIALOG_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the Add pin button tracks PinnedItemsAddPinButtonPressedEvent and calls back`() {
        var addPinClicked = false
        setContent(
            PinnedItemsListUiState(
                items = listOf(item(1L, "Here")),
                pinnedNodeIds = listOf(NodeId(1L)),
                isLoading = false,
            ),
            onAddPinClicked = { addPinClicked = true },
        )

        composeRule.onNodeWithTag(PINNED_ITEMS_ADD_PIN_TEST_TAG).performClick()

        assertThat(addPinClicked).isTrue()
        assertThat(analyticsRule.events).containsExactly(PinnedItemsAddPinButtonPressedEvent)
    }

    private fun row(index: Int) =
        composeRule.onAllNodesWithTag(PINNED_ITEMS_EDIT_ITEM_TEST_TAG)[index]

    private fun SemanticsNodeInteraction.performCustomAction(label: String) {
        val action = fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .first { it.label == label }
        composeRule.runOnUiThread { action.action() }
        composeRule.waitForIdle()
    }

    private fun setContent(
        uiState: PinnedItemsListUiState,
        onReorder: (List<NodeId>) -> Unit = {},
        onItemClicked: (PinnedItemsListItem) -> Unit = {},
        onUnpin: (NodeId) -> Unit = {},
        onAddPinClicked: () -> Unit = {},
    ) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                PinnedItemsScreen(
                    uiState = uiState,
                    onItemClicked = onItemClicked,
                    onAddPinClicked = onAddPinClicked,
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = onReorder,
                    onUnpin = onUnpin,
                    onBack = {},
                )
            }
        }
    }

    private fun item(id: Long, name: String) = PinnedItemsListItem(
        nodeId = NodeId(id),
        node = previewTypedFolderNode(id = id, name = name),
        iconRes = IconPackR.drawable.ic_folder_medium_solid,
        location = LocalizedText.Literal("Cloud drive"),
    )

    private fun unavailableItem(id: Long) = PinnedItemsListItem(
        nodeId = NodeId(id),
        node = null,
        iconRes = IconPackR.drawable.ic_generic_medium_solid,
        location = null,
    )
}
