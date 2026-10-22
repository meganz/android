package mega.privacy.android.feature.sync.domain.usecase.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GroupSyncCompletedTransfersByDayUseCaseTest {

    private lateinit var underTest: GroupSyncCompletedTransfersByDayUseCase

    private val utc = ZoneOffset.UTC
    private val berlin = ZoneId.of("Europe/Berlin")
    private val now = at(utc, 2026, 6, 15, 12)

    @BeforeAll
    fun setUp() {
        underTest = GroupSyncCompletedTransfersByDayUseCase()
    }

    @Test
    fun `test that invoke groups rows finished today under today`() {
        val rows = listOf(
            completed(3, at(utc, 2026, 6, 15, 11, 59)),
            completed(2, at(utc, 2026, 6, 15, 0)),
        )

        assertThat(group(rows, now, utc)).containsExactly(SyncCompletedDay.Today to listOf(3, 2))
    }

    @Test
    fun `test that invoke groups rows finished yesterday under yesterday`() {
        val rows = listOf(
            completed(2, at(utc, 2026, 6, 14, 23, 59, 59, 999)),
            completed(1, at(utc, 2026, 6, 14, 0)),
        )

        assertThat(group(rows, now, utc))
            .containsExactly(SyncCompletedDay.Yesterday to listOf(2, 1))
    }

    @Test
    fun `test that invoke groups older rows by date`() {
        val rows = listOf(
            completed(4, at(utc, 2026, 6, 13, 12)),
            completed(3, at(utc, 2026, 6, 13, 8)),
            completed(2, at(utc, 2026, 6, 1, 9)),
            completed(1, at(utc, 2025, 12, 31, 23, 59)),
        )

        assertThat(group(rows, now, utc)).containsExactly(
            date(2026, 6, 13) to listOf(4, 3),
            date(2026, 6, 1) to listOf(2),
            date(2025, 12, 31) to listOf(1),
        ).inOrder()
    }

    @Test
    fun `test that invoke keeps the newest first order inside and across groups`() {
        val rows = listOf(
            completed(6, at(utc, 2026, 6, 15, 11)),
            completed(5, at(utc, 2026, 6, 15, 9)),
            completed(4, at(utc, 2026, 6, 14, 18)),
            completed(3, at(utc, 2026, 6, 14, 6)),
            completed(2, at(utc, 2026, 6, 13, 20)),
            completed(1, at(utc, 2026, 6, 13, 2)),
        )

        val groups = group(rows, now, utc)

        assertThat(groups.map { it.first }).containsExactly(
            SyncCompletedDay.Today,
            SyncCompletedDay.Yesterday,
            date(2026, 6, 13),
        ).inOrder()
        assertThat(groups.flatMap { it.second }).containsExactly(6, 5, 4, 3, 2, 1).inOrder()
    }

    @Test
    fun `test that invoke splits the rows at the local midnight of the given zone`() {
        val rows = listOf(
            completed(2, at(berlin, 2026, 6, 15, 0)),
            completed(1, at(berlin, 2026, 6, 14, 23, 59, 59, 999)),
        )

        assertThat(group(rows, at(berlin, 2026, 6, 15, 12), berlin)).containsExactly(
            SyncCompletedDay.Today to listOf(2),
            SyncCompletedDay.Yesterday to listOf(1),
        ).inOrder()
    }

    @Test
    fun `test that invoke groups the same instants by the day of the zone it is given`() {
        val rows = listOf(
            completed(2, at(utc, 2026, 6, 11, 0, 30)),
            completed(1, at(utc, 2026, 6, 10, 23, 30)),
        )
        val nowMillis = at(utc, 2026, 6, 11, 12)

        assertThat(group(rows, nowMillis, utc)).containsExactly(
            SyncCompletedDay.Today to listOf(2),
            SyncCompletedDay.Yesterday to listOf(1),
        ).inOrder()
        assertThat(group(rows, nowMillis, ZoneId.of("Asia/Tokyo")))
            .containsExactly(SyncCompletedDay.Today to listOf(2, 1))
        // Now is still June 10 in UTC, so today must also come from the given zone.
        assertThat(group(rows, at(utc, 2026, 6, 10, 23, 45), ZoneId.of("Asia/Tokyo")))
            .containsExactly(SyncCompletedDay.Today to listOf(2, 1))
    }

    @Test
    fun `test that invoke returns no groups for no rows`() {
        assertThat(underTest(emptyList(), now, utc)).isEmpty()
    }

    @Test
    fun `test that invoke keeps the rows of a 23 hour day under that day when the zone springs forward`() {
        val rows = listOf(
            completed(4, at(berlin, 2026, 3, 30, 0)),
            completed(3, at(berlin, 2026, 3, 29, 23, 59, 59, 999)),
            completed(2, at(berlin, 2026, 3, 29, 0)),
            completed(1, at(berlin, 2026, 3, 28, 23, 59, 59, 999)),
        )

        assertThat(group(rows, at(berlin, 2026, 3, 30, 10), berlin)).containsExactly(
            SyncCompletedDay.Today to listOf(4),
            SyncCompletedDay.Yesterday to listOf(3, 2),
            date(2026, 3, 28) to listOf(1),
        ).inOrder()
    }

    @Test
    fun `test that invoke keeps the rows of a 25 hour day under that day when the zone falls back`() {
        val rows = listOf(
            completed(4, at(berlin, 2026, 10, 26, 0)),
            completed(3, at(berlin, 2026, 10, 25, 23, 59, 59, 999)),
            completed(2, at(berlin, 2026, 10, 25, 0)),
            completed(1, at(berlin, 2026, 10, 24, 23, 59, 59, 999)),
        )

        assertThat(group(rows, at(berlin, 2026, 10, 26, 10), berlin)).containsExactly(
            SyncCompletedDay.Today to listOf(4),
            SyncCompletedDay.Yesterday to listOf(3, 2),
            date(2026, 10, 24) to listOf(1),
        ).inOrder()
    }

    @Test
    fun `test that invoke puts rows of one day that are not adjacent into one group`() {
        val rows = listOf(
            completed(4, at(utc, 2026, 6, 15, 10)),
            completed(3, at(utc, 2026, 6, 14, 9)),
            completed(2, at(utc, 2026, 6, 15, 8)),
            completed(1, at(utc, 2026, 6, 10, 7)),
        )

        assertThat(group(rows, now, utc)).containsExactly(
            SyncCompletedDay.Today to listOf(4, 2),
            SyncCompletedDay.Yesterday to listOf(3),
            date(2026, 6, 10) to listOf(1),
        ).inOrder()
    }

    @Test
    fun `test that invoke groups a row finished after now by its own date`() {
        val rows = listOf(
            completed(3, at(utc, 2026, 6, 16, 9)),
            completed(2, at(utc, 2026, 6, 15, 18)),
            completed(1, at(utc, 2026, 6, 15, 9)),
        )

        assertThat(group(rows, now, utc)).containsExactly(
            date(2026, 6, 16) to listOf(3),
            SyncCompletedDay.Today to listOf(2, 1),
        ).inOrder()
    }

    @Test
    fun `test that invoke keeps the groups in the order their first rows have in the input`() {
        val rows = listOf(
            completed(2, at(utc, 2026, 6, 14, 9)),
            completed(1, at(utc, 2026, 6, 15, 10)),
        )

        assertThat(group(rows, now, utc)).containsExactly(
            SyncCompletedDay.Yesterday to listOf(2),
            SyncCompletedDay.Today to listOf(1),
        ).inOrder()
    }

    private fun group(rows: List<SyncCompletedTransfer>, nowMillis: Long, zone: ZoneId) =
        underTest(rows, nowMillis, zone).map { (day, group) -> day to group.map { it.entry.tag } }

    private fun date(year: Int, month: Int, day: Int) =
        SyncCompletedDay.Date(LocalDate.of(year, month, day).toEpochDay())

    private fun at(
        zone: ZoneId,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int = 0,
        second: Int = 0,
        millis: Int = 0,
    ): Long = ZonedDateTime.of(year, month, day, hour, minute, second, millis * 1_000_000, zone)
        .toInstant()
        .toEpochMilli()

    private fun completed(tag: Int, finishedAtMillis: Long) = SyncCompletedTransfer(
        entry = SyncTransferEntry(
            tag = tag,
            direction = SyncTransferDirection.Upload,
            state = TransferState.STATE_COMPLETED,
            fileName = "file$tag.jpg",
            totalBytes = 100,
            transferredBytes = 100,
            speed = 0,
            meanSpeed = 0,
            priority = tag.toLong(),
            notificationNumber = tag.toLong(),
            lastError = null,
            isForeignOverQuota = false,
            path = null,
        ),
        mediaType = SyncMediaType.Image,
        finishedAtMillis = finishedAtMillis,
        batchId = 0,
    )
}
