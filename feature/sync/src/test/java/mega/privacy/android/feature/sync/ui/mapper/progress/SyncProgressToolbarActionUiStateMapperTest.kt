package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBlockReason
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressIndicator
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressToolbarActionUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressToolbarActionUiStateMapperTest {

    private lateinit var underTest: SyncProgressToolbarActionUiStateMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncProgressToolbarActionUiStateMapper()
    }

    @Test
    fun `test that invoke returns Hidden when the status is not seeded`() {
        val actual = map(status = status(isSeeded = false))

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Hidden while the engine status is not seeded`() {
        // The Completed phase would show the check if the engine status were ignored.
        val actual = map(
            status = status(phase = SyncProgressPhase.Completed),
            engine = engine(status = SyncEngineStatus.NotSeeded, busyWork = SyncEngineWork.Scanning),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Hidden when no sync is configured`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.NoSyncs),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Completed during the completed hold`() {
        assertThat(map(status = status(phase = SyncProgressPhase.Completed)))
            .isEqualTo(visible(SyncProgressIndicator.Completed))
        assertThat(
            map(
                status = status(phase = SyncProgressPhase.Completed),
                engine = engine(issueCount = 1, disabledSyncCount = 1),
            )
        ).isEqualTo(visible(SyncProgressIndicator.Completed))
    }

    @Test
    fun `test that invoke returns Completed during the completed hold even when offline`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Completed),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.Completed))
    }

    @Test
    fun `test that invoke returns Blocked offline when offline with work`() {
        // No busy work: the Transferring phase alone is the work.
        val actual = map(
            status = status(fraction = 0.579f),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline, busyWork = null),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Offline, 57))
    }

    @Test
    fun `test that invoke returns Blocked offline over over quota`() {
        assertThat(
            map(
                blockers = blockers(isOffline = true, isStorageOverQuota = true),
                engine = engine(status = SyncEngineStatus.Offline),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.Offline, 40))
        assertThat(
            map(
                blockers = blockers(isOffline = true),
                engine = engine(status = SyncEngineStatus.Offline, issueCount = 1),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.Offline, 40))
        assertThat(
            map(
                blockers = blockers(isOffline = true),
                engine = engine(status = SyncEngineStatus.Offline),
                isRetryingTransferOverQuota = true,
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.Offline, 40))
    }

    @Test
    fun `test that invoke returns Hidden when offline with nothing to do`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline, busyWork = null),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Blocked over quota when storage is over quota with work`() {
        assertThat(map(blockers = blockers(isStorageOverQuota = true)))
            .isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
        assertThat(
            map(
                blockers = blockers(isStorageOverQuota = true),
                engine = engine(disabledSyncCount = 1, issueCount = 1),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
        assertThat(
            map(
                blockers = blockers(isStorageOverQuota = true, areTransfersPaused = true),
                engine = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused)),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
    }

    @Test
    fun `test that invoke returns Blocked over quota when transfer quota is exceeded with work`() {
        val actual = map(blockers = blockers(isTransferOverQuota = true))

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
    }

    @Test
    fun `test that invoke returns Blocked over quota when a retrying row is over transfer quota with work`() {
        val actual = map(
            engine = engine(status = SyncEngineStatus.Busy(SyncEngineWork.Syncing), busyWork = SyncEngineWork.Syncing),
            isRetryingTransferOverQuota = true,
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
        assertThat(
            map(
                engine = engine(disabledSyncCount = 1, issueCount = 1),
                isRetryingTransferOverQuota = true,
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
        assertThat(
            map(
                engine = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused)),
                isRetryingTransferOverQuota = true,
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
    }

    @Test
    fun `test that invoke returns Hidden when a retrying row is over transfer quota with nothing to do`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
            isRetryingTransferOverQuota = true,
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Hidden when up to date and the account is full`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            blockers = blockers(isStorageOverQuota = true),
            engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = true), busyWork = null),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Blocked issues when the stall flag and issues are set`() {
        val actual = map(
            engine = engine(
                status = SyncEngineStatus.IssuesFound(issueCount = 2),
                busyWork = SyncEngineWork.Syncing,
                issueCount = 2,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Issues, 40))
    }

    @Test
    fun `test that invoke returns Blocked issues when a sync is disabled by an error`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            engine = engine(
                status = SyncEngineStatus.UpToDate(isAccountFull = false),
                busyWork = null,
                disabledSyncCount = 1,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Issues, 40))
    }

    @Test
    fun `test that invoke returns Blocked issues over paused`() {
        val actual = map(
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused),
                issueCount = 1,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Issues, 40))
    }

    @Test
    fun `test that invoke returns Blocked paused when all transfers are paused with work pending`() {
        assertThat(
            map(
                blockers = blockers(areTransfersPaused = true),
                engine = engine(
                    status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused),
                    busyWork = SyncEngineWork.Transferring,
                ),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.Paused, 40))
        // Only the busy work is pending: no Transferring phase and no interrupted files.
        assertThat(
            map(
                status = status(phase = SyncProgressPhase.Checking, fraction = null),
                blockers = blockers(areTransfersPaused = true),
                engine = engine(
                    status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused),
                    busyWork = SyncEngineWork.Scanning,
                ),
            )
        ).isEqualTo(blocked(SyncProgressBlockReason.Paused, null))
    }

    @Test
    fun `test that invoke returns Blocked paused when a condition paused syncs with interrupted files`() {
        val cause = SyncPauseCause.Condition(SyncPauseReason.NoWifi)

        val actual = map(
            status = status(phase = SyncProgressPhase.Paused(cause), interrupted = 12),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(cause)),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Paused, 40))
    }

    @Test
    fun `test that invoke returns Blocked over quota when a storage pause interrupted files`() {
        val actual = map(
            status = status(
                phase = SyncProgressPhase.Paused(SyncPauseCause.StorageOverQuota),
                interrupted = 3,
            ),
            engine = engine(
                status = SyncEngineStatus.Paused(
                    SyncEnginePauseCause.Syncs(SyncPauseCause.StorageOverQuota)
                ),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.OverQuota, 40))
    }

    @Test
    fun `test that invoke returns Blocked paused after Pause all with interrupted files`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User)),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Paused, 40))
    }

    @Test
    fun `test that invoke returns Hidden after Pause all once no work is left`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 0),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User)),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Hidden when paused with nothing to do`() {
        val cause = SyncPauseCause.Condition(SyncPauseReason.LowBattery)

        val actual = map(
            status = status(phase = SyncProgressPhase.Paused(cause), interrupted = 0),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(cause)),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke returns Indeterminate while scanning before the first percent`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking, fraction = null),
            engine = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
                busyWork = SyncEngineWork.Scanning,
            ),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.Indeterminate))
    }

    @Test
    fun `test that invoke shows the ring while waiting`() {
        val actual = map(
            status = status(fraction = 0.4f),
            engine = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Waiting),
                busyWork = SyncEngineWork.Waiting,
            ),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
    }

    @Test
    fun `test that invoke shows the ring when every pending row is paused one by one`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Transferring),
            engine = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Syncing),
                busyWork = SyncEngineWork.Syncing,
            ),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
    }

    @Test
    fun `test that invoke shows the ring while the episode transfers without busy work`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Transferring),
            engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
    }

    @Test
    fun `test that invoke shows the floored percent below 100 while files are left`() {
        assertThat(map(status = status(fraction = 0.579f)))
            .isEqualTo(visible(SyncProgressIndicator.InProgress(57)))
        assertThat(map(status = status(fraction = 1f)))
            .isEqualTo(visible(SyncProgressIndicator.InProgress(99)))
    }

    @Test
    fun `test that invoke shows the ring while checking with no busy work`() {
        // The engine status is UpToDate before the episode leaves Checking. The ring must stay
        // visible between the trailing scan and Completed.
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking, fraction = 1f),
            engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.InProgress(99)))
    }

    @Test
    fun `test that invoke returns Hidden while checking after Pause all with nothing to do`() {
        // Checking is not work: a paused run with no interrupted files stays hidden.
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User)),
                busyWork = null,
            ),
        )

        assertThat(actual).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke shows the ring while checking offline with no busy work`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline, busyWork = null),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.InProgress(40)))
    }

    @Test
    fun `test that invoke shows Indeterminate while checking with no busy work and no percent`() {
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking, fraction = null),
            engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
        )

        assertThat(actual).isEqualTo(visible(SyncProgressIndicator.Indeterminate))
    }

    @Test
    fun `test that invoke returns Hidden when up to date`() {
        assertThat(
            map(
                status = status(phase = SyncProgressPhase.UpToDate),
                engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
            )
        ).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
        // Interrupted files alone are not a reason to show the ring without a pause.
        assertThat(
            map(
                status = status(phase = SyncProgressPhase.UpToDate, interrupted = 3),
                engine = engine(status = SyncEngineStatus.UpToDate(isAccountFull = false), busyWork = null),
            )
        ).isEqualTo(SyncProgressToolbarActionUiState.Hidden)
    }

    @Test
    fun `test that invoke keeps a null percent in a blocked state`() {
        // Only the busy work is pending: no Transferring phase and no interrupted files.
        val actual = map(
            status = status(phase = SyncProgressPhase.Checking, fraction = null),
            blockers = blockers(isOffline = true),
            engine = engine(status = SyncEngineStatus.Offline, busyWork = SyncEngineWork.Scanning),
        )

        assertThat(actual).isEqualTo(blocked(SyncProgressBlockReason.Offline, null))
    }

    private fun map(
        status: SyncProgressStatus = status(),
        blockers: SyncProgressBlockers = blockers(),
        engine: SyncEngineState = engine(),
        isRetryingTransferOverQuota: Boolean = false,
    ) = underTest(status, blockers, engine, isRetryingTransferOverQuota)

    private fun visible(indicator: SyncProgressIndicator) =
        SyncProgressToolbarActionUiState.Visible(indicator)

    private fun blocked(reason: SyncProgressBlockReason, percent: Int?) =
        visible(SyncProgressIndicator.Blocked(reason, percent))

    private fun status(
        phase: SyncProgressPhase = SyncProgressPhase.Transferring,
        fraction: Float? = 0.4f,
        interrupted: Int = 0,
        isSeeded: Boolean = true,
    ) = SyncProgressStatus(
        isSeeded = isSeeded,
        phase = phase,
        progress = SyncEpisodeProgress(
            episodeId = 1L,
            processedItems = 5,
            pendingItems = 10,
            interruptedItems = interrupted,
            fraction = fraction,
        ),
    )

    private fun blockers(
        isOffline: Boolean = false,
        isStorageOverQuota: Boolean = false,
        isTransferOverQuota: Boolean = false,
        areTransfersPaused: Boolean = false,
        stalledIssueCount: Int = 0,
    ) = SyncProgressBlockers(
        isOffline = isOffline,
        isStorageOverQuota = isStorageOverQuota,
        isTransferOverQuota = isTransferOverQuota,
        areTransfersPaused = areTransfersPaused,
        stalledIssueCount = stalledIssueCount,
    )

    private fun engine(
        status: SyncEngineStatus = SyncEngineStatus.Busy(SyncEngineWork.Transferring),
        busyWork: SyncEngineWork? = SyncEngineWork.Transferring,
        issueCount: Int = 0,
        disabledSyncCount: Int = 0,
    ) = SyncEngineState(
        status = status,
        busyWork = busyWork,
        issueCount = issueCount,
        disabledSyncCount = disabledSyncCount,
        reevaluateAtMillis = null,
    )
}
