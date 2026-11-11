package mega.privacy.android.domain.extension

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class RtfFileNameTest {

    @Test
    fun `test that isRtfFileName returns true for rtf extension`() {
        assertThat(isRtfFileName("letter.rtf")).isTrue()
    }

    @Test
    fun `test that isRtfFileName is case insensitive`() {
        assertThat(isRtfFileName("LETTER.RTF")).isTrue()
        assertThat(isRtfFileName("a.Rtf")).isTrue()
    }

    @Test
    fun `test that isRtfFileName returns false for non rtf files`() {
        assertThat(isRtfFileName("notes.txt")).isFalse()
        assertThat(isRtfFileName("letter.rtf.bak")).isFalse()
        assertThat(isRtfFileName("letter.rtfd")).isFalse()
        assertThat(isRtfFileName("noextension")).isFalse()
        assertThat(isRtfFileName("")).isFalse()
        assertThat(isRtfFileName("rtf")).isFalse()
    }
}
