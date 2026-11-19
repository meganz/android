package mega.privacy.android.feature.zipbrowser.presentation.extractall.view

import android.os.Build
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllDestination
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllRequest
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllStopReason
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
internal class ZipExtractAllHostTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val snackbarHostState = SnackbarHostState()

    private val resources =
        ApplicationProvider.getApplicationContext<android.content.Context>().resources

    @Test
    fun `test that the started message stays on screen once the start is marked handled`() {
        var isStarted by mutableStateOf(true)
        setContent(isStarted = { isStarted }, onStartedHandled = { isStarted = false })

        composeTestRule.waitForIdle()

        assertThat(isStarted).isFalse()
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message)
            .isEqualTo(resources.getString(sharedR.string.zip_browser_extract_all_started))
    }

    @Test
    fun `test that the already extracting message names the archive once it is marked handled`() {
        var isAlreadyRunning by mutableStateOf(true)
        setContent(
            info = ZipExtractAllInfo(archiveName = "a.zip", fileCount = 2, totalBytes = 10L),
            isAlreadyRunning = { isAlreadyRunning },
            onAlreadyRunningHandled = { isAlreadyRunning = false },
        )

        composeTestRule.waitForIdle()

        assertThat(isAlreadyRunning).isFalse()
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message).isEqualTo(
            resources.getString(sharedR.string.zip_browser_extract_all_progress_title, "a.zip")
        )
    }

    @Test
    fun `test that the result message stays on screen once the result is marked handled`() {
        val stopped = ZipExtractAllResult(
            request = ZipExtractAllRequest(
                archivePath = "/a.zip",
                archiveName = "a.zip",
                destination = ZipExtractAllDestination.Device("content://tree/out"),
            ),
            outcome = ZipExtractAllOutcome.Stopped(ZipExtractAllStopReason.NoConnection),
        )
        var result by mutableStateOf<ZipExtractAllResult?>(stopped)
        setContent(result = { result }, onResultHandled = { result = null })

        composeTestRule.waitForIdle()

        assertThat(result).isNull()
        assertThat(snackbarHostState.currentSnackbarData?.visuals?.message).isNotNull()
    }

    private fun setContent(
        info: ZipExtractAllInfo? = null,
        isStarted: () -> Boolean = { false },
        onStartedHandled: () -> Unit = {},
        isAlreadyRunning: () -> Boolean = { false },
        onAlreadyRunningHandled: () -> Unit = {},
        result: () -> ZipExtractAllResult? = { null },
        onResultHandled: (ZipExtractAllResult) -> Unit = {},
    ) {
        composeTestRule.setContent {
            ZipExtractAllHost(
                info = info,
                showSheet = false,
                onSheetDismissed = {},
                isStarted = isStarted(),
                isAlreadyRunning = isAlreadyRunning(),
                result = result(),
                onExtractToDevice = {},
                onExtractToCloudDrive = {},
                onStartedHandled = onStartedHandled,
                onAlreadyRunningHandled = onAlreadyRunningHandled,
                onResultHandled = onResultHandled,
                onViewCloudDriveFolder = {},
                showMessage = { snackbarHostState.showSnackbar(it) },
            )
        }
    }
}
