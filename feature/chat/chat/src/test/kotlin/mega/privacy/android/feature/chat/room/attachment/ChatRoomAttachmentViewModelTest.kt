package mega.privacy.android.feature.chat.room.attachment

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.chat.message.AttachContactsUseCase
import mega.privacy.android.domain.usecase.chat.message.AttachNodeUseCase
import mega.privacy.android.domain.usecase.chat.message.SendGiphyMessageUseCase
import mega.privacy.android.domain.usecase.file.TakePersistableReadPermissionUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ChatRoomAttachmentViewModelTest {

    private lateinit var underTest: ChatRoomAttachmentViewModel
    private lateinit var applicationScope: CoroutineScope

    private val takePersistableReadPermissionUseCase = mock<TakePersistableReadPermissionUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val attachNodeUseCase = mock<AttachNodeUseCase>()
    private val attachContactsUseCase = mock<AttachContactsUseCase>()
    private val sendGiphyMessageUseCase = mock<SendGiphyMessageUseCase>()

    private val firstFile = UriPath("content://media/1")
    private val secondFile = UriPath("content://media/2")

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = ChatRoomAttachmentViewModel(
            takePersistableReadPermissionUseCase = takePersistableReadPermissionUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            attachNodeUseCase = attachNodeUseCase,
            attachContactsUseCase = attachContactsUseCase,
            sendGiphyMessageUseCase = sendGiphyMessageUseCase,
            applicationScope = applicationScope,
            chatId = CHAT_ID,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            takePersistableReadPermissionUseCase,
            getNodeByIdUseCase,
            attachNodeUseCase,
            attachContactsUseCase,
            sendGiphyMessageUseCase,
        )
    }

    @ParameterizedTest(name = "pitag trigger {0}")
    @EnumSource(PitagTrigger::class)
    fun `test that onAttachFiles emits a chat upload event for the chat`(
        pitagTrigger: PitagTrigger,
    ) = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onAttachFiles(listOf(firstFile, secondFile), pitagTrigger)

            assertThat(awaitItem().transferEvent).isEqualTo(
                triggered(
                    TransferTriggerEvent.StartChatUpload.Files(
                        chatIds = listOf(CHAT_ID),
                        uris = listOf(firstFile, secondFile),
                        pitagTrigger = pitagTrigger,
                    )
                )
            )
        }
    }

    @Test
    fun `test that onAttachFiles does not emit an event when there are no files`() = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onAttachFiles(emptyList(), PitagTrigger.Picker)

            expectNoEvents()
        }
    }

    @Test
    fun `test that onTransferEventConsumed clears the transfer event`() = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onAttachFiles(listOf(firstFile), PitagTrigger.Picker)
            assertThat(awaitItem().transferEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)

            underTest.onTransferEventConsumed()

            assertThat(awaitItem().transferEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onGalleryFilesPicked takes the read permission before the upload starts`() =
        runTest {
            underTest.uiState.test {
                awaitItem()
                underTest.onGalleryFilesPicked(listOf(firstFile, secondFile))

                assertThat(awaitItem().transferEvent).isEqualTo(
                    triggered(
                        TransferTriggerEvent.StartChatUpload.Files(
                            chatIds = listOf(CHAT_ID),
                            uris = listOf(firstFile, secondFile),
                            pitagTrigger = PitagTrigger.Picker,
                        )
                    )
                )
            }
            verify(takePersistableReadPermissionUseCase).invoke(firstFile)
            verify(takePersistableReadPermissionUseCase).invoke(secondFile)
        }

    @Test
    fun `test that onGalleryFilesPicked starts the upload when the read permission fails`() =
        runTest {
            takePersistableReadPermissionUseCase.stub {
                onBlocking { invoke(firstFile) } doThrow SecurityException("No grant")
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onGalleryFilesPicked(listOf(firstFile))

                assertThat(awaitItem().transferEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
        }

    @Test
    fun `test that onAttachNodes attaches each file node in the order of the selection`() =
        runTest {
            val firstNode = stubFileNode(FIRST_NODE_ID)
            val secondNode = stubFileNode(SECOND_NODE_ID)

            underTest.uiState.test {
                awaitItem()
                underTest.onAttachNodes(listOf(FIRST_NODE_ID, SECOND_NODE_ID))

                expectNoEvents()
            }
            inOrder(attachNodeUseCase) {
                verify(attachNodeUseCase).invoke(CHAT_ID, firstNode)
                verify(attachNodeUseCase).invoke(CHAT_ID, secondNode)
            }
        }

    @Test
    fun `test that onAttachNodes emits the failed event when a node is not a file`() = runTest {
        val fileNode = stubFileNode(FIRST_NODE_ID)
        getNodeByIdUseCase.stub {
            onBlocking { invoke(SECOND_NODE_ID) } doReturn mock<TypedFolderNode>()
        }

        underTest.uiState.test {
            awaitItem()
            underTest.onAttachNodes(listOf(FIRST_NODE_ID, SECOND_NODE_ID))

            assertThat(awaitItem().attachNodesFailedEvent).isEqualTo(triggered)
        }
        verify(attachNodeUseCase).invoke(CHAT_ID, fileNode)
    }

    @Test
    fun `test that onAttachNodes emits the failed event when a node is not found`() = runTest {
        getNodeByIdUseCase.stub { onBlocking { invoke(FIRST_NODE_ID) } doReturn null }

        underTest.uiState.test {
            awaitItem()
            underTest.onAttachNodes(listOf(FIRST_NODE_ID))

            assertThat(awaitItem().attachNodesFailedEvent).isEqualTo(triggered)
        }
        verify(attachNodeUseCase, never()).invoke(any(), any())
    }

    @Test
    fun `test that onAttachNodes attaches the other nodes when one attach fails`() = runTest {
        val firstNode = stubFileNode(FIRST_NODE_ID)
        val secondNode = stubFileNode(SECOND_NODE_ID)
        attachNodeUseCase.stub {
            onBlocking { invoke(CHAT_ID, firstNode) } doThrow RuntimeException("Attach failed")
        }

        underTest.uiState.test {
            awaitItem()
            underTest.onAttachNodes(listOf(FIRST_NODE_ID, SECOND_NODE_ID))

            assertThat(awaitItem().attachNodesFailedEvent).isEqualTo(triggered)
        }
        verify(attachNodeUseCase).invoke(CHAT_ID, secondNode)
    }

    @Test
    fun `test that onAttachNodesFailedEventConsumed clears the failed event`() = runTest {
        getNodeByIdUseCase.stub { onBlocking { invoke(FIRST_NODE_ID) } doReturn null }

        underTest.uiState.test {
            awaitItem()
            underTest.onAttachNodes(listOf(FIRST_NODE_ID))
            assertThat(awaitItem().attachNodesFailedEvent).isEqualTo(triggered)

            underTest.onAttachNodesFailedEventConsumed()

            assertThat(awaitItem().attachNodesFailedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that onAttachContacts attaches the contacts to the chat`() = runTest {
        val emails = listOf("first@mega.nz", "second@mega.nz")

        underTest.onAttachContacts(emails)

        verify(attachContactsUseCase).invoke(CHAT_ID, emails)
    }

    @Test
    fun `test that onAttachContacts does not attach when there are no contacts`() = runTest {
        underTest.onAttachContacts(emptyList())

        verifyNoInteractions(attachContactsUseCase)
    }

    @Test
    fun `test that onSendGiphy sends the GIF to the chat`() = runTest {
        val giphy = Giphy(
            mp4Src = "https://giphy.mega.nz/a.mp4",
            webpSrc = "https://giphy.mega.nz/a.webp",
            title = "title",
            mp4Size = 100,
            webpSize = 200,
            width = 300,
            height = 400,
        )

        underTest.onSendGiphy(giphy)

        verify(sendGiphyMessageUseCase).invoke(
            chatId = CHAT_ID,
            srcMp4 = "https://giphy.mega.nz/a.mp4",
            srcWebp = "https://giphy.mega.nz/a.webp",
            sizeMp4 = 100L,
            sizeWebp = 200L,
            width = 300,
            height = 400,
            title = "title",
        )
    }

    private fun stubFileNode(nodeId: NodeId): TypedFileNode {
        val node = mock<TypedFileNode> { on { id } doReturn nodeId }
        getNodeByIdUseCase.stub { onBlocking { invoke(nodeId) } doReturn node }
        return node
    }

    private companion object {
        const val CHAT_ID = 123L
        val FIRST_NODE_ID = NodeId(1L)
        val SECOND_NODE_ID = NodeId(2L)
    }
}
