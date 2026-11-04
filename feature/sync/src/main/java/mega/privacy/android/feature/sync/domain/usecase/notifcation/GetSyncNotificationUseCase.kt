package mega.privacy.android.feature.sync.domain.usecase.notifcation

import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationMessage
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.BATTERY_LOW
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.CROSS_DEVICE_CONFLICT
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.ERROR
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.NOT_CHARGING
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.NOT_CONNECTED_TO_WIFI
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType.STALLED_ISSUE
import mega.privacy.android.feature.sync.domain.repository.SyncNotificationRepository
import mega.privacy.android.feature.sync.ui.notification.SyncNotificationManager
import javax.inject.Inject

/**
 * Use case to get the sync notification message based on occurred stalled issues / errors.
 *
 */
class GetSyncNotificationUseCase @Inject constructor(
    private val syncNotificationRepository: SyncNotificationRepository,
    private val syncNotificationManager: SyncNotificationManager,
) {

    /**
     * Follow the business flow to decide if a sync notification should be displayed.
     * If the sync notification is not required, null is returned
     */
    suspend operator fun invoke(
        isBatteryLow: Boolean,
        isUserOnWifi: Boolean,
        isSyncOnlyByWifi: Boolean,
        syncs: List<FolderPair>,
        stalledIssues: List<StalledIssue>,
        isCharging: Boolean,
        isSyncOnlyWhenCharging: Boolean,
    ): SyncNotificationMessage? {
        val isNetworkConstraintRespected = (isSyncOnlyByWifi && isUserOnWifi) || !isSyncOnlyByWifi
        val pendingCrossDeviceConflict = getCrossDeviceConflictNotification()

        return when {
            syncs.isEmpty() -> {
                resetAllNotifications()
                null
            }

            isCharging.not() && isSyncOnlyWhenCharging -> {
                resetBatteryLowNotification()
                resetNetworkConstraintNotification()
                resetStaleCrossDeviceConflictNotification(pendingCrossDeviceConflict)
                getDeviceIsNotChargingNotification()
            }

            isBatteryLow -> {
                resetDeviceNotChargingNotification()
                resetNetworkConstraintNotification()
                resetStaleCrossDeviceConflictNotification(pendingCrossDeviceConflict)
                getBatteryLowNotification()
            }

            !isNetworkConstraintRespected -> {
                resetDeviceNotChargingNotification()
                resetBatteryLowNotification()
                resetStaleCrossDeviceConflictNotification(pendingCrossDeviceConflict)
                getNetworkConstraintNotification()
            }

            syncs.any { it.syncError != SyncError.NO_SYNC_ERROR } -> {
                resetDeviceNotChargingNotification()
                resetBatteryLowNotification()
                resetNetworkConstraintNotification()
                resetStaleCrossDeviceConflictNotification(pendingCrossDeviceConflict)
                getSyncErrorsNotification(syncs.filter { it.hasError })
            }

            pendingCrossDeviceConflict != null -> {
                resetDeviceNotChargingNotification()
                resetBatteryLowNotification()
                resetNetworkConstraintNotification()
                resetSyncErrorsNotification()
                pendingCrossDeviceConflict
            }

            stalledIssues.isNotEmpty() -> {
                resetDeviceNotChargingNotification()
                resetBatteryLowNotification()
                resetNetworkConstraintNotification()
                resetSyncErrorsNotification()
                resetStaleCrossDeviceConflictNotification(pendingCrossDeviceConflict)
                getStalledIssuesNotification(stalledIssues)
            }

            else -> {
                resetAllNotifications()
                null
            }
        }
    }

    private suspend fun resetAllNotifications() {
        resetBatteryLowNotification()
        resetDeviceNotChargingNotification()
        resetNetworkConstraintNotification()
        resetSyncErrorsNotification()
        resetSyncStalledIssuesNotification()
        resetCrossDeviceConflictNotification()
    }

    private suspend fun resetBatteryLowNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(BATTERY_LOW)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(BATTERY_LOW)
    }

    private suspend fun resetDeviceNotChargingNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(NOT_CHARGING)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(NOT_CHARGING)
    }

    private suspend fun resetNetworkConstraintNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(NOT_CONNECTED_TO_WIFI)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(NOT_CONNECTED_TO_WIFI)
    }

    private suspend fun resetSyncErrorsNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(ERROR)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(ERROR)
    }

    private suspend fun resetSyncStalledIssuesNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(STALLED_ISSUE)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(STALLED_ISSUE)
    }

    private suspend fun resetCrossDeviceConflictNotification() {
        syncNotificationRepository.getDisplayedNotificationsIdsByType(CROSS_DEVICE_CONFLICT)
            .forEach { notificationId ->
                syncNotificationManager.cancelNotification(notificationId = notificationId)
            }
        syncNotificationRepository.deleteDisplayedNotificationByType(CROSS_DEVICE_CONFLICT)
    }

    private suspend fun resetStaleCrossDeviceConflictNotification(
        pendingCrossDeviceConflict: SyncNotificationMessage?,
    ) {
        if (pendingCrossDeviceConflict == null) {
            resetCrossDeviceConflictNotification()
        }
    }

    private suspend fun getBatteryLowNotification(): SyncNotificationMessage? =
        if (syncNotificationRepository.getDisplayedNotificationsByType(BATTERY_LOW).isEmpty()) {
            syncNotificationRepository.getBatteryLowNotification()
        } else {
            null
        }

    private suspend fun getDeviceIsNotChargingNotification(): SyncNotificationMessage? =
        if (syncNotificationRepository.getDisplayedNotificationsByType(NOT_CHARGING).isEmpty()) {
            syncNotificationRepository.getDeviceIsNotChargingNotification()
        } else {
            null
        }

    private suspend fun getNetworkConstraintNotification(): SyncNotificationMessage? =
        if (syncNotificationRepository.getDisplayedNotificationsByType(NOT_CONNECTED_TO_WIFI)
                .isEmpty()
        ) {
            syncNotificationRepository.getUserNotOnWifiNotification()
        } else {
            null
        }

    private suspend fun getSyncErrorsNotification(syncs: List<FolderPair>): SyncNotificationMessage? {
        val shownSyncErrors = syncNotificationRepository.getDisplayedNotificationsByType(ERROR)
        val newSyncErrors = syncs.filter { sync ->
            shownSyncErrors.none {
                it.notificationDetails.path.equals(
                    sync.localFolderPath, ignoreCase = true
                )
            }
        }
        return if (newSyncErrors.isNotEmpty()) {
            syncNotificationRepository.getSyncErrorsNotification(newSyncErrors)
        } else {
            null
        }
    }

    private suspend fun getStalledIssuesNotification(stalledIssues: List<StalledIssue>): SyncNotificationMessage? {
        val shownStalledIssues =
            syncNotificationRepository.getDisplayedNotificationsByType(STALLED_ISSUE)
        val newStalledIssues = stalledIssues.filter { stalledIssue ->
            shownStalledIssues.none { shownStalledIssue ->
                val shownIssueId = shownStalledIssue.notificationDetails.issueId
                if (shownIssueId != null) {
                    shownIssueId == stalledIssue.id
                } else {
                    shownStalledIssue.notificationDetails.path.equals(
                        stalledIssue.localPaths.firstOrNull(),
                        ignoreCase = true
                    ) || shownStalledIssue.notificationDetails.path.equals(
                        stalledIssue.nodeNames.firstOrNull(),
                        ignoreCase = true
                    )
                }
            }
        }
        return if (newStalledIssues.isNotEmpty()) {
            syncNotificationRepository.getSyncStalledIssuesNotification(newStalledIssues)
        } else {
            null
        }
    }

    private suspend fun getCrossDeviceConflictNotification(): SyncNotificationMessage? =
        syncNotificationRepository.getPendingCrossDeviceConflictNotification()
}
