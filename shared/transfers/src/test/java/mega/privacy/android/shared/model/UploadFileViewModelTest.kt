package mega.privacy.android.shared.model

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.StorageStateEvent
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.node.FileNameCollision
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.MonitorStorageStateEventUseCase
import mega.privacy.android.domain.usecase.file.CheckFileNameCollisionsUseCase
import mega.privacy.android.domain.usecase.file.FilePrepareUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.MonitorStorageOverQuotaUseCase
import mega.privacy.android.shared.transfers.model.UploadFileViewModel
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UploadFileViewModelTest {
    private lateinit var viewModel: UploadFileViewModel

    private val filePrepareUseCase = mock<FilePrepareUseCase>()
    private val monitorStorageStateEventUseCase = mock<MonitorStorageStateEventUseCase>()
    private val checkFileNameCollisionsUseCase = mock<CheckFileNameCollisionsUseCase>()
    private val getRootNodeUseCase = mock<GetRootNodeUseCase>()
    private val monitorStorageOverQuotaUseCase = mock<MonitorStorageOverQuotaUseCase>()

    @BeforeEach
    fun setUp() {
        reset(monitorStorageOverQuotaUseCase)
        whenever(monitorStorageOverQuotaUseCase()).thenReturn(flowOf(false))
        viewModel = UploadFileViewModel(
            filePrepareUseCase = filePrepareUseCase,
            monitorStorageStateEventUseCase = monitorStorageStateEventUseCase,
            checkFileNameCollisionsUseCase = checkFileNameCollisionsUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            monitorStorageOverQuotaUseCase = monitorStorageOverQuotaUseCase,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that proceedUris triggers overQuotaEvent when storage state is PayWall`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val parentNodeId = NodeId(123L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall))

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        val uiState = viewModel.uiState.value
        assertThat(uiState.overQuotaEvent).isInstanceOf(StateEvent.Triggered::class.java)
    }

    @Test
    fun `test that proceedUris uses parentNodeId when it is not -1L`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val parentNodeId = NodeId(456L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = emptyList<FileNameCollision>()

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        verify(checkFileNameCollisionsUseCase).invoke(entities, parentNodeId, PitagTrigger.Picker)
    }

    @Test
    fun `test that proceedUris uses root node when parentNodeId is -1L`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val parentNodeId = NodeId(-1L)
        val rootNodeId = NodeId(789L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = emptyList<FileNameCollision>()
        val rootNode = mock<TypedNode>().stub {
            on { id } doReturn rootNodeId
        }

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(getRootNodeUseCase()).thenReturn(rootNode)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        verify(checkFileNameCollisionsUseCase).invoke(entities, rootNodeId, PitagTrigger.Picker)
    }

    @Test
    fun `test that proceedUris uses NodeId(-1L) when root node is null`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val parentNodeId = NodeId(-1L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = emptyList<FileNameCollision>()

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(getRootNodeUseCase()).thenReturn(null)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        verify(checkFileNameCollisionsUseCase).invoke(entities, NodeId(-1L), PitagTrigger.Picker)
    }

    @Test
    fun `test that proceedUris triggers nameCollisionEvent when collisions exist`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val parentNodeId = NodeId(123L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = listOf(
            FileNameCollision(
                collisionHandle = 1L,
                name = "test.txt",
                size = 1024L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 1234567890L,
                parentHandle = 123L,
                isFile = true,
                renameName = null,
                path = UriPath("/test.txt"),
                pitagTrigger = PitagTrigger.Picker,
            )
        )

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        val uiState = viewModel.uiState.value
        assertThat(uiState.nameCollisionEvent).isInstanceOf(StateEventWithContentTriggered::class.java)
        assertThat((uiState.nameCollisionEvent as StateEventWithContentTriggered).content).isEqualTo(
            collisions
        )
    }

    @Test
    fun `test that proceedUris triggers startUploadEvent for files without collisions`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test1.txt"
            },
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test2.txt"
            }
        )
        val parentNodeId = NodeId(123L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(
            mock<DocumentEntity>().stub { on { uri } doReturn UriPath("/test1.txt") },
            mock<DocumentEntity>().stub { on { uri } doReturn UriPath("/test2.txt") }
        )
        val collisions = listOf(
            FileNameCollision(
                collisionHandle = 1L,
                name = "test1.txt",
                size = 1024L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 1234567890L,
                parentHandle = 123L,
                isFile = true,
                renameName = null,
                path = UriPath("/test1.txt"),
                pitagTrigger = PitagTrigger.Picker,
            )
        )

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        val uiState = viewModel.uiState.value
        assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentTriggered::class.java)

        val startUploadEvent =
            (uiState.startUploadEvent as StateEventWithContentTriggered).content
        assertThat(startUploadEvent).isInstanceOf(TransferTriggerEvent.StartUpload.Files::class.java)

        val filesEvent = startUploadEvent as TransferTriggerEvent.StartUpload.Files
        assertThat(filesEvent.pathsAndNames).containsKey("/test2.txt")
        assertThat(filesEvent.pathsAndNames).doesNotContainKey("/test1.txt")
        assertThat(filesEvent.destinationId).isEqualTo(parentNodeId)
    }

    @Test
    fun `test that proceedUris triggers startUploadEvent for all files when no collisions`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test1.txt"
                },
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test2.txt"
                }
            )
            val parentNodeId = NodeId(123L)
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            val entities = listOf(
                mock<DocumentEntity>().stub { on { uri } doReturn UriPath("/test1.txt") },
                mock<DocumentEntity>().stub { on { uri } doReturn UriPath("/test2.txt") }
            )
            val collisions = emptyList<FileNameCollision>()

            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
            whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

            viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

            val uiState = viewModel.uiState.value
            assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentTriggered::class.java)

            val startUploadEvent =
                (uiState.startUploadEvent as StateEventWithContentTriggered).content
            assertThat(startUploadEvent).isInstanceOf(TransferTriggerEvent.StartUpload.Files::class.java)

            val filesEvent = startUploadEvent as TransferTriggerEvent.StartUpload.Files
            assertThat(filesEvent.pathsAndNames).containsKey("/test1.txt")
            assertThat(filesEvent.pathsAndNames).containsKey("/test2.txt")
            assertThat(filesEvent.destinationId).isEqualTo(parentNodeId)
        }

    @Test
    fun `test that proceedUris triggers uploadErrorEvent when checkFileNameCollisionsUseCase fails`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            )
            val parentNodeId = NodeId(123L)
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            val entities = listOf(mock<DocumentEntity>())
            val exception = RuntimeException("Collision check failed")

            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
            whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenThrow(exception)

            viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

            val uiState = viewModel.uiState.value
            assertThat(uiState.uploadErrorEvent).isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat((uiState.uploadErrorEvent as StateEventWithContentTriggered).content).isEqualTo(
                exception
            )
        }

    @Test
    fun `test that proceedDocuments triggers startUploadEvent without preparing the files`() =
        runTest {
            reset(filePrepareUseCase)
            val parentNodeId = NodeId(123L)
            val document = DocumentEntity(
                name = "note.txt",
                size = 5L,
                lastModified = 0L,
                uri = UriPath("/data/user/0/mega/cache/note.txt"),
            )
            whenever(monitorStorageStateEventUseCase())
                .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.Green)))
            whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(emptyList())

            viewModel.proceedDocuments(listOf(document), parentNodeId, PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            val filesEvent = (uiState.startUploadEvent as StateEventWithContentTriggered).content
                    as TransferTriggerEvent.StartUpload.Files
            assertThat(filesEvent.pathsAndNames).containsExactly(document.uri.value, null)
            assertThat(filesEvent.destinationId).isEqualTo(parentNodeId)
            assertThat(filesEvent.pitagTrigger).isEqualTo(PitagTrigger.ShareFromApp)
            assertThat(uiState.isProcessing).isTrue()
            verifyNoInteractions(filePrepareUseCase)
        }

    @Test
    fun `test that proceedDocuments triggers nameCollisionEvent when collisions exist`() = runTest {
        val document = DocumentEntity(
            name = "note.txt",
            size = 5L,
            lastModified = 0L,
            uri = UriPath("/cache/note.txt"),
        )
        val collisions = listOf(
            FileNameCollision(
                collisionHandle = 1L,
                name = "note.txt",
                size = 5L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 0L,
                parentHandle = 123L,
                isFile = true,
                renameName = null,
                path = UriPath("/cache/note.txt"),
                pitagTrigger = PitagTrigger.ShareFromApp,
            )
        )
        whenever(monitorStorageStateEventUseCase())
            .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.Green)))
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedDocuments(listOf(document), NodeId(123L), PitagTrigger.ShareFromApp)

        val uiState = viewModel.uiState.value
        assertThat((uiState.nameCollisionEvent as StateEventWithContentTriggered).content)
            .isEqualTo(collisions)
        assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
    }

    @Test
    fun `test that proceedDocuments triggers overQuotaEvent when storage state is PayWall`() =
        runTest {
            val document = DocumentEntity(
                name = "note.txt",
                size = 5L,
                lastModified = 0L,
                uri = UriPath("/cache/note.txt"),
            )
            whenever(monitorStorageStateEventUseCase())
                .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall)))

            viewModel.proceedDocuments(listOf(document), NodeId(123L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.overQuotaEvent).isInstanceOf(StateEvent.Triggered::class.java)
            assertThat(uiState.isProcessing).isFalse()
        }

    @Test
    fun `test that proceedDocuments triggers uploadErrorEvent and resets isProcessing when processing fails`() =
        runTest {
            val document = DocumentEntity(
                name = "note.txt",
                size = 5L,
                lastModified = 0L,
                uri = UriPath("/cache/note.txt"),
            )
            val exception = RuntimeException("Collision check failed")
            whenever(monitorStorageStateEventUseCase())
                .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.Green)))
            whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenThrow(exception)

            viewModel.proceedDocuments(listOf(document), NodeId(123L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat((uiState.uploadErrorEvent as StateEventWithContentTriggered).content)
                .isEqualTo(exception)
            assertThat(uiState.isProcessing).isFalse()
        }

    @Test
    fun `test that proceedLocalPaths uploads a file by its path without preparing it`(
        @TempDir tempDir: File,
    ) = runTest {
        reset(filePrepareUseCase)
        val file = File(tempDir, "a.txt").apply { writeText("abc") }
        val parentNodeId = NodeId(123L)
        stubGreenStorageWithoutCollisions()

        viewModel.proceedLocalPaths(
            listOf(file.absolutePath),
            parentNodeId,
            PitagTrigger.ShareFromApp,
        )

        val filesEvent = startedFilesEvent()
        assertThat(filesEvent.pathsAndNames).containsExactly(file.absolutePath, null)
        assertThat(filesEvent.destinationId).isEqualTo(parentNodeId)
        verifyNoInteractions(filePrepareUseCase)
    }

    @Test
    fun `test that proceedLocalPaths uploads a folder by its path to keep its structure`(
        @TempDir tempDir: File,
    ) = runTest {
        val folder = File(tempDir, "photos").apply { mkdirs() }
        File(folder, "a.jpg").writeText("a")
        File(folder, "trip").mkdirs()
        stubGreenStorageWithoutCollisions()

        viewModel.proceedLocalPaths(
            listOf(folder.absolutePath),
            NodeId(123L),
            PitagTrigger.ShareFromApp,
        )

        assertThat(startedFilesEvent().pathsAndNames).containsExactly(folder.absolutePath, null)
        verify(checkFileNameCollisionsUseCase).invoke(
            listOf(
                DocumentEntity(
                    name = "photos",
                    size = folder.length(),
                    lastModified = folder.lastModified(),
                    uri = UriPath(folder.absolutePath),
                    isFolder = true,
                    numFiles = 1,
                    numFolders = 1,
                )
            ),
            NodeId(123L),
            PitagTrigger.ShareFromApp,
        )
    }

    @Test
    fun `test that proceedLocalPaths triggers uploadErrorEvent when no path exists`(
        @TempDir tempDir: File,
    ) = runTest {
        stubGreenStorageWithoutCollisions()

        viewModel.proceedLocalPaths(
            listOf(File(tempDir, "missing.txt").absolutePath),
            NodeId(123L),
            PitagTrigger.ShareFromApp,
        )

        val uiState = viewModel.uiState.value
        assertThat(uiState.uploadErrorEvent)
            .isInstanceOf(StateEventWithContentTriggered::class.java)
        assertThat(uiState.startUploadEvent)
            .isInstanceOf(StateEventWithContentConsumed::class.java)
        assertThat(uiState.isProcessing).isFalse()
    }

    @Test
    fun `test that proceedLocalPaths triggers overQuotaEvent when storage state is PayWall`(
        @TempDir tempDir: File,
    ) = runTest {
        val file = File(tempDir, "a.txt").apply { writeText("abc") }
        whenever(monitorStorageStateEventUseCase())
            .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall)))

        viewModel.proceedLocalPaths(
            listOf(file.absolutePath),
            NodeId(123L),
            PitagTrigger.ShareFromApp,
        )

        assertThat(viewModel.uiState.value.overQuotaEvent)
            .isInstanceOf(StateEvent.Triggered::class.java)
    }

    @Test
    fun `test that proceedUris uploads nothing when file preparation rejects a path of the app private storage`() =
        runTest {
            val uri = mock<Uri> {
                on { toString() } doReturn PRIVATE_FILE_URI
            }
            whenever(monitorStorageStateEventUseCase())
                .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.Green)))
            whenever(filePrepareUseCase(listOf(UriPath(PRIVATE_FILE_URI)))).thenReturn(emptyList())

            viewModel.proceedUris(listOf(uri), NodeId(123L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.uploadErrorEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat(uiState.startUploadEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }

    private suspend fun stubGreenStorageWithoutCollisions() {
        whenever(monitorStorageStateEventUseCase())
            .thenReturn(MutableStateFlow(StorageStateEvent(1L, StorageState.Green)))
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(emptyList())
    }

    private fun startedFilesEvent() =
        (viewModel.uiState.value.startUploadEvent as StateEventWithContentTriggered).content
                as TransferTriggerEvent.StartUpload.Files

    @Test
    fun `test that onConsumeOverQuotaEvent consumes the overQuotaEvent`() {
        // First trigger the event
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall))
        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)

        viewModel.proceedUris(
            listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            ),
            NodeId(123L),
            PitagTrigger.Picker,
        )

        // Verify event is triggered
        assertThat(viewModel.uiState.value.overQuotaEvent).isInstanceOf(StateEvent.Triggered::class.java)

        // Now consume it
        viewModel.onConsumeOverQuotaEvent()

        // Verify event is consumed
        assertThat(viewModel.uiState.value.overQuotaEvent).isInstanceOf(StateEvent.Consumed::class.java)
    }

    @Test
    fun `test that onConsumeNameCollisionEvent consumes the nameCollisionEvent`() = runTest {
        // First trigger the event
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = listOf(
            FileNameCollision(
                collisionHandle = 1L,
                name = "test.txt",
                size = 1024L,
                childFolderCount = 0,
                childFileCount = 0,
                lastModified = 1234567890L,
                parentHandle = 123L,
                isFile = true,
                renameName = null,
                path = UriPath("/test.txt"),
                pitagTrigger = PitagTrigger.Picker,
            )
        )

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(
            uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            ),
            parentNodeId = NodeId(123L),
            pitagTrigger = PitagTrigger.Picker,
        )

        // Verify event is triggered
        assertThat(viewModel.uiState.value.nameCollisionEvent).isInstanceOf(
            StateEventWithContentTriggered::class.java
        )

        // Now consume it
        viewModel.onConsumeNameCollisionEvent()

        // Verify event is consumed
        assertThat(viewModel.uiState.value.nameCollisionEvent).isInstanceOf(
            StateEventWithContentConsumed::class.java
        )
    }

    @Test
    fun `test that onConsumeStartUploadEvent consumes the startUploadEvent`() = runTest {
        // First trigger the event
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = emptyList<FileNameCollision>()

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(
            listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            ),
            NodeId(123L),
            PitagTrigger.Picker,
        )

        // Verify event is triggered
        assertThat(viewModel.uiState.value.startUploadEvent).isInstanceOf(
            StateEventWithContentTriggered::class.java
        )

        // Now consume it
        viewModel.onConsumeStartUploadEvent()

        // Verify event is consumed
        assertThat(viewModel.uiState.value.startUploadEvent).isInstanceOf(
            StateEventWithContentConsumed::class.java
        )
    }

    @Test
    fun `test that proceedUris triggers uploadErrorEvent and resets isProcessing when no files can be prepared`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))

            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>()))
                .thenReturn(emptyList<DocumentEntity>())

            viewModel.proceedUris(uris, NodeId(123L), PitagTrigger.Picker)

            val uiState = viewModel.uiState.value
            assertThat(uiState.isProcessing).isFalse()
            assertThat(uiState.uploadErrorEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat((uiState.uploadErrorEvent as StateEventWithContentTriggered).content)
                .isInstanceOf(IllegalStateException::class.java)
            assertThat(uiState.startUploadEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }

    @Test
    fun `test that attachFilesToChat triggers overQuotaEvent when storage state is PayWall`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/file.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)

            viewModel.attachFilesToChat(uris, listOf(10L, 11L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.overQuotaEvent).isInstanceOf(StateEvent.Triggered::class.java)
            assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }

    @Test
    fun `test that attachFilesToChat triggers storageOverQuotaEvent and does not start the upload when storage is over quota`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/file.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Red))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(monitorStorageOverQuotaUseCase()).thenReturn(flowOf(true))

            viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.storageOverQuotaEvent).isInstanceOf(StateEvent.Triggered::class.java)
            assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
            assertThat(uiState.isProcessing).isFalse()
        }

    @Test
    fun `test that onConsumeStorageOverQuotaEvent consumes the storageOverQuotaEvent`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/file.txt"
            }
        )
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Red))
        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(monitorStorageOverQuotaUseCase()).thenReturn(flowOf(true))
        viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

        viewModel.onConsumeStorageOverQuotaEvent()

        assertThat(viewModel.uiState.value.storageOverQuotaEvent)
            .isInstanceOf(StateEvent.Consumed::class.java)
    }

    @Test
    fun `test that attachFilesToChat triggers a StartChatUpload Files event with the given chat ids and uris`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/a.txt"
                },
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/b.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(
                listOf(
                    documentEntity("content://com.example.provider/a.txt"),
                    documentEntity("content://com.example.provider/b.txt"),
                )
            )

            viewModel.attachFilesToChat(uris, listOf(10L, 11L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.startUploadEvent).isInstanceOf(StateEventWithContentTriggered::class.java)
            val event = (uiState.startUploadEvent as StateEventWithContentTriggered).content
            assertThat(event).isInstanceOf(TransferTriggerEvent.StartChatUpload.Files::class.java)
            val chatUpload = event as TransferTriggerEvent.StartChatUpload.Files
            assertThat(chatUpload.chatIds).containsExactly(10L, 11L).inOrder()
            assertThat(chatUpload.uris.map { it.value })
                .containsExactly(
                    "content://com.example.provider/a.txt",
                    "content://com.example.provider/b.txt",
                ).inOrder()
            assertThat(chatUpload.pitagTrigger).isEqualTo(PitagTrigger.ShareFromApp)
        }

    @Test
    fun `test that attachFilesToChat only forwards the uris that file preparation accepts`() =
        runTest {
            val benignUri = "content://com.example.provider/a.txt"
            val privateUri = "file:///data/data/mega.privacy.android.app/shared_prefs/x.xml"
            val uris = listOf(
                mock<Uri> { on { toString() } doReturn benignUri },
                mock<Uri> { on { toString() } doReturn privateUri },
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(listOf(UriPath(benignUri), UriPath(privateUri))))
                .thenReturn(listOf(documentEntity(benignUri)))

            viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

            val event = (viewModel.uiState.value.startUploadEvent as StateEventWithContentTriggered)
                .content as TransferTriggerEvent.StartChatUpload.Files
            assertThat(event.uris).containsExactly(UriPath(benignUri))
        }

    @Test
    fun `test that attachFilesToChat triggers uploadErrorEvent and resets isProcessing when no files can be prepared`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "file:///data/data/mega.privacy.android.app/x.db"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>()))
                .thenReturn(emptyList<DocumentEntity>())

            viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.isProcessing).isFalse()
            assertThat((uiState.uploadErrorEvent as StateEventWithContentTriggered).content)
                .isInstanceOf(IllegalStateException::class.java)
            assertThat(uiState.startUploadEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }

    @Test
    fun `test that attachFilesToChat triggers uploadErrorEvent when file preparation fails`() =
        runTest {
            val uris = listOf(
                mock<Uri> { on { toString() } doReturn "content://com.example.provider/a.txt" }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>()))
                .thenThrow(RuntimeException("Prepare failed"))

            viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

            val uiState = viewModel.uiState.value
            assertThat(uiState.isProcessing).isFalse()
            assertThat(uiState.uploadErrorEvent)
                .isInstanceOf(StateEventWithContentTriggered::class.java)
            assertThat(uiState.startUploadEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }

    private fun documentEntity(uri: String) = DocumentEntity(
        name = uri.substringAfterLast('/'),
        size = 0L,
        lastModified = 0L,
        uri = UriPath(uri),
    )

    @Test
    fun `test that proceedUris sets isProcessing when the upload request is accepted`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(listOf(mock<DocumentEntity>()))
        whenever(checkFileNameCollisionsUseCase(any(), any(), any()))
            .thenReturn(emptyList<FileNameCollision>())

        viewModel.proceedUris(uris, NodeId(123L), PitagTrigger.Picker)

        assertThat(viewModel.uiState.value.isProcessing).isTrue()
    }

    @Test
    fun `test that proceedUris resets isProcessing when processing fails`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/test.txt"
            }
        )
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(listOf(mock<DocumentEntity>()))
        whenever(checkFileNameCollisionsUseCase(any(), any(), any()))
            .thenThrow(RuntimeException("Collision check failed"))

        viewModel.proceedUris(uris, NodeId(123L), PitagTrigger.Picker)

        assertThat(viewModel.uiState.value.isProcessing).isFalse()
    }

    @Test
    fun `test that proceedUris does not set isProcessing when storage state is PayWall`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.PayWall))

            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)

            viewModel.proceedUris(uris, NodeId(123L), PitagTrigger.Picker)

            assertThat(viewModel.uiState.value.isProcessing).isFalse()
        }

    @Test
    fun `test that attachFilesToChat sets isProcessing when the chat upload is triggered`() =
        runTest {
            val uris = listOf(
                mock<Uri> {
                    on { toString() } doReturn "content://com.example.provider/test.txt"
                }
            )
            val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))

            whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
            whenever(filePrepareUseCase(any<List<UriPath>>()))
                .thenReturn(listOf(documentEntity("content://com.example.provider/test.txt")))

            viewModel.attachFilesToChat(uris, listOf(10L), PitagTrigger.ShareFromApp)

            assertThat(viewModel.uiState.value.isProcessing).isTrue()
        }

    @Test
    fun `test that proceedUris handles single Uri correctly`() = runTest {
        val uris = listOf(
            mock<Uri> {
                on { toString() } doReturn "content://com.example.provider/single.txt"
            }
        )
        val parentNodeId = NodeId(123L)
        val storageStateFlow = MutableStateFlow(StorageStateEvent(1L, StorageState.Green))
        val entities = listOf(mock<DocumentEntity>())
        val collisions = emptyList<FileNameCollision>()

        whenever(monitorStorageStateEventUseCase()).thenReturn(storageStateFlow)
        whenever(filePrepareUseCase(any<List<UriPath>>())).thenReturn(entities)
        whenever(checkFileNameCollisionsUseCase(any(), any(), any())).thenReturn(collisions)

        viewModel.proceedUris(uris, parentNodeId, PitagTrigger.Picker)

        verify(filePrepareUseCase).invoke(listOf(UriPath("content://com.example.provider/single.txt")))
        verify(checkFileNameCollisionsUseCase).invoke(entities, parentNodeId, PitagTrigger.Picker)
    }

    companion object {
        private const val PRIVATE_FILE_URI =
            "file:///data/user/0/mega.privacy.android.app/files/a.db"
    }
}
