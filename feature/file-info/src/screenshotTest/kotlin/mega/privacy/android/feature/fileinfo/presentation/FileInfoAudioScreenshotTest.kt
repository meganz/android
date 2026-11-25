package mega.privacy.android.feature.fileinfo.presentation

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.feature.fileinfo.presentation.model.FileInfoUiState
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The Title, Artist and Album rows each show only when the file has that tag.
 */
class FileInfoAudioScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileInfoAudioAllTags() {
        AudioFileInfo(
            AudioMetadata(title = "American Wedding", artist = "Frank Ocean", album = "nostalgia,ULTRA")
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileInfoAudioNoArtistTag() {
        AudioFileInfo(
            AudioMetadata(title = "American Wedding", artist = null, album = "nostalgia,ULTRA")
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileInfoAudioNoTags() {
        AudioFileInfo(audioMetadata = null)
    }

    @Composable
    private fun AudioFileInfo(audioMetadata: AudioMetadata?) {
        AndroidThemeForPreviews {
            FileInfoScreen(
                uiState = FileInfoUiState(
                    isLoading = false,
                    title = "12 american wedding.mp3",
                    isFile = true,
                    iconRes = iconPackR.drawable.ic_audio_medium_solid,
                    fileTypeName = LocalizedText.StringRes(sharedR.string.file_type_name_mp3_audio),
                    sizeInBytes = 10L * 1024 * 1024,
                    durationText = "3:24",
                    audioMetadata = audioMetadata,
                    creationTime = 1_749_000_000L,
                    modificationTime = 1_749_500_000L,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                    locationFolders = listOf("Media"),
                    accessPermission = AccessPermission.OWNER,
                ),
                nodeHandle = 0L,
                onBack = {},
                onLocationClick = {},
                onNavigate = {},
                onDescriptionChange = {},
                onDisputeTakedown = {},
            )
        }
    }
}
