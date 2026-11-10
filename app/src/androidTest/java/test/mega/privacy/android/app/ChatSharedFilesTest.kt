package mega.privacy.android.app

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.app.di.FakeFeatureFlagValueProvider
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.main.megachat.chat.explorer.ChatExplorerActivity
import mega.privacy.android.app.presentation.chat.sharedfiles.SharedFilesComposeActivity
import mega.privacy.android.app.presentation.contactinfo.ContactInfoActivity
import mega.privacy.android.app.presentation.contactinfo.ContactInfoComposeActivity
import mega.privacy.android.app.presentation.meeting.ChatInfoActivity
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.test.gateway.FakeMegaApiGateway
import mega.privacy.android.data.test.gateway.FakeMegaChatApiGateway
import mega.privacy.android.data.test.stub.StubMegaChatMessage
import mega.privacy.android.data.test.stub.StubMegaChatRequest
import mega.privacy.android.data.test.stub.StubMegaChatRoom
import mega.privacy.android.data.test.stub.StubMegaError
import mega.privacy.android.data.test.stub.StubMegaNode
import mega.privacy.android.data.test.stub.StubMegaNodeList
import mega.privacy.android.data.test.stub.StubMegaUser
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import mega.privacy.android.navigation.destination.ChatNavKey
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaChatMessage
import nz.mega.sdk.MegaChatRequest
import nz.mega.sdk.MegaChatRoom
import nz.mega.sdk.MegaError
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import timber.log.Timber
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Journeys of the Compose chat shared files screen, opened from the shared files row of contact
 * info (Compose and legacy [ContactInfoActivity]) and from the Files row of the note to self chat
 * info ([ChatInfoActivity]). Built on the `:data-test` fake-SDK framework like [ContactInfoTest]: the whole app runs as
 * in production with only the SDK gateways faked, and the UI is driven with UiAutomator.
 *
 * The shared files of the seeded one-to-one chat are seeded as the chat's node history, which the
 * fake chat gateway delivers through `loadAttachments`. [ApiFeatures.ChatSharedFilesCompose] is
 * forced on, except in the scenarios that check the legacy screen still opens with it off.
 *
 * The group chat info screen is not covered: it reads the chat room through the real
 * `MegaChatApiAndroid`, not through the faked gateway, so under the fakes it finds no chat room
 * and closes at once.
 *
 * The options sheet and the remove dialog compose in their own windows, which do not inherit
 * `testTagsAsResourceId`, so their actions are matched by label. The chat picker of the forward
 * action is the legacy [ChatExplorerActivity], so it is stubbed with Espresso-Intents to return
 * the target chat at once.
 */
