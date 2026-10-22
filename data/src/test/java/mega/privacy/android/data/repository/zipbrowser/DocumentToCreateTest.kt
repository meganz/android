package mega.privacy.android.data.repository.zipbrowser

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DocumentToCreateTest {

    private val mimeTypes = mapOf(
        "m4a" to "audio/mpeg",
        "jpg" to "image/jpeg",
    )

    @Test
    fun `test that documentToCreate keeps the whole name when the extension has a mime type`() {
        val document = documentToCreate("campfire.m4a") { mimeTypes[it] }

        assertThat(document).isEqualTo(DocumentToCreate("audio/mpeg", "campfire.m4a"))
    }

    @Test
    fun `test that documentToCreate looks the mime type up in lower case`() {
        val document = documentToCreate("IMG_01.JPG") { mimeTypes[it] }

        assertThat(document).isEqualTo(DocumentToCreate("image/jpeg", "IMG_01.JPG"))
    }

    @Test
    fun `test that documentToCreate uses the generic mime type when the extension is unknown`() {
        val document = documentToCreate("notes.xyz") { mimeTypes[it] }

        assertThat(document)
            .isEqualTo(DocumentToCreate("application/octet-stream", "notes.xyz"))
    }

    @Test
    fun `test that documentToCreate uses the generic mime type when there is no extension`() {
        val document = documentToCreate("README") { mimeTypes[it] }

        assertThat(document).isEqualTo(DocumentToCreate("application/octet-stream", "README"))
    }
}
