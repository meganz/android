package mega.privacy.android.feature.chat.room.view.row

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ChatHeaderDateFormatTest {

    private val utc = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 10, 27)

    @Test
    fun `test that formatChatDate returns the today text when the message is from today`() {
        assertThat(format(timeInSeconds = secondsAt(today, hour = 9))).isEqualTo(TODAY)
    }

    @Test
    fun `test that formatChatDate returns the yesterday text when the message is from yesterday`() {
        assertThat(format(timeInSeconds = secondsAt(today.minusDays(1), hour = 23)))
            .isEqualTo(YESTERDAY)
    }

    @Test
    fun `test that formatChatDate returns the day of the week and the date when the message is older`() {
        val result = format(timeInSeconds = secondsAt(LocalDate.of(2026, 9, 14), hour = 12))

        assertThat(result).contains("Monday")
        assertThat(result).contains("14")
        assertThat(result).contains("Sep")
        assertThat(result).contains("2026")
    }

    @Test
    fun `test that formatChatDate uses the day of the message in the time zone`() {
        val auckland = ZoneId.of("Pacific/Auckland")
        val utcYesterdayEvening = secondsAt(today.minusDays(1), hour = 20)

        assertThat(format(timeInSeconds = utcYesterdayEvening, zoneId = auckland)).isEqualTo(TODAY)
    }

    @Test
    fun `test that formatChatTime returns the short time of the message in the time zone`() {
        val result = formatChatTime(
            timeInSeconds = secondsAt(today, hour = 10, minute = 15),
            zoneId = utc,
            locale = Locale.US,
        )

        assertThat(result).startsWith("10:15")
        assertThat(result).endsWith("AM")
    }

    private fun format(timeInSeconds: Long, zoneId: ZoneId = utc) = formatChatDate(
        timeInSeconds = timeInSeconds,
        todayText = TODAY,
        yesterdayText = YESTERDAY,
        today = today,
        zoneId = zoneId,
        locale = Locale.US,
    )

    private fun secondsAt(date: LocalDate, hour: Int, minute: Int = 0) =
        date.atTime(hour, minute).toEpochSecond(ZoneOffset.UTC)

    private companion object {
        const val TODAY = "Today"
        const val YESTERDAY = "Yesterday"
    }
}
