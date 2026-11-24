package mega.privacy.android.shared.nodes.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeHeaderItemUiState
import mega.privacy.android.shared.nodes.model.NodeHeaderItemViewModel
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class NodeViewWithHeaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that NodeViewWithHeader uses a separate header view model for each node source when they share an owner`() {
        val owner = object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
        owner.putHeaderViewModel(
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
            uiState = NodeHeaderItemUiState.Loading,
        )
        owner.putHeaderViewModel(
            nodeSourceType = NodeSourceType.INCOMING_SHARES,
            uiState = NodeHeaderItemUiState.Data(
                viewType = ViewType.LIST,
                nodeSortConfiguration = NodeSortConfiguration.default,
            ),
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                Column {
                    NodeViewWithHeaderForSource(NodeSourceType.CLOUD_DRIVE)
                    NodeViewWithHeaderForSource(NodeSourceType.INCOMING_SHARES)
                }
            }
        }

        composeTestRule.onNodeWithTag(loadingTag(NodeSourceType.CLOUD_DRIVE)).assertExists()
        composeTestRule.onNodeWithTag(emptyTag(NodeSourceType.CLOUD_DRIVE)).assertDoesNotExist()
        composeTestRule.onNodeWithTag(emptyTag(NodeSourceType.INCOMING_SHARES)).assertExists()
        composeTestRule.onNodeWithTag(loadingTag(NodeSourceType.INCOMING_SHARES))
            .assertDoesNotExist()
    }

    @Composable
    private fun NodeViewWithHeaderForSource(nodeSourceType: NodeSourceType) {
        NodeViewWithHeader<TypedNodeItem<TypedNode>>(
            items = emptyList(),
            nodeSourceType = nodeSourceType,
            sortOptions = emptyList(),
            nodesLoadingState = NodesLoadingState.FullyLoaded,
            emptyView = { Box(Modifier.testTag(emptyTag(nodeSourceType))) },
            itemListView = {},
            itemGridView = {},
            onRefreshNodes = {},
            loadingListContent = { Box(Modifier.testTag(loadingTag(nodeSourceType))) },
        )
    }

    /**
     * Hilt is not available in this test, so the view model for each source is put in the store
     * before the composition. The composition then gets it from the store and does not create one.
     */
    private fun ViewModelStoreOwner.putHeaderViewModel(
        nodeSourceType: NodeSourceType,
        uiState: NodeHeaderItemUiState,
    ) {
        val viewModel = mock<NodeHeaderItemViewModel> {
            on { this.uiState } doReturn MutableStateFlow(uiState)
        }
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
                viewModel as T
        }
        ViewModelProvider.create(viewModelStore, factory)[
            nodeHeaderItemViewModelKey(nodeSourceType),
            NodeHeaderItemViewModel::class,
        ]
    }

    private fun loadingTag(nodeSourceType: NodeSourceType) = "loading:${nodeSourceType.value}"

    private fun emptyTag(nodeSourceType: NodeSourceType) = "empty:${nodeSourceType.value}"
}
