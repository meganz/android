package mega.privacy.android.feature.zipbrowser.presentation.search.mapper

import mega.privacy.android.domain.entity.search.DateFilterOption
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Maps a Cloud Drive [DateFilterOption] to the modification times, in epoch milliseconds, that it
 * covers.
 *
 * The ranges start where the Cloud Drive ranges start. Today, Last 7 days, Last 30 days and This
 * year have no upper bound, because a zip header stores local time without a time zone, so an
 * entry written a short time ago in another time zone can have a time in the future.
 */
internal class ZipDateFilterRangeMapper @Inject constructor() {

    operator fun invoke(
        option: DateFilterOption,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): LongRange {
        val today = now.atZone(zone).toLocalDate()
        fun LocalDate.startMillis() = atStartOfDay(zone).toInstant().toEpochMilli()
        val startOfThisYear = LocalDate.of(today.year, 1, 1).startMillis()
        val startOfLastYear = LocalDate.of(today.year - 1, 1, 1).startMillis()
        return when (option) {
            DateFilterOption.Today -> today.startMillis()..Long.MAX_VALUE
            DateFilterOption.Last7Days -> today.minusDays(7).startMillis()..Long.MAX_VALUE
            DateFilterOption.Last30Days -> today.minusDays(30).startMillis()..Long.MAX_VALUE
            DateFilterOption.ThisYear -> startOfThisYear..Long.MAX_VALUE
            DateFilterOption.LastYear -> startOfLastYear until startOfThisYear
            DateFilterOption.Older -> Long.MIN_VALUE until startOfLastYear
        }
    }
}
