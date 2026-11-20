package mega.privacy.android.data.database

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.StreamingAead
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.mock
import java.io.File

class SQLCipherManagerTest {

    @TempDir
    lateinit var tempDir: File

    @Test
    fun `test that isPassphraseUnreadable returns true when the file is encrypted and no key is available`() {
        val file = File(tempDir, "passphrase").apply { writeBytes(ByteArray(88) { 1 }) }

        val underTest = SQLCipherManager(mock<Context>(), file, streamingAead = null)

        assertThat(underTest.isPassphraseUnreadable()).isTrue()
    }

    @Test
    fun `test that isPassphraseUnreadable returns false when the passphrase was stored without encryption`() {
        val file = File(tempDir, "passphrase").apply { writeBytes(ByteArray(32) { 1 }) }

        val underTest = SQLCipherManager(mock<Context>(), file, streamingAead = null)

        assertThat(underTest.isPassphraseUnreadable()).isFalse()
    }

    @Test
    fun `test that isPassphraseUnreadable returns false when a key is available`() {
        val file = File(tempDir, "passphrase").apply { writeBytes(ByteArray(88) { 1 }) }

        val underTest = SQLCipherManager(mock<Context>(), file, mock<StreamingAead>())

        assertThat(underTest.isPassphraseUnreadable()).isFalse()
    }

    @Test
    fun `test that isPassphraseUnreadable returns false when there is no passphrase file`() {
        val underTest = SQLCipherManager(
            mock<Context>(),
            File(tempDir, "passphrase"),
            streamingAead = null,
        )

        assertThat(underTest.isPassphraseUnreadable()).isFalse()
    }
}
