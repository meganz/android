package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import mega.privacy.android.feature.sync.ui.preview.CombinedThemePhoneLandscapePreviews

class SyncActiveListScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListMixed() {
        AndroidThemeForPreviews { MixedList() }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListInProgressOnly() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    row(1, "IMG_2343353.jpg", progressPermille = 750, totalBytes = MB, speed = 4_404_019L),
                    row(
                        2,
                        "IMG_35454654654.jpg",
                        direction = SyncTransferDirection.Download,
                        progressPermille = 200,
                        totalBytes = 3 * MB,
                        speed = 1_153_434L,
                    ),
                    row(3, "Notes.pdf", status = SyncTransferStatus.Starting, progressPermille = 0),
                ),
                inProgressCount = 2,
                queuedCount = 1,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListQueuedOnly() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    queued(1, "IMG_2343243243.jpg"),
                    queued(2, "IMG_2343243244.jpg", direction = SyncTransferDirection.Download),
                    queued(3, "VID_2343243245.mp4"),
                    queued(4, "Budget 2026.xlsx", status = SyncTransferStatus.Retrying),
                    SyncActiveListItem.MoreWaiting(40),
                ),
                inProgressCount = 0,
                queuedCount = 4,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListFooterOnly() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    row(1, "IMG_2343353.jpg", progressPermille = 750, totalBytes = MB, speed = 4_404_019L),
                    row(2, "IMG_2343354.jpg", status = SyncTransferStatus.Completing, progressPermille = 1000),
                    SyncActiveListItem.MoreWaiting(12),
                ),
                inProgressCount = 2,
                queuedCount = 0,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListOverQuota() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    row(1, "IMG_2343353.jpg", progressPermille = 300, hasIssues = true),
                    queued(
                        2,
                        "VID_2343243243.mp4",
                        direction = SyncTransferDirection.Download,
                        status = SyncTransferStatus.OutOfTransferQuota,
                        isTransferOverQuota = true,
                        hasIssues = true,
                    ),
                    queued(
                        3,
                        "IMG_2343243243.jpg",
                        status = SyncTransferStatus.OutOfStorageSpace,
                        isStorageOverQuota = true,
                        hasIssues = true,
                    ),
                ),
                inProgressCount = 1,
                queuedCount = 2,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListPausedRows() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    queued(1, "IMG_2343353.jpg", status = SyncTransferStatus.Paused),
                    queued(
                        2,
                        "VID_2343243243.mp4",
                        direction = SyncTransferDirection.Download,
                        status = SyncTransferStatus.PausedInQueue,
                    ),
                    queued(3, "IMG_2343243243.jpg", status = SyncTransferStatus.PausedInQueue),
                ),
                inProgressCount = 0,
                queuedCount = 3,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveListLongFileNames() {
        AndroidThemeForPreviews {
            ActiveList(
                items = listOf(
                    row(1, LONG_NAME, progressPermille = 450, totalBytes = 48 * MB),
                    row(
                        2,
                        "Holiday photos رحلة الصيف إلى الشاطئ with friends 2026.jpg",
                        direction = SyncTransferDirection.Download,
                        progressPermille = 120,
                    ),
                    queued(3, "Project_archive_without_any_extension_for_this_file_name"),
                    queued(4, LONG_NAME.replaceFirst('A', 'B')),
                ),
                inProgressCount = 2,
                queuedCount = 2,
            )
        }
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncActiveListLargeFont() {
        AndroidThemeForPreviews { MixedList() }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncActiveListLandscape() {
        AndroidThemeForPreviews { MixedList() }
    }

    @Composable
    private fun MixedList() {
        ActiveList(
            items = listOf(
                row(1, "IMG_2343353.jpg", progressPermille = 750, totalBytes = MB, speed = 4_404_019L),
                row(
                    2,
                    "IMG_35454654654.jpg",
                    direction = SyncTransferDirection.Download,
                    progressPermille = 200,
                    totalBytes = 3 * MB,
                    speed = 1_153_434L,
                ),
                row(
                    3,
                    "VID_2343243243.mp4",
                    direction = SyncTransferDirection.Download,
                    progressPermille = 120,
                    totalBytes = 48 * MB,
                    speed = 2_411_725L,
                ),
                row(4, "IMG_2343243243.jpg", progressPermille = 50, totalBytes = 2 * MB, speed = 419_430L),
                row(5, "Backup_2026_10", status = SyncTransferStatus.Completing, progressPermille = 1000),
                queued(6, "IMG_2343243244.jpg"),
                queued(7, "IMG_2343243245.jpg"),
                queued(8, "VID_2343243246.mp4", direction = SyncTransferDirection.Download),
                queued(9, "IMG_2343243247.jpg"),
                SyncActiveListItem.MoreWaiting(163),
            ),
            inProgressCount = 5,
            queuedCount = 4,
        )
    }

    @Composable
    private fun ActiveList(items: List<SyncActiveListItem>, inProgressCount: Int, queuedCount: Int) {
        SyncActiveList(
            body = SyncProgressBody.Transfers(items.toImmutableList()),
            inProgressCount = inProgressCount,
            queuedCount = queuedCount,
        )
    }

    private fun queued(
        tag: Int,
        name: String,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        status: SyncTransferStatus = SyncTransferStatus.Queued,
        isStorageOverQuota: Boolean = false,
        isTransferOverQuota: Boolean = false,
        hasIssues: Boolean = false,
    ) = row(
        tag = tag,
        name = name,
        direction = direction,
        status = status,
        progressPermille = 0,
        speed = 0L,
        isStorageOverQuota = isStorageOverQuota,
        isTransferOverQuota = isTransferOverQuota,
        hasIssues = hasIssues,
    )

    private fun row(
        tag: Int,
        name: String,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        status: SyncTransferStatus = SyncTransferStatus.Transferring,
        progressPermille: Int = 400,
        totalBytes: Long = MB,
        speed: Long = 4_404_019L,
        isStorageOverQuota: Boolean = false,
        isTransferOverQuota: Boolean = false,
        hasIssues: Boolean = false,
    ) = SyncActiveListItem.Row(
        SyncActiveTransferUiModel(
            tag = tag,
            fileName = name,
            direction = direction,
            status = status,
            transferredBytes = totalBytes * progressPermille / 1000,
            totalBytes = totalBytes,
            progressPermille = progressPermille,
            speed = speed,
            etaSeconds = null,
            isOwnPause = false,
            isStorageOverQuota = isStorageOverQuota,
            isTransferOverQuota = isTransferOverQuota,
            hasIssues = hasIssues,
            lastErrorCode = null,
            isDraggable = status != SyncTransferStatus.Completing,
            band = 0,
        )
    )

    private companion object {
        const val MB = 1_048_576L
        val LONG_NAME = "A".repeat(20) + "_holiday_photo_from_the_beach_trip_with_the_whole_family_" +
            "and_friends_in_summer_2026_final_edit_v3" + ".jpg"
    }
}
