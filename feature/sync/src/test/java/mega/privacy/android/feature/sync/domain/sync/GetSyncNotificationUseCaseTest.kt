package mega.privacy.android.feature.sync.domain.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.NotificationDetails
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationMessage
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.repository.SyncNotificationRepository
import mega.privacy.android.feature.sync.domain.usecase.notifcation.GetSyncNotificationUseCase
import mega.privacy.android.feature.sync.ui.notification.SyncNotificationManager
import mega.privacy.android.shared.resources.R as sharedResR
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito.reset
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncNotificationUseCaseTest {

    private lateinit var underTest: GetSyncNotificationUseCase

    private val syncNotificationRepository: SyncNotificationRepository = mock()
    private val syncNotificationManager: SyncNotificationManager = mock()

    @BeforeAll
    fun setUp() {
        underTest = GetSyncNotificationUseCase(
            syncNotificationRepository = syncNotificationRepository,
            syncNotificationManager = syncNotificationManager,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            syncNotificationRepository,
            syncNotificationManager,
        )
    }

    @Test
    fun `test that use case returns null when no sync set up`() = runTest {
        val isBatteryLow = false
        val isUserOnWifi = true
        val isSyncOnlyByWifi = true
        val syncs = emptyList<FolderPair>()
        val stalledIssues = emptyList<StalledIssue>()
        val isCharging = true
        val isSyncOnlyWhenCharging = false

        whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
            .thenReturn(emptyList())

        val result = underTest(
            isBatteryLow,
            isUserOnWifi,
            isSyncOnlyByWifi,
            syncs,
            stalledIssues,
            isCharging,
            isSyncOnlyWhenCharging
        )

        assertThat(result).isEqualTo(null)
    }

    @Test
    fun `test that use case returns sync notification when battery is low and notification was not shown`() =
        runTest {
            val isBatteryLow = true
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs = listOf(mock<FolderPair> { on { syncError } doReturn mock() })
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            val notification: SyncNotificationMessage = mock()
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.BATTERY_LOW)).thenReturn(
                emptyList()
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(syncNotificationRepository.getBatteryLowNotification()).thenReturn(notification)

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isEqualTo(notification)
        }

    @Test
    fun `test that use case returns null when battery is low and notification was shown`() =
        runTest {
            val isBatteryLow = true
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs = listOf(mock<FolderPair>())
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.BATTERY_LOW)).thenReturn(
                listOf(mock())
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(SyncNotificationType.BATTERY_LOW)
            ).thenReturn(listOf(1234))

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isNull()
        }

    @Test
    fun `test that use case returns sync notification when user is not on wifi and notification was not shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = false
            val isSyncOnlyByWifi = true
            val syncs = listOf(mock<FolderPair> { on { syncError } doReturn mock() })
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            val notification: SyncNotificationMessage = mock()
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.NOT_CONNECTED_TO_WIFI)).thenReturn(
                emptyList()
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(syncNotificationRepository.getUserNotOnWifiNotification()).thenReturn(
                notification
            )

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isEqualTo(notification)
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
        }

    @Test
    fun `test that use case returns null when user is not on wifi and notification was not shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = false
            val isSyncOnlyByWifi = true
            val syncs = listOf(mock<FolderPair>())
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.NOT_CONNECTED_TO_WIFI)).thenReturn(
                listOf(mock())
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(listOf(1234))

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
            assertThat(result).isNull()
        }

    @Test
    fun `test that use case returns sync notification when sync errors are present and notification was not shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs = listOf(
                folderPair(id = 1, path = "path", syncError = SyncError.ACTIVE_SYNC_SAME_PATH)
            )
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            val notification: SyncNotificationMessage = mock()
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR)).thenReturn(
                emptyList()
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(syncNotificationRepository.getSyncErrorsNotification(syncs)).thenReturn(
                notification
            )

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isEqualTo(notification)
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.NOT_CONNECTED_TO_WIFI
            )
        }

    @Test
    fun `test that use case returns null when sync errors are present and notification was shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs = listOf(
                FolderPair(
                    id = 1,
                    syncType = SyncType.TYPE_TWOWAY,
                    pairName = "pairName",
                    localFolderPath = "localPath",
                    remoteFolder = RemoteFolder(NodeId(123L), "remotePath"),
                    syncStatus = SyncStatus.SYNCED,
                    syncError = SyncError.ACTIVE_SYNC_SAME_PATH
                )
            )
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR)).thenReturn(
                listOf(
                    SyncNotificationMessage(
                        title = sharedResR.string.general_sync_notification_generic_error_title,
                        text = sharedResR.string.general_sync_notification_generic_error_text,
                        syncNotificationType = SyncNotificationType.ERROR,
                        notificationDetails = NotificationDetails(
                            "localPath",
                            SyncError.ACTIVE_SYNC_SAME_PATH.ordinal
                        )
                    )
                )
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(SyncNotificationType.ERROR)
            ).thenReturn(listOf(1234))

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.NOT_CONNECTED_TO_WIFI
            )
            assertThat(result).isEqualTo(null)
        }

    @Test
    fun `test that use case returns sync notification when sync stalled issues are present and notification was not shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs =
                listOf(mock<FolderPair> { on { syncError } doReturn SyncError.NO_SYNC_ERROR })
            val stalledIssues = listOf(mock<StalledIssue>())
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            val notification: SyncNotificationMessage = mock()
            whenever(
                syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.STALLED_ISSUE)
            ).thenReturn(emptyList())
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(syncNotificationRepository.getSyncStalledIssuesNotification(stalledIssues)).thenReturn(
                notification
            )

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isEqualTo(notification)
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.NOT_CONNECTED_TO_WIFI
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.ERROR
            )
        }

    @Test
    fun `test that use case returns null when sync stalled issues are present and notification was shown`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs = emptyList<FolderPair>()
            val stalledIssues = listOf(mock<StalledIssue>())
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            whenever(
                syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.STALLED_ISSUE)
            ).thenReturn(
                listOf(
                    SyncNotificationMessage(
                        title = sharedResR.string.general_sync_notification_stalled_issues_title,
                        text = sharedResR.string.general_sync_notification_stalled_issues_text,
                        syncNotificationType = SyncNotificationType.STALLED_ISSUE,
                        notificationDetails = NotificationDetails(
                            "localPath",
                            SyncError.NO_SYNC_ERROR.ordinal
                        )
                    )
                )
            )
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(SyncNotificationType.STALLED_ISSUE)
            ).thenReturn(listOf(1234))

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.BATTERY_LOW
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.NOT_CONNECTED_TO_WIFI
            )
            verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                SyncNotificationType.ERROR
            )
            assertThat(result).isEqualTo(null)
        }

    @Test
    fun `test that use case returns null when no sync issues are present`() = runTest {
        val isBatteryLow = false
        val isUserOnWifi = true
        val isSyncOnlyByWifi = true
        val syncs = emptyList<FolderPair>()
        val stalledIssues = emptyList<StalledIssue>()
        val isCharging = true
        val isSyncOnlyWhenCharging = false

        whenever(
            syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
        ).thenReturn(emptyList())

        val result = underTest(
            isBatteryLow,
            isUserOnWifi,
            isSyncOnlyByWifi,
            syncs,
            stalledIssues,
            isCharging,
            isSyncOnlyWhenCharging
        )

        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.BATTERY_LOW
        )
        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.NOT_CONNECTED_TO_WIFI
        )
        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.ERROR
        )
        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.STALLED_ISSUE
        )
        assertThat(result).isEqualTo(null)
    }

    @ParameterizedTest
    @EnumSource(SyncNotificationType::class)
    fun `test that use case dismisses notification when bad conditions are solved`(
        notificationType: SyncNotificationType,
    ) =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = true
            val syncs =
                listOf(mock<FolderPair> { on { syncError } doReturn SyncError.NO_SYNC_ERROR })
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = false
            val notificationId = 1234
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(notificationType))
                .thenReturn(listOf(mock()))
            whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
                .thenReturn(emptyList())
            whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(notificationType))
                .thenReturn(listOf(notificationId))

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isNull()
            if (notificationType != SyncNotificationType.CHANGE_SYNC_ROOT && notificationType != SyncNotificationType.NOT_CHARGING) {
                verify(syncNotificationManager).cancelNotification(notificationId)
                verify(syncNotificationRepository).deleteDisplayedNotificationByType(
                    notificationType
                )
            }
        }

    @Test
    fun `test that use case returns charging notification when device is not charging and sync only when charging is enabled`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = false
            val syncs =
                listOf(mock<FolderPair> { on { syncError } doReturn SyncError.NO_SYNC_ERROR })
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = false
            val isSyncOnlyWhenCharging = true
            val notification: SyncNotificationMessage = mock()

            whenever(
                syncNotificationRepository.getDisplayedNotificationsByType(any())
            ).thenReturn(emptyList())
            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())
            whenever(syncNotificationRepository.getDeviceIsNotChargingNotification()).thenReturn(
                notification
            )

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isEqualTo(notification)
        }

    @Test
    fun `test that use case returns null when device is charging and sync only when charging is enabled`() =
        runTest {
            val isBatteryLow = false
            val isUserOnWifi = true
            val isSyncOnlyByWifi = false
            val syncs =
                listOf(mock<FolderPair> { on { syncError } doReturn SyncError.NO_SYNC_ERROR })
            val stalledIssues = emptyList<StalledIssue>()
            val isCharging = true
            val isSyncOnlyWhenCharging = true

            whenever(
                syncNotificationRepository.getDisplayedNotificationsIdsByType(any())
            ).thenReturn(emptyList())

            val result = underTest(
                isBatteryLow,
                isUserOnWifi,
                isSyncOnlyByWifi,
                syncs,
                stalledIssues,
                isCharging,
                isSyncOnlyWhenCharging
            )

            assertThat(result).isNull()
        }

    @Test
    fun `test that use case clears displayed conflict when pending conflict is gone`() = runTest {
        val sync = mock<FolderPair> {
            on { syncError } doReturn SyncError.NO_SYNC_ERROR
        }
        val stalledIssue = mock<StalledIssue>()
        val notification: SyncNotificationMessage = mock()
        whenever(syncNotificationRepository.getPendingCrossDeviceConflictNotification())
            .thenReturn(null)
        whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
            .thenReturn(emptyList())
        whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.STALLED_ISSUE))
            .thenReturn(emptyList())
        whenever(syncNotificationRepository.getSyncStalledIssuesNotification(listOf(stalledIssue)))
            .thenReturn(notification)

        val result = underTest(
            isBatteryLow = false,
            isUserOnWifi = true,
            isSyncOnlyByWifi = false,
            syncs = listOf(sync),
            stalledIssues = listOf(stalledIssue),
            isCharging = true,
            isSyncOnlyWhenCharging = false,
        )

        assertThat(result).isEqualTo(notification)
        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.CROSS_DEVICE_CONFLICT
        )
    }

    @Test
    fun `test that use case deduplicates stalled issue by stable issue ID`() = runTest {
        val sync = mock<FolderPair> {
            on { syncError } doReturn SyncError.NO_SYNC_ERROR
        }
        val stalledIssue = mock<StalledIssue> {
            on { id } doReturn "issue-id"
            on { localPaths } doReturn listOf("new/path")
            on { nodeNames } doReturn listOf("new-name")
        }
        val displayedNotification = SyncNotificationMessage(
            title = sharedResR.string.general_sync_notification_stalled_issues_title,
            text = sharedResR.string.general_sync_notification_stalled_issues_text,
            syncNotificationType = SyncNotificationType.STALLED_ISSUE,
            notificationDetails = NotificationDetails(
                path = "old/path",
                errorCode = null,
                issueId = "issue-id",
            ),
        )
        whenever(syncNotificationRepository.getPendingCrossDeviceConflictNotification())
            .thenReturn(null)
        whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
            .thenReturn(emptyList())
        whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.STALLED_ISSUE))
            .thenReturn(listOf(displayedNotification))

        val result = underTest(
            isBatteryLow = false,
            isUserOnWifi = true,
            isSyncOnlyByWifi = false,
            syncs = listOf(sync),
            stalledIssues = listOf(stalledIssue),
            isCharging = true,
            isSyncOnlyWhenCharging = false,
        )

        assertThat(result).isNull()
        verifyBlocking(syncNotificationRepository, never()) {
            getSyncStalledIssuesNotification(any())
        }
    }

    @Test
    fun `test that use case clears obsolete not charging notification before showing sync error`() = runTest {
        val sync = FolderPair(
            id = 1,
            syncType = SyncType.TYPE_TWOWAY,
            pairName = "pair",
            localFolderPath = "path",
            remoteFolder = RemoteFolder(NodeId(1L), "remote"),
            syncStatus = SyncStatus.ERROR,
            syncError = SyncError.ACTIVE_SYNC_SAME_PATH,
        )
        val notification: SyncNotificationMessage = mock()
        whenever(syncNotificationRepository.getPendingCrossDeviceConflictNotification())
            .thenReturn(null)
        whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
            .thenReturn(emptyList())
        whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR))
            .thenReturn(emptyList())
        whenever(syncNotificationRepository.getSyncErrorsNotification(listOf(sync)))
            .thenReturn(notification)

        val result = underTest(
            isBatteryLow = false,
            isUserOnWifi = true,
            isSyncOnlyByWifi = false,
            syncs = listOf(sync),
            stalledIssues = emptyList(),
            isCharging = false,
            isSyncOnlyWhenCharging = false,
        )

        assertThat(result).isEqualTo(notification)
        verify(syncNotificationRepository).deleteDisplayedNotificationByType(
            SyncNotificationType.NOT_CHARGING
        )
    }

    @Test
    fun `test that invoke requests the error notification only for errored syncs when healthy syncs are present`() =
        runTest {
            val healthySync = folderPair(id = 1, path = "healthy", syncError = SyncError.NO_SYNC_ERROR)
            val erroredSync =
                folderPair(id = 2, path = "errored", syncError = SyncError.ACTIVE_SYNC_SAME_PATH)
            val notification: SyncNotificationMessage = mock()
            whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
                .thenReturn(emptyList())
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR))
                .thenReturn(emptyList())
            whenever(syncNotificationRepository.getSyncErrorsNotification(any()))
                .thenReturn(notification)

            val result = invokeWithSyncs(listOf(healthySync, erroredSync))

            assertThat(result).isEqualTo(notification)
            verify(syncNotificationRepository).getSyncErrorsNotification(listOf(erroredSync))
        }

    @Test
    fun `test that invoke returns null when the errored sync is already notified and other syncs are healthy`() =
        runTest {
            val healthySync = folderPair(id = 1, path = "healthy", syncError = SyncError.NO_SYNC_ERROR)
            val erroredSync =
                folderPair(id = 2, path = "errored", syncError = SyncError.ACTIVE_SYNC_SAME_PATH)
            whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
                .thenReturn(emptyList())
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR))
                .thenReturn(listOf(errorNotification(path = "errored")))

            val result = invokeWithSyncs(listOf(healthySync, erroredSync))

            assertThat(result).isNull()
            verifyBlocking(syncNotificationRepository, never()) {
                getSyncErrorsNotification(any())
            }
        }

    @Test
    fun `test that invoke requests a notification for a second errored sync when the first is already notified`() =
        runTest {
            val firstSync =
                folderPair(id = 1, path = "first", syncError = SyncError.ACTIVE_SYNC_SAME_PATH)
            val secondSync =
                folderPair(id = 2, path = "second", syncError = SyncError.ACTIVE_SYNC_SAME_PATH)
            val notification: SyncNotificationMessage = mock()
            whenever(syncNotificationRepository.getDisplayedNotificationsIdsByType(any()))
                .thenReturn(emptyList())
            whenever(syncNotificationRepository.getDisplayedNotificationsByType(SyncNotificationType.ERROR))
                .thenReturn(listOf(errorNotification(path = "first")))
            whenever(syncNotificationRepository.getSyncErrorsNotification(listOf(secondSync)))
                .thenReturn(notification)

            val result = invokeWithSyncs(listOf(firstSync, secondSync))

            assertThat(result).isEqualTo(notification)
        }

    private suspend fun invokeWithSyncs(syncs: List<FolderPair>) = underTest(
        isBatteryLow = false,
        isUserOnWifi = true,
        isSyncOnlyByWifi = false,
        syncs = syncs,
        stalledIssues = emptyList(),
        isCharging = true,
        isSyncOnlyWhenCharging = false,
    )

    private fun folderPair(id: Long, path: String, syncError: SyncError) = FolderPair(
        id = id,
        syncType = SyncType.TYPE_TWOWAY,
        pairName = "pair$id",
        localFolderPath = path,
        remoteFolder = RemoteFolder(NodeId(id), "remote$id"),
        syncStatus = SyncStatus.SYNCED,
        syncError = syncError,
    )

    private fun errorNotification(path: String) = SyncNotificationMessage(
        title = sharedResR.string.general_sync_notification_generic_error_title,
        text = sharedResR.string.general_sync_notification_generic_error_text,
        syncNotificationType = SyncNotificationType.ERROR,
        notificationDetails = NotificationDetails(
            path = path,
            errorCode = SyncError.ACTIVE_SYNC_SAME_PATH.ordinal,
        ),
    )
}
