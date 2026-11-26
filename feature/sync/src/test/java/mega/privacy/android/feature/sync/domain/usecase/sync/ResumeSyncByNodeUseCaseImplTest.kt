package mega.privacy.android.feature.sync.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ResumeSyncByNodeUseCaseImplTest {

    private lateinit var underTest: ResumeSyncByNodeUseCaseImpl

    private val getFolderPairsUseCase = mock<GetFolderPairsUseCase>()
    private val resumeSyncByUserUseCase = mock<ResumeSyncByUserUseCase>()

    private val rootNodeId = NodeId(100L)

    @BeforeAll
    fun setUp() {
        underTest = ResumeSyncByNodeUseCaseImpl(
            getFolderPairsUseCase = getFolderPairsUseCase,
            resumeSyncByUserUseCase = resumeSyncByUserUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFolderPairsUseCase, resumeSyncByUserUseCase)
    }

    @ParameterizedTest(name = "result {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke returns the user resume result for the sync rooted at the node`(
        result: Boolean,
    ) = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(
            listOf(folderPair(id = 1L, root = NodeId(7L)), folderPair(id = 2L, root = rootNodeId))
        )
        whenever(resumeSyncByUserUseCase(2L)).thenReturn(result)

        assertThat(underTest(rootNodeId)).isEqualTo(result)
    }

    @Test
    fun `test that invoke returns false when no sync is rooted at the node`() = runTest {
        whenever(getFolderPairsUseCase()).thenReturn(listOf(folderPair(id = 1L, root = NodeId(7L))))

        assertThat(underTest(rootNodeId)).isFalse()
        verifyNoInteractions(resumeSyncByUserUseCase)
    }

    private fun folderPair(id: Long, root: NodeId) = FolderPair(
        id = id,
        syncType = SyncType.TYPE_TWOWAY,
        pairName = "pair",
        localFolderPath = "path",
        remoteFolder = RemoteFolder(root, "folder"),
        syncStatus = SyncStatus.SYNCED,
    )
}
