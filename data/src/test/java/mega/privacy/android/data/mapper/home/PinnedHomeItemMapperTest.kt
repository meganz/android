package mega.privacy.android.data.mapper.home

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.mapper.node.TypedNodeMapper
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaPinnedItem
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class PinnedHomeItemMapperTest {
    private lateinit var underTest: PinnedHomeItemMapper

    private val typedNodeMapper = mock<TypedNodeMapper>()

    @BeforeEach
    fun setUp() {
        underTest = PinnedHomeItemMapper(typedNodeMapper = typedNodeMapper)
    }

    @Test
    fun `test that invoke maps every field of the pinned item`() = runTest {
        val megaNode = mock<MegaNode>()
        val typedNode = mock<TypedFolderNode>()
        whenever(typedNodeMapper(megaNode = megaNode, folderTypeData = null)).thenReturn(typedNode)
        val pinnedItem = createPinnedItem(megaNode = megaNode)

        val result = underTest(pinnedItem)

        assertThat(result).isEqualTo(
            PinnedHomeItem(
                nodeId = NodeId(123L),
                position = 2,
                pinnedAt = 1_700_000_000L,
                isAccessible = true,
                node = typedNode,
            )
        )
    }

    @Test
    fun `test that invoke maps a null node when the SDK has none to report`() = runTest {
        val pinnedItem = createPinnedItem(megaNode = null, isAccessible = false)

        val result = underTest(pinnedItem)

        assertThat(result.node).isNull()
        assertThat(result.isAccessible).isFalse()
        verifyNoInteractions(typedNodeMapper)
    }

    @Test
    fun `test that invoke maps a null node when the node cannot be mapped`() = runTest {
        val megaNode = mock<MegaNode>()
        whenever(typedNodeMapper(megaNode = megaNode, folderTypeData = null)).thenReturn(null)

        val result = underTest(createPinnedItem(megaNode = megaNode))

        assertThat(result.node).isNull()
    }

    private fun createPinnedItem(
        megaNode: MegaNode?,
        isAccessible: Boolean = true,
    ) = mock<MegaPinnedItem> {
        on { nodeHandle } doReturn 123L
        on { position } doReturn 2
        on { timestamp } doReturn 1_700_000_000L
        on { this.isAccessible } doReturn isAccessible
        on { this.megaNode } doReturn megaNode
    }
}
