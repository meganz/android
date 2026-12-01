package mega.privacy.android.core.nodecomponents.menu.menuitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RemoveBackupFolderBottomSheetMenuItemTest {

    private val isDeconfiguredBackupFolderUseCase = mock<IsDeconfiguredBackupFolderUseCase>()
    private val underTest = RemoveBackupFolderBottomSheetMenuItem(
        menuAction = RemoveBackupFolderMenuAction(),
        isDeconfiguredBackupFolderUseCase = isDeconfiguredBackupFolderUseCase,
    )
    private val node = mock<TypedFolderNode>()

    @BeforeEach
    fun resetMocks() {
        reset(isDeconfiguredBackupFolderUseCase)
    }

    @ParameterizedTest(name = "source {0}")
    @MethodSource("sourcesOfBackupFolders")
    fun `test that shouldDisplay returns true when no backup uses the folder`(
        nodeSourceType: NodeSourceType,
    ) = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(node)).thenReturn(true)

        assertThat(shouldDisplay(nodeSourceType = nodeSourceType)).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when a backup uses the folder`() = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(node)).thenReturn(false)

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the check fails`() = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(node)).thenThrow(RuntimeException())

        assertThat(shouldDisplay()).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when the check does not finish in time`() =
        runTest {
            whenever(isDeconfiguredBackupFolderUseCase(node)) doSuspendableAnswer {
                awaitCancellation()
            }

            assertThat(shouldDisplay()).isFalse()
        }

    @Test
    fun `test that shouldDisplay rethrows the cancellation of the sheet`() = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(node)).thenThrow(CancellationException())

        assertThrows<CancellationException> { shouldDisplay() }
    }

    @Test
    fun `test that shouldDisplay does not check the folder when the device is offline`() =
        runTest {
            assertThat(shouldDisplay(isConnected = false)).isFalse()
            verifyNoInteractions(isDeconfiguredBackupFolderUseCase)
        }

    @Test
    fun `test that shouldDisplay does not check the folder when it is not in Backups`() =
        runTest {
            assertThat(shouldDisplay(isInBackups = false)).isFalse()
            verifyNoInteractions(isDeconfiguredBackupFolderUseCase)
        }

    @Test
    fun `test that shouldDisplay does not check the folder when it is in the rubbish bin`() =
        runTest {
            assertThat(shouldDisplay(isNodeInRubbish = true)).isFalse()
            verifyNoInteractions(isDeconfiguredBackupFolderUseCase)
        }

    private suspend fun shouldDisplay(
        isNodeInRubbish: Boolean = false,
        isInBackups: Boolean = true,
        isConnected: Boolean = true,
        nodeSourceType: NodeSourceType = NodeSourceType.BACKUPS,
    ) = underTest.shouldDisplay(
        isNodeInRubbish = isNodeInRubbish,
        accessPermission = null,
        isInBackups = isInBackups,
        node = node,
        isConnected = isConnected,
        nodeSourceType = nodeSourceType,
    )

    // Device Center opens backup folders with the Cloud drive source.
    private fun sourcesOfBackupFolders() =
        Stream.of(NodeSourceType.BACKUPS, NodeSourceType.CLOUD_DRIVE)
}
