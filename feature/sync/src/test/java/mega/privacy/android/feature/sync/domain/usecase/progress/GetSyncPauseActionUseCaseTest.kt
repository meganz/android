package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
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
        assertThat(underTest(isPausedByTheUser = true, runState = SyncRunState.Suspended))
            .isEqualTo(SyncPauseAction.Resume)
    }

    @Test
    fun `test that invoke offers pause for a suspended sync that only a device condition holds`() {
        assertThat(underTest(isPausedByTheUser = false, runState = SyncRunState.Suspended))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Pending", "Loading", "Running"])
    fun `test that invoke offers pause for an active sync that still carries a user pause`(
        runState: SyncRunState,
    ) {
        assertThat(underTest(isPausedByTheUser = true, runState = runState))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @Test
    fun `test that invoke offers pause for a disabled sync that carries a user pause`() {
        assertThat(underTest(isPausedByTheUser = true, runState = SyncRunState.Disabled))
            .isEqualTo(SyncPauseAction.Pause)
    }

    @ParameterizedTest
    @EnumSource(SyncRunState::class, names = ["Suspended"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke offers pause in every run state but suspended when the user did not pause the sync`(
        runState: SyncRunState,
    ) {
        assertThat(underTest(isPausedByTheUser = false, runState = runState))
            .isEqualTo(SyncPauseAction.Pause)
    }
}
