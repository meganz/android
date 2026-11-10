package mega.privacy.android.data.mapper.node

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.StringListMapper
import mega.privacy.android.data.mapper.node.label.NodeLabelMapper
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaSyncList
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class FolderNodeMapperTest {
    private lateinit var underTest: FolderNodeMapper

    private val megaApiGateway = mock<MegaApiGateway>()
    private val megaApiFolderGateway = mock<MegaApiFolderGateway>()
    private val fetChildrenMapper = mock<FetchChildrenMapper>()
    private val stringListMapper = mock<StringListMapper>()
    private val nodeLabelMapper = mock<NodeLabelMapper>()

    @BeforeEach
    fun setUp() {
        val syncList = mock<MegaSyncList> { on { size() } doReturn 0 }
        whenever(megaApiGateway.getSyncs()).thenReturn(syncList)
        whenever(fetChildrenMapper(any(), any())).thenReturn(mock())
        runBlocking {
            whenever(megaApiGateway.isSensitiveInherited(any())).thenReturn(false)
            whenever(megaApiGateway.isInRubbish(any())).thenReturn(false)
            whenever(megaApiGateway.isPendingShare(any())).thenReturn(false)
            whenever(megaApiGateway.isNodeS4Container(any())).thenReturn(false)
            whenever(megaApiGateway.getNumVersions(any())).thenReturn(1)
        }
        underTest = FolderNodeMapper(
            megaApiGateway = megaApiGateway,
            megaApiFolderGateway = megaApiFolderGateway,
            fetChildrenMapper = fetChildrenMapper,
            stringListMapper = stringListMapper,
            nodeLabelMapper = nodeLabelMapper,
            folderChildInfoMapper = FolderChildInfoMapper(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            megaApiGateway,
            megaApiFolderGateway,
            fetChildrenMapper,
            stringListMapper,
            nodeLabelMapper,
        )
    }

    @ParameterizedTest(name = "excludeSensitives: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke asks the SDK for the child counts once with the sensitivity flag`(
        excludeSensitives: Boolean,
    ) = runTest {
        val megaNode = megaNode()
        val info = sdkInfo(folders = 2, files = 5)
        whenever(
            megaApiGateway.getFolderDirectChildInfo(
                node = megaNode,
                excludeSensitives = excludeSensitives,
                queryMimeTypeNum = false,
            )
        ).thenReturn(info)

        val actual = map(megaNode, excludeSensitives = excludeSensitives)

        assertThat(actual.childFolderCount).isEqualTo(2)
        assertThat(actual.childFileCount).isEqualTo(5)
        verify(megaApiGateway).getFolderDirectChildInfo(any(), any(), any())
        verify(megaApiFolderGateway, never()).getFolderDirectChildInfo(any(), any())
    }

    @Test
    fun `test that invoke reads the child counts of a folder link node from the folder link api`() =
        runTest {
            val megaNode = megaNode()
            val info = sdkInfo(folders = 1, files = 3)
            whenever(
                megaApiFolderGateway.getFolderDirectChildInfo(
                    node = megaNode,
                    queryMimeTypeNum = false,
                )
            ).thenReturn(info)

            val actual = map(megaNode, fromFolderLink = true, excludeSensitives = true)

            assertThat(actual.childFolderCount).isEqualTo(1)
            assertThat(actual.childFileCount).isEqualTo(3)
            verify(megaApiGateway, never()).getFolderDirectChildInfo(any(), any(), any())
        }

    @Test
    fun `test that invoke maps the child counts to zero when the SDK reports an error`() = runTest {
        val megaNode = megaNode()
        val info = sdkInfo(error = MegaError.API_ENOENT, folders = 2, files = 5)
        whenever(megaApiGateway.getFolderDirectChildInfo(any(), any(), any())).thenReturn(info)

        val actual = map(megaNode)

        assertThat(actual.childFolderCount).isEqualTo(0)
        assertThat(actual.childFileCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke maps the child counts to zero when the SDK does not answer`() = runTest {
        val megaNode = megaNode()
        whenever(megaApiGateway.getFolderDirectChildInfo(any(), any(), any())).thenReturn(null)

        val actual = map(megaNode)

        assertThat(actual.childFolderCount).isEqualTo(0)
        assertThat(actual.childFileCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke leaves sensitive children in the counts by default`() = runTest {
        val megaNode = megaNode()
        val info = sdkInfo(folders = 0, files = 0)
        whenever(megaApiGateway.getFolderDirectChildInfo(any(), any(), any())).thenReturn(info)

        underTest(
            megaNode = megaNode,
            fromFolderLink = false,
            requireSerializedData = false,
            isAvailableOffline = false,
        )

        verify(megaApiGateway).getFolderDirectChildInfo(
            node = megaNode,
            excludeSensitives = false,
            queryMimeTypeNum = false,
        )
    }

    private suspend fun map(
        megaNode: MegaNode,
        fromFolderLink: Boolean = false,
        excludeSensitives: Boolean = false,
    ) = underTest(
        megaNode = megaNode,
        fromFolderLink = fromFolderLink,
        requireSerializedData = false,
        isAvailableOffline = false,
        excludeSensitives = excludeSensitives,
    )

    private fun megaNode(): MegaNode = mock {
        on { handle } doReturn 1L
        on { parentHandle } doReturn 2L
        on { restoreHandle } doReturn MegaApiJava.INVALID_HANDLE
        on { name } doReturn "folder"
        on { base64Handle } doReturn "AQ"
        on { isFolder } doReturn true
    }

    private fun sdkInfo(
        error: Int = MegaError.API_OK,
        folders: Int,
        files: Int,
    ) = mock<MegaFolderChildInfo> {
        on { this.error } doReturn error
        on { numFolders } doReturn folders
        on { numFiles } doReturn files
        on { totalNum } doReturn folders + files
    }
}
