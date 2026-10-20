package mega.privacy.android.app.presentation.meeting.chat

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import mega.privacy.android.app.appstate.content.navigation.LegacyActivityScaffold
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.components.ChatManagement
import mega.privacy.android.app.presentation.container.MegaAppContainer
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_ACTION
import mega.privacy.android.app.presentation.meeting.chat.model.EXTRA_LINK
import mega.privacy.android.app.presentation.meeting.chat.navigation.ChatLegacyContainerNavKey
import mega.privacy.android.app.presentation.meeting.chat.navigation.ChatTabsContainerNavKey
import mega.privacy.android.app.presentation.meeting.chat.navigation.chatDestination
import mega.privacy.android.app.presentation.meeting.chat.navigation.chatTabsDestination
import mega.privacy.android.app.presentation.meeting.chat.navigation.openChatConversation
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.dialog.AppDialogDestinations
import mega.privacy.android.navigation.destination.ChatNavKey
import timber.log.Timber
import javax.inject.Inject

/**
 * Host Activity for new chat room.
 *
 * Hosts a [LegacyActivityScaffold] that registers the chat tabs and chat conversation entries.
 * The chat conversation keeps using its existing legacy (Navigation 2) graph inside a nested
 * `NavHost`, so only the host has been migrated to Navigation 3 (fragments removed).
 */
@AndroidEntryPoint
class ChatActivity : AppCompatActivity() {

    @Inject
    lateinit var monitorThemeModeUseCase: MonitorThemeModeUseCase

    /**
     * The centralized navigator in the :app module
     */
    @Inject
    lateinit var megaNavigator: MegaNavigator

    @Inject
    lateinit var featureDestinations: Set<@JvmSuppressWildcards FeatureDestination>

    @Inject
    lateinit var navigationResultManager: NavigationResultManager

    @Inject
    lateinit var appDialogDestinations: Set<@JvmSuppressWildcards AppDialogDestinations>

    @Inject
    lateinit var chatManagement: ChatManagement

    private val newIntents = Channel<Intent>(capacity = Channel.UNLIMITED)

    private var isSessionRequired = true

    private var restartIntent: Intent? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!isSessionRequired) {
            // A chat previewed without a session keeps its anonymous state in the retained
            // view models, so a new request (typically the same link reopened after logging in)
            // must start over in a fresh instance instead of being routed into the stale one.
            // The restart waits for onDestroy: the preview view model closes the chat preview
            // when it is cleared, which would tear down the room the new instance just opened.
            restartIntent = intent
            finish()
            return
        }
        setIntent(intent)
        newIntents.trySend(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        restartIntent?.let { startActivity(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Timber.d("ChatActivity.onCreate: intent.action=${intent.action}")
        val requestedKey = intent.toChatNavKey()
        // When opened from outside the chat list (e.g. a notification), seed the tabs as the root
        // and stack the conversation on top, so pressing back from the room returns to the list.
        val stackConversationOnList =
            intent.getBooleanExtra(EXTRA_OPEN_FROM_LIST, false) && requestedKey is ChatLegacyContainerNavKey
        val initialKey = if (stackConversationOnList) ChatTabsContainerNavKey() else requestedKey
        val conversationToStack = requestedKey.takeIf { stackConversationOnList } as? ChatLegacyContainerNavKey
        isSessionRequired =
            isChatSessionRequired((requestedKey as? ChatLegacyContainerNavKey)?.action)

        setContent {
            val mode by monitorThemeModeUseCase()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.System)

            LegacyActivityScaffold(
                container = { content ->
                    MegaAppContainer(
                        themeMode = mode,
                        isSessionRequired = isSessionRequired,
                        content = content,
                        finishOnSessionRefresh = false,
                    )
                },
                initialKey = initialKey,
                navigationResultManager = navigationResultManager,
                featureDestinations = featureDestinations,
                appDialogDestinations = appDialogDestinations,
                onEmptyBackStack = { if (!isFinishing) finish() },
                overlayContent = { navigationHandler ->
                    LaunchedEffect(navigationHandler) {
                        conversationToStack?.let { navigationHandler.openChatConversation(it) }
                        for (newIntent in newIntents) {
                            when (val key = newIntent.toChatNavKey()) {
                                is ChatLegacyContainerNavKey ->
                                    navigationHandler.openChatConversation(key)

                                else -> navigationHandler.navigate(key)
                            }
                        }
                    }
                }
            ) { navigationHandler, _ ->
                chatTabsDestination(navigationHandler = navigationHandler)
                chatDestination(
                    navigationHandler = navigationHandler,
                    megaNavigator = megaNavigator,
                    chatManagement = chatManagement,
                )
            }
        }
    }

    private fun Intent.toChatNavKey(): NavKey =
        if (getBooleanExtra(OPEN_CHAT_LIST, false)) {
            ChatTabsContainerNavKey(
                showMeetingTab = getBooleanExtra(EXTRA_SHOW_MEETING_TAB, false),
                createNewChat = getBooleanExtra(CREATE_NEW_CHAT, false),
            )
        } else {
            ChatLegacyContainerNavKey(
                chatId = getLongExtra(ChatNavKey.LEGACY_CHAT_ID, -1L),
                action = getStringExtra(EXTRA_ACTION) ?: Constants.ACTION_CHAT_SHOW_MESSAGES,
                link = getStringExtra(EXTRA_LINK),
            )
        }

    companion object {
        const val OPEN_CHAT_LIST = "open_chat_list"
        const val CREATE_NEW_CHAT = "create_new_chat"
        const val EXTRA_SHOW_MEETING_TAB = "EXTRA_SHOW_MEETING_TAB"
        const val EXTRA_OPEN_FROM_LIST = "EXTRA_OPEN_FROM_LIST"
    }
}

/**
 * Whether the chat opened with [action] needs an SDK session before its content is shown.
 *
 * A chat link opened while logged out is previewed in anonymous chat mode, so requiring the
 * session there would send the user to the login flow instead of the preview.
 */
internal fun isChatSessionRequired(action: String?): Boolean =
    action != Constants.ACTION_OPEN_CHAT_LINK
