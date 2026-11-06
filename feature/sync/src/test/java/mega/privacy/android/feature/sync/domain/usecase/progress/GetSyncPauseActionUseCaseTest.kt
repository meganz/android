package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetSyncPauseActionUseCaseTest {

    private lateinit var underTest: GetSyncPauseActionUseCase

    @BeforeAll
    fun setUp() {
        underTest = GetSyncPauseActionUseCase()
    }

    @Test
    fun `test that invoke offers resume for a suspended sync paused by the user`() {
        assertThat(underTest(isPausedByTheUser = true, sync = sync(SyncRunState.Suspended)))
            .isEqualTo(SyncPauseAction.Resume)
    }

    @Test
    fun `test that invoke offers pause for a suspended sync that only a device condition holds`() {
        assertThat(underTest(isPausedByTheUser = false, sync = sync(SyncRunState.Suspended)))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Pending", "Loading", "Running"])
    fun `test that invoke offers pause for an active sync that still carries a user pause`(
        runState: SyncRunState,
    ) {
        assertThat(underTest(isPausedByTheUser = true, sync = sync(runState)))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @Test
    fun `test that invoke offers pause for a disabled sync that carries a user pause`() {
        assertThat(underTest(isPausedByTheUser = true, sync = sync(SyncRunState.Disabled)))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Suspended"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke offers pause in every run state but suspended when the user did not pause the sync`(
        runState: SyncRunState,
    ) {
        assertThat(underTest(isPausedByTheUser = false, sync = sync(runState)))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @Test
    fun `test that invoke offers resume for a suspended sync stopped by an SDK error`() {
        val sync = sync(SyncRunState.Suspended, error = SyncError.REMOTE_NODE_MOVED_TO_RUBBISH)

        assertThat(underTest(isPausedByTheUser = false, sync = sync)).isEqualTo(SyncPauseAction.Resume)
    }

    @Test
    fun `test that invoke offers pause for a suspended sync over its storage quota`() {
        val sync = sync(SyncRunState.Suspended, overQuota = true, error = SyncError.STORAGE_OVERQUOTA)

        assertThat(underTest(isPausedByTheUser = false, sync = sync)).isEqualTo(SyncPauseAction.Pause)
    }

    private fun sync(
        runState: SyncRunState,
        overQuota: Boolean = false,
        error: SyncError? = null,
    ) = SyncWorkState(
        syncId = 1L,
        runState = runState,
        isStorageOverQuota = overQuota,
        stats = null,
        runningSinceMillis = null,
        error = error,
    )
}
