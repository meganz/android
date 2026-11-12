package mega.privacy.android.feature.texteditor.presentation.format

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.texteditor.components.rtf.RtfBlock
import mega.privacy.android.feature.texteditor.presentation.model.FormatState
import mega.privacy.android.feature.texteditor.presentation.model.TextEditorComposeUiState
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RtfFormatSessionTest {

    private var uiState = MutableStateFlow(TextEditorComposeUiState())

    private fun TestScope.session(lines: () -> List<String> = { emptyList() }): RtfFormatSession {
        uiState = MutableStateFlow(TextEditorComposeUiState(formatState = FormatState.Rtf()))
        return RtfFormatSession(
            state = uiState.formatStateHandle(),
            editorLines = lines,
            scope = this,
            defaultDispatcher = UnconfinedTestDispatcher(testScheduler),
        )
    }

    private val format: FormatState.Rtf
        get() = uiState.value.formatState as FormatState.Rtf

    private val paragraphTexts: List<String>?
        get() = format.document?.blocks?.filterIsInstance<RtfBlock.Paragraph>()
            ?.map { paragraph -> paragraph.runs.joinToString("") { it.text } }

    @Test
    fun `test that onChunk does not publish the document before the load ends`() = runTest {
        val session = session()

        session.onChunk(listOf("{\\rtf1\\ansi One\\par"))

        assertThat(format).isEqualTo(FormatState.Rtf())
    }

    @Test
    fun `test that onLoadComplete publishes the document of every streamed chunk`() = runTest {
        val session = session()

        session.onChunk(listOf("{\\rtf1\\ansi One\\par"))
        session.onChunk(listOf("Two\\par}"))
        session.onLoadComplete()

        assertThat(paragraphTexts).containsExactly("One", "Two").inOrder()
        assertThat(format.isNotRtf).isFalse()
    }

    @Test
    fun `test that onChunk reports text that is not RTF from the first chunk`() = runTest {
        val session = session()

        session.onChunk(listOf("plain text"))

        assertThat(format.isNotRtf).isTrue()
        assertThat(format.document).isNull()
    }

    @Test
    fun `test that onLoadComplete reports an empty file as not RTF`() = runTest {
        val session = session()

        session.onLoadComplete()

        assertThat(format).isEqualTo(FormatState.Rtf(document = null, isNotRtf = true))
    }

    @Test
    fun `test that onContentReplaced parses the editor's lines again`() = runTest {
        var lines = listOf("plain text")
        val session = session { lines }
        session.onChunk(lines)
        session.onLoadComplete()

        lines = listOf("{\\rtf1\\ansi Now RTF\\par}")
        session.onContentReplaced()
        advanceUntilIdle()

        assertThat(paragraphTexts).containsExactly("Now RTF")
        assertThat(format.isNotRtf).isFalse()
    }

    @Test
    fun `test that reset clears the document and a new load starts from an empty parser`() = runTest {
        val session = session()
        session.onChunk(listOf("{\\rtf1\\ansi One\\par}"))
        session.onLoadComplete()

        session.reset()
        assertThat(format).isEqualTo(FormatState.Rtf())

        session.onChunk(listOf("{\\rtf1\\ansi Two\\par}"))
        session.onLoadComplete()
        assertThat(paragraphTexts).containsExactly("Two")
    }

    @Test
    fun `test that the session has no changes to write back`() = runTest {
        val session = session()
        session.onChunk(listOf("{\\rtf1\\ansi One\\par}"))
        session.onLoadComplete()

        session.flush()

        assertThat(session.hasChanges()).isFalse()
    }
}
