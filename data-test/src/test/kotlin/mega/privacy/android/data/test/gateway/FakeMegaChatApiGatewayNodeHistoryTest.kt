package mega.privacy.android.data.test.gateway

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.model.ChatNodeHistoryUpdate
import mega.privacy.android.data.test.stub.StubMegaChatMessage
import nz.mega.sdk.MegaChatApi
import nz.mega.sdk.MegaChatMessage
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Documents how [FakeMegaChatApiGateway] feeds the app's node history pipeline: the node history
 * seeded in [mega.privacy.android.data.test.state.FakeChatState.nodeHistory] is delivered through
 * `loadAttachments` with the SDK's callback sequence, read through `getMessageFromNodeHistory`
 * and updated by `revokeAttachmentMessage`.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FakeMegaChatApiGatewayNodeHistoryTest {

    private lateinit var underTest: FakeMegaChatApiGateway

    @BeforeEach
    fun setUp() {
        underTest = FakeMegaChatApiGateway()
    }

    private fun seedAttachments(chatId: Long, vararg msgIds: Long) = msgIds.map { msgId ->
        StubMegaChatMessage(
            msgId = msgId,
            type = MegaChatMessage.TYPE_NODE_ATTACHMENT,
            timestamp = msgId,
        ).also { underTest.chatState.addNodeHistoryMessage(chatId, it) }
    }

    @Test
    fun `test that loadAttachments delivers the seeded node history newest first followed by a null terminator`() =
        runTest {
            val (oldest, middle, newest) = seedAttachments(CHAT_ID, 1L, 2L, 3L)

            underTest.monitorNodeHistory(CHAT_ID).test {
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Opened)

                underTest.loadAttachments(CHAT_ID, 32)

                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(newest))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(middle))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(oldest))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))
            }
        }

    @Test
    fun `test that loadAttachments returns SOURCE_LOCAL when seeded attachments are delivered`() {
        seedAttachments(CHAT_ID, 1L)

        assertThat(underTest.loadAttachments(CHAT_ID, 32)).isEqualTo(MegaChatApi.SOURCE_LOCAL)
    }

    @Test
    fun `test that loadAttachments limits a batch to count and continues from it on the next call`() =
        runTest {
            val (oldest, middle, newest) = seedAttachments(CHAT_ID, 1L, 2L, 3L)

            underTest.monitorNodeHistory(CHAT_ID).test {
                awaitItem()

                underTest.loadAttachments(CHAT_ID, 2)
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(newest))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(middle))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))

                underTest.loadAttachments(CHAT_ID, 2)
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(oldest))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))
            }
        }

    @Test
    fun `test that loadAttachments returns SOURCE_NONE and rewinds when the node history is exhausted`() =
        runTest {
            val (only) = seedAttachments(CHAT_ID, 1L)

            underTest.monitorNodeHistory(CHAT_ID).test {
                awaitItem()
                underTest.loadAttachments(CHAT_ID, 32)
                skipItems(2)

                assertThat(underTest.loadAttachments(CHAT_ID, 32))
                    .isEqualTo(MegaChatApi.SOURCE_NONE)
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))

                underTest.loadAttachments(CHAT_ID, 32)
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(only))
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))
            }
        }

    @Test
    fun `test that loadAttachments emits only the null terminator and returns SOURCE_NONE when no node history is seeded`() =
        runTest {
            underTest.monitorNodeHistory(CHAT_ID).test {
                awaitItem()

                assertThat(underTest.loadAttachments(CHAT_ID, 32))
                    .isEqualTo(MegaChatApi.SOURCE_NONE)
                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))
                expectNoEvents()
            }
        }

    @Test
    fun `test that getMessageFromNodeHistory returns the seeded attachment when its id matches`() {
        val (_, second) = seedAttachments(CHAT_ID, 1L, 2L)

        assertThat(underTest.getMessageFromNodeHistory(CHAT_ID, 2L)).isSameInstanceAs(second)
        assertThat(underTest.getMessageFromNodeHistory(OTHER_CHAT_ID, 2L)).isNull()
    }

    @Test
    fun `test that revokeAttachmentMessage removes the attachment and emits Deleted when it is in the node history`() =
        runTest {
            val (first) = seedAttachments(CHAT_ID, 1L, 2L)

            underTest.monitorNodeHistory(CHAT_ID).test {
                awaitItem()

                underTest.revokeAttachmentMessage(CHAT_ID, 2L)

                assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Deleted(2L))
                assertThat(underTest.chatState.nodeHistory[CHAT_ID]).containsExactly(first)
            }
        }

    @Test
    fun `test that revokeAttachmentMessage emits nothing when the attachment is not in the node history`() =
        runTest {
            seedAttachments(CHAT_ID, 1L)

            underTest.monitorNodeHistory(CHAT_ID).test {
                awaitItem()

                underTest.revokeAttachmentMessage(CHAT_ID, 9L)

                expectNoEvents()
            }
        }

    @Test
    fun `test that resetToDefaults rewinds the node history cursor`() = runTest {
        seedAttachments(CHAT_ID, 1L)
        underTest.loadAttachments(CHAT_ID, 32)

        underTest.resetToDefaults()
        val (seededAgain) = seedAttachments(CHAT_ID, 5L)

        underTest.monitorNodeHistory(CHAT_ID).test {
            awaitItem()
            underTest.loadAttachments(CHAT_ID, 32)
            assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(seededAgain))
            assertThat(awaitItem()).isEqualTo(ChatNodeHistoryUpdate.Loaded(null))
        }
    }

    private companion object {
        const val CHAT_ID = 1L
        const val OTHER_CHAT_ID = 2L
    }
}
