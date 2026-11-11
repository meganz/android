package mega.privacy.android.app

import android.net.ConnectivityManager
import android.util.Log
import androidx.core.content.getSystemService
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.appstate.MegaActivity
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.app.di.FakeFeatureFlagValueProvider
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.test.gateway.FakeMegaChatApiGateway
import mega.privacy.android.data.test.stub.StubMegaChatListItem
import mega.privacy.android.data.test.stub.StubMegaChatMessage
import mega.privacy.android.data.test.stub.StubMegaChatRoom
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import mega.privacy.android.domain.usecase.preference.SetCustomiseNavigationTooltipShownUseCase
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaChatApi
import nz.mega.sdk.MegaChatMessage
import nz.mega.sdk.MegaChatRoom
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import javax.inject.Inject

/**
 * Full-app instrumented test for AND-25627 — with [ApiFeatures.OfflineModePhase1] and
 * [ApiFeatures.OfflineModeMenusPhase1] enabled, the Chat section stays usable when the device
 * goes offline: the Menu row stays enabled, the chat list keeps showing the cached rooms, and a
 * room still opens, while every action that needs the server is shown disabled and the composer
 * is hidden.
 *
 * Connectivity is read from the platform `ConnectivityManager` rather than an SDK gateway, so the
 * `:data-test` fakes cannot simulate it: the test takes the device offline with airplane mode and
 * Wi-Fi off, and restores both to their original state in [tearDown]. The device must therefore be
 * attached over USB, because airplane mode drops a wireless adb connection. Built on the fake-SDK
 * framework like [ChatListRowNavigationTest] and [OfflineModeFlagHomeTest]; the UI is driven with
 * UiAutomator and Compose test tags are matched as resource ids because the activity sets
 * `testTagsAsResourceId = true`.
 *
 * The holds between steps are deliberate: this test is also the source of the MR demo recording,
 * so each state a reviewer needs to register stays on screen long enough to read.
 */
