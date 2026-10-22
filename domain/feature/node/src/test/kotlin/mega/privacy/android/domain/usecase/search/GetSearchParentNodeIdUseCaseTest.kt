package mega.privacy.android.domain.usecase.search

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.di.NodeSourcePolicyModule
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.repository.SearchRepository
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class GetSearchParentNodeIdUseCaseTest {

    private val searchRepository: SearchRepository = mock {
        onBlocking { getInvalidHandle() } doReturn NodeId(-1L)
    }

    private val underTest = GetSearchParentNodeIdUseCase(
        searchRepository = searchRepository,
        nodeSourcePolicyRegistry = NodeSourcePolicyRegistryImpl(
            NodeSourcePolicyModule.provideBuiltInNodeSourcePolicies()
        ),
    )

    @Test
    fun `test that invoke returns the folder the user is in`() = runTest {
        val actual = underTest(NodeSourceType.CLOUD_DRIVE, NodeId(5L))

        assertThat(actual).isEqualTo(NodeId(5L))
    }

    @Test
    fun `test that invoke returns the root node at the cloud drive root`() = runTest {
        whenever(searchRepository.getRootNodeId()).thenReturn(NodeId(1L))

        val actual = underTest(NodeSourceType.CLOUD_DRIVE, NodeId(-1L))

        assertThat(actual).isEqualTo(NodeId(1L))
    }

    @Test
    fun `test that invoke returns the rubbish node at the rubbish bin root`() = runTest {
        whenever(searchRepository.getRubbishNodeId()).thenReturn(NodeId(2L))

        val actual = underTest(NodeSourceType.RUBBISH_BIN, NodeId(-1L))

        assertThat(actual).isEqualTo(NodeId(2L))
    }

    @Test
    fun `test that invoke returns the backups node at the backups root`() = runTest {
        whenever(searchRepository.getBackUpNodeId()).thenReturn(NodeId(3L))

        val actual = underTest(NodeSourceType.BACKUPS, NodeId(-1L))

        assertThat(actual).isEqualTo(NodeId(3L))
    }

    @Test
    fun `test that invoke returns null at a root that holds no children of its own`() = runTest {
        val actual = underTest(NodeSourceType.INCOMING_SHARES, NodeId(-1L))

        assertThat(actual).isNull()
    }
}
