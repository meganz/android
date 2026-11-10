package mega.privacy.android.feature.zipbrowser.password

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ZipArchivePasswordsTest {

    private val underTest = ZipArchivePasswords()

    @Test
    fun `test that get returns null when no screen holds a password for the archive`() {
        assertThat(underTest[ARCHIVE]).isNull()
    }

    @Test
    fun `test that get returns the password held last for the archive`() {
        val first = "first".toCharArray()
        val second = "second".toCharArray()
        underTest.hold(ARCHIVE, first)
        underTest.hold(ARCHIVE, second)

        assertThat(underTest[ARCHIVE]).isSameInstanceAs(second)
        assertThat(underTest[OTHER_ARCHIVE]).isNull()
    }

    @Test
    fun `test that release keeps the password another screen holds for the archive`() {
        val browser = "secret".toCharArray()
        val preview = "secret".toCharArray()
        underTest.hold(ARCHIVE, browser)
        underTest.hold(ARCHIVE, preview)

        underTest.release(ARCHIVE, preview)

        assertThat(underTest[ARCHIVE]).isSameInstanceAs(browser)
    }

    @Test
    fun `test that release removes the password when no other screen holds one`() {
        val password = "secret".toCharArray()
        underTest.hold(ARCHIVE, password)

        underTest.release(ARCHIVE, password)

        assertThat(underTest[ARCHIVE]).isNull()
    }

    private companion object {
        const val ARCHIVE = "/storage/a.zip"
        const val OTHER_ARCHIVE = "/storage/b.zip"
    }
}
