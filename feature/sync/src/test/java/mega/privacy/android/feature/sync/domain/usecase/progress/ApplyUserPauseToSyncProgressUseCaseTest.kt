package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ApplyUserPauseToSyncProgressUseCaseTest {

    private lateinit var underTest: ApplyUserPauseToSyncProgressUseCase

    @BeforeAll
    fun setUp() {
        underTest = ApplyUserPauseToSyncProgressUseCase()
    }

    @ParameterizedTest
    @EnumSource(SyncPauseReason::class)
    fun `test that invoke replaces every condition pause cause of the status with the user cause when the user paused the sync`(
        reason: SyncPauseReason,
    ) {
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.Condition(reason)))

        val result = underTest(status = status, engine = null, isPausedByUser = true)

        assertThat(result.status)
            .isEqualTo(status.copy(phase = SyncProgressPhase.Paused(SyncPauseCause.User)))
    }

    @Test
    fun `test that invoke keeps the condition pause cause of the status when the user did not pause the sync`() {
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)))

        val result = underTest(status = status, engine = null, isPausedByUser = false)

        assertThat(result.status).isEqualTo(status)
    }

    @Test
    fun `test that invoke keeps the storage over quota cause of the status when the user paused the sync`() {
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.StorageOverQuota))

        val result = underTest(status = status, engine = null, isPausedByUser = true)

        assertThat(result.status).isEqualTo(status)
    }

    @Test
    fun `test that invoke keeps the user cause of the status when the user paused the sync`() {
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.User))

        val result = underTest(status = status, engine = null, isPausedByUser = true)

        assertThat(result.status).isEqualTo(status)
    }

    @Test
    fun `test that invoke keeps a status that is not paused when the user paused the sync`() {
        val status = statusOf(SyncProgressPhase.Transferring)

        val result = underTest(status = status, engine = null, isPausedByUser = true)

        assertThat(result.status).isEqualTo(status)
    }

    @Test
    fun `test that invoke replaces the condition pause cause of the engine state with the user cause when the user paused the sync`() {
        val condition = SyncPauseCause.Condition(SyncPauseReason.LowBattery)
        val engine = enginePausedBy(condition)

        val result = underTest(
            status = statusOf(SyncProgressPhase.Paused(condition)),
            engine = engine,
            isPausedByUser = true,
        )

        assertThat(result.engine).isEqualTo(
            engine.copy(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User))
            )
        )
    }

    @Test
    fun `test that invoke keeps the condition pause cause of the engine state when the user did not pause the sync`() {
        val condition = SyncPauseCause.Condition(SyncPauseReason.LowBattery)
        val engine = enginePausedBy(condition)

        val result = underTest(
            status = statusOf(SyncProgressPhase.Paused(condition)),
            engine = engine,
            isPausedByUser = false,
        )

        assertThat(result.engine).isEqualTo(engine)
    }

    @Test
    fun `test that invoke keeps the storage over quota cause of the engine state when the user paused the sync`() {
        val engine = enginePausedBy(SyncPauseCause.StorageOverQuota)

        val result = underTest(
            status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.StorageOverQuota)),
            engine = engine,
            isPausedByUser = true,
        )

        assertThat(result.engine).isEqualTo(engine)
    }

    @Test
    fun `test that invoke keeps the transfers paused cause of the engine state when the user paused the sync`() {
        val engine = engineOf(SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused))

        val result = underTest(
            status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.User)),
            engine = engine,
            isPausedByUser = true,
        )

        assertThat(result.engine).isEqualTo(engine)
    }

    @Test
    fun `test that invoke keeps an engine state that is not paused when the user paused the sync`() {
        val offline = engineOf(SyncEngineStatus.Offline)
        val busy = engineOf(SyncEngineStatus.Busy(SyncEngineWork.Syncing))
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)))

        val offlineResult = underTest(status = status, engine = offline, isPausedByUser = true)
        val busyResult = underTest(status = status, engine = busy, isPausedByUser = true)

        assertThat(offlineResult.engine).isEqualTo(offline)
        assertThat(busyResult.engine).isEqualTo(busy)
    }

    @Test
    fun `test that invoke returns no engine state when the engine state is not known yet`() {
        val status = statusOf(SyncProgressPhase.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi)))

        val pausedResult = underTest(status = status, engine = null, isPausedByUser = true)
        val notPausedResult = underTest(status = status, engine = null, isPausedByUser = false)

        assertThat(pausedResult.engine).isNull()
        assertThat(notPausedResult.engine).isNull()
    }

    private fun statusOf(phase: SyncProgressPhase) = SyncProgressStatus(
        isSeeded = true,
        phase = phase,
        progress = SyncEpisodeProgress(
            episodeId = 4,
            processedItems = 5,
            pendingItems = 3,
            interruptedItems = 7,
            fraction = 0.4f,
        ),
    )

    private fun engineOf(status: SyncEngineStatus) = SyncEngineState(
        status = status,
        busyWork = SyncEngineWork.Syncing,
        issueCount = 2,
        disabledSyncCount = 1,
        reevaluateAtMillis = 9_000L,
    )

    private fun enginePausedBy(cause: SyncPauseCause) =
        engineOf(SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(cause)))
}
