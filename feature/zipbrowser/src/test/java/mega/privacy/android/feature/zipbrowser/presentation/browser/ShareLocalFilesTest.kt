package mega.privacy.android.feature.zipbrowser.presentation.browser

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The share sheet reads the files through the file provider, and it is only allowed to do that for
 * the uris the intent grants. A grant that covers the first file but not the rest fails silently:
 * the sheet opens, and the app the user picks finds nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q], manifest = Config.NONE)
class ShareLocalFilesTest {

    @Test
    fun `test that every shared file is granted to the receiving app`() {
        val uris = listOf(FIRST, SECOND, THIRD).map(Uri::parse)

        val intent = buildShareIntent(uris)

        val granted = (0 until (intent.clipData?.itemCount ?: 0))
            .map { intent.clipData!!.getItemAt(it).uri.toString() }
        assertThat(granted).containsExactly(FIRST, SECOND, THIRD)
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
    }

    @Test
    fun `test that several files are sent as a multiple share`() {
        val intent = buildShareIntent(listOf(FIRST, SECOND).map(Uri::parse))

        assertThat(intent.action).isEqualTo(Intent.ACTION_SEND_MULTIPLE)
        @Suppress("DEPRECATION")
        assertThat(intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)).hasSize(2)
    }

    @Test
    fun `test that one file is sent as a single share`() {
        val intent = buildShareIntent(listOf(Uri.parse(FIRST)))

        assertThat(intent.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(intent.clipData?.itemCount).isEqualTo(1)
    }

    private companion object {
        const val FIRST = "content://provider/cache/zip_browser/a/one.txt"
        const val SECOND = "content://provider/cache/zip_browser/a/two.txt"
        const val THIRD = "content://provider/cache/zip_browser/a/three.txt"
    }
}
