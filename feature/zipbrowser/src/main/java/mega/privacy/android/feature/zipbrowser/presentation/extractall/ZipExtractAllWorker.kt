package mega.privacy.android.feature.zipbrowser.presentation.extractall

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import timber.log.Timber

/**
 * Extracts a whole archive in the background, so the user can leave the zip browser while it runs.
 *
 * It runs in the foreground with a progress notification whose Cancel action cancels the work, and
 * once it is over it tells the browser on screen how it went, or posts a notification when there is
 * no browser on screen to do so.
 */
@HiltWorker
class ZipExtractAllWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val zipExtractAllRunner: ZipExtractAllRunner,
    private val zipExtractAllCoordinator: ZipExtractAllCoordinator,
    private val zipExtractAllNotifications: ZipExtractAllNotifications,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val request = inputData.toRequest() ?: return Result.failure()
        val password = zipExtractAllCoordinator.takePassword(id.toString())

        zipExtractAllNotifications.ensureChannel()
        runCatching { setForeground(foregroundInfo(request, completed = 0, total = 0, 0f)) }
            .onFailure { Timber.w(it, "Could not extract in the foreground") }

        var lastUpdate = 0L
        val result = try {
            zipExtractAllRunner(request, password) { progress ->
                val now = SystemClock.elapsedRealtime()
                val isLast = progress.filesCompleted == progress.filesTotal
                if (isLast || now - lastUpdate >= PROGRESS_INTERVAL_MILLIS) {
                    lastUpdate = now
                    zipExtractAllNotifications.updateProgress(
                        workId = id,
                        notification = zipExtractAllNotifications.progress(
                            workId = id,
                            request = request,
                            completed = progress.filesCompleted,
                            total = progress.filesTotal,
                            fraction = progress.fraction,
                        )
                    )
                }
            }
        } finally {
            password?.fill('\u0000')
        }

        if (!zipExtractAllCoordinator.deliver(result)) {
            zipExtractAllNotifications.showResult(result, id)
        }
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val request = inputData.toRequest()
            ?: ZipExtractAllRequest("", "", ZipExtractAllDestination.Device(""))
        return foregroundInfo(request, completed = 0, total = 0, 0f)
    }

    // The app manifest declares WorkManager's foreground service with the dataSync type.
    @SuppressLint("SpecifyForegroundServiceType")
    private fun foregroundInfo(
        request: ZipExtractAllRequest,
        completed: Int,
        total: Int,
        fraction: Float,
    ): ForegroundInfo {
        val notification =
            zipExtractAllNotifications.progress(id, request, completed, total, fraction)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                ZipExtractAllNotifications.notificationId(id),
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(ZipExtractAllNotifications.notificationId(id), notification)
        }
    }

    companion object {
        const val TAG = "zip_extract_all"
        private const val KEY_ARCHIVE_PATH = "archive_path"
        private const val KEY_ARCHIVE_NAME = "archive_name"
        private const val KEY_DEVICE_URI = "device_uri"
        private const val KEY_CLOUD_FOLDER_ID = "cloud_folder_id"
        private const val PROGRESS_INTERVAL_MILLIS = 500L

        /**
         * The request as work input. The password is not part of it, because WorkManager writes the
         * work input to its database.
         */
        fun inputDataOf(request: ZipExtractAllRequest): Data = workDataOf(
            KEY_ARCHIVE_PATH to request.archivePath,
            KEY_ARCHIVE_NAME to request.archiveName,
            KEY_DEVICE_URI to (request.destination as? ZipExtractAllDestination.Device)?.uri,
            KEY_CLOUD_FOLDER_ID to
                    (request.destination as? ZipExtractAllDestination.CloudDrive)?.folderId?.longValue,
        )

        internal fun Data.toRequest(): ZipExtractAllRequest? {
            val archivePath = getString(KEY_ARCHIVE_PATH) ?: return null
            val archiveName = getString(KEY_ARCHIVE_NAME) ?: return null
            val destination = getString(KEY_DEVICE_URI)
                ?.let { ZipExtractAllDestination.Device(it) }
                ?: getLong(KEY_CLOUD_FOLDER_ID, -1L)
                    .takeIf { it != -1L }
                    ?.let { ZipExtractAllDestination.CloudDrive(NodeId(it)) }
                ?: return null
            return ZipExtractAllRequest(archivePath, archiveName, destination)
        }
    }
}
