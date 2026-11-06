package mega.privacy.android.feature.sync.domain.entity.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.sync.SyncError
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncWorkStateTest {

    private fun workState(runState: SyncRunState, stats: SyncStatsSample? = null) = SyncWorkState(
        syncId = 1L,
        runState = runState,
        isStorageOverQuota = false,
        stats = stats,
        runningSinceMillis = null,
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

    @Test
    fun `test that hasWork is true when the sync is pending`() {
        assertThat(workState(SyncRunState.Pending).hasWork).isTrue()
    }

    @Test
    fun `test that hasWork is true when the sync is loading`() {
        assertThat(workState(SyncRunState.Loading).hasWork).isTrue()
    }

    @Test
    fun `test that hasWork is true when a running sync is scanning`() {
        assertThat(workState(SyncRunState.Running, sample(scanning = true)).hasWork).isTrue()
    }

    @Test
    fun `test that hasWork is true when a running sync has pending items`() {
        assertThat(workState(SyncRunState.Running, sample(uploads = 3)).hasWork).isTrue()
    }

    @Test
    fun `test that hasWork is false when only isSyncing is set`() {
        assertThat(workState(SyncRunState.Running, sample(syncing = true)).hasWork).isFalse()
    }

    @Test
    fun `test that hasWork is false when a running sync has no stats yet`() {
        assertThat(workState(SyncRunState.Running, stats = null).hasWork).isFalse()
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = SyncRunState::class, names = ["Suspended", "Disabled"])
    fun `test that hasWork is false when the sync is suspended or disabled`(state: SyncRunState) {
        assertThat(workState(state).hasWork).isFalse()
    }

    @Test
    fun `test that hasWork does not depend on hasError`() {
        listOf(
            workState(SyncRunState.Pending),
            workState(SyncRunState.Running, sample(uploads = 3)),
            workState(SyncRunState.Suspended),
        ).forEach { state ->
            assertThat(state.copy(error = SyncError.UNKNOWN_ERROR).hasWork)
                .isEqualTo(state.copy(error = null).hasWork)
        }
    }

    @Test
    fun `test that pendingItems sums uploads and downloads`() {
        assertThat(sample(uploads = 2, downloads = 3).pendingItems).isEqualTo(5)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = SyncRunState::class, names = ["Suspended", "Disabled"])
    fun `test that isStoppedByError is true when a stopped sync reports an error`(state: SyncRunState) {
        assertThat(workState(state).copy(error = SyncError.REMOTE_NODE_MOVED_TO_RUBBISH).isStoppedByError)
            .isTrue()
    }

    @Test
    fun `test that isStoppedByError is false when the sync is suspended over its storage quota`() {
        val state = workState(SyncRunState.Suspended)
            .copy(isStorageOverQuota = true, error = SyncError.STORAGE_OVERQUOTA)

        assertThat(state.isStoppedByError).isFalse()
    }

    @Test
    fun `test that isStoppedByError is false when a running sync reports an error`() {
        val state = workState(SyncRunState.Running, sample(uploads = 1)).copy(error = SyncError.UNKNOWN_ERROR)

        assertThat(state.isStoppedByError).isFalse()
    }

    @Test
    fun `test that isStoppedByError is false when a suspended sync reports no error`() {
        assertThat(workState(SyncRunState.Suspended).isStoppedByError).isFalse()
    }
}
