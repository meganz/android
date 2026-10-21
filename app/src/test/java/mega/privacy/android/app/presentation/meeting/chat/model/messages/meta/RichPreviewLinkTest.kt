package mega.privacy.android.app.presentation.meeting.chat.model.messages.meta

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RichPreviewLinkTest {

    @Test
    fun `test that richPreviewLinkOrNull returns the link when the scheme is https`() {
        assertThat(richPreviewLinkOrNull("https://mega.io/page"))
            .isEqualTo("https://mega.io/page")
    }

    @Test
    fun `test that richPreviewLinkOrNull returns the link when the scheme is http`() {
        assertThat(richPreviewLinkOrNull("http://example.com"))
            .isEqualTo("http://example.com")
    }

    @Test
    fun `test that richPreviewLinkOrNull returns null when the scheme is not http or https`() {
        listOf(
            "tel:+1900123456",
            "sms:+1900123456",
            "market://details?id=com.evil.app",
            "intent://scan/#Intent;scheme=zxing;package=com.evil.app;end",
            "javascript:alert(1)",
            "shortcuts://run-shortcut?name=Wipe",
            "fbconnect://success",
            "file:///sdcard/secret.txt",
            "content://com.evil.provider/data",
        ).forEach { link ->
            assertThat(richPreviewLinkOrNull(link)).isNull()
        }
    }

    @Test
    fun `test that richPreviewLinkOrNull returns null when the link has no scheme`() {
        assertThat(richPreviewLinkOrNull("mega.io/page")).isNull()
    }

    @Test
    fun `test that richPreviewLinkOrNull returns null when the link is empty`() {
        assertThat(richPreviewLinkOrNull("")).isNull()
    }

    @Test
    fun `test that richPreviewLinkOrNull returns null when the link is null`() {
        assertThat(richPreviewLinkOrNull(null)).isNull()
    }
}
