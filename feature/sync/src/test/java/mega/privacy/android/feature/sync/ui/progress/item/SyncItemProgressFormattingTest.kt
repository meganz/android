package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
internal class SyncItemProgressFormattingTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val zone = ZoneId.of("Europe/Madrid")
    private val nowMillis = Instant.parse("2026-10-27T15:00:00Z").toEpochMilli()

    @Test
    fun `test that rememberFormattedCount groups the digits when the count has thousands`() {
        var text = ""
        composeTestRule.setContent { text = rememberFormattedCount(12_345) }
        composeTestRule.waitForIdle()

        assertThat(text).isEqualTo("12,345")
    }

    @Test
    fun `test that syncDayOf returns today when the time is on the same day`() {
        val threeHoursEarlier = nowMillis - 3 * HOUR_MILLIS

        assertThat(syncDayOf(threeHoursEarlier, nowMillis, zone)).isEqualTo(SyncCompletedDay.Today)
    }

    @Test
    fun `test that syncDayOf returns yesterday when the time is on the day before`() {
        val dayBefore = Instant.parse("2026-10-26T10:00:00Z").toEpochMilli()

        assertThat(syncDayOf(dayBefore, nowMillis, zone)).isEqualTo(SyncCompletedDay.Yesterday)
    }

    @Test
    fun `test that syncDayOf returns the date when the time is two days before`() {
        val twoDaysBefore = Instant.parse("2026-10-25T10:00:00Z").toEpochMilli()

        assertThat(syncDayOf(twoDaysBefore, nowMillis, zone))
            .isEqualTo(SyncCompletedDay.Date(LocalDate.of(2026, 10, 25).toEpochDay()))
    }

    @Test
    fun `test that syncDayOf uses the zone when the time is near midnight`() {
        // 12:00 UTC is 02:00 next day in Kiritimati (UTC+14) and 01:00 the same day in Pago Pago (UTC-11),
        // so a time two hours earlier is past midnight in the first zone and before it in the second.
        val now = Instant.parse("2026-10-27T12:00:00Z").toEpochMilli()
        val twoHoursEarlier = now - 2 * HOUR_MILLIS

        assertThat(syncDayOf(twoHoursEarlier, now, ZoneId.of("Pacific/Kiritimati")))
            .isEqualTo(SyncCompletedDay.Today)
        assertThat(syncDayOf(twoHoursEarlier, now, ZoneId.of("Pacific/Pago_Pago")))
            .isEqualTo(SyncCompletedDay.Yesterday)
    }

    @Test
    fun `test that rememberSyncDayLabel returns today text for today`() {
        var text = ""
        composeTestRule.setContent { text = rememberSyncDayLabel(SyncCompletedDay.Today) }
        composeTestRule.waitForIdle()

        assertThat(text).isEqualTo(fromId(sharedR.string.search_dropdown_chip_filter_type_date_today))
    }

    @Test
    fun `test that rememberSyncDayLabel returns yesterday text for yesterday`() {
        var text = ""
        composeTestRule.setContent { text = rememberSyncDayLabel(SyncCompletedDay.Yesterday) }
        composeTestRule.waitForIdle()

        assertThat(text).isEqualTo(fromId(sharedR.string.label_yesterday))
    }

    @Test
    fun `test that rememberSyncDayLabel returns a dated text for an older day`() {
        val day = SyncCompletedDay.Date(LocalDate.of(2024, 3, 9).toEpochDay())
        var text = ""
        composeTestRule.setContent { text = rememberSyncDayLabel(day) }
        composeTestRule.waitForIdle()

        assertThat(text).contains("2024")
        assertThat(text).isNotEqualTo(fromId(sharedR.string.search_dropdown_chip_filter_type_date_today))
        assertThat(text).isNotEqualTo(fromId(sharedR.string.label_yesterday))
    }

    private companion object {
        const val HOUR_MILLIS = 3_600_000L
    }
}
