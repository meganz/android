package mega.privacy.android.feature.sync.ui.progress.item

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.shared.resources.R as sharedR
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * [count] with the digit grouping of the current locale, for example "4,900".
 */
@Composable
internal fun rememberFormattedCount(count: Int): String {
    val locale = LocalLocale.current.platformLocale
    return remember(locale, count) { NumberFormat.getIntegerInstance(locale).format(count) }
}

/**
 * The day of [epochMillis] against [nowMillis] in [zone]: Today, Yesterday or a date. It uses the
 * same rule as the grouping of the completed rows, so that both agree on the day of a time.
 */
internal fun syncDayOf(epochMillis: Long, nowMillis: Long, zone: ZoneId): SyncCompletedDay {
    val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when (date) {
        today -> SyncCompletedDay.Today
        today.minusDays(1) -> SyncCompletedDay.Yesterday
        else -> SyncCompletedDay.Date(date.toEpochDay())
    }
}

/**
 * "Today", "Yesterday" or a date in the order of the current locale, for example "3 Oct 2026".
 */
@Composable
internal fun rememberSyncDayLabel(day: SyncCompletedDay): String = when (day) {
    SyncCompletedDay.Today -> stringResource(sharedR.string.search_dropdown_chip_filter_type_date_today)
    SyncCompletedDay.Yesterday -> stringResource(sharedR.string.label_yesterday)
    is SyncCompletedDay.Date -> {
        val locale = LocalLocale.current.platformLocale
        remember(locale, day.epochDay) {
            val pattern = DateFormat.getBestDateTimePattern(locale, DAY_LABEL_SKELETON)
            LocalDate.ofEpochDay(day.epochDay)
                .format(DateTimeFormatter.ofPattern(pattern).withLocale(locale))
        }
    }
}

private const val DAY_LABEL_SKELETON = "d MMM yyyy"
