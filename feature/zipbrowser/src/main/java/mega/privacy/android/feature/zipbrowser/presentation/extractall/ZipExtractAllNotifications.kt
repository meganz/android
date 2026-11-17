package mega.privacy.android.feature.zipbrowser.presentation.extractall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The notifications of a background extraction: progress with a Cancel action while the extraction
 * runs, and the result when the extraction ends and no browser is on screen to show it.
 *
 * They share the download channel, which is where the user already looks for files arriving on the
 * device and has already decided how loud it should be.
 */
class ZipExtractAllNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val notificationManager: NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        val manager = notificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)
                    .apply {
                        setShowBadge(false)
                        setSound(null, null)
                    }
            )
        }
    }

    fun progress(
        workId: UUID,
        request: ZipExtractAllRequest,
        completed: Int,
        total: Int,
        fraction: Float,
    ): Notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(iconPackR.drawable.ic_stat_notify)
        .setContentTitle(
            context.getString(
                sharedR.string.zip_browser_extract_all_progress_title,
                request.archiveName,
            )
        )
        .apply {
            if (total > 0) {
                setContentText(
                    ZipExtractAllMessages.progressText(
                        context.resources, request.destination, completed, total,
                    )
                )
                setProgress(PROGRESS_MAX, (fraction * PROGRESS_MAX).toInt(), false)
            } else {
                setProgress(0, 0, true)
            }
        }
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setContentIntent(openAppIntent())
        .addAction(
            0,
            context.getString(sharedR.string.general_dialog_cancel_button),
            WorkManager.getInstance(context).createCancelPendingIntent(workId),
        )
        .build()

    fun updateProgress(workId: UUID, notification: Notification) {
        runCatching { notificationManager?.notify(notificationId(workId), notification) }
            .onFailure { Timber.w(it, "Could not update the extraction progress") }
    }

    /**
     * @param workId the extraction's work, so that each result has its own notification
     */
    fun showResult(result: ZipExtractAllResult, workId: UUID) {
        val resources = context.resources
        val archiveName = result.request.archiveName
        val (title, text) = when (val outcome = result.outcome) {
            is ZipExtractAllOutcome.Finished -> if (outcome.hasFailures) {
                ZipExtractAllMessages.failedTitle(resources, outcome) to
                        ZipExtractAllMessages.failedBody(resources, result.request.destination, outcome)
            } else {
                context.getString(sharedR.string.zip_browser_extract_all_done_title, archiveName) to
                        ZipExtractAllMessages.doneText(resources, result, outcome.succeededCount)
            }

            is ZipExtractAllOutcome.Stopped ->
                context.getString(sharedR.string.zip_browser_extract_all_stopped_title, archiveName) to
                        ZipExtractAllMessages.stoppedText(resources, outcome.reason)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(iconPackR.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        runCatching {
            notificationManager?.notify(
                RESULT_NOTIFICATION_TAG,
                notificationId(workId),
                notification,
            )
        }.onFailure { Timber.w(it, "Could not tell the user how the extraction went") }
    }

    private fun openAppIntent(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

    companion object {
        /**
         * The app's download channel, created by the app at start; created here too in case the
         * worker runs first.
         */
        private const val CHANNEL_ID = "DownloadServiceNotification"
        private const val CHANNEL_NAME = "MEGA Download"
        private const val PROGRESS_MAX = 1000
        private const val RESULT_NOTIFICATION_TAG = "zip_extract_all_result"

        /**
         * Each extraction has its own progress and result notification, so that two extractions do
         * not replace each other's progress, Cancel action or result. The result notification has
         * a tag, so it does not replace the progress notification with the same id. The id must not
         * be 0, because a foreground service cannot use 0 as its notification id.
         */
        fun notificationId(workId: UUID): Int = workId.hashCode().takeIf { it != 0 } ?: 1
    }
}