@HiltAndroidTest
class ChatSharedFilesTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeApi: FakeMegaApiGateway

    @Inject
    lateinit var fakeMegaChat: FakeMegaChatApiGateway

    @Inject
    lateinit var fakeFlags: FakeFeatureFlagValueProvider

    @Inject
    lateinit var activityLifecycleHandler: ActivityLifecycleHandler

    @Inject
    lateinit var saveAccountCredentialsUseCase: SaveAccountCredentialsUseCase

    @Inject
    lateinit var getSpecificAccountDetailUseCase: GetSpecificAccountDetailUseCase

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private val targetContext get() = instrumentation.targetContext

    private val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    private var scenario: ActivityScenario<out Activity>? = null

    private val contact = StubMegaUser(email = CONTACT_EMAIL, handle = PEER_HANDLE)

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

        // Production registers the lifecycle handler in MegaApplication.onCreate, which does not
        // run under the Hilt test application; snackbar plumbing needs the current activity.
        (targetContext.applicationContext as Application)
            .registerActivityLifecycleCallbacks(activityLifecycleHandler)

        fakeFlags.set(ApiFeatures.ContactComposeFeature, true)
        fakeFlags.set(ApiFeatures.ChatSharedFilesCompose, true)

        fakeApi.resetToDefaults()
        fakeMegaChat.resetToDefaults()
        seedContactAndChats()
        seedSharedFiles()
        fakeApi.clearInvocations()
        fakeMegaChat.clearInvocations()

        runBlocking {
            saveAccountCredentialsUseCase()
            getSpecificAccountDetailUseCase(storage = true, transfer = true, pro = true)
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        (targetContext.applicationContext as Application)
            .unregisterActivityLifecycleCallbacks(activityLifecycleHandler)
        fakeApi.resetToDefaults()
        fakeMegaChat.resetToDefaults()
    }

    // region tests

    /** The shared files screen lists every seeded file of the chat. */
    @Test
    fun sharedFilesListShowsSeededFiles() {
        openSharedFiles()

        awaitObject(By.res(rowTag(PDF_MSG_ID)), LOAD_TIMEOUT, "pdf-row")
        awaitObject(By.res(rowTag(TEXT_MSG_ID)), LOAD_TIMEOUT, "text-row")
        awaitObject(By.res(rowTag(OTHER_MSG_ID)), LOAD_TIMEOUT, "other-row")
        awaitObject(By.text(PDF_NAME), LOAD_TIMEOUT, "pdf-name")
        awaitObject(By.text(TEXT_NAME), LOAD_TIMEOUT, "text-name")
        awaitObject(By.text(OTHER_NAME), LOAD_TIMEOUT, "other-name")
    }

    /** Tapping a file that no viewer opens shows the options sheet of that file. */
    @Test
    fun tappingNonViewableFileOpensOptionsSheet() {
        openSharedFiles()

        click(By.res(rowTag(OTHER_MSG_ID)), "other-row")

        awaitObject(By.text(saveToDeviceText()), LOAD_TIMEOUT, "options-save-to-device")
        awaitObject(By.text(forwardText()), LOAD_TIMEOUT, "options-forward")
        awaitObject(By.text(removeText()), LOAD_TIMEOUT, "options-remove")
    }

    /**
     * Remove in the options sheet asks for confirmation, and confirming revokes the attachment
     * message and removes its row.
     */
    @Test
    fun removeFileAfterConfirmationRemovesTheRow() {
        openSharedFiles()
        click(By.res(rowTag(OTHER_MSG_ID)), "other-row")

        clickText(removeText(), "options-remove")
        awaitObject(By.text(removeConfirmationText()), LOAD_TIMEOUT, "remove-dialog")
        clickText(removeText(), "remove-dialog-confirm")

        awaitInvocations("revokeAttachmentMessage($CHAT_ID, $OTHER_MSG_ID)") {
            fakeMegaChat.invocations.filter {
                it.methodName == "revokeAttachmentMessage" &&
                        it.arguments.getOrNull(0) == CHAT_ID &&
                        it.arguments.getOrNull(1) == OTHER_MSG_ID
            }
        }
        awaitGone(By.res(rowTag(OTHER_MSG_ID)), "removed-row")
        awaitObject(By.res(rowTag(PDF_MSG_ID)), LOAD_TIMEOUT, "remaining-pdf-row")
    }

    /** Tapping a text file opens the text viewer with the file. */
    @Test
    fun tappingTextFileOpensTextViewer() {
        openSharedFiles()

        click(By.res(rowTag(TEXT_MSG_ID)), "text-row")

        awaitGone(By.res(SHARED_FILES_SCREEN_TAG), "shared-files-screen")
        awaitObject(By.text(TEXT_NAME), LAUNCH_TIMEOUT, "text-viewer-title")
    }

    /** Tapping a PDF file opens the PDF viewer with the file. */
    @Test
    fun tappingPdfFileOpensPdfViewer() {
        openSharedFiles()

        click(By.res(rowTag(PDF_MSG_ID)), "pdf-row")

        awaitGone(By.res(SHARED_FILES_SCREEN_TAG), "shared-files-screen")
        awaitObject(By.text(PDF_NAME), LAUNCH_TIMEOUT, "pdf-viewer-title")
    }

    /**
     * Forwarding a file to one chat attaches the file to that chat and shows the result snackbar,
     * whose View action opens the chat.
     */
    @Test
    fun forwardToOneChatShowsSnackbarWhoseViewOpensTheChat() {
        Intents.init()
        try {
            intending(hasComponent(ChatExplorerActivity::class.java.name)).respondWith(
                Instrumentation.ActivityResult(
                    Activity.RESULT_OK,
                    Intent().putExtra(Constants.SELECTED_CHATS, longArrayOf(TARGET_CHAT_ID)),
                ),
            )
            openSharedFiles()
            click(By.res(rowTag(OTHER_MSG_ID)), "other-row")

            clickText(forwardText(), "options-forward")

            awaitInvocations("attachNode($TARGET_CHAT_ID, $OTHER_HANDLE)") {
                fakeMegaChat.invocations.filter {
                    it.methodName == "attachNode" &&
                            it.arguments.getOrNull(0) == TARGET_CHAT_ID &&
                            it.arguments.getOrNull(1) == OTHER_HANDLE
                }
            }
            awaitObject(By.text(forwardedText()), LOAD_TIMEOUT, "forwarded-snackbar")
            clickText(viewText(), "snackbar-view-action")

            awaitObject(By.res(CHAT_TEXT_FIELD_TAG), LAUNCH_TIMEOUT, "target-chat-opened")
            awaitObject(By.text(TARGET_CHAT_TITLE), LOAD_TIMEOUT, "target-chat-title")
        } finally {
            Intents.release()
        }
    }

    /**
     * Importing a file to the Cloud Drive root copies the file there and shows the result
     * snackbar.
     */
    @Test
    fun importToCloudDriveShowsTheResult() {
        openSharedFiles()
        click(By.res(rowTag(OTHER_MSG_ID)), "other-row")

        clickText(addToCloudText(), "options-import")
        clickText(saveText(), "import-picker-save")

        awaitInvocations("copyNode") {
            fakeApi.invocations.filter { it.methodName == "copyNode" }
        }
        awaitObject(By.text(importedText()), LOAD_TIMEOUT, "imported-snackbar")
    }

    /** Back on the shared files screen returns to contact info. */
    @Test
    fun backClosesSharedFiles() {
        openSharedFiles()

        device.pressBack()

        awaitGone(By.res(SHARED_FILES_SCREEN_TAG), "shared-files-screen")
        awaitObject(By.text(CONTACT_EMAIL), LOAD_TIMEOUT, "contact-info-again")
    }

    /** With the flag off, the shared files row still opens the legacy shared files activity. */
    @Test
    fun sharedFilesRowOpensLegacyActivityWhenFlagIsOff() {
        fakeFlags.set(ApiFeatures.ChatSharedFilesCompose, false)
        openContactInfo()
        scrollToText(sharedFilesRowText())

        Intents.init()
        try {
            intending(hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
            )
            clickText(sharedFilesRowText(), "shared-files-row")
            awaitIntended(
                "legacy-shared-files-launch",
                hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY),
                hasExtra("chatId", CHAT_ID),
            )
        } finally {
            Intents.release()
        }
    }

    /**
     * The Files row of the note to self chat info opens the Compose shared files screen in an
     * activity of its own, and Back returns to the chat info screen.
     */
    @Test
    fun chatInfoFilesRowOpensSharedFilesAndBackReturnsToChatInfo() {
        openNoteToSelfChatInfo()

        clickText(filesRowText(), "chat-info-files-row")
        awaitObject(By.res(SHARED_FILES_SCREEN_TAG), LAUNCH_TIMEOUT, "shared-files-screen")
        awaitObject(By.res(rowTag(NOTE_TO_SELF_MSG_ID)), LOAD_TIMEOUT, "note-to-self-row")
        awaitCurrentActivity<SharedFilesComposeActivity>("shared-files-host")

        device.pressBack()

        awaitGone(By.res(SHARED_FILES_SCREEN_TAG), "shared-files-screen")
        awaitObject(By.text(filesRowText()), LOAD_TIMEOUT, "chat-info-again")
        awaitCurrentActivity<ChatInfoActivity>("chat-info-resumed")
    }

    /**
     * The shared files row of the legacy contact info screen opens the Compose shared files
     * screen in an activity of its own, and Back returns to the legacy contact info screen.
     */
    @Test
    fun legacyContactInfoSharedFilesRowOpensSharedFilesAndBackReturnsToContactInfo() {
        openLegacyContactInfo()
        clickText(legacySharedFilesRowText(), "legacy-shared-files-row")
        awaitObject(By.res(SHARED_FILES_SCREEN_TAG), LAUNCH_TIMEOUT, "shared-files-screen")
        awaitCurrentActivity<SharedFilesComposeActivity>("shared-files-host")

        device.pressBack()

        awaitGone(By.res(SHARED_FILES_SCREEN_TAG), "shared-files-screen")
        awaitCurrentActivity<ContactInfoActivity>("legacy-contact-info-resumed")
    }

    /**
     * With the flag off, the shared files row of the legacy contact info screen still opens the
     * legacy shared files activity.
     */
    @Test
    fun legacyContactInfoSharedFilesRowOpensLegacyActivityWhenFlagIsOff() {
        fakeFlags.set(ApiFeatures.ChatSharedFilesCompose, false)
        openLegacyContactInfo()

        Intents.init()
        try {
            intending(hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
            )
            clickText(legacySharedFilesRowText(), "legacy-shared-files-row")
            awaitIntended(
                "legacy-shared-files-launch",
                hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY),
                hasExtra("chatId", CHAT_ID),
            )
        } finally {
            Intents.release()
        }
    }

    /** With the flag off, the Files row of chat info still opens the legacy shared files activity. */
    @Test
    fun chatInfoFilesRowOpensLegacyActivityWhenFlagIsOff() {
        fakeFlags.set(ApiFeatures.ChatSharedFilesCompose, false)
        openNoteToSelfChatInfo()

        Intents.init()
        try {
            intending(hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY)).respondWith(
                Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null),
            )
            clickText(filesRowText(), "chat-info-files-row")
            awaitIntended(
                "legacy-shared-files-launch",
                hasComponent(NODE_ATTACHMENT_HISTORY_ACTIVITY),
                hasExtra("chatId", NOTE_TO_SELF_CHAT_ID),
            )
        } finally {
            Intents.release()
        }
    }

    // endregion

    // region seeding

    private fun seedContactAndChats() {
        fakeMegaChat.chatState.chatRooms[CHAT_ID] = StubMegaChatRoom(
            chatId = CHAT_ID,
            title = CONTACT_NAME,
            ownPrivilege = MegaChatRoom.PRIV_MODERATOR,
            peers = listOf(PEER_HANDLE to MegaChatRoom.PRIV_STANDARD),
            isGroup = false,
            isActive = true,
            isArchived = false,
        )
        fakeMegaChat.chatState.chatRooms[TARGET_CHAT_ID] = StubMegaChatRoom(
            chatId = TARGET_CHAT_ID,
            title = TARGET_CHAT_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_MODERATOR,
            peers = listOf(PEER_HANDLE to MegaChatRoom.PRIV_STANDARD),
            isGroup = true,
            isActive = true,
            isArchived = false,
        )
        fakeMegaChat.chatState.chatRooms[NOTE_TO_SELF_CHAT_ID] = StubMegaChatRoom(
            chatId = NOTE_TO_SELF_CHAT_ID,
            title = NOTE_TO_SELF_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_MODERATOR,
            isGroup = false,
            isNoteToSelf = true,
            isActive = true,
            isArchived = false,
        )
        fakeApi.stub(MegaApiGateway::getContacts) { listOf(contact) }
        fakeApi.stub(MegaApiGateway::getContact) { contact }
        fakeMegaChat.stub(
            MegaChatApiGateway::getUserFullNameFromCache,
            matcher = { it.getOrNull(0) == PEER_HANDLE },
        ) { CONTACT_NAME }
        fakeApi.stubRequest(
            MegaApiGateway::getUserAlias,
            error = StubMegaError(MegaError.API_ENOENT),
        )
        // The attach request echoes the sent message; the app reads its temporary id.
        fakeMegaChat.stubChatRequest(
            MegaChatApiGateway::attachNode,
            request = StubMegaChatRequest(
                type = MegaChatRequest.TYPE_ATTACH_NODE_MESSAGE,
                megaChatMessage = StubMegaChatMessage(tempId = FORWARDED_TEMP_ID),
            ),
        )
        // The PDF viewer streams a remote file through the local HTTP server.
        fakeApi.stub(MegaApiGateway::httpServerGetLocalLink) { PDF_STREAM_URL }
    }

    /**
     * The files sit in a folder of their own, not in the Cloud Drive root, so that importing them
     * to the root finds no name collision.
     */
    private fun seedSharedFiles() {
        val rootHandle = fakeApi.nodeTree.rootNode.handle
        fakeApi.nodeTree.addNode(
            StubMegaNode(
                handle = FILES_FOLDER_HANDLE,
                name = FILES_FOLDER_NAME,
                parentHandle = rootHandle,
                isFolder = true,
                owner = fakeApi.account.myUserHandle,
            ),
            parentHandle = rootHandle,
        )
        val now = System.currentTimeMillis() / 1000
        seedSharedFile(OTHER_MSG_ID, OTHER_HANDLE, OTHER_NAME, now - 3 * MESSAGE_GAP_SECONDS)
        seedSharedFile(TEXT_MSG_ID, TEXT_HANDLE, TEXT_NAME, now - 2 * MESSAGE_GAP_SECONDS)
        seedSharedFile(PDF_MSG_ID, PDF_HANDLE, PDF_NAME, now - MESSAGE_GAP_SECONDS)
        seedSharedFile(
            NOTE_TO_SELF_MSG_ID,
            NOTE_TO_SELF_HANDLE,
            NOTE_TO_SELF_FILE_NAME,
            now - MESSAGE_GAP_SECONDS,
            chatId = NOTE_TO_SELF_CHAT_ID,
        )
    }

    private fun seedSharedFile(
        msgId: Long,
        handle: Long,
        name: String,
        timestamp: Long,
        chatId: Long = CHAT_ID,
    ) {
        val node = StubMegaNode(
            handle = handle,
            name = name,
            parentHandle = FILES_FOLDER_HANDLE,
            isFolder = false,
            size = FILE_SIZE,
            modificationTime = timestamp,
            owner = fakeApi.account.myUserHandle,
        )
        fakeApi.nodeTree.addNode(node, parentHandle = FILES_FOLDER_HANDLE)
        fakeMegaChat.chatState.addNodeHistoryMessage(
            chatId,
            StubMegaChatMessage(
                msgId = msgId,
                userHandle = fakeMegaChat.chatState.myUserHandle,
                type = MegaChatMessage.TYPE_NODE_ATTACHMENT,
                status = MegaChatMessage.STATUS_DELIVERED,
                timestamp = timestamp,
                isDeletable = true,
                megaNodeList = StubMegaNodeList(listOf(node)),
            ),
        )
    }

    // endregion

    // region navigation

    private fun openContactInfo() {
        val intent = Intent(targetContext, ContactInfoComposeActivity::class.java)
            .putExtra(Constants.HANDLE, CHAT_ID)
        scenario = ActivityScenario.launch<ContactInfoComposeActivity>(intent)
        awaitObject(By.text(CONTACT_EMAIL), LAUNCH_TIMEOUT, "contact-info-loaded")
    }

    private fun openSharedFiles() {
        openContactInfo()
        scrollToText(sharedFilesRowText())
        clickText(sharedFilesRowText(), "shared-files-row")
        awaitObject(By.res(SHARED_FILES_SCREEN_TAG), LAUNCH_TIMEOUT, "shared-files-screen")
        awaitObject(By.res(rowTag(PDF_MSG_ID)), LOAD_TIMEOUT, "shared-files-loaded")
    }

    private fun openLegacyContactInfo() {
        val intent = Intent(targetContext, ContactInfoActivity::class.java)
            .putExtra(Constants.HANDLE, CHAT_ID)
        scenario = ActivityScenario.launch<ContactInfoActivity>(intent)
        scrollToText(legacySharedFilesRowText())
        awaitObject(By.text(legacySharedFilesRowText()), LAUNCH_TIMEOUT, "legacy-contact-info-loaded")
    }

    private fun openNoteToSelfChatInfo() {
        val intent = Intent(targetContext, ChatInfoActivity::class.java)
            .putExtra(ChatNavKey.LEGACY_CHAT_ID, NOTE_TO_SELF_CHAT_ID)
        scenario = ActivityScenario.launch<ChatInfoActivity>(intent)
        scrollToText(filesRowText())
        awaitObject(By.text(filesRowText()), LAUNCH_TIMEOUT, "chat-info-loaded")
    }

    // endregion

    // region strings

    private fun filesRowText() = targetContext.getString(R.string.general_files)

    private fun legacySharedFilesRowText() =
        targetContext.getString(R.string.title_chat_shared_files_info)

    private fun sharedFilesRowText() =
        targetContext.getString(sharedR.string.contact_info_shared_files)

    private fun saveToDeviceText() =
        targetContext.getString(sharedR.string.general_save_to_device)

    private fun forwardText() = targetContext.getString(sharedR.string.forward_menu_item)

    private fun addToCloudText() = targetContext.getString(sharedR.string.add_to_cloud)

    private fun removeText() = targetContext.getString(sharedR.string.general_remove)

    private fun saveText() = targetContext.getString(sharedR.string.general_action_save)

    private fun viewText() = targetContext.getString(sharedR.string.general_view_button)

    private fun removeConfirmationText() = targetContext.resources.getQuantityString(
        sharedR.plurals.chat_shared_files_remove_confirmation, 1, 1,
    )

    private fun forwardedText() = targetContext.resources.getQuantityString(
        sharedR.plurals.messages_forwarded_success_plural, 1,
    )

    private fun importedText() = targetContext.resources.getQuantityString(
        sharedR.plurals.copy_node_general_snackbar_success, 1, 1,
    )

    // endregion

    // region UiAutomator helpers

    private fun rowTag(messageId: Long) = "$SHARED_FILE_ROW_TAG_PREFIX$messageId"

    private fun click(selector: BySelector, name: String) {
        awaitObject(selector, LOAD_TIMEOUT, name)
        device.findObject(selector).click()
    }

    private fun clickText(text: String, name: String) = click(By.text(text), name)

    private fun scrollToText(text: String) {
        if (device.hasObject(By.text(text))) return
        runCatching {
            UiScrollable(UiSelector().scrollable(true))
                .apply { setMaxSearchSwipes(MAX_SCROLL_SWIPES) }
                .scrollTextIntoView(text)
        }
    }

    private fun awaitObject(selector: BySelector, timeout: Long, name: String) {
        if (device.wait(Until.hasObject(selector), timeout)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${timeout}ms waiting for $name ($selector); hierarchy in logcat tag UiDump",
        )
    }

    private fun awaitGone(selector: BySelector, name: String) {
        if (device.wait(Until.gone(selector), LOAD_TIMEOUT)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for $name ($selector) to be gone; " +
                    "hierarchy in logcat tag UiDump",
        )
    }

    /**
     * Gateway commands are dispatched from a coroutine, so their invocations are not recorded
     * synchronously after the UI action that triggers them.
     */
    private fun <T> awaitInvocations(name: String, supplier: () -> List<T>): List<T> {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        while (SystemClock.uptimeMillis() < deadline) {
            val matches = supplier()
            if (matches.isNotEmpty()) return matches
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for an invocation of $name; " +
                    "recorded api=${fakeApi.invocations.map { it.methodName }} " +
                    "chat=${fakeMegaChat.invocations.map { it.methodName }}",
        )
    }

    private fun awaitIntended(
        name: String,
        vararg matchers: org.hamcrest.Matcher<Intent>,
    ) {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        var lastError: AssertionError? = null
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                matchers.forEach { Intents.intended(it) }
                return
            } catch (e: AssertionError) {
                lastError = e
                Thread.sleep(POLL_INTERVAL_MS)
            }
        }
        throw AssertionError("Expected intent for $name not observed", lastError)
    }

    private inline fun <reified T : Activity> awaitCurrentActivity(name: String) {
        val deadline = SystemClock.uptimeMillis() + LOAD_TIMEOUT
        while (SystemClock.uptimeMillis() < deadline) {
            if (activityLifecycleHandler.getCurrentActivity() is T) return
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError(
            "Timed out after ${LOAD_TIMEOUT}ms waiting for $name: current activity is " +
                    "${activityLifecycleHandler.getCurrentActivity()}, expected ${T::class.java.name}",
        )
    }

    private fun dumpHierarchy(name: String) {
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        stream.toString("UTF-8").chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
    }

    // endregion

    private companion object {
        const val LAUNCH_TIMEOUT = 60_000L
        const val LOAD_TIMEOUT = 30_000L
        const val POLL_INTERVAL_MS = 100L
        const val MAX_SCROLL_SWIPES = 10

        const val CHAT_ID = 1_301L
        const val TARGET_CHAT_ID = 1_302L
        const val PEER_HANDLE = 2_402L
        const val CONTACT_NAME = "shf contact"
        const val CONTACT_EMAIL = "shfcontact@mega.nz"
        const val TARGET_CHAT_TITLE = "shf target group"

        const val FILES_FOLDER_HANDLE = 600L
        const val FILES_FOLDER_NAME = "shf files"
        const val PDF_MSG_ID = 501L
        const val TEXT_MSG_ID = 502L
        const val OTHER_MSG_ID = 503L
        const val PDF_HANDLE = 601L
        const val TEXT_HANDLE = 602L
        const val OTHER_HANDLE = 603L
        const val PDF_NAME = "report.pdf"
        const val TEXT_NAME = "notes.txt"
        const val OTHER_NAME = "data.bin"
        const val FILE_SIZE = 1_024L
        const val MESSAGE_GAP_SECONDS = 600L
        const val FORWARDED_TEMP_ID = 7_001L
        const val PDF_STREAM_URL = "http://127.0.0.1:4443/report.pdf"

        const val NOTE_TO_SELF_CHAT_ID = 1_303L
        const val NOTE_TO_SELF_TITLE = "shf note to self"
        const val NOTE_TO_SELF_MSG_ID = 504L
        const val NOTE_TO_SELF_HANDLE = 604L
        const val NOTE_TO_SELF_FILE_NAME = "memo.bin"

        /** Mirrors SHARED_FILES_SCREEN_TAG and sharedFileRowTag of the shared files screen. */
        const val SHARED_FILES_SCREEN_TAG = "shared_files_screen:screen"
        const val SHARED_FILE_ROW_TAG_PREFIX = "shared_files_screen:row_"

        /** Mirrors CHAT_TEXT_FIELD_TEXT_TAG of the chat input toolbar. */
        const val CHAT_TEXT_FIELD_TAG = "chat_text_field"

        const val NODE_ATTACHMENT_HISTORY_ACTIVITY =
            "mega.privacy.android.app.main.megachat.NodeAttachmentHistoryActivity"
    }
}
