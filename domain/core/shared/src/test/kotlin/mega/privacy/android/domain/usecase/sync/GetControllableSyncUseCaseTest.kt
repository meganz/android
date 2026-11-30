package mega.privacy.android.domain.usecase.sync

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetControllableSyncUseCaseTest {

    private lateinit var underTest: GetControllableSyncUseCase

    private val getSyncByRootNodeUseCase = mock<GetSyncByRootNodeUseCase>()
    private val nodeId = NodeId(1L)

    @BeforeAll
    fun setUp() {
        underTest = GetControllableSyncUseCase(
            getSyncByRootNodeUseCase = getSyncByRootNodeUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getSyncByRootNodeUseCase)
    }

    @Test
    fun `test that invoke does not read the syncs when the folder is not synced`() = runTest {
        assertThat(underTest(folder(isSynced = false))).isNull()
        verifyNoInteractions(getSyncByRootNodeUseCase)
    }

    @Test
    fun `test that invoke does not read the syncs when the node is a file`() = runTest {
        assertThat(underTest(mock<TypedFileNode>())).isNull()
        verifyNoInteractions(getSyncByRootNodeUseCase)
    }

    @ParameterizedTest(name = "type {0}")
    @EnumSource(SyncType::class, names = ["TYPE_TWOWAY", "TYPE_BACKUP"])
    fun `test that invoke returns the sync when its type can be controlled`(
        type: SyncType,
    ) = runTest {
        val sync = sync(type)
        whenever(getSyncByRootNodeUseCase(nodeId)).thenReturn(sync)

        assertThat(underTest(folder(isSynced = true))).isEqualTo(sync)
    }

    @ParameterizedTest(name = "type {0}")
    @EnumSource(
        SyncType::class,
        names = ["TYPE_UNKNOWN", "TYPE_CAMERA_UPLOADS", "TYPE_MEDIA_UPLOADS"],
    )
    fun `test that invoke returns null when the settings of the sync type control it`(
        type: SyncType,
    ) = runTest {
        whenever(getSyncByRootNodeUseCase(nodeId)).thenReturn(sync(type))

        assertThat(underTest(folder(isSynced = true))).isNull()
    }

    @Test
    fun `test that invoke returns null when no sync is rooted at the folder`() = runTest {
        whenever(getSyncByRootNodeUseCase(nodeId)).thenReturn(null)

        assertThat(underTest(folder(isSynced = true))).isNull()
    }

    @Test
    fun `test that invoke throws when reading the syncs fails`() = runTest {
        whenever(getSyncByRootNodeUseCase(nodeId)).thenThrow(IllegalStateException())

        assertThrows<IllegalStateException> { underTest(folder(isSynced = true)) }
    }

    private fun folder(isSynced: Boolean) = mock<TypedFolderNode> {
        on { id } doReturn nodeId
        on { this.isSynced } doReturn isSynced
    }

    private fun sync(type: SyncType) =
        NodeSync(syncId = 7L, type = type, isPausedByUser = false, canPause = true)
}
