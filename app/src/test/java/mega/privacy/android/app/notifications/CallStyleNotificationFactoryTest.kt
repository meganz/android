package mega.privacy.android.app.notifications

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.call.IsSystemCallIntegrationEnabledUseCase
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class CallStyleNotificationFactoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val isSystemCallIntegrationEnabledUseCase =
        mock<IsSystemCallIntegrationEnabledUseCase>()
    private val underTest = CallStyleNotificationFactory(
        context = context,
        isSystemCallIntegrationEnabledUseCase = isSystemCallIntegrationEnabledUseCase,
    )

    private val answerIntent = createPendingIntent(1)
    private val declineIntent = createPendingIntent(2)
    private val fullScreenIntent = createPendingIntent(3)
    private val contentIntent = createPendingIntent(4)
    private val deleteIntent = createPendingIntent(5)
    private val hangUpIntent = createPendingIntent(6)

    @Test
    fun `test that shouldUseCallStyle returns true when the system call integration is enabled`() =
        runTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenReturn(true)

            assertThat(underTest.shouldUseCallStyle()).isTrue()
        }

    @Test
    fun `test that shouldUseCallStyle returns false when the system call integration is disabled`() =
        runTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenReturn(false)

            assertThat(underTest.shouldUseCallStyle()).isFalse()
        }

    @Test
    fun `test that shouldUseCallStyle returns false when the system call integration check fails`() =
        runTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenThrow(RuntimeException())

            assertThat(underTest.shouldUseCallStyle()).isFalse()
        }

    @Test
    fun `test that createIncomingCallNotification creates an incoming call style notification`() {
        val notification = createIncomingCallNotification()

        assertThat(notification.extras.getString(Notification.EXTRA_TEMPLATE))
            .isEqualTo(Notification.CallStyle::class.java.name)
        assertThat(notification.extras.getInt(NotificationCompat.EXTRA_CALL_TYPE))
            .isEqualTo(NotificationCompat.CallStyle.CALL_TYPE_INCOMING)
        assertThat(notification.category).isEqualTo(NotificationCompat.CATEGORY_CALL)
        assertThat(notification.channelId).isEqualTo(CHANNEL_ID)
    }

    @Test
    fun `test that createIncomingCallNotification sets the answer and decline actions`() {
        val notification = createIncomingCallNotification()

        assertThat(notification.getPendingIntentExtra(Notification.EXTRA_ANSWER_INTENT))
            .isEqualTo(answerIntent)
        assertThat(notification.getPendingIntentExtra(Notification.EXTRA_DECLINE_INTENT))
            .isEqualTo(declineIntent)
    }

    @Test
    fun `test that createIncomingCallNotification requests the full-screen intent`() {
        val notification = createIncomingCallNotification()

        assertThat(notification.fullScreenIntent).isEqualTo(fullScreenIntent)
        assertThat(notification.contentIntent).isEqualTo(contentIntent)
        assertThat(notification.deleteIntent).isEqualTo(deleteIntent)
    }

    @Test
    fun `test that createIncomingCallNotification sets the caller name and avatar`() {
        val notification = createIncomingCallNotification(
            callerAvatar = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        )

        val caller = notification.extras.getParcelable(
            Notification.EXTRA_CALL_PERSON,
            android.app.Person::class.java
        )
        assertThat(caller?.name).isEqualTo(CALLER_NAME)
        assertThat(caller?.icon).isNotNull()
    }

    @Test
    fun `test that createIncomingCallNotification sets no avatar when the avatar is null`() {
        val notification = createIncomingCallNotification(callerAvatar = null)

        val caller = notification.extras.getParcelable(
            Notification.EXTRA_CALL_PERSON,
            android.app.Person::class.java
        )
        assertThat(caller?.name).isEqualTo(CALLER_NAME)
        assertThat(caller?.icon).isNull()
    }

    @Test
    fun `test that createOngoingCallNotification creates an ongoing call style notification`() {
        val notification = createOngoingCallNotification()

        assertThat(notification.extras.getString(Notification.EXTRA_TEMPLATE))
            .isEqualTo(Notification.CallStyle::class.java.name)
        assertThat(notification.extras.getInt(NotificationCompat.EXTRA_CALL_TYPE))
            .isEqualTo(NotificationCompat.CallStyle.CALL_TYPE_ONGOING)
        assertThat(notification.category).isEqualTo(NotificationCompat.CATEGORY_CALL)
        assertThat(notification.channelId).isEqualTo(CHANNEL_ID)
        assertThat(notification.flags and Notification.FLAG_ONGOING_EVENT).isNotEqualTo(0)
    }

    @Test
    fun `test that createOngoingCallNotification sets the hang up action and the content intent`() {
        val notification = createOngoingCallNotification()

        assertThat(notification.getPendingIntentExtra(Notification.EXTRA_HANG_UP_INTENT))
            .isEqualTo(hangUpIntent)
        assertThat(notification.contentIntent).isEqualTo(contentIntent)
        assertThat(notification.fullScreenIntent).isNull()
    }

    private fun createIncomingCallNotification(callerAvatar: Bitmap? = null) =
        underTest.createIncomingCallNotification(
            channelId = CHANNEL_ID,
            callerName = CALLER_NAME,
            callerAvatar = callerAvatar,
            answerIntent = answerIntent,
            declineIntent = declineIntent,
            fullScreenIntent = fullScreenIntent,
            contentIntent = contentIntent,
            deleteIntent = deleteIntent,
        )

    private fun createOngoingCallNotification() =
        underTest.createOngoingCallNotification(
            channelId = CHANNEL_ID,
            callerName = CALLER_NAME,
            callerAvatar = null,
            hangUpIntent = hangUpIntent,
            contentIntent = contentIntent,
        )

    private fun Notification.getPendingIntentExtra(key: String) =
        extras.getParcelable(key, PendingIntent::class.java)

    private fun createPendingIntent(requestCode: Int) = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent("action$requestCode"),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val CHANNEL_ID = "channel"
        const val CALLER_NAME = "Caller"
    }
}
