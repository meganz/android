package mega.privacy.android.domain.usecase.transfers.active

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.PendingMessageState
import mega.privacy.android.domain.entity.chat.messages.pending.UpdatePendingMessageStateRequest
import mega.privacy.android.domain.entity.chat.messages.pending.UpdatePendingMessageTransferTagRequest
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferAppData
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.chat.message.AttachNodeWithPendingMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.UpdatePendingMessageUseCase
import mega.privacy.android.domain.usecase.file.IsPdfFileUseCase
import mega.privacy.android.domain.usecase.node.GetChildNodeUseCase
import mega.privacy.android.domain.usecase.transfers.uploads.SetNodeAttributesAfterUploadUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HandleChatTransferEventsUseCaseTest {

    private lateinit var underTest: HandleChatTransferEventsUseCase

    private val attachNodeWithPendingMessageUseCase = mock<AttachNodeWithPendingMessageUseCase>()
    private val updatePendingMessageUseCase = mock<UpdatePendingMessageUseCase>()
    private val setNodeAttributesAfterUploadUseCase = mock<SetNodeAttributesAfterUploadUseCase>()
    private val isPdfFileUseCase = mock<IsPdfFileUseCase>()
    private val getChildNodeUseCase = mock<GetChildNodeUseCase>()
    private val applicationScheduler = TestCoroutineScheduler()
    private val applicationScope = CoroutineScope(UnconfinedTestDispatcher(applicationScheduler))

    @BeforeAll
    fun setUp() {
        underTest = HandleChatTransferEventsUseCase(
            attachNodeWithPendingMessageUseCase = attachNodeWithPendingMessageUseCase,
            updatePendingMessageUseCase = updatePendingMessageUseCase,
            setNodeAttributesAfterUploadUseCase = setNodeAttributesAfterUploadUseCase,
            isPdfFileUseCase = isPdfFileUseCase,
            getChildNodeUseCase = getChildNodeUseCase,
            applicationScope = applicationScope,
        )
    }

    @BeforeEach
    fun cleanUp() = runTest {
        reset(
            attachNodeWithPendingMessageUseCase,
            updatePendingMessageUseCase,
            setNodeAttributesAfterUploadUseCase,
            isPdfFileUseCase,
            getChildNodeUseCase,
        )
        whenever(isPdfFileUseCase(any())) doReturn false
    }

    @AfterEach
    fun tearDown() {
        applicationScope.coroutineContext.cancelChildren()
    }

    @Test
    fun `test that invoke sets the node attributes when a finish transfer event is received`() =
        runTest {
            val transfer = createFinishedChatTransfer()

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(setNodeAttributesAfterUploadUseCase).invoke(
                nodeHandle = NODE_HANDLE,
                uriPath = UriPath(LOCAL_PATH),
                appData = transfer.appData,
            )
        }

    @Test
    fun `test that invoke attaches the node before the node attributes are set when the file is not a PDF`() =
        runTest {
            val transfer = createFinishedChatTransfer()
            whenever(setNodeAttributesAfterUploadUseCase(any(), any(), anyOrNull())) doSuspendableAnswer {
                CompletableDeferred<Unit>().await()
            }

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke attaches the node after the node attributes are set when the file is a PDF`() =
        runTest {
            val transfer = createFinishedChatTransfer()
            val nodeAttributesSet = CompletableDeferred<Unit>()
            whenever(isPdfFileUseCase(UriPath(LOCAL_PATH))) doReturn true
            whenever(setNodeAttributesAfterUploadUseCase(any(), any(), anyOrNull())) doSuspendableAnswer {
                nodeAttributesSet.await()
            }

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(attachNodeWithPendingMessageUseCase, never()).invoke(any(), any())

            nodeAttributesSet.complete(Unit)

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke attaches the node when setting the node attributes times out and the file is a PDF`() =
        runTest {
            val transfer = createFinishedChatTransfer()
            whenever(isPdfFileUseCase(UriPath(LOCAL_PATH))) doReturn true
            whenever(setNodeAttributesAfterUploadUseCase(any(), any(), anyOrNull())) doSuspendableAnswer {
                CompletableDeferred<Unit>().await()
            }

            underTest(TransferEvent.TransferFinishEvent(transfer, null))
            applicationScheduler.advanceTimeBy(29.seconds)
            applicationScheduler.runCurrent()

            verify(attachNodeWithPendingMessageUseCase, never()).invoke(any(), any())

            applicationScheduler.advanceTimeBy(2.seconds)
            applicationScheduler.runCurrent()

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke attaches the node at once when checking if the file is a PDF fails`() =
        runTest {
            val transfer = createFinishedChatTransfer()
            whenever(isPdfFileUseCase(UriPath(LOCAL_PATH))) doThrow RuntimeException()
            whenever(setNodeAttributesAfterUploadUseCase(any(), any(), anyOrNull())) doSuspendableAnswer {
                CompletableDeferred<Unit>().await()
            }

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke attaches the node when setting the node attributes fails and the file is a PDF`() =
        runTest {
            val transfer = createFinishedChatTransfer()
            whenever(isPdfFileUseCase(UriPath(LOCAL_PATH))) doReturn true
            whenever(setNodeAttributesAfterUploadUseCase(any(), any(), anyOrNull())) doThrow RuntimeException()

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke attaches the node with the transfer name in the parent folder when the finished transfer has no node handle`() =
        runTest {
            val transfer = createFinishedChatTransferWithoutNodeHandle()
            val existingNode = mock<FileNode> {
                on { id } doReturn NodeId(NODE_HANDLE)
            }
            whenever(getChildNodeUseCase(NodeId(PARENT_HANDLE), FILE_NAME)) doReturn existingNode

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(attachNodeWithPendingMessageUseCase).invoke(PENDING_MESSAGE_ID, NodeId(NODE_HANDLE))
        }

    @Test
    fun `test that invoke updates the pending message to error uploading when the finished transfer has no node handle and the node is not found`() =
        runTest {
            val transfer = createFinishedChatTransferWithoutNodeHandle()
            whenever(getChildNodeUseCase(NodeId(PARENT_HANDLE), FILE_NAME)) doReturn null

            underTest(TransferEvent.TransferFinishEvent(transfer, null))

            verify(updatePendingMessageUseCase).invoke(
                UpdatePendingMessageStateRequest(
                    PENDING_MESSAGE_ID,
                    PendingMessageState.ERROR_UPLOADING
                )
            )
            verifyNoInteractions(attachNodeWithPendingMessageUseCase)
        }

    private fun createFinishedChatTransferWithoutNodeHandle() = mock<Transfer> {
        on { transferType } doReturn TransferType.CHAT_UPLOAD
        on { nodeHandle } doReturn -1L
        on { parentHandle } doReturn PARENT_HANDLE
        on { fileName } doReturn FILE_NAME
        on { localPath } doReturn LOCAL_PATH
        on { appData } doReturn listOf(TransferAppData.ChatUpload(PENDING_MESSAGE_ID))
    }

    private fun createFinishedChatTransfer() = mock<Transfer> {
        on { transferType } doReturn TransferType.CHAT_UPLOAD
        on { nodeHandle } doReturn NODE_HANDLE
        on { localPath } doReturn LOCAL_PATH
        on { appData } doReturn listOf(TransferAppData.ChatUpload(PENDING_MESSAGE_ID))
    }

    @Test
    fun `test that node is attached when a finish transfer event with pending message id is received`() =
        runTest {
            testAttachOnFinishEventWithPendingMessageId()
        }

    private val testAttachOnFinishEventWithPendingMessageId: VerifyCallsAfterTransferEvent by lazy {
        val pendingMessageId = 1231L
        val nodeHandle = 4561L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { this.transferType } doReturn TransferType.CHAT_UPLOAD
            on { this.nodeHandle } doReturn nodeHandle
            on { this.localPath } doReturn LOCAL_PATH
            on { this.appData } doReturn appData
        }

        VerifyCallsAfterTransferEvent(
            name = "finishEventWithPendingMessageId",
            TransferEvent.TransferFinishEvent(transfer, null)
        ) {
            verify(attachNodeWithPendingMessageUseCase).invoke(
                pendingMessageId,
                NodeId(nodeHandle),
            )
        }
    }

    @Test
    fun `test that not chat transfer events are filtered out`() =
        runTest {
            testNotChatEventFilteredOut()
        }

    private val testNotChatEventFilteredOut by lazy {
        val pendingMessageId = 1242L
        val nodeHandle = 4572L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { this.transferType } doReturn TransferType.GENERAL_UPLOAD
            on { this.nodeHandle } doReturn nodeHandle
            on { this.appData } doReturn appData
        }
        VerifyCallsAfterTransferEvent(
            name = "notChatEvent",
            TransferEvent.TransferFinishEvent(transfer, null),
            verifyNotWantedCalls = {
                verifyNoInteractions(attachNodeWithPendingMessageUseCase)
                verifyNoInteractions(updatePendingMessageUseCase)
            })
    }

    @Test
    fun `test that not transfer finish events are filtered out`() =
        runTest {
            testNoTransferFinishEventFilteredOut()
        }

    private val testNoTransferFinishEventFilteredOut by lazy {
        val pendingMessageId = 1253L
        val nodeHandle = 4563L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { this.transferType } doReturn TransferType.CHAT_UPLOAD
            on { this.nodeHandle } doReturn nodeHandle
            on { this.appData } doReturn appData
        }

        VerifyCallsAfterTransferEvent(
            name = "noTransferFinishEvent",
            TransferEvent.TransferUpdateEvent(transfer),
            verifyNotWantedCalls = {
                verifyNoInteractions(attachNodeWithPendingMessageUseCase)
                verifyNoInteractions(updatePendingMessageUseCase)
            })
    }

    @Test
    fun `test that pending message is updated to error attaching when an exception occurs while attaching the node`() =
        runTest {
            testExceptionAttaching()
        }

    private val testExceptionAttaching by lazy {
        val pendingMessageId = 1234L
        val nodeHandle = 4564L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { this.transferType } doReturn TransferType.CHAT_UPLOAD
            on { this.nodeHandle } doReturn nodeHandle
            on { this.localPath } doReturn LOCAL_PATH
            on { this.appData } doReturn appData
        }
        VerifyCallsAfterTransferEvent(
            name = "testException",
            transferEvent = TransferEvent.TransferFinishEvent(transfer, null),
            stub = {
                whenever(
                    attachNodeWithPendingMessageUseCase.invoke(
                        pendingMessageId,
                        NodeId(nodeHandle),
                    )
                ).thenThrow(RuntimeException())
            },
        ) {
            verify(updatePendingMessageUseCase).invoke(
                UpdatePendingMessageStateRequest(
                    pendingMessageId,
                    PendingMessageState.ERROR_ATTACHING
                )
            )
        }
    }

    @Test
    fun `test that pending message is updated to error uploading when finish event has an error`() =
        runTest {
            testErrorUploading()
        }

    private val testErrorUploading by lazy {
        val pendingMessageId = 1235L
        val nodeHandle = 4565L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { this.transferType } doReturn TransferType.CHAT_UPLOAD
            on { this.nodeHandle } doReturn nodeHandle
            on { this.appData } doReturn appData
        }
        VerifyCallsAfterTransferEvent(
            name = "testErrorUploading",
            TransferEvent.TransferFinishEvent(transfer, mock()),
            verifyNotWantedCalls = {
                verifyNoInteractions(attachNodeWithPendingMessageUseCase)
            }
        ) {
            verify(updatePendingMessageUseCase).invoke(
                UpdatePendingMessageStateRequest(
                    pendingMessageId,
                    PendingMessageState.ERROR_UPLOADING
                )
            )
        }
    }

    @Test
    fun `test that uniqueId are updated when start event is received`() =
        runTest {
            testUniqueId()
        }

    private val testUniqueId by lazy {
        val pendingMessageId = 1236L
        val uniqueId = 34386L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val transfer = mock<Transfer> {
            on { it.transferType } doReturn TransferType.CHAT_UPLOAD
            on { it.uniqueId } doReturn uniqueId
            on { it.appData } doReturn appData
        }
        VerifyCallsAfterTransferEvent(
            name = "testUniqueId",
            TransferEvent.TransferStartEvent(transfer)
        ) {
            verify(updatePendingMessageUseCase).invoke(
                UpdatePendingMessageTransferTagRequest(
                    pendingMessageId,
                    uniqueId,
                    PendingMessageState.UPLOADING
                )
            )
        }
    }

    @Test
    fun `test that pending message node is attached if already uploaded event is received`() =
        runTest {
            testAttachAlreadyUploaded()
        }

    private val testAttachAlreadyUploaded by lazy {
        val pendingMessageId = 1237L
        val nodeHandle = 127L
        val appData = listOf(
            TransferAppData.Geolocation(345.4, 45.34),
            TransferAppData.ChatUpload(pendingMessageId)
        )
        val transfer = mock<Transfer> {
            on { it.transferType } doReturn TransferType.CHAT_UPLOAD
            on { it.isFinished } doReturn true
            on { it.appData } doReturn appData
            on { it.isAlreadyTransferred } doReturn true
            on { it.nodeHandle } doReturn nodeHandle
            on { it.localPath } doReturn LOCAL_PATH
        }
        VerifyCallsAfterTransferEvent(
            name = "testAttachAlreadyUploaded",
            mock<TransferEvent.TransferFinishEvent> {
                on { it.transfer } doReturn transfer
            }
        ) {
            verify(attachNodeWithPendingMessageUseCase).invoke(
                pendingMessageId,
                NodeId(nodeHandle),
            )
        }
    }

    @Test
    fun `test that pending message is updated to error uploading when a temporary error is received`() =
        runTest {
            testTemporaryError()
        }

    private val testTemporaryError by lazy {
        val pendingMessageId = 1238L
        val appData = listOf(TransferAppData.ChatUpload(pendingMessageId))
        val folderTransfer = mock<Transfer> {
            on { it.transferType } doReturn TransferType.CHAT_UPLOAD
            on { isFolderTransfer } doReturn true
            on { it.appData } doReturn appData
        }
        VerifyCallsAfterTransferEvent(
            name = "testTemporaryError",
            mock<TransferEvent.TransferTemporaryErrorEvent> {
                on { transfer } doReturn folderTransfer //to avoid checking isAlreadyTransferredEvent
            }
        ) {
            verify(updatePendingMessageUseCase).invoke(
                UpdatePendingMessageStateRequest(
                    pendingMessageId,
                    PendingMessageState.ERROR_UPLOADING
                )
            )
        }
    }

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class TestMultipleArguments {
        @ParameterizedTest
        @MethodSource("providePairs")
        fun `test that 2 events are handled correctly`(
            verifyCallsAfterTransferEventList: List<VerifyCallsAfterTransferEvent>,
        ) = runTest {
            verifyCallsAfterTransferEventList()
        }

        @ParameterizedTest
        @MethodSource("provideTriplets")
        fun `test that 3 events are handled correctly`(
            verifyCallsAfterTransferEventList: List<VerifyCallsAfterTransferEvent>,
        ) = runTest {
            verifyCallsAfterTransferEventList()
        }

        @ParameterizedTest
        @MethodSource("provideQuads")
        fun `test that 4 events are handled correctly`(
            verifyCallsAfterTransferEventList: List<VerifyCallsAfterTransferEvent>,
        ) = runTest {
            verifyCallsAfterTransferEventList()
        }

        private fun providePairs() = allIndividualTests.createPermutations(2)
        private fun provideTriplets() = allIndividualTests.createPermutations(3)
        private fun provideQuads() = allIndividualTests.createPermutations(4)

        private val allIndividualTests = listOf(
            testAttachOnFinishEventWithPendingMessageId,
            testNotChatEventFilteredOut,
            testNoTransferFinishEventFilteredOut,
            testExceptionAttaching,
            testErrorUploading,
            testUniqueId,
            testAttachAlreadyUploaded,
            testTemporaryError
        )

        private fun List<VerifyCallsAfterTransferEvent>.createPermutations(size: Int): List<List<VerifyCallsAfterTransferEvent>> {
            if (size == 0) return listOf(emptyList())
            if (size > this.size) throw IllegalArgumentException("Can't create permutations with more elements than the original list")

            return this.flatMap { element ->
                val remaining = this - element
                remaining.createPermutations(size - 1).map { sublist ->
                    listOf(element) + sublist
                }
            }
        }
    }

    inner class VerifyCallsAfterTransferEvent(
        val name: String,
        val transferEvent: TransferEvent,
        val stub: suspend () -> Unit = {},
        val verifyNotWantedCalls: suspend () -> Unit = {},
        val verifyCalls: suspend () -> Unit = {},
    ) {
        suspend operator fun invoke() {
            stub()
            underTest(transferEvent)

            verifyCalls()
            verifyNotWantedCalls()
        }

        override fun toString() = name
    }

    private suspend operator fun List<VerifyCallsAfterTransferEvent>.invoke() {
        this.forEach { it.stub() }
        underTest(*this.map { it.transferEvent }.toTypedArray())
        this.forEach {
            it.verifyCalls()
        }
    }

    private companion object {
        const val PENDING_MESSAGE_ID = 1230L
        const val NODE_HANDLE = 4560L
        const val LOCAL_PATH = "content://file.pdf"
        const val PARENT_HANDLE = 7890L
        const val FILE_NAME = "image.jpg"
    }
}
