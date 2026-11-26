package mega.privacy.android.app.presentation.versions

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.R
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel.Companion.KEY_CURRENT_NODE_HANDLE
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel.Companion.KEY_DIALOG_HANDLES
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel.Companion.KEY_DIALOG_TYPE
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel.Companion.KEY_SELECTED_HANDLES
import mega.privacy.android.app.presentation.versions.VersionsFileComposeViewModel.Companion.KEY_SHEET_HANDLE
import mega.privacy.android.app.presentation.versions.mapper.VersionFileOpenTypeMapper
import mega.privacy.android.app.presentation.versions.mapper.VersionItemUiModelMapper
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenAction
import mega.privacy.android.app.presentation.versions.model.VersionOptionsVisibility
import mega.privacy.android.app.presentation.versions.model.VersionsDialogState
import mega.privacy.android.app.presentation.versions.model.VersionsMessage
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.mapper.message.NodeVersionHistoryRemoveMessageMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.usecase.GetLocalFileForNodeUseCase
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionUseCase
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionsUseCase
import mega.privacy.android.domain.usecase.filenode.GetNodeVersionsByHandleUseCase
import mega.privacy.android.domain.usecase.filenode.RestoreNodeVersionUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriByHandleUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.shares.GetNodeAccessPermission
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import kotlin.time.Duration.Companion.seconds

@ExtendWith(CoroutineMainDispatcherExtension::class)
class VersionsFileComposeViewModelTest {
    private lateinit var underTest: VersionsFileComposeViewModel
    private lateinit var savedStateHandle: SavedStateHandle

    private val getNodeVersionsByHandleUseCase = mock<GetNodeVersionsByHandleUseCase>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()
    private val getNodeAccessPermission = mock<GetNodeAccessPermission>()
    private val isNodeInBackupsUseCase = mock<IsNodeInBackupsUseCase>()
    private val isNodeInRubbishBinUseCase = mock<IsNodeInRubbishBinUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val deleteNodeVersionUseCase = mock<DeleteNodeVersionUseCase>()
    private val restoreNodeVersionUseCase = mock<RestoreNodeVersionUseCase>()
    private val isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>()
    private val getLocalFileForNodeUseCase = mock<GetLocalFileForNodeUseCase>()
    private val getNodeContentUriByHandleUseCase = mock<GetNodeContentUriByHandleUseCase>()
    private val deleteNodeVersionsUseCase = mock<DeleteNodeVersionsUseCase>()
    private val versionHistoryRemoveMessageMapper = mock<NodeVersionHistoryRemoveMessageMapper>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    private val nodeUpdates = MutableSharedFlow<NodeUpdate>()

    private val current = createFileNode(CURRENT, size = 100L)
    private val previous1 = createFileNode(PREVIOUS_1, size = 20L)
    private val previous2 = createFileNode(PREVIOUS_2, size = 3L)

    @BeforeEach
    fun setUp() {
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
        stubVersions(CURRENT, current, previous1, previous2)
        stubAccess(AccessPermission.OWNER)
        isNodeInBackupsUseCase.stub { onBlocking { invoke(any()) } doReturn false }
        isNodeInRubbishBinUseCase.stub { onBlocking { invoke(any()) } doReturn false }
        deleteNodeVersionUseCase.stub { onBlocking { invoke(any()) } doReturn Unit }
        restoreNodeVersionUseCase.stub { onBlocking { invoke(any()) } doReturn Unit }
    }

    @AfterEach
    fun tearDown() {
        reset(
            getNodeVersionsByHandleUseCase,
            fileTypeIconMapper,
            getNodeAccessPermission,
            isNodeInBackupsUseCase,
            isNodeInRubbishBinUseCase,
            monitorNodeUpdatesUseCase,
            getNodeByIdUseCase,
            deleteNodeVersionUseCase,
            restoreNodeVersionUseCase,
            isConnectedToInternetUseCase,
            getLocalFileForNodeUseCase,
            getNodeContentUriByHandleUseCase,
            deleteNodeVersionsUseCase,
            versionHistoryRemoveMessageMapper,
            snackbarEventQueue,
        )
    }

    private fun initViewModel(saved: Map<String, Any?> = mapOf(Constants.HANDLE to CURRENT)) {
        savedStateHandle = SavedStateHandle(saved)
        underTest = VersionsFileComposeViewModel(
            getNodeVersionsByHandleUseCase = getNodeVersionsByHandleUseCase,
            versionItemUiModelMapper = VersionItemUiModelMapper(fileTypeIconMapper),
            getNodeAccessPermission = getNodeAccessPermission,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            isNodeInRubbishBinUseCase = isNodeInRubbishBinUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            deleteNodeVersionUseCase = deleteNodeVersionUseCase,
            restoreNodeVersionUseCase = restoreNodeVersionUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            versionFileOpenTypeMapper = VersionFileOpenTypeMapper(),
            getLocalFileForNodeUseCase = getLocalFileForNodeUseCase,
            getNodeContentUriByHandleUseCase = getNodeContentUriByHandleUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            versionHistoryRemoveMessageMapper = versionHistoryRemoveMessageMapper,
            snackbarEventQueue = snackbarEventQueue,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
            savedStateHandle = savedStateHandle,
        )
    }

    private val state get() = underTest.uiState.value

    // region Load

