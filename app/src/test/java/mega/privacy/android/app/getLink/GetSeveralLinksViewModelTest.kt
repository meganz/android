package mega.privacy.android.app.getLink

import android.content.Context
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_NONE_SENSITIVE
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_WARNING_TYPE_FOLDER
import mega.privacy.android.app.getLink.GetLinkActivity.Companion.HIDDEN_NODE_WARNING_TYPE_LINKS
import mega.privacy.android.app.getLink.data.LinkItem
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.HasSensitiveDescendantUseCase
import mega.privacy.android.domain.usecase.HasSensitiveInheritedUseCase
import mega.privacy.android.domain.usecase.node.ExportNodesUseCase
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaNode
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyVararg
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class GetSeveralLinksViewModelTest {
    private lateinit var underTest: GetSeveralLinksViewModel

    private val megaApi = mock<MegaApiAndroid>()
    private val exportNodesUseCase = mock<ExportNodesUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val hasSensitiveInheritedUseCase = mock<HasSensitiveInheritedUseCase>()
    private val hasSensitiveDescendantUseCase = mock<HasSensitiveDescendantUseCase>()

    @BeforeEach
    fun setUp() {
        initUnderTest()
    }

    private fun initUnderTest() {
        underTest = GetSeveralLinksViewModel(
            megaApi = megaApi,
            exportNodesUseCase = exportNodesUseCase,
            hasSensitiveDescendantUseCase = hasSensitiveDescendantUseCase,
            hasSensitiveInheritedUseCase = hasSensitiveInheritedUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            context = mock(),
            get1On1ChatIdUseCase = mock(),
            sendTextMessageUseCase = mock(),
        )
    }

    @AfterEach
    fun resetMocks() {
        reset(
            megaApi,
            exportNodesUseCase,
            getNodeByIdUseCase,
            hasSensitiveDescendantUseCase,
            hasSensitiveInheritedUseCase
        )
    }

    @Test
    fun `test that hasSensitiveItems updated the value is HIDDEN_NODE_NONE_SENSITIVE when exportedData is not null`() =
        runTest {
            val handles = listOf(10000L, 20000L, 30000L)
            val nodeIds = handles.map { NodeId(it) }
            val typedNodes = nodeIds.map { nodeId ->
                mock<TypedFileNode> {
                    on { id }.thenReturn(nodeId)
                    on { exportedData }.thenReturn(mock())
                }
            }
            typedNodes.onEachIndexed { index, node ->
                whenever(getNodeByIdUseCase(nodeIds[index])).thenReturn(node)
            }

            underTest.checkSensitiveItems(handles)

            underTest.hasSensitiveItemsFlow.test {
                assertThat(awaitItem()).isEqualTo(HIDDEN_NODE_NONE_SENSITIVE)
            }
        }

    @Test
    fun `test that hasSensitiveItems updated the value is HIDDEN_NODE_WARNING_TYPE_LINKS when isMarkedSensitive is true`() =
        runTest {
            val handles = listOf(10000L, 20000L, 30000L)
            val nodeIds = handles.map { NodeId(it) }
            val typedNodes = nodeIds.map { nodeId ->
                mock<TypedFileNode> {
                    on { id }.thenReturn(nodeId)
                    on { isMarkedSensitive }.thenReturn(true)
                }
            }
            typedNodes.onEachIndexed { index, node ->
                whenever(getNodeByIdUseCase(nodeIds[index])).thenReturn(node)
            }

            underTest.checkSensitiveItems(handles)

            underTest.hasSensitiveItemsFlow.test {
                assertThat(awaitItem()).isEqualTo(HIDDEN_NODE_WARNING_TYPE_LINKS)
            }
        }

    @Test
    fun `test that hasSensitiveItems updated the value is HIDDEN_NODE_WARNING_TYPE_LINKS when hasSensitiveInheritedUseCase returns true`() =
        runTest {
            val handles = listOf(10000L, 20000L, 30000L)
            val nodeIds = handles.map { NodeId(it) }
            val typedNodes = nodeIds.map { nodeId ->
                mock<TypedFileNode> {
                    on { id }.thenReturn(nodeId)
                }
            }
            typedNodes.onEachIndexed { index, node ->
                whenever(getNodeByIdUseCase(nodeIds[index])).thenReturn(node)
            }
            whenever(hasSensitiveInheritedUseCase(nodeIds[0])).thenReturn(true)

            underTest.checkSensitiveItems(handles)

            underTest.hasSensitiveItemsFlow.test {
                assertThat(awaitItem()).isEqualTo(HIDDEN_NODE_WARNING_TYPE_LINKS)
            }
        }

    @Test
    fun `test that hasSensitiveItems updated the value is HIDDEN_NODE_WARNING_TYPE_FOLDER`() =
        runTest {
            val handles = listOf(10000L, 20000L, 30000L)
            val nodeIds = handles.map { NodeId(it) }
            val typedNodes = nodeIds.map { nodeId ->
                mock<TypedFolderNode> {
                    on { id }.thenReturn(nodeId)
                    on { isMarkedSensitive }.thenReturn(false)
                }
            }
            typedNodes.onEachIndexed { index, node ->
                whenever(getNodeByIdUseCase(nodeIds[index])).thenReturn(node)
                whenever(hasSensitiveDescendantUseCase(nodeIds[index])).thenReturn(true)
            }
            whenever(hasSensitiveInheritedUseCase(any())).thenReturn(false)

            underTest.checkSensitiveItems(handles)

            underTest.hasSensitiveItemsFlow.test {
                assertThat(awaitItem()).isEqualTo(HIDDEN_NODE_WARNING_TYPE_FOLDER)
            }
        }

    @Test
    fun `test that getLinkItems emits the exported link when exportNodesUseCase returns it`() =
        runTest {
            val handle = 1L
            val link = "https://mega.nz/file/abc"
            val node = mock<MegaNode> {
                on { this.handle } doReturn handle
                on { isExported } doReturn false
                on { name } doReturn "file.txt"
                on { size } doReturn 10L
            }
            val context = mock<Context> {
                on { getString(any()) } doReturn "Links"
                on { getString(any(), anyVararg()) } doReturn "10 B"
            }
            whenever(megaApi.getNodeByHandle(handle)).thenReturn(node)
            whenever(exportNodesUseCase(any(), any())).thenReturn(mapOf(handle to link))

            underTest.initNodes(longArrayOf(handle), context)

            val links = underTest.getLinkItems().value?.filterIsInstance<LinkItem.Data>()
            assertThat(links?.map { it.link }).containsExactly(link)
            assertThat(underTest.getExportingNodes().value).isFalse()
        }

    @Test
    fun `test that getExportingNodes is false when initNodes has no node to export`() {
        val context = mock<Context> {
            on { getString(any()) } doReturn "Links"
        }

        assertThat(underTest.getExportingNodes().value).isNull()
        underTest.initNodes(longArrayOf(), context)

        assertThat(underTest.getExportingNodes().value).isFalse()
    }
}
