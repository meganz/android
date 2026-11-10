package mega.privacy.android.data.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.mapper.node.NodeMapper
import mega.privacy.android.data.mapper.recentactions.RecentActionBucketMapper
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.RecentActionBucketUnTyped
import mega.privacy.android.domain.entity.node.FileNode
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaRecentActionBucket
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RecentActionBucketMapperTest {
    private lateinit var underTest: RecentActionBucketMapper

    private val nodeMapper = mock<NodeMapper>()

    private val recentActionBucket = mock<MegaRecentActionBucket> {
        on { id }.thenReturn("identifier")
        on { timestamp }.thenReturn(12L)
        on { userEmail }.thenReturn("something@email.com")
        on { parentHandle }.thenReturn(1L)
        on { isUpdate }.thenReturn(true)
        on { isMedia }.thenReturn(false)
    }

    @Before
    fun setUp() {
        underTest = RecentActionBucketMapper(nodeMapper)
    }

    @Test
    fun `test that mapper returns correct value`() = runTest {
        whenever(
            nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), any())
        ).thenReturn(mock<FileNode>())
        val actual = underTest.invoke(
            megaRecentActionBucket = recentActionBucket,
            megaNodes = listOf(mock(), mock()),
            offlineItems = emptyMap(),
        )
        assertThat(actual).isInstanceOf(RecentActionBucketUnTyped::class.java)
        assertThat(actual.id).isEqualTo(recentActionBucket.id)
        assertThat(actual.timestamp).isEqualTo(recentActionBucket.timestamp)
        assertThat(actual.userEmail).isEqualTo(recentActionBucket.userEmail)
        assertThat(actual.parentNodeId.longValue).isEqualTo(recentActionBucket.parentHandle)
        assertThat(actual.isUpdate).isEqualTo(recentActionBucket.isUpdate)
        assertThat(actual.isMedia).isEqualTo(recentActionBucket.isMedia)
        assertThat(actual.nodes.size).isEqualTo(2)
    }

    @Test
    fun `test that invoke passes the offline information of each node to nodeMapper`() = runTest {
        val savedNode = mock<MegaNode> { on { handle }.thenReturn(10L) }
        val notSavedNode = mock<MegaNode> { on { handle }.thenReturn(20L) }
        val offline = Offline(
            id = 1,
            handle = "10",
            path = "/",
            name = "file.txt",
            parentId = -1,
            type = Offline.FILE,
            origin = Offline.OTHER,
            handleIncoming = "",
        )
        whenever(
            nodeMapper(any(), any(), any(), anyOrNull(), anyOrNull(), any())
        ).thenReturn(mock<FileNode>())

        underTest.invoke(
            megaRecentActionBucket = recentActionBucket,
            megaNodes = listOf(savedNode, notSavedNode),
            offlineItems = mapOf(offline.handle to offline),
        )

        verify(nodeMapper).invoke(
            megaNode = eq(savedNode),
            fromFolderLink = any(),
            requireSerializedData = any(),
            offline = eq(offline),
            syncedNodeIds = anyOrNull(),
            excludeSensitives = any(),
        )
        verify(nodeMapper).invoke(
            megaNode = eq(notSavedNode),
            fromFolderLink = any(),
            requireSerializedData = any(),
            offline = isNull(),
            syncedNodeIds = anyOrNull(),
            excludeSensitives = any(),
        )
    }
}
