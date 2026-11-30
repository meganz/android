package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.sync.GetControllableSyncUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResumeBackupBottomSheetMenuItemTest {

    private val getControllableSyncUseCase = mock<GetControllableSyncUseCase>()
    private val underTest = ResumeBackupBottomSheetMenuItem(
        menuAction = ResumeBackupMenuAction(),
        getControllableSyncUseCase = getControllableSyncUseCase,
    )
    private val node = mock<TypedFolderNode>()

    @BeforeEach
    fun resetMocks() {
        reset(getControllableSyncUseCase)
    }

    @Test
    fun `test that shouldDisplay returns true when the user paused the backup`() = runTest {
        stubSync(isPausedByUser = true)

        assertThat(shouldDisplay()).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when the backup runs`() = runTest {
        stubSync(isPausedByUser = false)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is the root of a two-way sync`() = runTest {
        stubSync(isPausedByUser = true, type = SyncType.TYPE_TWOWAY)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when no sync is rooted at the folder`() = runTest {
        whenever(getControllableSyncUseCase(node)).thenReturn(null)

        assertThat(shouldDisplay()).isFalse()
    }

    private suspend fun stubSync(
        isPausedByUser: Boolean,
        type: SyncType = SyncType.TYPE_BACKUP,
    ) {
        whenever(getControllableSyncUseCase(node)).thenReturn(
            NodeSync(
                syncId = 7L,
                type = type,
                isPausedByUser = isPausedByUser,
                canPause = true,
            )
        )
    }

    private suspend fun shouldDisplay() = underTest.shouldDisplay(
        isNodeInRubbish = false,
        accessPermission = null,
        isInBackups = true,
        node = node,
        isConnected = true,
        nodeSourceType = NodeSourceType.BACKUPS,
    )
}
