package mega.privacy.android.app.globalmanagement

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.notifications.CallStyleNotificationFactory
import mega.privacy.android.domain.usecase.call.StartIncomingCallAlertUseCase
import nz.mega.sdk.MegaChatCall
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doNothing
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric tests for [IncomingCallNotifier].
 *
 * Robolectric supplies a real application [Context] so the legacy static
 * `LegacyAudioPlayerService.pauseAudioPlayer` (which casts a system service to `ActivityManager`)
 * runs harmlessly. [IncomingCallNotifier.showNotification] and
 * [IncomingCallNotifier.showQueuedNotification] are stubbed because
 * `ChatAdvancedNotificationBuilder.newInstance` resolves a Hilt entry point at construction.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.P], manifest = Config.NONE)
class IncomingCallNotifierTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val startIncomingCallAlertUseCase = mock<StartIncomingCallAlertUseCase>()
    private val callStyleNotificationFactory = mock<CallStyleNotificationFactory>()

    private val underTest = spy(
        IncomingCallNotifier(
            context = context,
            startIncomingCallAlertUseCase = startIncomingCallAlertUseCase,
            callStyleNotificationFactory = callStyleNotificationFactory,
        )
    ).also {
        doNothing().whenever(it).showNotification(any(), any())
        doNothing().whenever(it).showQueuedNotification(any(), any())
    }

    private val incomingCall = mock<MegaChatCall> { on { chatid } doReturn CHAT_ID }

    @Test
    fun `test that invoke starts the alert for the chat and shows the notification`() = runTest {
        whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(false)

        underTest(incomingCall)

        verify(startIncomingCallAlertUseCase).invoke(CHAT_ID)
        verify(underTest).showNotification(incomingCall, false)
    }

    @Test
    fun `test that invoke starts the alert before showing the notification`() = runTest {
        whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(false)

        underTest(incomingCall)

        inOrder(startIncomingCallAlertUseCase, underTest) {
            verify(startIncomingCallAlertUseCase).invoke(CHAT_ID)
            verify(underTest).showNotification(incomingCall, false)
        }
    }

    @Test
    fun `test that invoke shows the call style notification when the call style is used`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            underTest(incomingCall)

            verify(underTest).showNotification(incomingCall, true)
        }

    @Test
    fun `test that showQueuedCallNotification shows the custom notification when the call style is not used`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(false)

            underTest.showQueuedCallNotification(CHAT_ID)

            verify(underTest).showQueuedNotification(CHAT_ID, false)
        }

    @Test
    fun `test that showQueuedCallNotification shows the call style notification when the call style is used`() =
        runTest {
            whenever(callStyleNotificationFactory.shouldUseCallStyle()).thenReturn(true)

            underTest.showQueuedCallNotification(CHAT_ID)

            verify(underTest).showQueuedNotification(CHAT_ID, true)
        }

    private companion object {
        const val CHAT_ID = 123L
    }
}
