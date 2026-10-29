package mega.privacy.mobile.home.presentation.pinned.mapper

import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class PinnedItemLocationMapperTest {
    private lateinit var underTest: PinnedItemLocationMapper

    private val rootNodeId = NodeId(1L)
    private val rootNode = folder(rootNodeId, "Cloud Drive")

    @BeforeEach
    fun setUp() {
        underTest = PinnedItemLocationMapper()
    }

    @Test
    fun `test that invoke returns Incoming shares when an incoming share has no parent`() {
        val node = file(isIncomingShare = true)

        assertThat(underTest(node, parent = null, rootNodeId = rootNodeId))
            .isEqualTo(LocalizedText.StringRes(sharedR.string.general_title_incoming_shares))
    }

    @Test
    fun `test that invoke returns Cloud drive when the parent is the root node`() {
        assertThat(underTest(file(), parent = rootNode, rootNodeId = rootNodeId))
            .isEqualTo(LocalizedText.StringRes(sharedR.string.general_section_cloud_drive))
    }

    @Test
    fun `test that invoke returns Cloud drive when a node that is not shared has no parent`() {
        assertThat(underTest(file(), parent = null, rootNodeId = rootNodeId))
            .isEqualTo(LocalizedText.StringRes(sharedR.string.general_section_cloud_drive))
    }

    @Test
    fun `test that invoke returns the parent name when the parent is a folder`() {
        val parent = folder(NodeId(2L), "Documents")

        assertThat(underTest(file(), parent = parent, rootNodeId = rootNodeId))
            .isEqualTo(LocalizedText.Literal("Documents"))
    }

    @Test
    fun `test that invoke returns the parent name when the root node is unknown`() {
        assertThat(underTest(file(), parent = rootNode, rootNodeId = null))
            .isEqualTo(LocalizedText.Literal("Cloud Drive"))
    }

    private fun folder(id: NodeId, name: String) = mock<FolderNode> {
        on { this.id } doReturn id
        on { this.name } doReturn name
    }

    private fun file(isIncomingShare: Boolean = false) = mock<TypedFileNode> {
        on { this.id } doReturn NodeId(99L)
        on { this.isIncomingShare } doReturn isIncomingShare
    }
}
