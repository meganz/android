package mega.privacy.android.feature.chat.sharedfiles.model

import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class SharedFilesUiStateTest {

    @Test
    fun `test that canDelete is true when every selected message is mine and deletable`() {
        val underTest = data(item(1L), item(2L), item(3L, isMine = false))

        assertThat(underTest.canDelete(listOf(1L, 2L))).isTrue()
    }

    @Test
    fun `test that canDelete is false when a selected message is not mine`() {
        val underTest = data(item(1L), item(2L, isMine = false))

        assertThat(underTest.canDelete(listOf(1L, 2L))).isFalse()
    }

    @Test
    fun `test that canDelete is false when a selected message is not deletable`() {
        val underTest = data(item(1L), item(2L, isDeletable = false))

        assertThat(underTest.canDelete(listOf(1L, 2L))).isFalse()
    }

    @Test
    fun `test that canDelete is false when a selected message is not loaded`() {
        val underTest = data(item(1L))

        assertThat(underTest.canDelete(listOf(1L, 2L))).isFalse()
    }

    @Test
    fun `test that canDelete is false when nothing is selected`() {
        val underTest = data(item(1L))

        assertThat(underTest.canDelete(emptyList())).isFalse()
    }

    @Test
    fun `test that canDelete is false when the chat does not allow deleting`() {
        val underTest = data(item(1L), canDelete = false)

        assertThat(underTest.canDelete(listOf(1L))).isFalse()
    }

    private fun data(vararg items: SharedFileMessage, canDelete: Boolean = true) =
        SharedFilesUiState.Data(
            items = items.toList().toImmutableList(),
            hasMore = false,
            isLoadingMore = false,
            availableActions = SharedFilesAvailableActions(
                canDownload = true,
                canSaveOffline = true,
                canImport = true,
                canForward = true,
                canDelete = canDelete,
            ),
            transferEvent = consumed(),
            nameCollisionEvent = consumed(),
            actionResultEvent = consumed(),
            paywallEvent = consumed,
            openFileEvent = consumed(),
        )

    private fun item(messageId: Long, isMine: Boolean = true, isDeletable: Boolean = true) =
        SharedFileMessage(
            messageId = messageId,
            sender = if (isMine) SharedFileSender.Me else SharedFileSender.Participant("Name"),
            timestamp = messageId,
            isDeletable = isDeletable,
            file = mock<ChatDefaultFile>(),
        )
}
