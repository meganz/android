package mega.privacy.android.feature.texteditor.presentation.format

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CsvFormatSessionTest {

    private var uiState = MutableStateFlow(TextEditorComposeUiState())

    private fun newUiState(): MutableStateFlow<TextEditorComposeUiState> =
        MutableStateFlow(TextEditorComposeUiState(formatState = FormatState.Csv()))
            .also { uiState = it }

    private fun TestScope.session(lines: () -> List<String> = { emptyList() }) =
        CsvFormatSession(
            newUiState().formatStateHandle(),
            lines,
            this,
            UnconfinedTestDispatcher(testScheduler),
        )

    private val CsvFormatSession.document: CsvDocumentState?
        get() = (uiState.value.formatState as FormatState.Csv).document

    @Test
    fun `test that onChunk and onLoadComplete publish every streamed row into one state`() = runTest {
        val underTest = session()

        underTest.onChunk(listOf("a,b", "1,2"))
        val first = underTest.document
        underTest.onChunk(listOf("3,4"))
        underTest.onLoadComplete()

        assertThat(first).isNotNull()
        assertThat(underTest.document).isSameInstanceAs(first)
        assertThat(underTest.document?.rowCount).isEqualTo(3)
        assertThat(underTest.document?.rowCells(2)).containsExactly("3", "4").inOrder()
    }

    @Test
    fun `test that onLoadComplete without chunks publishes nothing`() = runTest {
        val underTest = session()

        underTest.onLoadComplete()

        assertThat(underTest.document).isNull()
    }

    @Test
    fun `test that onContentReplaced parses the editor lines into the existing state`() = runTest {
        var lines = listOf("a,b", "1,2")
        val underTest = session { lines }
        underTest.onChunk(lines)
        underTest.onLoadComplete()
        val state = underTest.document

        lines = listOf("a,b", "1,2", "3,4", "5,6")
        underTest.onContentReplaced()
        advanceUntilIdle()

        assertThat(underTest.document).isSameInstanceAs(state)
        assertThat(state?.rowCount).isEqualTo(4)
        assertThat(state?.contentGeneration).isEqualTo(1)
    }

    @Test
    fun `test that reset drops the state and the next chunk starts a new one`() = runTest {
        val underTest = session()
        underTest.onChunk(listOf("a,b"))
        val first = underTest.document

        underTest.reset()
        assertThat(underTest.document).isNull()

        underTest.onChunk(listOf("x"))
        assertThat(underTest.document).isNotSameInstanceAs(first)
        assertThat(underTest.document?.rowCells(0)).containsExactly("x")
    }
}
