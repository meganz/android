package mega.privacy.android.app.presentation.offline.offlinefileinfocompose.view

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.app.presentation.offline.offlinefileinfocompose.model.OfflineFileInfoUiState
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.shared.resources.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith


@RunWith(AndroidJUnit4::class)
class OfflineFileInfoScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that preview is shown if thumbnail is set`() {
        composeTestRule.setContent {
            val nodeInfo = OtherOfflineNodeInformation(
                id = 1,
                handle = "1",
                parentId = 0,
                path = "/path",
                name = "test",
                isFolder = false,
                lastModifiedTime = 1000L
            )

            val uiState = OfflineFileInfoUiState(
                offlineFileInformation = OfflineFileInformation(
                    nodeInfo = nodeInfo,
                    thumbnail = "/path"
                ),
                isLoading = false
            )
            OfflineFileInfoScreen(
                uiState = uiState,
                onBackPressed = { },
                onRemoveFromOffline = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_PREVIEW, true).assertExists()
    }

    @Test
    fun `test that icon and folder info views are shown if node type is folder`() {
        composeTestRule.setContent {
            val nodeInfo = OtherOfflineNodeInformation(
                id = 1,
                handle = "1",
                parentId = 0,
                path = "/path",
                name = "test",
                isFolder = true,
                lastModifiedTime = 1000L
            )

            val uiState = OfflineFileInfoUiState(
                offlineFileInformation = OfflineFileInformation(
                    nodeInfo = nodeInfo,
                    thumbnail = null
                ),
                isLoading = false
            )
            OfflineFileInfoScreen(
                uiState = uiState,
                onBackPressed = { },
                onRemoveFromOffline = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_ICON, true).assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_PREVIEW, true).assertDoesNotExist()
    }

    @Test
    fun `test that alert dialog is shown when remove from offline switch is clicked`() {
        composeTestRule.setContent {
            val nodeInfo = OtherOfflineNodeInformation(
                id = 1,
                handle = "1",
                parentId = 0,
                path = "/path",
                name = "test",
                isFolder = true,
                lastModifiedTime = 1000L
            )

            val uiState = OfflineFileInfoUiState(
                offlineFileInformation = OfflineFileInformation(
                    nodeInfo = nodeInfo,
                    thumbnail = null
                ),
                isLoading = false
            )
            OfflineFileInfoScreen(
                uiState = uiState,
                onBackPressed = { },
                onRemoveFromOffline = { }
            )
        }
        composeTestRule.onNodeWithTag(TEST_TAG_AVAILABLE_OFFLINE_SWITCH, true).performClick()
        composeTestRule.onNodeWithText(R.string.offline_item_deletion_confirmation_title)
            .assertExists()
    }

    @Test
    fun `test that the audio tags are shown when the file has them`() {
        setAudioContent(AudioMetadata(title = "Song name", artist = "Band name", album = "Record name"))

        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_TITLE, true).assertExists()
        composeTestRule.onNodeWithText("Song name").assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ARTIST, true).assertExists()
        composeTestRule.onNodeWithText("Band name").assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ALBUM, true).assertExists()
        composeTestRule.onNodeWithText("Record name").assertExists()
    }

    @Test
    fun `test that only the tags that the file has are shown`() {
        setAudioContent(AudioMetadata(title = "Title", artist = null, album = null))

        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_TITLE, true).assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ARTIST, true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ALBUM, true).assertDoesNotExist()
    }

    @Test
    fun `test that no audio tags are shown when there is no audio metadata`() {
        setAudioContent(null)

        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_TITLE, true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ARTIST, true).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_AUDIO_ALBUM, true).assertDoesNotExist()
    }

    private fun setAudioContent(audioMetadata: AudioMetadata?) {
        composeTestRule.setContent {
            OfflineFileInfoScreen(
                uiState = OfflineFileInfoUiState(
                    offlineFileInformation = OfflineFileInformation(
                        nodeInfo = OtherOfflineNodeInformation(
                            id = 1,
                            handle = "1",
                            parentId = 0,
                            path = "/path",
                            name = "song.mp3",
                            isFolder = false,
                            lastModifiedTime = 1000L
                        ),
                        thumbnail = null
                    ),
                    isLoading = false,
                    audioMetadata = audioMetadata,
                ),
                onBackPressed = { },
                onRemoveFromOffline = { }
            )
        }
    }
}