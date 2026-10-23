package mega.privacy.android.feature.cloudexplorer.presentation.picker

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.cloudexplorer.ExplorerMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.CLOUD_EXPLORER_VIEW_TAG
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.explorerViewModelStoreOwner
import mega.privacy.android.navigation.destination.CopyNavKey
import mega.privacy.android.navigation.destination.ExplorerNavKey
import mega.privacy.android.navigation.destination.NewFolderDialogNavKey
import mega.privacy.android.navigation.destination.NodesExplorerNavKey
import mega.privacy.android.navigation.destination.SelectCUFolderNavKey
import mega.privacy.android.shared.nodes.components.previewdata.LocalNodeHeaderPreviewData
import mega.privacy.android.shared.nodes.model.NodeHeaderItemUiState
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class NodePickerScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val viewModelStoreOwner = explorerViewModelStoreOwner()

    @Test
    fun `test that nothing is rendered while loading`() {
        setContent(uiState = NodePickerUiState.Loading)

        composeTestRule.onNodeWithTag(CLOUD_EXPLORER_VIEW_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the explorer is rendered in the data state`() {
        setContent(uiState = NodePickerUiState.Data(rootNodeId = NodeId(1L)))

        composeTestRule.onNodeWithTag(CLOUD_EXPLORER_VIEW_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the new folder is opened and its result cleared when a folder is created`() {
        val navigated = mutableListOf<NavKey>()
        val clearedKeys = mutableListOf<String>()
        setContent(
            uiState = NodePickerUiState.Data(rootNodeId = NodeId(1L)),
            onNavigate = { navigated.add(it) },
            monitorResult = { key ->
                if (key == NewFolderDialogNavKey.FOLDER_HANDLE_RESULT) flowOf(7L) else emptyFlow()
            },
            clearResult = { clearedKeys.add(it) },
        )

        composeTestRule.waitForIdle()

        val openedFolder = navigated.filterIsInstance<NodesExplorerNavKey>().single()
        assertThat(openedFolder.nodeId).isEqualTo(NodeId(7L))
        assertThat(openedFolder.explorerMode).isEqualTo(ExplorerMode.Import)
        assertThat(clearedKeys).contains(NewFolderDialogNavKey.FOLDER_HANDLE_RESULT)
    }

    @Test
    fun `test that the cloud drive root cannot be picked as the camera uploads folder`() {
        setContent(
            uiState = NodePickerUiState.Data(rootNodeId = NodeId(1L)),
            startNavKey = SelectCUFolderNavKey,
            explorerMode = ExplorerMode.SelectCUFolder,
        )

        composeTestRule.onNodeWithText(
            actionLabel(sharedR.string.cloud_explorer_use_this_folder_button)
        ).assertIsNotEnabled()
    }

    @Test
    fun `test that the cloud drive root can be picked when the mode is not camera uploads`() {
        setContent(uiState = NodePickerUiState.Data(rootNodeId = NodeId(1L)))

        composeTestRule.onNodeWithText(actionLabel(sharedR.string.general_action_save))
            .assertIsEnabled()
    }

    private fun setContent(
        uiState: NodePickerUiState,
        startNavKey: ExplorerNavKey = CopyNavKey(emptyList()),
        explorerMode: ExplorerMode = ExplorerMode.Import,
        onNavigate: (NavKey) -> Unit = {},
        monitorResult: (String) -> Flow<Any?> = { emptyFlow() },
        clearResult: (String) -> Unit = {},
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(
                    LocalViewModelStoreOwner provides viewModelStoreOwner,
                    LocalNodeHeaderPreviewData provides NodeHeaderItemUiState.Data(
                        viewType = ViewType.LIST,
                        nodeSortConfiguration = NodeSortConfiguration.default,
                    ),
                ) {
                    NodePickerScreen(
                        uiState = uiState,
                        startNavKey = startNavKey,
                        explorerMode = explorerMode,
                        onNavigateBack = {},
                        onNavigate = onNavigate,
                        monitorResult = monitorResult,
                        clearResult = clearResult,
                    )
                }
            }
        }
    }

    private fun actionLabel(resId: Int): String =
        ApplicationProvider.getApplicationContext<Context>().getString(resId)
}
