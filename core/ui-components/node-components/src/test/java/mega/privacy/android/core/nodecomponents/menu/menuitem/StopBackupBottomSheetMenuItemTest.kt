package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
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
class StopBackupBottomSheetMenuItemTest {

    private val getControllableSyncUseCase = mock<GetControllableSyncUseCase>()
    private val underTest = StopBackupBottomSheetMenuItem(
        menuAction = StopBackupMenuAction(),
        getControllableSyncUseCase = getControllableSyncUseCase,
    )
    private val node = mock<TypedFolderNode>()

    @BeforeEach
    fun resetMocks() {
        reset(getControllableSyncUseCase)
    }

    @Test
    fun `test that shouldDisplay returns true for the root of a backup in Backups`() = runTest {
        stubSync(SyncType.TYPE_BACKUP)

        assertThat(shouldDisplay(isInBackups = true)).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when the folder is not in Backups`() = runTest {
        stubSync(SyncType.TYPE_BACKUP)

        assertThat(shouldDisplay(isInBackups = false)).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false for the root of a two-way sync`() = runTest {
        stubSync(SyncType.TYPE_TWOWAY)

        assertThat(shouldDisplay(isInBackups = true)).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when no sync is rooted at the folder`() = runTest {
        whenever(getControllableSyncUseCase(node)).thenReturn(null)

        assertThat(shouldDisplay(isInBackups = true)).isFalse()
    }

    private suspend fun stubSync(type: SyncType) {
        whenever(getControllableSyncUseCase(node)).thenReturn(
            NodeSync(syncId = 7L, type = type, isPausedByUser = false, canPause = true)
        )
    }

    private suspend fun shouldDisplay(isInBackups: Boolean) = underTest.shouldDisplay(
        isNodeInRubbish = false,
        accessPermission = null,
        isInBackups = isInBackups,
        node = node,
        isConnected = true,
        nodeSourceType = NodeSourceType.BACKUPS,
    )
}
