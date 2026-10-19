package mega.privacy.android.app

import android.os.SystemClock
import androidx.test.uiautomator.By
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.data.test.gateway.FakeMegaChatApiGateway
import mega.privacy.android.data.test.stub.StubMegaChatListItem
import mega.privacy.android.data.test.stub.StubMegaChatRoom
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaChatRoom
import org.junit.After
import org.junit.Test
import javax.inject.Inject

/**
 * Full-app instrumented test for AND-25477: the screens of a bottom navigation item that is not
 * the start item keep their saved state when the user selects another item and then selects the
 * original item again.
 *
 * Home is the start item and Chat is not, so the chat list is in an inactive stack while Home is
 * selected. The selected chat list tab and the search query are `rememberSaveable` values of the
 * chat list entry, so the screen shows them again only if the saved state of that entry was kept.
 */
@HiltAndroidTest
class BottomNavStackStateRetentionTest : BottomNavigationTestBase() {

    @Inject
    lateinit var fakeMegaChat: FakeMegaChatApiGateway

    private val chatsLabel get() = targetContext.getString(sharedR.string.general_chats_label)

    private val meetingsLabel
        get() = targetContext.getString(sharedR.string.chat_tab_meetings_title)

    override fun seedFeatureState() {
        flagSeeder.seed(ApiFeatures.CustomisableBottomNavigation, enabled = true)
        fakeMegaChat.resetToDefaults()
        seedChatRoom()
        runBlocking {
            setCustomiseNavigationTooltipShownUseCase()
            setNavigationItemsPreferenceUseCase(
                NavigationItemsPreference(
                    orderedVisibleItemIds = listOf(HOME_ID, DRIVE_ID, CHAT_ID),
                )
            )
        }
    }

    @After
    fun resetChat() {
        fakeMegaChat.resetToDefaults()
    }

    @Test
    fun selectedChatListTabIsKeptAfterAnotherBottomNavigationItemIsSelected() {
        launchApp()
        openChat()
        awaitTabSelected(chatsLabel, "chats-tab-selected")
        clickText(meetingsLabel, "meetings-tab")
        awaitTabSelected(meetingsLabel, "meetings-tab-selected")

        selectHomeAndReturnToChat()

        awaitTabSelected(meetingsLabel, "meetings-tab-kept")
        assertThat(isTabSelected(chatsLabel)).isFalse()
    }

    @Test
    fun chatListSearchQueryIsKeptAfterAnotherBottomNavigationItemIsSelected() {
        launchApp()
        openChat()
        click(CHAT_LIST_SEARCH_ACTION_TAG, "search-action")
        awaitObject(By.clazz(EDIT_TEXT_CLASS), LOAD_TIMEOUT, "search-field").text = SEARCH_QUERY
        awaitObject(By.text(SEARCH_QUERY), LOAD_TIMEOUT, "search-query")
        // Back closes the soft keyboard first, so that the navigation bar can be tapped.
        device.pressBack()

        selectHomeAndReturnToChat()

        awaitObject(
            By.clazz(EDIT_TEXT_CLASS).text(SEARCH_QUERY),
            LOAD_TIMEOUT,
            "search-query-kept",
        )
    }

    private fun openChat() {
        awaitObject(By.res(CHAT_NAV_ITEM_TAG), LAUNCH_TIMEOUT, "chat-nav-item")
        clickAndAwait(By.res(CHAT_NAV_ITEM_TAG), By.res(CHAT_LIST_SCREEN_TAG), "chat-nav-item")
        awaitObject(By.res(CHAT_ROOM_ITEM_TAG), LOAD_TIMEOUT, "chat-row")
    }

    private fun selectHomeAndReturnToChat() {
        clickAndAwait(By.res(HOME_NAV_ITEM_TAG), By.res(HOME_MAIN_APP_BAR_TAG), "home-nav-item")
        awaitGone(By.res(CHAT_LIST_SCREEN_TAG), "chat-list-left")
        clickAndAwait(By.res(CHAT_NAV_ITEM_TAG), By.res(CHAT_LIST_SCREEN_TAG), "chat-nav-item")
    }

    private fun awaitTabSelected(label: String, name: String) {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        while (SystemClock.uptimeMillis() < deadline) {
            if (isTabSelected(label)) return
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError("Timed out after ${LOAD_TIMEOUT}ms waiting for $name ($label)")
    }

    /**
     * The tab row does not expose the tab test tags as resource ids, so a tab is found by its
     * label. The label node is the tab node itself when the tab merges its children. Otherwise,
     * the label node is a child of the tab node.
     */
    private fun isTabSelected(label: String): Boolean {
        val labelNode = device.findObject(By.text(label)) ?: return false
        return labelNode.isSelected || labelNode.parent?.isSelected == true
    }

    private fun seedChatRoom() {
        fakeMegaChat.chatState.chatRooms[CHAT_ROOM_ID] = StubMegaChatRoom(
            chatId = CHAT_ROOM_ID,
            title = CHAT_ROOM_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_MODERATOR,
            peers = listOf(PEER_HANDLE to MegaChatRoom.PRIV_STANDARD),
            isGroup = true,
            isActive = true,
            isArchived = false,
        )
        fakeMegaChat.chatState.chatListItems[CHAT_ROOM_ID] = StubMegaChatListItem(
            chatId = CHAT_ROOM_ID,
            title = CHAT_ROOM_TITLE,
            lastMessage = "",
            lastTimestamp = LAST_TIMESTAMP,
            isGroup = true,
            isActive = true,
        )
    }

    private companion object {
        const val CHAT_ROOM_ID = 5_401L
        const val PEER_HANDLE = 6_401L
        const val LAST_TIMESTAMP = 1_700_000_000L
        const val CHAT_ROOM_TITLE = "Design Team"
        const val SEARCH_QUERY = "Design"

        const val EDIT_TEXT_CLASS = "android.widget.EditText"

        /**
         * Must match the test tags in ChatRoomItemView, ChatListTopAppBar and HomeScreen.
         * Otherwise, the test cannot find those nodes.
         */
        const val CHAT_ROOM_ITEM_TAG = "chat_room_item:row"
        const val CHAT_LIST_SEARCH_ACTION_TAG = "chat_list_top_app_bar:search_action"
        const val HOME_MAIN_APP_BAR_TAG = "home_screen:main_app_bar"
    }
}
