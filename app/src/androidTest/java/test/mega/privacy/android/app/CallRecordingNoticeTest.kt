package mega.privacy.android.app

import android.Manifest
import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import mega.privacy.android.app.boot.TestAppBoot
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.meeting.activity.MeetingActivity
import mega.privacy.android.data.gateway.api.MegaChatApiGateway
import mega.privacy.android.data.model.meeting.ChatCallUpdate
import mega.privacy.android.data.test.gateway.FakeMegaChatApiGateway
import mega.privacy.android.data.test.stub.StubMegaChatCall
import mega.privacy.android.data.test.stub.StubMegaChatRoom
import mega.privacy.android.data.test.stub.StubMegaHandleList
import mega.privacy.android.domain.usecase.account.GetSpecificAccountDetailUseCase
import mega.privacy.android.domain.usecase.login.SaveAccountCredentialsUseCase
import nz.mega.sdk.MegaChatCall
import nz.mega.sdk.MegaChatRoom
import nz.mega.sdk.MegaChatSession
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import timber.log.Timber
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Full-app instrumented test for the call recording notices shown in [MeetingActivity].
 *
 * Runs the whole app against the `:data-test` fake SDK: an in-progress group meeting is stubbed
 * on [FakeMegaChatApiGateway] and [MeetingActivity] is opened on it with the in-meeting action.
 * A peer session update that the SDK sends when the host starts and stops recording is emitted
 * through [FakeMegaChatApiGateway.emitChatCallUpdate], so the production path from the session
 * update to the in-meeting snackbar runs unchanged. The session is a Mockito mock because
 * `:data-test` has no `MegaChatSession` stub. The UI is driven with UiAutomator and the snackbar
 * is matched by its rendered text.
 *
 * The recording consent dialog that opens when recording starts is accepted before the started
 * notice is checked, because UiAutomator cannot see the meeting window while the dialog is open.
 */
@HiltAndroidTest
class CallRecordingNoticeTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var fakeMegaChat: FakeMegaChatApiGateway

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

    @Before
    fun setUp() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        hiltRule.inject()

        listOf(
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.BLUETOOTH_CONNECT,
        ).forEach {
            instrumentation.uiAutomation.grantRuntimePermission(targetContext.packageName, it)
        }

        TestAppBoot.runCoreInitializers()

        (targetContext.applicationContext as Application)
            .registerActivityLifecycleCallbacks(activityLifecycleHandler)

        fakeMegaChat.resetToDefaults()
        fakeMegaChat.chatState.chatRooms[CHAT_ID] = StubMegaChatRoom(
            chatId = CHAT_ID,
            title = MEETING_TITLE,
            ownPrivilege = MegaChatRoom.PRIV_STANDARD,
            peers = listOf(HOST_HANDLE to MegaChatRoom.PRIV_MODERATOR),
            isGroup = true,
            isPublic = true,
            isMeeting = true,
        )
        fakeMegaChat.stub(
            MegaChatApiGateway::getChatCalls,
            matcher = { it.firstOrNull() == MegaChatCall.CALL_STATUS_IN_PROGRESS },
        ) { StubMegaHandleList(listOf(CHAT_ID)) }
        fakeMegaChat.stub(
            MegaChatApiGateway::getChatCall,
            matcher = { it.firstOrNull() == CHAT_ID },
        ) {
            StubMegaChatCall(
                callId = CALL_ID,
                chatId = CHAT_ID,
                status = MegaChatCall.CALL_STATUS_IN_PROGRESS,
                peeridParticipants = StubMegaHandleList(listOf(HOST_HANDLE)),
                numParticipants = 2,
            )
        }
        fakeMegaChat.stub(
            MegaChatApiGateway::getUserFullNameFromCache,
            matcher = { it.firstOrNull() == HOST_HANDLE },
        ) { HOST_NAME }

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
        fakeMegaChat.resetToDefaults()
    }

    @Test
    fun testThatStoppedRecordingNoticeShowsWhenHostStopsRecording() {
        scenario = ActivityScenario.launch<MeetingActivity>(
            MeetingActivity.getIntentOngoingCall(targetContext, CHAT_ID)
        )
        awaitObject(By.text(MEETING_TITLE), LOAD_TIMEOUT, "meeting-title")

        emitRecordingStartedUntilConsentRequested()
        device.findObject(By.res(CONSENT_DIALOG_CONFIRM_TAG)).click()
        awaitObject(By.text(noticeText(STARTED_RES)), NOTICE_TIMEOUT, "started-recording-snackbar")

        emitHostRecordingSession(isRecording = false)
        awaitObject(By.text(noticeText(STOPPED_RES)), NOTICE_TIMEOUT, "stopped-recording-snackbar")
    }

    /**
     * Sends the start event again until the recording consent dialog shows, because the session
     * update flow does not replay, and an event emitted before the recording monitor of the
     * meeting screen starts to collect is lost.
     */
    private fun emitRecordingStartedUntilConsentRequested() {
        repeat(EMIT_ATTEMPTS) {
            emitHostRecordingSession(isRecording = true)
            if (device.wait(Until.hasObject(By.res(CONSENT_DIALOG_CONFIRM_TAG)), EMIT_INTERVAL)) {
                return
            }
        }
        awaitObject(By.res(CONSENT_DIALOG_CONFIRM_TAG), EMIT_INTERVAL, "recording-consent-dialog")
    }

    private fun emitHostRecordingSession(isRecording: Boolean) {
        val session = mock<MegaChatSession> {
            on { peerid } doReturn HOST_HANDLE
            on { clientid } doReturn HOST_CLIENT_ID
            on { status } doReturn MegaChatSession.SESSION_STATUS_IN_PROGRESS
            on { changes } doReturn MegaChatSession.CHANGE_TYPE_SESSION_ON_RECORDING
            on { hasChanged(MegaChatSession.CHANGE_TYPE_SESSION_ON_RECORDING) } doReturn true
            on { this.isRecording } doReturn isRecording
        }
        runBlocking {
            fakeMegaChat.emitChatCallUpdate(
                ChatCallUpdate.OnChatSessionUpdate(CHAT_ID, CALL_ID, session)
            )
        }
    }

    private fun noticeText(resId: Int) = targetContext.getString(resId, HOST_NAME)

    private fun dumpHierarchy(name: String) {
        val stream = ByteArrayOutputStream()
        device.dumpWindowHierarchy(stream)
        stream.toString("UTF-8").chunked(3000).forEachIndexed { index, chunk ->
            Log.d("UiDump", "[$name#$index] $chunk")
        }
    }

    private fun awaitObject(selector: BySelector, timeout: Long, name: String) {
        if (device.wait(Until.hasObject(selector), timeout)) return
        dumpHierarchy(name)
        throw AssertionError(
            "Timed out after ${timeout}ms waiting for $name ($selector); hierarchy in logcat tag UiDump"
        )
    }

    private companion object {
        const val LOAD_TIMEOUT = 30_000L
        const val NOTICE_TIMEOUT = 3_000L
        const val EMIT_INTERVAL = 2_000L
        const val EMIT_ATTEMPTS = 10
        const val CONSENT_DIALOG_CONFIRM_TAG = "mega_alert_dialog:button_confirm"
        const val CHAT_ID = 123L
        const val CALL_ID = 456L
        const val HOST_HANDLE = 789L
        const val HOST_CLIENT_ID = 10L
        const val HOST_NAME = "Alice Host"
        const val MEETING_TITLE = "Team meeting"
        val STARTED_RES = R.string.meetings_call_recording_started_snackbar_message
        val STOPPED_RES = R.string.meetings_call_recording_stopped_snackbar_message
    }
}
