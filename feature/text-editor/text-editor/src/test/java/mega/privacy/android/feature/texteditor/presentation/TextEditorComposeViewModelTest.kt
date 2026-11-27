package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.text.TextRange
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.continuewhereleftoff.TextEditorScroll
import mega.privacy.android.domain.entity.node.ExportedData
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.UnTypedNode
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.chat.SendToChatResult
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.domain.entity.texteditor.TextContentChunk
import mega.privacy.android.domain.entity.texteditor.TextEditorMode
import mega.privacy.android.domain.entity.texteditor.TextEditorSaveResult
import mega.privacy.android.domain.entity.texteditor.TextEncoding
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.PublicNodeException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetNodeByIdUseCase
import mega.privacy.android.domain.usecase.chat.AttachMultipleNodesUseCase
import mega.privacy.android.domain.usecase.chat.Get1On1ChatIdUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.GetTextEditorScrollUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.RemoveRecentlyUsedItemUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedItemUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveTextEditorScrollUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.filelink.GetPublicNodeUseCase
import mega.privacy.android.domain.usecase.filenode.GetNodeVersionsByHandleUseCase
import mega.privacy.android.domain.usecase.folderlink.GetPublicChildNodeFromIdUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetNodeAccessUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.ExportNodeUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.chat.GetChatFileUseCase
import mega.privacy.android.domain.usecase.node.publiclink.MapTypedNodeToPublicLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetRichTextEditModePreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.GetShowLineNumbersPreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForFileLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForFolderLinkUseCase
import mega.privacy.android.domain.usecase.texteditor.GetTextContentForTextEditorUseCase
import mega.privacy.android.domain.usecase.texteditor.SaveTextContentForTextEditorUseCase
import mega.privacy.android.domain.usecase.texteditor.SetRichTextEditModePreferenceUseCase
import mega.privacy.android.domain.usecase.texteditor.SetShowLineNumbersPreferenceUseCase
import mega.privacy.android.feature.texteditor.components.csv.CellRef
import mega.privacy.android.feature.texteditor.components.csv.CsvDiagnostic
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.markdown.MarkdownFormatAction
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownToRichDocumentConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichBlockKind
import mega.privacy.android.feature.texteditor.components.markdown.rich.MarkdownSourcePatcher
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichDocumentToMarkdownConverter
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpan
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichSpanStyle
import mega.privacy.android.feature.texteditor.components.markdown.rich.RichTextBlockEditState
import mega.privacy.android.feature.texteditor.presentation.TextEditorComposeViewModel.Args
import mega.privacy.android.feature.texteditor.presentation.model.CsvEditMode
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.MarkdownEditMode
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorBottomBarAction
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorNodeEffect
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorTopBarAction
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import mega.privacy.android.shared.resources.R as sharedR
import java.io.IOException

