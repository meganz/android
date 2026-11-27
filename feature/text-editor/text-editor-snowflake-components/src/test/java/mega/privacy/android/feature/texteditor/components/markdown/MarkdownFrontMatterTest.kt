package mega.privacy.android.feature.texteditor.components.markdown

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class MarkdownFrontMatterTest {

    @Test
    fun `test that frontMatterLength covers the block and both delimiters`() {
        val source = "---\ntitle: a note\n---\n\nbody"

        assertThat(frontMatterLength(source)).isEqualTo("---\ntitle: a note\n---".length)
    }

    @Test
    fun `test that frontMatterLength accepts lists, comments, blank lines and indents`() {
        val source = "---\n# a comment\ntags:\n  - one\n  - two\n\ndescription: >\n  text\n---\nbody"

        assertThat(source.take(frontMatterLength(source)))
            .isEqualTo("---\n# a comment\ntags:\n  - one\n  - two\n\ndescription: >\n  text\n---")
    }

    @Test
    fun `test that frontMatterLength accepts the YAML document end delimiter`() {
        val source = "---\ntitle: a note\n...\nbody"

        assertThat(frontMatterLength(source)).isEqualTo("---\ntitle: a note\n...".length)
    }

    @Test
    fun `test that frontMatterLength rejects a thematic break with prose between`() {
        assertThat(frontMatterLength("---\n\nbody\n\n---")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a rule followed by a sentence with a colon`() {
        assertThat(frontMatterLength("---\n\nNote: see below\n\n---")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a block that opens with a list item`() {
        assertThat(frontMatterLength("---\n- one\ntitle: a note\n---")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a block without a key`() {
        assertThat(frontMatterLength("---\njust text\n---")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a block that is never closed`() {
        assertThat(frontMatterLength("---\ntitle: a note\n\nbody")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a block that does not start the document`() {
        assertThat(frontMatterLength("intro\n\n---\ntitle: a note\n---")).isEqualTo(0)
    }

    @Test
    fun `test that frontMatterLength rejects a longer opening rule`() {
        assertThat(frontMatterLength("----\ntitle: a note\n----")).isEqualTo(0)
    }
}
