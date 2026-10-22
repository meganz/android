package mega.privacy.android.feature.sync.domain.entity.progress

/** The calendar day a completed sync transfer is listed under. */
internal sealed interface SyncCompletedDay {

    /** The day of the `nowMillis` the rows were grouped with. */
    data object Today : SyncCompletedDay

    /** The day before [Today]. */
    data object Yesterday : SyncCompletedDay

    /**
     * Any other day, a day after today included.
     *
     * @property epochDay The day as `LocalDate.toEpochDay()`, in the zone the rows were grouped with
     */
    data class Date(val epochDay: Long) : SyncCompletedDay
}
