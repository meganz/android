package mega.privacy.android.feature.sync.domain.entity.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentMapOf
import mega.privacy.android.domain.entity.sync.SyncError
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncRunSnapshotTest {

    private fun sync(
        syncId: Long = 1L,
        runState: SyncRunState = SyncRunState.Running,
        stats: SyncStatsSample? = sample(),
        error: SyncError? = null,
    ) = SyncWorkState(
        syncId = syncId,
        runState = runState,
        isStorageOverQuota = false,
        stats = stats,
        runningSinceMillis = null,
        error = error,
    )

    private fun sample(
        scanning: Boolean = false,
        syncing: Boolean = false,
        uploads: Int = 0,
        downloads: Int = 0,
    ) = SyncStatsSample(
        isScanning = scanning,
        isSyncing = syncing,
        pendingUploads = uploads,
        pendingDownloads = downloads,
    )

    private fun seeded(vararg syncs: SyncWorkState) = SyncRunSnapshot(
        isSeeded = true,
        syncs = syncs.toList(),
        progress = SyncEpisodeProgress.None,
    )

    @Test
    fun `test that hasTransferWork is true when the run snapshot is not seeded`() {
        assertThat(SyncRunSnapshot.NotSeeded.hasTransferWork).isTrue()
    }

    @Test
    fun `test that hasTransferWork is false when no sync exists`() {
        assertThat(seeded().hasTransferWork).isFalse()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = SyncRunState::class, names = ["Pending", "Loading"])
    fun `test that hasTransferWork is true when a sync is pending or loading`(state: SyncRunState) {
        assertThat(seeded(sync(runState = state, stats = null)).hasTransferWork).isTrue()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = SyncRunState::class, names = ["Pending", "Loading"])
    fun `test that hasTransferWork is true when a sync with an error is pending or loading`(
        state: SyncRunState,
    ) {
        assertThat(seeded(sync(runState = state, stats = null, error = SyncError.UNKNOWN_ERROR)).hasTransferWork)
            .isTrue()
    }

    @Test
    fun `test that hasTransferWork is true when a running sync reports pending items`() {
        assertThat(seeded(sync(stats = sample(downloads = 3))).hasTransferWork).isTrue()
    }

    @Test
    fun `test that hasTransferWork is true when a running sync reports scanning`() {
        assertThat(seeded(sync(stats = sample(scanning = true))).hasTransferWork).isTrue()
    }

    @Test
    fun `test that hasTransferWork is false when a running sync reports only syncing`() {
        assertThat(seeded(sync(stats = sample(syncing = true))).hasTransferWork).isFalse()
    }

    @Test
    fun `test that hasTransferWork is false when a running sync has no stats yet`() {
        assertThat(seeded(sync(stats = null)).hasTransferWork).isFalse()
    }

    @Test
    fun `test that hasTransferWork is false when a running sync with an error reports pending items`() {
        val stats = sample(scanning = true, uploads = 5)

        assertThat(seeded(sync(error = SyncError.UNKNOWN_ERROR, stats = stats)).hasTransferWork).isFalse()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = SyncRunState::class, names = ["Suspended", "Disabled"])
    fun `test that hasTransferWork is false when a sync is suspended or disabled`(
        state: SyncRunState,
    ) {
        val stats = sample(scanning = true, uploads = 5)

        assertThat(seeded(sync(runState = state, stats = stats)).hasTransferWork).isFalse()
    }

    @Test
    fun `test that hasTransferWork is true when one of several syncs has work`() {
        val snapshot = seeded(
            sync(syncId = 1),
            sync(syncId = 2, stats = sample(uploads = 1)),
        )

        assertThat(snapshot.hasTransferWork).isTrue()
    }

    @Test
    fun `test that narrowedTo keeps only the given sync`() {
        val snapshot = seeded(sync(1), sync(2), sync(3))

        assertThat(snapshot.narrowedTo(2).syncs.map { it.syncId }).containsExactly(2L)
    }

    @Test
    fun `test that narrowedTo takes the progress of the given sync from the per sync map`() {
        val snapshot = seeded(sync(1), sync(2)).copy(
            progress = progress(12),
            perSync = persistentMapOf(1L to progress(7), 2L to progress(5)),
        )

        assertThat(snapshot.narrowedTo(1).progress).isEqualTo(progress(7))
        assertThat(snapshot.narrowedTo(2).progress).isEqualTo(progress(5))
    }

    @Test
    fun `test that narrowedTo keeps only the progress entry of the given sync in the per sync map`() {
        val snapshot = seeded(sync(1), sync(2)).copy(
            progress = progress(12),
            perSync = persistentMapOf(1L to progress(7), 2L to progress(5)),
        )

        assertThat(snapshot.narrowedTo(1).perSync).isEqualTo(mapOf(1L to progress(7)))
    }

    @Test
    fun `test that narrowedTo leaves no syncs and no progress when the given sync is not listed`() {
        val snapshot = seeded(sync(2)).copy(
            progress = progress(5),
            perSync = persistentMapOf(2L to progress(5)),
        )

        val actual = snapshot.narrowedTo(1)

        assertThat(actual.syncs).isEmpty()
        assertThat(actual.progress).isEqualTo(SyncEpisodeProgress.None)
        assertThat(actual.perSync).isEmpty()
    }

    @Test
    fun `test that narrowedTo gives the given sync no progress when it has no entry in the per sync map`() {
        val snapshot = seeded(sync(1)).copy(progress = progress(4))

        val actual = snapshot.narrowedTo(1)

        assertThat(actual.progress).isEqualTo(SyncEpisodeProgress.None)
        assertThat(actual.syncs).hasSize(1)
    }

    @Test
    fun `test that narrowedTo keeps the seeded flag of the snapshot`() {
        assertThat(seeded(sync(1)).narrowedTo(1).isSeeded).isTrue()
    }

    @Test
    fun `test that narrowedTo keeps a not seeded snapshot not seeded`() {
        val actual = SyncRunSnapshot.NotSeeded.narrowedTo(1)

        assertThat(actual.isSeeded).isFalse()
        assertThat(actual.syncs).isEmpty()
    }

    @Test
    fun `test that narrowedTo makes hasTransferWork depend on the given sync only`() {
        val snapshot = seeded(sync(1), sync(2, stats = sample(scanning = true)))

        assertThat(snapshot.narrowedTo(1).hasTransferWork).isFalse()
        assertThat(snapshot.narrowedTo(2).hasTransferWork).isTrue()
        assertThat(snapshot.hasTransferWork).isTrue()
    }

    private fun progress(pending: Int, processed: Int = 0, interrupted: Int = 0) =
        SyncEpisodeProgress(
            episodeId = 3,
            processedItems = processed,
            pendingItems = pending,
            interruptedItems = interrupted,
            fraction = 0.5f,
        )
}
