package mega.privacy.android.feature.sync.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.StopBackupFolderAction
import mega.privacy.android.domain.entity.sync.StopBackupResult
import mega.privacy.android.domain.exception.ResourceAlreadyExistsMegaException
import mega.privacy.android.domain.usecase.node.MoveDeconfiguredBackupNodesUseCase
import mega.privacy.android.domain.usecase.node.RemoveDeconfiguredBackupNodesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class StopBackupUseCaseImplTest {

    private lateinit var underTest: StopBackupUseCaseImpl

    private val moveDeconfiguredBackupNodesUseCase = mock<MoveDeconfiguredBackupNodesUseCase>()
    private val removeDeconfiguredBackupNodesUseCase = mock<RemoveDeconfiguredBackupNodesUseCase>()
    private val removeFolderPairUseCase = mock<RemoveFolderPairUseCase>()

    private val syncId = 4L
    private val rootNodeId = NodeId(5678L)
    private val destination = NodeId(123L)

    @BeforeAll
    fun setUp() {
        underTest = StopBackupUseCaseImpl(
            moveDeconfiguredBackupNodesUseCase = moveDeconfiguredBackupNodesUseCase,
            removeDeconfiguredBackupNodesUseCase = removeDeconfiguredBackupNodesUseCase,
            removeFolderPairUseCase = removeFolderPairUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            moveDeconfiguredBackupNodesUseCase,
            removeDeconfiguredBackupNodesUseCase,
            removeFolderPairUseCase,
        )
        wheneverBlocking { moveDeconfiguredBackupNodesUseCase(rootNodeId, destination) }
            .thenReturn(destination)
        wheneverBlocking { removeDeconfiguredBackupNodesUseCase(rootNodeId) }.thenReturn(rootNodeId)
    }

    @Test
    fun `test that invoke moves the folder then removes the sync when the folder action is MoveTo`() =
        runTest {
            val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.MoveTo(destination))

            assertThat(actual).isEqualTo(StopBackupResult.Moved)
            inOrder(moveDeconfiguredBackupNodesUseCase, removeFolderPairUseCase) {
                verify(moveDeconfiguredBackupNodesUseCase).invoke(
                    deconfiguredBackupRoot = rootNodeId,
                    backupDestination = destination,
                )
                verify(removeFolderPairUseCase).invoke(syncId)
            }
            verifyNoInteractions(removeDeconfiguredBackupNodesUseCase)
        }

    @Test
    fun `test that invoke deletes the folder then removes the sync when the folder action is Delete`() =
        runTest {
            val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.Delete)

            assertThat(actual).isEqualTo(StopBackupResult.Deleted)
            inOrder(removeDeconfiguredBackupNodesUseCase, removeFolderPairUseCase) {
                verify(removeDeconfiguredBackupNodesUseCase).invoke(deconfiguredBackupRoot = rootNodeId)
                verify(removeFolderPairUseCase).invoke(syncId)
            }
            verifyNoInteractions(moveDeconfiguredBackupNodesUseCase)
        }

    @Test
    fun `test that invoke keeps the sync when the destination has a folder with the same name`() =
        runTest {
            whenever(moveDeconfiguredBackupNodesUseCase(rootNodeId, destination))
                .thenAnswer { throw ResourceAlreadyExistsMegaException(errorCode = -12) }

            val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.MoveTo(destination))

            assertThat(actual).isEqualTo(StopBackupResult.DestinationHasSameName)
            verifyNoInteractions(removeFolderPairUseCase)
        }

    @Test
    fun `test that invoke removes the sync when the move fails for another reason`() = runTest {
        whenever(moveDeconfiguredBackupNodesUseCase(rootNodeId, destination)).thenThrow(RuntimeException())

        val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.MoveTo(destination))

        assertThat(actual).isEqualTo(StopBackupResult.Stopped)
        verify(removeFolderPairUseCase).invoke(syncId)
    }

    @Test
    fun `test that invoke removes the sync when the delete fails`() = runTest {
        whenever(removeDeconfiguredBackupNodesUseCase(rootNodeId)).thenThrow(RuntimeException())

        val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.Delete)

        assertThat(actual).isEqualTo(StopBackupResult.Stopped)
        verify(removeFolderPairUseCase).invoke(syncId)
    }

    @Test
    fun `test that invoke tries to remove the sync again when the first removal fails`() =
        runTest {
            whenever(removeFolderPairUseCase(syncId))
                .thenThrow(RuntimeException())
                .thenReturn(Unit)

            val actual = underTest(syncId, rootNodeId, StopBackupFolderAction.MoveTo(destination))

            assertThat(actual).isEqualTo(StopBackupResult.Stopped)
            verify(removeFolderPairUseCase, times(2)).invoke(syncId)
        }

    @Test
    fun `test that invoke throws when the second sync removal fails`() = runTest {
        whenever(removeFolderPairUseCase(syncId)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(syncId, rootNodeId, StopBackupFolderAction.MoveTo(destination)) }
    }

    @Test
    fun `test that invoke moves the folder without a sync removal when the sync id is null`() =
        runTest {
            val actual = underTest(syncId = null, rootNodeId = rootNodeId, folderAction = StopBackupFolderAction.MoveTo(destination))

            assertThat(actual).isEqualTo(StopBackupResult.Moved)
            verify(moveDeconfiguredBackupNodesUseCase).invoke(
                deconfiguredBackupRoot = rootNodeId,
                backupDestination = destination,
            )
            verifyNoInteractions(removeFolderPairUseCase)
        }

    @Test
    fun `test that invoke deletes the folder without a sync removal when the sync id is null`() =
        runTest {
            val actual = underTest(syncId = null, rootNodeId = rootNodeId, folderAction = StopBackupFolderAction.Delete)

            assertThat(actual).isEqualTo(StopBackupResult.Deleted)
            verify(removeDeconfiguredBackupNodesUseCase).invoke(deconfiguredBackupRoot = rootNodeId)
            verifyNoInteractions(removeFolderPairUseCase)
        }

    @Test
    fun `test that invoke returns destination has same name when the sync id is null`() =
        runTest {
            whenever(moveDeconfiguredBackupNodesUseCase(rootNodeId, destination))
                .thenAnswer { throw ResourceAlreadyExistsMegaException(errorCode = -12) }

            val actual = underTest(syncId = null, rootNodeId = rootNodeId, folderAction = StopBackupFolderAction.MoveTo(destination))

            assertThat(actual).isEqualTo(StopBackupResult.DestinationHasSameName)
        }

    @Test
    fun `test that invoke throws when the move fails and the sync id is null`() = runTest {
        whenever(moveDeconfiguredBackupNodesUseCase(rootNodeId, destination)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> {
            underTest(syncId = null, rootNodeId = rootNodeId, folderAction = StopBackupFolderAction.MoveTo(destination))
        }
        verifyNoInteractions(removeFolderPairUseCase)
    }
}
