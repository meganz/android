package mega.privacy.android.app.presentation.chat.navigation

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.paging.PagingData
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.presentation.meeting.chat.ChatActivity
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_ACTION
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_LINK
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.chat.navigation.CHAT_ROOM_ENTRY_TAG
import mega.privacy.android.feature.chat.room.actions.ChatRoomActionsViewModel
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionsUiState
import mega.privacy.android.feature.chat.room.attachment.ChatRoomAttachmentViewModel
import mega.privacy.android.feature.chat.room.attachment.model.ChatRoomAttachmentUiState
import mega.privacy.android.feature.chat.room.composer.ChatComposerViewModel
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.info.ChatRoomInfoViewModel
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.link.ChatLinkContentViewModel
import mega.privacy.android.feature.chat.room.link.model.ChatLinkContentUiState
import mega.privacy.android.feature.chat.room.messages.ChatMessageListViewModel
import mega.privacy.android.feature.chat.room.participants.ChatRoomParticipantsViewModel
import mega.privacy.android.feature.chat.room.participants.model.ChatRoomParticipantsUiState
import mega.privacy.android.feature.chat.room.messages.model.ChatMessageListUiState
import mega.privacy.android.feature.chat.room.voiceclip.ChatVoiceClipViewModel
import mega.privacy.android.feature.chat.room.voiceclip.model.ChatVoiceClipUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.navigation.contract.transparent.TransparentMetadata
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import kotlin.reflect.KClass

@RunWith(AndroidJUnit4::class)
class ChatNavigationDestinationTest {

    private val composeTestRule = createComposeRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(AnalyticsTestRule()).around(composeTestRule)

