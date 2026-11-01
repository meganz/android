package mega.privacy.android.core.nodecomponents.action.share

import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.MultipleNodesActionProvider
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.model.ZipFileTypedNode
import mega.privacy.android.domain.entity.node.TypedFileNode
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipFileNodeShareStrategyTest {

    private lateinit var underTest: ZipFileNodeShareStrategy

    private val cloudNodeShareStrategy = mock<CloudNodeShareStrategy>()
    private val shareIntentLauncher = mock<ShareIntentLauncher>()
    private val provider = mock<SingleNodeActionProvider>()

    @TempDir
    lateinit var tempDir: File

    @BeforeAll
    fun setUp() {
        underTest = ZipFileNodeShareStrategy(
            cloudNodeShareStrategy = cloudNodeShareStrategy,
            shareIntentLauncher = shareIntentLauncher,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(cloudNodeShareStrategy, shareIntentLauncher)
    }

    @Test
    fun `test that share single shares the zip entry file when the file exists`() = runTest {
        val file = File(tempDir, "entry.txt").apply { writeText("content") }
        val node = ZipFileTypedNode(file)

        underTest.share(node, provider)

        verify(shareIntentLauncher).shareFile(node, file, provider)
    }

    @Test
    fun `test that share single does not start a share when the zip entry file does not exist`() =
        runTest {
            val node = ZipFileTypedNode(File(tempDir, "missing.txt"))

            underTest.share(node, provider)

            verifyNoInteractions(shareIntentLauncher, cloudNodeShareStrategy)
        }

    @Test
    fun `test that share single does not start a share when the node is not a zip entry`() =
        runTest {
            underTest.share(mock<TypedFileNode>(), provider)

            verifyNoInteractions(shareIntentLauncher, cloudNodeShareStrategy)
        }

    @Test
    fun `test that share multiple shares the nodes as cloud nodes`() = runTest {
        val nodes = listOf(mock<TypedFileNode>(), mock<TypedFileNode>())
        val multipleProvider = mock<MultipleNodesActionProvider>()

        underTest.share(nodes, multipleProvider)

        verify(cloudNodeShareStrategy).share(nodes, multipleProvider)
        verifyNoInteractions(shareIntentLauncher)
    }
}
