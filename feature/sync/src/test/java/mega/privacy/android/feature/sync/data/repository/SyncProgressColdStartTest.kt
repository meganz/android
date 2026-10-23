package mega.privacy.android.feature.sync.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.backup.SyncErrorMapper
import mega.privacy.android.data.model.GlobalUpdate
import mega.privacy.android.feature.sync.data.gateway.SyncGateway
import mega.privacy.android.feature.sync.data.gateway.SyncStatsCacheGateway
import mega.privacy.android.feature.sync.data.mapper.progress.SyncRunStateMapper
import mega.privacy.android.feature.sync.data.mapper.progress.SyncStatsSampleMapper
import mega.privacy.android.feature.sync.data.mapper.progress.SyncWorkStateMapper
import mega.privacy.android.feature.sync.data.mapper.progress.mockMegaSync
import mega.privacy.android.feature.sync.data.mapper.progress.mockMegaSyncList
import mega.privacy.android.feature.sync.data.model.MegaSyncListenerEvent
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.usecase.progress.AdvanceSyncProgressEpisodeUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.ApplySyncTransferCompletionsUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GetSyncProgressPhaseUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.GetSyncTransferStoreProgressUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncTransferStoreUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.RunSyncRunSnapshotUseCase
import nz.mega.sdk.MegaEvent
import nz.mega.sdk.MegaSync
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

/**
 * Runs a cold start through the real repository, run use case and phase, with the SDK loading a
 * paused sync only after the seed read, as recorded on a device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressColdStartTest {

    private val syncGateway = mock<SyncGateway>()
    private val megaApiGateway = mock<MegaApiGateway>()
    private val syncStatsCacheGateway = mock<SyncStatsCacheGateway>()
    private val monitorSyncTransferStoreUseCase = mock<MonitorSyncTransferStoreUseCase>()

    private lateinit var syncUpdates: MutableSharedFlow<MegaSyncListenerEvent>
    private lateinit var globalUpdates: MutableSharedFlow<GlobalUpdate>
    private var now = 0L

    private val suspended = MegaSync.SyncRunningState.RUNSTATE_SUSPENDED.swigValue()

    @BeforeEach
    fun resetMocks() {
        reset(syncGateway, megaApiGateway, syncStatsCacheGateway)
        reset(monitorSyncTransferStoreUseCase)
        whenever(monitorSyncTransferStoreUseCase())
            .thenReturn(MutableStateFlow(SyncTransferStoreState.NotSeeded))
        syncUpdates = MutableSharedFlow(extraBufferCapacity = 64)
        globalUpdates = MutableSharedFlow(extraBufferCapacity = 64)
        now = 0L
        whenever(syncGateway.syncUpdate).thenReturn(syncUpdates)
        whenever(megaApiGateway.globalUpdates).thenReturn(globalUpdates)
        whenever(syncStatsCacheGateway.getAllSyncStats()).thenReturn(emptyList())
    }

    @Test
    fun `test that a cold start while every sync is paused publishes the paused sync once the syncs are restored`() =
        runTest {
            val beforeLoad = mockMegaSyncList()
            val afterLoad = mockMegaSyncList(mockMegaSync(PAUSED_ID, suspended))
            syncGateway.stub {
                onBlocking { getFolderPairs() }.thenReturn(beforeLoad, afterLoad)
            }
            val repository = SyncProgressRepositoryImpl(
                syncGateway = syncGateway,
                megaApiGateway = megaApiGateway,
                syncStatsCacheGateway = syncStatsCacheGateway,
                syncWorkStateMapper = SyncWorkStateMapper(SyncRunStateMapper(), SyncErrorMapper()),
                syncStatsSampleMapper = SyncStatsSampleMapper(),
                currentTimeProvider = { now },
                ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            )
            val runSyncRunSnapshot = RunSyncRunSnapshotUseCase(
                syncProgressRepository = repository,
                advanceSyncProgressEpisodeUseCase = AdvanceSyncProgressEpisodeUseCase(),
                monitorSyncTransferStoreUseCase = monitorSyncTransferStoreUseCase,
                getSyncTransferStoreProgressUseCase = GetSyncTransferStoreProgressUseCase(),
                applySyncTransferCompletionsUseCase = ApplySyncTransferCompletionsUseCase(),
                currentTimeProvider = { now },
            )
            val published = mutableListOf<SyncRunSnapshot>()
            backgroundScope.launch { MonitorSyncRunSnapshotUseCase(repository)().toList(published) }
            runCurrent()

            backgroundScope.launch { runSyncRunSnapshot() }
            runCurrent()
            now = 271L
            globalUpdates.emit(restored())
            runCurrent()

            val seededSyncs = published.map { snapshot ->
                snapshot.isSeeded to snapshot.syncs.map { it.syncId to it.runState }
            }
            assertThat(seededSyncs)
                .containsExactly(
                    false to emptyList<Pair<Long, SyncRunState>>(),
                    true to emptyList<Pair<Long, SyncRunState>>(),
                    true to listOf(PAUSED_ID to SyncRunState.Suspended),
                )
                .inOrder()
            assertThat(GetSyncProgressPhaseUseCase()(published.last(), null, 271L).phase)
                .isEqualTo(SyncProgressPhase.Paused(SyncPauseCause.User))
        }

    private fun restored() = GlobalUpdate.OnEvent(
        mock<MegaEvent> { on { type } doReturn MegaEvent.EVENT_SYNCS_RESTORED }
    )

    companion object {
        private const val PAUSED_ID = -3379080672914143295L
    }
}
