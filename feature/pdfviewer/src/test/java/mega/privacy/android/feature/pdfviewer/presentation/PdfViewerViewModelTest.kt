package mega.privacy.android.feature.pdfviewer.presentation

import android.content.Context
import android.content.res.Resources
import android.graphics.RectF
import android.net.Uri
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.shockwave.pdfium.PdfTextMatch
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.core.nodecomponents.mapper.OfflineTypedNodeMapper
import mega.privacy.android.core.nodecomponents.model.OfflineTypedFileNode
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.exception.DataTooLargeException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetBoundedDataBytesFromUrlUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.GetFileLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetFolderLinkNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriUseCase
import mega.privacy.android.domain.usecase.node.GetPublicNodeByIdUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishOrDeletedUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.pdf.GetLastPageViewedInPdfUseCase
import mega.privacy.android.domain.usecase.pdf.SetOrUpdateLastPageViewedInPdfUseCase
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerSource
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionDragAnchor
import mega.privacy.android.feature.pdfviewer.presentation.model.SelectionHandle
import mega.privacy.android.feature.pdfviewer.search.FakePdfSearchEngine
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineFactory
import mega.privacy.android.feature.pdfviewer.search.PdfTextRange
import mega.privacy.android.feature_flags.AppFeatures
import mega.privacy.mobile.analytics.core.event.identifier.EventIdentifier
import mega.privacy.mobile.analytics.event.PdfViewerAllTextSelectedEvent
import mega.privacy.mobile.analytics.event.PdfViewerSearchMenuToolbarEvent
import mega.privacy.mobile.analytics.event.PdfViewerSearchPerformedEvent
import mega.privacy.mobile.analytics.event.PdfViewerTextCopiedEvent
import mega.privacy.mobile.analytics.event.PdfViewerTextSelectedEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File
import java.net.URL
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PdfViewerViewModelTest {

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(StandardTestDispatcher())

        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val STREAMING_URL = "http://127.0.0.1:4443/abc/document.pdf"
    }

    private val testDispatcher: TestDispatcher get() = extension.testDispatcher

    private lateinit var underTest: PdfViewerViewModel

    private val getLastPageViewedInPdfUseCase = mock<GetLastPageViewedInPdfUseCase>()
    private val setOrUpdateLastPageViewedInPdfUseCase =
        mock<SetOrUpdateLastPageViewedInPdfUseCase>()
    private val getBoundedDataBytesFromUrlUseCase = mock<GetBoundedDataBytesFromUrlUseCase>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val saveRecentlyUsedItemIfQualifiesUseCase =
        mock<SaveRecentlyUsedItemIfQualifiesUseCase>()
    private val monitorOfflineNodeUpdatesUseCase = mock<MonitorOfflineNodeUpdatesUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val isNodeInRubbishOrDeletedUseCase = mock<IsNodeInRubbishOrDeletedUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getNodeByIdUseCase = mock<GetNodeByIdUseCase>()
    private val getPublicNodeUseCase = mock<GetPublicNodeUseCase>()
    private val getPublicNodeByIdUseCase = mock<GetPublicNodeByIdUseCase>()
    private val getChatFileUseCase = mock<GetChatFileUseCase>()
    private val getOfflineFileInformationByIdUseCase =
        mock<GetOfflineFileInformationByIdUseCase>()
    private val offlineTypedNodeMapper = mock<OfflineTypedNodeMapper>()
    private val getNodeContentUriUseCase = mock<GetNodeContentUriUseCase>()
    private val getFileLinkNodeContentUriUseCase = mock<GetFileLinkNodeContentUriUseCase>()
    private val getFolderLinkNodeContentUriUseCase = mock<GetFolderLinkNodeContentUriUseCase>()
    private val context = mock<Context>()

    private val defaultArgs = PdfViewerViewModel.Args(
        nodeHandle = 12345L,
        localOrExternalUri = "https://example.com/test/document.pdf",
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        mimeType = "application/pdf",
        title = "Test Document.pdf",
        chatId = null,
        messageId = null,
    )

    @BeforeEach
    fun setUp() = runTest {
        // Reset use case mocks to prevent test pollution
        reset(
            getLastPageViewedInPdfUseCase,
            setOrUpdateLastPageViewedInPdfUseCase,
            getBoundedDataBytesFromUrlUseCase,
            monitorConnectivityUseCase,
            saveRecentlyUsedItemIfQualifiesUseCase,
            monitorOfflineNodeUpdatesUseCase,
            monitorNodeUpdatesUseCase,
            isNodeInRubbishOrDeletedUseCase,
            getFeatureFlagValueUseCase,
            getNodeByIdUseCase,
            getPublicNodeUseCase,
            getPublicNodeByIdUseCase,
            getChatFileUseCase,
            getOfflineFileInformationByIdUseCase,
            offlineTypedNodeMapper,
            getNodeContentUriUseCase,
            getFileLinkNodeContentUriUseCase,
            getFolderLinkNodeContentUriUseCase,
            context,
        )

        // Mock ContentResolver so PdfSearchEngine doesn't crash when opening URIs in tests.
        whenever(context.contentResolver).thenReturn(mock())
        // Mock Resources to prevent NPE in PdfiumCore initialization
        val resources = mock<Resources>()
        val displayMetrics = android.util.DisplayMetrics()
        whenever(resources.displayMetrics).thenReturn(displayMetrics)
        whenever(context.resources).thenReturn(resources)
        whenever(getLastPageViewedInPdfUseCase(12345L)).thenReturn(1)
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(flowOf(emptyList()))
        whenever(monitorNodeUpdatesUseCase()).thenReturn(emptyFlow())
        wheneverBlocking { isNodeInRubbishOrDeletedUseCase(any()) }.thenReturn(false)
        wheneverBlocking { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }.thenReturn(false)
        wheneverBlocking { getFeatureFlagValueUseCase(ApiFeatures.PdfViewerTextSelection) }
            .thenReturn(true)
    }

    private fun initViewModel(
        args: PdfViewerViewModel.Args = defaultArgs,
        pdfSearchEngineFactory: PdfSearchEngineFactory = object : PdfSearchEngineFactory {
            override fun create(context: Context) = FakePdfSearchEngine()
        },
    ): PdfViewerViewModel {
        return PdfViewerViewModel(
            args = args,
            context = context,
            pdfSearchEngineFactory = pdfSearchEngineFactory,
            getLastPageViewedInPdfUseCase = getLastPageViewedInPdfUseCase,
            setOrUpdateLastPageViewedInPdfUseCase = setOrUpdateLastPageViewedInPdfUseCase,
            getBoundedDataBytesFromUrlUseCase = getBoundedDataBytesFromUrlUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            isNodeInRubbishOrDeletedUseCase = isNodeInRubbishOrDeletedUseCase,
            saveRecentlyUsedItemIfQualifiesUseCase = saveRecentlyUsedItemIfQualifiesUseCase,
            ioDispatcher = testDispatcher,
            applicationScope = CoroutineScope(testDispatcher),
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getPublicNodeUseCase = getPublicNodeUseCase,
            getPublicNodeByIdUseCase = getPublicNodeByIdUseCase,
            getChatFileUseCase = getChatFileUseCase,
            getOfflineFileInformationByIdUseCase = getOfflineFileInformationByIdUseCase,
            offlineTypedNodeMapper = offlineTypedNodeMapper,
            getNodeContentUriUseCase = getNodeContentUriUseCase,
            getFileLinkNodeContentUriUseCase = getFileLinkNodeContentUriUseCase,
            getFolderLinkNodeContentUriUseCase = getFolderLinkNodeContentUriUseCase,
        )
    }

    @Test
    fun `test that isFileExplorerEnabled is true when FileExplorer feature flag is enabled`() =
        runTest {
            wheneverBlocking { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }
                .thenReturn(true)
            underTest = initViewModel()
            advanceUntilIdle()
            underTest.state.test {
                assertThat(awaitItem().isFileExplorerEnabled).isTrue()
            }
            verifyBlocking(getFeatureFlagValueUseCase) {
                invoke(AppFeatures.CloudExplorer)
            }
        }

    @Test
    fun `test that isFileExplorerEnabled is false when FileExplorer feature flag is disabled`() =
        runTest {
            wheneverBlocking { getFeatureFlagValueUseCase(AppFeatures.CloudExplorer) }
                .thenReturn(false)
            underTest = initViewModel()
            advanceUntilIdle()
            underTest.state.test {
                assertThat(awaitItem().isFileExplorerEnabled).isFalse()
            }
            verifyBlocking(getFeatureFlagValueUseCase) {
                invoke(AppFeatures.CloudExplorer)
            }
        }

    @Test
    fun `test that initial state has correct title from args`() = runTest {
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.title).isEqualTo("Test Document.pdf")
        }
    }

    @Test
    fun `test that initial state has correct nodeHandle from args`() = runTest {
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.nodeHandle).isEqualTo(12345L)
        }
    }

    @Test
    fun `test that toggleToolbarVisibility toggles isToolbarVisible`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            val initialState = awaitItem()
            assertThat(initialState.isToolbarVisible).isTrue()

            underTest.toggleToolbarVisibility()
            assertThat(awaitItem().isToolbarVisible).isFalse()

            underTest.toggleToolbarVisibility()
            assertThat(awaitItem().isToolbarVisible).isTrue()
        }
    }

    @Test
    fun `test that hideToolbar sets isToolbarVisible to false`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.hideToolbar()
            assertThat(awaitItem().isToolbarVisible).isFalse()
        }
    }

    @Test
    fun `test that onPageChanged updates currentPage and totalPages`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.onPageChanged(5, 20)
            val state = awaitItem()
            assertThat(state.currentPage).isEqualTo(5)
            assertThat(state.totalPages).isEqualTo(20)
        }
    }

    @Test
    fun `test that onPageChanged does not touch Continue Where Left Off while reading`() =
        runTest {
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.onPageChanged(18, 20)
            advanceUntilIdle()

            verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
        }

    @Test
    fun `test that onLoadComplete sets loading to false and updates totalPages`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.onLoadComplete(25)
            val state = awaitItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.totalPages).isEqualTo(25)
            assertThat(state.error).isNull()
        }
    }

    @Test
    fun `test that initial state has nodeSourceType from args`() = runTest {
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.CLOUD_DRIVE)
        }
    }

    @Test
    fun `test that initial state has nodeSourceType FOLDER_LINK when args have FOLDER_LINK`() =
        runTest {
            val folderLinkArgs = defaultArgs.copy(nodeSourceType = NodeSourceType.FOLDER_LINK)
            underTest = initViewModel(args = folderLinkArgs)
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.FOLDER_LINK)
            }
        }

    @Test
    fun `test that submitPassword updates currentPassword clears error and sets loading`() =
        runTest {
            underTest = initViewModel()

            underTest.state.test {
                // Consume initial state
                awaitItem()

                underTest.onLoadError(PdfViewerError.InvalidPassword)
                assertThat(awaitItem().error).isEqualTo(PdfViewerError.InvalidPassword)

                underTest.submitPassword("test123")
                val state = awaitItem()
                assertThat(state.currentPassword).isEqualTo("test123")
                assertThat(state.error).isNull()
                assertThat(state.isLoading).isTrue()
            }
        }

    @Test
    fun `test that retryLoad sets loading to true and clears error`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            awaitItem() // consume initial state

            underTest.onLoadError(PdfViewerError.FileNotFound)
            val errorState = awaitItem()
            assertThat(errorState.isLoading).isFalse()
            assertThat(errorState.error).isEqualTo(PdfViewerError.FileNotFound)

            underTest.retryLoad()
            val retriedState = awaitItem()
            assertThat(retriedState.isLoading).isTrue()
            assertThat(retriedState.error).isNull()
        }
    }

    @Test
    fun `test that activateSearch sets isSearchActive to true`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.activateSearch()
            assertThat(awaitItem().searchState.isSearchActive).isTrue()
        }
    }

    @Test
    fun `test that activateSearch tracks PdfViewerSearchMenuToolbarEvent`() = runTest {
        underTest = initViewModel()

        underTest.activateSearch()

        assertThat(
            analyticsExtension.events.filterIsInstance<PdfViewerSearchMenuToolbarEvent>()
        ).isNotEmpty()
    }

    @Test
    fun `test that deactivateSearch clears all search state`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.activateSearch()
            // Consume state after activateSearch
            awaitItem()

            underTest.onSearchQueryChanged("test")
            // Consume state after query change
            awaitItem()

            underTest.deactivateSearch()
            val searchState = awaitItem().searchState
            assertThat(searchState.isSearchActive).isFalse()
            assertThat(searchState.query).isEmpty()
            assertThat(searchState.results).isEmpty()
        }
    }

    @Test
    fun `test that onSearchQueryChanged updates query in state`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            // Consume initial state
            awaitItem()

            underTest.onSearchQueryChanged("hello")
            assertThat(awaitItem().searchState.query).isEqualTo("hello")
        }
    }

    @Test
    fun `test that createSourceFromArgs returns CloudNode with RUBBISH_BIN type when nodeSourceType is RUBBISH_BIN`() =
        runTest {
            val rubbishBinArgs = defaultArgs.copy(
                nodeHandle = 98765L,
                nodeSourceType = NodeSourceType.RUBBISH_BIN,
            )
            underTest = initViewModel(args = rubbishBinArgs)
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()

                assertThat(state.source).isInstanceOf(PdfViewerSource.CloudNode::class.java)
                val source = state.source as PdfViewerSource.CloudNode
                assertThat(source.nodeHandle).isEqualTo(98765L)
                assertThat(source.nodeSourceType).isEqualTo(NodeSourceType.RUBBISH_BIN)
            }
        }

    @Test
    fun `test that createSourceFromArgs returns CloudNode with BACKUPS type when nodeSourceType is BACKUPS`() =
        runTest {
            val backupsArgs = defaultArgs.copy(
                nodeHandle = 54321L,
                nodeSourceType = NodeSourceType.BACKUPS,
            )
            underTest = initViewModel(args = backupsArgs)
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()

                assertThat(state.source).isInstanceOf(PdfViewerSource.CloudNode::class.java)
                val source = state.source as PdfViewerSource.CloudNode
                assertThat(source.nodeHandle).isEqualTo(54321L)
                assertThat(source.nodeSourceType).isEqualTo(NodeSourceType.BACKUPS)
            }
        }

    @Test
    fun `test that createSourceFromArgs returns CloudNode with VERSIONS type when nodeSourceType is VERSIONS`() =
        runTest {
            val versionsArgs = defaultArgs.copy(
                nodeHandle = 24680L,
                nodeSourceType = NodeSourceType.VERSIONS,
            )
            underTest = initViewModel(args = versionsArgs)
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()

                assertThat(state.source).isInstanceOf(PdfViewerSource.CloudNode::class.java)
                val source = state.source as PdfViewerSource.CloudNode
                assertThat(source.nodeHandle).isEqualTo(24680L)
                assertThat(source.nodeSourceType).isEqualTo(NodeSourceType.VERSIONS)
            }
        }

    @Test
    fun `test that observeConnectivity updates isOnline to true when connected`() = runTest {
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().isOnline).isTrue()
        }
    }

    @Test
    fun `test that observeConnectivity updates isOnline to false when disconnected`() = runTest {
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false))
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().isOnline).isFalse()
        }
    }

    @Test
    fun `test that onLoadError resolves PasswordProtected to InvalidPassword when password was already submitted`() =
        runTest {
            underTest = initViewModel()
            underTest.submitPassword("wrongPassword")
            advanceUntilIdle()

            underTest.state.test {
                awaitItem() // consume current state

                underTest.onLoadError(PdfViewerError.PasswordProtected)
                assertThat(awaitItem().error).isEqualTo(PdfViewerError.InvalidPassword)
            }
        }

    @Test
    fun `test that onLoadError keeps PasswordProtected when no password was submitted yet`() =
        runTest {
            underTest = initViewModel()

            underTest.state.test {
                awaitItem() // consume initial state

                underTest.onLoadError(PdfViewerError.PasswordProtected)
                assertThat(awaitItem().error).isEqualTo(PdfViewerError.PasswordProtected)
            }
        }

    @Test
    fun `test that onLoadError sets non-password errors directly`() = runTest {
        underTest = initViewModel()

        underTest.state.test {
            awaitItem() // consume initial state

            underTest.onLoadError(PdfViewerError.FileNotFound)
            assertThat(awaitItem().error).isEqualTo(PdfViewerError.FileNotFound)
        }
    }

    @Test
    fun `test that onPasswordDialogInputChanged clears InvalidPassword error to PasswordProtected`() =
        runTest {
            underTest = initViewModel()
            underTest.submitPassword("wrong")
            advanceUntilIdle()
            underTest.onLoadError(PdfViewerError.PasswordProtected) // triggers InvalidPassword resolution

            underTest.state.test {
                awaitItem() // consume current state

                underTest.onPasswordDialogInputChanged()
                assertThat(awaitItem().error).isEqualTo(PdfViewerError.PasswordProtected)
            }
        }

    @Test
    fun `test that onPasswordDialogInputChanged does not change state when error is null`() =
        runTest {
            underTest = initViewModel()

            underTest.state.test {
                awaitItem() // consume initial state (error = null)

                underTest.onPasswordDialogInputChanged()
                expectNoEvents()
            }
        }

    @Test
    fun `test that onPasswordDialogInputChanged does not change state when error is PasswordProtected`() =
        runTest {
            underTest = initViewModel()

            underTest.state.test {
                awaitItem() // consume initial state

                underTest.onLoadError(PdfViewerError.PasswordProtected)
                awaitItem() // consume PasswordProtected error state

                underTest.onPasswordDialogInputChanged()
                expectNoEvents()
            }
        }

    @Test
    fun `test that retryLoad triggers loadPdfBytes for remote https URL`() = runTest {
        whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

        underTest = initViewModel(
            args = defaultArgs.copy(
                localOrExternalUri = "https://example.com/test.pdf",
            )
        )
        advanceUntilIdle()

        underTest.onLoadComplete(1)
        advanceUntilIdle()

        underTest.retryLoad()
        advanceUntilIdle()

        // the bounded fetch should have been called at least once (initial load + retry)
        verify(getBoundedDataBytesFromUrlUseCase, atLeast(2)).invoke(any(), any())
    }

    @Test
    fun `test that init loads the bytes from the streaming uri of the node when localOrExternalUri is null`() =
        runTest {
            val node = mock<TypedFileNode>()
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)
            wheneverBlocking { getNodeContentUriUseCase(node) }
                .thenReturn(NodeContentUri.RemoteContentUri(STREAMING_URL, false))
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(args = defaultArgs.copy(localOrExternalUri = null))
            advanceUntilIdle()

            verify(getBoundedDataBytesFromUrlUseCase).invoke(eq(URL(STREAMING_URL)), any())
            underTest.state.test {
                assertThat(awaitItem().source).isEqualTo(
                    PdfViewerSource.CloudNode(
                        nodeHandle = 12345L,
                        contentUri = STREAMING_URL,
                        isLocalContent = false,
                        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    )
                )
            }
        }

    @Test
    fun `test that init uses the local file of the node when localOrExternalUri is null and the file is local`() =
        runTest {
            val node = mock<TypedFileNode>()
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)
            wheneverBlocking { getNodeContentUriUseCase(node) }
                .thenReturn(NodeContentUri.LocalContentUri(File("/cache/document.pdf")))

            Mockito.mockStatic(Uri::class.java).use {
                whenever(Uri.fromFile(any())).thenReturn(mock<Uri>())
                underTest = initViewModel(args = defaultArgs.copy(localOrExternalUri = null))
                advanceUntilIdle()
            }

            verifyNoInteractions(getBoundedDataBytesFromUrlUseCase)
            underTest.state.test {
                assertThat(awaitItem().source).isEqualTo(
                    PdfViewerSource.CloudNode(
                        nodeHandle = 12345L,
                        contentUri = "/cache/document.pdf",
                        isLocalContent = true,
                        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    )
                )
            }
        }

    @Test
    fun `test that retryLoad resolves a new streaming uri when localOrExternalUri is null`() =
        runTest {
            val node = mock<TypedFileNode>()
            val newUrl = "http://127.0.0.1:4444/new/document.pdf"
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)
            wheneverBlocking { getNodeContentUriUseCase(node) }.thenReturn(
                NodeContentUri.RemoteContentUri(STREAMING_URL, false),
                NodeContentUri.RemoteContentUri(newUrl, false),
            )
            whenever(getBoundedDataBytesFromUrlUseCase(eq(URL(STREAMING_URL)), any()))
                .thenThrow(RuntimeException("connection refused"))
            whenever(getBoundedDataBytesFromUrlUseCase(eq(URL(newUrl)), any()))
                .thenReturn(ByteArray(1))

            underTest = initViewModel(args = defaultArgs.copy(localOrExternalUri = null))
            advanceUntilIdle()
            assertThat(underTest.state.value.error).isInstanceOf(PdfViewerError.StreamingError::class.java)

            underTest.retryLoad()
            advanceUntilIdle()

            verify(getBoundedDataBytesFromUrlUseCase).invoke(eq(URL(newUrl)), any())
            underTest.state.test {
                val state = awaitItem()
                assertThat(state.error).isNull()
                assertThat(state.pdfBytes).isEqualTo(PdfBytes(ByteArray(1)))
            }
        }

    @Test
    fun `test that init shows a streaming error when the node of the content is not found`() =
        runTest {
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

            underTest = initViewModel(args = defaultArgs.copy(localOrExternalUri = null))
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.error).isInstanceOf(PdfViewerError.StreamingError::class.java)
            }
            verifyNoInteractions(getNodeContentUriUseCase, getBoundedDataBytesFromUrlUseCase)
        }

    @Test
    fun `test that init shows FolderLinkFileNotFound when the folder link file is not found`() =
        runTest {
            wheneverBlocking { getPublicNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

            underTest = initViewModel(
                args = defaultArgs.copy(
                    localOrExternalUri = null,
                    nodeSourceType = NodeSourceType.FOLDER_LINK,
                )
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.error).isEqualTo(PdfViewerError.FolderLinkFileNotFound)
            }
            verifyNoInteractions(getFolderLinkNodeContentUriUseCase, getBoundedDataBytesFromUrlUseCase)
        }

    @Test
    fun `test that init resolves the content of a chat file when the node is not in the account`() =
        runTest {
            val chatFile = mock<ChatDefaultFile>()
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
            wheneverBlocking { getChatFileUseCase(111L, 222L) }.thenReturn(chatFile)
            wheneverBlocking { getNodeContentUriUseCase(chatFile) }
                .thenReturn(NodeContentUri.RemoteContentUri(STREAMING_URL, false))
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                args = defaultArgs.copy(
                    localOrExternalUri = null,
                    nodeSourceType = NodeSourceType.CHAT,
                    chatId = 111L,
                    messageId = 222L,
                )
            )
            advanceUntilIdle()

            verify(getBoundedDataBytesFromUrlUseCase).invoke(eq(URL(STREAMING_URL)), any())
        }

    @Test
    fun `test that init resolves the content of a file link from its public link url`() = runTest {
        val publicLinkUrl = "https://mega.nz/file/abc#key"
        wheneverBlocking { getFileLinkNodeContentUriUseCase(publicLinkUrl) }
            .thenReturn(NodeContentUri.RemoteContentUri(STREAMING_URL, false))
        whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

        underTest = initViewModel(
            args = defaultArgs.copy(
                localOrExternalUri = null,
                nodeSourceType = NodeSourceType.FILE_LINK,
                publicLinkUrl = publicLinkUrl,
            )
        )
        advanceUntilIdle()

        verify(getBoundedDataBytesFromUrlUseCase).invoke(eq(URL(STREAMING_URL)), any())
        verifyNoInteractions(getNodeContentUriUseCase)
    }

    @Test
    fun `test that init resolves the content of a folder link file through the folder link`() =
        runTest {
            val node = mock<TypedFileNode>()
            wheneverBlocking { getPublicNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)
            wheneverBlocking { getFolderLinkNodeContentUriUseCase(node) }
                .thenReturn(NodeContentUri.RemoteContentUri(STREAMING_URL, false))
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                args = defaultArgs.copy(
                    localOrExternalUri = null,
                    nodeSourceType = NodeSourceType.FOLDER_LINK,
                )
            )
            advanceUntilIdle()

            verify(getBoundedDataBytesFromUrlUseCase).invoke(eq(URL(STREAMING_URL)), any())
            verifyNoInteractions(getNodeContentUriUseCase)
        }

    @Test
    fun `test that retryLoad does not trigger loadPdfBytes for local content`() = runTest {
        Mockito.mockStatic(Uri::class.java).use { _ ->
            whenever(Uri.parse(any())).thenReturn(mock<Uri>())
            underTest = initViewModel(
                args = defaultArgs.copy(
                    localOrExternalUri = "file:///sdcard/test.pdf",
                )
            )
            advanceUntilIdle()

            underTest.retryLoad()
            advanceUntilIdle()

            verifyNoInteractions(getBoundedDataBytesFromUrlUseCase)
        }
    }

    @Test
    fun `test that search pipeline updates state with results when engine returns matches`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )

            // Wait for initialization - now that ioDispatcher is the test dispatcher, advanceUntilIdle works
            advanceUntilIdle()

            // Verify search engine is ready
            assertThat(fakeEngine.isOpen).isTrue()

            underTest.activateSearch()
            underTest.onSearchQueryChanged("abc")
            // Wait for debounce (300ms) + processing
            advanceTimeBy(400)
            runCurrent()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.searchState.results).hasSize(1)
                assertThat(state.searchState.isSearching).isFalse()
            }
        }

    @Test
    fun `test that deactivateSearch tracks PdfViewerSearchPerformedEvent with the last result count`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            underTest.activateSearch()
            underTest.onSearchQueryChanged("abc")
            // Wait for debounce (300ms) + processing
            advanceTimeBy(400)
            runCurrent()
            underTest.deactivateSearch()

            val performedEvents =
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            assertThat(performedEvents).isNotEmpty()
            assertThat(performedEvents.last().info["resultCount"]).isEqualTo(1)
        }

    @Test
    fun `test that PdfViewerSearchPerformedEvent is not tracked while typing without deactivating`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            underTest.activateSearch()
            underTest.onSearchQueryChanged("abc")
            advanceTimeBy(400)
            runCurrent()

            assertThat(
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            ).isEmpty()
        }

    @Test
    fun `test that deactivateSearch does not track PdfViewerSearchPerformedEvent when no search ran`() =
        runTest {
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.activateSearch()
            underTest.deactivateSearch()

            assertThat(
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            ).isEmpty()
        }

    @Test
    fun `test that activateSearch resets the previous result count so a new session without a search does not track PdfViewerSearchPerformedEvent`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            // First session performs a real search and reports once on close.
            underTest.activateSearch()
            underTest.onSearchQueryChanged("abc")
            advanceTimeBy(400)
            runCurrent()
            underTest.deactivateSearch()

            // Second session runs no search; the previous count must not be reported again.
            underTest.activateSearch()
            underTest.deactivateSearch()

            assertThat(
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            ).hasSize(1)
        }

    @Test
    fun `test that deactivateSearch reports the last performed search result count even after the query is cleared`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            underTest.activateSearch()
            underTest.onSearchQueryChanged("abc")
            advanceTimeBy(400)
            runCurrent()
            // User clears the search field before closing; the last real search still counts.
            underTest.onSearchQueryChanged("")
            advanceTimeBy(400)
            runCurrent()
            underTest.deactivateSearch()

            val performedEvents =
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            assertThat(performedEvents).hasSize(1)
            assertThat(performedEvents.last().info["resultCount"]).isEqualTo(1)
        }

    @Test
    fun `test that deactivateSearch reports 0 when the only search returned no results`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = emptyList()

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            underTest.activateSearch()
            underTest.onSearchQueryChanged("xyz")
            advanceTimeBy(400)
            runCurrent()
            underTest.deactivateSearch()

            val performedEvents =
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            assertThat(performedEvents).hasSize(1)
            assertThat(performedEvents.last().info["resultCount"]).isEqualTo(0)
        }

    @Test
    fun `test that a trailing zero-result search does not overwrite a previous non-zero count`() =
        runTest {
            val fakeEngine = FakePdfSearchEngine()
            fakeEngine.searchResults = listOf(PdfTextMatch(0, 0, 1, emptyList()))

            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                },
            )
            advanceUntilIdle()

            underTest.activateSearch()
            // First search finds matches.
            underTest.onSearchQueryChanged("abc")
            advanceTimeBy(400)
            runCurrent()
            // User then types gibberish that matches nothing.
            fakeEngine.searchResults = emptyList()
            underTest.onSearchQueryChanged("abcxyz")
            advanceTimeBy(400)
            runCurrent()
            underTest.deactivateSearch()

            val performedEvents =
                analyticsExtension.events.filterIsInstance<PdfViewerSearchPerformedEvent>()
            assertThat(performedEvents).hasSize(1)
            assertThat(performedEvents.last().info["resultCount"]).isEqualTo(1)
        }

    @Test
    fun `test that state has StreamingError and isLoading false when the bounded fetch returns null`() =
        runTest {
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(null)
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.error).isInstanceOf(PdfViewerError.StreamingError::class.java)
            }
        }

    @Test
    fun `test that state has StreamingError and isLoading false when the bounded fetch throws`() =
        runTest {
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenThrow(RuntimeException("network failure"))
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.error).isInstanceOf(PdfViewerError.StreamingError::class.java)
            }
        }

    @Test
    fun `test that isOnline reflects last emission when connectivity changes from true to false`() =
        runTest {
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true, false))
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().isOnline).isFalse()
            }
        }

    @Test
    fun `test that onLoadComplete does not save recently used item on open`() = runTest {
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.onLoadComplete(10)
        advanceUntilIdle()

        verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
    }

    @Test
    fun `test that onCleared persists Continue Where Left Off with the read-through progress`() =
        runTest {
            underTest = initViewModel()
            advanceUntilIdle()
            underTest.onLoadComplete(20)
            underTest.onPageChanged(5, 20)
            advanceUntilIdle()

            underTest.onCleared()
            advanceUntilIdle()

            verify(saveRecentlyUsedItemIfQualifiesUseCase).invoke(
                nodeHandle = 12345L,
                type = RecentlyUsedType.PDF,
                fileName = "Test Document.pdf",
                progress = 0.25f,
            )
        }

    @Test
    fun `test that onCleared does not touch Continue Where Left Off when totalPages is zero`() =
        runTest {
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.onCleared()
            advanceUntilIdle()

            verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
        }

    @Test
    fun `test that onCleared does not touch Continue Where Left Off when isExternalFile is true`() =
        runTest {
            underTest = initViewModel(args = externalFileArgs)
            advanceUntilIdle()
            underTest.onLoadComplete(20)
            underTest.onPageChanged(5, 20)
            advanceUntilIdle()

            underTest.onCleared()
            advanceUntilIdle()

            verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
        }

    @Test
    fun `test that monitorOfflineNodeAvailability does not trigger dismissEvent when nodeSourceType is not OFFLINE`() =
        runTest {
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(flowOf(emptyList()))

            underTest = initViewModel(
                args = defaultArgs.copy(nodeSourceType = NodeSourceType.CLOUD_DRIVE)
            )
            advanceUntilIdle()

            verifyNoInteractions(monitorOfflineNodeUpdatesUseCase)
        }

    @Test
    fun `test that monitorOfflineNodeAvailability does not trigger dismissEvent when node is still in offline list`() =
        runTest {
            val offlineFlow = MutableSharedFlow<List<Offline>>()
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(offlineFlow)

            val offlineArgs = defaultArgs.copy(
                nodeHandle = 12345L,
                nodeSourceType = NodeSourceType.OFFLINE,
                localOrExternalUri = "/offline/test.pdf",
            )
            underTest = initViewModel(args = offlineArgs)
            advanceUntilIdle()

            offlineFlow.emit(
                listOf(
                    Offline(
                        id = 1,
                        handle = "12345",
                        path = "/offline",
                        name = "test.pdf",
                        parentId = 0,
                        type = "0",
                        origin = 0,
                        handleIncoming = "",
                    )
                )
            )
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.dismissEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that monitorOfflineNodeAvailability triggers dismissEvent when node is removed from offline`() =
        runTest {
            val offlineFlow = MutableSharedFlow<List<Offline>>()
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(offlineFlow)

            val offlineArgs = defaultArgs.copy(
                nodeHandle = 12345L,
                nodeSourceType = NodeSourceType.OFFLINE,
                localOrExternalUri = "/offline/test.pdf",
            )
            underTest = initViewModel(args = offlineArgs)
            advanceUntilIdle()

            offlineFlow.emit(
                listOf(
                    Offline(
                        id = 1,
                        handle = "12345",
                        path = "/offline",
                        name = "test.pdf",
                        parentId = 0,
                        type = "0",
                        origin = 0,
                        handleIncoming = "",
                    )
                )
            )
            advanceUntilIdle()

            underTest.state.test {
                awaitItem() // consume current state

                offlineFlow.emit(emptyList())
                advanceUntilIdle()

                val state = awaitItem()
                assertThat(state.dismissEvent).isNotEqualTo(consumed)
            }
        }

    @Test
    fun `test that resetDismissEvent consumes dismissEvent`() = runTest {
        val offlineFlow = MutableSharedFlow<List<Offline>>()
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(offlineFlow)

        val offlineArgs = defaultArgs.copy(
            nodeHandle = 12345L,
            nodeSourceType = NodeSourceType.OFFLINE,
            localOrExternalUri = "/offline/test.pdf",
        )
        underTest = initViewModel(args = offlineArgs)
        advanceUntilIdle()

        offlineFlow.emit(emptyList())
        advanceUntilIdle()

        underTest.state.test {
            val triggeredState = awaitItem()
            assertThat(triggeredState.dismissEvent).isNotEqualTo(consumed)

            underTest.resetDismissEvent()
            val consumedState = awaitItem()
            assertThat(consumedState.dismissEvent).isEqualTo(consumed)
        }
    }

    private fun TestScope.triggerSearch(query: String = "abc") {
        underTest.activateSearch()
        underTest.onSearchQueryChanged(query)
        advanceTimeBy(300) // passes the 300 ms debounce window
        advanceUntilIdle()
    }

    @Test
    fun `test that search pipeline populates allMatchRectsByPage when results arrive`() =
        runTest {
            val expectedRects = listOf(RectF(0f, 0f, 100f, 20f))
            val fakeEngine = FakePdfSearchEngine().apply {
                searchResults = listOf(PdfTextMatch(2, 0, 1, emptyList()))
                getPdfRectsResult = expectedRects
            }
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))
            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                }
            )
            advanceUntilIdle()

            underTest.onPageChanged(1, 10) // simulate document loaded
            triggerSearch()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.searchState.allMatchRectsByPage).containsKey(2)
                assertThat(state.searchState.allMatchRectsByPage[2]).isEqualTo(expectedRects)
            }
        }

    @Test
    fun `test that onPageChanged populates allMatchRectsByPage for visible pages`() =
        runTest {
            val expectedRects = listOf(RectF(0f, 0f, 100f, 20f))
            val fakeEngine = FakePdfSearchEngine().apply {
                searchResults = listOf(PdfTextMatch(5, 0, 1, emptyList()))
                getPdfRectsResult = expectedRects
            }
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))
            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                }
            )
            advanceUntilIdle()

            triggerSearch()
            // Navigate to page 6 (1-indexed) — triggers fetch for pages 4, 5, 6 (0-indexed)
            underTest.onPageChanged(6, 20)
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.searchState.allMatchRectsByPage).containsKey(5)
            }
        }

    @Test
    fun `test that onSearchQueryChanged clears allMatchRectsByPage`() = runTest {
        underTest = initViewModel()

        underTest.onSearchQueryChanged("xyz")

        underTest.state.test {
            assertThat(awaitItem().searchState.allMatchRectsByPage).isEmpty()
        }
    }

    @Test
    fun `test that deactivateSearch clears allMatchRectsByPage`() = runTest {
        underTest = initViewModel()

        underTest.deactivateSearch()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.searchState.allMatchRectsByPage).isEmpty()
            assertThat(state.searchState.isSearchActive).isFalse()
        }
    }

    @Test
    fun `test that allMatchRectsByPage retains all pages as user scrolls`() =
        runTest {
            val totalPages = 22
            val fakeEngine = FakePdfSearchEngine().apply {
                searchResults = (0 until totalPages).map { page -> PdfTextMatch(page, 0, 1, emptyList()) }
                getPdfRectsResult = listOf(RectF(0f, 0f, 100f, 20f))
            }
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))
            underTest = initViewModel(
                pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                    override fun create(context: Context) = fakeEngine
                }
            )
            advanceUntilIdle()

            triggerSearch()
            for (page in 1..totalPages) {
                underTest.onPageChanged(page, totalPages)
            }
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().searchState.allMatchRectsByPage.size).isEqualTo(totalPages)
            }
        }

    private val externalFileArgs = PdfViewerViewModel.Args(
        nodeHandle = -1L,
        localOrExternalUri = "content://authority/external.pdf",
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        mimeType = "application/pdf",
        title = "external.pdf",
        chatId = null,
        messageId = null,
        isExternalFile = true,
    )

    private val zipFileArgs = PdfViewerViewModel.Args(
        nodeHandle = -1L,
        localOrExternalUri = "content://authority/inside_zip.pdf",
        nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        mimeType = "application/pdf",
        title = "inside_zip.pdf",
        chatId = null,
        messageId = null,
        isFromZip = true,
    )

    @Test
    fun `test that source is ZipFile when isFromZip is true`() = runTest {
        underTest = initViewModel(args = zipFileArgs)
        advanceUntilIdle()

        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isFromZip).isTrue()
            assertThat(state.source)
                .isEqualTo(PdfViewerSource.ZipFile(contentUri = "content://authority/inside_zip.pdf"))
        }
    }

    @Test
    fun `test that init does not load last viewed page when isFromZip is true`() = runTest {
        underTest = initViewModel(args = zipFileArgs)
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentPage).isEqualTo(1)
        }
        verify(getLastPageViewedInPdfUseCase, never()).invoke(any())
    }

    @Test
    fun `test that onPageChanged does not persist last page when isFromZip is true`() = runTest {
        underTest = initViewModel(args = zipFileArgs)
        advanceUntilIdle()

        underTest.onPageChanged(2, 10)
        advanceUntilIdle()

        verify(setOrUpdateLastPageViewedInPdfUseCase, never()).invoke(any())
    }

    @Test
    fun `test that onCleared does not touch Continue Where Left Off when isFromZip is true`() =
        runTest {
            underTest = initViewModel(args = zipFileArgs)
            advanceUntilIdle()
            underTest.onLoadComplete(20)
            underTest.onPageChanged(5, 20)
            advanceUntilIdle()

            underTest.onCleared()
            advanceUntilIdle()

            verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
        }

    @Test
    fun `test that currentNode stays null and node lookup is skipped when isFromZip is true`() =
        runTest {
            underTest = initViewModel(args = zipFileArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isNull()
            }
            verifyNoInteractions(getNodeByIdUseCase)
        }

    @Test
    fun `test that init does not load last viewed page when isExternalFile is true`() = runTest {
        underTest = initViewModel(args = externalFileArgs)
        advanceUntilIdle()

        verify(getLastPageViewedInPdfUseCase, never()).invoke(any())
    }

    @Test
    fun `test that currentPage is null before init coroutines run and becomes 1 after`() =
        runTest {
            underTest = initViewModel()

            underTest.state.test {
                // Before advancing the dispatcher: the launched coroutine in loadLastViewedPage()
                // hasn't run yet, so currentPage is still null and the screen shows loading.
                assertThat(awaitItem().currentPage).isNull()

                advanceUntilIdle()

                // After the coroutine runs, currentPage is resolved to the mocked value (1).
                assertThat(expectMostRecentItem().currentPage).isEqualTo(1)
            }
        }

    @Test
    fun `test that currentPage is set to 1 immediately when isExternalFile is true`() = runTest {
        underTest = initViewModel(args = externalFileArgs)

        underTest.state.test {
            // External files skip the DB lookup and resolve currentPage synchronously to 1.
            assertThat(awaitItem().currentPage).isEqualTo(1)
        }
    }

    @Test
    fun `test that currentPage defaults to 1 when getLastPageViewedInPdfUseCase fails`() = runTest {
        whenever(getLastPageViewedInPdfUseCase(12345L)).thenThrow(RuntimeException("db error"))
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentPage).isEqualTo(1)
        }
    }

    @Test
    fun `test that currentPage is set to last viewed page when getLastPageViewedInPdfUseCase returns saved page`() =
        runTest {
            whenever(getLastPageViewedInPdfUseCase(12345L)).thenReturn(7)
            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.source).isNotNull()
                assertThat(state.currentPage).isEqualTo(7)
            }
        }

    @Test
    fun `test that onPageChanged does not persist last page when isExternalFile is true`() =
        runTest {
            underTest = initViewModel(args = externalFileArgs)
            advanceUntilIdle()

            underTest.onPageChanged(2, 10)
            advanceUntilIdle()

            verify(setOrUpdateLastPageViewedInPdfUseCase, never()).invoke(any())
        }

    @Test
    fun `test that currentNode stays null and node lookup is skipped when isExternalFile is true`() =
        runTest {
            underTest = initViewModel(args = externalFileArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isNull()
            }
            verifyNoInteractions(getNodeByIdUseCase)
        }

    @Test
    fun `test that currentNode stays null when node cannot be resolved`() = runTest {
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
    }

    @Test
    fun `test that currentNode is populated when GetNodeByIdUseCase returns a node`() = runTest {
        val node = mock<TypedFileNode>()
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)

        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isEqualTo(node)
        }
    }

    @Test
    fun `test that currentNode falls back to offline information for OFFLINE source when cloud node is gone`() =
        runTest {
            val offlineArgs = defaultArgs.copy(nodeSourceType = NodeSourceType.OFFLINE)
            val offlineInfo = mock<OfflineFileInformation>()
            val offlineNode = mock<OfflineTypedFileNode>()
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
            wheneverBlocking { getOfflineFileInformationByIdUseCase(NodeId(12345L)) }
                .thenReturn(offlineInfo)
            whenever(offlineTypedNodeMapper(offlineInfo)).thenReturn(offlineNode)

            underTest = initViewModel(args = offlineArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isEqualTo(offlineNode)
            }
        }

    @Test
    fun `test that offline fallback is not used for non-OFFLINE source types`() = runTest {
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
        verifyNoInteractions(getOfflineFileInformationByIdUseCase, offlineTypedNodeMapper)
    }

    @Test
    fun `test that currentNode stays null when offline fallback also returns null`() = runTest {
        val offlineArgs = defaultArgs.copy(nodeSourceType = NodeSourceType.OFFLINE)
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
        wheneverBlocking { getOfflineFileInformationByIdUseCase(NodeId(12345L)) }
            .thenReturn(null)

        underTest = initViewModel(args = offlineArgs)
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
        verifyNoInteractions(offlineTypedNodeMapper)
    }

    @Test
    fun `test that currentNode falls back to chat file when node is not in the account`() =
        runTest {
            val chatArgs = defaultArgs.copy(
                nodeSourceType = NodeSourceType.CHAT,
                chatId = 111L,
                messageId = 222L,
            )
            val chatFile = mock<ChatDefaultFile>()
            wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
            wheneverBlocking { getChatFileUseCase(111L, 222L) }.thenReturn(chatFile)

            underTest = initViewModel(args = chatArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isEqualTo(chatFile)
            }
        }

    @Test
    fun `test that chat fallback is not used when node resolves by handle`() = runTest {
        val chatArgs = defaultArgs.copy(
            nodeSourceType = NodeSourceType.CHAT,
            chatId = 111L,
            messageId = 222L,
        )
        val node = mock<TypedFileNode>()
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)

        underTest = initViewModel(args = chatArgs)
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isEqualTo(node)
        }
        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that chat fallback is not used when chat ids are missing`() = runTest {
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that chat fallback is not used when the source type is not chat`() = runTest {
        val args = defaultArgs.copy(chatId = 111L, messageId = 222L)
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

        underTest = initViewModel(args = args)
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
        verifyNoInteractions(getChatFileUseCase)
    }

    @Test
    fun `test that currentNode stays null when chat fallback also returns null`() = runTest {
        val chatArgs = defaultArgs.copy(
            nodeSourceType = NodeSourceType.CHAT,
            chatId = 111L,
            messageId = 222L,
        )
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)
        wheneverBlocking { getChatFileUseCase(111L, 222L) }.thenReturn(null)

        underTest = initViewModel(args = chatArgs)
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().currentNode).isNull()
        }
    }

    @Test
    fun `test that currentNode is wrapped in PublicLinkFile for FILE_LINK source`() = runTest {
        val publicUrl = "https://mega.nz/file/abc"
        val fileLinkArgs = defaultArgs.copy(
            nodeSourceType = NodeSourceType.FILE_LINK,
            publicLinkUrl = publicUrl,
        )
        val node = mock<TypedFileNode>()
        wheneverBlocking { getPublicNodeUseCase(publicUrl) }.thenReturn(node)

        underTest = initViewModel(args = fileLinkArgs)
        advanceUntilIdle()

        underTest.state.test {
            val currentNode = awaitItem().currentNode
            assertThat(currentNode).isInstanceOf(PublicLinkFile::class.java)
            assertThat((currentNode as PublicLinkFile).node).isEqualTo(node)
        }
        verifyNoInteractions(getNodeByIdUseCase)
    }

    @Test
    fun `test that currentNode stays null for FILE_LINK source when public link url is missing`() =
        runTest {
            val fileLinkArgs = defaultArgs.copy(
                nodeSourceType = NodeSourceType.FILE_LINK,
                publicLinkUrl = null,
            )

            underTest = initViewModel(args = fileLinkArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isNull()
            }
            verifyNoInteractions(getPublicNodeUseCase, getNodeByIdUseCase)
        }

    @Test
    fun `test that currentNode is resolved via GetPublicNodeByIdUseCase for FOLDER_LINK source`() =
        runTest {
            val folderLinkArgs = defaultArgs.copy(nodeSourceType = NodeSourceType.FOLDER_LINK)
            val node = mock<TypedFileNode>()
            wheneverBlocking { getPublicNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)

            underTest = initViewModel(args = folderLinkArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isEqualTo(node)
            }
            verifyNoInteractions(getNodeByIdUseCase)
        }

    @Test
    fun `test that currentNode stays null for FOLDER_LINK source when node cannot be resolved`() =
        runTest {
            val folderLinkArgs = defaultArgs.copy(nodeSourceType = NodeSourceType.FOLDER_LINK)
            wheneverBlocking { getPublicNodeByIdUseCase(NodeId(12345L)) }.thenReturn(null)

            underTest = initViewModel(args = folderLinkArgs)
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().currentNode).isNull()
            }
            verifyNoInteractions(getNodeByIdUseCase)
        }

    @Test
    fun `test that init refreshes title and currentNode when the open node is renamed`() = runTest {
        val renamedNode = mock<TypedFileNode> {
            on { name }.thenReturn("Renamed Document.pdf")
        }
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(renamedNode)
        val updatedNode = mock<Node> {
            on { id }.thenReturn(NodeId(12345L))
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(updatedNode to listOf(NodeChanges.Name))))
        )

        underTest = initViewModel()
        advanceUntilIdle()

        verifyNoInteractions(isNodeInRubbishOrDeletedUseCase)
        underTest.state.test {
            val state = awaitItem()
            assertThat(state.title).isEqualTo("Renamed Document.pdf")
            assertThat(state.currentNode).isEqualTo(renamedNode)
        }
    }

    @Test
    fun `test that init does not refresh current node when update is for a different node`() = runTest {
        val node = mock<TypedFileNode> {
            on { name }.thenReturn("Test Document.pdf")
        }
        wheneverBlocking { getNodeByIdUseCase(NodeId(12345L)) }.thenReturn(node)
        val otherNode = mock<Node> {
            on { id }.thenReturn(NodeId(99999L))
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(otherNode to listOf(NodeChanges.Name))))
        )

        underTest = initViewModel()
        advanceUntilIdle()

        underTest.state.test {
            assertThat(awaitItem().title).isEqualTo("Test Document.pdf")
        }
        // loadCurrentNode runs once at init only; the unrelated update is filtered out.
        verifyBlocking(getNodeByIdUseCase) { invoke(NodeId(12345L)) }
    }

    @Test
    fun `test that init does not monitor node updates for external files`() = runTest {
        underTest = initViewModel(args = externalFileArgs)
        advanceUntilIdle()

        verifyNoInteractions(monitorNodeUpdatesUseCase)
    }

    @Test
    fun `test that init triggers dismissEvent when the open node is moved to the Rubbish Bin`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)
            wheneverBlocking { isNodeInRubbishOrDeletedUseCase(12345L) }.thenReturn(true)

            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isNotEqualTo(consumed)
            }
        }

    @Test
    fun `test that init does not trigger dismissEvent when the open node is moved to another folder`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)

            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that init does not trigger dismissEvent when the Rubbish Bin check fails`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)
            wheneverBlocking { isNodeInRubbishOrDeletedUseCase(12345L) }
                .thenThrow(RuntimeException("Check failed"))

            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that init triggers dismissEvent when the open node is deleted from the Rubbish Bin`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Remove)

            underTest = initViewModel(
                args = defaultArgs.copy(nodeSourceType = NodeSourceType.RUBBISH_BIN)
            )
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isNotEqualTo(consumed)
            }
        }

    @Test
    fun `test that init does not trigger dismissEvent when a Rubbish Bin node changes parent`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)

            underTest = initViewModel(
                args = defaultArgs.copy(nodeSourceType = NodeSourceType.RUBBISH_BIN)
            )
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
            verifyNoInteractions(isNodeInRubbishOrDeletedUseCase)
        }

    @Test
    fun `test that init does not trigger dismissEvent when the cloud node of an offline file is moved to the Rubbish Bin`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)
            wheneverBlocking { isNodeInRubbishOrDeletedUseCase(12345L) }.thenReturn(true)
            whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(emptyFlow())

            underTest = initViewModel(
                args = defaultArgs.copy(nodeSourceType = NodeSourceType.OFFLINE)
            )
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that init does not trigger dismissEvent when the cloud node of a chat file is moved to the Rubbish Bin`() =
        runTest {
            stubOpenNodeUpdate(NodeChanges.Parent)
            wheneverBlocking { isNodeInRubbishOrDeletedUseCase(12345L) }.thenReturn(true)

            underTest = initViewModel(args = defaultArgs.copy(nodeSourceType = NodeSourceType.CHAT))
            advanceUntilIdle()

            underTest.state.test {
                assertThat(awaitItem().dismissEvent).isEqualTo(consumed)
            }
        }

    private fun stubOpenNodeUpdate(change: NodeChanges) {
        val openNode = mock<Node> {
            on { id }.thenReturn(NodeId(12345L))
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(openNode to listOf(change))))
        )
    }

    @Test
    fun `test that init fetches a remote PDF with a positive in-memory size limit`() = runTest {
        whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))

        underTest = initViewModel()
        advanceUntilIdle()

        verify(getBoundedDataBytesFromUrlUseCase).invoke(
            eq(URL("https://example.com/test/document.pdf")),
            argThat { this > 0 },
        )
    }

    @Test
    fun `test that state has StreamingError when the remote PDF exceeds the size limit`() =
        runTest {
            whenever(getBoundedDataBytesFromUrlUseCase(any(), any()))
                .thenThrow(DataTooLargeException(1))

            underTest = initViewModel()
            advanceUntilIdle()

            underTest.state.test {
                val state = awaitItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.error).isInstanceOf(PdfViewerError.StreamingError::class.java)
                assertThat(state.pdfBytes).isNull()
            }
        }

    private suspend fun TestScope.initViewModelWithEngine(engine: FakePdfSearchEngine) {
        whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))
        underTest = initViewModel(
            pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                override fun create(context: Context) = engine
            },
        )
        advanceUntilIdle()
    }

    /** Engine whose pages 0 until [pageCount] each hold [charsPerPage] characters. */
    private fun multiPageEngine(pageCount: Int = 3, charsPerPage: Int = 10) =
        FakePdfSearchEngine().apply {
            pageRangeForPage = { page ->
                if (page in 0 until pageCount) PdfTextRange(page, 0, charsPerPage) else null
            }
            rectsForRange = { listOf(RectF()) }
        }

    private fun TestScope.selectWord(engine: FakePdfSearchEngine, word: PdfTextRange) {
        engine.charIndexAtForPage = { word.start }
        engine.wordRangeAtResult = word
        underTest.onTextLongPress(word.pageIndex, 1f, 1f)
        advanceUntilIdle()
    }

    private fun TestScope.moveHandle(
        engine: FakePdfSearchEngine,
        handle: SelectionHandle,
        position: PdfTextPosition,
    ) {
        engine.charIndexAtForPage = { page ->
            position.charIndex.takeIf { page == position.pageIndex }
        }
        underTest.onSelectionHandleMoved(handle, null, position.pageIndex, 1f, 1f)
        advanceUntilIdle()
    }

    @Test
    fun `test that onTextLongPress selects the word under the point`() = runTest {
        val rects = listOf(RectF())
        val engine = FakePdfSearchEngine().apply { rectsResult = rects }
        initViewModelWithEngine(engine)

        selectWord(engine, PdfTextRange(pageIndex = 2, start = 4, endExclusive = 9))

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(2, 4))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(2, 8))
        assertThat(selection?.pageRects?.keys).containsExactly(2)
        assertThat(selection?.pageRects?.get(2)).isSameInstanceAs(rects)
        assertThat(engine.rectsCalls).containsExactly(PdfTextRange(2, 4, 9))
    }

    @Test
    fun `test that onTextLongPress does nothing when no character is under the point`() =
        runTest {
            val engine = FakePdfSearchEngine().apply {
                charIndexAtResult = null
                wordRangeAtResult = PdfTextRange(0, 0, 3)
                rectsResult = listOf(RectF())
            }
            initViewModelWithEngine(engine)

            underTest.onTextLongPress(0, 1f, 1f)
            advanceUntilIdle()

            assertThat(underTest.state.value.textSelection).isNull()
        }

    @Test
    fun `test that onTextLongPress does nothing when the document forbids copying`() = runTest {
        val engine = FakePdfSearchEngine().apply {
            canCopyTextResult = false
            rectsResult = listOf(RectF())
        }
        initViewModelWithEngine(engine)

        selectWord(engine, PdfTextRange(0, 0, 3))

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that onTextLongPress does nothing before the engine is ready`() = runTest {
        val openEngine = FakePdfSearchEngine().apply {
            charIndexAtResult = 0
            wordRangeAtResult = PdfTextRange(0, 0, 3)
            rectsResult = listOf(RectF())
        }
        val reopeningEngine = FakePdfSearchEngine().apply { openResult = false }
        val engines = ArrayDeque(listOf(openEngine, reopeningEngine))
        whenever(getBoundedDataBytesFromUrlUseCase(any(), any())).thenReturn(ByteArray(1))
        underTest = initViewModel(
            pdfSearchEngineFactory = object : PdfSearchEngineFactory {
                override fun create(context: Context) = engines.removeFirst()
            },
        )
        advanceUntilIdle()
        underTest.submitPassword("wrong")
        advanceUntilIdle()

        underTest.onTextLongPress(0, 1f, 1f)
        advanceUntilIdle()

        assertThat(underTest.state.value.textSelection).isNull()
        assertThat(openEngine.rectsCalls).isEmpty()
    }

    @Test
    fun `test that onSelectionHandleMoved extends the end of the selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 8))

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 2))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 8))
        assertThat(engine.rectsCalls.last()).isEqualTo(PdfTextRange(0, 2, 9))
    }

    @Test
    fun `test that onSelectionHandleMoved marks the move pending when it is sent`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        engine.charIndexAtForPage = { 8 }
        engine.charIndexAtDelayMillis = 100

        underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 1f, 1f)

        assertThat(underTest.state.value.isTextSelectionMovePending).isTrue()
    }

    @Test
    fun `test that onSelectionHandleMoved clears the pending move when the last move is applied`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.charIndexAtForPage = { 8 }
            engine.charIndexAtDelayMillis = 100

            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 1f, 1f)
            advanceTimeBy(50)
            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 2f, 1f)
            advanceTimeBy(80)
            val afterFirstMove = underTest.state.value.isTextSelectionMovePending
            advanceUntilIdle()

            assertThat(afterFirstMove).isTrue()
            val state = underTest.state.value
            assertThat(state.isTextSelectionMovePending).isFalse()
            assertThat(state.textSelection?.end).isEqualTo(PdfTextPosition(0, 8))
        }

    @Test
    fun `test that onSelectionHandleMoved clears the pending move when the move changes nothing`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 4))

            assertThat(underTest.state.value.isTextSelectionMovePending).isFalse()
        }

    @Test
    fun `test that onSelectionHandleMoved moves the start of the selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        moveHandle(engine, SelectionHandle.Start, PdfTextPosition(0, 0))

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 0))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 4))
    }

    @Test
    fun `test that onSelectionHandleMoved swaps the handles when the end passes the start on its line`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 0))

            // The old start was after the caret that the drag keeps still, so it is not selected.
            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 1))
        }

    @Test
    fun `test that onSelectionHandleMoved swaps the handles when the start passes the end`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            moveHandle(engine, SelectionHandle.Start, PdfTextPosition(0, 8))

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 5))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 8))
        }

    @Test
    fun `test that onSelectionHandleMoved swaps the handles across pages and back`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(1, 2, 5))

        moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 7))
        val afterEndPassesStart = underTest.state.value.textSelection
        // The finger now holds the start, and passes the other end again on the next page.
        moveHandle(engine, SelectionHandle.Start, PdfTextPosition(2, 1))
        val afterStartPassesEnd = underTest.state.value.textSelection

        assertThat(afterEndPassesStart?.start).isEqualTo(PdfTextPosition(0, 7))
        assertThat(afterEndPassesStart?.end).isEqualTo(PdfTextPosition(1, 1))
        assertThat(afterStartPassesEnd?.start).isEqualTo(PdfTextPosition(1, 2))
        assertThat(afterStartPassesEnd?.end).isEqualTo(PdfTextPosition(2, 1))
    }

    @Test
    fun `test that onSelectionHandleMoved keeps the drag anchor when a move after a swap still names the old handle`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            val anchor = SelectionDragAnchor(PdfTextPosition(0, 2), isStart = true)

            engine.charIndexAtForPage = { 0 }
            underTest.onSelectionHandleMoved(SelectionHandle.End, anchor, 0, 1f, 1f)
            advanceUntilIdle()
            engine.charIndexAtForPage = { 0 }
            underTest.onSelectionHandleMoved(SelectionHandle.End, anchor, 0, 1f, 1f)
            advanceUntilIdle()
            val afterSwap = underTest.state.value.textSelection
            engine.charIndexAtForPage = { 3 }
            underTest.onSelectionHandleMoved(SelectionHandle.End, anchor, 0, 1f, 1f)
            advanceUntilIdle()

            val afterSwapBack = underTest.state.value.textSelection
            assertThat(afterSwap?.start).isEqualTo(PdfTextPosition(0, 0))
            assertThat(afterSwap?.end).isEqualTo(PdfTextPosition(0, 1))
            assertThat(afterSwapBack?.start).isEqualTo(PdfTextPosition(0, 2))
            assertThat(afterSwapBack?.end).isEqualTo(PdfTextPosition(0, 3))
        }

    @Test
    fun `test that onSelectionHandleMoved follows the finger when the end goes above a first line that holds the start`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(1, 1, 3))
            engine.layOutPageOne(rotation = 0)

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 35f, textY = 40f)

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(1, 1))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 3))
        }

    /** Engine whose page 1 has no text, between pages 0 and 2 of ten characters each. */
    private fun engineWithTextlessMiddlePage() = multiPageEngine().apply {
        pageRangeForPage = { page -> PdfTextRange(page, 0, 10).takeIf { page == 0 || page == 2 } }
    }

    @Test
    fun `test that onSelectionHandleMoved ends a swapped selection on the page before a page without text`() =
        runTest {
            val engine = engineWithTextlessMiddlePage()
            initViewModelWithEngine(engine)
            underTest.onPageChanged(3, 3)
            selectWord(engine, PdfTextRange(2, 0, 3))
            val anchor = SelectionDragAnchor(PdfTextPosition(2, 0), isStart = true)

            engine.charIndexAtForPage = { 7 }
            underTest.onSelectionHandleMoved(SelectionHandle.End, anchor, 0, 1f, 1f)
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 7))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 9))
        }

    @Test
    fun `test that onSelectionHandleMoved starts a swapped selection on the page after a page without text`() =
        runTest {
            val engine = engineWithTextlessMiddlePage()
            initViewModelWithEngine(engine)
            underTest.onPageChanged(1, 3)
            selectWord(engine, PdfTextRange(0, 7, 10))
            val anchor = SelectionDragAnchor(PdfTextPosition(0, 9), isStart = false)

            engine.charIndexAtForPage = { 3 }
            underTest.onSelectionHandleMoved(SelectionHandle.Start, anchor, 2, 1f, 1f)
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(2, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(2, 3))
        }

    /**
     * Moves [handle] into a margin of page 1, beside the line at [textY] in the text of
     * [layOutPageOne] and a little outside it across, with a selection that lies on [selectedPage].
     */
    private fun assertMarginMoveOnAnotherPage(
        handle: SelectionHandle,
        selectedPage: Int,
        textX: Float,
        textY: Float,
        expectedStart: PdfTextPosition,
        expectedEnd: PdfTextPosition,
    ) = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(selectedPage, 2, 5))
        engine.layOutPageOne(rotation = 0)

        moveHandleInText(handle, rotation = 0, textX = textX, textY = textY)

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(expectedStart)
        assertThat(selection?.end).isEqualTo(expectedEnd)
    }

    @Test
    fun `test that onSelectionHandleMoved starts the selection at the line start from the left margin just below the last line of the previous page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.Start,
            selectedPage = 2,
            textX = -30f,
            textY = -43f,
            expectedStart = PdfTextPosition(1, 8),
            expectedEnd = PdfTextPosition(2, 4),
        )

    @Test
    fun `test that onSelectionHandleMoved swaps the end to the line start from the left margin just below the last line of the previous page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.End,
            selectedPage = 2,
            textX = -30f,
            textY = -43f,
            expectedStart = PdfTextPosition(1, 8),
            expectedEnd = PdfTextPosition(2, 1),
        )

    @Test
    fun `test that onSelectionHandleMoved starts the selection after the line end from the right margin just above the first line of the previous page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.Start,
            selectedPage = 2,
            textX = 60f,
            textY = 13f,
            expectedStart = PdfTextPosition(1, 4),
            expectedEnd = PdfTextPosition(2, 4),
        )

    @Test
    fun `test that onSelectionHandleMoved ends the selection before the line start from the left margin just below the last line of the next page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.End,
            selectedPage = 0,
            textX = -30f,
            textY = -43f,
            expectedStart = PdfTextPosition(0, 2),
            expectedEnd = PdfTextPosition(1, 7),
        )

    @Test
    fun `test that onSelectionHandleMoved ends the selection at the line end from the right margin just above the first line of the next page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.End,
            selectedPage = 0,
            textX = 60f,
            textY = 13f,
            expectedStart = PdfTextPosition(0, 2),
            expectedEnd = PdfTextPosition(1, 3),
        )

    @Test
    fun `test that onSelectionHandleMoved swaps the start to the line end from the right margin just above the first line of the next page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.Start,
            selectedPage = 0,
            textX = 60f,
            textY = 13f,
            expectedStart = PdfTextPosition(0, 5),
            expectedEnd = PdfTextPosition(1, 3),
        )

    @Test
    fun `test that onSelectionHandleMoved swaps the end to after the line end from the right margin just above the first line of the previous page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.End,
            selectedPage = 2,
            textX = 60f,
            textY = 13f,
            expectedStart = PdfTextPosition(1, 4),
            expectedEnd = PdfTextPosition(2, 1),
        )

    @Test
    fun `test that onSelectionHandleMoved swaps the start to before the line start from the left margin just below the last line of the next page`() =
        assertMarginMoveOnAnotherPage(
            handle = SelectionHandle.Start,
            selectedPage = 0,
            textX = -30f,
            textY = -43f,
            expectedStart = PdfTextPosition(0, 5),
            expectedEnd = PdfTextPosition(1, 7),
        )

    @Test
    fun `test that onSelectionHandleMoved gives a swapped end the start rule below the last line of the previous page`() =
        runTest {
            // The handles hang on opposite sides of their characters, so the same finger reaches
            // the view at different points of the margin for the two handles.
            val fromStart = marginMoveResult(SelectionHandle.Start, textX = -5f, textY = -70f)
            val fromSwappedEnd = marginMoveResult(SelectionHandle.End, textX = -200f, textY = -70f)

            assertThat(fromStart.first).isEqualTo(PdfTextPosition(2, 0))
            assertThat(fromSwappedEnd.first).isEqualTo(PdfTextPosition(2, 0))
        }

    @Test
    fun `test that onSelectionHandleMoved gives a swapped start the end rule below the last line of the next page`() =
        runTest {
            val fromEnd = marginMoveResult(
                SelectionHandle.End,
                textX = -5f,
                textY = -70f,
                selectedPage = 0,
            )
            val fromSwappedStart = marginMoveResult(
                SelectionHandle.Start,
                textX = -200f,
                textY = -70f,
                selectedPage = 0,
            )

            assertThat(fromEnd.second).isEqualTo(PdfTextPosition(1, 8))
            assertThat(fromSwappedStart.second).isEqualTo(PdfTextPosition(1, 8))
        }

    @Test
    fun `test that onSelectionHandleMoved gives the start and the swapped end the same caret for the same point`() =
        runTest {
            val fromStart = marginMoveResult(SelectionHandle.Start, textX = -30f, textY = -70f)
            val fromSwappedEnd = marginMoveResult(SelectionHandle.End, textX = -30f, textY = -70f)

            assertThat(fromSwappedEnd.first).isEqualTo(fromStart.first)
        }

    /**
     * Selects a word on [selectedPage], moves [handle] to a point of page 1 laid out by
     * [layOutPageOne], and returns the selection start and end.
     */
    private suspend fun TestScope.marginMoveResult(
        handle: SelectionHandle,
        textX: Float,
        textY: Float,
        selectedPage: Int = 2,
    ): Pair<PdfTextPosition?, PdfTextPosition?> {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(selectedPage, 2, 5))
        engine.layOutPageOne(rotation = 0)
        moveHandleInText(handle, rotation = 0, textX = textX, textY = textY)
        val selection = underTest.state.value.textSelection
        return selection?.start to selection?.end
    }

    @Test
    fun `test that onSelectionHandleMoved keeps one character when the point is at the other end`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 2))

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 2))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 2))
        }

    @Test
    fun `test that onSelectionHandleMoved extends the selection onto the next page`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        moveHandle(engine, SelectionHandle.End, PdfTextPosition(1, 4))

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 2))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 4))
        assertThat(selection?.pageRects?.keys).containsExactly(0, 1).inOrder()
        assertThat(engine.rectsCalls)
            .containsAtLeast(PdfTextRange(0, 2, 10), PdfTextRange(1, 0, 5))
        assertThat(engine.charBoxCalls.takeLast(2)).containsExactly(0 to 2, 1 to 4).inOrder()
    }

    @Test
    fun `test that onSelectionHandleMoved moves the start onto the previous page`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(1, 3, 6))

        moveHandle(engine, SelectionHandle.Start, PdfTextPosition(0, 7))

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 7))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 5))
        assertThat(selection?.pageRects?.keys).containsExactly(0, 1).inOrder()
        assertThat(engine.rectsCalls)
            .containsAtLeast(PdfTextRange(0, 7, 10), PdfTextRange(1, 0, 6))
    }

    @Test
    fun `test that onSelectionHandleMoved keeps the selection when the page has no text`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            val before = underTest.state.value.textSelection

            engine.charIndexAtForPage = { null }
            engine.nearestCharIndexForPage = { null }
            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 5, 1f, 1f)
            advanceUntilIdle()

            assertThat(underTest.state.value.textSelection).isNotNull()
            assertThat(underTest.state.value.textSelection).isSameInstanceAs(before)
        }

    /**
     * Lays out page 1 as three lines of four characters, with the text turned by [rotation]
     * degrees counter-clockwise in PDF points. [lineOrder] lists the lines in content order,
     * top line first in the text.
     */
    private fun FakePdfSearchEngine.layOutPageOne(
        rotation: Int,
        lineOrder: List<Int> = listOf(0, 1, 2),
        isRightToLeft: Boolean = false,
    ) {
        val boxes = (0 until 3).flatMap { line -> (0 until 4).map { column -> line to column } }
            .associate { (line, column) ->
                val index = lineOrder.indexOf(line) * 4 + column
                val x = if (isRightToLeft) (3 - column) * 10f else column * 10f
                val (x1, y1) = turn(rotation, x, -line * 20f)
                val (x2, y2) = turn(rotation, x + 8f, -line * 20f + 10f)
                index to pdfBox(
                    left = minOf(x1, x2),
                    top = maxOf(y1, y2),
                    right = maxOf(x1, x2),
                    bottom = minOf(y1, y2),
                )
            }
        layOutPage(boxes, lineOf = { it / 4 })
    }

    /**
     * Lays out page 1 with the character boxes [boxes], in PDF points, keyed by index, and one
     * text rect per line of [lineOf]. The nearest character is PDFium's: the smallest sum of the
     * distances to the nearest box edges, which can prefer a long line above to the line beside.
     */
    private fun FakePdfSearchEngine.layOutPage(boxes: Map<Int, RectF>, lineOf: (Int) -> Int) {
        pageRangeForPage = { page ->
            when (page) {
                1 -> PdfTextRange(1, 0, boxes.size)
                0, 2 -> PdfTextRange(page, 0, 10)
                else -> null
            }
        }
        charIndexAtForPage = { null }
        charBoxFor = { page, char -> boxes[char].takeIf { page == 1 } }
        charIndexAtPoint = { page, x, y ->
            boxes.entries.firstOrNull { (_, box) ->
                x in box.left - 1f..box.right + 1f && y in box.bottom - 1f..box.top + 1f
            }?.key?.takeIf { page == 1 }
        }
        nearestCharIndexAt = { page, x, y ->
            boxes.minByOrNull { (_, box) ->
                val isInside = x in box.left..box.right && y in box.bottom..box.top
                if (isInside) {
                    0f
                } else {
                    minOf(abs(x - box.left), abs(x - box.right)) +
                        minOf(abs(y - box.bottom), abs(y - box.top))
                }
            }?.key?.takeIf { page == 1 }
        }
        rectsForRange = { range ->
            if (range.pageIndex == 1) {
                boxes.keys.sorted().groupBy(lineOf).values.map { line ->
                    val lineBoxes = line.mapNotNull { boxes[it] }
                    pdfBox(
                        left = lineBoxes.minOf { it.left },
                        top = lineBoxes.maxOf { it.top },
                        right = lineBoxes.maxOf { it.right },
                        bottom = lineBoxes.minOf { it.bottom },
                    )
                }
            } else {
                listOf(RectF())
            }
        }
    }

    private fun turn(rotation: Int, x: Float, y: Float): Pair<Float, Float> = when (rotation) {
        90 -> -y to x
        180 -> -x to -y
        270 -> y to -x
        else -> x to y
    }

    private fun pdfBox(left: Float, top: Float, right: Float, bottom: Float) = RectF().apply {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    /** Moves [handle] to a point in the coordinates of the text laid out by [layOutPageOne]. */
    private fun TestScope.moveHandleInText(
        handle: SelectionHandle,
        rotation: Int,
        textX: Float,
        textY: Float,
    ) {
        val (x, y) = turn(rotation, textX, textY)
        underTest.onSelectionHandleMoved(handle, null, 1, x, y)
        advanceUntilIdle()
    }

    private fun assertMarginSnapsAt(rotation: Int) = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        engine.layOutPageOne(rotation)

        moveHandleInText(SelectionHandle.End, rotation, textX = 15f, textY = -70f)
        val belowLastLine = underTest.state.value.textSelection?.end
        moveHandleInText(SelectionHandle.End, rotation, textX = -30f, textY = -15f)
        val beforeMiddleLine = underTest.state.value.textSelection?.end
        moveHandleInText(SelectionHandle.Start, rotation, textX = 15f, textY = 40f)
        val aboveFirstLine = underTest.state.value.textSelection?.start

        assertThat(belowLastLine).isEqualTo(PdfTextPosition(1, 9))
        assertThat(beforeMiddleLine).isEqualTo(PdfTextPosition(1, 3))
        assertThat(aboveFirstLine).isEqualTo(PdfTextPosition(1, 1))
    }

    @Test
    fun `test that onSelectionHandleMoved snaps a margin point onto the line text when the text is upright`() =
        assertMarginSnapsAt(rotation = 0)

    @Test
    fun `test that onSelectionHandleMoved snaps a margin point onto the line text when the text is turned by 90 degrees`() =
        assertMarginSnapsAt(rotation = 90)

    @Test
    fun `test that onSelectionHandleMoved snaps a margin point onto the line text when the text is turned by 180 degrees`() =
        assertMarginSnapsAt(rotation = 180)

    @Test
    fun `test that onSelectionHandleMoved snaps a margin point onto the line text when the text is turned by 270 degrees`() =
        assertMarginSnapsAt(rotation = 270)

    @Test
    fun `test that onSelectionHandleMoved follows a short line beside the point and not a long line above it`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            // A long line of five wide characters above a short line of two.
            val long = (0 until 5).associateWith { char ->
                pdfBox(left = char * 100f, top = 30f, right = char * 100f + 80f, bottom = 20f)
            }
            val short = (5 until 7).associateWith { char ->
                pdfBox(left = (char - 5) * 100f, top = 10f, right = (char - 5) * 100f + 80f, bottom = 0f)
            }
            engine.layOutPage(long + short, lineOf = { if (it < 5) 0 else 1 })

            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 1, 300f, 5f)
            advanceUntilIdle()

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(1, 6))
        }

    @Test
    fun `test that onSelectionHandleMoved ends the selection before the first line in content order when the point is past it`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            // The bottom line comes first in content order, as PDFium orders the lines of a
            // page whose lines it reads as one row, for example a page with /Rotate 90.
            engine.layOutPageOne(rotation = 0, lineOrder = listOf(2, 1, 0))

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = -70f)

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(0, 9))
        }

    @Test
    fun `test that onSelectionHandleMoved swaps the handles past the outer line of a page whose lines run in reverse`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            // A word on the middle line, which is content line 1 because the bottom line comes
            // first in content order.
            selectWord(engine, PdfTextRange(1, 5, 7))
            engine.layOutPageOne(rotation = 0, lineOrder = listOf(2, 1, 0))

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = -70f)

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(1, 1))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 4))
        }

    @Test
    fun `test that onSelectionHandleMoved ends a swapped selection before the old start from the margin of the previous page`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(2, 2, 5))
            engine.layOutPageOne(rotation = 0)

            // Left of the last line of page 1.
            moveHandleInText(SelectionHandle.End, rotation = 0, textX = -30f, textY = -35f)

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(1, 8))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(2, 1))
        }

    @Test
    fun `test that onSelectionHandleMoved starts a swapped selection after the old end from the margin of the next page`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.layOutPageOne(rotation = 0)

            // Right of the first line of page 1.
            moveHandleInText(SelectionHandle.Start, rotation = 0, textX = 80f, textY = 5f)

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 5))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 3))
        }

    @Test
    fun `test that onSelectionHandleMoved follows the point on the last line of a column`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            // Two columns of three lines; the second column is longer and runs further down.
            val boxes = (0 until 2).flatMap { column ->
                (0 until 3 + column).flatMap { line ->
                    (0 until 4).map { char ->
                        val x = column * 100f + char * 10f
                        column * 12 + line * 4 + char to
                            pdfBox(left = x, top = -line * 20f + 10f, right = x + 8f, bottom = -line * 20f)
                    }
                }
            }.toMap()
            engine.layOutPage(boxes, lineOf = { it / 4 })

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = -55f)

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(1, 9))
        }

    @Test
    fun `test that onSelectionHandleMoved ends the selection before a page of one line when the point is above it`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.layOutPage(
                (0 until 4).associateWith { char ->
                    pdfBox(left = char * 10f, top = 10f, right = char * 10f + 8f, bottom = 0f)
                },
                lineOf = { 0 },
            )

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = 40f)

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(0, 9))
        }

    @Test
    fun `test that onSelectionHandleMoved snaps a margin point onto the line text of right-to-left lines`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.layOutPageOne(rotation = 0, isRightToLeft = true)

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = -70f)
            val belowLastLine = underTest.state.value.textSelection?.end
            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 70f, textY = -15f)
            val beforeMiddleLine = underTest.state.value.textSelection?.end

            assertThat(belowLastLine).isEqualTo(PdfTextPosition(1, 10))
            assertThat(beforeMiddleLine).isEqualTo(PdfTextPosition(1, 3))
        }

    @Test
    fun `test that onSelectionHandleMoved starts the selection on the next page when the point is past the last line`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(2, 2, 5))
            engine.layOutPageOne(rotation = 0)

            moveHandleInText(SelectionHandle.Start, rotation = 0, textX = 15f, textY = -70f)

            assertThat(underTest.state.value.textSelection?.start).isEqualTo(PdfTextPosition(2, 0))
        }

    @Test
    fun `test that onSelectionHandleMoved ends the selection on the previous page when the point is above the first line`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.layOutPageOne(rotation = 0)

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 15f, textY = 40f)

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(0, 9))
        }

    @Test
    fun `test that onSelectionHandleMoved starts the selection after a line when the point is right of its end`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(2, 2, 5))
            engine.layOutPageOne(rotation = 0)

            moveHandleInText(SelectionHandle.Start, rotation = 0, textX = 80f, textY = -15f)

            assertThat(underTest.state.value.textSelection?.start).isEqualTo(PdfTextPosition(1, 8))
        }

    @Test
    fun `test that onSelectionHandleMoved keeps a line of one character when the end handle is right of it`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            val line = (0 until 4).associateWith { char ->
                pdfBox(left = char * 10f, top = 10f, right = char * 10f + 8f, bottom = 0f)
            }
            val pageNumber = mapOf(4 to pdfBox(left = 0f, top = -10f, right = 8f, bottom = -20f))
            engine.layOutPage(line + pageNumber, lineOf = { if (it < 4) 0 else 1 })

            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 1, 50f, -15f)
            advanceUntilIdle()

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(1, 4))
        }

    @Test
    fun `test that onSelectionHandleMoved keeps the last character of a line when the end handle is right of it`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            engine.layOutPageOne(rotation = 0)

            moveHandleInText(SelectionHandle.End, rotation = 0, textX = 80f, textY = -15f)

            assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(1, 7))
        }

    @Test
    fun `test that onSelectionHandleMoved reuses the rects of pages whose range did not change`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))
            val before = underTest.state.value.textSelection
            engine.rectsCalls.clear()

            moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 8))

            val after = underTest.state.value.textSelection
            assertThat(after?.end).isEqualTo(PdfTextPosition(2, 8))
            assertThat(engine.rectsCalls).containsExactly(PdfTextRange(2, 0, 9))
            assertThat(after?.pageRects?.get(0)).isSameInstanceAs(before?.pageRects?.get(0))
            assertThat(after?.pageRects?.get(1)).isSameInstanceAs(before?.pageRects?.get(1))
        }

    @Test
    fun `test that selectAll expands the selection to both pages in full when it spans two pages`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(1, 4))

            underTest.selectAll()
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 9))
            assertThat(selection?.pageRects?.keys).containsExactly(0, 1)
            assertThat(selection?.coversWholePages).isTrue()
        }

    @Test
    fun `test that selectAll keeps the selection on its page when it touches one page`() =
        runTest {
            val engine = multiPageEngine(pageCount = 5, charsPerPage = 40)
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(3, 5, 9))

            underTest.selectAll()
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(3, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(3, 39))
            assertThat(selection?.pageRects?.keys).containsExactly(3)
        }

    @Test
    fun `test that selectAll includes a page without text when it lies between the selected pages`() =
        runTest {
            val engine = multiPageEngine().apply {
                pageRangeForPage = { page ->
                    PdfTextRange(page, 0, 10).takeIf { page == 0 || page == 2 }
                }
            }
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))

            underTest.selectAll()
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(2, 9))
            assertThat(selection?.pageRects?.keys).containsExactly(0, 2)
        }

    @Test
    fun `test that selectAll keeps the start of the selection when its page has no text range`() =
        runTest {
            val engine = multiPageEngine().apply {
                pageRangeForPage = { page -> PdfTextRange(page, 0, 10).takeIf { page == 1 } }
                charBoxResult = RectF()
            }
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(1, 4))

            underTest.selectAll()
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 2))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 9))
        }

    @Test
    fun `test that selectAll leaves the state unchanged when the selection covers its pages`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(1, 0, 10))
            val before = underTest.state.value

            underTest.selectAll()
            advanceUntilIdle()

            assertThat(before.textSelection?.coversWholePages).isTrue()
            assertThat(underTest.state.value).isSameInstanceAs(before)
        }

    @Test
    fun `test that selectAll does not cancel a handle move when the selection covers its pages`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(1, 0, 10))
            engine.charIndexAtForPage = { 4 }
            engine.charIndexAtDelayMillis = 100

            underTest.onSelectionHandleMoved(SelectionHandle.End, null, 1, 1f, 1f)
            underTest.selectAll()
            advanceUntilIdle()

            val selection = underTest.state.value.textSelection
            assertThat(selection?.start).isEqualTo(PdfTextPosition(1, 0))
            assertThat(selection?.end).isEqualTo(PdfTextPosition(1, 4))
        }

    @Test
    fun `test that selectAll does nothing when there is no selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        engine.charIndexAtForPage = { 2 }
        engine.wordRangeAtResult = PdfTextRange(0, 2, 5)
        engine.charIndexAtDelayMillis = 100

        underTest.selectAll()
        val afterSelectAll = underTest.state.value.textSelection
        underTest.onTextLongPress(0, 1f, 1f)
        underTest.selectAll()
        advanceUntilIdle()

        val selection = underTest.state.value.textSelection
        assertThat(afterSelectAll).isNull()
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 2))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 4))
    }

    @Test
    fun `test that copySelection emits the selected text and keeps the selection until it is copied`() =
        runTest {
            val engine = multiPageEngine().apply { textForRange = { "selected" } }
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            underTest.copySelection()
            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.copyTextEvent).isEqualTo(triggered("selected"))
            assertThat(state.textSelection).isNotNull()
        }

    @Test
    fun `test that onTextCopied clears the selection when the copied selection is still shown`() =
        runTest {
            val engine = multiPageEngine().apply { textForRange = { "selected" } }
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            underTest.copySelection()
            advanceUntilIdle()

            underTest.onTextCopied()

            assertThat(underTest.state.value.textSelection).isNull()
        }

    @Test
    fun `test that onTextCopied keeps the selection when it changed after the copy`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "selected" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        underTest.copySelection()
        advanceUntilIdle()
        moveHandle(engine, SelectionHandle.End, PdfTextPosition(0, 8))

        underTest.onTextCopied()

        assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(0, 8))
    }

    @Test
    fun `test that copySelection emits the failure and keeps the selection when the text is too long`() =
        runTest {
            val engine = multiPageEngine().apply {
                textForRange = { "x".repeat(PDF_MAX_COPY_TEXT_LENGTH / 2 + 1) }
            }
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))

            underTest.copySelection()
            advanceUntilIdle()

            val state = underTest.state.value
            assertThat(state.copyTextFailedEvent).isEqualTo(triggered)
            assertThat(state.copyTextEvent).isEqualTo(consumed())
            assertThat(state.textSelection).isNotNull()
        }

    @Test
    fun `test that copySelection stops reading pages when the text is too long`() = runTest {
        val readPages = mutableListOf<Int>()
        val engine = multiPageEngine().apply {
            textForRange = { range ->
                readPages += range.pageIndex
                "x".repeat(PDF_MAX_COPY_TEXT_LENGTH / 2 + 1)
            }
        }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))

        underTest.copySelection()
        advanceUntilIdle()

        assertThat(readPages).containsExactly(0, 1)
    }

    @Test
    fun `test that onCopyTextFailedEventConsumed resets the event`() = runTest {
        val engine = multiPageEngine().apply {
            textForRange = { "x".repeat(PDF_MAX_COPY_TEXT_LENGTH + 1) }
        }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        underTest.copySelection()
        advanceUntilIdle()

        underTest.onCopyTextFailedEventConsumed()

        assertThat(underTest.state.value.copyTextFailedEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that copySelection joins the text of several pages with a line break`() = runTest {
        val engine = multiPageEngine().apply {
            textForRange = { range ->
                "page${range.pageIndex}:${range.start}-${range.endExclusive}"
            }
        }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))

        underTest.copySelection()
        advanceUntilIdle()

        assertThat(underTest.state.value.copyTextEvent)
            .isEqualTo(triggered("page0:2-10\npage1:0-10\npage2:0-5"))
    }

    @Test
    fun `test that copySelection emits nothing for empty text`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.copySelection()
        advanceUntilIdle()

        assertThat(underTest.state.value.copyTextEvent).isEqualTo(consumed())
    }

    /**
     * Returns every event that [action] tracks, in order. [analyticsExtension] keeps a set, which
     * cannot show an event that is tracked twice.
     */
    private fun TestScope.eventsTrackedBy(action: TestScope.() -> Unit): List<EventIdentifier> {
        val tracked = mutableListOf<EventIdentifier>()
        val previous = Analytics.tracker
        Analytics.initialise(object : AnalyticsTracker {
            override fun trackEvent(eventIdentifier: EventIdentifier) {
                tracked += eventIdentifier
            }
        })
        try {
            action()
            advanceUntilIdle()
        } finally {
            Analytics.initialise(previous)
        }
        return tracked
    }

    @Test
    fun `test that onTextLongPress tracks text selected when a word is selected`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)

        val events = eventsTrackedBy { selectWord(engine, PdfTextRange(0, 2, 5)) }

        assertThat(events).containsExactly(PdfViewerTextSelectedEvent)
    }

    @Test
    fun `test that onTextLongPress tracks nothing when no character is under the point`() =
        runTest {
            val engine = multiPageEngine().apply {
                charIndexAtResult = null
                wordRangeAtResult = PdfTextRange(0, 0, 3)
            }
            initViewModelWithEngine(engine)

            val events = eventsTrackedBy { underTest.onTextLongPress(0, 1f, 1f) }

            assertThat(events).isEmpty()
        }

    @Test
    fun `test that onTextLongPress tracks nothing when the selection is cleared before it is computed`() =
        runTest {
            val engine = multiPageEngine().apply {
                charIndexAtResult = 2
                wordRangeAtResult = PdfTextRange(0, 2, 5)
            }
            initViewModelWithEngine(engine)

            val events = eventsTrackedBy {
                underTest.onTextLongPress(0, 1f, 1f)
                underTest.clearTextSelection()
            }

            assertThat(underTest.state.value.textSelection).isNull()
            assertThat(events).isEmpty()
        }

    @Test
    fun `test that onTextLongPress tracks once when a second long press replaces the first`() =
        runTest {
            val engine = multiPageEngine().apply {
                charIndexAtResult = 2
                wordRangeAtResult = PdfTextRange(0, 2, 5)
            }
            initViewModelWithEngine(engine)

            val events = eventsTrackedBy {
                underTest.onTextLongPress(0, 1f, 1f)
                underTest.onTextLongPress(0, 1f, 1f)
            }

            assertThat(underTest.state.value.textSelection).isNotNull()
            assertThat(events).containsExactly(PdfViewerTextSelectedEvent)
        }

    @Test
    fun `test that onSelectionHandleMoved tracks nothing`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        val events = eventsTrackedBy {
            moveHandle(engine, SelectionHandle.End, PdfTextPosition(1, 4))
            moveHandle(engine, SelectionHandle.Start, PdfTextPosition(0, 1))
        }

        assertThat(underTest.state.value.textSelection?.end).isEqualTo(PdfTextPosition(1, 4))
        assertThat(events).isEmpty()
    }

    @Test
    fun `test that selectAll tracks all text selected`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        val events = eventsTrackedBy { underTest.selectAll() }

        assertThat(underTest.state.value.textSelection?.coversWholePages).isTrue()
        assertThat(events).containsExactly(PdfViewerAllTextSelectedEvent)
    }

    @Test
    fun `test that selectAll tracks nothing when the selection covers its pages`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        underTest.selectAll()
        advanceUntilIdle()

        val events = eventsTrackedBy { underTest.selectAll() }

        assertThat(events).isEmpty()
    }

    @Test
    fun `test that selectAll tracks nothing when the selection is cleared before it is computed`() =
        runTest {
            val engine = multiPageEngine()
            initViewModelWithEngine(engine)
            selectWord(engine, PdfTextRange(0, 2, 5))

            val events = eventsTrackedBy {
                underTest.selectAll()
                underTest.clearTextSelection()
            }

            assertThat(underTest.state.value.textSelection).isNull()
            assertThat(events).isEmpty()
        }

    @Test
    fun `test that copySelection tracks text copied with the character count`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "selected" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        moveHandle(engine, SelectionHandle.End, PdfTextPosition(1, 4))

        val events = eventsTrackedBy { underTest.copySelection() }

        assertThat(events).hasSize(1)
        assertThat((events.single() as PdfViewerTextCopiedEvent).info["characterCount"])
            .isEqualTo("selected\nselected".length)
    }

    @Test
    fun `test that copySelection tracks nothing for empty text`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        val events = eventsTrackedBy { underTest.copySelection() }

        assertThat(events).isEmpty()
    }

    @Test
    fun `test that copySelection tracks nothing when the text is too long`() = runTest {
        val engine = multiPageEngine().apply {
            textForRange = { "x".repeat(PDF_MAX_COPY_TEXT_LENGTH / 2 + 1) }
        }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        moveHandle(engine, SelectionHandle.End, PdfTextPosition(2, 4))

        val events = eventsTrackedBy { underTest.copySelection() }

        assertThat(underTest.state.value.copyTextFailedEvent).isEqualTo(triggered)
        assertThat(events).isEmpty()
    }

    @Test
    fun `test that onCopyTextEventConsumed resets the event`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "selected" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        underTest.copySelection()
        advanceUntilIdle()

        underTest.onCopyTextEventConsumed()

        assertThat(underTest.state.value.copyTextEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that activateSearch clears the text selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.activateSearch()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that submitPassword clears the text selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.submitPassword("password")
        advanceUntilIdle()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that clearTextSelection clears the text selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.clearTextSelection()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that retryLoad clears the text selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.retryLoad()
        advanceUntilIdle()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that onLoadComplete clears the text selection`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.onLoadComplete(3)

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that clearTextSelection drops a handle move that is still queued`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        engine.charIndexAtForPage = { 7 }

        underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 1f, 1f)
        underTest.clearTextSelection()
        advanceUntilIdle()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that clearTextSelection cancels a copy that is still running`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "selected" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.copySelection()
        underTest.clearTextSelection()
        advanceUntilIdle()

        assertThat(underTest.state.value.copyTextEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that clearTextSelection drops a long-press that is still running`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        engine.charIndexAtForPage = { 2 }
        engine.wordRangeAtResult = PdfTextRange(0, 2, 5)

        underTest.onTextLongPress(0, 1f, 1f)
        underTest.clearTextSelection()
        advanceUntilIdle()

        assertThat(underTest.state.value.textSelection).isNull()
    }

    @Test
    fun `test that a handle move sent before selectAll does not overwrite it`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        engine.charIndexAtForPage = { 8 }
        engine.charIndexAtDelayMillis = 100

        underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 1f, 1f)
        underTest.selectAll()
        advanceUntilIdle()

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(0, 0))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(0, 9))
    }

    @Test
    fun `test that a handle move does not overwrite a newer long-press`() = runTest {
        val engine = multiPageEngine()
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))
        engine.charIndexAtDelayMillis = 100
        engine.charIndexAtForPage = { 8 }
        engine.wordRangeAtResult = PdfTextRange(2, 8, 9)

        underTest.onTextLongPress(2, 1f, 1f)
        underTest.onSelectionHandleMoved(SelectionHandle.End, null, 0, 1f, 1f)
        advanceUntilIdle()

        val selection = underTest.state.value.textSelection
        assertThat(selection?.start).isEqualTo(PdfTextPosition(2, 8))
        assertThat(selection?.end).isEqualTo(PdfTextPosition(2, 8))
    }

    @Test
    fun `test that copySelection keeps a selection made while the text was read`() = runTest {
        val engine = multiPageEngine().apply { textForRange = { "selected" } }
        initViewModelWithEngine(engine)
        selectWord(engine, PdfTextRange(0, 2, 5))

        underTest.copySelection()
        underTest.selectAll()
        advanceUntilIdle()

        val state = underTest.state.value
        assertThat(state.copyTextEvent).isEqualTo(triggered("selected"))
        assertThat(state.textSelection?.start).isEqualTo(PdfTextPosition(0, 0))
    }

    @ParameterizedTest(name = "flag enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isTextSelectionEnabled reflects the feature flag`(enabled: Boolean) = runTest {
        wheneverBlocking { getFeatureFlagValueUseCase(ApiFeatures.PdfViewerTextSelection) }
            .thenReturn(enabled)

        underTest = initViewModel()
        advanceUntilIdle()

        assertThat(underTest.state.value.isTextSelectionEnabled).isEqualTo(enabled)
    }

    @Test
    fun `test that onTextLongPress does nothing when text selection is disabled`() = runTest {
        wheneverBlocking { getFeatureFlagValueUseCase(ApiFeatures.PdfViewerTextSelection) }
            .thenReturn(false)
        val engine = FakePdfSearchEngine().apply { rectsResult = listOf(RectF()) }
        initViewModelWithEngine(engine)

        selectWord(engine, PdfTextRange(0, 0, 3))

        assertThat(underTest.state.value.textSelection).isNull()
        assertThat(engine.rectsCalls).isEmpty()
    }
}
