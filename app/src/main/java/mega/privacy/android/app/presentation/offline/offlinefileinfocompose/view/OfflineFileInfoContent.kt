package mega.privacy.android.app.presentation.offline.offlinefileinfocompose.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.privacy.android.app.utils.Util
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.shared.resources.R as sharedR

/**
 * To be used inside OfflineFIleInfoScreen
 */
@Composable
internal fun OfflineFileInfoContent(
    offlineFileInformation: OfflineFileInformation,
    audioMetadata: AudioMetadata?,
    onRemoveFromOffline: () -> Unit,
) {
    Column {
        val paddingHorizontal = Modifier.padding(start = paddingStartDefault.dp, end = 16.dp)

        AvailableOfflineView(
            enabled = true,
            available = true,
            onCheckChanged = { checked ->
                if (!checked)
                    onRemoveFromOffline()
            },
            modifier = paddingHorizontal,
        )
        FileInfoContentDivider()

        Spacer(modifier = Modifier.height(10.dp))
        NodeSizeView(
            forFolder = offlineFileInformation.isFolder,
            sizeString = Util.getSizeString(offlineFileInformation.totalSize, LocalContext.current),
            modifier = paddingHorizontal,
        )

        offlineFileInformation.folderInfo?.let {
            FolderContentView(
                numberOfFolders = it.numFolders,
                numberOfFiles = it.numFiles,
                modifier = paddingHorizontal,
            )
        }

        audioMetadata?.title?.let { title ->
            OfflineFileInfoTitledText(
                title = stringResource(sharedR.string.file_info_audio_title_label),
                text = title,
                modifier = paddingHorizontal.testTag(TEST_TAG_AUDIO_TITLE),
            )
        }

        audioMetadata?.artist?.let { artist ->
            OfflineFileInfoTitledText(
                title = stringResource(sharedR.string.file_info_audio_artist_label),
                text = artist,
                modifier = paddingHorizontal.testTag(TEST_TAG_AUDIO_ARTIST),
            )
        }

        audioMetadata?.album?.let { album ->
            OfflineFileInfoTitledText(
                title = stringResource(sharedR.string.file_info_audio_album_label),
                text = album,
                modifier = paddingHorizontal.testTag(TEST_TAG_AUDIO_ALBUM),
            )
        }

        offlineFileInformation.addedTime?.let {
            CreationModificationTimesView(
                creationTimeInSeconds = it,
                modificationTimeInSeconds = null,
                modifier = paddingHorizontal,
            )
        }
    }
}