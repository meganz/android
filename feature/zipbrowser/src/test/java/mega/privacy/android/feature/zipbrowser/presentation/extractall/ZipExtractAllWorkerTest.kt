package mega.privacy.android.feature.zipbrowser.presentation.extractall

import androidx.work.workDataOf
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllWorker.Companion.toRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import org.junit.jupiter.api.Test

/**
 * The work request is all a worker has after the browser that started it is gone, so the request
 * must stay the same after it is converted to work input and back.
 */
class ZipExtractAllWorkerTest {

    @Test
    fun `test that a device request survives the work input`() {
        val request = ZipExtractAllRequest(
            archivePath = "/storage/a.zip",
            archiveName = "a.zip",
            destination = ZipExtractAllDestination.Device("content://tree/primary%3ADownload"),
        )

        assertThat(ZipExtractAllWorker.inputDataOf(request).toRequest()).isEqualTo(request)
    }

    @Test
    fun `test that a Cloud drive request survives the work input`() {
        val request = ZipExtractAllRequest(
            archivePath = "/storage/a.zip",
            archiveName = "a.zip",
            destination = ZipExtractAllDestination.CloudDrive(NodeId(42L)),
        )

        assertThat(ZipExtractAllWorker.inputDataOf(request).toRequest()).isEqualTo(request)
    }

    @Test
    fun `test that work input without a destination is refused`() {
        val input = workDataOf("archive_path" to "/storage/a.zip", "archive_name" to "a.zip")

        assertThat(input.toRequest()).isNull()
    }
}