    @Test
    fun `test that init loads the versions, the previous versions count and the total size`() =
        runTest {
            initViewModel()

            assertThat(state.isLoading).isFalse()
            assertThat(state.versions.map { it.id })
                .containsExactly(NodeId(CURRENT), NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))
                .inOrder()
            assertThat(state.versions.map { it.isCurrentVersion })
                .containsExactly(true, false, false).inOrder()
            assertThat(state.previousVersionsCount).isEqualTo(2)
            assertThat(state.totalSize).isEqualTo(123L)
            assertThat(state.accessPermission).isEqualTo(AccessPermission.OWNER)
        }

    @Test
    fun `test that init shows an empty screen and does not finish when the handle is missing`() =
        runTest {
            initViewModel(saved = emptyMap())

            assertThat(state.isLoading).isFalse()
            assertThat(state.versions).isEmpty()
            assertThat(state.finishEvent).isEqualTo(consumed)
            verify(getNodeVersionsByHandleUseCase, never()).invoke(any())
        }

    @Test
    fun `test that init shows an empty screen and does not finish when the versions fail to load`() =
        runTest {
            whenever(getNodeVersionsByHandleUseCase(NodeId(CURRENT)))
                .thenThrow(RuntimeException("node is null"))

            initViewModel()

            assertThat(state.isLoading).isFalse()
            assertThat(state.versions).isEmpty()
            assertThat(state.finishEvent).isEqualTo(consumed)
        }

    @Test
    fun `test that init keeps a single version and does not finish`() = runTest {
        stubVersions(CURRENT, current)

        initViewModel()

        assertThat(state.versions).hasSize(1)
        assertThat(state.previousVersionsCount).isEqualTo(0)
        assertThat(state.finishEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that the top bar shows only delete history when the node is in Backups`() =
        runTest {
            whenever(isNodeInBackupsUseCase(CURRENT)).thenReturn(true)

            initViewModel()

            assertThat(state.isNodeInBackups).isTrue()
            assertThat(state.showSelect).isFalse()
            assertThat(state.showDeleteHistory).isTrue()
        }

    @ParameterizedTest(name = "access {0}")
    @EnumSource(AccessPermission::class)
    fun `test that the top bar actions follow the access permission when the node is not in Backups`(
        accessPermission: AccessPermission,
    ) = runTest {
        stubAccess(accessPermission)

        initViewModel()

        val hasFullAccess = accessPermission == AccessPermission.FULL ||
                accessPermission == AccessPermission.OWNER
        assertThat(state.showSelect).isEqualTo(hasFullAccess)
        assertThat(state.showDeleteHistory).isEqualTo(hasFullAccess)
    }

    // endregion

    // region Selection

    @Test
    fun `test that onItemLongClicked selects a previous version when the access is full`() =
        runTest {
            stubAccess(AccessPermission.FULL)
            initViewModel()

            underTest.onItemLongClicked(NodeId(PREVIOUS_1))

            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1))
            assertThat(state.isInSelectionMode).isTrue()
        }

    @ParameterizedTest(name = "access {0}")
    @EnumSource(
        value = AccessPermission::class,
        names = ["UNKNOWN", "READ", "READWRITE"],
    )
    fun `test that onItemLongClicked does not select when the access is not full`(
        accessPermission: AccessPermission,
    ) = runTest {
        stubAccess(accessPermission)
        initViewModel()

        underTest.onItemLongClicked(NodeId(PREVIOUS_1))

        assertThat(state.isInSelectionMode).isFalse()
    }

    @Test
    fun `test that onItemLongClicked does not select the current version`() = runTest {
        initViewModel()

        underTest.onItemLongClicked(NodeId(CURRENT))

        assertThat(state.isInSelectionMode).isFalse()
    }

    @Test
    fun `test that onItemClicked toggles the selection in selection mode`() = runTest {
        initViewModel()
        underTest.onItemLongClicked(NodeId(PREVIOUS_1))

        underTest.onItemClicked(NodeId(PREVIOUS_2))
        assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))

        underTest.onItemClicked(NodeId(PREVIOUS_1))
        assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_2))
        assertThat(state.openFileEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onItemClicked does not select the current version in selection mode`() =
        runTest {
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_1))

            underTest.onItemClicked(NodeId(CURRENT))

            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1))
        }

    @Test
    fun `test that onItemClicked leaves selection mode when the last version is deselected`() =
        runTest {
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_1))

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.isInSelectionMode).isFalse()
        }

    @Test
    fun `test that a version that is not in the list is not selected`() = runTest {
        initViewModel()

        underTest.onItemLongClicked(NodeId(UNRELATED))
        assertThat(state.isInSelectionMode).isFalse()

        underTest.onItemLongClicked(NodeId(PREVIOUS_1))
        underTest.onItemClicked(NodeId(UNRELATED))
        underTest.onMoreClicked(NodeId(UNRELATED))
        assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1))
    }

    @Test
    fun `test that selectAll selects all previous versions only`() = runTest {
        initViewModel()

        underTest.selectAll()

        assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))
        assertThat(state.showSelectAll).isFalse()
    }

    @Test
    fun `test that selectAll does nothing when there is only the current version`() = runTest {
        stubVersions(CURRENT, current)
        initViewModel()

        underTest.selectAll()

        assertThat(state.isInSelectionMode).isFalse()
    }

    @Test
    fun `test that the selection actions show download revert and delete when one version is selected`() =
        runTest {
            initViewModel()

            underTest.onItemLongClicked(NodeId(PREVIOUS_1))

            assertThat(state.showSelectAll).isTrue()
            assertThat(state.showDownload).isTrue()
            assertThat(state.showRevert).isTrue()
            assertThat(state.showDelete).isTrue()
        }

    @Test
    fun `test that the selection actions show only delete when two versions are selected`() =
        runTest {
            initViewModel()

            underTest.selectAll()

            assertThat(state.showDownload).isFalse()
            assertThat(state.showRevert).isFalse()
            assertThat(state.showDelete).isTrue()
        }

    @Test
    fun `test that the selection actions hide revert when the node is in Backups`() = runTest {
        whenever(isNodeInBackupsUseCase(CURRENT)).thenReturn(true)
        initViewModel()

        underTest.onItemLongClicked(NodeId(PREVIOUS_1))

        assertThat(state.showRevert).isFalse()
        assertThat(state.showDownload).isTrue()
        assertThat(state.showDelete).isTrue()
    }

    @Test
    fun `test that clearSelection leaves selection mode`() = runTest {
        initViewModel()
        underTest.selectAll()

        underTest.clearSelection()

        assertThat(state.isInSelectionMode).isFalse()
    }

    // endregion

    // region Clicks and options sheet

    @Test
    fun `test that onItemClicked emits the open file event outside selection mode`() = runTest {
        initViewModel()

        underTest.onItemClicked(NodeId(PREVIOUS_1))
        assertThat(state.openFileEvent)
            .isEqualTo(triggered(VersionFileOpenAction.Image(NodeId(PREVIOUS_1))))

        underTest.onOpenFileEventConsumed()
        assertThat(state.openFileEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onItemClicked opens the current version`() = runTest {
        initViewModel()

        underTest.onItemClicked(NodeId(CURRENT))

        assertThat(state.openFileEvent)
            .isEqualTo(triggered(VersionFileOpenAction.Image(NodeId(CURRENT))))
    }

    @Test
    fun `test that onItemClicked emits the Url action when the version is a URL file`() =
        runTest {
            stubPreviousType(UrlFileTypeInfo)
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent)
                .isEqualTo(triggered(VersionFileOpenAction.Url(NodeId(PREVIOUS_1))))
        }

    @Test
    fun `test that onItemClicked emits the Text action when the version is an openable text file`() =
        runTest {
            stubPreviousType(TextFileTypeInfo("text/plain", "txt"))
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent)
                .isEqualTo(triggered(VersionFileOpenAction.Text(NodeId(PREVIOUS_1))))
        }

    @Test
    fun `test that onItemClicked opens the options sheet when the text file is too large`() =
        runTest {
            stubPreviousType(
                TextFileTypeInfo("text/plain", "txt"),
                size = TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE + 1L,
            )
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.optionsSheet?.id).isEqualTo(NodeId(PREVIOUS_1))
            assertThat(state.openFileEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that onItemClicked opens the options sheet when the version cannot be opened`() =
        runTest {
            stubPreviousType(UnknownFileTypeInfo("application/msword", "doc"))
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.optionsSheet?.id).isEqualTo(NodeId(PREVIOUS_1))
            assertThat(state.optionsVisibility.showDownload).isTrue()
            assertThat(state.openFileEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that onItemClicked emits the Media action with the local file when the media file is on the device`() =
        runTest {
            stubPreviousType(VideoFileTypeInfo("video/mp4", "mp4", 10.seconds), name = "a.mp4")
            val localFile = File("a.mp4")
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn localFile }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(
                triggered(
                    VersionFileOpenAction.Media(
                        nodeId = NodeId(PREVIOUS_1),
                        name = "a.mp4",
                        parentId = NodeId(FOLDER),
                        content = NodeContentUri.LocalContentUri(localFile),
                    )
                )
            )
            verify(getNodeContentUriByHandleUseCase, never()).invoke(any())
        }

    @Test
    fun `test that onItemClicked emits the Media action with the streaming URI when the media file is not on the device`() =
        runTest {
            stubPreviousType(AudioFileTypeInfo("audio/mpeg", "mp3", 10.seconds), name = "a.mp3")
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doReturn REMOTE_CONTENT
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(
                triggered(
                    VersionFileOpenAction.Media(
                        nodeId = NodeId(PREVIOUS_1),
                        name = "a.mp3",
                        parentId = NodeId(FOLDER),
                        content = REMOTE_CONTENT,
                    )
                )
            )
        }

    @Test
    fun `test that onItemClicked uses the streaming URI when the local file lookup fails`() =
        runTest {
            stubPreviousType(AudioFileTypeInfo("audio/mpeg", "mp3", 10.seconds))
            getLocalFileForNodeUseCase.stub {
                onBlocking { invoke(any()) } doAnswer { throw SecurityException() }
            }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doReturn REMOTE_CONTENT
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat((state.openFileEvent as StateEventWithContentTriggered).content)
                .isInstanceOf(VersionFileOpenAction.Media::class.java)
        }

    @Test
    fun `test that onItemClicked shows a message and downloads the version when the media content fails`() =
        runTest {
            stubPreviousType(VideoFileTypeInfo("video/mp4", "mp4", 10.seconds))
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doAnswer { throw IllegalStateException() }
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(consumed())
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.Text(R.string.intent_not_available)))
            assertThat(state.downloadEvent).isEqualTo(triggered(listOf(NodeId(PREVIOUS_1))))
        }

    @Test
    fun `test that onItemClicked emits the Pdf action with the local file when the PDF is on the device`() =
        runTest {
            stubPreviousType(PdfFileTypeInfo, name = "a.pdf")
            val localFile = File("a.pdf")
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn localFile }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(
                triggered(
                    VersionFileOpenAction.Pdf(
                        nodeId = NodeId(PREVIOUS_1),
                        name = "a.pdf",
                        mimeType = "application/pdf",
                        content = NodeContentUri.LocalContentUri(localFile),
                    )
                )
            )
        }

    @Test
    fun `test that onItemClicked emits the Pdf action with the streaming URI when the PDF is not on the device`() =
        runTest {
            stubPreviousType(PdfFileTypeInfo, name = "a.pdf")
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doReturn REMOTE_CONTENT
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(
                triggered(
                    VersionFileOpenAction.Pdf(
                        nodeId = NodeId(PREVIOUS_1),
                        name = "a.pdf",
                        mimeType = "application/pdf",
                        content = REMOTE_CONTENT,
                    )
                )
            )
        }

    @Test
    fun `test that onItemClicked shows the general error and does not download when the PDF content fails`() =
        runTest {
            stubPreviousType(PdfFileTypeInfo)
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doAnswer { throw IllegalStateException() }
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))

            assertThat(state.openFileEvent).isEqualTo(consumed())
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.Text(sharedR.string.general_text_error)))
            assertThat(state.downloadEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that a new click cancels the content lookup of the previous click`() = runTest {
        stubPreviousType(VideoFileTypeInfo("video/mp4", "mp4", 10.seconds))
        val lookup = CompletableDeferred<NodeContentUri>()
        getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
        getNodeContentUriByHandleUseCase.stub {
            onBlocking { invoke(PREVIOUS_1) } doSuspendableAnswer { lookup.await() }
        }
        initViewModel()

        underTest.onItemClicked(NodeId(PREVIOUS_1))
        underTest.onItemClicked(NodeId(PREVIOUS_2))
        lookup.complete(REMOTE_CONTENT)

        assertThat(state.openFileEvent)
            .isEqualTo(triggered(VersionFileOpenAction.Image(NodeId(PREVIOUS_2))))
        assertThat(state.messageEvent).isEqualTo(consumed())
        assertThat(state.downloadEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onItemClicked does not open the file when the selection mode starts during the content lookup`() =
        runTest {
            stubPreviousType(PdfFileTypeInfo)
            val lookup = CompletableDeferred<NodeContentUri>()
            getLocalFileForNodeUseCase.stub { onBlocking { invoke(any()) } doReturn null }
            getNodeContentUriByHandleUseCase.stub {
                onBlocking { invoke(PREVIOUS_1) } doSuspendableAnswer { lookup.await() }
            }
            initViewModel()

            underTest.onItemClicked(NodeId(PREVIOUS_1))
            underTest.onItemLongClicked(NodeId(PREVIOUS_2))
            lookup.complete(REMOTE_CONTENT)

            assertThat(state.openFileEvent).isEqualTo(consumed())
            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_2))
        }

    @Test
    fun `test that onItemClicked does nothing when the version is not in the list`() = runTest {
        initViewModel()

        underTest.onItemClicked(NodeId(UNRELATED))

        assertThat(state.openFileEvent).isEqualTo(consumed())
        assertThat(state.optionsSheet).isNull()
    }

    @Test
    fun `test that onOpenFileFailed shows a message and downloads the version when the media player fails`() =
        runTest {
            initViewModel()

            underTest.onOpenFileFailed(
                VersionFileOpenAction.Media(
                    nodeId = NodeId(PREVIOUS_1),
                    name = "a.mp4",
                    parentId = NodeId(FOLDER),
                    content = REMOTE_CONTENT,
                )
            )

            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.Text(R.string.intent_not_available)))
            assertThat(state.downloadEvent).isEqualTo(triggered(listOf(NodeId(PREVIOUS_1))))
        }

    @Test
    fun `test that onOpenFileFailed shows the general error when another viewer fails`() =
        runTest {
            initViewModel()

            underTest.onOpenFileFailed(VersionFileOpenAction.Text(NodeId(PREVIOUS_1)))

            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.Text(sharedR.string.general_text_error)))
            assertThat(state.downloadEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that onOpenFileNotSupported opens the options sheet`() = runTest {
        initViewModel()

        underTest.onOpenFileNotSupported(NodeId(PREVIOUS_1))

        assertThat(state.optionsSheet?.id).isEqualTo(NodeId(PREVIOUS_1))
    }

    @Test
    fun `test that onMoreClicked shows the connection message when offline`() = runTest {
        whenever(isConnectedToInternetUseCase()).thenReturn(false)
        initViewModel()

        underTest.onMoreClicked(NodeId(PREVIOUS_1))

        assertThat(state.messageEvent).isEqualTo(
            triggered(VersionsMessage.Text(R.string.error_server_connection_problem))
        )
        assertThat(state.optionsSheet).isNull()

        underTest.onMessageEventConsumed()
        assertThat(state.messageEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onMoreClicked toggles the selection in selection mode`() = runTest {
        initViewModel()
        underTest.onItemLongClicked(NodeId(PREVIOUS_1))

        underTest.onMoreClicked(NodeId(PREVIOUS_2))

        assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))
        assertThat(state.optionsSheet).isNull()
    }

    @Test
    fun `test that onMoreClicked does nothing on the current version in selection mode`() =
        runTest {
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_1))

            underTest.onMoreClicked(NodeId(CURRENT))

            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1))
            assertThat(state.messageEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that onMoreClicked opens the sheet with delete only for the current version`() =
        runTest {
            initViewModel()

            underTest.onMoreClicked(NodeId(CURRENT))

            assertThat(state.optionsSheet?.id).isEqualTo(NodeId(CURRENT))
            assertThat(state.optionsVisibility).isEqualTo(
                VersionOptionsVisibility(showDownload = true, showRevert = false, showDelete = true)
            )
        }

    @Test
    fun `test that the sheet shows revert and hides delete for a previous version with read write access`() =
        runTest {
            stubAccess(AccessPermission.READWRITE)
            initViewModel()

            underTest.onMoreClicked(NodeId(PREVIOUS_1))

            assertThat(state.optionsVisibility).isEqualTo(
                VersionOptionsVisibility(showDownload = true, showRevert = true, showDelete = false)
            )
        }

    @Test
    fun `test that the sheet hides revert and delete for the current version in Backups`() =
        runTest {
            whenever(isNodeInBackupsUseCase(CURRENT)).thenReturn(true)
            initViewModel()

            underTest.onMoreClicked(NodeId(CURRENT))

            assertThat(state.optionsVisibility).isEqualTo(
                VersionOptionsVisibility(showDownload = true, showRevert = false, showDelete = false)
            )
        }

    @Test
    fun `test that the sheet hides revert for a previous version in the Rubbish Bin`() = runTest {
        whenever(isNodeInRubbishBinUseCase(NodeId(CURRENT))).thenReturn(true)
        initViewModel()

        underTest.onMoreClicked(NodeId(PREVIOUS_1))

        assertThat(state.optionsVisibility).isEqualTo(
            VersionOptionsVisibility(showDownload = true, showRevert = false, showDelete = true)
        )
    }

    @Test
    fun `test that onOptionsSheetDismissed closes the sheet`() = runTest {
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))

        underTest.onOptionsSheetDismissed()

        assertThat(state.optionsSheet).isNull()
    }

    @Test
    fun `test that onSheetDownloadClicked emits the download event and closes the sheet`() =
        runTest {
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))

            underTest.onSheetDownloadClicked()

            assertThat(state.downloadEvent).isEqualTo(triggered(listOf(NodeId(PREVIOUS_1))))
            assertThat(state.optionsSheet).isNull()

            underTest.onDownloadEventConsumed()
            assertThat(state.downloadEvent).isEqualTo(consumed())
        }

    @Test
    fun `test that onSheetDeleteClicked opens the delete dialog for one version`() = runTest {
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))

        underTest.onSheetDeleteClicked()

        assertThat(state.dialog)
            .isEqualTo(VersionsDialogState.DeleteVersions(listOf(NodeId(PREVIOUS_1))))
        assertThat(state.optionsSheet).isNull()
    }

    // endregion

    // region Actions

    @Test
    fun `test that onSheetRevertClicked restores the version when the access is full`() =
        runTest {
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))

            underTest.onSheetRevertClicked()

            verify(restoreNodeVersionUseCase).invoke(NodeId(PREVIOUS_1))
            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.Text(R.string.version_restored)))
        }

    @Test
    fun `test that onSheetRevertClicked asks for permission when the access is read write`() =
        runTest {
            stubAccess(AccessPermission.READWRITE)
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))

            underTest.onSheetRevertClicked()

            verify(restoreNodeVersionUseCase, never()).invoke(any())
            assertThat(state.dialog)
                .isEqualTo(VersionsDialogState.RevertPermission(NodeId(PREVIOUS_1)))
        }

    @Test
    fun `test that onRevertPermissionConfirmed restores the version as a new file`() = runTest {
        stubAccess(AccessPermission.READWRITE)
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))
        underTest.onSheetRevertClicked()

        underTest.onRevertPermissionConfirmed()

        verify(restoreNodeVersionUseCase).invoke(NodeId(PREVIOUS_1))
        assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
        assertThat(state.messageEvent)
            .isEqualTo(triggered(VersionsMessage.Text(R.string.version_as_new_file_created)))
    }

    @Test
    fun `test that onSheetRevertClicked asks for permission when the access permission is unknown`() =
        runTest {
            getNodeAccessPermission.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException()
            }
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_1))
            assertThat(state.isInSelectionMode).isFalse()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))

            underTest.onSheetRevertClicked()

            verify(restoreNodeVersionUseCase, never()).invoke(any())
            assertThat(state.dialog)
                .isEqualTo(VersionsDialogState.RevertPermission(NodeId(PREVIOUS_1)))
        }

    @Test
    fun `test that revert shows the error message when the restore fails`() = runTest {
        whenever(restoreNodeVersionUseCase(NodeId(PREVIOUS_1))).thenThrow(RuntimeException())
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))

        underTest.onSheetRevertClicked()

        assertThat(state.messageEvent)
            .isEqualTo(triggered(VersionsMessage.Text(sharedR.string.general_text_error)))
    }

    @Test
    fun `test that onSelectionRevertClicked restores the version and clears the selection`() =
        runTest {
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_2))

            underTest.onSelectionRevertClicked()

            verify(restoreNodeVersionUseCase).invoke(NodeId(PREVIOUS_2))
            assertThat(state.isInSelectionMode).isFalse()
        }

    @Test
    fun `test that onSelectionDownloadClicked emits the download event and clears the selection`() =
        runTest {
            initViewModel()
            underTest.onItemLongClicked(NodeId(PREVIOUS_2))

            underTest.onSelectionDownloadClicked()

            assertThat(state.downloadEvent).isEqualTo(triggered(listOf(NodeId(PREVIOUS_2))))
            assertThat(state.isInSelectionMode).isFalse()
        }

    @Test
    fun `test that onSelectionDeleteClicked opens the delete dialog with the selected versions`() =
        runTest {
            initViewModel()
            underTest.selectAll()

            underTest.onSelectionDeleteClicked()

            val dialog = state.dialog as VersionsDialogState.DeleteVersions
            assertThat(dialog.ids).containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))
            assertThat(state.isInSelectionMode).isTrue()
        }

    @Test
    fun `test that onDeleteVersionsConfirmed deletes all versions and shows one result`() =
        runTest {
            initViewModel()
            underTest.selectAll()
            underTest.onSelectionDeleteClicked()

            underTest.onDeleteVersionsConfirmed()

            verify(deleteNodeVersionUseCase).invoke(NodeId(PREVIOUS_1))
            verify(deleteNodeVersionUseCase).invoke(NodeId(PREVIOUS_2))
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.DeleteResult(deletedCount = 2, failedCount = 0)))
            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.isInSelectionMode).isFalse()
        }

    @Test
    fun `test that onDeleteVersionsConfirmed shows the mixed result when some deletions fail`() =
        runTest {
            whenever(deleteNodeVersionUseCase(NodeId(PREVIOUS_2))).thenThrow(RuntimeException())
            initViewModel()
            underTest.selectAll()
            underTest.onSelectionDeleteClicked()

            underTest.onDeleteVersionsConfirmed()

            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.DeleteResult(deletedCount = 1, failedCount = 1)))
        }

    @Test
    fun `test that onDeleteVersionsConfirmed shows the failed result when all deletions fail`() =
        runTest {
            whenever(deleteNodeVersionUseCase(any())).thenThrow(RuntimeException())
            initViewModel()
            underTest.selectAll()
            underTest.onSelectionDeleteClicked()

            underTest.onDeleteVersionsConfirmed()

            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.DeleteResult(deletedCount = 0, failedCount = 2)))
        }

    @Test
    fun `test that onDeleteVersionsConfirmed deletes a version that is confirmed while another deletion runs`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            deleteNodeVersionUseCase.stub {
                onBlocking { invoke(NodeId(PREVIOUS_1)) } doSuspendableAnswer { gate.await() }
            }
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))
            underTest.onSheetDeleteClicked()
            underTest.onDeleteVersionsConfirmed()

            underTest.onItemLongClicked(NodeId(PREVIOUS_2))
            underTest.onSelectionDeleteClicked()
            underTest.onDeleteVersionsConfirmed()

            verify(deleteNodeVersionUseCase).invoke(NodeId(PREVIOUS_2))
            assertThat(state.selectedIds).isEmpty()
            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.DeleteResult(deletedCount = 1, failedCount = 0)))
            underTest.onMessageEventConsumed()

            gate.complete(Unit)

            verify(deleteNodeVersionUseCase).invoke(NodeId(PREVIOUS_1))
            assertThat(state.messageEvent)
                .isEqualTo(triggered(VersionsMessage.DeleteResult(deletedCount = 1, failedCount = 0)))
        }

    @Test
    fun `test that onDeleteHistoryConfirmed deletes the versions of the current node and finishes`() =
        runTest {
            whenever(versionHistoryRemoveMessageMapper(null)).thenReturn(DELETE_HISTORY_MESSAGE)
            initViewModel()

            underTest.onDeleteHistoryClicked()
            assertThat(state.dialog).isEqualTo(VersionsDialogState.DeleteHistory)

            underTest.onDeleteHistoryConfirmed()

            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.finishEvent).isEqualTo(triggered)
            verify(deleteNodeVersionsUseCase).invoke(NodeId(CURRENT))
            verify(snackbarEventQueue).queueMessage(DELETE_HISTORY_MESSAGE)
        }

    @Test
    fun `test that onDeleteHistoryConfirmed queues the mapped error message when the deletion fails`() =
        runTest {
            val error = RuntimeException("delete failed")
            deleteNodeVersionsUseCase.stub { onBlocking { invoke(any()) } doThrow error }
            whenever(versionHistoryRemoveMessageMapper(error))
                .thenReturn(DELETE_HISTORY_ERROR_MESSAGE)
            initViewModel()

            underTest.onDeleteHistoryClicked()
            underTest.onDeleteHistoryConfirmed()

            assertThat(state.finishEvent).isEqualTo(triggered)
            verify(snackbarEventQueue).queueMessage(DELETE_HISTORY_ERROR_MESSAGE)
        }

    @Test
    fun `test that onDeleteHistoryConfirmed does not delete or finish when there is no current node`() =
        runTest {
            initViewModel(saved = emptyMap())

            underTest.onDeleteHistoryClicked()
            underTest.onDeleteHistoryConfirmed()

            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.finishEvent).isNotEqualTo(triggered)
            verifyNoInteractions(deleteNodeVersionsUseCase, snackbarEventQueue)
        }

    @Test
    fun `test that onDialogDismissed closes the dialog`() = runTest {
        initViewModel()
        underTest.onDeleteHistoryClicked()

        underTest.onDialogDismissed()

        assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
    }

    // endregion

    // region Node updates

    @Test
    fun `test that an update of an unrelated node is ignored`() = runTest {
        initViewModel()

        nodeUpdates.emit(update(createFileNode(UNRELATED), NodeChanges.Remove))

        verify(getNodeVersionsByHandleUseCase, times(1)).invoke(any())
        assertThat(state.finishEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that a parent change to a file makes the new file the current node`() = runTest {
        initViewModel()
        val newCurrent = createFileNode(NEW_CURRENT, size = 1000L)
        val movedCurrent = createFileNode(CURRENT, size = 100L, parentId = NEW_CURRENT)
        val newFile = mock<TypedFileNode> { on { this.id } doReturn NodeId(NEW_CURRENT) }
        whenever(getNodeByIdUseCase(NodeId(NEW_CURRENT))).thenReturn(newFile)
        stubVersions(NEW_CURRENT, newCurrent, current, previous1, previous2)

        nodeUpdates.emit(update(movedCurrent, NodeChanges.Parent))

        assertThat(state.versions.map { it.id }).containsExactly(
            NodeId(NEW_CURRENT), NodeId(CURRENT), NodeId(PREVIOUS_1), NodeId(PREVIOUS_2),
        ).inOrder()
        assertThat(state.previousVersionsCount).isEqualTo(3)
        assertThat(state.totalSize).isEqualTo(1123L)
        underTest.onDeleteHistoryClicked()
        underTest.onDeleteHistoryConfirmed()
        verify(deleteNodeVersionsUseCase).invoke(NodeId(NEW_CURRENT))
    }

    @Test
    fun `test that a parent change to a folder finishes the screen`() = runTest {
        initViewModel()
        val movedCurrent = createFileNode(CURRENT, parentId = FOLDER)
        val folder = mock<TypedFolderNode> { on { this.id } doReturn NodeId(FOLDER) }
        whenever(getNodeByIdUseCase(NodeId(FOLDER))).thenReturn(folder)

        nodeUpdates.emit(update(movedCurrent, NodeChanges.Parent))

        assertThat(state.finishEvent).isEqualTo(triggered)
        underTest.onFinishEventConsumed()
        assertThat(state.finishEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that removing the current node makes the next version the current node`() =
        runTest {
            initViewModel()
            stubVersions(PREVIOUS_1, previous1, previous2)

            nodeUpdates.emit(update(current, NodeChanges.Remove))

            assertThat(state.versions.map { it.id })
                .containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2)).inOrder()
            assertThat(state.versions.first().isCurrentVersion).isTrue()
            assertThat(state.totalSize).isEqualTo(23L)
            assertThat(state.finishEvent).isEqualTo(consumed)
        }

    @Test
    fun `test that removing the current node finishes when one version remains`() = runTest {
        stubVersions(CURRENT, current, previous1)
        initViewModel()
        stubVersions(PREVIOUS_1, previous1)

        nodeUpdates.emit(update(current, NodeChanges.Remove))

        assertThat(state.finishEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that removing the current node finishes without a crash when it is the only version`() =
        runTest {
            stubVersions(CURRENT, current)
            initViewModel()

            nodeUpdates.emit(update(current, NodeChanges.Remove))

            assertThat(state.finishEvent).isEqualTo(triggered)
        }

    @Test
    fun `test that removing a previous version reloads the versions and the total size`() =
        runTest {
            initViewModel()
            underTest.selectAll()
            stubVersions(CURRENT, current, previous1)

            nodeUpdates.emit(update(previous2, NodeChanges.Remove))

            assertThat(state.versions.map { it.id })
                .containsExactly(NodeId(CURRENT), NodeId(PREVIOUS_1)).inOrder()
            assertThat(state.previousVersionsCount).isEqualTo(1)
            assertThat(state.totalSize).isEqualTo(120L)
            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1))
        }

    @Test
    fun `test that an update finishes the screen when one version remains`() = runTest {
        initViewModel()
        stubVersions(CURRENT, current)

        nodeUpdates.emit(update(previous1, NodeChanges.Remove))

        assertThat(state.finishEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that another change of the current node reloads the versions`() = runTest {
        initViewModel()
        val renamed = createFileNode(CURRENT, size = 100L, name = "renamed.jpg")
        stubVersions(CURRENT, renamed, previous1, previous2)

        nodeUpdates.emit(update(renamed, NodeChanges.Name))

        assertThat(state.versions.first().name).isEqualTo("renamed.jpg")
    }

    @Test
    fun `test that an update finishes the screen when the versions fail to reload`() = runTest {
        initViewModel()
        whenever(getNodeVersionsByHandleUseCase(NodeId(PREVIOUS_1)))
            .thenThrow(RuntimeException("node is null"))

        nodeUpdates.emit(update(current, NodeChanges.Remove))

        assertThat(state.finishEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that a parent change finishes the screen when the parent fails to load`() =
        runTest {
            initViewModel()
            val movedCurrent = createFileNode(CURRENT, parentId = FOLDER)
            whenever(getNodeByIdUseCase(NodeId(FOLDER))).thenThrow(RuntimeException())

            nodeUpdates.emit(update(movedCurrent, NodeChanges.Parent))

            assertThat(state.finishEvent).isEqualTo(triggered)
        }

    @Test
    fun `test that an update of the current node and a previous version reloads the versions once`() =
        runTest {
            initViewModel()
            stubVersions(PREVIOUS_1, previous1, previous2)

            nodeUpdates.emit(
                NodeUpdate(
                    mapOf(
                        previous2 to listOf(NodeChanges.Attributes),
                        current to listOf(NodeChanges.Remove),
                    )
                )
            )

            assertThat(state.versions.map { it.id })
                .containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2)).inOrder()
            verify(getNodeVersionsByHandleUseCase).invoke(NodeId(PREVIOUS_1))
        }

    @Test
    fun `test that an update sent during the first load is applied after the load`() = runTest {
        val gate = CompletableDeferred<Unit>()
        getNodeVersionsByHandleUseCase.stub {
            onBlocking { invoke(NodeId(CURRENT)) } doSuspendableAnswer {
                gate.await()
                listOf(current, previous1, previous2)
            }
        }
        stubVersions(PREVIOUS_1, previous1, previous2)
        initViewModel()

        nodeUpdates.emit(update(current, NodeChanges.Remove))
        gate.complete(Unit)

        assertThat(state.versions.map { it.id })
            .containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2)).inOrder()
    }

    @Test
    fun `test that an update closes the sheet when its version is removed`() = runTest {
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_2))
        stubVersions(CURRENT, current, previous1)

        nodeUpdates.emit(update(previous2, NodeChanges.Remove))

        assertThat(state.optionsSheet).isNull()
    }

    // endregion

    // region Saved state

    @Test
    fun `test that the selection, the dialog and the sheet are saved`() = runTest {
        initViewModel()

        underTest.onItemLongClicked(NodeId(PREVIOUS_1))
        underTest.onSelectionDeleteClicked()

        assertThat(savedStateHandle.get<LongArray>(KEY_SELECTED_HANDLES)?.toList())
            .containsExactly(PREVIOUS_1)
        assertThat(savedStateHandle.get<String>(KEY_DIALOG_TYPE)).isNotNull()
        assertThat(savedStateHandle.get<LongArray>(KEY_DIALOG_HANDLES)?.toList())
            .containsExactly(PREVIOUS_1)

        underTest.clearSelection()
        underTest.onDialogDismissed()
        underTest.onMoreClicked(NodeId(PREVIOUS_2))

        assertThat(savedStateHandle.get<LongArray>(KEY_SELECTED_HANDLES)?.toList()).isEmpty()
        assertThat(savedStateHandle.get<String>(KEY_DIALOG_TYPE)).isNull()
        assertThat(savedStateHandle.get<Long>(KEY_SHEET_HANDLE)).isEqualTo(PREVIOUS_2)
        assertThat(savedStateHandle.get<Long>(KEY_CURRENT_NODE_HANDLE)).isEqualTo(CURRENT)
    }

    @Test
    fun `test that a recreated view model restores the selection without unknown versions`() =
        runTest {
            initViewModel()
            underTest.selectAll()
            val saved = savedStateHandle.keys().associateWith { savedStateHandle.get<Any>(it) }
                .toMutableMap()
            saved[KEY_SELECTED_HANDLES] = longArrayOf(PREVIOUS_1, PREVIOUS_2, UNRELATED, CURRENT)

            initViewModel(saved)

            assertThat(state.selectedIds).containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2))
        }

    @Test
    fun `test that a recreated view model restores the delete versions dialog`() = runTest {
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))
        underTest.onSheetDeleteClicked()

        initViewModel(savedStateHandle.toMap())

        assertThat(state.dialog)
            .isEqualTo(VersionsDialogState.DeleteVersions(listOf(NodeId(PREVIOUS_1))))
        underTest.onDeleteVersionsConfirmed()
        verify(deleteNodeVersionUseCase).invoke(NodeId(PREVIOUS_1))
    }

    @Test
    fun `test that a recreated view model removes deleted versions from the delete versions dialog`() =
        runTest {
            initViewModel()
            underTest.selectAll()
            underTest.onSelectionDeleteClicked()
            val saved = savedStateHandle.toMap()
            stubVersions(CURRENT, current, previous2)

            initViewModel(saved)

            assertThat(state.dialog)
                .isEqualTo(VersionsDialogState.DeleteVersions(listOf(NodeId(PREVIOUS_2))))
        }

    @Test
    fun `test that a recreated view model closes the revert permission dialog when its version is deleted`() =
        runTest {
            stubAccess(AccessPermission.READWRITE)
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_1))
            underTest.onSheetRevertClicked()
            val saved = savedStateHandle.toMap()
            stubVersions(CURRENT, current, previous2)

            initViewModel(saved)

            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
        }

    @Test
    fun `test that a recreated view model restores the revert permission dialog`() = runTest {
        stubAccess(AccessPermission.READWRITE)
        initViewModel()
        underTest.onMoreClicked(NodeId(PREVIOUS_1))
        underTest.onSheetRevertClicked()

        initViewModel(savedStateHandle.toMap())

        assertThat(state.dialog)
            .isEqualTo(VersionsDialogState.RevertPermission(NodeId(PREVIOUS_1)))
    }

    @Test
    fun `test that a recreated view model drops the saved selection and dialog when the versions fail to load`() =
        runTest {
            initViewModel()
            underTest.selectAll()
            underTest.onSelectionDeleteClicked()
            val saved = savedStateHandle.toMap()
            whenever(getNodeVersionsByHandleUseCase(NodeId(CURRENT)))
                .thenThrow(RuntimeException("node is null"))

            initViewModel(saved)

            assertThat(state.isInSelectionMode).isFalse()
            assertThat(state.dialog).isEqualTo(VersionsDialogState.None)
            assertThat(state.finishEvent).isEqualTo(consumed)
        }

    @Test
    fun `test that a recreated view model restores the delete history dialog`() = runTest {
        initViewModel()
        underTest.onDeleteHistoryClicked()

        initViewModel(savedStateHandle.toMap())

        assertThat(state.dialog).isEqualTo(VersionsDialogState.DeleteHistory)
    }

    @Test
    fun `test that a recreated view model restores the open sheet after the versions load`() =
        runTest {
            initViewModel()
            underTest.onMoreClicked(NodeId(PREVIOUS_2))

            initViewModel(savedStateHandle.toMap())

            assertThat(state.optionsSheet?.id).isEqualTo(NodeId(PREVIOUS_2))
            assertThat(state.optionsVisibility).isEqualTo(
                VersionOptionsVisibility(showDownload = true, showRevert = true, showDelete = true)
            )
        }

    @Test
    fun `test that a recreated view model loads the saved current node before the intent handle`() =
        runTest {
            stubVersions(PREVIOUS_1, previous1, previous2)

            initViewModel(
                mapOf(Constants.HANDLE to CURRENT, KEY_CURRENT_NODE_HANDLE to PREVIOUS_1)
            )

            assertThat(state.versions.map { it.id })
                .containsExactly(NodeId(PREVIOUS_1), NodeId(PREVIOUS_2)).inOrder()
            verify(getNodeVersionsByHandleUseCase, never()).invoke(NodeId(CURRENT))
        }

    // endregion

    private fun SavedStateHandle.toMap(): Map<String, Any?> = keys().associateWith { get<Any>(it) }

    private fun stubVersions(handle: Long, vararg versions: UnTypedNode) {
        getNodeVersionsByHandleUseCase.stub {
            onBlocking { invoke(NodeId(handle)) } doReturn versions.toList()
        }
    }

    private fun stubAccess(accessPermission: AccessPermission?) {
        getNodeAccessPermission.stub {
            onBlocking { invoke(NodeId(CURRENT)) } doReturn accessPermission
        }
    }

    private fun stubPreviousType(type: FileTypeInfo, size: Long = 20L, name: String = "file") {
        stubVersions(
            CURRENT,
            current,
            createFileNode(PREVIOUS_1, size = size, name = name, type = type),
            previous2,
        )
    }

    private fun update(node: FileNode, vararg changes: NodeChanges) =
        NodeUpdate(mapOf(node to changes.toList()))

    private fun createFileNode(
        handle: Long,
        size: Long = 0L,
        parentId: Long = FOLDER,
        name: String = "file.jpg",
        type: FileTypeInfo = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"),
    ) = mock<FileNode> {
        on { this.id } doReturn NodeId(handle)
        on { this.name } doReturn name
        on { this.size } doReturn size
        on { this.parentId } doReturn NodeId(parentId)
        on { this.modificationTime } doReturn 0L
        on { this.type } doReturn type
        on { this.hasThumbnail } doReturn false
    }

    private companion object {
        const val CURRENT = 1L
        const val PREVIOUS_1 = 2L
        const val PREVIOUS_2 = 3L
        const val NEW_CURRENT = 4L
        const val UNRELATED = 5L
        const val FOLDER = 10L
        const val DELETE_HISTORY_MESSAGE = "Previous versions deleted"
        const val DELETE_HISTORY_ERROR_MESSAGE = "Previous versions not deleted"
        val REMOTE_CONTENT = NodeContentUri.RemoteContentUri("http://127.0.0.1/a", false)
    }
}
