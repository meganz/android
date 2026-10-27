package mega.privacy.android.domain.usecase.chat

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.ChatRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetCachedChatFilesFolderIdUseCaseTest {

    private lateinit var underTest: GetCachedChatFilesFolderIdUseCase

    private val chatRepository = mock<ChatRepository>()

    @BeforeEach
    fun setup() {
        reset(chatRepository)
        underTest = GetCachedChatFilesFolderIdUseCase(chatRepository)
    }

    @Test
    fun `test that invoke returns null when the repository has no cached folder id`() {
        whenever(chatRepository.getCachedChatFilesFolderId()).thenReturn(null)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns the cached folder id from the repository`() {
        val nodeId = NodeId(123L)
        whenever(chatRepository.getCachedChatFilesFolderId()).thenReturn(nodeId)

        assertThat(underTest()).isEqualTo(nodeId)
    }
}
