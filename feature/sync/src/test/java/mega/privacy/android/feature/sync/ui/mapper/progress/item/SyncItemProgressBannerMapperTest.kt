package mega.privacy.android.feature.sync.ui.mapper.progress.item

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.usecase.progress.ApplyUserPauseToSyncProgressUseCase
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBannerMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SyncItemProgressBannerMapperTest {

    private lateinit var underTest: SyncItemProgressBannerMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncItemProgressBannerMapper(SyncProgressBannerMapper())
    }

    @Test
    fun `test that invoke returns the user pause banner when the syncs are paused by the user and nothing else blocks`() {
        assertThat(map(status = userPaused(), blockers = blockers()))
            .isEqualTo(SyncProgressBanner.PausedByUser)
    }

    @Test
    fun `test that invoke returns the user pause banner over the transfers paused banner when the syncs are paused by the user`() {
        assertThat(map(status = userPaused(), blockers = blockers(areTransfersPaused = true)))
            .isEqualTo(SyncProgressBanner.PausedByUser)
    }

    @Test
    fun `test that invoke returns the offline banner over the user pause banner when the syncs are paused by the user`() {
        assertThat(map(status = userPaused(), blockers = blockers(isOffline = true)))
            .isEqualTo(SyncProgressBanner.Offline)
    }

    @Test
    fun `test that invoke returns the storage over quota banner over the user pause banner when the syncs are paused by the user`() {
        assertThat(map(status = userPaused(), blockers = blockers(isStorageOverQuota = true)))
            .isEqualTo(SyncProgressBanner.StorageOverQuota)
    }

    @Test
    fun `test that invoke returns the transfer over quota banner over the user pause banner when the syncs are paused by the user`() {
        assertThat(map(status = userPaused(), blockers = blockers(isTransferOverQuota = true)))
            .isEqualTo(SyncProgressBanner.TransferOverQuota)
    }

    @Test
    fun `test that invoke returns the user pause banner over the condition pause banner when the user pause rule was applied`() {
        val condition = SyncPauseCause.Condition(SyncPauseReason.NoWifi)
        val applied = ApplyUserPauseToSyncProgressUseCase()(
            status = conditionPaused(SyncPauseReason.NoWifi),
            engine = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(condition))),
            isPausedByUser = true,
        )

        val result = map(status = applied.status, blockers = blockers(), engine = applied.engine)

        assertThat(result).isEqualTo(SyncProgressBanner.PausedByUser)
    }

    @Test
    fun `test that invoke returns the condition pause banner when a condition paused the syncs and the user did not pause them`() {
        assertThat(map(status = conditionPaused(SyncPauseReason.NoWifi), blockers = blockers()))
            .isEqualTo(SyncProgressBanner.Paused(SyncPauseReason.NoWifi))
    }

    @Test
    fun `test that invoke returns the transfers paused banner when all transfers are paused and the user did not pause the syncs`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring),
            blockers = blockers(areTransfersPaused = true),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.TransfersPaused)
    }

    @Test
    fun `test that invoke returns no banner when nothing blocks and the user did not pause the syncs`() {
        assertThat(map(status = status(phase = SyncProgressPhase.Transferring), blockers = blockers()))
            .isNull()
    }

    @Test
    fun `test that invoke returns no banner when the syncs are paused by the user and the engine state is not known yet`() {
        assertThat(map(status = userPaused(), engine = null)).isNull()
        assertThat(map(status = userPaused(), engine = engine(status = SyncEngineStatus.NotSeeded)))
            .isNull()
    }

    @Test
    fun `test that invoke returns no banner when the syncs are paused by the user and the status is not seeded`() {
        val result = map(
            status = status(isSeeded = false, phase = SyncProgressPhase.Paused(SyncPauseCause.User)),
        )

        assertThat(result).isNull()
    }

    private fun userPaused() =
        status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 10)

    private fun conditionPaused(reason: SyncPauseReason) = status(
        phase = SyncProgressPhase.Paused(SyncPauseCause.Condition(reason)),
        interrupted = 10,
    )

    private fun map(
        status: SyncProgressStatus = status(phase = SyncProgressPhase.Transferring),
        blockers: SyncProgressBlockers = blockers(),
        engine: SyncEngineState? = engine(
            status = SyncEngineStatus.Busy(SyncEngineWork.Transferring),
            busyWork = SyncEngineWork.Transferring,
        ),
        list: SyncTransferList? = list(),
        rowStates: Map<Int, SyncTransferRowState> = emptyMap(),
        isRetryingTransferOverQuota: Boolean = false,
    ): SyncProgressBanner? = underTest(
        status = status,
        blockers = blockers,
        engine = engine,
        list = list,
        rowStates = rowStates,
        isRetryingTransferOverQuota = isRetryingTransferOverQuota,
    )
}
