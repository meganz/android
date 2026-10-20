package mega.privacy.android.data.facade

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Saving a folder that holds a hidden file put a document called "(invalid)" on the device, because
 * a name that is all extension leaves an empty display name for the provider.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DocumentDisplayNameTest {

    @Test
    fun `test that an ordinary name is given without its extension`() {
        assertThat(documentDisplayName("photo.jpg")).isEqualTo("photo")
        assertThat(documentExtension("photo.jpg")).isEqualTo("jpg")
    }

    @Test
    fun `test that a name with several dots keeps everything before the last one`() {
        assertThat(documentDisplayName("archive.tar.gz")).isEqualTo("archive.tar")
        assertThat(documentExtension("archive.tar.gz")).isEqualTo("gz")
    }

    @Test
    fun `test that a hidden file keeps its whole name`() {
        assertThat(documentDisplayName(".keep")).isEqualTo(".keep")
        assertThat(documentExtension(".keep")).isEmpty()
    }

    @Test
    fun `test that a hidden file with an extension keeps its leading dot`() {
        assertThat(documentDisplayName(".hidden.txt")).isEqualTo(".hidden")
        assertThat(documentExtension(".hidden.txt")).isEqualTo("txt")
    }

    @Test
    fun `test that a name with no dot at all is given whole`() {
        assertThat(documentDisplayName("README")).isEqualTo("README")
        assertThat(documentExtension("README")).isEmpty()
    }
}
