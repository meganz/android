package mega.privacy.android.feature.sync.ui

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.feature.sync.ui.synclist.folders.SyncFoldersUiState
import mega.privacy.android.feature.sync.ui.synclist.folders.progressOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncFoldersUiStateTest {

    @Test
    fun `test that visibleCardProgress returns the card progress when the sync progress flag is on`() {
        val cardProgress = persistentMapOf(SYNC_ID to progress())

        val underTest = SyncFoldersUiState(
            syncUiItems = persistentListOf(),
            cardProgress = cardProgress,
            isSyncProgressEnabled = true,
        )

        assertThat(underTest.visibleCardProgress).isEqualTo(cardProgress)
    }

    @Test
    fun `test that visibleCardProgress is empty when the sync progress flag is off`() {
        val underTest = SyncFoldersUiState(
            syncUiItems = persistentListOf(),
            cardProgress = persistentMapOf(SYNC_ID to progress()),
            isSyncProgressEnabled = false,
        )

        assertThat(underTest.visibleCardProgress).isEmpty()
    }

    @Test
    fun `test that progressOf returns the entry of a sync or backup card`() {
        listOf(SyncType.TYPE_TWOWAY, SyncType.TYPE_BACKUP).forEach { type ->
            val entry = progress()
            val cardProgress = mapOf(OTHER_SYNC_ID to progress(percent = 7), SYNC_ID to entry)

            assertWithMessage("type $type")
                .that(cardProgress.progressOf(syncUiItem(SYNC_ID, type)))
                .isSameInstanceAs(entry)
        }
    }

    @Test
    fun `test that progressOf returns null for a card that is not a sync`() {
        listOf(
            SyncType.TYPE_CAMERA_UPLOADS,
            SyncType.TYPE_MEDIA_UPLOADS,
            SyncType.TYPE_UNKNOWN,
        ).forEach { type ->
            val cardProgress = mapOf(SYNC_ID to progress())

            assertWithMessage("type $type")
                .that(cardProgress.progressOf(syncUiItem(SYNC_ID, type)))
                .isNull()
        }
    }

    @Test
    fun `test that progressOf returns null for a sync without an entry`() {
        val cardProgress = mapOf(OTHER_SYNC_ID to progress())

        assertThat(cardProgress.progressOf(syncUiItem(SYNC_ID, SyncType.TYPE_TWOWAY))).isNull()
    }

    @Test
    fun `test that shownSyncPauseReason returns the pause reason when the list has a sync or backup`() {
        listOf(SyncType.TYPE_TWOWAY, SyncType.TYPE_BACKUP).forEach { type ->
            val underTest = SyncFoldersUiState(
                syncUiItems = persistentListOf(
                    syncUiItem(OTHER_SYNC_ID, SyncType.TYPE_CAMERA_UPLOADS),
                    syncUiItem(SYNC_ID, type),
                ),
                syncPauseReason = SyncPauseReason.NotCharging,
            )

            assertWithMessage("type $type").that(underTest.shownSyncPauseReason)
                .isEqualTo(SyncPauseReason.NotCharging)
            assertWithMessage("type $type").that(underTest.isWarningBannerDisplayed).isTrue()
        }
    }

    @Test
    fun `test that shownSyncPauseReason is null when the list has only camera or media uploads`() {
        val underTest = SyncFoldersUiState(
            syncUiItems = persistentListOf(
                syncUiItem(SYNC_ID, SyncType.TYPE_CAMERA_UPLOADS),
                syncUiItem(OTHER_SYNC_ID, SyncType.TYPE_MEDIA_UPLOADS),
            ),
            syncPauseReason = SyncPauseReason.NoWifi,
        )

        assertThat(underTest.shownSyncPauseReason).isNull()
        assertThat(underTest.isWarningBannerDisplayed).isFalse()
    }

    @Test
    fun `test that shownSyncPauseReason is null when there is no pause reason`() {
        val underTest = SyncFoldersUiState(
            syncUiItems = persistentListOf(syncUiItem(SYNC_ID, SyncType.TYPE_TWOWAY)),
            syncPauseReason = null,
        )

        assertThat(underTest.shownSyncPauseReason).isNull()
        assertThat(underTest.isWarningBannerDisplayed).isFalse()
    }

    @Test
    fun `test that isWarningBannerDisplayed is true when the storage is over quota`() {
        val underTest = SyncFoldersUiState(
            syncUiItems = persistentListOf(),
            isStorageOverQuota = true,
        )

        assertThat(underTest.isWarningBannerDisplayed).isTrue()
    }

    private fun syncUiItem(id: Long, type: SyncType) = SyncUiItem(
        id = id,
        syncType = type,
        folderPairName = "Folder name",
        status = SyncStatus.SYNCING,
        hasStalledIssues = false,
        deviceStoragePath = "DCIM",
        megaStoragePath = "photos",
        megaStorageNodeId = NodeId(1234L),
        expanded = false,
        uriPath = UriPath("content://com.android.externalstorage.documents/tree/primary%3ADCIM"),
    )

    private fun progress(percent: Int = 42) = SyncCardProgress(
        status = SyncCardStatus.Updating,
        percent = percent,
        itemsLeft = 7,
        uploadSpeed = 300L,
        downloadSpeed = null,
        pauseAction = SyncPauseAction.Pause,
    )
}

private const val SYNC_ID = 3L
private const val OTHER_SYNC_ID = 4L