/** Mirrors the private `DOWNLOAD_COOLDOWN` in [TextEditorComposeViewModel]. */
private const val DOWNLOAD_COOLDOWN_MS = 800L

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class TextEditorComposeViewModelTest {

    private val getTextContentForTextEditorUseCase: GetTextContentForTextEditorUseCase = mock()
    private val getTextContentForFileLinkUseCase: GetTextContentForFileLinkUseCase = mock()
    private val getTextContentForFolderLinkUseCase: GetTextContentForFolderLinkUseCase = mock()
    private val getPublicChildNodeFromIdUseCase: GetPublicChildNodeFromIdUseCase = mock()
    private val saveTextContentForTextEditorUseCase: SaveTextContentForTextEditorUseCase = mock()
    private val getNodeByIdUseCase: GetNodeByIdUseCase = mock()
    private val getNodeAccessUseCase: GetNodeAccessUseCase = mock()
    private val isNodeInBackupsUseCase: IsNodeInBackupsUseCase = mock()
    private val attachMultipleNodesUseCase: AttachMultipleNodesUseCase = mock()
    private val get1On1ChatIdUseCase: Get1On1ChatIdUseCase = mock()
    private val exportNodeUseCase: ExportNodeUseCase = mock()
    private val getChatFileUseCase: GetChatFileUseCase = mock()
    private val getPublicNodeUseCase: GetPublicNodeUseCase = mock()
    private val mapTypedNodeToPublicLinkUseCase: MapTypedNodeToPublicLinkUseCase = mock()
    private val getShowLineNumbersPreferenceUseCase: GetShowLineNumbersPreferenceUseCase = mock()
    private val setShowLineNumbersPreferenceUseCase: SetShowLineNumbersPreferenceUseCase = mock()
    private val getRichTextEditModePreferenceUseCase:
            GetRichTextEditModePreferenceUseCase = mock()
    private val setRichTextEditModePreferenceUseCase:
            SetRichTextEditModePreferenceUseCase = mock()
    private val saveTextEditorScrollUseCase: SaveTextEditorScrollUseCase = mock()
    private val getTextEditorScrollUseCase: GetTextEditorScrollUseCase = mock()
    private val saveRecentlyUsedItemUseCase: SaveRecentlyUsedItemUseCase = mock()
    private val saveRecentlyUsedItemIfQualifiesUseCase:
            SaveRecentlyUsedItemIfQualifiesUseCase = mock()
    private val removeRecentlyUsedItemUseCase: RemoveRecentlyUsedItemUseCase = mock()
    private val getNodeVersionsByHandleUseCase: GetNodeVersionsByHandleUseCase = mock()
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase = mock()
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase = mock()
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase = mock()
    private val snackbarEventQueue: SnackbarEventQueue = mock()
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase = mock()
    private val textEditorBottomBarActionsMapper: TextEditorBottomBarActionsMapper =
        TextEditorBottomBarActionsMapper()
    private val fileLinkPublicNode: TypedFileNode = mock {
        whenever(it.id).thenReturn(NodeId(999L))
        whenever(it.name).thenReturn("public.txt")
    }

    private val folderLinkNode: TypedFileNode = mock {
        whenever(it.id).thenReturn(NodeId(FOLDER_LINK_HANDLE))
        whenever(it.name).thenReturn("folder-link.txt")
    }

    private lateinit var underTest: TextEditorComposeViewModel

    private companion object {
        const val FILE_LINK_URL = "https://mega.nz/file/abc"
        const val FOLDER_LINK_HANDLE = 555L
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            getTextContentForTextEditorUseCase,
            getTextContentForFileLinkUseCase,
            getTextContentForFolderLinkUseCase,
            getPublicChildNodeFromIdUseCase,
            saveTextContentForTextEditorUseCase,
            getNodeByIdUseCase,
            getNodeAccessUseCase,
            isNodeInBackupsUseCase,
            attachMultipleNodesUseCase,
            get1On1ChatIdUseCase,
            exportNodeUseCase,
            getChatFileUseCase,
            getPublicNodeUseCase,
            mapTypedNodeToPublicLinkUseCase,
            getShowLineNumbersPreferenceUseCase,
            setShowLineNumbersPreferenceUseCase,
            getRichTextEditModePreferenceUseCase,
            setRichTextEditModePreferenceUseCase,
            saveTextEditorScrollUseCase,
            getTextEditorScrollUseCase,
            saveRecentlyUsedItemUseCase,
            saveRecentlyUsedItemIfQualifiesUseCase,
            removeRecentlyUsedItemUseCase,
            getNodeVersionsByHandleUseCase,
            monitorNodeUpdatesUseCase,
            monitorConnectivityUseCase,
            isConnectedToInternetUseCase,
            snackbarEventQueue,
            getFeatureFlagValueUseCase,
        )
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            whenever(getFeatureFlagValueUseCase(any())).thenReturn(true)
            whenever(getNodeVersionsByHandleUseCase(any())).thenReturn(emptyList())
            whenever(getRichTextEditModePreferenceUseCase()).thenReturn(true)
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(flowOf())
        whenever(monitorConnectivityUseCase()).thenReturn(flowOf(true))
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
    }

    private fun initUnderTest(
        nodeHandle: Long = 0L,
        mode: TextEditorMode = TextEditorMode.View,
        fileName: String? = null,
        inExcludedAdapterForGetLinkAndEdit: Boolean = false,
        showDownload: Boolean = true,
        showShare: Boolean = true,
        showSendToChat: Boolean = false,
        fromHome: Boolean = false,
        chatId: Long? = null,
        messageId: Long? = null,
        localPath: String? = null,
        publicUrl: String? = null,
        isFolderLink: Boolean = false,
        defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
    ) {
        underTest = TextEditorComposeViewModel(
            args = Args(
                nodeHandle = nodeHandle,
                mode = mode,
                fileName = fileName,
                inExcludedAdapterForGetLinkAndEdit = inExcludedAdapterForGetLinkAndEdit,
                showDownload = showDownload,
                showShare = showShare,
                showSendToChat = showSendToChat,
                fromHome = fromHome,
                chatId = chatId,
                messageId = messageId,
                localPath = localPath,
                publicUrl = publicUrl,
                isFolderLink = isFolderLink,
            ),
            defaultDispatcher = defaultDispatcher,
            getTextContentForTextEditorUseCase = getTextContentForTextEditorUseCase,
            getTextContentForFileLinkUseCase = getTextContentForFileLinkUseCase,
            getTextContentForFolderLinkUseCase = getTextContentForFolderLinkUseCase,
            getPublicChildNodeFromIdUseCase = getPublicChildNodeFromIdUseCase,
            saveTextContentForTextEditorUseCase = saveTextContentForTextEditorUseCase,
            getShowLineNumbersPreferenceUseCase = getShowLineNumbersPreferenceUseCase,
            setShowLineNumbersPreferenceUseCase = setShowLineNumbersPreferenceUseCase,
            getRichTextEditModePreferenceUseCase = getRichTextEditModePreferenceUseCase,
            setRichTextEditModePreferenceUseCase = setRichTextEditModePreferenceUseCase,
            getNodeByIdUseCase = getNodeByIdUseCase,
            getNodeAccessUseCase = getNodeAccessUseCase,
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            textEditorBottomBarActionsMapper = textEditorBottomBarActionsMapper,
            attachMultipleNodesUseCase = attachMultipleNodesUseCase,
            get1On1ChatIdUseCase = get1On1ChatIdUseCase,
            exportNodeUseCase = exportNodeUseCase,
            getChatFileUseCase = getChatFileUseCase,
            getPublicNodeUseCase = getPublicNodeUseCase,
            mapTypedNodeToPublicLinkUseCase = mapTypedNodeToPublicLinkUseCase,
            saveTextEditorScrollUseCase = saveTextEditorScrollUseCase,
            getTextEditorScrollUseCase = getTextEditorScrollUseCase,
            saveRecentlyUsedItemUseCase = saveRecentlyUsedItemUseCase,
            saveRecentlyUsedItemIfQualifiesUseCase = saveRecentlyUsedItemIfQualifiesUseCase,
            removeRecentlyUsedItemUseCase = removeRecentlyUsedItemUseCase,
            getNodeVersionsByHandleUseCase = getNodeVersionsByHandleUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            isConnectedToInternetUseCase = isConnectedToInternetUseCase,
            snackbarEventQueue = snackbarEventQueue,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            richToModelConverter = MarkdownToRichDocumentConverter(),
            markdownSourcePatcher = MarkdownSourcePatcher(RichDocumentToMarkdownConverter()),
        )
    }

    @Test
    fun `test that initial uiState reflects Args`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
        }
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.View,
            fileName = "notes.txt",
        )
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat(state.fileName).isEqualTo("notes.txt")
        assertThat(state.mode).isEqualTo(TextEditorMode.View)
        assertThat(state.isLoading).isFalse()
    }

    @Test
    fun `test that isCsv is true when the csv flag is enabled and the file is csv`() = runTest {
        stubEmptyLoad()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat(state.formatState).isInstanceOf(FormatState.Csv::class.java)
        assertThat(state.isCsv).isTrue()
        assertThat(state.isMarkdown).isFalse()
    }

    @Test
    fun `test that isCsv is false when the csv flag is disabled`() = runTest {
        stubEmptyLoad()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(false)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat(state.formatState).isEqualTo(FormatState.Plain)
        assertThat(state.isCsv).isFalse()
    }

    @Test
    fun `test that isCsv is false for a non csv file even when the csv flag is enabled`() =
        runTest {
            stubEmptyLoad()
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isCsv).isFalse()
        }

    @Test
    fun `test that the csv flag is resolved in Create mode`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(mode = TextEditorMode.Create, fileName = "new.csv")
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isCsv).isTrue()
    }

    @Test
    fun `test that csvDocumentState holds the rows of every streamed chunk when the file is csv`() =
        runTest {
            stubLoad(listOf("a,b", "1,2"), listOf("3,4"))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
            advanceUntilIdle()
            val state = underTest.csvDocument
            assertThat(state).isNotNull()
            assertThat(state?.rowCount).isEqualTo(3)
            assertThat(state?.columnCount).isEqualTo(2)
            assertThat(state?.rowCells(2)).containsExactly("3", "4").inOrder()
        }

    @Test
    fun `test that csvDocumentState is null when the file is not csv`() = runTest {
        stubLoad(listOf("a,b", "1,2"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "notes.txt")
        advanceUntilIdle()
        assertThat(underTest.csvDocument).isNull()
    }

    @Test
    fun `test that csvDocumentState is null when the csv flag is disabled`() = runTest {
        stubLoad(listOf("a,b", "1,2"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(false)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        assertThat(underTest.csvDocument).isNull()
    }

    @Test
    fun `test that csvDocumentState exposes the parser diagnostics`() = runTest {
        stubLoad(listOf("a,b", "1,2,3"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        assertThat(underTest.csvDocument?.diagnostics)
            .containsExactly(CsvDiagnostic.InconsistentColumns(1))
    }

    @Test
    fun `test that retryLoad parses the reloaded content into a new csvDocumentState`() = runTest {
        stubLoad(listOf("a,b"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        val first = underTest.csvDocument

        stubLoad(listOf("a,b", "1,2", "3,4"))
        underTest.retryLoad()
        advanceUntilIdle()

        val second = underTest.csvDocument
        assertThat(second).isNotSameInstanceAs(first)
        assertThat(second?.rowCount).isEqualTo(3)
    }

    private suspend fun stubSave() {
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(
                TextEditorSaveResult.UploadRequired(
                    tempPath = "/tmp/report.csv",
                    parentHandle = 1L,
                    isEditMode = true,
                    fromHome = false,
                )
            )
    }

    private fun savedText(): String {
        val textCaptor = argumentCaptor<String>()
        runBlocking {
            verify(saveTextContentForTextEditorUseCase).invoke(
                any(),
                textCaptor.capture(),
                any(),
                any(),
                any(),
                any(),
            )
        }
        return textCaptor.firstValue
    }

    private fun TestScope.openCsvInEdit(vararg lines: String): CsvDocumentState {
        stubLoad(lines.toList())
        runBlocking {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        }
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        underTest.setEditMode()
        return checkNotNull(underTest.csvDocument)
    }

    private fun CsvDocumentState.type(cell: CellRef, text: String) {
        focusCell(cell)
        activeField.setTextAndPlaceCursorAtEnd(text)
    }

    @Test
    fun `test that saveFile writes the edited table with only the edited row rewritten`() =
        runTest {
        stubSave()
        openCsvInEdit("a;b", "\"x\";1", "y;2").type(CellRef(2, 1), "3")

        underTest.saveFile()
        advanceUntilIdle()

        assertThat(savedText()).isEqualTo("a;b\n\"x\";1\ny;3")
    }

    @Test
    fun `test that saveFile writes the rows and columns inserted in the table`() = runTest {
        stubSave()
        val document = openCsvInEdit("a;b", "\"x\";1")
        document.insertRow(1)
        document.insertColumn(2)

        underTest.saveFile()
        advanceUntilIdle()

        assertThat(savedText()).isEqualTo("a;b;\n;;\nx;1;")
    }

    @Test
    fun `test that isContentDirty is true after a cell edit and false without one`() = runTest {
        val document = openCsvInEdit("a,b", "1,2")
        assertThat(underTest.isContentDirty()).isFalse()

        document.type(CellRef(1, 0), "9")

        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that confirmDiscard drops the table edits`() = runTest {
        val document = openCsvInEdit("a,b", "1,2")
        document.type(CellRef(1, 0), "9")
        document.clearFocus()

        underTest.confirmDiscard()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.View)
        assertThat(underTest.csvDocument?.rowCells(1)).containsExactly("1", "2").inOrder()
        assertThat(underTest.isContentDirty()).isFalse()
    }

    @Test
    fun `test that setCsvTableMode false shows the table edits in the plain text editor`() =
        runTest {
        openCsvInEdit("a,b", "1,2").type(CellRef(1, 1), "9")

        underTest.setCsvTableMode(false)

        assertThat((underTest.uiState.value.formatState as FormatState.Csv).editMode)
            .isEqualTo(CsvEditMode.PlainText)
        assertThat(underTest.getOrCreateChunkState(0).text.toString()).isEqualTo("a,b\n1,9")
        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that setCsvTableMode true shows the plain text edits in the table`() = runTest {
        openCsvInEdit("a,b", "1,2")
        underTest.setCsvTableMode(false)
        underTest.getOrCreateChunkState(0).edit { append("\n3,4") }

        underTest.setCsvTableMode(true)
        advanceUntilIdle()

        assertThat(underTest.csvDocument?.rowCount).isEqualTo(3)
        assertThat(underTest.csvDocument?.rowCells(2)).containsExactly("3", "4").inOrder()
    }

    @Test
    fun `test that a rename away from csv keeps the unsaved table edits as text`() = runTest {
        val nodeUpdates = MutableSharedFlow<NodeUpdate>()
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        openCsvInEdit("a,b", "1,2").type(CellRef(1, 1), "9")
        val renamedNode = mock<Node> {
            on { id }.thenReturn(NodeId(1L))
            on { name }.thenReturn("report.txt")
        }

        nodeUpdates.emit(NodeUpdate(mapOf(renamedNode to listOf(NodeChanges.Name))))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.formatState).isEqualTo(FormatState.Plain)
        assertThat(underTest.getOrCreateChunkState(0).text.toString()).isEqualTo("a,b\n1,9")
        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that a new csv file opens as a table with one empty cell`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(mode = TextEditorMode.Create, fileName = "new.csv")
        advanceUntilIdle()

        assertThat(underTest.csvDocument?.rowCount).isEqualTo(1)
        assertThat(underTest.csvDocument?.rowCells(0)).containsExactly("")
        assertThat(underTest.csvDocument?.firstRowIsHeader).isFalse()
    }

    @Test
    fun `test that setViewMode parses the edited text into the csv table`() = runTest {
        stubLoad(listOf("a,b", "1,2"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        underTest.setEditMode()
        underTest.getOrCreateChunkState(0).edit { append("\n3,4") }

        underTest.setViewMode()
        advanceUntilIdle()

        assertThat(underTest.csvDocument?.rowCount).isEqualTo(3)
    }

    @Test
    fun `test that setViewMode restores the csv table to the line Edit left off`() = runTest {
        stubLoad(listOf("a,b", "1,2", "3,4"))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorCsv)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "report.csv")
        advanceUntilIdle()
        underTest.setEditMode()
        underTest.updateTopLine(2)

        underTest.setViewMode()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.restorePreviewLine).isEqualTo(2)
    }

    @Test
    fun `test that isMarkdown is true when file is md`() = runTest {
        stubEmptyLoad()
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat(state.formatState).isInstanceOf(FormatState.Markdown::class.java)
        assertThat(state.isMarkdown).isTrue()
    }

    @Test
    fun `test that isMarkdown is false for non markdown file`() = runTest {
        stubEmptyLoad()
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "notes.txt")
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isMarkdown).isFalse()
    }

    @Test
    fun `test that the wysiwyg flag is resolved in Create mode`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorWysiwyg)).thenReturn(true)
        initUnderTest(mode = TextEditorMode.Create, fileName = "new.md")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat((state.formatState as FormatState.Markdown).isWysiwygEnabled).isTrue()
    }

    @Test
    fun `test that isWysiwygEnabled is false when the wysiwyg flag is disabled`() = runTest {
        stubEmptyLoad()
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorWysiwyg)).thenReturn(false)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat((state.formatState as FormatState.Markdown).isWysiwygEnabled).isFalse()
        assertThat(state.isWysiwygCapable).isFalse()
        assertThat(state.isMarkdownTooLargeToFormat).isFalse()
    }

    @Test
    fun `test that isWysiwygCapable is true for a single chunk markdown document in edit mode`() =
        runTest {
            doReturn(flowOf(listOf("# Title", "body")).asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            runBlocking {
                whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
                whenever(getNodeAccessUseCase(any())).thenReturn(null)
            }
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
            advanceUntilIdle()
            underTest.setEditMode()
            val state = underTest.uiState.value
            assertThat(state.isSingleChunkDocument).isTrue()
            assertThat(state.isWysiwygCapable).isTrue()
            assertThat(state.isMarkdownTooLargeToFormat).isFalse()
        }

    @Test
    fun `test that isWysiwygCapable is false when the document spans multiple chunks in edit mode`() =
        runTest {
            val longLine = "a".repeat(30_000)
            doReturn(flowOf(listOf(longLine, longLine, longLine)).asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            runBlocking {
                whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
                whenever(getNodeAccessUseCase(any())).thenReturn(null)
            }
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
            advanceUntilIdle()
            underTest.setEditMode()
            val state = underTest.uiState.value
            assertThat(state.isSingleChunkDocument).isFalse()
            assertThat(state.isWysiwygCapable).isFalse()
            assertThat(state.isMarkdownTooLargeToFormat).isTrue()
        }

    private suspend fun kotlinx.coroutines.test.TestScope.enterEditModeWith(vararg lines: String): TextFieldState {
        doReturn(flowOf(lines.toList()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
        }
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
        advanceUntilIdle()
        underTest.setEditMode()
        return underTest.getOrCreateChunkState(0)
    }

    @Test
    fun `test that a missing file name is resolved from the node before content loads`() =
        runTest {
            doReturn(flowOf(listOf("# Title")).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            val node = mock<TypedFileNode> { on { name }.thenReturn("README.md") }
            runBlocking {
                whenever(getNodeByIdUseCase(NodeId(1L))).thenReturn(node)
                whenever(getNodeAccessUseCase(any())).thenReturn(null)
            }
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = null)
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.fileName).isEqualTo("README.md")
            assertThat(state.isLoading).isFalse()
        }

    @Test
    fun `test that a file name passed in the args is not re-resolved from the node`() = runTest {
        stubEmptyLoad()
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "notes.md")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.fileName).isEqualTo("notes.md")
    }

    @Test
    fun `test that applyFormatAction does nothing in Markdown source mode`() = runTest {
        val state = enterEditModeWith("hello world")
        underTest.toggleMarkdownEditMode() // switch to source mode
        val original = state.text.toString()
        state.edit { selection = TextRange(0, 5) }

        underTest.applyFormatAction(MarkdownFormatAction.Bold)

        assertThat(state.text.toString()).isEqualTo(original)
    }

    @Test
    fun `test that setRichTextMode switches the markdown edit mode`() = runTest {
        val state = enterEditModeWith("body")
        assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.RichText)

        underTest.setRichTextMode(false)
        assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.Markdown)

        underTest.setRichTextMode(true)
        assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.RichText)
        assertThat(state.text.toString()).isEqualTo("body")
    }

    @Test
    fun `test that the editor opens Markdown in the remembered plain text mode`() = runTest {
        whenever(getRichTextEditModePreferenceUseCase()).thenReturn(false)
        stubLoad(listOf("body"))
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "notes.md")
        advanceUntilIdle()

        assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.Markdown)
    }

    @Test
    fun `test that a mode picked before the stored one arrives is kept`() = runTest {
        val stored = CompletableDeferred<Boolean>()
        whenever(getRichTextEditModePreferenceUseCase()).doSuspendableAnswer { stored.await() }
        enterEditModeWith("body")

        underTest.setRichTextMode(false)
        stored.complete(true)
        advanceUntilIdle()

        assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.Markdown)
        verify(setRichTextEditModePreferenceUseCase).invoke(false)
    }

    @Test
    fun `test that the mode the user picks is remembered`() = runTest {
        enterEditModeWith("body")

        underTest.setRichTextMode(false)
        advanceUntilIdle()

        verify(setRichTextEditModePreferenceUseCase).invoke(false)
    }

    @Test
    fun `test that setRichTextMode does not flush rich edits when the mode is unchanged`() =
        runTest {
            val chunkState = enterEditModeWith("# Title")
            underTest.ensureRichDocumentState()
            val rich = underTest.markdownFormat.richDocument!!
            (rich.blocks[0] as RichTextBlockEditState).text.textFieldState.edit { append("!") }

            underTest.setRichTextMode(true)

            assertThat(underTest.markdownFormat.editMode).isEqualTo(MarkdownEditMode.RichText)
            assertThat(chunkState.text.toString()).isEqualTo("# Title")
            assertThat(underTest.markdownFormat.richDocument).isSameInstanceAs(rich)
        }

    @Test
    fun `test that getOrCreateRichDocumentState builds the model from the raw source`() = runTest {
        enterEditModeWith("# Title", "", "- item")

        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!

        assertThat(rich.blocks).hasSize(2)
        assertThat((rich.blocks[0] as RichTextBlockEditState).kind)
            .isEqualTo(RichBlockKind.Heading(1))
        assertThat((rich.blocks[1] as RichTextBlockEditState).kind)
            .isEqualTo(RichBlockKind.Item(ordered = false, indent = 0, checked = null))
    }

    @Test
    fun `test that isContentDirty stays false when rich mode is opened without edits`() = runTest {
        enterEditModeWith("# Title", "", "body")
        underTest.ensureRichDocumentState()

        assertThat(underTest.isContentDirty()).isFalse()
    }

    @Test
    fun `test that isContentDirty is true after editing a rich block`() = runTest {
        enterEditModeWith("# Title", "", "body")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!

        (rich.blocks[0] as RichTextBlockEditState).text.textFieldState.edit { append("!") }

        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that leaving rich text mode flushes rich edits into the raw source`() = runTest {
        val chunkState = enterEditModeWith("# Title", "", "body")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        (rich.blocks[0] as RichTextBlockEditState).text.textFieldState.edit { append("!") }

        underTest.toggleMarkdownEditMode()

        assertThat(chunkState.text.toString()).isEqualTo("# Title!\n\nbody")
    }

    @Test
    fun `test that leaving rich text mode without edits keeps the raw source byte-identical`() =
        runTest {
            val chunkState = enterEditModeWith("# Title", "", "", "- item   ")
            val original = chunkState.text.toString()
            underTest.ensureRichDocumentState()

            underTest.toggleMarkdownEditMode()

            assertThat(chunkState.text.toString()).isEqualTo(original)
            assertThat(underTest.isContentDirty()).isFalse()
        }

    @Test
    fun `test that applyFormatAction toggles bold spans on the focused rich block`() = runTest {
        enterEditModeWith("hello world")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        rich.focusedIndex = 0
        val block = rich.focusedTextBlock!!
        block.text.textFieldState.edit { selection = TextRange(0, 5) }

        underTest.applyFormatAction(MarkdownFormatAction.Bold)

        assertThat(block.text.spans)
            .containsExactly(RichSpan(0, 5, RichSpanStyle.Bold))
    }

    @Test
    fun `test that applyFormatAction does nothing in rich mode when no block is focused`() =
        runTest {
            enterEditModeWith("hello")
            underTest.ensureRichDocumentState()
            val rich = underTest.markdownFormat.richDocument!!

            underTest.applyFormatAction(MarkdownFormatAction.Bold)

            assertThat((rich.blocks[0] as RichTextBlockEditState).text.spans).isEmpty()
        }

    @Test
    fun `test that applyFormatAction retypes the focused rich block for structural actions`() =
        runTest {
            enterEditModeWith("hello")
            underTest.ensureRichDocumentState()
            val rich = underTest.markdownFormat.richDocument!!
            rich.focusedIndex = 0
            val block = rich.blocks[0] as RichTextBlockEditState

            underTest.setTextStyle(1)
            assertThat(block.kind).isEqualTo(RichBlockKind.Heading(1))

            underTest.setTextStyle(null)
            assertThat(block.kind).isEqualTo(RichBlockKind.Paragraph)

            underTest.applyFormatAction(MarkdownFormatAction.BulletList)
            assertThat(block.kind)
                .isEqualTo(RichBlockKind.Item(ordered = false, indent = 0, checked = null))

            underTest.applyFormatAction(MarkdownFormatAction.OrderedList)
            assertThat(block.kind)
                .isEqualTo(RichBlockKind.Item(ordered = true, indent = 0, checked = null))

            underTest.applyFormatAction(MarkdownFormatAction.TaskList)
            assertThat(block.kind)
                .isEqualTo(RichBlockKind.Item(ordered = true, indent = 0, checked = false))

            underTest.applyFormatAction(MarkdownFormatAction.Quote)
            assertThat(block.kind).isEqualTo(RichBlockKind.Quote(1))
        }

    @Test
    fun `test that applyFormatAction Link opens a prefilled dialog in rich mode`() = runTest {
        enterEditModeWith("hello world")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        rich.focusedIndex = 0
        rich.focusedTextBlock!!.text.textFieldState.edit { selection = TextRange(0, 5) }

        underTest.applyFormatAction(MarkdownFormatAction.Link)

        val dialog = underTest.markdownFormat.linkDialog
        assertThat(dialog?.text).isEqualTo("hello")
        assertThat(dialog?.url).isEmpty()
        assertThat(dialog?.isExistingLink).isFalse()
    }

    @Test
    fun `test that confirmLink applies a link span to the focused rich block`() = runTest {
        enterEditModeWith("hello world")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        rich.focusedIndex = 0
        val block = rich.focusedTextBlock!!
        block.text.textFieldState.edit { selection = TextRange(0, 5) }
        underTest.applyFormatAction(MarkdownFormatAction.Link)

        underTest.confirmLink("hello", "https://mega.io")

        assertThat(block.text.textFieldState.text.toString()).isEqualTo("hello world")
        assertThat(block.text.spans)
            .containsExactly(RichSpan(0, 5, RichSpanStyle.Link("https://mega.io")))
        assertThat(underTest.markdownFormat.linkDialog).isNull()
    }

    @Test
    fun `test that removeLink unwraps the rich link span under the cursor`() = runTest {
        enterEditModeWith("[docs](https://mega.io) tail")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        rich.focusedIndex = 0
        val block = rich.focusedTextBlock!!
        assertThat(block.text.spans).isNotEmpty()
        block.text.textFieldState.edit { selection = TextRange(2) }
        underTest.applyFormatAction(MarkdownFormatAction.Link)
        assertThat(underTest.markdownFormat.linkDialog?.isExistingLink).isTrue()

        underTest.removeLink()

        assertThat(block.text.textFieldState.text.toString()).isEqualTo("docs tail")
        assertThat(block.text.spans).isEmpty()
        assertThat(underTest.markdownFormat.linkDialog).isNull()
    }

    @Test
    fun `test that a toolbar style toggle can be undone at the document level`() = runTest {
        enterEditModeWith("hello world")
        underTest.ensureRichDocumentState()
        val rich = underTest.markdownFormat.richDocument!!
        rich.focusedIndex = 0
        rich.focusedTextBlock!!.text.textFieldState.edit { selection = TextRange(0, 5) }

        underTest.applyFormatAction(MarkdownFormatAction.Bold)
        assertThat(rich.focusedTextBlock!!.text.spans).isNotEmpty()

        assertThat(rich.undo()).isTrue()
        assertThat((rich.blocks[0] as RichTextBlockEditState).text.spans).isEmpty()
    }

    @Test
    fun `test that getMarkdownPreviewContent returns joined content for normal lines`() = runTest {
        doReturn(flowOf(listOf("# Title", "body")).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
        }
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "README.md")
        advanceUntilIdle()
        assertThat(underTest.getMarkdownPreviewContent()).isEqualTo("# Title\nbody")
    }

    private val rtfLines = listOf("{\\rtf1\\ansi Hello\\par", "World\\par}")

    private val rtfFormat: FormatState.Rtf?
        get() = underTest.uiState.value.formatState as? FormatState.Rtf

    /** Loads [lines] as the owner of the node, so that the mapper offers the Edit action. */
    private fun stubOwnedLoad(lines: List<String>) {
        stubLoad(lines)
        val node = mock<TypedNode>()
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(node)
            whenever(getNodeAccessUseCase(any())).thenReturn(AccessPermission.OWNER)
        }
    }

    @Test
    fun `test that an rtf file loads as a formatted document when the rtf flag is enabled`() = runTest {
        stubLoad(rtfLines)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.rtf")
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.isRtfRendered).isTrue()
        assertThat(state.isRenderedView).isTrue()
        assertThat(rtfFormat?.document?.blocks).hasSize(2)
    }

    @Test
    fun `test that an rtf file stays plain text with the Edit action when the rtf flag is disabled`() =
        runTest {
            stubOwnedLoad(rtfLines)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(false)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.rtf")
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.formatState).isEqualTo(FormatState.Plain)
            assertThat(state.visibleBottomBarActions).contains(TextEditorBottomBarAction.Edit)
        }

    @Test
    fun `test that the Edit action is hidden and setEditMode is ignored for a formatted rtf document`() =
        runTest {
            stubOwnedLoad(rtfLines)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.rtf")
            advanceUntilIdle()

            underTest.setEditMode()

            val state = underTest.uiState.value
            assertThat(state.bottomBarActions).contains(TextEditorBottomBarAction.Edit)
            assertThat(state.visibleBottomBarActions).doesNotContain(TextEditorBottomBarAction.Edit)
            assertThat(state.visibleBottomBarActions).contains(TextEditorBottomBarAction.Download)
            assertThat(state.mode).isEqualTo(TextEditorMode.View)
        }

    @Test
    fun `test that an rtf file whose content is not rtf keeps the Edit action and can be edited`() =
        runTest {
            stubOwnedLoad(listOf("just text"))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.rtf")
            advanceUntilIdle()

            assertThat(rtfFormat).isEqualTo(FormatState.Rtf(document = null, isNotRtf = true))
            assertThat(underTest.uiState.value.isRenderedView).isFalse()
            assertThat(underTest.uiState.value.visibleBottomBarActions)
                .contains(TextEditorBottomBarAction.Edit)

            underTest.setEditMode()

            assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.Edit)
        }

    @Test
    fun `test that an rtf file opens in View mode when the opener asks for Edit mode`() = runTest {
        stubLoad(rtfLines)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit, fileName = "letter.rtf")
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(TextEditorMode.View)
        assertThat(state.isLoading).isFalse()
        assertThat(rtfFormat?.document).isNotNull()
    }

    @Test
    fun `test that an rtf file whose content is not rtf opens in Edit mode when the opener asks for it`() =
        runTest {
            stubLoad(listOf("just text"))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit, fileName = "letter.rtf")
            advanceUntilIdle()

            assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.Edit)
            assertThat(underTest.getOrCreateChunkState(0).text.toString()).isEqualTo("just text")
        }

    @Test
    fun `test that a rename to rtf after the load parses the loaded text`() = runTest {
        val nodeUpdates = MutableSharedFlow<NodeUpdate>()
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        stubLoad(rtfLines)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.txt")
        advanceUntilIdle()
        assertThat(underTest.uiState.value.formatState).isEqualTo(FormatState.Plain)
        val renamedNode = mock<Node> {
            on { id }.thenReturn(NodeId(1L))
            on { name }.thenReturn("letter.rtf")
        }

        nodeUpdates.emit(NodeUpdate(mapOf(renamedNode to listOf(NodeChanges.Name))))
        advanceUntilIdle()

        assertThat(rtfFormat?.document?.blocks).hasSize(2)
    }

    @Test
    fun `test that a rename away from rtf shows the file as plain text again`() = runTest {
        val nodeUpdates = MutableSharedFlow<NodeUpdate>()
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        stubLoad(rtfLines)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.TextEditorRtf)).thenReturn(true)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "letter.rtf")
        advanceUntilIdle()
        val renamedNode = mock<Node> {
            on { id }.thenReturn(NodeId(1L))
            on { name }.thenReturn("letter.txt")
        }

        nodeUpdates.emit(NodeUpdate(mapOf(renamedNode to listOf(NodeChanges.Name))))
        advanceUntilIdle()

        assertThat(underTest.uiState.value.formatState).isEqualTo(FormatState.Plain)
        assertThat(underTest.uiState.value.isRenderedView).isFalse()
    }

    private fun stubLoad(vararg chunks: List<String>) {
        doReturn(flowOf(*chunks).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
        }
    }

    private fun stubEmptyLoad() {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(getNodeAccessUseCase(any())).thenReturn(null)
        }
    }

    @Test
    fun `test that uiState with Edit mode reflects Args`() {
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.Edit,
            fileName = "notes.txt",
        )
        val state = underTest.uiState.value
        assertThat(state.fileName).isEqualTo("notes.txt")
        assertThat(state.mode).isEqualTo(TextEditorMode.Edit)
    }

    @Test
    fun `test that Args with View mode sets mode to View`() {
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.View,
            fileName = "readme.txt",
        )
        assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.View)
    }

    @Test
    fun `test that Args with Create mode sets mode to Create`() {
        initUnderTest(mode = TextEditorMode.Create)
        assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.Create)
    }

    @Test
    fun `test that null fileName results in empty string in uiState`() {
        initUnderTest(fileName = null)
        assertThat(underTest.uiState.value.fileName).isEmpty()
    }

    @Test
    fun `test that fileName is set from node when opening file in View mode`() = runTest {
        val node = mock<TypedNode>()
        whenever(node.name).thenReturn("fetched-name.txt")
        whenever(node.exportedData).thenReturn(null)
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(node)
            whenever(getNodeAccessUseCase(any())).thenReturn(AccessPermission.OWNER)
        }
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.View,
            fileName = "caller-given.txt",
        )
        advanceUntilIdle()
        assertThat(underTest.uiState.value.fileName).isEqualTo("fetched-name.txt")
    }

    @Test
    fun `test that Create mode keeps fileName from Args`() {
        initUnderTest(mode = TextEditorMode.Create, fileName = "newfile.txt")
        assertThat(underTest.uiState.value.fileName).isEqualTo("newfile.txt")
    }

    @Test
    fun `test that Create mode is not loading`() {
        initUnderTest(mode = TextEditorMode.Create)
        assertThat(underTest.uiState.value.isLoading).isFalse()
    }

    @Test
    fun `test that onMenuAction Download emits StartDownloadNode transferEvent when node exists`() = runTest {
        val node = mock<TypedNode>()
        runBlocking { whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(node) }
        initUnderTest(nodeHandle = 5L)
        advanceUntilIdle()

        underTest.onMenuAction(TextEditorTopBarAction.Download)
        advanceUntilIdle()

        val event = underTest.uiState.value.transferEvent
        check(event is StateEventWithContentTriggered<*>)
        val content = event.content
        assertThat(content).isInstanceOf(TransferTriggerEvent.StartDownloadNode::class.java)
        assertThat((content as TransferTriggerEvent.StartDownloadNode).nodes).containsExactly(node)
    }

    @Test
    fun `test that onMenuAction Download does not emit transferEvent when node is null`() = runTest {
        runBlocking { whenever(getNodeByIdUseCase(any(), any())).thenReturn(null) }
        initUnderTest(nodeHandle = 5L)
        advanceUntilIdle()

        underTest.onMenuAction(TextEditorTopBarAction.Download)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.transferEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onMenuAction LineNumbers toggles showLineNumbers`() = runTest {
        initUnderTest()
        advanceUntilIdle()
        assertThat(underTest.uiState.value.showLineNumbers).isFalse()

        underTest.onMenuAction(TextEditorTopBarAction.LineNumbers)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.showLineNumbers).isTrue()

        underTest.onMenuAction(TextEditorTopBarAction.LineNumbers)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.showLineNumbers).isFalse()
    }

    @Test
    fun `test that onMenuAction LineNumbers persists preference`() = runTest {
        initUnderTest()
        advanceUntilIdle()

        underTest.onMenuAction(TextEditorTopBarAction.LineNumbers)
        advanceUntilIdle()

        verify(setShowLineNumbersPreferenceUseCase).invoke(true)
    }

    @Test
    fun `test that showLineNumbers restores persisted preference on init`() = runTest {
        whenever(getShowLineNumbersPreferenceUseCase()).thenReturn(true)
        initUnderTest()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.showLineNumbers).isTrue()
    }

    @Test
    fun `test that onMenuAction SendToChat triggers SendToChat node effect`() {
        initUnderTest(nodeHandle = 12L)
        underTest.onMenuAction(TextEditorTopBarAction.SendToChat)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(TextEditorNodeEffect.SendToChat(12L))
    }


    @Test
    fun `test that onMenuAction GetLink triggers ManageLink node effect`() {
        initUnderTest(nodeHandle = 9L)
        underTest.onMenuAction(TextEditorTopBarAction.GetLink)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(TextEditorNodeEffect.ManageLink(9L))
    }

    @Test
    fun `test that onMenuAction Share triggers Share node effect`() {
        initUnderTest(nodeHandle = 3L, fileName = "doc.txt")
        underTest.onMenuAction(TextEditorTopBarAction.Share)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(
            TextEditorNodeEffect.Share(
                nodeHandle = 3L,
                localPath = null,
                fileName = "doc.txt",
            ),
        )
    }

    @Test
    fun `test that onMenuAction Share triggers Share with localPath for offline file`() {
        initUnderTest(
            nodeHandle = -1L,
            fileName = "offline.txt",
            localPath = "/data/offline/offline.txt",
        )
        underTest.onMenuAction(TextEditorTopBarAction.Share)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(
            TextEditorNodeEffect.Share(
                nodeHandle = -1L,
                localPath = "/data/offline/offline.txt",
                fileName = "offline.txt",
            ),
        )
    }

    @Test
    fun `test that isContentDirty returns true when chunk state is edited`() = runTest {
        val lines = (1..100).map { "line$it" }
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "modified content") }

        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that isContentDirty returns false when no chunks are edited`() = runTest {
        val lines = (1..100).map { "line$it" }
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.getOrCreateChunkState(0)
        assertThat(underTest.isContentDirty()).isFalse()
    }

    @Test
    fun `test that isContentDirty returns false in Create mode with no edits`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.getOrCreateChunkState(0)
        assertThat(underTest.isContentDirty()).isFalse()
    }

    @Test
    fun `test that confirmDiscard in Create mode closes dialog and emits exitAfterCreateDiscardEvent`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.requestShowDiscardDialog()
        assertThat(underTest.uiState.value.showDiscardDialog).isTrue()

        underTest.confirmDiscard()

        val state = underTest.uiState.value
        assertThat(state.showDiscardDialog).isFalse()
        assertThat(state.exitAfterCreateDiscardEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that consumeExitAfterCreateDiscardEvent resets exitAfterCreateDiscardEvent`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.confirmDiscard()
        assertThat(underTest.uiState.value.exitAfterCreateDiscardEvent).isEqualTo(triggered)

        underTest.consumeExitAfterCreateDiscardEvent()
        assertThat(underTest.uiState.value.exitAfterCreateDiscardEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that saveFile forwards fromHome from Args to save use case`() = runTest {
        val saveResult = TextEditorSaveResult.UploadRequired(
            tempPath = "/tmp/new.txt",
            parentHandle = 1L,
            isEditMode = false,
            fromHome = true,
        )
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(saveResult)
        initUnderTest(mode = TextEditorMode.Create, fromHome = true)
        advanceUntilIdle()

        underTest.saveFile()
        advanceUntilIdle()

        val fromHomeCaptor = argumentCaptor<Boolean>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            any(),
            any(),
            any(),
            any(),
            fromHomeCaptor.capture(),
            any(),
        )
        assertThat(fromHomeCaptor.firstValue).isTrue()
    }

    @Test
    fun `test that saveFile writes the file in the encoding it was read with`() = runTest {
        val utf16 = TextEncoding("UTF-16LE", 2)
        doReturn(flowOf(listOf("hello")).asTextContent(utf16))
            .whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(TextEditorSaveResult.UploadRequired("/tmp/edit.txt", 1L, true, false))
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.saveFile()
        advanceUntilIdle()

        val encodingCaptor = argumentCaptor<TextEncoding>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            any(),
            any(),
            any(),
            any(),
            any(),
            encodingCaptor.capture(),
        )
        assertThat(encodingCaptor.firstValue).isEqualTo(utf16)
    }

    @Test
    fun `test that saveFile writes a new file in UTF-8`() = runTest {
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(TextEditorSaveResult.UploadRequired("/tmp/new.txt", 1L, false, false))
        initUnderTest(mode = TextEditorMode.Create)
        advanceUntilIdle()

        underTest.saveFile()
        advanceUntilIdle()

        val encodingCaptor = argumentCaptor<TextEncoding>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            any(),
            any(),
            any(),
            any(),
            any(),
            encodingCaptor.capture(),
        )
        assertThat(encodingCaptor.firstValue).isEqualTo(TextEncoding.Utf8)
    }

    @Test
    fun `test that confirmDiscard in Create mode does not invoke save use case`() = runTest {
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(
                TextEditorSaveResult.UploadRequired(
                    tempPath = "/tmp/x.txt",
                    parentHandle = 1L,
                    isEditMode = false,
                    fromHome = false,
                ),
            )
        initUnderTest(mode = TextEditorMode.Create)
        advanceUntilIdle()
        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "edited") }

        underTest.confirmDiscard()
        advanceUntilIdle()

        verify(saveTextContentForTextEditorUseCase, never()).invoke(
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
        )
    }

    @Test
    fun `test that saveFile in Create mode emits closeEvent and does not queue snackbar`() =
        runTest {
            whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
                .thenReturn(
                    TextEditorSaveResult.UploadRequired(
                        tempPath = "/tmp/new.txt",
                        parentHandle = 1L,
                        isEditMode = false,
                        fromHome = false,
                    )
                )
            initUnderTest(mode = TextEditorMode.Create)
            advanceUntilIdle()

            underTest.saveFile()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.closeEvent).isEqualTo(triggered)
            verify(snackbarEventQueue, never()).queueMessage(sharedR.string.general_changes_saved)
        }

    @Test
    fun `test that saveFile in Edit mode emits closeEvent and queues snackbar`() =
        runTest {
            val lines = listOf("hello")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
                .thenReturn(
                    TextEditorSaveResult.UploadRequired(
                        tempPath = "/tmp/edit.txt",
                        parentHandle = 1L,
                        isEditMode = true,
                        fromHome = false,
                    )
                )
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
            advanceUntilIdle()

            underTest.saveFile()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.closeEvent).isEqualTo(triggered)
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_changes_saved)
        }

    @Test
    fun `test that saveFile keeps the editor open in Edit mode when the device is offline`() =
        runTest {
            doReturn(flowOf(listOf("hello")).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            stubSaveUploadRequired(isEditMode = true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
            advanceUntilIdle()
            whenever(isConnectedToInternetUseCase()).thenReturn(false)

            underTest.saveFile()
            advanceUntilIdle()

            assertSaveBlockedOffline(expectedMode = TextEditorMode.Edit)
        }

    @Test
    fun `test that saveFile does not close a new file when the device is offline`() =
        runTest {
            stubSaveUploadRequired(isEditMode = false)
            initUnderTest(mode = TextEditorMode.Create)
            advanceUntilIdle()
            whenever(isConnectedToInternetUseCase()).thenReturn(false)

            underTest.saveFile()
            advanceUntilIdle()

            assertSaveBlockedOffline(expectedMode = TextEditorMode.Create)
        }

    private suspend fun stubSaveUploadRequired(isEditMode: Boolean) {
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(
                TextEditorSaveResult.UploadRequired(
                    tempPath = "/tmp/file.txt",
                    parentHandle = 1L,
                    isEditMode = isEditMode,
                    fromHome = false,
                )
            )
    }

    private suspend fun assertSaveBlockedOffline(expectedMode: TextEditorMode) {
        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(expectedMode)
        assertThat(state.closeEvent).isEqualTo(consumed)
        assertThat(state.transferEvent).isEqualTo(consumed())
        assertThat(state.isSaving).isFalse()
        verify(saveTextContentForTextEditorUseCase, never())
            .invoke(any(), any(), any(), any(), any(), any())
        verify(snackbarEventQueue).queueMessage(sharedR.string.error_server_connection_problem)
        verify(snackbarEventQueue, never()).queueMessage(sharedR.string.general_changes_saved)
    }

    @Test
    fun `test that isContentDirty returns true after chunk disposed with edits`() = runTest {
        val lines = (1..100).map { "line$it" }
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "edited") }
        underTest.disposeChunkState(0)

        assertThat(underTest.isContentDirty()).isTrue()
    }

    @Test
    fun `test that shouldPopDestinationOnCleanEditExit is true when opened in Edit mode`() {
        initUnderTest(mode = TextEditorMode.Edit)
        assertThat(underTest.shouldPopDestinationOnCleanEditExit()).isTrue()
    }

    @Test
    fun `test that shouldPopDestinationOnCleanEditExit is false when opened in View mode`() {
        initUnderTest(mode = TextEditorMode.View)
        assertThat(underTest.shouldPopDestinationOnCleanEditExit()).isFalse()
    }

    @Test
    fun `test that getText failure triggers errorEvent and clears loading`() = runTest {
        doReturn(flow<List<String>> { throw RuntimeException("load failed") }.asTextContent())
            .whenever(getTextContentForTextEditorUseCase).invoke(any<Long>(), anyOrNull(), any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.errorEvent).isEqualTo(triggered)
        assertThat(underTest.uiState.value.isLoading).isFalse()
        assertThat(underTest.uiState.value.errorMessageRes).isNull()
        assertThat(underTest.uiState.value.isNoInternetError).isFalse()
    }

    @Test
    fun `test that getText failure does not show the message of an IOException`() = runTest {
        doReturn(flow<List<String>> { throw IOException("Streaming server did not serve http://127.0.0.1:4443/x") }.asTextContent())
            .whenever(getTextContentForTextEditorUseCase).invoke(any<Long>(), anyOrNull(), any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.errorEvent).isEqualTo(triggered)
        assertThat(underTest.uiState.value.errorMessageRes).isNull()
    }

    @Test
    fun `test that getText failure does not show the message of a MegaException`() = runTest {
        doReturn(flow<List<String>> { throw MegaException(-12, "Already exists") }.asTextContent())
            .whenever(getTextContentForTextEditorUseCase).invoke(any<Long>(), anyOrNull(), any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.errorEvent).isEqualTo(triggered)
        assertThat(underTest.uiState.value.isLoading).isFalse()
        assertThat(underTest.uiState.value.errorMessageRes).isNull()
    }

    @Test
    fun `test that offline at start with no localPath sets isNoInternetError without invoking use case`() =
        runTest {
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, localPath = null)
            advanceUntilIdle()
            val state = underTest.uiState.value
            assertThat(state.errorEvent).isEqualTo(triggered)
            assertThat(state.isLoading).isFalse()
            assertThat(state.isNoInternetError).isTrue()
            verify(getTextContentForTextEditorUseCase, never())
                .invoke(any<Long>(), anyOrNull(), any())
        }

    @Test
    fun `test that offline at start with localPath proceeds with load`() = runTest {
        whenever(isConnectedToInternetUseCase()).thenReturn(false)
        doReturn(flowOf(listOf("local content")).asTextContent())
            .whenever(getTextContentForTextEditorUseCase)
            .invoke(any<Long>(), anyOrNull(), any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, localPath = "/some/local.txt")
        advanceUntilIdle()
        val state = underTest.uiState.value
        assertThat(state.errorEvent).isEqualTo(consumed)
        assertThat(state.isLoading).isFalse()
        assertThat(state.isNoInternetError).isFalse()
    }

    @Test
    fun `test that connectivity drop during load cancels load and sets isNoInternetError`() =
        runTest {
            val connectivity = MutableStateFlow(true)
            whenever(monitorConnectivityUseCase()).thenReturn(connectivity)
            val hangingFlow = flow<List<String>> { awaitCancellation() }
            doReturn(hangingFlow.asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isLoading).isTrue()

            connectivity.value = false
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.errorEvent).isEqualTo(triggered)
            assertThat(state.isLoading).isFalse()
            assertThat(state.isNoInternetError).isTrue()
        }

    @Test
    fun `test that connectivity drop during load does not error when reading a local file`() =
        runTest {
            val connectivity = MutableStateFlow(true)
            whenever(monitorConnectivityUseCase()).thenReturn(connectivity)
            val hangingFlow = flow<List<String>> { awaitCancellation() }
            doReturn(hangingFlow.asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(
                nodeHandle = -1L,
                mode = TextEditorMode.View,
                localPath = "/data/user/0/app/files/MEGA Offline/file.txt",
            )
            advanceUntilIdle()
            assertThat(underTest.uiState.value.isLoading).isTrue()

            connectivity.value = false
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.isNoInternetError).isFalse()
            assertThat(state.isLoading).isTrue()
        }

    @Test
    fun `test that connectivity drop after load does not trigger error`() = runTest {
        val connectivity = MutableStateFlow(true)
        whenever(monitorConnectivityUseCase()).thenReturn(connectivity)
        doReturn(flowOf(listOf("hello")).asTextContent())
            .whenever(getTextContentForTextEditorUseCase)
            .invoke(any<Long>(), anyOrNull(), any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isLoading).isFalse()

        connectivity.value = false
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.errorEvent).isEqualTo(consumed)
        assertThat(state.isNoInternetError).isFalse()
    }

    @Test
    fun `test that load completes when offline with localPath and connectivity emits false twice at start`() =
        runTest {
            whenever(isConnectedToInternetUseCase()).thenReturn(false)
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false, false))
            val slowLocalRead = flow {
                delay(100)
                emit(listOf("local content"))
            }
            doReturn(slowLocalRead.asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, localPath = "/some/local.txt")
            advanceUntilIdle()
            val state = underTest.uiState.value
            assertThat(state.isNoInternetError).isFalse()
            assertThat(state.errorEvent).isEqualTo(consumed)
            assertThat(state.isLoading).isFalse()
        }

    @Test
    fun `test that connectivity drop during load does not cancel load when localPath is set`() =
        runTest {
            val connectivity = MutableStateFlow(true)
            whenever(monitorConnectivityUseCase()).thenReturn(connectivity)
            val slowLocalRead = flow {
                delay(100)
                emit(listOf("local content"))
            }
            doReturn(slowLocalRead.asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, localPath = "/some/local.txt")
            assertThat(underTest.uiState.value.isLoading).isTrue()

            connectivity.value = false
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.isNoInternetError).isFalse()
            assertThat(state.errorEvent).isEqualTo(consumed)
            assertThat(state.isLoading).isFalse()
        }

    @Test
    fun `test that isLoading is false when content flow completes without chunks in View mode`() =
        runTest {
            doReturn(emptyFlow<List<String>>().asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, localPath = "/some/empty.txt")
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.isLoading).isFalse()
            assertThat(state.errorEvent).isEqualTo(consumed)
            assertThat(state.totalLineCount).isEqualTo(0)
            assertThat(state.isFullyLoaded).isTrue()
        }

    @Test
    fun `test that remote load continues when connectivity emits duplicate false values at start`() =
        runTest {
            whenever(monitorConnectivityUseCase()).thenReturn(flowOf(false, false))
            val hangingFlow = flow<List<String>> { awaitCancellation() }
            doReturn(hangingFlow.asTextContent())
                .whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()
            val state = underTest.uiState.value
            assertThat(state.isNoInternetError).isFalse()
            assertThat(state.isLoading).isTrue()
        }

    @Test
    fun `test that setEditMode updates uiState to edit mode`() {
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.View,
            fileName = "a.txt",
        )
        underTest.setEditMode()

        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(TextEditorMode.Edit)
    }

    @Test
    fun `test that setEditMode is ignored while the file is still loading`() = runTest {
        doReturn(
            flow {
                emit(listOf("first line"))
                awaitCancellation()
            }.asTextContent(),
        ).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        underTest.setEditMode()

        assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.View)
    }

    @Test
    fun `test that setEditMode creates chunks from loaded content`() = runTest {
        // Use lines long enough so total chars exceed CHUNK_MAX_CHARS per chunk
        val lineContent = "x".repeat(100)
        val totalLines = 2000
        val allLines = (1..totalLines).map { "$lineContent$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        underTest.setEditMode()

        assertThat(underTest.getChunkCount()).isGreaterThan(1)
        val chunk0State = underTest.getOrCreateChunkState(0)
        val chunk0Text = chunk0State.text.toString()
        assertThat(chunk0Text.split("\n").first()).isEqualTo("${lineContent}1")
    }

    @Test
    fun `test that setViewMode updates uiState to view mode`() {
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.Edit,
            fileName = "a.txt",
        )
        underTest.setViewMode()

        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(TextEditorMode.View)
    }

    @Test
    fun `test that setViewMode without edits switches directly to View`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.setViewMode()

        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(TextEditorMode.View)
        assertThat(state.isRestoringContent).isFalse()
    }

    @Test
    fun `test that onBottomBarAction Edit sets mode to Edit`() {
        initUnderTest(
            nodeHandle = 1L,
            mode = TextEditorMode.View,
            fileName = "a.txt",
        )
        underTest.onBottomBarAction(TextEditorBottomBarAction.Edit)

        assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.Edit)
    }

    @Test
    fun `test that onBottomBarAction Download emits StartDownloadNode transferEvent when node exists`() = runTest {
        val node = mock<TypedNode>()
        runBlocking { whenever(getNodeByIdUseCase(NodeId(42L))).thenReturn(node) }
        initUnderTest(nodeHandle = 42L, mode = TextEditorMode.View)
        advanceUntilIdle()

        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        advanceUntilIdle()

        val event = underTest.uiState.value.transferEvent
        check(event is StateEventWithContentTriggered<*>)
        val content = event.content
        assertThat(content).isInstanceOf(TransferTriggerEvent.StartDownloadNode::class.java)
        assertThat((content as TransferTriggerEvent.StartDownloadNode).nodes).containsExactly(node)
    }

    @Test
    fun `test that onBottomBarAction GetLink triggers ManageLink node effect`() {
        initUnderTest(nodeHandle = 99L, mode = TextEditorMode.View)
        underTest.onBottomBarAction(TextEditorBottomBarAction.GetLink)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(TextEditorNodeEffect.ManageLink(99L))
    }

    @Test
    fun `test that onBottomBarAction Share triggers Share node effect`() {
        initUnderTest(nodeHandle = 7L, mode = TextEditorMode.View, fileName = "a.txt")
        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(
            TextEditorNodeEffect.Share(
                nodeHandle = 7L,
                localPath = null,
                fileName = "a.txt",
            ),
        )
    }

    @Test
    fun `test that onBottomBarAction SendToChat triggers SendToChat node effect`() = runTest {
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()
        underTest.onBottomBarAction(TextEditorBottomBarAction.SendToChat)
        val ev = underTest.uiState.value.nodeEffectEvent
        check(ev is StateEventWithContentTriggered<*>)
        assertThat(ev.content).isEqualTo(TextEditorNodeEffect.SendToChat(1L))
    }

    @Test
    fun `test that View mode loads bottomBarActions from node and access and updates uiState`() = runTest {
        val node = mock<TypedNode>()
        whenever(node.exportedData).thenReturn(mock())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(node)
            whenever(getNodeAccessUseCase(any())).thenReturn(AccessPermission.OWNER)
        }
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, showShare = false)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.bottomBarActions)
            .containsExactly(TextEditorBottomBarAction.Download, TextEditorBottomBarAction.Edit)
    }

    @Test
    fun `test that View mode hides Edit action when node is in backups`() = runTest {
        val node = mock<TypedNode>()
        whenever(node.exportedData).thenReturn(mock())
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(node)
            whenever(getNodeAccessUseCase(any())).thenReturn(AccessPermission.OWNER)
            whenever(isNodeInBackupsUseCase(any())).thenReturn(true)
        }
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, showShare = false)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.bottomBarActions)
            .doesNotContain(TextEditorBottomBarAction.Edit)
    }

    @Test
    fun `test that gradual load updates totalLineCount`() = runTest {
        val chunk1 = (1..500).map { "line$it" }
        val chunk2 = (501..1000).map { "line$it" }
        doReturn(flowOf(chunk1, chunk2).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.totalLineCount).isEqualTo(1000)
        assertThat(state.isFullyLoaded).isTrue()
    }

    @Test
    fun `test that getChunkText returns correct lines for chunk index`() = runTest {
        val lineContent = "x".repeat(100)
        val totalLines = 1000
        val allLines = (1..totalLines).map { "$lineContent$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        val chunkCount = underTest.getChunkCount()
        assertThat(chunkCount).isGreaterThan(1)

        val chunk0 = underTest.getChunkText(0)
        val chunk0Lines = chunk0.split("\n")
        assertThat(chunk0Lines.first()).isEqualTo("${lineContent}1")

        val lastChunk = underTest.getChunkText(chunkCount - 1)
        val lastChunkLines = lastChunk.split("\n")
        assertThat(lastChunkLines.last()).isEqualTo("$lineContent$totalLines")
    }

    @Test
    fun `test that getChunkText returns empty for out of range index`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        assertThat(underTest.getChunkText(999)).isEmpty()
    }

    @Test
    fun `test that disposeChunkState flushes edits back to chunk data`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "EDITED\nline2") }
        underTest.disposeChunkState(0)

        val newState = underTest.getOrCreateChunkState(0)
        assertThat(newState.text.toString()).startsWith("EDITED")
    }

    @Test
    fun `test that disposeChunkState preserves cursor position on recreation`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { selection = TextRange(5) }
        underTest.disposeChunkState(0)

        val newState = underTest.getOrCreateChunkState(0)
        assertThat(newState.selection.start).isEqualTo(5)
        assertThat(newState.selection.end).isEqualTo(5)
    }

    @Test
    fun `test that disposeChunkState sets restoreFocusChunkIndex for focused chunk`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.getOrCreateChunkState(0)
        underTest.disposeChunkState(0)

        assertThat(underTest.uiState.value.restoreFocusChunkIndex).isEqualTo(0)
    }

    @Test
    fun `test that disposeChunkState does not set restoreFocusChunkIndex for non-focused chunk`() = runTest {
        val allLines = (1..500).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.setFocusedEditChunk(0)
        underTest.getOrCreateChunkState(1)
        underTest.disposeChunkState(1)

        assertThat(underTest.uiState.value.restoreFocusChunkIndex).isNull()
    }

    @Test
    fun `test that consumeRestoreFocusChunkIndex clears the value`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.getOrCreateChunkState(0)
        underTest.disposeChunkState(0)
        assertThat(underTest.uiState.value.restoreFocusChunkIndex).isEqualTo(0)

        underTest.consumeRestoreFocusChunkIndex()
        assertThat(underTest.uiState.value.restoreFocusChunkIndex).isNull()
    }

    @Test
    fun `test that requestShowDiscardDialog sets showDiscardDialog to true`() {
        initUnderTest(mode = TextEditorMode.Edit)
        underTest.requestShowDiscardDialog()
        assertThat(underTest.uiState.value.showDiscardDialog).isTrue()
    }

    @Test
    fun `test that dismissDiscardDialog sets showDiscardDialog to false`() {
        initUnderTest(mode = TextEditorMode.Edit)
        underTest.requestShowDiscardDialog()
        underTest.dismissDiscardDialog()
        assertThat(underTest.uiState.value.showDiscardDialog).isFalse()
    }

    @Test
    fun `test that confirmDiscard restores content and switches to View mode`() = runTest {
        val lines = listOf("line1", "line2", "line3")
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.confirmDiscard()
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.mode).isEqualTo(TextEditorMode.View)
        assertThat(state.isRestoringContent).isFalse()
        assertThat(state.showDiscardDialog).isFalse()
        assertThat(underTest.getChunkText(0)).isEqualTo(lines.joinToString("\n"))
    }

    @Test
    fun `test that setViewMode with discardChanges sets isRestoringContent to true during restore`() =
        runTest {
            val lines = listOf("line1", "line2")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            initUnderTest(
                nodeHandle = 1L,
                mode = TextEditorMode.Edit,
                defaultDispatcher = StandardTestDispatcher(testScheduler),
            )
            advanceUntilIdle()

            underTest.requestShowDiscardDialog()
            assertThat(underTest.uiState.value.showDiscardDialog).isTrue()

            underTest.setViewMode(discardChanges = true)
            assertThat(underTest.uiState.value.isRestoringContent).isTrue()

            advanceUntilIdle()
            assertThat(underTest.uiState.value.isRestoringContent).isFalse()
        }

    @Test
    fun `test that saveFile flushes edits and saves full content`() = runTest {
        val allLines = (1..100).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val saveResult = TextEditorSaveResult.UploadRequired(
            tempPath = "/tmp/test.txt",
            parentHandle = 1L,
            isEditMode = true,
            fromHome = false,
        )
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(saveResult)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, 5, "EDITED") }
        underTest.saveFile()
        advanceUntilIdle()

        val textCaptor = argumentCaptor<String>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            any(), textCaptor.capture(), any(), any(), any(), any(),
        )
        val savedLines = textCaptor.firstValue.split("\n")
        assertThat(savedLines.first()).startsWith("EDITED")
        assertThat(savedLines).hasSize(100)
        assertThat(savedLines.last()).isEqualTo("line100")
    }

    @Test
    fun `test that saveFile in Create mode saves content as-is`() = runTest {
        val saveResult = TextEditorSaveResult.UploadRequired(
            tempPath = "/tmp/new.txt",
            parentHandle = 1L,
            isEditMode = false,
            fromHome = false,
        )
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(saveResult)
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Create)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "brand new content") }
        underTest.saveFile()
        advanceUntilIdle()

        val textCaptor = argumentCaptor<String>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            any(), textCaptor.capture(), any(), any(), any(), any(),
        )
        assertThat(textCaptor.firstValue).isEqualTo("brand new content")
    }

    @Test
    fun `test that saveFile saves when started in View mode and switched to Edit mode`() =
        runTest {
            doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            val saveResult = TextEditorSaveResult.UploadRequired(
                tempPath = "/tmp/edited.txt",
                parentHandle = 1L,
                isEditMode = true,
                fromHome = false,
            )
            whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
                .thenReturn(saveResult)

            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()
            underTest.setEditMode()
            underTest.saveFile()
            advanceUntilIdle()

            verify(saveTextContentForTextEditorUseCase).invoke(
                any(), any(), any(), any(), any(), any(),
            )
        }

    @Test
    fun `test that saveFile sets closeEvent to triggered and mode to View on success`() =
        runTest {
            doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            val saveResult = TextEditorSaveResult.UploadRequired(
                tempPath = "/tmp/test.txt",
                parentHandle = 1L,
                isEditMode = true,
                fromHome = false,
            )
            whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
                .thenReturn(saveResult)

            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
            advanceUntilIdle()

            underTest.saveFile()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.closeEvent).isEqualTo(triggered)
            assertThat(state.mode).isEqualTo(TextEditorMode.View)
        }

    @Test
    fun `test that saveFile in Edit mode queues global snackbar message`() =
        runTest {
            doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            val saveResult = TextEditorSaveResult.UploadRequired(
                tempPath = "/tmp/test.txt",
                parentHandle = 1L,
                isEditMode = true,
                fromHome = false,
            )
            whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
                .thenReturn(saveResult)

            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
            advanceUntilIdle()

            underTest.saveFile()
            advanceUntilIdle()

            verify(snackbarEventQueue).queueMessage(
                sharedR.string.general_changes_saved
            )
        }

    @Test
    fun `test that saveFile failure reports through a snackbar and keeps the document`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenThrow(RuntimeException("disk full"))

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.saveFile()
        advanceUntilIdle()

        verify(snackbarEventQueue)
            .queueMessage(sharedR.string.general_request_failed_message)
        assertThat(underTest.uiState.value.errorEvent).isEqualTo(consumed)
        assertThat(underTest.uiState.value.isSaving).isFalse()
    }

    /** Holds the save use case until [release] completes, so that a test sees the save in progress. */
    private suspend fun stubSaveWaitingFor(release: CompletableDeferred<Unit>) {
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .doSuspendableAnswer {
                release.await()
                TextEditorSaveResult.UploadRequired(
                    tempPath = "/tmp/report.csv",
                    parentHandle = 1L,
                    isEditMode = true,
                    fromHome = false,
                )
            }
    }

    @Test
    fun `test that saveFile sets isSaving until the save completes`() = runTest {
        val release = CompletableDeferred<Unit>()
        stubSaveWaitingFor(release)
        openCsvInEdit("a,b", "1,2").type(CellRef(1, 0), "9")

        underTest.saveFile()
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isSaving).isTrue()

        release.complete(Unit)
        advanceUntilIdle()
        assertThat(underTest.uiState.value.isSaving).isFalse()
    }

    @Test
    fun `test that saveFile is ignored while a save runs`() = runTest {
        val release = CompletableDeferred<Unit>()
        stubSaveWaitingFor(release)
        openCsvInEdit("a,b", "1,2").type(CellRef(1, 0), "9")

        underTest.saveFile()
        advanceUntilIdle()
        underTest.saveFile()
        release.complete(Unit)
        advanceUntilIdle()

        verify(saveTextContentForTextEditorUseCase).invoke(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `test that setCsvTableMode is ignored while a save runs`() = runTest {
        val release = CompletableDeferred<Unit>()
        stubSaveWaitingFor(release)
        openCsvInEdit("a,b", "1,2")

        underTest.saveFile()
        advanceUntilIdle()
        underTest.setCsvTableMode(isTable = false)

        val format = underTest.uiState.value.formatState as FormatState.Csv
        assertThat(format.editMode).isEqualTo(CsvEditMode.Table)
        release.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun `test that retryLoad is a no-op in Create mode`() = runTest {
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Create)
        advanceUntilIdle()

        underTest.retryLoad()
        advanceUntilIdle()

        verify(getTextContentForTextEditorUseCase, never())
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
    }

    /**
     * The first load emits a chunk before failing, so a reload that appended instead of replacing
     * would leave 3 lines rather than the 2 the second load returns.
     */
    @Test
    fun `test that retryLoad replaces the partially loaded content when the first load failed`() =
        runTest {
            doReturn(
                flow {
                    emit(listOf("stale line"))
                    throw IOException("stream died")
                }.asTextContent(),
                flowOf(listOf("fresh line 1", "fresh line 2")).asTextContent(),
            ).whenever(getTextContentForTextEditorUseCase)
                .invoke(any<Long>(), anyOrNull(), any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()
            assertThat(underTest.uiState.value.errorEvent).isEqualTo(triggered)

            underTest.retryLoad()
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.errorEvent).isEqualTo(consumed)
            assertThat(state.isLoading).isFalse()
            assertThat(state.totalLineCount).isEqualTo(2)
        }

    @Test
    fun `test that saveFile is no-op when mode is View`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        val before = underTest.uiState.value
        underTest.saveFile()
        advanceUntilIdle()
        assertThat(underTest.uiState.value).isEqualTo(before)
    }

    @Test
    fun `test that getChunkStartLine returns 1 for first chunk`() = runTest {
        val allLines = (1..400).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        assertThat(underTest.getChunkStartLine(0)).isEqualTo(1)
    }

    @Test
    fun `test that getChunkStartLine returns correct offset for second chunk`() = runTest {
        val lineContent = "x".repeat(100)
        val totalLines = 1000
        val allLines = (1..totalLines).map { "$lineContent$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        assertThat(underTest.getChunkCount()).isGreaterThan(1)
        // Second chunk starts after all lines in the first chunk
        val chunk0LineCount = underTest.getChunkText(0).split("\n").size
        assertThat(underTest.getChunkStartLine(1)).isEqualTo(chunk0LineCount + 1)
    }

    @Test
    fun `test that setFocusedEditChunk updates focusedEditChunk in uiState`() = runTest {
        val allLines = (1..400).map { "line$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        underTest.setFocusedEditChunk(1)
        assertThat(underTest.uiState.value.focusedEditChunk).isEqualTo(1)
    }

    @Test
    fun `test that consumeTransferEvent resets transfer event`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val saveResult = TextEditorSaveResult.UploadRequired(
            tempPath = "/tmp/test.txt",
            parentHandle = 1L,
            isEditMode = true,
            fromHome = false,
        )
        whenever(saveTextContentForTextEditorUseCase(any(), any(), any(), any(), any(), any()))
            .thenReturn(saveResult)

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()
        underTest.saveFile()
        advanceUntilIdle()

        underTest.consumeTransferEvent()
        assertThat(underTest.uiState.value.transferEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that consumeNodeEffectEvent resets node effect`() {
        initUnderTest(nodeHandle = 2L)
        underTest.onBottomBarAction(TextEditorBottomBarAction.GetLink)
        check(underTest.uiState.value.nodeEffectEvent is StateEventWithContentTriggered<*>)
        underTest.consumeNodeEffectEvent()
        assertThat(underTest.uiState.value.nodeEffectEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onBottomBarAction Share emits resolvedPublicLink when exportNodeUseCase returns a link`() =
        runTest {
            val publicLink = "https://mega.nz/file/abc123"
            runBlocking {
                whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(null)
                whenever(exportNodeUseCase(any(), anyOrNull(), any())).thenReturn(publicLink)
            }
            initUnderTest(nodeHandle = 5L, fileName = "doc.txt")
            advanceUntilIdle()

            underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
            advanceUntilIdle()

            val ev = underTest.uiState.value.nodeEffectEvent
            check(ev is StateEventWithContentTriggered<*>)
            assertThat(ev.content).isEqualTo(
                TextEditorNodeEffect.Share(
                    nodeHandle = 5L,
                    localPath = null,
                    fileName = "doc.txt",
                    resolvedPublicLink = publicLink,
                ),
            )
        }

    @Test
    fun `test that onBottomBarAction Share uses existing public link from node when already exported`() =
        runTest {
            val existingLink = "https://mega.nz/file/existing"
            val node = mock<TypedNode>()
            whenever(node.exportedData).thenReturn(ExportedData(publicLink = existingLink, publicLinkCreationTime = 0L))
            runBlocking { whenever(getNodeByIdUseCase(NodeId(7L))).thenReturn(node) }
            initUnderTest(nodeHandle = 7L, fileName = "report.pdf")
            advanceUntilIdle()

            underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
            advanceUntilIdle()

            val ev = underTest.uiState.value.nodeEffectEvent
            check(ev is StateEventWithContentTriggered<*>)
            assertThat(ev.content).isEqualTo(
                TextEditorNodeEffect.Share(
                    nodeHandle = 7L,
                    localPath = null,
                    fileName = "report.pdf",
                    resolvedPublicLink = existingLink,
                ),
            )
        }

    @Test
    fun `test that onBottomBarAction Share triggers shareErrorEvent when exportNodeUseCase throws`() =
        runTest {
            runBlocking {
                whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
                whenever(exportNodeUseCase(any(), anyOrNull(), any())).thenThrow(RuntimeException("export failed"))
            }
            initUnderTest(nodeHandle = 5L)
            advanceUntilIdle()

            underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.shareErrorEvent).isEqualTo(triggered)
        }

    // region one-shot action guard
    @Test
    fun `test that onBottomBarAction Share ignores taps while export is in flight`() = runTest {
        val exportGate = CompletableDeferred<String>()
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(null)
        }
        wheneverBlocking { exportNodeUseCase(any(), anyOrNull(), any()) }
            .doSuspendableAnswer { exportGate.await() }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")

        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        runCurrent()
        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        runCurrent()

        verify(exportNodeUseCase, times(1)).invoke(any(), anyOrNull(), any())

        exportGate.complete("https://mega.nz/file/abc123")
        advanceUntilIdle()
        underTest.onScreenResumed()

        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        runCurrent()
        verify(exportNodeUseCase, times(2)).invoke(any(), anyOrNull(), any())
    }

    @Test
    fun `test that onBottomBarAction Share can be retried after export fails`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(null)
            whenever(exportNodeUseCase(any(), anyOrNull(), any()))
                .thenThrow(RuntimeException("export failed"))
        }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")

        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        advanceUntilIdle()
        underTest.consumeShareErrorEvent()

        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        advanceUntilIdle()

        verify(exportNodeUseCase, times(2)).invoke(any(), anyOrNull(), any())
    }

    @Test
    fun `test that a repeated one-shot action is ignored until the editor resumes`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(mock<TypedFileNode>())
        }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")

        // Consuming the event only means the launch was requested, so the guard has to survive it
        // and be released by the resume that follows the external Activity closing.
        fun assertIgnoredUntilResumed(
            action: TextEditorBottomBarAction,
            expectedContent: TextEditorNodeEffect,
        ) {
            underTest.onBottomBarAction(action)
            runCurrent()
            val event = underTest.uiState.value.nodeEffectEvent
            check(event is StateEventWithContentTriggered<*>) { "$action emitted nothing" }
            assertThat(event.content).isEqualTo(expectedContent)
            underTest.consumeNodeEffectEvent()

            underTest.onBottomBarAction(action)
            runCurrent()
            assertThat(underTest.uiState.value.nodeEffectEvent).isEqualTo(consumed())

            underTest.onScreenResumed()
        }

        assertIgnoredUntilResumed(
            TextEditorBottomBarAction.GetLink,
            TextEditorNodeEffect.ManageLink(5L),
        )
        assertIgnoredUntilResumed(
            TextEditorBottomBarAction.SendToChat,
            TextEditorNodeEffect.SendToChat(5L),
        )
    }

    @Test
    fun `test that onBottomBarAction Download is ignored within the cooldown window`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(mock<TypedFileNode>())
        }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")
        advanceUntilIdle()
        val firstNode = mock<TypedFileNode>()
        val secondNode = mock<TypedFileNode>()
        reset(getNodeByIdUseCase)
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(firstNode, secondNode)
        }

        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        runCurrent()
        assertThat(triggeredTransferContent()).isEqualTo(
            TransferTriggerEvent.StartDownloadNode(
                nodes = listOf(firstNode),
                withStartMessage = true,
            )
        )
        // Consuming the event does not lift the cooldown, the transfer is already on its way.
        underTest.consumeTransferEvent()
        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        runCurrent()

        verify(getNodeByIdUseCase, times(1)).invoke(NodeId(5L))

        advanceTimeBy(DOWNLOAD_COOLDOWN_MS + 1)
        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        runCurrent()

        assertThat(triggeredTransferContent()).isEqualTo(
            TransferTriggerEvent.StartDownloadNode(
                nodes = listOf(secondNode),
                withStartMessage = true,
            )
        )
    }

    @Test
    fun `test that onBottomBarAction Download does not block a following GetLink`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(mock<TypedFileNode>())
        }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")

        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        runCurrent()
        underTest.onBottomBarAction(TextEditorBottomBarAction.GetLink)
        runCurrent()

        val event = underTest.uiState.value.nodeEffectEvent
        check(event is StateEventWithContentTriggered<*>)
        assertThat(event.content).isEqualTo(TextEditorNodeEffect.ManageLink(5L))
    }

    @Test
    fun `test that a different one-shot action is ignored while an event is pending`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(NodeId(5L))).thenReturn(mock<TypedFileNode>())
        }
        initUnderTest(nodeHandle = 5L, fileName = "doc.txt")

        underTest.onBottomBarAction(TextEditorBottomBarAction.GetLink)
        underTest.onBottomBarAction(TextEditorBottomBarAction.SendToChat)
        runCurrent()

        val event = underTest.uiState.value.nodeEffectEvent
        check(event is StateEventWithContentTriggered<*>)
        assertThat(event.content)
            .isEqualTo(TextEditorNodeEffect.ManageLink(5L))
    }

    private fun triggeredTransferContent(): TransferTriggerEvent {
        val event = underTest.uiState.value.transferEvent
        check(event is StateEventWithContentTriggered<TransferTriggerEvent>) {
            "no transfer event was emitted"
        }
        return event.content
    }

    // endregion one-shot action guard

    @Test
    fun `test that GetLink and SendToChat are no-op when node handle is invalid`() {
        initUnderTest(nodeHandle = -1L)
        underTest.onBottomBarAction(TextEditorBottomBarAction.GetLink)
        assertThat(underTest.uiState.value.nodeEffectEvent).isEqualTo(consumed())
        underTest.onBottomBarAction(TextEditorBottomBarAction.SendToChat)
        assertThat(underTest.uiState.value.nodeEffectEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onBottomBarAction Download is no-op when node handle is invalid`() {
        initUnderTest(nodeHandle = -1L)
        underTest.onBottomBarAction(TextEditorBottomBarAction.Download)
        assertThat(underTest.uiState.value.transferEvent).isEqualTo(consumed())
    }

    @Test
    fun `test that onBottomBarAction Share is no-op when node handle is invalid`() {
        initUnderTest(nodeHandle = -1L)
        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        assertThat(underTest.uiState.value.nodeEffectEvent).isEqualTo(consumed())
        assertThat(underTest.uiState.value.shareErrorEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that consumeShareErrorEvent resets shareErrorEvent`() = runTest {
        runBlocking {
            whenever(getNodeByIdUseCase(any(), any())).thenReturn(null)
            whenever(exportNodeUseCase(any(), anyOrNull(), any())).thenThrow(RuntimeException())
        }
        initUnderTest(nodeHandle = 5L)
        advanceUntilIdle()

        underTest.onBottomBarAction(TextEditorBottomBarAction.Share)
        advanceUntilIdle()
        check(underTest.uiState.value.shareErrorEvent == triggered)

        underTest.consumeShareErrorEvent()
        assertThat(underTest.uiState.value.shareErrorEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that attachNodesToChat passes combined chatIds from user handles and direct chatIds`() =
        runTest {
            val chatIdFromHandle1 = 100L
            val chatIdFromHandle2 = 200L
            whenever(get1On1ChatIdUseCase(10L)).thenReturn(chatIdFromHandle1)
            whenever(get1On1ChatIdUseCase(20L)).thenReturn(chatIdFromHandle2)
            initUnderTest(nodeHandle = 5L)

            val result = SendToChatResult(
                nodeIds = longArrayOf(5L),
                chatIds = longArrayOf(300L),
                userHandles = longArrayOf(10L, 20L),
            )
            underTest.attachNodesToChat(result)
            advanceUntilIdle()

            val chatIdsCaptor = argumentCaptor<List<Long>>()
            verify(attachMultipleNodesUseCase).invoke(any(), chatIdsCaptor.capture())
            assertThat(chatIdsCaptor.firstValue).containsExactly(100L, 200L, 300L)
        }

    @Test
    fun `test that attachNodesToChat skips user handles that fail to resolve`() = runTest {
        whenever(get1On1ChatIdUseCase(10L)).thenReturn(100L)
        whenever(get1On1ChatIdUseCase(20L)).thenThrow(RuntimeException("resolve failed"))
        initUnderTest(nodeHandle = 5L)

        val result = SendToChatResult(
            nodeIds = longArrayOf(5L),
            chatIds = longArrayOf(),
            userHandles = longArrayOf(10L, 20L),
        )
        underTest.attachNodesToChat(result)
        advanceUntilIdle()

        val chatIdsCaptor = argumentCaptor<List<Long>>()
        verify(attachMultipleNodesUseCase).invoke(any(), chatIdsCaptor.capture())
        assertThat(chatIdsCaptor.firstValue).containsExactly(100L)
    }

    @Test
    fun `test that attachNodesToChat emits sendToChatErrorEvent when attachMultipleNodesUseCase throws`() =
        runTest {
            whenever(get1On1ChatIdUseCase(any())).thenReturn(100L)
            whenever(attachMultipleNodesUseCase(any(), any()))
                .thenThrow(RuntimeException("attach failed"))
            initUnderTest(nodeHandle = 5L)

            val result = SendToChatResult(
                nodeIds = longArrayOf(5L),
                chatIds = longArrayOf(),
                userHandles = longArrayOf(10L),
            )
            underTest.attachNodesToChat(result)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.sendToChatErrorEvent).isEqualTo(triggered)
        }

    @Test
    fun `test that consumeSendToChatErrorEvent resets sendToChatErrorEvent`() = runTest {
        whenever(get1On1ChatIdUseCase(any())).thenReturn(100L)
        whenever(attachMultipleNodesUseCase(any(), any()))
            .thenThrow(RuntimeException("attach failed"))
        initUnderTest(nodeHandle = 5L)

        val result = SendToChatResult(
            nodeIds = longArrayOf(5L),
            chatIds = longArrayOf(),
            userHandles = longArrayOf(10L),
        )
        underTest.attachNodesToChat(result)
        advanceUntilIdle()
        check(underTest.uiState.value.sendToChatErrorEvent == triggered)

        underTest.consumeSendToChatErrorEvent()
        assertThat(underTest.uiState.value.sendToChatErrorEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that getChunkCount returns correct count in View mode`() = runTest {
        val lineContent = "x".repeat(100)
        val totalLines = 2000
        val allLines = (1..totalLines).map { "$lineContent$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        assertThat(underTest.getChunkCount()).isGreaterThan(1)
    }

    @Test
    fun `test that getChunkCount returns 1 for Create mode with empty content`() {
        initUnderTest(mode = TextEditorMode.Create)
        assertThat(underTest.getChunkCount()).isEqualTo(1)
    }

    @Test
    fun `test that getChunkCount returns correct count in Edit mode`() = runTest {
        val lineContent = "x".repeat(100)
        val totalLines = 2000
        val allLines = (1..totalLines).map { "$lineContent$it" }
        doReturn(flowOf(allLines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        underTest.setEditMode()
        assertThat(underTest.getChunkCount()).isGreaterThan(1)
    }

    @Test
    fun `test that handleClose emits closeEvent when Create mode has no edits`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.getOrCreateChunkState(0)

        underTest.handleClose()

        assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that handleClose shows discard dialog when Create mode has edits`() {
        initUnderTest(mode = TextEditorMode.Create)
        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "edited") }

        underTest.handleClose()

        assertThat(underTest.uiState.value.showDiscardDialog).isTrue()
        assertThat(underTest.uiState.value.closeEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that handleClose emits closeEvent when Edit mode opened as Edit has no edits`() =
        runTest {
            val lines = listOf("line1")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
            advanceUntilIdle()

            underTest.handleClose()

            assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)
        }

    @Test
    fun `test that handleClose switches to View mode when Edit mode opened as View has no edits`() =
        runTest {
            val lines = listOf("line1")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()

            underTest.setEditMode()
            underTest.handleClose()

            assertThat(underTest.uiState.value.mode).isEqualTo(TextEditorMode.View)
            assertThat(underTest.uiState.value.closeEvent).isEqualTo(consumed)
        }

    @Test
    fun `test that closing a read-through text file removes it from CWLO and does not save scroll state`() =
        runTest {
            val lines = listOf("line1")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            whenever(saveRecentlyUsedItemIfQualifiesUseCase(any(), any(), any(), any()))
                .thenReturn(false)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()

            // First visible chunk still near the top, but the bottom of the viewport has
            // reached the end of the file.
            underTest.updateScrollPosition(
                fraction = 0.1f,
                scrollOffset = 0,
                readThroughFraction = 0.95f,
            )
            underTest.handleClose()
            advanceUntilIdle()

            verify(saveRecentlyUsedItemIfQualifiesUseCase).invoke(
                nodeHandle = 1L,
                type = RecentlyUsedType.TextEditor,
                fileName = "",
                progress = 0.95f,
            )
            verify(saveTextEditorScrollUseCase, never()).invoke(any())
        }

    @Test
    fun `test that closing a not read-through text file saves scroll state`() =
        runTest {
            val lines = listOf("line1")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            whenever(saveRecentlyUsedItemIfQualifiesUseCase(any(), any(), any(), any()))
                .thenReturn(true)
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()

            underTest.updateScrollPosition(
                fraction = 0.5f,
                scrollOffset = 0,
                readThroughFraction = 0.5f,
            )
            underTest.handleClose()
            advanceUntilIdle()

            verify(saveRecentlyUsedItemIfQualifiesUseCase).invoke(
                nodeHandle = 1L,
                type = RecentlyUsedType.TextEditor,
                fileName = "",
                progress = 0.5f,
            )
            verify(saveTextEditorScrollUseCase).invoke(any())
        }

    @Test
    fun `test that closing does not persist Continue Where Left Off for an invalid node handle`() =
        runTest {
            val lines = listOf("line1")
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            initUnderTest(nodeHandle = -1L, mode = TextEditorMode.View)
            advanceUntilIdle()

            underTest.updateScrollPosition(
                fraction = 0.95f,
                scrollOffset = 0,
                readThroughFraction = 0.95f,
            )
            underTest.handleClose()
            advanceUntilIdle()

            verifyNoInteractions(saveRecentlyUsedItemIfQualifiesUseCase)
        }

    @Test
    fun `test that handleClose shows discard dialog when Edit mode has edits`() = runTest {
        val lines = (1..100).map { "line$it" }
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        val chunkState = underTest.getOrCreateChunkState(0)
        chunkState.edit { replace(0, length, "modified") }

        underTest.handleClose()

        assertThat(underTest.uiState.value.showDiscardDialog).isTrue()
        assertThat(underTest.uiState.value.closeEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that consumeCloseEvent resets closeEvent`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.getOrCreateChunkState(0)
        underTest.handleClose()
        assertThat(underTest.uiState.value.closeEvent).isEqualTo(triggered)

        underTest.consumeCloseEvent()
        assertThat(underTest.uiState.value.closeEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that saveRecentlyUsedItem is called after content loads`() = runTest {
        whenever(getTextContentForTextEditorUseCase(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any()))
            .thenReturn(flowOf(listOf("line1")).asTextContent())
        initUnderTest(nodeHandle = 42L, fileName = "test.txt")
        advanceUntilIdle()

        verify(saveRecentlyUsedItemUseCase).invoke(
            nodeHandle = 42L,
            type = RecentlyUsedType.TextEditor,
            fileName = "test.txt",
        )
    }

    @Test
    fun `test that saveRecentlyUsedItem is not called in Create mode`() = runTest {
        // In Create mode the node handle is the destination parent folder, not a real file (the
        // file does not exist until the upload completes), so recording here would add the parent
        // folder (e.g. "Cloud Drive") to the list. It must be skipped.
        initUnderTest(nodeHandle = 100L, mode = TextEditorMode.Create, fileName = "new.txt")
        underTest.getOrCreateChunkState(0)
        underTest.handleClose()
        advanceUntilIdle()

        verify(saveRecentlyUsedItemUseCase, never()).invoke(any(), any(), any())
        verify(saveRecentlyUsedItemIfQualifiesUseCase, never()).invoke(any(), any(), any(), any())
    }

    @Test
    fun `test that previous versions are removed from recently used when content loads`() = runTest {
        whenever(getTextContentForTextEditorUseCase(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any()))
            .thenReturn(flowOf(listOf("line1")).asTextContent())
        val currentVersion = mock<TypedFileNode> { on { id } doReturn NodeId(42L) }
        val previousVersion = mock<TypedFileNode> { on { id } doReturn NodeId(10L) }
        whenever(getNodeVersionsByHandleUseCase(NodeId(42L)))
            .thenReturn(listOf<UnTypedNode>(currentVersion, previousVersion))
        initUnderTest(nodeHandle = 42L, fileName = "test.txt")
        advanceUntilIdle()

        verify(removeRecentlyUsedItemUseCase).invoke(10L)
        verify(removeRecentlyUsedItemUseCase, never()).invoke(42L)
    }

    @Test
    fun `test that scroll state is restored after content loads when saved state exists`() = runTest {
        whenever(getTextContentForTextEditorUseCase(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any()))
            .thenReturn(flowOf((1..1000).map { "line $it" }).asTextContent())
        whenever(getTextEditorScrollUseCase(42L)).thenReturn(
            TextEditorScroll(
                nodeHandle = 42L,
                cursorPosition = 0,
                scrollFraction = 0.5f,
            )
        )
        initUnderTest(nodeHandle = 42L)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.restoreScrollIndex).isNotNull()
    }

    @Test
    fun `test that restoreScrollOffset is populated when saved state has non-zero cursorPosition`() =
        runTest {
            whenever(
                getTextContentForTextEditorUseCase(
                    nodeHandle = any(),
                    localPath = anyOrNull(),
                    chunkSizeLines = any()
                )
            ).thenReturn(flowOf((1..1000).map { "line $it" }).asTextContent())
            whenever(getTextEditorScrollUseCase(42L)).thenReturn(
                TextEditorScroll(
                    nodeHandle = 42L,
                    cursorPosition = 500,
                    scrollFraction = 0.5f,
                )
            )
            initUnderTest(nodeHandle = 42L)
            advanceUntilIdle()

            assertThat(underTest.uiState.value.restoreScrollOffset).isEqualTo(500)
        }

    @Test
    fun `test that restoreScrollIndex is null when no saved state exists`() = runTest {
        whenever(getTextContentForTextEditorUseCase(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any()))
            .thenReturn(flowOf(listOf("line1")).asTextContent())
        whenever(getTextEditorScrollUseCase(any())).thenReturn(null)
        initUnderTest(nodeHandle = 42L)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.restoreScrollIndex).isNull()
    }

    @Test
    fun `test that handleClose saves scroll state before closing`() = runTest {
        whenever(getTextContentForTextEditorUseCase(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any()))
            .thenReturn(flowOf(listOf("line1")).asTextContent())
        whenever(saveRecentlyUsedItemIfQualifiesUseCase(any(), any(), any(), any()))
            .thenReturn(true)
        initUnderTest(nodeHandle = 42L, mode = TextEditorMode.View)
        advanceUntilIdle()

        underTest.updateScrollPosition(0.7f, 0)
        underTest.handleClose()
        advanceUntilIdle()

        val captor = argumentCaptor<TextEditorScroll>()
        verify(saveTextEditorScrollUseCase).invoke(captor.capture())
        assertThat(captor.firstValue.scrollFraction).isEqualTo(0.7f)
    }

    @Test
    fun `test that consumeRestoreScrollIndex resets to null`() {
        initUnderTest(mode = TextEditorMode.Create)
        underTest.consumeRestoreScrollIndex()
        assertThat(underTest.uiState.value.restoreScrollIndex).isNull()
    }

    @Test
    fun `test that scroll fraction is saved as zero when updateScrollPosition is never called`() =
        runTest {
            whenever(
                getTextContentForTextEditorUseCase(
                    nodeHandle = any(),
                    localPath = anyOrNull(),
                    chunkSizeLines = any()
                )
            ).thenReturn(flowOf(listOf("line1")).asTextContent())
            whenever(saveRecentlyUsedItemIfQualifiesUseCase(any(), any(), any(), any()))
                .thenReturn(true)
            initUnderTest(nodeHandle = 42L, mode = TextEditorMode.View)
            advanceUntilIdle()

            underTest.handleClose()
            advanceUntilIdle()

            val captor = argumentCaptor<TextEditorScroll>()
            verify(saveTextEditorScrollUseCase).invoke(captor.capture())
            assertThat(captor.firstValue.scrollFraction).isEqualTo(0f)
        }

    @Test
    fun `test that init resolves chat file and loads content when chatId and messageId are provided`() =
        runTest {
            val chatId = 100L
            val messageId = 200L
            val resolvedHandle = 42L
            val typedFileNode = mock<TypedFileNode> {
                on { id } doReturn NodeId(resolvedHandle)
                on { name } doReturn "chat_file.txt"
            }
            val chatFile = ChatDefaultFile(
                typedFileNode = typedFileNode,
                chatId = chatId,
                messageId = messageId,
            )
            whenever(getChatFileUseCase(chatId, messageId)).thenReturn(chatFile)
            doReturn(flowOf(listOf("hello from chat")).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(resolvedNode = any(), localPath = anyOrNull(), chunkSizeLines = any())

            initUnderTest(
                nodeHandle = -1L,
                chatId = chatId,
                messageId = messageId,
            )
            advanceUntilIdle()

            verify(getChatFileUseCase, atLeast(1)).invoke(chatId, messageId)
            verify(getTextContentForTextEditorUseCase).invoke(
                resolvedNode = chatFile,
                localPath = null,
                chunkSizeLines = 500,
            )
            val state = underTest.uiState.value
            assertThat(state.fileName).isEqualTo("chat_file.txt")
            assertThat(state.isLoading).isFalse()
            assertThat(state.nodeHandle).isEqualTo(resolvedHandle)
        }

    @Test
    fun `test that init shows error when chat file is not found`() = runTest {
        val chatId = 100L
        val messageId = 200L
        whenever(getChatFileUseCase(chatId, messageId)).thenReturn(null)

        initUnderTest(
            nodeHandle = -1L,
            chatId = chatId,
            messageId = messageId,
        )
        advanceUntilIdle()

        verify(getChatFileUseCase, atLeast(1)).invoke(chatId, messageId)
        verify(getTextContentForTextEditorUseCase, never()).invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        verify(getTextContentForTextEditorUseCase, never()).invoke(resolvedNode = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorEvent).isEqualTo(triggered)
    }

    @Test
    fun `test that init shows error when getChatFileUseCase throws`() = runTest {
        val chatId = 100L
        val messageId = 200L
        whenever(getChatFileUseCase(chatId, messageId))
            .thenThrow(RuntimeException("SDK error"))

        initUnderTest(
            nodeHandle = -1L,
            chatId = chatId,
            messageId = messageId,
        )
        advanceUntilIdle()

        verify(getChatFileUseCase, atLeast(1)).invoke(chatId, messageId)
        verify(getTextContentForTextEditorUseCase, never()).invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        verify(getTextContentForTextEditorUseCase, never()).invoke(resolvedNode = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorEvent).isEqualTo(triggered)
        assertThat(state.errorMessageRes).isNull()
    }

    private suspend fun stubFileLinkInit() {
        whenever(getPublicNodeUseCase(FILE_LINK_URL)).thenReturn(fileLinkPublicNode)
        whenever(
            getTextContentForFileLinkUseCase(
                urlFileLink = any<String>(),
                chunkSizeLines = any(),
            )
        ).thenReturn(flowOf(listOf("hello")))
        whenever(getNodeByIdUseCase(any(), any())).thenReturn(fileLinkPublicNode)
        whenever(getNodeAccessUseCase(any())).thenReturn(null)
    }

    @Test
    fun `test that init resolves public node when publicUrl is set`() = runTest {
        stubFileLinkInit()

        initUnderTest(publicUrl = FILE_LINK_URL)
        advanceUntilIdle()

        verify(getPublicNodeUseCase).invoke(FILE_LINK_URL)
        verify(getTextContentForFileLinkUseCase).invoke(
            urlFileLink = any<String>(),
            chunkSizeLines = any(),
        )
        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.fileName).isEqualTo("public.txt")
    }

    @Test
    fun `test that init shows error when getPublicNodeUseCase fails`() = runTest {
        whenever(getPublicNodeUseCase(FILE_LINK_URL))
            .thenThrow(RuntimeException("Public node error"))

        initUnderTest(publicUrl = FILE_LINK_URL)
        advanceUntilIdle()

        verify(getPublicNodeUseCase).invoke(FILE_LINK_URL)
        verify(getTextContentForTextEditorUseCase, never()).invoke(
            nodeHandle = any(),
            localPath = anyOrNull(),
            chunkSizeLines = any(),
        )
        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorEvent).isEqualTo(triggered)
        assertThat(state.errorMessageRes).isNull()
    }

    @Test
    fun `test that init names the failure when getPublicNodeUseCase reports an expired link`() =
        runTest {
            whenever(getPublicNodeUseCase(FILE_LINK_URL))
                .thenAnswer { throw PublicNodeException.Expired() }

            initUnderTest(publicUrl = FILE_LINK_URL)
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.errorEvent).isEqualTo(triggered)
            assertThat(state.errorMessageRes).isEqualTo(sharedR.string.file_link_expired_title)
        }

    @Test
    fun `test that init does not show the message of an unnamed PublicNodeException`() = runTest {
        whenever(getPublicNodeUseCase(FILE_LINK_URL))
            .thenAnswer { throw PublicNodeException.GenericError() }

        initUnderTest(publicUrl = FILE_LINK_URL)
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.errorEvent).isEqualTo(triggered)
        assertThat(state.errorMessageRes).isNull()
    }

    @Test
    fun `test that init clears isErrorRetryable when the link is expired`() = runTest {
        assertNotRetryable(PublicNodeException.Expired())
    }

    @Test
    fun `test that init clears isErrorRetryable when the link was removed`() = runTest {
        assertNotRetryable(PublicNodeException.LinkRemoved())
    }

    @Test
    fun `test that init clears isErrorRetryable when the owning account was terminated`() = runTest {
        assertNotRetryable(PublicNodeException.AccountTerminated())
    }

    private suspend fun TestScope.assertNotRetryable(failure: PublicNodeException) {
        whenever(getPublicNodeUseCase(FILE_LINK_URL)).thenAnswer { throw failure }

        initUnderTest(publicUrl = FILE_LINK_URL)
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.errorEvent).isEqualTo(triggered)
        assertThat(state.isErrorRetryable).isFalse()
    }

    @Test
    fun `test that init keeps isErrorRetryable when the failure is not a permanent link failure`() =
        runTest {
            whenever(getPublicNodeUseCase(FILE_LINK_URL))
                .thenAnswer { throw PublicNodeException.GenericError() }

            initUnderTest(publicUrl = FILE_LINK_URL)
            advanceUntilIdle()

            val state = underTest.uiState.value
            assertThat(state.errorEvent).isEqualTo(triggered)
            assertThat(state.isErrorRetryable).isTrue()
        }

    @Test
    fun `test that getText failure keeps isErrorRetryable`() = runTest {
        doReturn(flow<List<String>> { throw IOException("unexpected end of stream") }.asTextContent())
            .whenever(getTextContentForTextEditorUseCase).invoke(any<Long>(), anyOrNull(), any())

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        assertThat(underTest.uiState.value.isErrorRetryable).isTrue()
    }

    @Test
    fun `test that share uses publicUrl directly when set`() = runTest {
        stubFileLinkInit()

        initUnderTest(publicUrl = FILE_LINK_URL, showShare = true)
        advanceUntilIdle()

        underTest.onMenuAction(TextEditorTopBarAction.Share)
        advanceUntilIdle()

        val event = underTest.uiState.value.nodeEffectEvent
        assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
        val shareEffect =
            (event as StateEventWithContentTriggered).content as TextEditorNodeEffect.Share
        assertThat(shareEffect.resolvedPublicLink).isEqualTo(FILE_LINK_URL)
    }

    @Test
    fun `test that download uses mapTypedNodeToPublicLinkUseCase when publicUrl is set`() =
        runTest {
            stubFileLinkInit()
            val publicLinkFile = PublicLinkFile(fileLinkPublicNode)
            whenever(mapTypedNodeToPublicLinkUseCase(fileLinkPublicNode))
                .thenReturn(publicLinkFile)

            initUnderTest(publicUrl = FILE_LINK_URL, showDownload = true)
            advanceUntilIdle()

            underTest.onMenuAction(TextEditorTopBarAction.Download)
            advanceUntilIdle()

            val event = underTest.uiState.value.transferEvent
            assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
            val downloadEvent =
                (event as StateEventWithContentTriggered).content as TransferTriggerEvent.StartDownloadNode
            assertThat(downloadEvent.nodes).hasSize(1)
            assertThat(downloadEvent.nodes.first()).isInstanceOf(PublicLinkFile::class.java)
        }

    private suspend fun stubFolderLinkInit() {
        whenever(getPublicChildNodeFromIdUseCase(NodeId(FOLDER_LINK_HANDLE)))
            .thenReturn(PublicLinkFile(folderLinkNode))
        whenever(
            getTextContentForFolderLinkUseCase(
                node = any(),
                chunkSizeLines = any(),
            )
        ).thenReturn(flowOf(listOf("hello folder")))
        whenever(getNodeAccessUseCase(any())).thenReturn(null)
    }

    @Test
    fun `test that init resolves folder link node and loads content when isFolderLink is set`() =
        runTest {
            stubFolderLinkInit()

            initUnderTest(nodeHandle = FOLDER_LINK_HANDLE, isFolderLink = true)
            advanceUntilIdle()

            verify(getPublicChildNodeFromIdUseCase).invoke(NodeId(FOLDER_LINK_HANDLE))
            verify(getTextContentForFolderLinkUseCase).invoke(
                node = any(),
                chunkSizeLines = any(),
            )
            val state = underTest.uiState.value
            assertThat(state.isLoading).isFalse()
            assertThat(state.fileName).isEqualTo("folder-link.txt")
        }

    @Test
    fun `test that init does not load via cloud use case for folder link`() = runTest {
        stubFolderLinkInit()

        initUnderTest(nodeHandle = FOLDER_LINK_HANDLE, isFolderLink = true)
        advanceUntilIdle()

        verify(getTextContentForTextEditorUseCase, never()).invoke(
            nodeHandle = any(),
            localPath = anyOrNull(),
            chunkSizeLines = any(),
        )
    }

    @Test
    fun `test that init sets isFolderLinkFileNotFound when folder link node is not found`() = runTest {
        whenever(getPublicChildNodeFromIdUseCase(NodeId(FOLDER_LINK_HANDLE))).thenReturn(null)

        initUnderTest(nodeHandle = FOLDER_LINK_HANDLE, isFolderLink = true)
        advanceUntilIdle()

        verify(getTextContentForFolderLinkUseCase, never()).invoke(
            node = any(),
            chunkSizeLines = any(),
        )
        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.isFolderLinkFileNotFound).isTrue()
        assertThat(state.errorEvent).isEqualTo(consumed)
    }

    @Test
    fun `test that init shows error when folder link node lookup throws`() = runTest {
        whenever(getPublicChildNodeFromIdUseCase(NodeId(FOLDER_LINK_HANDLE)))
            .thenThrow(RuntimeException("lookup failed"))

        initUnderTest(nodeHandle = FOLDER_LINK_HANDLE, isFolderLink = true)
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorEvent).isEqualTo(triggered)
        assertThat(state.isFolderLinkFileNotFound).isFalse()
    }

    @Test
    fun `test that folder link download uses resolved public node without remapping`() = runTest {
        stubFolderLinkInit()

        initUnderTest(nodeHandle = FOLDER_LINK_HANDLE, isFolderLink = true, showDownload = true)
        advanceUntilIdle()

        underTest.onMenuAction(TextEditorTopBarAction.Download)
        advanceUntilIdle()

        verify(mapTypedNodeToPublicLinkUseCase, never()).invoke(any())
        val event = underTest.uiState.value.transferEvent
        assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
        val downloadEvent =
            (event as StateEventWithContentTriggered).content as TransferTriggerEvent.StartDownloadNode
        assertThat(downloadEvent.nodes).hasSize(1)
        assertThat(downloadEvent.nodes.first()).isInstanceOf(PublicLinkFile::class.java)
    }

    @Test
    fun `test that fileName is updated when current node is renamed`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val renamedNode = mock<Node> {
            on { id }.thenReturn(NodeId(1L))
            on { name }.thenReturn("renamed.txt")
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(renamedNode to listOf(NodeChanges.Name))))
        )

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "original.txt")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.fileName).isEqualTo("renamed.txt")
    }

    @Test
    fun `test that fileName is unchanged when a different node is renamed`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val otherNode = mock<Node> {
            on { id }.thenReturn(NodeId(2L))
            on { name }.thenReturn("other.txt")
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(otherNode to listOf(NodeChanges.Name))))
        )

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "original.txt")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.fileName).isEqualTo("original.txt")
    }

    @Test
    fun `test that fileName is unchanged when current node update has no Name change`() = runTest {
        doReturn(flowOf(emptyList<String>()).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        val sameNode = mock<Node> {
            on { id }.thenReturn(NodeId(1L))
            on { name }.thenReturn("renamed.txt")
        }
        whenever(monitorNodeUpdatesUseCase()).thenReturn(
            flowOf(NodeUpdate(mapOf(sameNode to listOf(NodeChanges.Favourite))))
        )

        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View, fileName = "original.txt")
        advanceUntilIdle()

        assertThat(underTest.uiState.value.fileName).isEqualTo("original.txt")
    }

    @Test
    fun `test that chunks are split by character count when lines exceed CHUNK_MAX_CHARS`() =
        runTest {
            // 10 lines of 10K chars each = 100K total; with CHUNK_MAX_CHARS = 50K
            // they should split into more chunks than the line-only limit would produce
            val lines = (1..10).map { "x".repeat(10_000) }
            doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
                .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
            initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
            advanceUntilIdle()

            // Line-only chunking would put all 10 lines in 1 chunk.
            // Char-count cap should split into at least 2 chunks.
            assertThat(underTest.getChunkCount()).isGreaterThan(1)
        }

    @Test
    fun `test that a long line is split across chunks`() = runTest {
        val longLine = "a".repeat(CHUNK_MAX_CHARS * 2)
        val normalLine = "normal"
        val original = listOf(normalLine, longLine, normalLine)
        doReturn(flowOf(original).asTextContent())
            .whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        // Long line is split mid-character, so more chunks than lines
        assertThat(underTest.getChunkCount()).isGreaterThan(original.size)
        // Every chunk respects the char limit
        for (i in 0 until underTest.getChunkCount()) {
            assertThat(underTest.getChunkText(i).length).isAtMost(CHUNK_MAX_CHARS)
        }
    }

    @Test
    fun `test that save round-trips correctly with long lines`() = runTest {
        val longLine = "b".repeat(CHUNK_MAX_CHARS * 2 + 500)
        val original = listOf("first", longLine, "last")
        val originalText = original.joinToString("\n")

        doReturn(flowOf(original).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        doReturn(TextEditorSaveResult.UploadRequired("tmp", 1L, true, false))
            .whenever(saveTextContentForTextEditorUseCase)
            .invoke(
                nodeHandle = any(),
                text = any(),
                fileName = any(),
                mode = any(),
                fromHome = any(),
                encoding = any(),
            )
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit, fileName = "test.txt")
        advanceUntilIdle()

        underTest.saveFile()
        advanceUntilIdle()

        val textCaptor = argumentCaptor<String>()
        verify(saveTextContentForTextEditorUseCase).invoke(
            nodeHandle = any(),
            text = textCaptor.capture(),
            fileName = any(),
            mode = any(),
            fromHome = any(),
            encoding = any(),
        )
        assertThat(textCaptor.firstValue).isEqualTo(originalText)
    }

    @Test
    fun `test that long lines are split into multiple chunks in view mode`() = runTest {
        val longLine = "c".repeat(CHUNK_MAX_CHARS + 1)
        val lines = (1..10).map { longLine }
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.View)
        advanceUntilIdle()

        // Each line exceeds CHUNK_MAX_CHARS and is split, so more chunks than lines.
        assertThat(underTest.getChunkCount()).isGreaterThan(10)
        // Every chunk respects the char limit
        for (i in 0 until underTest.getChunkCount()) {
            assertThat(underTest.getChunkText(i).length).isAtMost(CHUNK_MAX_CHARS)
        }
    }

    @Test
    fun `test that edit mode splits long lines and each chunk respects char limit`() = runTest {
        val longLine = "d".repeat(CHUNK_MAX_CHARS * 2)
        val lines = listOf("short", longLine, "short2")
        doReturn(flowOf(lines).asTextContent()).whenever(getTextContentForTextEditorUseCase)
            .invoke(nodeHandle = any(), localPath = anyOrNull(), chunkSizeLines = any())
        initUnderTest(nodeHandle = 1L, mode = TextEditorMode.Edit)
        advanceUntilIdle()

        // Long line is split, so more than 3 chunks
        assertThat(underTest.getChunkCount()).isGreaterThan(3)
        for (i in 0 until underTest.getChunkCount()) {
            val chunkState = underTest.getOrCreateChunkState(i)
            assertThat(chunkState.text.length).isAtMost(CHUNK_MAX_CHARS)
        }
    }
}

private val TextEditorComposeViewModel.markdownFormat: FormatState.Markdown
    get() = uiState.value.formatState as FormatState.Markdown

private val TextEditorComposeViewModel.csvDocument: CsvDocumentState?
    get() = (uiState.value.formatState as? FormatState.Csv)?.document

private fun Flow<List<String>>.asTextContent(encoding: TextEncoding = TextEncoding.Utf8) =
    map { TextContentChunk(it, encoding) }
