package mega.privacy.android.domain.usecase.node.namecollision

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeNameCollision
import mega.privacy.android.domain.entity.node.NodeNameCollisionType
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsCopyToOriginUseCaseTest {
    private lateinit var underTest: IsCopyToOriginUseCase

    private val getNodeByHandleUseCase = mock<GetNodeByHandleUseCase>()

    private val nodeHandle = 1L
    private val parentHandle = 2L

    @BeforeAll
    fun setUp() {
        underTest = IsCopyToOriginUseCase(
            getNodeByHandleUseCase = getNodeByHandleUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getNodeByHandleUseCase)
    }

    @Test
    fun `test that invoke returns false when the default collision is not a copy`() = runTest {
        val collision = defaultCollision(type = NodeNameCollisionType.MOVE)

        assertThat(underTest(collision)).isFalse()
        verifyNoInteractions(getNodeByHandleUseCase)
    }

    @Test
    fun `test that invoke returns false when the collision is a chat collision`() = runTest {
        val collision = NodeNameCollision.Chat(
            collisionHandle = 3L,
            nodeHandle = nodeHandle,
            name = "name",
            size = 0L,
            childFolderCount = 0,
            childFileCount = 0,
            lastModified = 0L,
            parentHandle = parentHandle,
            isFile = true,
            chatId = 4L,
            messageId = 5L,
        )

        assertThat(underTest(collision)).isFalse()
        verifyNoInteractions(getNodeByHandleUseCase)
    }

    @Test
    fun `test that invoke returns false when the collision is a file link collision`() = runTest {
        val collision = NodeNameCollision.FileLink(
            collisionHandle = 3L,
            nodeHandle = nodeHandle,
            name = "name",
            size = 0L,
            childFolderCount = 0,
            childFileCount = 0,
            lastModified = 0L,
            parentHandle = parentHandle,
            isFile = true,
            serializedData = "serialized",
        )

        assertThat(underTest(collision)).isFalse()
        verifyNoInteractions(getNodeByHandleUseCase)
    }

    @Test
    fun `test that invoke returns true when the default node is found in the target parent`() =
        runTest {
            val node = nodeIn(parentHandle)
            whenever(getNodeByHandleUseCase(nodeHandle, true)).thenReturn(node)

            assertThat(underTest(defaultCollision())).isTrue()
        }

    @Test
    fun `test that invoke returns false when the default node is found in another parent`() =
        runTest {
            val node = nodeIn(99L)
            whenever(getNodeByHandleUseCase(nodeHandle, true)).thenReturn(node)

            assertThat(underTest(defaultCollision())).isFalse()
        }

    @Test
    fun `test that invoke returns false when the default node is not found by handle`() = runTest {
        whenever(getNodeByHandleUseCase(nodeHandle, true)).thenReturn(null)

        assertThat(underTest(defaultCollision())).isFalse()
    }

    @Test
    fun `test that invoke returns false when the default node lookup fails`() = runTest {
        whenever(getNodeByHandleUseCase(nodeHandle, true)).thenThrow(RuntimeException("error"))

        assertThat(underTest(defaultCollision())).isFalse()
    }

    private fun defaultCollision(
        type: NodeNameCollisionType = NodeNameCollisionType.COPY,
    ) = NodeNameCollision.Default(
        collisionHandle = 3L,
        nodeHandle = nodeHandle,
        name = "name",
        size = 0L,
        childFolderCount = 0,
        childFileCount = 0,
        lastModified = 0L,
        parentHandle = parentHandle,
        isFile = true,
        type = type,
    )

    private fun nodeIn(parent: Long) = mock<FileNode> {
        on { parentId } doReturn NodeId(parent)
    }
}
