package mega.privacy.android.feature.sync.domain.usecase.notification

import app.cash.turbine.test
import com.google.common.truth.Truth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.usecase.environment.MonitorBatteryInfoUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsOnWifiNetworkUseCase
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.SyncNotificationType
import mega.privacy.android.feature.sync.domain.usecase.notifcation.GetSyncNotificationTypeUseCase
import mega.privacy.android.feature.sync.domain.usecase.notifcation.MonitorSyncNotificationTypeUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncStalledIssuesUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncByChargingUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorSyncByWiFiUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MonitorSyncNotificationTypeUseCaseTest {

    private val monitorSyncStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase = mock()
    private val monitorSyncsUseCase: MonitorSyncsUseCase = mock()
    private val monitorBatteryInfoUseCase: MonitorBatteryInfoUseCase = mock()
    private val monitorSyncByWiFiUseCase: MonitorSyncByWiFiUseCase = mock()
    private val monitorIsOnWifiNetworkUseCase: MonitorIsOnWifiNetworkUseCase = mock()
    private val getSyncNotificationTypeUseCase: GetSyncNotificationTypeUseCase = mock()
    private val monitorSyncByChargingUseCase: MonitorSyncByChargingUseCase = mock()

    private val underTest = MonitorSyncNotificationTypeUseCase(
        monitorSyncStalledIssuesUseCase = monitorSyncStalledIssuesUseCase,
        monitorSyncsUseCase = monitorSyncsUseCase,
        monitorBatteryInfoUseCase = monitorBatteryInfoUseCase,
        monitorSyncByWiFiUseCase = monitorSyncByWiFiUseCase,
        monitorIsOnWifiNetworkUseCase = monitorIsOnWifiNetworkUseCase,
        getSyncNotificationTypeUseCase = getSyncNotificationTypeUseCase,
        monitorSyncByChargingUseCase = monitorSyncByChargingUseCase
    )

    private val stalledIssues = listOf<StalledIssue>()
    private val syncs = listOf<FolderPair>()

    @AfterEach
    fun resetMocks() {
        reset(
            monitorSyncStalledIssuesUseCase,
            monitorSyncsUseCase,
            monitorBatteryInfoUseCase,
            monitorSyncByWiFiUseCase,
            monitorIsOnWifiNetworkUseCase,
            getSyncNotificationTypeUseCase,
            monitorSyncByChargingUseCase,
        )
    }

    @Test
    fun `test that invoke returns the notification type from getSyncNotificationTypeUseCase`() =
        runTest {
            stubFlows(syncByWifi = false, isOnWifiFlow = flowOf(true))
            stubNotificationType(
                isUserOnWifi = true,
                isSyncOnlyByWifi = false,
                notificationType = null,
            )

            underTest().test {
                Truth.assertThat(awaitItem()).isNull()
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits not connected to wifi when the wifi flow changes from true to false`() =
        runTest {
            val isOnWifiFlow = MutableStateFlow(true)
            stubFlows(syncByWifi = true, isOnWifiFlow = isOnWifiFlow)
            stubNotificationType(
                isUserOnWifi = true,
                isSyncOnlyByWifi = true,
                notificationType = null,
            )
            stubNotificationType(
                isUserOnWifi = false,
                isSyncOnlyByWifi = true,
                notificationType = SyncNotificationType.NOT_CONNECTED_TO_WIFI,
            )

            underTest().test {
                Truth.assertThat(awaitItem()).isNull()
                isOnWifiFlow.value = false
                Truth.assertThat(awaitItem())
                    .isEqualTo(SyncNotificationType.NOT_CONNECTED_TO_WIFI)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun stubFlows(syncByWifi: Boolean, isOnWifiFlow: Flow<Boolean>) {
        whenever(monitorSyncStalledIssuesUseCase()).thenReturn(flowOf(stalledIssues))
        whenever(monitorSyncsUseCase()).thenReturn(flowOf(syncs))
        whenever(monitorBatteryInfoUseCase())
            .thenReturn(flowOf(BatteryInfo(level = 50, isCharging = false)))
        whenever(monitorSyncByWiFiUseCase()).thenReturn(flowOf(syncByWifi))
        whenever(monitorIsOnWifiNetworkUseCase()).thenReturn(isOnWifiFlow)
        whenever(monitorSyncByChargingUseCase()).thenReturn(flowOf(false))
    }

    private fun stubNotificationType(
        isUserOnWifi: Boolean,
        isSyncOnlyByWifi: Boolean,
        notificationType: SyncNotificationType?,
    ) {
        whenever(
            getSyncNotificationTypeUseCase(
                isBatteryLow = false,
                isUserOnWifi = isUserOnWifi,
                isSyncOnlyByWifi = isSyncOnlyByWifi,
                syncs = syncs,
                isCharging = false,
                isSyncOnlyWhenCharging = false,
                stalledIssues = stalledIssues
            )
        ).thenReturn(notificationType)
    }
}
