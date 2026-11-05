package mega.privacy.android.feature.chat.room.view.row

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullAndEmptySource
import org.junit.jupiter.params.provider.ValueSource

class Base64ImageTest {

    @Test
    fun `test that decodeBase64Image returns the bytes when the value is valid Base64`() {
        assertThat(decodeBase64Image("AQIDBA==")).isEqualTo(byteArrayOf(1, 2, 3, 4))
    }

    @Test
    fun `test that decodeBase64Image ignores line breaks when the value is wrapped`() {
        assertThat(decodeBase64Image("AQID\r\nBA==")).isEqualTo(byteArrayOf(1, 2, 3, 4))
    }

    @ParameterizedTest(name = "\"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = ["AQIDBA=", "====", "\n"])
    fun `test that decodeBase64Image returns null when the value is not a valid image`(
        value: String?,
    ) {
        assertThat(decodeBase64Image(value)).isNull()
    }
}