    private val navigationHandler = mock<NavigationHandler> {
        on { monitorResult<Any>(any()) } doReturn emptyFlow()
    }
    private val transferHandler = mock<TransferHandler>()
    private val chatRoomInfoViewModel = mock<ChatRoomInfoViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatRoomInfoUiState.Loading)
    }
    private val chatComposerViewModel = mock<ChatComposerViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatComposerUiState.Loading)
    }
    private val chatMessageListViewModel = mock<ChatMessageListViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatMessageListUiState.Loading)
        on { messages } doReturn flowOf(PagingData.empty())
    }
    private val chatVoiceClipViewModel = mock<ChatVoiceClipViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatVoiceClipUiState(persistentMapOf()))
    }
    private val chatRoomActionsViewModel = mock<ChatRoomActionsViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatRoomActionsUiState.Loading)
    }
    private val chatLinkContentViewModel = mock<ChatLinkContentViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatLinkContentUiState(persistentMapOf()))
    }
    private val chatRoomParticipantsViewModel = mock<ChatRoomParticipantsViewModel> {
        on { uiState } doReturn MutableStateFlow(ChatRoomParticipantsUiState(persistentMapOf()))
    }
    private val chatRoomAttachmentViewModel = mock<ChatRoomAttachmentViewModel> {
        on { uiState } doReturn MutableStateFlow(
            ChatRoomAttachmentUiState(transferEvent = consumed(), attachNodesFailedEvent = consumed)
        )
    }

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        chatLegacyDestination(
            navigationHandler = navigationHandler,
            transferHandler = transferHandler,
        )
        showChatMessagesDestination(
            navigationHandler = navigationHandler,
            transferHandler = transferHandler,
        )
    }

    private val chatId = 123L

    @Test
    fun `test that chatLegacyDestination is not transparent when registered`() {
        val entry = underTest(ChatNavKey(chatId = chatId))

        assertThat(entry.metadata).doesNotContainKey(TransparentMetadata.KEY)
    }

    @Test
    fun `test that showChatMessagesDestination is not transparent when registered`() {
        val entry = underTest(ShowChatMessagesNavKey(chatId = chatId))

        assertThat(entry.metadata).doesNotContainKey(TransparentMetadata.KEY)
    }

    @Test
    fun `test that chatLegacyDestination launches ChatActivity and removes itself when the flag is disabled`() {
        val key = ChatNavKey(chatId = chatId, action = ACTION, link = LINK)

        setContent(key, isFlagEnabled = false)

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(ChatActivity::class.java.name)
        assertThat(intent.action).isEqualTo(ACTION)
        assertThat(intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, -1L)).isEqualTo(chatId)
        assertThat(intent.getStringExtra(EXTRA_ACTION)).isEqualTo(ACTION)
        assertThat(intent.getStringExtra(EXTRA_LINK)).isEqualTo(LINK)
        verify(navigationHandler).back()
        composeTestRule.onNodeWithTag(CHAT_ROOM_ENTRY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that chatLegacyDestination shows the chat room when the flag is enabled`() {

        setContent(ChatNavKey(chatId = chatId), isFlagEnabled = true)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ENTRY_TAG).assertIsDisplayed()
        assertThat(nextStartedActivityOrNull()).isNull()
        verify(navigationHandler, never()).back()
    }

    @Test
    fun `test that showChatMessagesDestination launches ChatActivity and removes itself when the flag is disabled`() {
        val key = ShowChatMessagesNavKey(chatId = chatId, openFromList = true)

        setContent(key, isFlagEnabled = false)

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(ChatActivity::class.java.name)
        assertThat(intent.action).isEqualTo(Constants.ACTION_CHAT_SHOW_MESSAGES)
        assertThat(intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, -1L)).isEqualTo(chatId)
        assertThat(intent.getBooleanExtra(ChatActivity.EXTRA_OPEN_FROM_LIST, false)).isTrue()
        verify(navigationHandler).remove(key)
        composeTestRule.onNodeWithTag(CHAT_ROOM_ENTRY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that showChatMessagesDestination shows the chat room when the flag is enabled`() {
        val key = ShowChatMessagesNavKey(chatId = chatId)

        setContent(key, isFlagEnabled = true)

        composeTestRule.onNodeWithTag(CHAT_ROOM_ENTRY_TAG).assertIsDisplayed()
        assertThat(nextStartedActivityOrNull()).isNull()
        verify(navigationHandler, never()).remove(key)
    }

    private fun setContent(key: NavKey, isFlagEnabled: Boolean) {
        val entry = underTest(key)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                    feature == ApiFeatures.SingleActivityChatRoom && isFlagEnabled
                },
                LocalViewModelStoreOwner provides chatRoomViewModelStoreOwner(),
            ) {
                entry.Content()
            }
        }
        composeTestRule.waitForIdle()
    }

    /**
     * The chat room entry gets its view models with Hilt. The test activity is not a Hilt entry
     * point, so the owner already holds mock view models and does not supply a default factory,
     * which makes Hilt return the held view models instead of creating them.
     */
    private fun chatRoomViewModelStoreOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore().also { store ->
            val viewModels = listOf(
                chatRoomInfoViewModel,
                chatMessageListViewModel,
                chatVoiceClipViewModel,
                chatRoomActionsViewModel,
                chatComposerViewModel,
                chatLinkContentViewModel,
                chatRoomParticipantsViewModel,
                chatRoomAttachmentViewModel,
            )
            val provider = ViewModelProvider.create(
                store = store,
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(
                        modelClass: KClass<T>,
                        extras: CreationExtras,
                    ): T = viewModels.first { modelClass.isInstance(it) } as T
                },
            )
            provider[ChatRoomInfoViewModel::class]
            provider[ChatMessageListViewModel::class]
            provider[ChatVoiceClipViewModel::class]
            provider[ChatRoomActionsViewModel::class]
            provider[ChatComposerViewModel::class]
            provider[ChatLinkContentViewModel::class]
            provider[ChatRoomParticipantsViewModel::class]
            provider[ChatRoomAttachmentViewModel::class]
        }
    }

    private fun nextStartedActivityOrNull(): Intent? =
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity

    private fun nextStartedActivity(): Intent = requireNotNull(nextStartedActivityOrNull())

    private companion object {
        const val ACTION = "action"
        const val LINK = "https://mega.nz/chat/link"
    }
}
