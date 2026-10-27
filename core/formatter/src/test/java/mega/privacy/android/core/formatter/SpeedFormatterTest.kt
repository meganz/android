package mega.privacy.android.core.formatter

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.ui.test.fromId
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import mega.privacy.android.shared.resources.R as SharedR

/**
 * Runs under Robolectric so that [Context.getString] loads the real speed strings.
 */
@RunWith(RobolectricTestRunner::class)
class SpeedFormatterTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `test that formatSpeed returns bytes per second when the speed is below one kilobyte`() {
        assertThat(formatSpeed(512L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_byte, "512"))
    }

    @Test
    fun `test that formatSpeed returns kilobytes per second with the decimals trimmed`() {
        assertThat(formatSpeed(1_536L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_kilo_byte, "1.5"))
    }

    @Test
    fun `test that formatSpeed returns megabytes per second for a speed like the design shows`() {
        assertThat(formatSpeed(4_404_019L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_mega_byte, "4.2"))
    }

    @Test
    fun `test that formatSpeed removes the decimals of a whole number`() {
        assertThat(formatSpeed(1_048_576L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_mega_byte, "1"))
    }

    @Test
    fun `test that formatSpeed returns gigabytes per second`() {
        assertThat(formatSpeed(3L * GIGABYTE, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_giga_byte, "3"))
    }

    @Test
    fun `test that formatSpeed returns terabytes per second`() {
        assertThat(formatSpeed(2L * TERABYTE, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_tera_byte, "2"))
    }

    @Test
    fun `test that formatSpeed keeps terabytes as the largest unit`() {
        assertThat(formatSpeed(2L * TERABYTE * 1024L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_tera_byte, "2048"))
    }

    @Test
    fun `test that formatSpeed returns zero bytes per second for a zero speed`() {
        assertThat(formatSpeed(0L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_byte, "0"))
    }

    @Test
    fun `test that formatSpeed switches the unit at 1024`() {
        assertThat(formatSpeed(1_023L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_byte, "1023"))
        assertThat(formatSpeed(1_024L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_kilo_byte, "1"))
    }

    @Test
    fun `test that formatSpeed returns zero bytes per second for a negative speed`() {
        assertThat(formatSpeed(-5L, context))
            .isEqualTo(fromId(SharedR.string.label_file_upload_speed_byte, "0"))
    }

    private companion object {
        const val GIGABYTE = 1024L * 1024L * 1024L
        const val TERABYTE = GIGABYTE * 1024L
    }
}
