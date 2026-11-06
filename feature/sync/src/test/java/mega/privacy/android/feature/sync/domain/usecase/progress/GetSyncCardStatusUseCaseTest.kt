package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncStatsSample
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncCardStatusUseCaseTest {

    private lateinit var underTest: GetSyncCardStatusUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetSyncCardStatusUseCase(GetSyncProgressPhaseUseCase())
    }

    @Test
    fun `test that invoke ranks stalled issues above updating`() {
        assertThat(invoke(running(pending = 5), issues = 2).status)
            .isEqualTo(SyncCardStatus.CantSync(2))
    }

    @Test
    fun `test that invoke ranks stalled issues above a pause`() {
        assertThat(
            invoke(inState(SyncRunState.Suspended), issues = 1, userPaused = true).status
        ).isEqualTo(SyncCardStatus.CantSync(1))
    }

    @Test
    fun `test that invoke reports storage full for a suspended sync that also has an sdk error`() {
        val sync = inState(SyncRunState.Suspended, overQuota = true, error = SyncError.STORAGE_OVERQUOTA)

        assertThat(invoke(sync).status)
            .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota))
    }

    @Test
    fun `test that invoke ranks storage full above a user pause`() {
        val sync = inState(SyncRunState.Suspended, overQuota = true, error = SyncError.STORAGE_OVERQUOTA)

        assertThat(invoke(sync, userPaused = true, reason = SyncPauseReason.NoWifi).status)
            .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota))
    }

    @Test
    fun `test that invoke ranks error above a user pause`() {
        val sync = inState(SyncRunState.Suspended, error = SyncError.UNKNOWN_ERROR)

        assertThat(invoke(sync, userPaused = true).status).isEqualTo(SyncCardStatus.Error)
    }

    @Test
    fun `test that invoke reports error for a running sync with a storage over quota error`() {
        val sync = running(pending = 5).copy(isStorageOverQuota = true, error = SyncError.STORAGE_OVERQUOTA)

        assertThat(invoke(sync).status).isEqualTo(SyncCardStatus.Error)
    }

    @Test
    fun `test that invoke ranks a user pause above a condition pause`() {
        val sync = inState(SyncRunState.Suspended)

        assertThat(invoke(sync, userPaused = true, reason = SyncPauseReason.NoWifi).status)
            .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
    }

    @Test
    fun `test that invoke reports a condition pause with its reason`() {
        val sync = inState(SyncRunState.Suspended)

        SyncPauseReason.entries.forEach { reason ->
            assertThat(invoke(sync, reason = reason).status)
                .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.Condition(reason)))
        }
    }

    @Test
    fun `test that invoke reports a user pause for a suspended sync that has neither a mark nor a condition`() {
        assertThat(invoke(inState(SyncRunState.Suspended)).status)
            .isEqualTo(SyncCardStatus.Paused(SyncPauseCause.User))
    }

    @Test
    fun `test that invoke ignores a user mark on a running sync`() {
        assertThat(invoke(running(), userPaused = true).status)
            .isEqualTo(SyncCardStatus.UpToDate)
        assertThat(invoke(running(pending = 3), userPaused = true).status)
            .isEqualTo(SyncCardStatus.Updating)
    }

    @Test
    fun `test that invoke reports disabled for a disabled sync`() {
        assertThat(invoke(inState(SyncRunState.Disabled)).status)
            .isEqualTo(SyncCardStatus.Disabled)
    }

    @Test
    fun `test that invoke reports scanning for a sync that is pending or loading`() {
        listOf(SyncRunState.Pending, SyncRunState.Loading).forEach { runState ->
            assertThat(invoke(inState(runState)))
                .isEqualTo(GetSyncCardStatusUseCase.Result(SyncCardStatus.Scanning, null))
        }
    }

    @Test
    fun `test that invoke reports scanning for a running sync without stats inside the stats cap`() {
        assertThat(invoke(runningWithoutStats(since = 1_000), now = 5_000))
            .isEqualTo(GetSyncCardStatusUseCase.Result(SyncCardStatus.Scanning, 11_000))
    }

    @Test
    fun `test that invoke reports scanning for a running sync that scans with nothing pending`() {
        assertThat(invoke(running(scanning = true, pending = 0)))
            .isEqualTo(GetSyncCardStatusUseCase.Result(SyncCardStatus.Scanning, null))
    }

    @Test
    fun `test that invoke reports updating for a running sync with files pending`() {
        assertThat(invoke(running(pending = 4)))
            .isEqualTo(GetSyncCardStatusUseCase.Result(SyncCardStatus.Updating, null))
    }

    @Test
    fun `test that invoke reports up to date for an idle running sync that the sdk reports as syncing`() {
        assertThat(invoke(running(syncing = true)).status).isEqualTo(SyncCardStatus.UpToDate)
    }

    private fun invoke(
        sync: SyncWorkState,
        issues: Int = 0,
        userPaused: Boolean = false,
        reason: SyncPauseReason? = null,
        now: Long = 0L,
    ) = underTest(
        sync = sync,
        progress = SyncEpisodeProgress(
            episodeId = 0,
            processedItems = 0,
            pendingItems = sync.stats?.pendingItems ?: 0,
            interruptedItems = 0,
            fraction = null,
        ),
        issueCount = issues,
        isUserPaused = userPaused,
        pauseReason = reason,
        nowMillis = now,
    )

    private fun running(pending: Int = 0, scanning: Boolean = false, syncing: Boolean = false) =
        SyncWorkState(
            syncId = 1,
            runState = SyncRunState.Running,
            isStorageOverQuota = false,
            stats = SyncStatsSample(scanning, syncing, pending, 0),
            runningSinceMillis = null,
        )

    private fun runningWithoutStats(since: Long) = SyncWorkState(
        syncId = 1,
        runState = SyncRunState.Running,
        isStorageOverQuota = false,
        stats = null,
        runningSinceMillis = since,
    )

    private fun inState(
        runState: SyncRunState,
        overQuota: Boolean = false,
        error: SyncError? = null,
    ) =
        SyncWorkState(
            syncId = 1,
            runState = runState,
            isStorageOverQuota = overQuota,
            stats = null,
            runningSinceMillis = null,
            error = error,
        )
}
