package mega.privacy.android.feature.zipbrowser.presentation.search.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.search.DateFilterOption
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ZipDateFilterRangeMapperTest {

    private val underTest = ZipDateFilterRangeMapper()
    private val zone: ZoneId = ZoneOffset.UTC
    private val now = at(2026, 10, 8, 15, 30)

    @Test
    fun `test that invoke starts Today at midnight`() {
        val range = map(DateFilterOption.Today)

        assertThat(at(2026, 10, 8, 0, 0) in range).isTrue()
        assertThat(at(2026, 10, 7, 23, 59) in range).isFalse()
    }

    @Test
    fun `test that invoke starts Last7Days at midnight seven days ago`() {
        val range = map(DateFilterOption.Last7Days)

        assertThat(at(2026, 10, 1, 0, 0) in range).isTrue()
        assertThat(at(2026, 9, 30, 23, 59) in range).isFalse()
    }

    @Test
    fun `test that invoke starts Last30Days at midnight thirty days ago`() {
        val range = map(DateFilterOption.Last30Days)

        assertThat(at(2026, 9, 8, 0, 0) in range).isTrue()
        assertThat(at(2026, 9, 7, 23, 59) in range).isFalse()
    }

    @Test
    fun `test that invoke starts ThisYear on the first of January`() {
        val range = map(DateFilterOption.ThisYear)

        assertThat(at(2026, 1, 1, 0, 0) in range).isTrue()
        assertThat(at(2025, 12, 31, 23, 59) in range).isFalse()
    }

    @Test
    fun `test that invoke covers the whole of last year for LastYear`() {
        val range = map(DateFilterOption.LastYear)

        assertThat(at(2025, 1, 1, 0, 0) in range).isTrue()
        assertThat(at(2025, 12, 31, 23, 59) in range).isTrue()
        assertThat(at(2026, 1, 1, 0, 0) in range).isFalse()
        assertThat(at(2024, 12, 31, 23, 59) in range).isFalse()
    }

    @Test
    fun `test that invoke covers everything before last year for Older`() {
        val range = map(DateFilterOption.Older)

        assertThat(0L in range).isTrue()
        assertThat(at(2024, 12, 31, 23, 59) in range).isTrue()
        assertThat(at(2025, 1, 1, 0, 0) in range).isFalse()
    }

    @Test
    fun `test that invoke keeps a time slightly in the future for the open ranges`() {
        val future = at(2026, 10, 8, 18, 0)

        listOf(
            DateFilterOption.Today,
            DateFilterOption.Last7Days,
            DateFilterOption.Last30Days,
            DateFilterOption.ThisYear,
        ).forEach { assertThat(future in map(it)).isTrue() }
    }

    private fun map(option: DateFilterOption) =
        underTest(option, now = Instant.ofEpochMilli(now), zone = zone)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
}
