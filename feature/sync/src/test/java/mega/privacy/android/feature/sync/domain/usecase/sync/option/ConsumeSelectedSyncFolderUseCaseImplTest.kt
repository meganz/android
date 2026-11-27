package mega.privacy.android.feature.sync.domain.usecase.sync.option

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ConsumeSelectedSyncFolderUseCaseImplTest {

    private lateinit var underTest: ConsumeSelectedSyncFolderUseCaseImpl

    private val monitorSelectedMegaFolderUseCase = mock<MonitorSelectedMegaFolderUseCase>()
    private val clearSelectedMegaFolderUseCase = mock<ClearSelectedMegaFolderUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = ConsumeSelectedSyncFolderUseCaseImpl(
            monitorSelectedMegaFolderUseCase = monitorSelectedMegaFolderUseCase,
            clearSelectedMegaFolderUseCase = clearSelectedMegaFolderUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorSelectedMegaFolderUseCase, clearSelectedMegaFolderUseCase)
    }

    @Test
    fun `test that invoke returns the selected folder and then clears it`() = runTest {
        whenever(monitorSelectedMegaFolderUseCase())
            .thenReturn(flowOf(RemoteFolder(id = NodeId(7L), name = "Folder")))

        assertThat(underTest()).isEqualTo(NodeId(7L))
        inOrder(monitorSelectedMegaFolderUseCase, clearSelectedMegaFolderUseCase) {
            verify(monitorSelectedMegaFolderUseCase).invoke()
            verify(clearSelectedMegaFolderUseCase).invoke()
        }
    }

    @Test
    fun `test that invoke returns null and clears when no folder is selected`() = runTest {
        whenever(monitorSelectedMegaFolderUseCase()).thenReturn(flowOf(null))

        assertThat(underTest()).isNull()
        verify(clearSelectedMegaFolderUseCase).invoke()
    }
}
