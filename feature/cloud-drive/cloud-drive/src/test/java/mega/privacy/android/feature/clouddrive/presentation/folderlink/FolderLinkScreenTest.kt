package mega.privacy.android.feature.clouddrive.presentation.folderlink

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.core.transfers.widget.TransfersToolabarWidgetUiState
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidgetViewModel
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.usecase.advertisements.SetAdsClosingTimestampUseCase
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkContentState
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkUiState
import mega.privacy.android.feature.transfers.components.widget.TransfersToolbarWidgetStatus
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.MediaDiscoveryNavKey
import mega.privacy.android.shared.ads.AdsContainerViewModel
import mega.privacy.android.shared.ads.advertisements.AdsUiState
import mega.privacy.android.shared.ads.advertisements.AdsViewModel
import mega.privacy.android.shared.ads.rewarded.RewardedAdGateHandler
import mega.privacy.android.shared.nodes.components.MEDIA_DISCOVERY_TAG
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.paging.PagedLoadState
import mega.privacy.android.shared.nodes.paging.PagedNodes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class FolderLinkScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule(mock<AnalyticsTracker>())

    private val transfersToolbarWidgetViewModel = mock<TransfersToolbarWidgetViewModel> {
        on { state } doReturn MutableStateFlow(
            TransfersToolabarWidgetUiState(
                status = TransfersToolbarWidgetStatus.Completed,
                isUserLoggedIn = false,
            )
        )
    }

    private val adsViewModel = mock<AdsViewModel> {
        on { uiState } doReturn MutableStateFlow(AdsUiState())
    }

    private val adsContainerViewModel = AdsContainerViewModel(
        setAdsClosingTimestampUseCase = mock<SetAdsClosingTimestampUseCase>(),
    )

    private val viewModelStore = mock<ViewModelStore> {
        on {
            get(argThat<String> {
                contains(TransfersToolbarWidgetViewModel::class.java.canonicalName.orEmpty())
            })
        } doReturn transfersToolbarWidgetViewModel
        on {
            get(argThat<String> {
                contains(AdsViewModel::class.java.canonicalName.orEmpty())
            })
        } doReturn adsViewModel
        on {
            get(argThat<String> {
                contains(AdsContainerViewModel::class.java.canonicalName.orEmpty())
            })
        } doReturn adsContainerViewModel
    }

    private val viewModelStoreOwner = mock<ViewModelStoreOwner> {
        on { viewModelStore } doReturn viewModelStore
    }

    private val nodeOptionsActionViewModel = mock<NodeOptionsActionViewModel> {
        on { uiState } doReturn MutableStateFlow(NodeActionState())
    }

    @Test
    fun `test that the media discovery button navigates to the folder link media discovery`() {
        val onNavigate = mock<(NavKey) -> Unit>()
        val folder = mock<TypedFolderNode> {
            on { id } doReturn NodeId(123L)
            on { name } doReturn "Photos"
        }
        setupComposeContent(
            uiState = FolderLinkUiState(
                sortOptions = emptyList(),
                contentState = FolderLinkContentState.Loaded,
                currentFolderNode = folder,
                url = "https://mega.nz/folder/abc#def",
                hasMediaItems = true,
                paged = PagedNodes(
                    items = listOf(createNodeViewItem(id = 1L, name = "Folder 1")),
                    loadState = PagedLoadState.Idle,
                    hasMore = false,
                ),
            ),
            onNavigate = onNavigate,
        )

        composeRule.onNodeWithTag(MEDIA_DISCOVERY_TAG, useUnmergedTree = true).performClick()

        verify(onNavigate).invoke(
            MediaDiscoveryNavKey(
                nodeHandle = 123L,
                nodeName = "Photos",
                isFromFolderLink = true,
                folderLinkUrl = "https://mega.nz/folder/abc#def",
            )
        )
    }

    private fun createNodeViewItem(id: Long, name: String): NodeViewItem<TypedNode> {
        val node = mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(id)
            on { this.name } doReturn name
        }
        return NodeViewItem(
            node = node,
            title = LocalizedText.Literal(name),
            iconRes = iconPackR.drawable.ic_folder_medium_solid,
        )
    }

    private fun setupComposeContent(
        uiState: FolderLinkUiState,
        onNavigate: (NavKey) -> Unit,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalActivity provides null,
                LocalViewModelStoreOwner provides viewModelStoreOwner,
            ) {
                AndroidThemeForPreviews {
                    FolderLinkScreen(
                        uiState = uiState,
                        onProcessAction = {},
                        nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                        navigationHandler = mock<NavigationHandler>(),
                        singleNodeActionHandler = mock<SingleNodeActionHandler>(),
                        selectionModeActionHandler = mock<MultiNodeActionHandler>(),
                        rewardedAdGate = RewardedAdGateHandler(requestShowDialog = {}),
                        onNavigate = onNavigate,
                        onBack = {},
                        onTransfer = {},
                        onCreateAccountClicked = {},
                        onLoginClicked = {},
                    )
                }
            }
        }
    }
}
