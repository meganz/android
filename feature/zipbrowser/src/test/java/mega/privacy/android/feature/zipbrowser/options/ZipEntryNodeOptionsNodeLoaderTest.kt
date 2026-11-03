package mega.privacy.android.feature.zipbrowser.options

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNode
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeRequest
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipEntryNodeOptionsNodeLoaderTest {

    private lateinit var underTest: ZipEntryNodeOptionsNodeLoader

    private val getZipArchiveIndexUseCase = mock<GetZipArchiveIndexUseCase>()
    private val zipEntryNodeMapper = mock<ZipEntryNodeMapper>()

    private val zipFilePath = "/storage/archive.zip"
    private val entry = ZipArchiveEntry(
        index = 0,
        path = "docs/notes.txt",
        name = "notes.txt",
        parentPath = "docs",
        size = 12L,
        modificationTime = 0L,
        isDirectory = false,
        isEncrypted = false,
        isNameDecodable = true,
    )
    private val index = ZipArchiveIndex(zipFilePath, mapOf(entry.path to entry), false)

    @BeforeAll
    fun setUp() {
        underTest = ZipEntryNodeOptionsNodeLoader(
            getZipArchiveIndexUseCase = getZipArchiveIndexUseCase,
            zipEntryNodeMapper = zipEntryNodeMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getZipArchiveIndexUseCase, zipEntryNodeMapper)
    }

    @Test
    fun `test that supportedSourceTypes returns zip browser`() {
        assertThat(underTest.supportedSourceTypes).containsExactly(NodeSourceType.ZIP_BROWSER)
    }

    @Test
    fun `test that load returns the entry node from the zip file index`() = runTest {
        val node = mock<ZipEntryTypedFileNode>()
        whenever(getZipArchiveIndexUseCase(zipFilePath)).thenReturn(index)
        whenever(zipEntryNodeMapper(entry, index)).thenReturn(node)

        assertThat(underTest.load(request(zipFilePath, entry.path)))
            .isEqualTo(NodeOptionsNode(node = node, isOwnedByAnotherUser = false))
    }

    @Test
    fun `test that load returns null when the entry is not in the zip file index`() = runTest {
        whenever(getZipArchiveIndexUseCase(zipFilePath)).thenReturn(index)

        assertThat(underTest.load(request(zipFilePath, "missing.txt"))).isNull()
        verifyNoInteractions(zipEntryNodeMapper)
    }

    @Test
    fun `test that load returns null without reading the index when zipEntryPath is null`() =
        runTest {
            assertThat(underTest.load(request(zipFilePath, zipEntryPath = null))).isNull()
            verifyNoInteractions(getZipArchiveIndexUseCase)
        }

    @Test
    fun `test that load returns null when getZipArchiveIndexUseCase throws`() = runTest {
        whenever(getZipArchiveIndexUseCase(any())).thenThrow(RuntimeException())

        assertThat(underTest.load(request(zipFilePath, entry.path))).isNull()
    }

    private fun request(zipFilePath: String?, zipEntryPath: String?) = NodeOptionsNodeRequest(
        nodeId = NodeId(0L),
        chatId = null,
        msgId = null,
        publicLinkUrl = null,
        localFilePath = null,
        serializedData = null,
        zipFilePath = zipFilePath,
        zipEntryPath = zipEntryPath,
    )
}
