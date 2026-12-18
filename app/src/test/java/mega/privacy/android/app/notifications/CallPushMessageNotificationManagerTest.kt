package mega.privacy.android.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.meeting.CallNotificationIntentService
import mega.privacy.android.app.meeting.activity.MeetingActivity
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.usecase.call.StartIncomingCallAlertUseCase
import mega.privacy.android.domain.usecase.call.StopIncomingCallAlertUseCase
import nz.mega.sdk.MegaApiJava
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class CallPushMessageNotificationManagerTest {

    private lateinit var underTest: CallPushMessageNotificationManager

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val notificationManagerCompat = mock<NotificationManagerCompat>()
    private val startIncomingCallAlertUseCase = mock<StartIncomingCallAlertUseCase>()
    private val stopIncomingCallAlertUseCase = mock<StopIncomingCallAlertUseCase>()
    private val callStyleNotificationFactory = mock<CallStyleNotificationFactory>()
    private val callStyleNotification = Notification()

    @Before
    fun setUp() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        whenever(
            callStyleNotificationFactory.createIncomingCallNotification(
                channelId = any(),
                callerName = any(),
                callerAvatar = anyOrNull(),
                answerIntent = any(),
                declineIntent = any(),
                fullScreenIntent = any(),
                contentIntent = any(),
                deleteIntent = anyOrNull(),
            )
        ).thenReturn(callStyleNotification)
        underTest = CallPushMessageNotificationManager(
            notificationManagerCompat = notificationManagerCompat,
            startIncomingCallAlertUseCase = startIncomingCallAlertUseCase,
            stopIncomingCallAlertUseCase = stopIncomingCallAlertUseCase,
            callStyleNotificationFactory = callStyleNotificationFactory,
        )
    }

    @Test
    fun `test that show opens the ringing screen to answer and dismisses to decline when the chat is not known`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            withBase64HandleStubbed { underTest.show(context, CHAT_ID) }

            val (answerIntent, declineIntent) = captureCallStyleActions()
            assertThat(shadowOf(answerIntent).isActivityIntent).isTrue()
            assertThat(shadowOf(answerIntent).savedIntent.action)
                .isEqualTo(MeetingActivity.MEETING_ACTION_RINGING)
            assertThat(shadowOf(declineIntent).savedIntent.action)
                .isEqualTo(CallNotificationIntentService.DISMISS)
            verify(notificationManagerCompat).notify(any(), eq(callStyleNotification))
        }

    @Test
    fun `test that show shows the custom notification when the call style is not used`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(false)

            withBase64HandleStubbed { underTest.show(context, CHAT_ID) }

            verifyCustomNotificationShown()
        }

    @SuppressLint("MissingPermission")
    @Test
    fun `test that update answers and declines the call when the one-to-one chat is known`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            withBase64HandleStubbed { underTest.update(context, chatRoom(isGroup = false)) }

            val (answerIntent, declineIntent) = captureCallStyleActions()
            assertThat(shadowOf(answerIntent).savedIntent.action)
                .isEqualTo(CallNotificationIntentService.ANSWER)
            assertThat(shadowOf(declineIntent).savedIntent.action)
                .isEqualTo(CallNotificationIntentService.DECLINE)
            verify(notificationManagerCompat).notify(any(), eq(callStyleNotification))
        }

    @SuppressLint("MissingPermission")
    @Test
    fun `test that update ignores the call to decline when the group chat is known`() = runTest {
        whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

        withBase64HandleStubbed { underTest.update(context, chatRoom(isGroup = true)) }

        val (_, declineIntent) = captureCallStyleActions()
        assertThat(shadowOf(declineIntent).savedIntent.action)
            .isEqualTo(CallNotificationIntentService.IGNORE)
    }

    @SuppressLint("MissingPermission")
    @Test
    fun `test that update shows the custom notification when the call style is not used`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(false)

            withBase64HandleStubbed { underTest.update(context, chatRoom(isGroup = false)) }

            verifyCustomNotificationShown()
        }

    @SuppressLint("MissingPermission")
    @Test
    fun `test that remove cancels the notification that update posted when show was not called`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            withBase64HandleStubbed {
                underTest.update(context, chatRoom(isGroup = false))
                underTest.remove(CHAT_ID)
            }

            val notificationId = argumentCaptor<Int>()
            verify(notificationManagerCompat).notify(notificationId.capture(), any<Notification>())
            verify(notificationManagerCompat).cancel(notificationId.firstValue)
            verify(stopIncomingCallAlertUseCase).invoke(CHAT_ID)
        }

    @Test
    fun `test that hide cancels only the notification of the given chat when two calls were shown`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            withBase64HandleStubbed {
                underTest.show(context, CHAT_ID)
                underTest.show(context, OTHER_CHAT_ID)
                underTest.hide(CHAT_ID)
            }

            val notificationIds = argumentCaptor<Int>()
            verify(notificationManagerCompat, times(2))
                .notify(notificationIds.capture(), any<Notification>())
            verify(notificationManagerCompat).cancel(notificationIds.firstValue)
            verify(notificationManagerCompat, never()).cancel(notificationIds.secondValue)
        }

    private fun captureCallStyleActions(): Pair<PendingIntent, PendingIntent> {
        val answerIntent = argumentCaptor<PendingIntent>()
        val declineIntent = argumentCaptor<PendingIntent>()
        verify(callStyleNotificationFactory).createIncomingCallNotification(
            channelId = any(),
            callerName = any(),
            callerAvatar = anyOrNull(),
            answerIntent = answerIntent.capture(),
            declineIntent = declineIntent.capture(),
            fullScreenIntent = any(),
            contentIntent = any(),
            deleteIntent = anyOrNull(),
        )
        return answerIntent.firstValue to declineIntent.firstValue
    }

    private fun verifyCustomNotificationShown() {
        verify(callStyleNotificationFactory, never()).createIncomingCallNotification(
            channelId = any(),
            callerName = any(),
            callerAvatar = anyOrNull(),
            answerIntent = any(),
            declineIntent = any(),
            fullScreenIntent = any(),
            contentIntent = any(),
            deleteIntent = anyOrNull(),
        )
        verify(notificationManagerCompat).notify(any(), argThat<Notification> {
            this !== callStyleNotification
        })
    }

    private fun chatRoom(isGroup: Boolean) = mock<ChatRoom> {
        on { chatId } doReturn CHAT_ID
        on { title } doReturn CHAT_TITLE
        on { this.isGroup } doReturn isGroup
        on { isMeeting } doReturn false
    }

    private inline fun withBase64HandleStubbed(block: () -> Unit) {
        mockStatic(MegaApiJava::class.java).use { mocked ->
            mocked.`when`<String> { MegaApiJava.userHandleToBase64(any()) }
                .thenAnswer { (it.arguments[0] as Long).toString() }
            block()
        }
    }

    private companion object {
        const val CHAT_ID = 123L
        const val OTHER_CHAT_ID = 456L
        const val CHAT_TITLE = "Chat"
    }
}
