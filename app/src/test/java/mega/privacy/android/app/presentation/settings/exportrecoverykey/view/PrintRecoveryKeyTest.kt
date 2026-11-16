package mega.privacy.android.app.presentation.settings.exportrecoverykey.view

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.print.PrintHelper
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PrintRecoveryKeyTest {

    private val file = File("recovery_key.png")

    @Test
    fun `test that printRecoveryKeyFile returns false and completes with the file when no print activity exists`() {
        val printHelper = mock<PrintHelper> {
            on { printBitmap(any(), anyOrNull<Uri>(), anyOrNull()) } doThrow ActivityNotFoundException()
        }
        var completedFile: File? = null

        val result = printRecoveryKeyFile(printHelper, file) { completedFile = it }

        assertThat(result).isFalse()
        assertThat(completedFile).isEqualTo(file)
    }

    @Test
    fun `test that printRecoveryKeyFile returns true when print starts`() {
        val printHelper = mock<PrintHelper>()

        val result = printRecoveryKeyFile(printHelper, file) {}

        assertThat(result).isTrue()
        verify(printHelper).printBitmap(eq("rKPrint"), anyOrNull<Uri>(), anyOrNull())
    }
}
