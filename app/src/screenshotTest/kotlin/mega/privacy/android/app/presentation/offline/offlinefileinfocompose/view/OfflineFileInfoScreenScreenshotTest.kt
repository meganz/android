package mega.privacy.android.app.presentation.offline.offlinefileinfocompose.view

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.privacy.android.app.presentation.offline.offlinefileinfocompose.model.OfflineFileInfoUiState
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Screenshot tests for the info screen of a file saved for offline use.
 */
class OfflineFileInfoScreenScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun OfflineFileInfoAudioWithTags() {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            OfflineFileInfoScreen(
                uiState = OfflineFileInfoUiState(
                    offlineFileInformation = OfflineFileInformation(
                        nodeInfo = OtherOfflineNodeInformation(
                            id = 1,
                            parentId = 0,
                            handle = "1234",
                            name = "12 american wedding.mp3",
                            isFolder = false,
                            lastModifiedTime = LAST_MODIFIED_TIME,
                            path = "",
                        ),
                        totalSize = 10L * 1024 * 1024,
                    ),
                    isLoading = false,
                    audioMetadata = AudioMetadata(
                        title = "American Wedding",
                        artist = "Frank Ocean",
                        album = "nostalgia,ULTRA",
                    ),
                ),
                onBackPressed = {},
                onRemoveFromOffline = {},
                modifier = Modifier.background(MaterialTheme.colors.background),
            )
        }
    }
}

private const val LAST_MODIFIED_TIME = 1_749_000_000_000L
