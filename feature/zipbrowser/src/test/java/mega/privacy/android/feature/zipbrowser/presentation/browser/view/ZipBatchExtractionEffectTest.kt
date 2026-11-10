package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import android.content.Context
import android.os.Build
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.domain.entity.zipbrowser.ZipBatchExtractionState
import mega.privacy.android.feature.zipbrowser.model.ZipBatchAction
import mega.privacy.android.feature.zipbrowser.model.ZipBatchProgress
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
internal class ZipBatchExtractionEffectTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val messages = mutableListOf<String>()
    private val uploadedRootPaths = mutableListOf<List<String>>()

    @Test
    fun `test that ZipBatchExtractionEffect reports one saved item when the selected folder holds several files`() {
        setContent(
            ZipBatchProgress(
                action = ZipBatchAction.SaveToDevice(FOLDER_NAME),
                state = ZipBatchExtractionState.Finished(
                    extractedPaths = listOf("Photos/a.jpg", "Photos/b.jpg", "Photos/trip/c.jpg"),
                    failures = emptyMap(),
                    rootPaths = listOf("Photos"),
                ),
            )
        )

        composeTestRule.waitForIdle()
        assertThat(messages).containsExactly(
            context.resources.getQuantityString(
                sharedR.plurals.zip_browser_downloaded_items, 1, 1, FOLDER_NAME,
            )
        )
    }

    @Test
    fun `test that ZipBatchExtractionEffect reports each saved item once when several items are selected`() {
        setContent(
            ZipBatchProgress(
                action = ZipBatchAction.SaveToDevice(FOLDER_NAME),
                state = ZipBatchExtractionState.Finished(
                    extractedPaths = listOf("a.txt", "b.txt", "Docs/c.txt"),
                    failures = emptyMap(),
                    rootPaths = listOf("a.txt", "b.txt", "Docs"),
                ),
            )
        )

        composeTestRule.waitForIdle()
        assertThat(messages).containsExactly(
            context.resources.getQuantityString(
                sharedR.plurals.zip_browser_downloaded_items, 3, 3, FOLDER_NAME,
            )
        )
    }

    @Test
    fun `test that ZipBatchExtractionEffect hands over the roots when an upload finishes`() {
        val rootPaths = listOf("/cache/staging/Photos", "/cache/staging/notes.txt")
        setContent(
            ZipBatchProgress(
                action = ZipBatchAction.UploadToMega,
                state = ZipBatchExtractionState.Finished(
                    extractedPaths = listOf(
                        "/cache/staging/Photos/trip/a.jpg",
                        "/cache/staging/Photos/home/a.jpg",
                        "/cache/staging/notes.txt",
                    ),
                    failures = emptyMap(),
                    rootPaths = rootPaths,
                ),
            )
        )

        composeTestRule.waitForIdle()
        assertThat(uploadedRootPaths).containsExactly(rootPaths)
        assertThat(messages).isEmpty()
    }

    @Test
    fun `test that ZipBatchExtractionEffect hands over nothing when no item of an upload came out`() {
        setContent(
            ZipBatchProgress(
                action = ZipBatchAction.UploadToMega,
                state = ZipBatchExtractionState.Finished(
                    extractedPaths = emptyList(),
                    failures = mapOf(
                        "a.txt" to ZipArchiveException.PasswordRequired,
                    ),
                    rootPaths = emptyList(),
                ),
            )
        )

        composeTestRule.waitForIdle()
        assertThat(uploadedRootPaths).isEmpty()
    }

    private fun setContent(progress: ZipBatchProgress) {
        composeTestRule.setContent {
            ZipBatchExtractionEffect(
                event = triggered(progress),
                onConsumed = {},
                onExtractedForUpload = { uploadedRootPaths.add(it) },
                showMessage = { messages.add(it) },
                resources = context.resources,
            )
        }
    }

    private companion object {
        const val FOLDER_NAME = "Download"
    }
}
