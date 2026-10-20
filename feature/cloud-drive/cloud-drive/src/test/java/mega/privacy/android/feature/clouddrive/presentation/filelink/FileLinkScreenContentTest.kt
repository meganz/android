package mega.privacy.android.feature.clouddrive.presentation.filelink

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.publiclink.PublicLinkFile
import mega.privacy.android.feature.clouddrive.presentation.filelink.model.FileLinkContentState
import mega.privacy.android.feature.clouddrive.presentation.filelink.model.FileLinkUiState
import mega.privacy.android.feature.clouddrive.presentation.publiclink.view.DECRYPTION_KEY_DIALOG_TAG
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class FileLinkScreenContentTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that decryption key dialog is displayed when state is DecryptionKeyRequired`() {
        setupComposeContent(
            uiState = FileLinkUiState(
                contentState = FileLinkContentState.DecryptionKeyRequired(
                    url = "https://mega.nz/file/abc",
                    isKeyIncorrect = false,
                )
            )
        )

        composeRule.onNodeWithTag(DECRYPTION_KEY_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that decryption key dialog is displayed when key is incorrect`() {
        setupComposeContent(
            uiState = FileLinkUiState(
                contentState = FileLinkContentState.DecryptionKeyRequired(
                    url = "https://mega.nz/file/abc",
                    isKeyIncorrect = true,
                )
            )
        )

        composeRule.onNodeWithTag(DECRYPTION_KEY_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that expired view is displayed when state is Expired`() {
        setupComposeContent(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Expired)
        )

        composeRule.onNodeWithTag(FILE_LINK_EXPIRED_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that unavailable view is displayed when state is Unavailable`() {
        setupComposeContent(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Unavailable)
        )

        composeRule.onNodeWithTag(FILE_LINK_UNAVAILABLE_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that loading skeleton is displayed when state is Loading`() {
        setupComposeContent(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Loading)
        )

        composeRule.onNodeWithTag(FILE_LINK_LOADING_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that loading skeleton is not displayed when state is Loaded`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = null))

        composeRule.onNodeWithTag(FILE_LINK_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that expired tag is not displayed when state is Loading`() {
        setupComposeContent(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Loading)
        )

        composeRule.onNodeWithTag(FILE_LINK_EXPIRED_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that unavailable tag is not displayed when state is Loading`() {
        setupComposeContent(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Loading)
        )

        composeRule.onNodeWithTag(FILE_LINK_UNAVAILABLE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that duration badge is displayed when state is Loaded with non-empty formattedDuration`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = "2:50"))

        composeRule.onNodeWithTag(FILE_LINK_DURATION_BADGE_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that duration badge is not displayed when state is Loaded with null formattedDuration`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = null))

        composeRule.onNodeWithTag(FILE_LINK_DURATION_BADGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that duration badge is not displayed when state is Loaded with empty formattedDuration`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = ""))

        composeRule.onNodeWithTag(FILE_LINK_DURATION_BADGE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that play button is displayed when state is Loaded with isVideo true`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = "2:50", isVideo = true))

        composeRule.onNodeWithTag(FILE_LINK_PLAY_BUTTON_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that play button is not displayed when state is Loaded with isVideo false`() {
        setupComposeContent(uiState = loadedUiState(formattedDuration = "2:50", isVideo = false))

        composeRule.onNodeWithTag(FILE_LINK_PLAY_BUTTON_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the mini audio player is displayed when state is Unavailable`() {
        setupBottomBar(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Unavailable)
        )

        composeRule.onNodeWithTag(MINI_AUDIO_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the mini audio player is displayed when state is Loading`() {
        setupBottomBar(
            uiState = FileLinkUiState(contentState = FileLinkContentState.Loading)
        )

        composeRule.onNodeWithTag(MINI_AUDIO_PLAYER_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the bottom bar adds no height beyond the navigation bar inset when the mini audio player is hidden`() {
        // No slot is provided, so the bar renders the no-op default of LocalMiniAudioPlayer,
        // which is what a host shows while no audio plays.
        //
        // The bar still reserves the navigation bar inset in this state, so the height asserted
        // below is only zero because this environment reports zero window insets. What the
        // assertion pins is that the bar itself contributes nothing on top of that inset.
        composeRule.setContent {
            AndroidThemeForPreviews {
                FileLinkBottomBar(
                    uiState = FileLinkUiState(contentState = FileLinkContentState.Unavailable),
                    onSaveToMegaClicked = {},
                    onDownloadClicked = {},
                    onAdsNavigate = {},
                )
            }
        }

        val bounds = composeRule.onNodeWithTag(FILE_LINK_BOTTOM_BAR_TAG).getBoundsInRoot()
        assertThat((bounds.bottom - bounds.top).value).isEqualTo(0f)
    }

    private fun loadedUiState(
        formattedDuration: String?,
        isVideo: Boolean = false,
    ): FileLinkUiState {
        val fileNode: PublicLinkFile = mock {
            on { name } doReturn "Hobbiton.mp4"
        }
        return FileLinkUiState(
            contentState = FileLinkContentState.Loaded(
                iconRes = iconPackR.drawable.ic_video_medium_solid,
                thumbnailData = null,
                formattedDuration = formattedDuration,
                isVideo = isVideo,
            ),
            fileNode = fileNode,
        )
    }

    private fun setupComposeContent(uiState: FileLinkUiState) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                FileLinkContent(
                    uiState = uiState,
                    formattedFileSize = "647 MB",
                    onOpenClicked = {},
                    onAction = {},
                    onBack = {},
                )
            }
        }
    }

    /**
     * Renders the bottom bar on its own, because the surrounding screen resolves the transfers
     * widget and the ad container through Hilt and cannot run here. The state must not be
     * [FileLinkContentState.Loaded] for the same reason: that branch composes the ad container.
     */
    private fun setupBottomBar(uiState: FileLinkUiState) {
        composeRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(
                    // The stand-in is given a height so that asserting it is displayed also
                    // proves the bottom bar lays it out, not only that it was composed.
                    LocalMiniAudioPlayer provides { modifier, _ ->
                        Box(
                            modifier
                                .height(MINI_AUDIO_PLAYER_HEIGHT)
                                .testTag(MINI_AUDIO_PLAYER_TAG)
                        )
                    }
                ) {
                    FileLinkBottomBar(
                        uiState = uiState,
                        onSaveToMegaClicked = {},
                        onDownloadClicked = {},
                        onAdsNavigate = {},
                    )
                }
            }
        }
    }
}

private const val MINI_AUDIO_PLAYER_TAG = "file_link_screen_content_test:mini_audio_player"
private val MINI_AUDIO_PLAYER_HEIGHT = 64.dp
