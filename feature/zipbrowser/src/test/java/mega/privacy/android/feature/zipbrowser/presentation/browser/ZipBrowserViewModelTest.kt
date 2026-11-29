package mega.privacy.android.feature.zipbrowser.presentation.browser

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveEntry
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveIndex
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchPasswordRequest
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.file.GetDocumentEntityUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderViewTypeUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetOrCreateDownloadLocationUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.ShouldAskDownloadDestinationUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.domain.usecase.zipbrowser.ClearUnusedZipStagingFoldersUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntriesForUploadUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ExtractZipEntryToFileUseCase
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.usecase.zipbrowser.SaveZipEntriesToFolderUseCase
import mega.privacy.android.domain.usecase.zipbrowser.ValidateZipPasswordUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipBatchAction
import mega.privacy.android.feature.zipbrowser.model.ZipBatchProgress
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserAction
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserUiState
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.model.ZipNotEnoughSpace
import mega.privacy.android.feature.zipbrowser.password.ZipArchivePasswords
import mega.privacy.android.feature.zipbrowser.presentation.PAST_UI_STATE_STOP_TIMEOUT
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllCoordinator
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllScheduler
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.feature.zipbrowser.presentation.preview.ZipEntryPreviewSiblings
import mega.privacy.android.domain.entity.GifFileTypeInfo
import mega.privacy.android.domain.entity.SvgFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class ZipBrowserViewModelTest {

    private lateinit var underTest: ZipBrowserViewModel

    private val getZipArchiveIndexUseCase = mock<GetZipArchiveIndexUseCase>()
    private val getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val monitorViewType = mock<MonitorViewType>()
    private val setViewType = mock<SetViewType>()
    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val setCloudSortOrderUseCase = mock<SetCloudSortOrder>()
    private val monitorFolderSortOrderUseCase = mock<MonitorFolderSortOrderUseCase>()
    private val setFolderSortOrderUseCase = mock<SetFolderSortOrderUseCase>()
    private val monitorFolderViewTypeUseCase = mock<MonitorFolderViewTypeUseCase>()
    private val setFolderViewTypeUseCase = mock<SetFolderViewTypeUseCase>()
    private val nodeSortConfigurationUiMapper = NodeSortConfigurationUiMapper()
    private val extractZipEntriesForUploadUseCase = mock<ExtractZipEntriesForUploadUseCase>()
    private val extractZipEntryToFileUseCase = mock<ExtractZipEntryToFileUseCase>()
    private val saveZipEntriesToFolderUseCase = mock<SaveZipEntriesToFolderUseCase>()
    private val shouldAskDownloadDestinationUseCase = mock<ShouldAskDownloadDestinationUseCase>()
    private val getOrCreateDownloadLocationUseCase = mock<GetOrCreateDownloadLocationUseCase>()
    private val getDocumentEntityUseCase = mock<GetDocumentEntityUseCase>()
    private val validateZipPasswordUseCase = mock<ValidateZipPasswordUseCase>()
    private val zipExtractAllScheduler = mock<ZipExtractAllScheduler>()
    private lateinit var zipExtractAllCoordinator: ZipExtractAllCoordinator
    private val clearUnusedZipStagingFoldersUseCase = mock<ClearUnusedZipStagingFoldersUseCase>()

    private val zipEntryNodeMapper = ZipEntryNodeMapper(getFileTypeInfoByNameUseCase)
    private lateinit var zipArchivePasswords: ZipArchivePasswords
    private lateinit var zipEntryPreviewSiblings: ZipEntryPreviewSiblings

    @BeforeEach
    fun setUp() {
        zipArchivePasswords = ZipArchivePasswords()
        zipExtractAllCoordinator = ZipExtractAllCoordinator()
        zipEntryPreviewSiblings = ZipEntryPreviewSiblings()
        whenever(getFileTypeInfoByNameUseCase(any(), any()))
            .thenReturn(UnMappedFileTypeInfo(extension = "bin"))
        whenever(monitorViewType()).thenReturn(flowOf(ViewType.LIST))
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_DEFAULT_ASC))
        stubPreferences(ViewType.LIST, SortOrder.ORDER_DEFAULT_ASC)
        zipExtractAllScheduler.stub {
            onBlocking { enqueue(any(), anyOrNull()) } doReturn true
            on { monitorIsExtracting(any()) } doReturn flowOf(false)
        }
        nodeViewItemMapper.stub {
            onBlocking {
                invoke(any(), any(), anyOrNull(), any(), anyOrNull(), any(), any())
            } doAnswer { invocation ->
                @Suppress("UNCHECKED_CAST")
                (invocation.arguments[0] as List<TypedNode>).map { NodeViewItem(node = it) }
            }
        }
        underTest = createViewModel()
    }

    @AfterEach
    fun tearDown() {
        reset(
            getZipArchiveIndexUseCase,
            getFileTypeInfoByNameUseCase,
            nodeViewItemMapper,
            monitorViewType,
            setViewType,
            monitorSortCloudOrderUseCase,
            setCloudSortOrderUseCase,
            monitorFolderSortOrderUseCase,
            setFolderSortOrderUseCase,
            monitorFolderViewTypeUseCase,
            setFolderViewTypeUseCase,
            extractZipEntriesForUploadUseCase,
            extractZipEntryToFileUseCase,
            saveZipEntriesToFolderUseCase,
            shouldAskDownloadDestinationUseCase,
            getOrCreateDownloadLocationUseCase,
            getDocumentEntityUseCase,
            validateZipPasswordUseCase,
            zipExtractAllScheduler,
            clearUnusedZipStagingFoldersUseCase,
        )
    }

    @Test
    fun `test that uiState clears the unused staging folders of uploads when the root opens`() =
        runTest {
            underTest.uiState

            verify(clearUnusedZipStagingFoldersUseCase).invoke(checksQueuedUploads = true)
        }

    @Test
    fun `test that uiState does not clear the staging folders when a folder level opens`() =
        runTest {
            createViewModel(entryPath = "folder").uiState

            verifyNoInteractions(clearUnusedZipStagingFoldersUseCase)
        }

    @Test
    fun `test that uiState does not clear the staging folders before the screen reads it`() =
        runTest {
            createViewModel()

            verifyNoInteractions(clearUnusedZipStagingFoldersUseCase)
        }

    @Test
    fun `test that uiState lists the root entries with folders first then names ascending`() =
        runTest {
            stubIndex(
                entry(0, "b.txt"),
                entry(1, "a.txt"),
                entry(2, "folder", isDirectory = true),
            )

            underTest.uiState.test {
                assertThat(awaitData().items.map { it.node.name })
                    .containsExactly("folder", "a.txt", "b.txt").inOrder()
            }
        }

    @Test
    fun `test that uiState builds the listing on the default dispatcher`() = runTest {
        stubIndex(entry(0, "a.txt"))
        val defaultDispatcher = StandardTestDispatcher(TestCoroutineScheduler())

        createViewModel(defaultDispatcher = defaultDispatcher).uiState.test {
            assertThat(awaitItem().listState).isInstanceOf(ZipBrowserListState.Loading::class.java)
            expectNoEvents()

            defaultDispatcher.scheduler.advanceUntilIdle()

            assertThat(awaitData().items.map { it.node.name }).containsExactly("a.txt")
        }
    }

    @Test
    fun `test that uiState is Error with RemoteReadFailed when part of the archive cannot be read`() =
        runTest {
            getZipArchiveIndexUseCase.stub {
                onBlocking { invoke(ARCHIVE) } doAnswer { throw ZipArchiveException.RemoteReadFailed() }
            }

            underTest.uiState.test {
                assertThat(awaitErrorState().cause)
                    .isInstanceOf(ZipArchiveException.RemoteReadFailed::class.java)
            }
        }

    @Test
    fun `test that uiState is Error when the archive is corrupted`() = runTest {
        getZipArchiveIndexUseCase.stub {
            onBlocking { invoke(ARCHIVE) } doAnswer { throw ZipArchiveException.Corrupted() }
        }

        underTest.uiState.test {
            assertThat(awaitErrorState().cause).isInstanceOf(ZipArchiveException.Corrupted::class.java)
        }
    }

    @Test
    fun `test that uiState names the archive in the Error when the folder is below the root`() =
        runTest {
            getZipArchiveIndexUseCase.stub {
                onBlocking { invoke(ARCHIVE) } doAnswer { throw ZipArchiveException.Corrupted() }
            }

            createViewModel(entryPath = "docs").uiState.test {
                val state = awaitErrorState()
                assertThat(state.title).isEqualTo("docs")
                assertThat(state.archiveName).isEqualTo(ARCHIVE_NAME)
            }
        }

    @Test
    fun `test that processAction Retry reads the archive again when the first read failed`() =
        runTest {
            var attempt = 0
            getZipArchiveIndexUseCase.stub {
                onBlocking { invoke(ARCHIVE) } doAnswer {
                    if (attempt++ == 0) throw ZipArchiveException.RemoteReadFailed()
                    index(entry(0, "a.txt"))
                }
            }

            underTest.uiState.test {
                awaitErrorState()

                underTest.processAction(ZipBrowserAction.Retry)

                assertThat(awaitData().items.map { it.node.name }).containsExactly("a.txt")
            }
        }

    @Test
    fun `test that uiState shows a sort by date added as last modified`() = runTest {
        stubPreferences(ViewType.LIST, SortOrder.ORDER_CREATION_ASC)
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            assertThat(awaitData().sortConfiguration.sortOption).isEqualTo(NodeSortOption.Modified)
        }
    }

    @Test
    fun `test that uiState falls back to name when the archive has no data for the sort`() =
        runTest {
            stubPreferences(ViewType.LIST, SortOrder.ORDER_LABEL_ASC)
            stubIndex(entry(0, "a.txt"))

            underTest.uiState.test {
                assertThat(awaitData().sortConfiguration.sortOption).isEqualTo(NodeSortOption.Name)
            }
        }

    @Test
    fun `test that uiState shows the archive name as the title at the root`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            assertThat(awaitData().title).isEqualTo(ARCHIVE_NAME)
        }
    }

    @Test
    fun `test that uiState shows the folder name as the title below the root`() = runTest {
        stubIndex(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"))

        createViewModel(entryPath = "docs").uiState.test {
            assertThat(awaitData().title).isEqualTo("docs")
        }
    }

    @Test
    fun `test that uiState lists only the children of the folder it opened at`() = runTest {
        stubIndex(
            entry(0, "docs", isDirectory = true),
            entry(1, "docs/a.txt"),
            entry(2, "other.txt"),
        )

        createViewModel(entryPath = "docs").uiState.test {
            assertThat(awaitData().items.map { it.node.name }).containsExactly("a.txt")
        }
    }

    @Test
    fun `test that uiState reports an encrypted archive without failing to list it`() = runTest {
        stubIndex(entry(0, "secret.txt", isEncrypted = true), isEncrypted = true)

        underTest.uiState.test {
            val state = awaitData()
            assertThat(state.isEncrypted).isTrue()
            assertThat(state.items).hasSize(1)
        }
    }

    @Test
    fun `test that uiState lists folders before files whatever the sort order is`() = runTest {
        stubPreferences(ViewType.LIST, SortOrder.ORDER_SIZE_DESC)
        stubIndex(
            entry(0, "zzz", isDirectory = true),
            entry(1, "aaa.txt", size = 100L),
        )

        underTest.uiState.test {
            assertThat(awaitData().items.map { it.node.name })
                .containsExactly("zzz", "aaa.txt").inOrder()
        }
    }

    @Test
    fun `test that uiState sorts the folder with the sort order stored for the whole app`() =
        runTest {
            stubPreferences(ViewType.LIST, SortOrder.ORDER_SIZE_DESC)
            stubIndex(
                entry(0, "small.txt", size = 1L),
                entry(1, "big.txt", size = 100L),
                entry(2, "medium.txt", size = 50L),
            )

            underTest.uiState.test {
                val state = awaitData()
                assertThat(state.items.map { it.node.name })
                    .containsExactly("big.txt", "medium.txt", "small.txt").inOrder()
                assertThat(state.sortConfiguration.sortOption).isEqualTo(NodeSortOption.Size)
            }
        }

    @Test
    fun `test that uiState builds the list for the zip browser source type`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test { awaitData() }

        verify(nodeViewItemMapper)(
            nodeList = any(),
            nodeSourceType = eq(NodeSourceType.ZIP_BROWSER),
            highlightedNodeId = anyOrNull(),
            isHiddenNodesEnabled = any(),
            highlightedNames = anyOrNull(),
            isContactVerificationOn = any(),
            isPublicNodes = any(),
        )
    }

    @Test
    fun `test that uiState does not resolve any file type for a folder entry`() = runTest {
        stubIndex(entry(0, "folder", isDirectory = true))

        underTest.uiState.test { awaitData() }

        verifyNoInteractions(getFileTypeInfoByNameUseCase)
    }

    @Test
    fun `test that uiState lists the entries when the view type cannot be read`() = runTest {
        whenever(monitorFolderViewTypeUseCase(eq(FOLDER_KEY), any()))
            .thenReturn(flow { throw IOException("DataStore is not readable") })
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            val state = awaitData()
            assertThat(state.items.map { it.node.name }).containsExactly("a.txt")
            assertThat(state.currentViewType).isEqualTo(ViewType.LIST)
        }
    }

    @Test
    fun `test that uiState is Error when the listing cannot be built`() = runTest {
        stubIndex(entry(0, "a.txt"))
        nodeViewItemMapper.stub {
            onBlocking {
                invoke(any(), any(), anyOrNull(), any(), anyOrNull(), any(), any())
            } doAnswer { throw IllegalStateException("The mapper failed") }
        }

        underTest.uiState.test {
            assertThat(awaitErrorState().cause).isInstanceOf(ZipArchiveException.Corrupted::class.java)
        }
    }

    @Test
    fun `test that processAction stores a view type change where every folder of the archive reads it`() =
        runTest {
            underTest.processAction(ZipBrowserAction.ChangeViewType(ViewType.GRID))

            verify(setFolderViewTypeUseCase).invoke(
                folderKey = eq(FOLDER_KEY),
                viewType = eq(ViewType.GRID),
                currentSortOrder = eq(SortOrder.ORDER_DEFAULT_ASC),
                orElse = any(),
            )
        }

    @Test
    fun `test that processAction stores a sort change where every folder of the archive reads it`() =
        runTest {
            underTest.processAction(
                ZipBrowserAction.SortChanged(
                    NodeSortConfiguration(NodeSortOption.Size, SortDirection.Descending)
                )
            )

            verify(setFolderSortOrderUseCase).invoke(
                folderKey = eq(FOLDER_KEY),
                sortOrder = eq(SortOrder.ORDER_SIZE_DESC),
                currentViewType = eq(ViewType.LIST),
                orElse = any(),
            )
        }

    @Test
    fun `test that processAction does not crash when the view type cannot be stored`() = runTest {
        setFolderViewTypeUseCase.stub {
            onBlocking { invoke(any(), any(), any(), any()) } doAnswer {
                throw IOException("DataStore is not writable")
            }
        }

        underTest.processAction(ZipBrowserAction.ChangeViewType(ViewType.GRID))

        verify(setFolderViewTypeUseCase).invoke(any(), any(), any(), any())
    }

    @Test
    fun `test that processAction does not crash when the sort order cannot be stored`() = runTest {
        setFolderSortOrderUseCase.stub {
            onBlocking { invoke(any(), any(), any(), any()) } doAnswer {
                throw IOException("DataStore is not writable")
            }
        }

        underTest.processAction(
            ZipBrowserAction.SortChanged(
                NodeSortConfiguration(NodeSortOption.Size, SortDirection.Descending)
            )
        )

        verify(setFolderSortOrderUseCase).invoke(any(), any(), any(), any())
    }

    @Test
    fun `test that uploadSelection extracts the selected entry paths`() = runTest {
        stubUploadBatch(flowOf(finished(listOf("/cache/a.txt"))))

        underTest.uploadSelection(listOf("a.txt", "b.txt"))

        verify(extractZipEntriesForUploadUseCase)(
            eq(ARCHIVE),
            eq(listOf("a.txt", "b.txt")),
            anyOrNull(),
            anyOrNull(),
            anyOrNull(),
        )
    }

    @Test
    fun `test that uploadSelection publishes the finished batch`() = runTest {
        val finished = finished(listOf("/cache/a.txt"))
        stubUploadBatch(flowOf(finished))

        underTest.uiState.test {
            underTest.uploadSelection(listOf("a.txt"))

            val state = expectMostRecentItem()
            assertThat(state.batchFinishedEvent)
                .isEqualTo(triggered(ZipBatchProgress(ZipBatchAction.UploadToMega, finished)))
            assertThat(state.batchInProgress).isNull()
        }
    }

    @Test
    fun `test that uploadSelection publishes the progress while the batch runs`() = runTest {
        val progress = ZipBatchExtractionState.InProgress(0, 2, "a.txt")
        stubUploadBatch(flow {
            emit(progress)
            awaitCancellation()
        })

        underTest.uiState.test {
            underTest.uploadSelection(listOf("a.txt"))

            assertThat(expectMostRecentItem().batchInProgress)
                .isEqualTo(ZipBatchProgress(ZipBatchAction.UploadToMega, progress))
        }
    }

    @Test
    fun `test that uploadSelection publishes a lost connection`() = runTest {
        val failed = ZipBatchExtractionState.Failed(ZipArchiveException.RemoteReadFailed())
        stubUploadBatch(flowOf(failed))

        underTest.uiState.test {
            underTest.uploadSelection(listOf("a.txt"))

            assertThat(expectMostRecentItem().batchFinishedEvent)
                .isEqualTo(triggered(ZipBatchProgress(ZipBatchAction.UploadToMega, failed)))
        }
    }

    @Test
    fun `test that onBatchFinishedEventConsumed consumes the batch result`() = runTest {
        stubUploadBatch(flowOf(finished(listOf("/cache/a.txt"))))

        underTest.uiState.test {
            underTest.uploadSelection(listOf("a.txt"))
            underTest.onBatchFinishedEventConsumed()

            assertThat(expectMostRecentItem().batchFinishedEvent).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that cancelExtraction clears the progress of the batch`() = runTest {
        stubUploadBatch(flow {
            emit(ZipBatchExtractionState.InProgress(0, 2, "a.txt"))
            awaitCancellation()
        })

        underTest.uiState.test {
            underTest.uploadSelection(listOf("a.txt"))
            underTest.cancelExtraction()

            assertThat(expectMostRecentItem().batchInProgress).isNull()
        }
    }

    @Test
    fun `test that uploadSelection asks for the password when an entry of the batch needs one`() =
        runTest {
            stubLockedUploadBatch()

            underTest.uiState.test {
                underTest.uploadSelection(listOf("docs"))

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
            }
        }

    @Test
    fun `test that uploadSelection keeps the extracted entries and extracts the locked one when the password is entered`() =
        runTest {
            val passwords = stubLockedUploadBatch()

            underTest.uiState.test {
                underTest.uploadSelection(listOf("docs"))
                underTest.onPasswordEntered(PASSWORD)

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed())
                assertThat(state.batchFinishedEvent).isEqualTo(
                    triggered(
                        ZipBatchProgress(
                            ZipBatchAction.UploadToMega,
                            finished(
                                extractedPaths = listOf(PLAIN_EXTRACTED, LOCKED_EXTRACTED),
                                rootPaths = listOf(DOCS_ROOT),
                            ),
                        )
                    )
                )
            }
            assertThat(passwords).containsExactly(PASSWORD)
        }

    @Test
    fun `test that uploadSelection reports the locked entry as failed when the password prompt is dismissed`() =
        runTest {
            stubLockedUploadBatch()

            underTest.uiState.test {
                underTest.uploadSelection(listOf("docs"))
                underTest.onPasswordPromptDismissed()

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed())
                val result = (state.batchFinishedEvent as StateEventWithContentTriggered).content
                val finished = result.state as ZipBatchExtractionState.Finished
                assertThat(finished.extractedPaths).containsExactly(PLAIN_EXTRACTED)
                assertThat(finished.failures.keys).containsExactly(LOCKED_ENTRY)
            }
        }

    @Test
    fun `test that uploadSelection says that the password was wrong when the batch asks again`() =
        runTest {
            stubUploadBatch { request ->
                flow {
                    request.requestPassword(LOCKED_ENTRY, ZipArchiveException.WrongPassword)
                    awaitCancellation()
                }
            }

            underTest.uiState.test {
                underTest.uploadSelection(listOf("docs"))

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(true))
            }
        }

    @Test
    fun `test that cancelExtraction closes the password prompt of the batch`() = runTest {
        stubLockedUploadBatch()

        underTest.uiState.test {
            underTest.uploadSelection(listOf("docs"))
            underTest.cancelExtraction()

            assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that uploadSelection keeps the password prompt when the screen comes back after the state stopped`() =
        runTest {
            val passwords = stubLockedUploadBatch()
            underTest.uiState.test {
                underTest.uploadSelection(listOf("docs"))
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
            }

            advanceTimeBy(PAST_UI_STATE_STOP_TIMEOUT)
            clearInvocations(getZipArchiveIndexUseCase)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
                verify(getZipArchiveIndexUseCase).invoke(ARCHIVE)

                underTest.onPasswordEntered(PASSWORD)

                assertThat(expectMostRecentItem().batchFinishedEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
            assertThat(passwords).containsExactly(PASSWORD)
        }

    @Test
    fun `test that saveSelection extracts the locked entry when the password is entered`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(false)
            whenever(getOrCreateDownloadLocationUseCase()).thenReturn(DESTINATION)
            val passwords = mutableListOf<CharArray?>()
            whenever(
                saveZipEntriesToFolderUseCase(any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
            ).thenAnswer { invocation ->
                val request = invocation.arguments[5] as ZipBatchPasswordRequest
                flow {
                    passwords += request.requestPassword(LOCKED_ENTRY, ZipArchiveException.PasswordRequired)
                    emit(finished(listOf("docs/plain.txt", "docs/secret.txt"), listOf("docs")))
                }
            }

            underTest.uiState.test {
                underTest.saveSelection(listOf("docs"))
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))

                underTest.onPasswordEntered(PASSWORD)

                assertThat(expectMostRecentItem().batchFinishedEvent)
                    .isInstanceOf(StateEventWithContentTriggered::class.java)
            }
            assertThat(passwords).containsExactly(PASSWORD)
        }

    @Test
    fun `test that a typed password is held after a batch entry that needed it is extracted with it`() =
        runTest {
            stubLockedUploadBatch()

            underTest.uploadSelection(listOf("docs"))
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
        }

    @Test
    fun `test that a typed password is not held when the batch entry that needed it still fails`() =
        runTest {
            stubUploadBatch { request ->
                flow {
                    request.requestPassword(LOCKED_ENTRY, ZipArchiveException.PasswordRequired)
                    emit(
                        ZipBatchExtractionState.Finished(
                            extractedPaths = emptyList(),
                            failures = mapOf(LOCKED_ENTRY to ZipArchiveException.EntryExtractionFailed(LOCKED_ENTRY)),
                        )
                    )
                }
            }

            underTest.uploadSelection(listOf("docs"))
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isNull()
        }

    @Test
    fun `test that saveSelection copies the selection into the download location`() = runTest {
        whenever(shouldAskDownloadDestinationUseCase()).thenReturn(false)
        whenever(getOrCreateDownloadLocationUseCase()).thenReturn(DESTINATION)
        stubSaveBatch(flowOf(finished(listOf("a.txt"))))

        underTest.saveSelection(listOf("a.txt"))

        verify(saveZipEntriesToFolderUseCase)(
            eq(ARCHIVE),
            eq(listOf("a.txt")),
            eq(UriPath(DESTINATION)),
            anyOrNull(),
            anyOrNull(),
            anyOrNull(),
        )
    }

    @Test
    fun `test that saveSelection asks for a folder when the app is set to ask every time`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(true)

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))

                assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(triggered)
            }
            verifyNoInteractions(saveZipEntriesToFolderUseCase)
        }

    @Test
    fun `test that saveSelection copies into the download location when the download setting cannot be read`() =
        runTest {
            shouldAskDownloadDestinationUseCase.stub {
                onBlocking { invoke() } doAnswer { throw SecurityException("No persistable permission") }
            }
            whenever(getOrCreateDownloadLocationUseCase()).thenReturn(DESTINATION)
            stubSaveBatch(flowOf(finished(listOf("a.txt"))))

            underTest.saveSelection(listOf("a.txt"))

            verify(saveZipEntriesToFolderUseCase)(
                eq(ARCHIVE),
                eq(listOf("a.txt")),
                eq(UriPath(DESTINATION)),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        }

    @Test
    fun `test that saveSelection asks for a folder when neither the setting nor the download location can be read`() =
        runTest {
            shouldAskDownloadDestinationUseCase.stub {
                onBlocking { invoke() } doAnswer { throw IOException("DataStore is not readable") }
            }
            getOrCreateDownloadLocationUseCase.stub {
                onBlocking { invoke() } doAnswer { throw IOException("DataStore is not readable") }
            }

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))

                assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that saveSelection does not ask for a folder when the save is cancelled`() =
        runTest {
            shouldAskDownloadDestinationUseCase.stub {
                onBlocking { invoke() } doSuspendableAnswer { awaitCancellation() }
            }

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))
                underTest.cancelExtraction()

                assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(consumed)
            }
            underTest.onDestinationPicked(PICKED_DESTINATION)
            verifyNoInteractions(saveZipEntriesToFolderUseCase)
        }

    @Test
    fun `test that onDestinationPicked copies the selection into the folder the user picked`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(true)
            stubSaveBatch(flowOf(finished(listOf("docs"))))

            underTest.uiState.test {
                underTest.saveSelection(listOf("docs"))
                underTest.onDestinationPicked(PICKED_DESTINATION)

                assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(consumed)
            }
            verify(saveZipEntriesToFolderUseCase)(
                eq(ARCHIVE),
                eq(listOf("docs")),
                eq(UriPath(PICKED_DESTINATION)),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        }

    @Test
    fun `test that onFolderPickerLaunched consumes the request and keeps the selection for the picked folder`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(true)
            stubSaveBatch(flowOf(finished(listOf("a.txt"))))

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))
                underTest.onFolderPickerLaunched()

                assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(consumed)
            }
            underTest.onDestinationPicked(PICKED_DESTINATION)
            verify(saveZipEntriesToFolderUseCase)(
                eq(ARCHIVE),
                eq(listOf("a.txt")),
                eq(UriPath(PICKED_DESTINATION)),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
            )
        }

    @Test
    fun `test that onDestinationPicked names the folder the user picked in the finished save`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(true)
            whenever(getDocumentEntityUseCase(UriPath(PICKED_DESTINATION))).thenReturn(
                DocumentEntity(
                    name = "Holiday 2026",
                    size = 0,
                    lastModified = 0,
                    uri = UriPath(PICKED_DESTINATION),
                    isFolder = true,
                )
            )
            val finished = finished(listOf("a.txt"))
            stubSaveBatch(flowOf(finished))

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))
                underTest.onDestinationPicked(PICKED_DESTINATION)

                assertThat(expectMostRecentItem().batchFinishedEvent).isEqualTo(
                    triggered(ZipBatchProgress(ZipBatchAction.SaveToDevice("Holiday 2026"), finished))
                )
            }
        }

    @Test
    fun `test that saveSelection names the last segment of a path it cannot read in the finished save`() =
        runTest {
            whenever(shouldAskDownloadDestinationUseCase()).thenReturn(false)
            whenever(getOrCreateDownloadLocationUseCase()).thenReturn(DESTINATION)
            val finished = finished(listOf("a.txt"))
            stubSaveBatch(flowOf(finished))

            underTest.uiState.test {
                underTest.saveSelection(listOf("a.txt"))

                assertThat(expectMostRecentItem().batchFinishedEvent).isEqualTo(
                    triggered(ZipBatchProgress(ZipBatchAction.SaveToDevice("Download"), finished))
                )
            }
        }

    @Test
    fun `test that onDestinationPickerDismissed copies nothing`() = runTest {
        whenever(shouldAskDownloadDestinationUseCase()).thenReturn(true)

        underTest.uiState.test {
            underTest.saveSelection(listOf("a.txt"))
            underTest.onDestinationPickerDismissed()

            assertThat(expectMostRecentItem().folderPickerEvent).isEqualTo(consumed)
        }
        underTest.onDestinationPicked(PICKED_DESTINATION)
        verifyNoInteractions(saveZipEntriesToFolderUseCase)
    }

    @Test
    fun `test that onEntryMenuClicked opens the options of an entry that is not locked`() =
        runTest {
            stubIndex(entry(0, "a.txt"))

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode("a.txt"))

                assertThat(expectMostRecentItem().entryOptionsEvent)
                    .isEqualTo(triggered(fileNode("a.txt")))
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked asks for the password before the options of a locked entry`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(triggered(false))
                assertThat(state.entryOptionsEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that onEntryMenuClicked opens the options and holds the password once it is correct`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            whenever(validateZipPasswordUseCase(ARCHIVE, PASSWORD)).thenReturn(true)

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())
                underTest.onPasswordEntered(PASSWORD)

                assertThat(expectMostRecentItem().entryOptionsEvent)
                    .isEqualTo(triggered(fileNode()))
                assertThat(zipArchivePasswords[ARCHIVE]).isEqualTo(PASSWORD)
            }
        }

    @Test
    fun `test that onEntryMenuClicked asks again when the password for the options is wrong`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            whenever(validateZipPasswordUseCase(any(), any())).thenReturn(false)

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())
                underTest.onPasswordEntered("wrong".toCharArray())

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(triggered(true))
                assertThat(state.entryOptionsEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that onEntryMenuClicked opens the options without a prompt when another screen holds the password`() =
        runTest {
            zipArchivePasswords.hold(ARCHIVE, PASSWORD)
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            val underTest = createViewModel()

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())

                val state = expectMostRecentItem()
                assertThat(state.entryOptionsEvent).isEqualTo(triggered(fileNode()))
                assertThat(state.passwordPromptEvent).isEqualTo(consumed())
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked does not open the options when the prompt is dismissed`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())
                underTest.onPasswordPromptDismissed()

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed())
                assertThat(state.entryOptionsEvent).isEqualTo(consumed())
                verifyNoInteractions(validateZipPasswordUseCase)
            }
        }

    @Test
    fun `test that onEntryMenuClicked reports the failure when the password cannot be checked`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            val cause = ZipArchiveException.RemoteReadFailed()
            whenever(validateZipPasswordUseCase(any(), any())).thenAnswer { throw cause }

            underTest.uiState.test {
                awaitData()
                underTest.onEntryMenuClicked(fileNode())
                underTest.onPasswordEntered(PASSWORD)

                val state = expectMostRecentItem()
                assertThat(state.entryOpenEvent).isEqualTo(triggered(ZipEntryOpenState.Failed(cause)))
                assertThat(state.entryOptionsEvent).isEqualTo(consumed())
                assertThat(state.extractingEntry).isNull()
                assertThat(zipArchivePasswords[ARCHIVE]).isNull()
            }
        }

    @Test
    fun `test that onEntryOptionsEventConsumed consumes the options event`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            awaitData()
            underTest.onEntryMenuClicked(fileNode("a.txt"))
            underTest.onEntryOptionsEventConsumed()

            assertThat(expectMostRecentItem().entryOptionsEvent).isEqualTo(consumed())
        }
    }

    @Test
    fun `test that openEntry asks for the password when the entry is locked`() = runTest {
        stubLockedEntry()

        underTest.uiState.test {
            underTest.openEntry(fileNode())

            val state = expectMostRecentItem()
            assertThat(state.passwordPromptEvent).isEqualTo(triggered(false))
            assertThat(state.entryOpenEvent).isEqualTo(consumed())
            assertThat(state.extractingEntry).isNull()
        }
    }

    @Test
    fun `test that openEntry opens the tapped entry when the password is entered`() = runTest {
        stubLockedEntry()

        underTest.uiState.test {
            underTest.openEntry(fileNode())
            underTest.onPasswordEntered(PASSWORD)

            val state = expectMostRecentItem()
            assertThat(state.passwordPromptEvent).isEqualTo(consumed())
            assertThat(state.entryOpenEvent.extracted().localPath).isEqualTo(EXTRACTED)
        }
    }

    @Test
    fun `test that openEntry asks again and says the password was wrong when the archive rejects it`() =
        runTest {
            extractZipEntryToFileUseCase.stub {
                onBlocking { invoke(eq(ARCHIVE), eq(LOCKED_FILE), anyOrNull()) } doAnswer {
                    if (it.arguments[2] == null) {
                        throw ZipArchiveException.PasswordRequired
                    } else {
                        throw ZipArchiveException.WrongPassword
                    }
                }
            }

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                underTest.onPasswordEntered("nope".toCharArray())

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(true))
            }
        }

    @Test
    fun `test that openEntry reuses the password for the next entry without asking again`() =
        runTest {
            stubLockedEntry()
            extractZipEntryToFileUseCase.stub {
                onBlocking { invoke(eq(ARCHIVE), eq("other.txt"), anyOrNull()) } doAnswer {
                    if (it.arguments[2] == null) throw ZipArchiveException.PasswordRequired
                    "/cache/other.txt"
                }
            }

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                underTest.onPasswordEntered(PASSWORD)
                underTest.onEntryOpenEventConsumed()

                underTest.openEntry(fileNode(path = "other.txt"))

                val state = expectMostRecentItem()
                assertThat(state.passwordPromptEvent).isEqualTo(consumed())
                assertThat(state.entryOpenEvent.extracted().localPath).isEqualTo("/cache/other.txt")
            }
        }

    @Test
    fun `test that openEntry asks without the incorrect password error after a wrong password is dismissed`() =
        runTest {
            extractZipEntryToFileUseCase.stub {
                onBlocking { invoke(eq(ARCHIVE), eq(LOCKED_FILE), anyOrNull()) } doAnswer {
                    val password = it.arguments[2] as CharArray?
                    when {
                        password == null -> throw ZipArchiveException.PasswordRequired
                        password.contentEquals(PASSWORD) -> EXTRACTED
                        else -> throw ZipArchiveException.WrongPassword
                    }
                }
            }

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                underTest.onPasswordEntered("wrong".toCharArray())
                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(true))
                underTest.onPasswordPromptDismissed()

                underTest.openEntry(fileNode())

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
            }
        }

    @Test
    fun `test that openEntry drops the waiting entry when the password prompt is dismissed`() =
        runTest {
            stubLockedEntry()

            underTest.uiState.test {
                underTest.openEntry(fileNode())
                underTest.onPasswordPromptDismissed()
                underTest.onPasswordEntered(PASSWORD)

                assertThat(expectMostRecentItem().entryOpenEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that openEntry reports where the entry was extracted to`() = runTest {
        stubEntry(NESTED_ARCHIVE, EXTRACTED)

        underTest.uiState.test {
            underTest.openEntry(nestedArchiveNode())

            assertThat(expectMostRecentItem().entryOpenEvent).isEqualTo(
                triggered<ZipEntryOpenState>(
                    ZipEntryOpenState.Extracted(
                        localPath = EXTRACTED,
                        name = NESTED_ARCHIVE,
                        size = 1L,
                        type = UnMappedFileTypeInfo(extension = "zip"),
                        isNestedArchive = true,
                    )
                )
            )
        }
    }

    @Test
    fun `test that openEntry shows the entry while it is extracted`() = runTest {
        extractZipEntryToFileUseCase.stub {
            onBlocking { invoke(eq(ARCHIVE), eq(NESTED_ARCHIVE), anyOrNull()) } doSuspendableAnswer {
                awaitCancellation()
            }
        }

        underTest.uiState.test {
            underTest.openEntry(nestedArchiveNode())

            assertThat(expectMostRecentItem().extractingEntry)
                .isEqualTo(ZipEntryOpenState.Extracting(NESTED_ARCHIVE))
        }
    }

    @Test
    fun `test that openEntry reports the failure when the entry cannot be extracted`() = runTest {
        extractZipEntryToFileUseCase.stub {
            onBlocking { invoke(eq(ARCHIVE), eq(NESTED_ARCHIVE), anyOrNull()) } doAnswer {
                throw ZipArchiveException.EntryExtractionFailed(NESTED_ARCHIVE)
            }
        }

        underTest.uiState.test {
            underTest.openEntry(nestedArchiveNode())

            assertThat(expectMostRecentItem().entryOpenEvent.failed().cause)
                .isInstanceOf(ZipArchiveException.EntryExtractionFailed::class.java)
        }
    }

    @Test
    fun `test that openEntry names the entry that failed when the device has no room for it`() =
        runTest {
            extractZipEntryToFileUseCase.stub {
                onBlocking { invoke(eq(ARCHIVE), eq(NESTED_ARCHIVE), anyOrNull()) } doAnswer {
                    throw ZipArchiveException.InsufficientStorage(
                        requiredBytes = 3_000L,
                        availableBytes = 1_000L,
                    )
                }
            }

            underTest.uiState.test {
                underTest.openEntry(nestedArchiveNode())

                val failed = expectMostRecentItem().entryOpenEvent.failed()
                assertThat(failed.name).isEqualTo(NESTED_ARCHIVE)
                assertThat(failed.notEnoughSpace)
                    .isEqualTo(ZipNotEnoughSpace(fileName = NESTED_ARCHIVE, bytesToFree = 2_000L))
            }
        }

    @Test
    fun `test that openEntry does not report the previous entry when another entry is tapped during its extraction`() =
        runTest {
            extractZipEntryToFileUseCase.stub {
                onBlocking { invoke(eq(ARCHIVE), eq("a.txt"), anyOrNull()) } doSuspendableAnswer {
                    awaitCancellation()
                }
            }
            stubEntry("b.txt", "/cache/b.txt")

            underTest.uiState.test {
                underTest.openEntry(fileNode(path = "a.txt"))
                underTest.openEntry(fileNode(path = "b.txt"))

                val states = cancelAndConsumeRemainingEvents()
                    .filterIsInstance<app.cash.turbine.Event.Item<ZipBrowserUiState>>()
                    .map { it.value }
                assertThat(states.map { it.entryOpenEvent }.filterIsInstance<StateEventWithContentTriggered<*>>()
                    .map { (it.content as ZipEntryOpenState).let { open -> open::class } })
                    .containsExactly(ZipEntryOpenState.Extracted::class)
                assertThat(states.last().entryOpenEvent.extracted().localPath).isEqualTo("/cache/b.txt")
                assertThat(states.last().extractingEntry).isNull()
            }
        }

    @Test
    fun `test that openEntry refuses an entry whose name cannot be read`() = runTest {
        stubIndex(entry(0, NESTED_ARCHIVE, isNameDecodable = false))

        underTest.uiState.test {
            awaitData()
            underTest.openEntry(nestedArchiveNode())

            assertThat(expectMostRecentItem().entryOpenEvent.failed().cause)
                .isInstanceOf(ZipArchiveException.EntryNameUndecodable::class.java)
        }
        verifyNoInteractions(extractZipEntryToFileUseCase)
    }

    @Test
    fun `test that putPreviewSiblings stores the files of the folder that open in the same viewer`() =
        runTest {
            stubIndex(
                entry(0, "b.jpg"),
                entry(1, "a.jpg"),
                entry(2, "c.pdf"),
                entry(3, "folder", isDirectory = true),
            )
            val image = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
            whenever(getFileTypeInfoByNameUseCase(eq("a.jpg"), any())).thenReturn(image)
            whenever(getFileTypeInfoByNameUseCase(eq("b.jpg"), any())).thenReturn(image)
            val key = ZipEntryPreviewNavKey(zipFilePath = ARCHIVE, entryPath = "b.jpg")

            underTest.uiState.test {
                val file = awaitData().items
                    .map { it.node }
                    .filterIsInstance<ZipEntryTypedFileNode>()
                    .first { it.entryPath == "b.jpg" }

                underTest.putPreviewSiblings(key, file)

                assertThat(zipEntryPreviewSiblings.peek(ARCHIVE, "b.jpg"))
                    .containsExactly("a.jpg", "b.jpg")
                    .inOrder()
            }
        }

    @Test
    fun `test that putPreviewSiblings stores the GIF and SVG files of the folder with the other images`() =
        runTest {
            stubIndex(entry(0, "a.jpg"), entry(1, "b.gif"), entry(2, "c.svg"), entry(3, "d.pdf"))
            whenever(getFileTypeInfoByNameUseCase(eq("a.jpg"), any()))
                .thenReturn(StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"))
            whenever(getFileTypeInfoByNameUseCase(eq("b.gif"), any()))
                .thenReturn(GifFileTypeInfo(mimeType = "image/gif", extension = "gif"))
            whenever(getFileTypeInfoByNameUseCase(eq("c.svg"), any()))
                .thenReturn(SvgFileTypeInfo(mimeType = "image/svg+xml", extension = "svg"))
            val key = ZipEntryPreviewNavKey(zipFilePath = ARCHIVE, entryPath = "a.jpg")

            underTest.uiState.test {
                val file = awaitData().items
                    .map { it.node }
                    .filterIsInstance<ZipEntryTypedFileNode>()
                    .first { it.entryPath == "a.jpg" }

                underTest.putPreviewSiblings(key, file)

                assertThat(zipEntryPreviewSiblings.peek(ARCHIVE, "a.jpg"))
                    .containsExactly("a.jpg", "b.gif", "c.svg")
                    .inOrder()
            }
        }

    @Test
    fun `test that rejectIfNameUnreadable lets a readable entry through`() = runTest {
        stubIndex(entry(0, NESTED_ARCHIVE))

        underTest.uiState.test {
            awaitData()

            assertThat(underTest.rejectIfNameUnreadable(nestedArchiveNode())).isFalse()
            expectNoEvents()
        }
    }

    @Test
    fun `test that rejectIfNameUnreadable refuses an entry whose name cannot be read`() = runTest {
        stubIndex(entry(0, NESTED_ARCHIVE, isNameDecodable = false))

        underTest.uiState.test {
            awaitData()

            assertThat(underTest.rejectIfNameUnreadable(nestedArchiveNode())).isTrue()
            assertThat(expectMostRecentItem().entryOpenEvent.failed().cause)
                .isInstanceOf(ZipArchiveException.EntryNameUndecodable::class.java)
        }
    }

    @Test
    fun `test that onEntryOpenEventConsumed consumes the entry so that it is not opened twice`() =
        runTest {
            stubEntry(NESTED_ARCHIVE, EXTRACTED)

            underTest.uiState.test {
                underTest.openEntry(nestedArchiveNode())
                underTest.onEntryOpenEventConsumed()

                assertThat(expectMostRecentItem().entryOpenEvent).isEqualTo(consumed())
            }
        }

    @Test
    fun `test that openEntry starts with the password that another screen of the archive holds`() =
        runTest {
            zipArchivePasswords.hold(ARCHIVE, PASSWORD)
            stubLockedEntry()
            val underTest = createViewModel()

            underTest.uiState.test {
                underTest.openEntry(fileNode())

                assertThat(expectMostRecentItem().entryOpenEvent.extracted().localPath)
                    .isEqualTo(EXTRACTED)
            }
            verify(extractZipEntryToFileUseCase)(
                eq(ARCHIVE),
                eq(LOCKED_FILE),
                argThat { contentEquals(PASSWORD) },
            )
        }

    @Test
    fun `test that onPasswordEntered does not hold the password before an entry accepts it`() =
        runTest {
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isNull()
        }

    @Test
    fun `test that a typed password is held after the entry that needed it opens with it`() =
        runTest {
            stubLockedEntry()

            underTest.openEntry(fileNode())
            underTest.onPasswordEntered(PASSWORD)

            assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
        }

    @Test
    fun `test that a typed password is not held when the archive rejects it`() = runTest {
        extractZipEntryToFileUseCase.stub {
            onBlocking { invoke(eq(ARCHIVE), eq(LOCKED_FILE), anyOrNull()) } doAnswer {
                if (it.arguments[2] == null) {
                    throw ZipArchiveException.PasswordRequired
                } else {
                    throw ZipArchiveException.WrongPassword
                }
            }
        }

        underTest.openEntry(fileNode())
        underTest.onPasswordEntered("nope".toCharArray())

        assertThat(zipArchivePasswords[ARCHIVE]).isNull()
    }

    @Test
    fun `test that onCleared releases the password that the screen holds`() = runTest {
        stubLockedEntry()
        underTest.openEntry(fileNode())
        underTest.onPasswordEntered(PASSWORD)

        clear(underTest)

        assertThat(zipArchivePasswords[ARCHIVE]).isNull()
    }

    @Test
    fun `test that onCleared keeps the password that another screen of the archive holds`() =
        runTest {
            zipArchivePasswords.hold(ARCHIVE, PASSWORD)
            val underTest = createViewModel()

            clear(underTest)

            assertThat(zipArchivePasswords[ARCHIVE]).isSameInstanceAs(PASSWORD)
        }

    @Test
    fun `test that uiState offers extract all with the file count and size at the archive root`() =
        runTest {
            stubIndex(
                entry(0, "docs", isDirectory = true),
                entry(1, "docs/a.txt", size = 10L),
                entry(2, "b.txt", size = 5L),
            )

            underTest.uiState.test {
                assertThat(awaitData().extractAll).isEqualTo(ZipExtractAllInfo(ARCHIVE_NAME, 2, 15L))
            }
        }

    @Test
    fun `test that uiState does not offer extract all below the archive root`() = runTest {
        stubIndex(entry(0, "docs", isDirectory = true), entry(1, "docs/a.txt"))

        createViewModel(entryPath = "docs").uiState.test {
            assertThat(awaitData().extractAll).isNull()
        }
    }

    @Test
    fun `test that extractAllToDevice hands the archive to the background`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            awaitData()
            underTest.extractAllToDevice(PICKED_DESTINATION)

            verify(zipExtractAllScheduler).enqueue(
                ZipExtractAllRequest(
                    archivePath = ARCHIVE,
                    archiveName = ARCHIVE_NAME,
                    destination = ZipExtractAllDestination.Device(PICKED_DESTINATION),
                ),
                null,
            )
            assertThat(expectMostRecentItem().extractAllStartedEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that extractAllToCloudDrive hands the archive to the background`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            awaitData()
            underTest.extractAllToCloudDrive(NodeId(42L))

            verify(zipExtractAllScheduler).enqueue(
                ZipExtractAllRequest(
                    archivePath = ARCHIVE,
                    archiveName = ARCHIVE_NAME,
                    destination = ZipExtractAllDestination.CloudDrive(NodeId(42L)),
                ),
                null,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that extract all reports the running extraction when the archive is already being extracted`() =
        runTest {
            stubIndex(entry(0, "a.txt"))
            zipExtractAllScheduler.stub {
                onBlocking { enqueue(any(), anyOrNull()) } doReturn false
            }

            underTest.uiState.test {
                awaitData()
                underTest.extractAllToDevice(PICKED_DESTINATION)

                val state = expectMostRecentItem()
                assertThat(state.extractAllAlreadyRunningEvent).isEqualTo(triggered)
                assertThat(state.extractAllStartedEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that onExtractAllClicked opens the options when the archive is not being extracted`() =
        runTest {
            stubIndex(entry(0, "a.txt"))

            underTest.uiState.test {
                awaitData()
                underTest.onExtractAllClicked()

                val state = expectMostRecentItem()
                assertThat(state.extractAllSheetEvent).isEqualTo(triggered)
                assertThat(state.extractAllAlreadyRunningEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that onExtractAllClicked reports the running extraction instead of opening the options`() =
        runTest {
            stubIndex(entry(0, "a.txt"))
            whenever(zipExtractAllScheduler.monitorIsExtracting(ARCHIVE)).thenReturn(flowOf(true))

            underTest.uiState.test {
                awaitData()
                underTest.onExtractAllClicked()

                val state = expectMostRecentItem()
                assertThat(state.extractAllAlreadyRunningEvent).isEqualTo(triggered)
                assertThat(state.extractAllSheetEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that the extract all events are consumed`() = runTest {
        stubIndex(entry(0, "a.txt"))
        whenever(zipExtractAllScheduler.monitorIsExtracting(ARCHIVE)).thenReturn(flowOf(true))

        underTest.uiState.test {
            awaitData()
            underTest.onExtractAllClicked()
            underTest.onExtractAllAlreadyRunningEventConsumed()
            underTest.onExtractAllSheetEventConsumed()

            val state = expectMostRecentItem()
            assertThat(state.extractAllAlreadyRunningEvent).isEqualTo(consumed)
            assertThat(state.extractAllSheetEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that onExtractAllStartedEventConsumed consumes the started event`() = runTest {
        stubIndex(entry(0, "a.txt"))

        underTest.uiState.test {
            awaitData()
            underTest.extractAllToDevice(PICKED_DESTINATION)
            underTest.onExtractAllStartedEventConsumed()

            assertThat(expectMostRecentItem().extractAllStartedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that extract all asks for the password first and holds it when the archive is locked`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            val password = "pass".toCharArray()
            whenever(validateZipPasswordUseCase(ARCHIVE, password)).thenReturn(true)

            underTest.uiState.test {
                awaitData()
                underTest.extractAllToDevice(PICKED_DESTINATION)

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(false))
                verifyNoInteractions(zipExtractAllScheduler)

                underTest.onPasswordEntered(password)

                verify(zipExtractAllScheduler).enqueue(any(), eq(password))
                assertThat(zipArchivePasswords[ARCHIVE]).isEqualTo(password)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that extract all asks again when the password of a locked archive is wrong`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            whenever(validateZipPasswordUseCase(any(), any())).thenReturn(false)

            underTest.uiState.test {
                awaitData()
                underTest.extractAllToDevice(PICKED_DESTINATION)
                underTest.onPasswordEntered("wrong".toCharArray())

                assertThat(expectMostRecentItem().passwordPromptEvent).isEqualTo(triggered(true))
                verifyNoInteractions(zipExtractAllScheduler)
            }
        }

    @Test
    fun `test that extract all reports the failure and does not start when the password cannot be checked`() =
        runTest {
            stubIndex(entry(0, LOCKED_FILE, isEncrypted = true), isEncrypted = true)
            val cause = ZipArchiveException.RemoteReadFailed()
            whenever(validateZipPasswordUseCase(any(), any())).thenAnswer { throw cause }

            underTest.uiState.test {
                awaitData()
                underTest.extractAllToDevice(PICKED_DESTINATION)
                underTest.onPasswordEntered("pass".toCharArray())

                assertThat(expectMostRecentItem().entryOpenEvent)
                    .isEqualTo(triggered(ZipEntryOpenState.Failed(cause)))
                verifyNoInteractions(zipExtractAllScheduler)
            }
        }

    @Test
    fun `test that uiState shows an extract all result delivered while the browser is on screen`() =
        runTest {
            stubIndex(entry(0, "a.txt"))
            val result = extractAllResult()

            underTest.uiState.test {
                awaitData()
                underTest.onScreenShown()
                assertThat(zipExtractAllCoordinator.deliver(result)).isTrue()
                assertThat(expectMostRecentItem().extractAllResult).isEqualTo(result)

                underTest.onExtractAllResultHandled(result)

                assertThat(expectMostRecentItem().extractAllResult).isNull()
            }
        }

    @Test
    fun `test that onScreenHidden leaves the extract all result to the notification`() = runTest {
        underTest.onScreenShown()

        underTest.onScreenHidden()

        assertThat(zipExtractAllCoordinator.deliver(extractAllResult())).isFalse()
    }

    private fun extractAllResult() = ZipExtractAllResult(
        request = ZipExtractAllRequest(
            archivePath = ARCHIVE,
            archiveName = ARCHIVE_NAME,
            destination = ZipExtractAllDestination.Device(PICKED_DESTINATION),
        ),
        outcome = ZipExtractAllOutcome.Finished(
            totalCount = 3,
            succeededCount = 2,
            failedNames = listOf("bad.mov"),
            failureReason = null,
        ),
    )

    private fun clear(viewModel: ZipBrowserViewModel) {
        ZipBrowserViewModel::class.java.getDeclaredMethod("onCleared")
            .apply { isAccessible = true }
            .invoke(viewModel)
    }

    private fun createViewModel(
        entryPath: String? = null,
        defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
    ) = ZipBrowserViewModel(
        getZipArchiveIndexUseCase = getZipArchiveIndexUseCase,
        zipEntryNodeMapper = zipEntryNodeMapper,
        nodeViewItemMapper = nodeViewItemMapper,
        monitorViewType = monitorViewType,
        setViewType = setViewType,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        monitorFolderSortOrderUseCase = monitorFolderSortOrderUseCase,
        setFolderSortOrderUseCase = setFolderSortOrderUseCase,
        monitorFolderViewTypeUseCase = monitorFolderViewTypeUseCase,
        setFolderViewTypeUseCase = setFolderViewTypeUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        extractZipEntriesForUploadUseCase = extractZipEntriesForUploadUseCase,
        extractZipEntryToFileUseCase = extractZipEntryToFileUseCase,
        saveZipEntriesToFolderUseCase = saveZipEntriesToFolderUseCase,
        shouldAskDownloadDestinationUseCase = shouldAskDownloadDestinationUseCase,
        getOrCreateDownloadLocationUseCase = getOrCreateDownloadLocationUseCase,
        getDocumentEntityUseCase = getDocumentEntityUseCase,
        validateZipPasswordUseCase = validateZipPasswordUseCase,
        zipExtractAllScheduler = zipExtractAllScheduler,
        zipExtractAllCoordinator = zipExtractAllCoordinator,
        clearUnusedZipStagingFoldersUseCase = clearUnusedZipStagingFoldersUseCase,
        zipArchivePasswords = zipArchivePasswords,
        zipEntryPreviewSiblings = zipEntryPreviewSiblings,
        defaultDispatcher = defaultDispatcher,
        args = ZipBrowserViewModel.Args(
            archivePath = ARCHIVE,
            entryPath = entryPath,
            archiveName = ARCHIVE_NAME,
        ),
    )

    private suspend fun ReceiveTurbine<ZipBrowserUiState>.awaitData(): ZipBrowserListState.Data {
        var item = awaitItem()
        while (item.listState !is ZipBrowserListState.Data) {
            item = awaitItem()
        }
        return item.listState as ZipBrowserListState.Data
    }

    private suspend fun ReceiveTurbine<ZipBrowserUiState>.awaitErrorState(): ZipBrowserListState.Error {
        var item = awaitItem()
        while (item.listState !is ZipBrowserListState.Error) {
            item = awaitItem()
        }
        return item.listState as ZipBrowserListState.Error
    }

    private fun de.palm.composestateevents.StateEventWithContent<ZipEntryOpenState>.extracted() =
        (this as StateEventWithContentTriggered).content as ZipEntryOpenState.Extracted

    private fun de.palm.composestateevents.StateEventWithContent<ZipEntryOpenState>.failed() =
        (this as StateEventWithContentTriggered).content as ZipEntryOpenState.Failed

    private fun stubUploadBatch(batch: Flow<ZipBatchExtractionState>) {
        stubUploadBatch { batch }
    }

    private fun stubUploadBatch(batch: (ZipBatchPasswordRequest) -> Flow<ZipBatchExtractionState>) {
        whenever(
            extractZipEntriesForUploadUseCase(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
        ).thenAnswer { invocation ->
            batch(invocation.arguments[4] as ZipBatchPasswordRequest)
        }
    }

    /**
     * Stubs an upload batch of `docs` whose plain entry extracts and whose locked entry needs the
     * password, as the batch runner does.
     *
     * @return the passwords that the batch received
     */
    private fun stubLockedUploadBatch(): List<CharArray?> {
        val passwords = mutableListOf<CharArray?>()
        stubUploadBatch { request ->
            flow {
                val password =
                    request.requestPassword(LOCKED_ENTRY, ZipArchiveException.PasswordRequired)
                passwords += password
                if (password == null) {
                    emit(
                        ZipBatchExtractionState.Finished(
                            extractedPaths = listOf(PLAIN_EXTRACTED),
                            failures = mapOf(LOCKED_ENTRY to ZipArchiveException.PasswordRequired),
                            rootPaths = listOf(DOCS_ROOT),
                        )
                    )
                } else {
                    emit(finished(listOf(PLAIN_EXTRACTED, LOCKED_EXTRACTED), listOf(DOCS_ROOT)))
                }
            }
        }
        return passwords
    }

    private fun stubSaveBatch(batch: Flow<ZipBatchExtractionState>) {
        whenever(
            saveZipEntriesToFolderUseCase(any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
        ).thenReturn(batch)
    }

    private fun stubLockedEntry() {
        extractZipEntryToFileUseCase.stub {
            onBlocking { invoke(eq(ARCHIVE), eq(LOCKED_FILE), anyOrNull()) } doAnswer {
                if (it.arguments[2] == null) throw ZipArchiveException.PasswordRequired
                EXTRACTED
            }
        }
    }

    private fun stubEntry(entryPath: String, extractedPath: String) {
        extractZipEntryToFileUseCase.stub {
            onBlocking { invoke(eq(ARCHIVE), eq(entryPath), anyOrNull()) } doAnswer { extractedPath }
        }
    }

    private fun finished(
        extractedPaths: List<String>,
        rootPaths: List<String> = extractedPaths,
    ) = ZipBatchExtractionState.Finished(
        extractedPaths = extractedPaths,
        failures = emptyMap(),
        rootPaths = rootPaths,
    )

    private fun fileNode(path: String = LOCKED_FILE) = ZipEntryTypedFileNode(
        entryPath = path,
        archivePath = ARCHIVE,
        isNestedArchive = false,
        id = NodeId(1L),
        name = path.substringAfterLast('/'),
        size = 1L,
        modificationTime = 0L,
        type = UnMappedFileTypeInfo(extension = "txt"),
    )

    private fun nestedArchiveNode() = ZipEntryTypedFileNode(
        entryPath = NESTED_ARCHIVE,
        archivePath = ARCHIVE,
        isNestedArchive = true,
        id = NodeId(1L),
        name = NESTED_ARCHIVE,
        size = 1L,
        modificationTime = 0L,
        type = UnMappedFileTypeInfo(extension = "zip"),
    )

    private fun stubPreferences(viewType: ViewType, sortOrder: SortOrder) {
        whenever(monitorFolderViewTypeUseCase(eq(FOLDER_KEY), any())).thenReturn(flowOf(viewType))
        whenever(monitorFolderSortOrderUseCase(eq(FOLDER_KEY), any())).thenReturn(flowOf(sortOrder))
    }

    private fun stubIndex(vararg entries: ZipArchiveEntry, isEncrypted: Boolean = false) {
        val index = index(*entries, isEncrypted = isEncrypted)
        getZipArchiveIndexUseCase.stub { onBlocking { invoke(ARCHIVE) } doAnswer { index } }
    }

    private fun index(vararg entries: ZipArchiveEntry, isEncrypted: Boolean = false) =
        ZipArchiveIndex(
            archivePath = ARCHIVE,
            entries = entries.associateBy { it.path },
            isEncrypted = isEncrypted,
        )

    private fun entry(
        index: Int,
        path: String,
        isDirectory: Boolean = false,
        size: Long = 1L,
        isEncrypted: Boolean = false,
        isNameDecodable: Boolean = true,
    ) = ZipArchiveEntry(
        index = index,
        path = path,
        name = path.substringAfterLast('/'),
        parentPath = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
        size = size,
        modificationTime = 0L,
        isDirectory = isDirectory,
        isEncrypted = isEncrypted,
        isNameDecodable = isNameDecodable,
    )

    private companion object {
        const val ARCHIVE = "/storage/photos.zip"
        const val ARCHIVE_NAME = "photos.zip"
        const val FOLDER_KEY = "zip_browser"
        const val DESTINATION = "/storage/emulated/0/Download"
        const val PICKED_DESTINATION = "content://tree/primary%3ADownload"
        const val LOCKED_FILE = "secret.txt"
        const val NESTED_ARCHIVE = "inner.zip"
        const val EXTRACTED = "/cache/zip_browser/abc/inner.zip"
        const val LOCKED_ENTRY = "docs/secret.txt"
        const val DOCS_ROOT = "/cache/staging/docs"
        const val PLAIN_EXTRACTED = "/cache/staging/docs/plain.txt"
        const val LOCKED_EXTRACTED = "/cache/staging/docs/secret.txt"
        val PASSWORD = "123456".toCharArray()
    }
}
