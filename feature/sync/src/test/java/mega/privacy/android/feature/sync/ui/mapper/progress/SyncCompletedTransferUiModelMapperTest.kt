package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.finished
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncCompletedTransferUiModelMapperTest {

    private lateinit var underTest: SyncCompletedTransferUiModelMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncCompletedTransferUiModelMapper()
    }

    @Test
    fun `test that invoke keeps the finish time in milliseconds`() {
        val item = finished(entry(tag = 1), finishedAtMillis = 1_727_700_000_123L)

        assertThat(underTest(item.transfer).finishedAtMillis).isEqualTo(1_727_700_000_123L)
    }

    @Test
    fun `test that invoke copies the location from the entry`() {
        val path = "content://com.android.externalstorage.documents/tree/primary%3ASync/Trip/IMG_1.jpg"

        val result = underTest(finished(entry(tag = 1, path = path, location = "Camera")).transfer)

        assertThat(result.location).isEqualTo("Camera")
    }

    @Test
    fun `test that invoke maps a missing location to empty`() {
        val path = "/storage/emulated/0/MEGA Sync/Photos/a.jpg"

        val result = underTest(finished(entry(tag = 1, path = path, location = null)).transfer)

        assertThat(result.location).isEmpty()
    }

    @Test
    fun `test that invoke maps the size and the average speed`() {
        val withoutMeanSpeed = underTest(finished(entry(tag = 1, totalBytes = 2_048L, meanSpeed = 0L)).transfer)
        val withMeanSpeed = underTest(finished(entry(tag = 2, totalBytes = 2_048L, meanSpeed = 512L)).transfer)

        assertThat(withoutMeanSpeed.sizeBytes).isEqualTo(2_048L)
        assertThat(withoutMeanSpeed.averageSpeed).isEqualTo(2_048L)
        assertThat(withMeanSpeed.sizeBytes).isEqualTo(2_048L)
        assertThat(withMeanSpeed.averageSpeed).isEqualTo(512L)
    }

    @Test
    fun `test that invoke keeps the direction and the file name`() {
        val item = finished(
            entry(tag = 1, direction = SyncTransferDirection.Download, fileName = "clip.mp4"),
        )

        val result = underTest(item.transfer)

        assertThat(result.direction).isEqualTo(SyncTransferDirection.Download)
        assertThat(result.fileName).isEqualTo("clip.mp4")
    }

    @Test
    fun `test that invoke copies the path from the entry`() {
        val path = "content://com.android.externalstorage.documents/tree/primary%3ASync/Trip/a#b?c%zz.jpg"

        val result = underTest(finished(entry(tag = 1, path = path)).transfer)

        assertThat(result.path).isEqualTo(path)
    }

    @Test
    fun `test that invoke maps a missing path to empty`() {
        val result = underTest(finished(entry(tag = 1, path = null)).transfer)

        assertThat(result.path).isEmpty()
    }

    @Test
    fun `test that invoke copies the node handle and the parent handle from the entry`() {
        val item = finished(
            entry(tag = 1, direction = SyncTransferDirection.Download, path = "/storage/emulated/0/MEGA Sync/a.jpg")
                .copy(nodeHandle = 11L, parentHandle = 22L),
        )

        val result = underTest(item.transfer)

        assertThat(result.nodeHandle).isEqualTo(11L)
        assertThat(result.parentHandle).isEqualTo(22L)
        assertThat(result.direction).isEqualTo(SyncTransferDirection.Download)
    }

    @Test
    fun `test that invoke maps an entry without handles to minus one`() {
        val result = underTest(finished(entry(tag = 1)).transfer)

        assertThat(result.nodeHandle).isEqualTo(-1L)
        assertThat(result.parentHandle).isEqualTo(-1L)
    }
}
