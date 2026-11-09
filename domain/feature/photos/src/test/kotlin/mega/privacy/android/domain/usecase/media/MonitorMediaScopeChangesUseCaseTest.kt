package mega.privacy.android.domain.usecase.media

import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorMediaScopeChangesUseCaseTest {
    private lateinit var underTest: MonitorMediaScopeChangesUseCase

    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorMediaScopeChangesUseCase(
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorNodeUpdatesUseCase)
    }

    @Test
    fun `test that invoke emits when a media file changes`() = runTest {
        val image = fileNode(isImage = true)
        whenever(monitorNodeUpdatesUseCase()) doReturn
                flowOf(nodeUpdate(image, NodeChanges.Favourite))

        underTest().test {
            awaitItem()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits when a folder moves`() = runTest {
        val folder = mock<FolderNode>()
        whenever(monitorNodeUpdatesUseCase()) doReturn flowOf(nodeUpdate(folder, NodeChanges.Parent))

        underTest().test {
            awaitItem()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke does not emit when a non media file changes its favourite flag`() =
        runTest {
            val pdf = fileNode(isImage = false)
            whenever(monitorNodeUpdatesUseCase()) doReturn
                    flowOf(nodeUpdate(pdf, NodeChanges.Favourite))

            underTest().test {
                awaitComplete()
            }
        }

    @Test
    fun `test that invoke emits when a non media file is renamed`() = runTest {
        val pdf = fileNode(isImage = false)
        whenever(monitorNodeUpdatesUseCase()) doReturn flowOf(nodeUpdate(pdf, NodeChanges.Name))

        underTest().test {
            awaitItem()
            awaitComplete()
        }
    }

    private fun fileNode(isImage: Boolean): FileNode {
        val fileType = if (isImage) {
            StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
        } else {
            PdfFileTypeInfo
        }
        return mock { on { type } doReturn fileType }
    }

    private fun nodeUpdate(node: Node, change: NodeChanges) = NodeUpdate(mapOf(node to listOf(change)))
}
