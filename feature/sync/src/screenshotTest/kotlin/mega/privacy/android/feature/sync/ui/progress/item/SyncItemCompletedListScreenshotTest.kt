package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import java.time.LocalDate
import java.time.ZoneId

class SyncItemCompletedListScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemCompletedDays() {
        CompletedList(daysBody)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemCompletedLongNames() {
        CompletedList(longNamesBody)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncItemCompletedEmpty() {
        CompletedList(SyncItemCompletedBody.Empty)
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncItemCompletedDaysLargeFont() {
        CompletedList(daysBody)
    }
}

@Composable
private fun CompletedList(body: SyncItemCompletedBody) {
    AndroidThemeForPreviews {
        Box(modifier = Modifier.fillMaxSize()) {
            SyncItemCompletedList(body = body, onAction = {})
        }
    }
}

private val daysBody = SyncItemCompletedBody.Days(
    persistentListOf(
        SyncItemCompletedDay(
            day = SyncCompletedDay.Today,
            items = persistentListOf(
                sampleRow(
                    tag = 4,
                    name = "IMG_2041.jpg",
                    direction = SyncTransferDirection.Upload,
                    location = "Camera",
                    sizeBytes = 1_048_576L,
                    finishedAtMillis = localMillis(day = 3, hour = 14, minute = 27),
                ),
                sampleRow(
                    tag = 3,
                    name = "Budget 2026.xlsx",
                    direction = SyncTransferDirection.Download,
                    location = "Documents",
                    sizeBytes = 48_230L,
                    finishedAtMillis = localMillis(day = 3, hour = 14, minute = 25),
                ),
            ),
        ),
        SyncItemCompletedDay(
            day = SyncCompletedDay.Yesterday,
            items = persistentListOf(
                sampleRow(
                    tag = 2,
                    name = "Holiday.mp4",
                    direction = SyncTransferDirection.Upload,
                    location = "",
                    sizeBytes = 734_003_200L,
                    finishedAtMillis = localMillis(day = 2, hour = 9, minute = 5),
                ),
            ),
        ),
        SyncItemCompletedDay(
            day = SyncCompletedDay.Date(LocalDate.of(2026, 9, 28).toEpochDay()),
            items = persistentListOf(
                sampleRow(
                    tag = 1,
                    name = "notes.txt",
                    direction = SyncTransferDirection.Download,
                    location = "Notes",
                    sizeBytes = 512L,
                    finishedAtMillis = localMillis(day = 1, hour = 18, minute = 40),
                ),
            ),
        ),
    ),
)

private val longNamesBody = SyncItemCompletedBody.Days(
    persistentListOf(
        SyncItemCompletedDay(
            day = SyncCompletedDay.Today,
            items = persistentListOf(
                sampleRow(
                    tag = 3,
                    name = "A".repeat(60) + "B".repeat(56) + ".pdf",
                    direction = SyncTransferDirection.Upload,
                    location = "Camera",
                    sizeBytes = 3_145_728L,
                    finishedAtMillis = localMillis(day = 3, hour = 10, minute = 12),
                ),
                sampleRow(
                    tag = 2,
                    name = "Report تقرير السنة final.docx",
                    direction = SyncTransferDirection.Download,
                    location = "Work",
                    sizeBytes = 204_800L,
                    finishedAtMillis = localMillis(day = 3, hour = 9, minute = 48),
                ),
                sampleRow(
                    tag = 1,
                    name = "photo.png",
                    direction = SyncTransferDirection.Upload,
                    location = "F".repeat(60),
                    sizeBytes = 2_048L,
                    finishedAtMillis = localMillis(day = 3, hour = 8, minute = 3),
                ),
            ),
        ),
    ),
)

private fun localMillis(day: Int, hour: Int, minute: Int): Long =
    LocalDate.of(2026, 10, day)
        .atTime(hour, minute)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

private fun sampleRow(
    tag: Int,
    name: String,
    direction: SyncTransferDirection,
    location: String,
    sizeBytes: Long,
    finishedAtMillis: Long,
) = SyncCompletedTransferUiModel(
    tag = tag,
    fileName = name,
    direction = direction,
    location = location,
    sizeBytes = sizeBytes,
    finishedAtMillis = finishedAtMillis,
    averageSpeed = 0L,
)