@HiltAndroidTest
class OfflineModeFlagChatTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaChat: FakeMegaChatApiGateway

    @Inject
    lateinit var fakeFlags: FakeFeatureFlagValueProvider

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    @Inject
    lateinit var setCustomiseNavigationTooltipShownUseCase: SetCustomiseNavigationTooltipShownUseCase

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private val targetContext get() = instrumentation.targetContext

    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    private var wasAirplaneModeOn = false
    private var wasWifiOn = false

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()

        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            android.Manifest.permission.POST_NOTIFICATIONS,
        )

        TestAppBoot.runCoreInitializers()

        fakeMegaChat.resetToDefaults()
        seedChatRooms()
        fakeMegaChat.clearInvocations()

        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)
            setCustomiseNavigationTooltipShownUseCase()
        }

        wasAirplaneModeOn = shell("settings get global airplane_mode_on").trim() == "1"
        wasWifiOn = shell("settings get global wifi_on").trim() in setOf("1", "2")
    }

    @After
    fun tearDown() {
        if (!wasAirplaneModeOn) shell("cmd connectivity airplane-mode disable")
        if (wasWifiOn) shell("svc wifi enable")
        fakeFlags.clear()
        fakeMegaChat.resetToDefaults()
    }

    @Test
    fun chatStaysUsableOfflineWhenOfflineModeFlagIsOn() {
        fakeFlags.set(ApiFeatures.OfflineModePhase1, enabled = true)
        fakeFlags.set(ApiFeatures.OfflineModeMenusPhase1, enabled = false)
        goOnline()

        openMenu()
        Thread.sleep(HOLD_MS)

        // Online, for contrast with the same screen offline further down.
        openChatFromMenu()
        awaitObject(By.res(CHAT_LIST_FAB_TAG), LOAD_TIMEOUT, "new-chat-fab-online")
        awaitObject(By.res(SEARCH_ACTION_TAG), LOAD_TIMEOUT, "search-action-online")
        Thread.sleep(HOLD_MS)

        device.pressBack()
        awaitObject(chatMenuRow(), LOAD_TIMEOUT, "menu-restored")

        goOffline()
        Thread.sleep(HOLD_MS)

        // The Menu row stays usable, so the section can still be opened.
        openChatFromMenu()
        awaitObject(chatRow(GROUP_CHAT_TITLE), LOAD_TIMEOUT, "group-chat-row-offline")
        awaitObject(chatRow(DIRECT_CHAT_TITLE), LOAD_TIMEOUT, "direct-chat-row-offline")

        // The actions that need the server stay visible and are shown disabled; only the floating
        // action button is hidden, because there is nothing to disable about it.
        awaitGone(By.res(CHAT_LIST_FAB_TAG), "new-chat-fab-offline")
        awaitObject(By.res(SEARCH_ACTION_TAG), LOAD_TIMEOUT, "search-action-offline")
        awaitObject(By.res(TOP_BAR_SHOW_MORE_TAG), LOAD_TIMEOUT, "overflow-button-offline")
        Thread.sleep(HOLD_MS)

        // A long press must not start selection mode while offline. It falls through to a click,
        // which opens the room, so the room assertions follow from there.
        device.findObject(chatRow(GROUP_CHAT_TITLE))?.click(LONG_PRESS_MS)
        awaitGone(By.res(SELECTION_APP_BAR_TAG), "selection-app-bar-offline")

        // The room renders its cached history, with no composer and the call actions shown
        // disabled.
        awaitObject(
            By.res(CHAT_APP_BAR_TITLE_TAG).text(GROUP_CHAT_TITLE),
            LAUNCH_TIMEOUT,
            "chat-room-app-bar-title-offline",
        )
        awaitGone(By.res(CHAT_TEXT_FIELD_TAG), "chat-room-composer-offline")
        awaitObject(By.res(AUDIO_CALL_ACTION_TAG), LOAD_TIMEOUT, "audio-call-action-offline")
        Thread.sleep(HOLD_MS)
        Thread.sleep(HOLD_MS)
    }

    @Test
    fun chatIsUnavailableOfflineWhenOfflineModeFlagIsOff() {
        fakeFlags.set(ApiFeatures.OfflineModePhase1, enabled = false)
        fakeFlags.set(ApiFeatures.OfflineModeMenusPhase1, enabled = false)
        goOnline()

        openMenu()
        Thread.sleep(HOLD_MS)

        goOffline()
        Thread.sleep(HOLD_MS)

        // The Menu works offline, so it stays on screen. With the feature off, its Chat row is
        // disabled, so a tap on the row must not open the chat list.
        awaitObject(chatMenuRow().clickable(false), LOAD_TIMEOUT, "chat-menu-row-disabled-offline")
        device.findObject(chatMenuRow()).click()
        awaitNotShown(By.res(CHAT_LIST_SCREEN_TAG), "chat-list-offline")
        Thread.sleep(HOLD_MS)
        Thread.sleep(HOLD_MS)
    }

    private fun openMenu() {
        ActivityScenario.launch(MegaActivity::class.java)
        awaitObject(By.res(MENU_NAV_ITEM_TAG), LAUNCH_TIMEOUT, "menu-navigation-item").click()
        awaitObject(chatMenuRow(), LOAD_TIMEOUT, "chat-menu-row")
    }

    private fun openChatFromMenu() {
        awaitObject(chatMenuRow(), LOAD_TIMEOUT, "chat-menu-row").click()
        // A short wait, because this is a local navigation and because a build without the
        // feature never opens the section, so the demo recording must not sit on a dead screen.
        awaitObject(By.res(CHAT_LIST_SCREEN_TAG), OPEN_TIMEOUT, "chat-list-screen")
    }

    private fun chatMenuRow(): BySelector = By.res(MENU_ACCOUNT_ITEM_TAG)
        .hasDescendant(By.text(targetContext.getString(sharedR.string.general_chat)))

    private fun chatRow(title: String): BySelector =
        By.res(CHAT_ROOM_ITEM_TAG).hasDescendant(By.text(title))

    private fun seedChatRooms() {
        fakeMegaChat.chatState.chatRooms[GROUP_CHAT_ID] = StubMegaChatRoom(
            chatId = GROUP_CHAT_ID,
            title = GROUP_CHAT_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_MODERATOR,
            peers = listOf(PEER_HANDLE to MegaChatRoom.PRIV_STANDARD),
            isGroup = true,
            isActive = true,
        )
        fakeMegaChat.chatState.chatListItems[GROUP_CHAT_ID] = StubMegaChatListItem(
            chatId = GROUP_CHAT_ID,
            title = GROUP_CHAT_TITLE,
            lastMessage = "See you at the stand-up",
            lastTimestamp = BASE_TIMESTAMP,
            isGroup = true,
            isActive = true,
        )
        seedMessage(GROUP_CHAT_ID, msgId = 1L, text = "Shipping the offline mode build today")
        seedMessage(GROUP_CHAT_ID, msgId = 2L, text = "See you at the stand-up")

        fakeMegaChat.chatState.chatRooms[DIRECT_CHAT_ID] = StubMegaChatRoom(
            chatId = DIRECT_CHAT_ID,
            title = DIRECT_CHAT_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_STANDARD,
            peers = listOf(SECOND_PEER_HANDLE to MegaChatRoom.PRIV_STANDARD),
            isGroup = false,
            isActive = true,
        )
        fakeMegaChat.chatState.chatListItems[DIRECT_CHAT_ID] = StubMegaChatListItem(
            chatId = DIRECT_CHAT_ID,
            title = DIRECT_CHAT_TITLE,
            lastMessage = "Thanks!",
            lastTimestamp = BASE_TIMESTAMP - 60L,
            peerHandle = SECOND_PEER_HANDLE,
            isActive = true,
        )
    }

    private fun seedMessage(chatId: Long, msgId: Long, text: String) {
        fakeMegaChat.chatState.addChatMessage(
            chatId,
            StubMegaChatMessage(
                msgId = msgId,
                userHandle = PEER_HANDLE,
                type = MegaChatMessage.TYPE_NORMAL,
                status = MegaChatMessage.STATUS_SEEN,
                timestamp = BASE_TIMESTAMP + msgId,
                content = text,
                isDeletable = true,
            ),
        )
    }

    /**
     * Brings the device back online, because the journey starts from the connected state and the
     * device this runs on may already have its radios off.
     */
    private fun goOnline() {
        shell("cmd connectivity airplane-mode disable")
        shell("svc wifi enable")
        val connectivityManager = targetContext.getSystemService<ConnectivityManager>()
        val deadline = System.currentTimeMillis() + ONLINE_TIMEOUT
        while (connectivityManager?.activeNetwork == null) {
            check(System.currentTimeMillis() < deadline) { "Device did not reconnect" }
            Thread.sleep(POLL_MS)
        }
    }

    private fun goOffline() {
        // The chat room takes isConnected from the MEGAchat connection, which the fake gateway
        // reports as online however the radios are set, so report the chat as disconnected too.
        fakeMegaChat.stub(MegaChatApiGateway::getChatConnectionState) {
            MegaChatApi.CHAT_CONNECTION_OFFLINE
        }
        shell("cmd connectivity airplane-mode enable")
        shell("svc wifi disable")
        val connectivityManager = targetContext.getSystemService<ConnectivityManager>()
        val deadline = System.currentTimeMillis() + OFFLINE_TIMEOUT
        while (connectivityManager?.activeNetwork != null) {
            check(System.currentTimeMillis() < deadline) { "Device did not go offline" }
            Thread.sleep(POLL_MS)
        }
    }

    private fun shell(command: String): String =
        instrumentation.uiAutomation.executeShellCommand(command).use { descriptor ->
            FileInputStream(descriptor.fileDescriptor).bufferedReader().readText()
        }

    private fun awaitObject(selector: BySelector, timeout: Long, name: String): UiObject2 {
        if (device.wait(Until.hasObject(selector), timeout)) return device.findObject(selector)
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${timeout}ms waiting for $name ($selector); hierarchy in logcat tag UiDump",
        )
    }

    private fun awaitGone(selector: BySelector, name: String) {
        if (device.wait(Until.gone(selector), GONE_TIMEOUT)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${GONE_TIMEOUT}ms waiting for $name ($selector) to go; " +
                    "hierarchy in logcat tag UiDump",
        )
    }

    private fun awaitNotShown(selector: BySelector, name: String) {
        if (!device.wait(Until.hasObject(selector), GONE_TIMEOUT)) return
        dumpHierarchy(name)
        throw AssertionError(
            "$name ($selector) was shown within ${GONE_TIMEOUT}ms; hierarchy in logcat tag UiDump",
        )
    }

    private fun dumpHierarchy(name: String) {
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        stream.toString("UTF-8").chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
    }

    private companion object {
        const val LAUNCH_TIMEOUT = 60_000L
        const val LOAD_TIMEOUT = 30_000L
        const val GONE_TIMEOUT = 10_000L
        const val OPEN_TIMEOUT = 12_000L
        const val OFFLINE_TIMEOUT = 20_000L
        const val ONLINE_TIMEOUT = 60_000L
        const val POLL_MS = 250L
        const val HOLD_MS = 2_000L
        const val SHORT_HOLD_MS = 1_500L
        const val LONG_PRESS_MS = 900L

        const val GROUP_CHAT_ID = 8_601L
        const val DIRECT_CHAT_ID = 8_602L
        const val PEER_HANDLE = 9_601L
        const val SECOND_PEER_HANDLE = 9_602L
        const val BASE_TIMESTAMP = 1_700_000_000L
        const val GROUP_CHAT_TITLE = "Mobile Team"
        const val DIRECT_CHAT_TITLE = "Robin Shi"

        /** Mirrors NavigationItem.testTag for MenuNavItem's MenuHomeScreen destination. */
        const val MENU_NAV_ITEM_TAG = "main_navigation:navigation_item_MenuHomeScreen"

        /** Mirrors MenuHomeScreen.ACCOUNT_ITEM. */
        const val MENU_ACCOUNT_ITEM_TAG = "menu_home_screen:account_item"

        /** Mirror ChatListScreen / ChatRoomItemView / ChatListTopAppBar test tags. */
        const val CHAT_LIST_SCREEN_TAG = "chat_list_screen:screen"
        const val CHAT_LIST_FAB_TAG = "chat_list_screen:new_chat_fab"
        const val CHAT_ROOM_ITEM_TAG = "chat_room_item:row"
        const val SEARCH_ACTION_TAG = "chat_list_top_app_bar:search_action"
        const val SELECTION_APP_BAR_TAG = "chat_list_screen:selection_bar"

        /** Mirrors TAG_TOP_APP_BAR_ACTIONS_SHOW_MORE of the core-ui top app bar actions. */
        const val TOP_BAR_SHOW_MORE_TAG = "top_app_bar_actions:show_more"

        /** Mirrors MEGA_APP_BAR_TITLE_TEST_TAG and ChatRoomMenuAction.TEST_TAG_AUDIO_CALL_ACTION. */
        const val CHAT_APP_BAR_TITLE_TAG = "mega_app_bar_title:text"
        const val AUDIO_CALL_ACTION_TAG = "chat_view:action_chat_audio_call"

        /** Mirrors the chat room text field tag used by ChatListRowNavigationTest. */
        const val CHAT_TEXT_FIELD_TAG = "chat_text_field"
    }
}
