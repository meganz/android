package mega.privacy.android.feature.clouddrive.presentation.clouddrive.view

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeSourceType
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CloudDriveContentTest {

    @ParameterizedTest(name = "when source type is {0}")
    @MethodSource("provideSharedSourceTypes")
    fun `test that sortOptionsSourceType maps shared sources to CLOUD_DRIVE`(
        sourceType: NodeSourceType,
    ) {
        assertThat(sourceType.sortOptionsSourceType()).isEqualTo(NodeSourceType.CLOUD_DRIVE)
    }

    @ParameterizedTest(name = "when source type is {0}")
    @MethodSource("provideNonSharedSourceTypes")
    fun `test that sortOptionsSourceType leaves non-shared sources unchanged`(
        sourceType: NodeSourceType,
    ) {
        assertThat(sourceType.sortOptionsSourceType()).isEqualTo(sourceType)
    }

    private fun provideSharedSourceTypes() = listOf(
        NodeSourceType.INCOMING_SHARES,
        NodeSourceType.OUTGOING_SHARES,
        NodeSourceType.LINKS,
    )

    private fun provideNonSharedSourceTypes() = listOf(
        NodeSourceType.HOME,
        NodeSourceType.CLOUD_DRIVE,
        NodeSourceType.RUBBISH_BIN,
        NodeSourceType.BACKUPS,
        NodeSourceType.FAVOURITES,
        NodeSourceType.DOCUMENTS,
        NodeSourceType.AUDIO,
        NodeSourceType.OTHER,
        NodeSourceType.OFFLINE,
        NodeSourceType.VIDEOS,
        NodeSourceType.SEARCH,
        NodeSourceType.VIDEO_PLAYLISTS,
        NodeSourceType.RECENTS_BUCKET,
        NodeSourceType.TIMELINE,
        NodeSourceType.VIDEO_RECENTLY_WATCHED,
        NodeSourceType.FOLDER_LINK,
        NodeSourceType.FILE_LINK,
        NodeSourceType.CHAT,
        NodeSourceType.MEDIA_PLAYER_DEFAULT,
        NodeSourceType.MEDIA_PLAYER_VERSIONS,
        NodeSourceType.VERSIONS,
        NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER,
        NodeSourceType.MEDIA_PLAYER_ZIP_FILE,
        NodeSourceType.CONTINUE_WHERE_LEFT_OFF,
        NodeSourceType.ZIP_BROWSER,
    )
}
