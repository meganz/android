package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** Groups completed sync transfers by the calendar day on which they finished. */
internal class GroupSyncCompletedTransfersByDayUseCase @Inject constructor() {

    /**
     * Groups [rows] by the calendar day of [zone] in which they finished, [nowMillis] decides Today
     * and Yesterday. Groups and the rows in them keep the order of [rows]; one day is one group
     * even when its rows are not adjacent. Reads no clock and no zone itself.
     */
    operator fun invoke(
        rows: List<SyncCompletedTransfer>,
        nowMillis: Long,
        zone: ZoneId,
    ): List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>> {
        val today = epochDay(nowMillis, zone)
        // The store keeps fold order, which a wall-clock change makes non-monotonic in day, so the
        // groups keep first-seen order (groupBy builds a LinkedHashMap) and are never sorted.
        return rows.groupBy { epochDay(it.finishedAtMillis, zone) }
            .map { (day, group) -> dayOf(day, today) to group }
    }

    // A calendar day, not 24 hours, because a daylight saving day has 23 or 25 hours.
    private fun epochDay(millis: Long, zone: ZoneId) =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    private fun dayOf(day: Long, today: Long): SyncCompletedDay = when (day) {
        today -> SyncCompletedDay.Today
        today - 1 -> SyncCompletedDay.Yesterday
        else -> SyncCompletedDay.Date(day)
    }
}
