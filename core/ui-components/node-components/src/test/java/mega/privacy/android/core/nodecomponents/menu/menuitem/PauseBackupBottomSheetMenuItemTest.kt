package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.sync.GetControllableSyncUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PauseBackupBottomSheetMenuItemTest {

    private val getControllableSyncUseCase = mock<GetControllableSyncUseCase>()
    private val underTest = PauseBackupBottomSheetMenuItem(
        menuAction = PauseBackupMenuAction(),
        getControllableSyncUseCase = getControllableSyncUseCase,
    )
    private val node = mock<TypedFolderNode>()

    @BeforeEach
    fun resetMocks() {
        reset(getControllableSyncUseCase)
    }

    @Test
    fun `test that shouldDisplay returns true when the backup runs and can pause`() = runTest {
        stubSync(isPausedByUser = false, canPause = true)

        assertThat(shouldDisplay()).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when the user paused the backup`() = runTest {
        stubSync(isPausedByUser = true, canPause = true)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the backup cannot pause`() = runTest {
        stubSync(isPausedByUser = false, canPause = false)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is the root of a two-way sync`() = runTest {
        stubSync(isPausedByUser = false, canPause = true, type = SyncType.TYPE_TWOWAY)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when no sync is rooted at the folder`() = runTest {
        whenever(getControllableSyncUseCase(node)).thenReturn(null)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false without reading the sync when the folder is in the rubbish bin`() =
        runTest {
            stubSync(isPausedByUser = false, canPause = true)

            assertThat(shouldDisplay(isNodeInRubbish = true)).isFalse()
            verifyNoInteractions(getControllableSyncUseCase)
        }

    @Test
    fun `test that shouldDisplay returns false when reading the backup fails`() = runTest {
        whenever(getControllableSyncUseCase(any())).thenThrow(IllegalStateException())

        assertThat(shouldDisplay()).isFalse()
    }

    private suspend fun stubSync(
        isPausedByUser: Boolean,
        canPause: Boolean,
        type: SyncType = SyncType.TYPE_BACKUP,
    ) {
        whenever(getControllableSyncUseCase(node)).thenReturn(
            NodeSync(
                syncId = 7L,
                type = type,
                isPausedByUser = isPausedByUser,
                canPause = canPause,
            )
        )
    }

    private suspend fun shouldDisplay(isNodeInRubbish: Boolean = false) = underTest.shouldDisplay(
        isNodeInRubbish = isNodeInRubbish,
        accessPermission = null,
        isInBackups = false,
        node = node,
        isConnected = true,
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
    )
}
