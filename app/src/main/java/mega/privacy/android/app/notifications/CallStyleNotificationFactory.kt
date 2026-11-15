package mega.privacy.android.app.notifications

import mega.privacy.android.icon.pack.R as iconPackR
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import mega.privacy.android.app.R
import mega.privacy.android.domain.usecase.call.IsSystemCallIntegrationEnabledUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Creates the call notifications that use [NotificationCompat.CallStyle]. The callers use these
 * notifications only when [shouldUseCallStyle] returns true.
 */
class CallStyleNotificationFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val isSystemCallIntegrationEnabledUseCase: IsSystemCallIntegrationEnabledUseCase,
) {

    /**
     * Returns true if the call notifications must use [NotificationCompat.CallStyle], that is when
     * the system call integration is enabled. A failed check returns false, so that the caller
     * shows the custom view notification.
     */
    suspend fun shouldUseCallStyle(): Boolean = try {
        isSystemCallIntegrationEnabledUseCase()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to check the system call integration")
        false
    }

    /**
     * Creates an incoming call notification.
     *
     * The notification always requests [fullScreenIntent]. On API 34 and above, the system removes
     * the full-screen intent and shows a heads-up notification if the user did not grant the
     * full-screen intent permission. The request must stay, because the system rejects a
     * [NotificationCompat.CallStyle] notification that has no full-screen intent and is not for a
     * foreground service.
     *
     * @param channelId The notification channel ID.
     * @param callerName The name that the notification shows for the caller.
     * @param callerAvatar The avatar of the caller, or null to show no avatar.
     * @param answerIntent The [PendingIntent] that answers the call.
     * @param declineIntent The [PendingIntent] that declines or ignores the call.
     * @param fullScreenIntent The [PendingIntent] that opens the ringing screen.
     * @param contentIntent The [PendingIntent] for a tap on the notification.
     * @param deleteIntent The [PendingIntent] for a dismissed notification, or null.
     */
    fun createIncomingCallNotification(
        channelId: String,
        callerName: String,
        callerAvatar: Bitmap?,
        answerIntent: PendingIntent,
        declineIntent: PendingIntent,
        fullScreenIntent: PendingIntent,
        contentIntent: PendingIntent,
        deleteIntent: PendingIntent?,
    ): Notification = createBuilder(channelId)
        .setStyle(
            NotificationCompat.CallStyle.forIncomingCall(
                createPerson(callerName, callerAvatar),
                declineIntent,
                answerIntent,
            )
        )
        .setContentIntent(contentIntent)
        .setFullScreenIntent(fullScreenIntent, true)
        .setDeleteIntent(deleteIntent)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setOnlyAlertOnce(true)
        .setAutoCancel(false)
        .build()

    /**
     * Creates an ongoing call notification for the foreground call service.
     *
     * @param channelId The notification channel ID.
     * @param callerName The name that the notification shows for the call.
     * @param callerAvatar The avatar of the call, or null to show no avatar.
     * @param hangUpIntent The [PendingIntent] that hangs up the call.
     * @param contentIntent The [PendingIntent] for a tap on the notification, or null.
     */
    fun createOngoingCallNotification(
        channelId: String,
        callerName: String,
        callerAvatar: Bitmap?,
        hangUpIntent: PendingIntent,
        contentIntent: PendingIntent?,
    ): Notification = createBuilder(channelId)
        .setStyle(
            NotificationCompat.CallStyle.forOngoingCall(
                createPerson(callerName, callerAvatar),
                hangUpIntent,
            )
        )
        .setContentIntent(contentIntent)
        .setOngoing(true)
        .setAutoCancel(false)
        .build()

    private fun createBuilder(channelId: String) =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconPackR.drawable.ic_stat_notify)
            .setColor(ContextCompat.getColor(context, R.color.red_600_red_300))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setShowWhen(true)

    private fun createPerson(name: String, avatar: Bitmap?) = Person.Builder()
        .setName(name)
        .setImportant(true)
        .apply { avatar?.let { setIcon(IconCompat.createWithBitmap(it)) } }
        .build()
}
