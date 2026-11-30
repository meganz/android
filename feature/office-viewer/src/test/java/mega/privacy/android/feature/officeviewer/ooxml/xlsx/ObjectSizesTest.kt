package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

internal class ObjectSizesTest {

    @Test
    fun `test that textBytes counts one byte for each character of an ASCII text`() {
        assertThat(ObjectSizes.textBytes("abc")).isEqualTo(ObjectSizes.STRING_BYTES + 3)
    }

    @Test
    fun `test that textBytes counts two bytes for each character of a text that is not ASCII`() {
        assertThat(ObjectSizes.textBytes("café")).isEqualTo(ObjectSizes.STRING_BYTES + 8)
        assertThat(ObjectSizes.textBytes("a日b")).isEqualTo(ObjectSizes.STRING_BYTES + 6)
        assertThat(ObjectSizes.textBytes("a\u0000")).isEqualTo(ObjectSizes.STRING_BYTES + 4)
    }
}
