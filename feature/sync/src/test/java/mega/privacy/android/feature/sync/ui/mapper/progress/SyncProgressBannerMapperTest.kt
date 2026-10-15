package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferError
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncProgressBannerMapperTest {

    private lateinit var underTest: SyncProgressBannerMapper

    private val everyBlocker = blockers(
        isOffline = true,
        isStorageOverQuota = true,
        isTransferOverQuota = true,
        areTransfersPaused = true,
    )

    @BeforeEach
    fun setUp() {
        underTest = SyncProgressBannerMapper()
    }

    @Test
    fun `test that invoke returns null when the status is not seeded`() {
        assertThat(map(status = status(isSeeded = false), blockers = everyBlocker)).isNull()
    }

    @Test
    fun `test that invoke returns null until the engine state is known`() {
        assertThat(map(blockers = everyBlocker, engine = null)).isNull()
        assertThat(
            map(blockers = everyBlocker, engine = engine(status = SyncEngineStatus.NotSeeded))
        ).isNull()
    }

    @Test
    fun `test that invoke returns null when nothing blocks syncing`() {
        assertThat(map()).isNull()
    }

    @Test
    fun `test that invoke returns Offline when offline even if storage is over quota`() {
        val result = map(blockers = blockers(isOffline = true, isStorageOverQuota = true))

        assertThat(result).isEqualTo(SyncProgressBanner.Offline)
    }

    @Test
    fun `test that invoke returns Offline when offline even if a condition paused the syncs`() {
        val result = map(
            status = pausedBy(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
            blockers = blockers(isOffline = true),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.Offline)
    }

    @Test
    fun `test that invoke returns StorageOverQuota over TransferOverQuota`() {
        val result = map(blockers = blockers(isStorageOverQuota = true, isTransferOverQuota = true))

        assertThat(result).isEqualTo(SyncProgressBanner.StorageOverQuota)
    }

    @Test
    fun `test that invoke returns StorageOverQuota when the syncs are paused for storage over quota`() {
        val result = map(status = pausedBy(SyncPauseCause.StorageOverQuota))

        assertThat(result).isEqualTo(SyncProgressBanner.StorageOverQuota)
    }

    @Test
    fun `test that invoke returns StorageOverQuota when an upload row is out of storage space and the global flag is false`() {
        val result = map(
            list = list(listOf(active(entry(tag = 1)))),
            rowStates = mapOf(1 to rowState(status = SyncTransferStatus.OutOfStorageSpace)),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.StorageOverQuota)
    }

    @Test
    fun `test that invoke returns no storage banner for a foreign over quota row`() {
        val result = map(
            list = list(listOf(active(entry(tag = 1, isForeignOverQuota = true)))),
            rowStates = mapOf(1 to rowState(status = SyncTransferStatus.OutOfStorageSpace)),
        )

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns TransferOverQuota when a row is out of transfer quota and the global flag is false`() {
        val result = map(
            list = list(listOf(active(entry(tag = 1, direction = SyncTransferDirection.Download)))),
            rowStates = mapOf(1 to rowState(status = SyncTransferStatus.OutOfTransferQuota)),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.TransferOverQuota)
    }

    @Test
    fun `test that invoke returns no quota banner for a queued row`() {
        val staleEntry = entry(
            tag = 1,
            direction = SyncTransferDirection.Download,
            state = TransferState.STATE_QUEUED,
            lastError = SyncTransferError(code = -17, value = 1),
        )

        val result = map(
            list = list(listOf(active(staleEntry, status = SyncTransferStatus.OutOfTransferQuota))),
            rowStates = mapOf(1 to rowState(status = SyncTransferStatus.Queued)),
        )

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns TransferOverQuota over a pause reason`() {
        val result = map(
            status = pausedBy(SyncPauseCause.Condition(SyncPauseReason.LowBattery)),
            blockers = blockers(isTransferOverQuota = true),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.TransferOverQuota)
    }

    @Test
    fun `test that invoke returns the pause reason over transfers paused`() {
        val result = map(
            status = pausedBy(SyncPauseCause.Condition(SyncPauseReason.LowBattery)),
            blockers = blockers(areTransfersPaused = true),
        )

        assertThat(result).isEqualTo(SyncProgressBanner.Paused(SyncPauseReason.LowBattery))
    }

    @ParameterizedTest(name = "reason {0}")
    @EnumSource(SyncPauseReason::class)
    fun `test that invoke returns the pause reason for each condition`(reason: SyncPauseReason) {
        val result = map(status = pausedBy(SyncPauseCause.Condition(reason)))

        assertThat(result).isEqualTo(SyncProgressBanner.Paused(reason))
    }

    @Test
    fun `test that invoke returns no pause banner when the user paused the syncs`() {
        assertThat(map(status = pausedBy(SyncPauseCause.User))).isNull()
    }

    @Test
    fun `test that invoke returns no pause banner while syncs are transferring`() {
        assertThat(map(status = status(phase = SyncProgressPhase.Transferring))).isNull()
    }

    @Test
    fun `test that invoke returns TransfersPaused when all transfers are paused`() {
        val result = map(blockers = blockers(areTransfersPaused = true))

        assertThat(result).isEqualTo(SyncProgressBanner.TransfersPaused)
    }

    @ParameterizedTest(name = "{0} over {1}")
    @MethodSource("bannerPairs")
    fun `test that invoke returns the higher priority banner for every pair`(
        higher: Trigger,
        lower: Trigger,
    ) {
        val triggers = setOf(higher, lower)
        val result = map(
            status = if (Trigger.Condition in triggers) {
                pausedBy(SyncPauseCause.Condition(SyncPauseReason.LowBattery))
            } else {
                status(phase = SyncProgressPhase.Transferring)
            },
            blockers = blockers(
                isOffline = Trigger.Offline in triggers,
                isStorageOverQuota = Trigger.Storage in triggers,
                isTransferOverQuota = Trigger.Transfer in triggers,
                areTransfersPaused = Trigger.TransfersPaused in triggers,
            ),
        )

        assertThat(result).isEqualTo(higher.banner)
    }

    @Test
    fun `test that invoke returns TransferOverQuota when a retrying row outside the window is over transfer quota`() {
        val result = map(list = list(), isRetryingTransferOverQuota = true)

        assertThat(result).isEqualTo(SyncProgressBanner.TransferOverQuota)
    }

    @ParameterizedTest(name = "with {0}")
    @EnumSource(Trigger::class, names = ["Offline", "Storage", "Condition", "TransfersPaused"])
    fun `test that invoke ranks a retrying row over transfer quota as transfer over quota when another banner applies`(
        other: Trigger,
    ) {
        val result = map(
            status = if (other == Trigger.Condition) {
                pausedBy(SyncPauseCause.Condition(SyncPauseReason.LowBattery))
            } else {
                status(phase = SyncProgressPhase.Transferring)
            },
            blockers = blockers(
                isOffline = other == Trigger.Offline,
                isStorageOverQuota = other == Trigger.Storage,
                areTransfersPaused = other == Trigger.TransfersPaused,
            ),
            isRetryingTransferOverQuota = true,
        )

        val expected = if (other.ordinal < Trigger.Transfer.ordinal) {
            other.banner
        } else {
            SyncProgressBanner.TransferOverQuota
        }
        assertThat(result).isEqualTo(expected)
    }

    private fun bannerPairs(): List<Arguments> = Trigger.entries.flatMapIndexed { index, higher ->
        Trigger.entries.drop(index + 1).map { lower -> Arguments.of(higher, lower) }
    }

    enum class Trigger(internal val banner: SyncProgressBanner) {
        Offline(SyncProgressBanner.Offline),
        Storage(SyncProgressBanner.StorageOverQuota),
        Transfer(SyncProgressBanner.TransferOverQuota),
        Condition(SyncProgressBanner.Paused(SyncPauseReason.LowBattery)),
        TransfersPaused(SyncProgressBanner.TransfersPaused),
    }

    private fun pausedBy(cause: SyncPauseCause) =
        status(phase = SyncProgressPhase.Paused(cause), interrupted = 10)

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
