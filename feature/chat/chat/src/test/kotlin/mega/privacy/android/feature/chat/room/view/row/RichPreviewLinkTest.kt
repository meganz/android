package mega.privacy.android.feature.chat.room.view.row

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource

class RichPreviewLinkTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(
        "https://mega.io/page, https://mega.io/page",
        "http://example.com, http://example.com",
        "HTTPS://mega.io/Page, https://mega.io/Page",
        "Http://example.com, http://example.com",
    )
    fun `test that richPreviewLinkOrNull returns the link with a lower case scheme when the scheme is http or https`(
        url: String,
        expected: String,
    ) {
        assertThat(richPreviewLinkOrNull(url)).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "tel:+1900123456",
            "sms:+1900123456",
            "market://details?id=com.evil.app",
            "intent://scan/#Intent;scheme=zxing;package=com.evil.app;end",
            "javascript:alert(1)",
            "JavaScript:alert(1)",
            "file:///sdcard/secret.txt",
            "content://com.evil.provider/data",
            "httpx://mega.io",
            "mega.io/page",
            "//mega.io/page",
            " https://mega.io",
        ]
    )
    fun `test that richPreviewLinkOrNull returns null when the scheme is not http or https`(
        url: String,
    ) {
        assertThat(richPreviewLinkOrNull(url)).isNull()
    }

    @ParameterizedTest(name = "\"{0}\"")
    @NullAndEmptySource
    fun `test that richPreviewLinkOrNull returns null when the link is null or empty`(
        url: String?,
    ) {
        assertThat(richPreviewLinkOrNull(url)).isNull()
    }

    @Test
    fun `test that richPreviewLinkOrNull returns null when the link is only a scheme separator`() {
        assertThat(richPreviewLinkOrNull(":")).isNull()
    }
}
