package mega.privacy.android.feature.cloudexplorer.presentation.uploadscanneddocument

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.internal.GeneratedComponent
import dagger.hilt.internal.GeneratedComponentManager
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.flow.MutableStateFlow
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.cloudexplorer.presentation.chatexplorer.CHAT_EXPLORER_ROW_TAG
import mega.privacy.android.feature.cloudexplorer.presentation.chatexplorer.ChatExplorerUiState
import mega.privacy.android.feature.cloudexplorer.presentation.chatexplorer.ChatExplorerViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.explorer.explorerViewModelStoreOwner
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.MegaNavigatorEntryPoint
import mega.privacy.android.navigation.destination.UploadScannedDocumentNavKey
import mega.privacy.android.shared.chats.model.ChatExplorerUiItem
import mega.privacy.android.shared.nodes.components.previewdata.LocalNodeHeaderPreviewData
import mega.privacy.android.shared.nodes.model.NodeHeaderItemUiState
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.namecollision.NameCollisionLaunchSourceHolder
import mega.privacy.android.shared.nodes.namecollision.NameCollisionLaunchSourceHolderEntryPoint
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.transfers.model.UploadFileUiState
import mega.privacy.android.shared.transfers.model.UploadFileViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = UploadFlowTestApplication::class)
internal class UploadScannedDocumentScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val uploadFileViewModel = mock<UploadFileViewModel> {
        on { uiState } doReturn MutableStateFlow(UploadFileUiState())
    }

    private val uriPath = UriPath("content://scan/document.pdf")
    private val chatId = 13L

    @Test
    fun `test that upload prepares the selected chats when the chat tab is selected`() {
        val chatViewModel = stubChatViewModel()
        setContent(chatViewModel)

        selectChatAndUpload()

        verify(chatViewModel).prepareChatsForSharing(listOf(chatId), null)
    }

    @Test
    fun `test that the scanned document is attached to the chats when they are ready to share`() {
        val chatViewModel = stubChatViewModel(chatsReadyToShareIds = listOf(chatId))
        setContent(chatViewModel)

        composeTestRule.waitForIdle()

        verify(uploadFileViewModel).attachFilesToChat(
            eq(listOf(Uri.parse(uriPath.value))),
            eq(listOf(chatId)),
            eq(PitagTrigger.Scanner),
        )
    }

    private fun selectChatAndUpload() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_chat))
            .performClick()
        composeTestRule.onNodeWithTag(CHAT_EXPLORER_ROW_TAG + chatId).performClick()
        composeTestRule.onNodeWithText(context.getString(sharedR.string.general_upload_label))
            .performClick()
        composeTestRule.waitForIdle()
    }

    private fun stubChatViewModel(
        chatsReadyToShareIds: List<Long>? = null,
    ): ChatExplorerViewModel {
        val items = ChatExplorerUiState.Items(
            noteToSelf = null,
            recents = listOf(
                ChatExplorerUiItem.NoteToSelf(
                    id = chatId,
                    isHint = false,
                    isSelected = false,
                    isEnabled = true,
                    isArchived = false,
                    lastTimestamp = 0L,
                )
            ),
            others = emptyList(),
        )
        return mock {
            on { uiState } doReturn MutableStateFlow(
                ChatExplorerUiState.Data(
                    items = items,
                    newChatCreatedEvent = consumed(),
                    chatsReadyToShareEvent = chatsReadyToShareIds
                        ?.let { triggered(it) } ?: consumed(),
                    searchResults = ChatExplorerUiState.Items.Empty,
                )
            )
        }
    }

    private fun setContent(chatViewModel: ChatExplorerViewModel) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(
                    LocalViewModelStoreOwner provides explorerViewModelStoreOwner(chat = chatViewModel),
                    LocalNodeHeaderPreviewData provides NodeHeaderItemUiState.Data(
                        viewType = ViewType.LIST,
                        nodeSortConfiguration = NodeSortConfiguration.default,
                    ),
                ) {
                    UploadScannedDocumentScreen(
                        uiState = UploadScannedDocumentsUiState.Data(
                            rootNodeId = NodeId(1L),
                            uriPath = uriPath,
                        ),
                        startNavKey = UploadScannedDocumentNavKey(
                            uriPath = uriPath,
                            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                        ),
                        onStartUpload = {},
                        onNavigateBack = {},
                        onNavigate = {},
                        uploadFileViewModel = uploadFileViewModel,
                    )
                }
            }
        }
    }
}

/**
 * Serves the entry points that the upload flow resolves from the application, because these
 * tests do not run with a Hilt component.
 */
internal class UploadFlowTestApplication : Application(), GeneratedComponentManager<Any> {
    private val component = object : GeneratedComponent,
        NameCollisionLaunchSourceHolderEntryPoint,
        MegaNavigatorEntryPoint {
        override val nameCollisionLaunchSourceHolder = NameCollisionLaunchSourceHolder()
        override val megaNavigator = mock<MegaNavigator>()
    }

    override fun generatedComponent(): Any = component
}
