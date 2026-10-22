package mega.privacy.android.feature.chat.meeting.onboarding.view

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Weblate reference renders for the meeting onboarding strings that a static render of
 * [MeetingOnboardingContent] does not show.
 *
 * The audio output and permission snackbars animate in from the snackbar host, so
 * [WeblateSnackbarScreenshot] pins a MEGA-styled snackbar over the content instead. The permission
 * education dialog is shown only while a permission is missing, so it is rendered on its own with
 * the same strings.
 */
class WeblateMeetingOnboardingStringsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PermissionsEducationDialog() {
        AndroidThemeForPreviews {
            BasicDialog(
                title = stringResource(sharedR.string.meeting_permission_info),
                description = stringResource(sharedR.string.meeting_permission_info_message),
                positiveButtonText = stringResource(sharedR.string.button_permission_info),
                onPositiveButtonClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PermissionsDeniedSnackbar() {
        Snackbar(
            message = sharedR.string.meeting_required_permissions_warning,
            audioOutput = MeetingAudioOutput.Earpiece,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SpeakerOnSnackbar() {
        Snackbar(
            message = sharedR.string.general_speaker_on,
            audioOutput = MeetingAudioOutput.Speaker,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SpeakerOffSnackbar() {
        Snackbar(
            message = sharedR.string.general_speaker_off,
            audioOutput = MeetingAudioOutput.Earpiece,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun HeadphonesOnSnackbar() {
        Snackbar(
            message = sharedR.string.general_headphone_on,
            audioOutput = MeetingAudioOutput.Headphones,
        )
    }

    @Composable
    private fun Snackbar(@StringRes message: Int, audioOutput: MeetingAudioOutput) {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(snackbarText = stringResource(message)) {
                MeetingOnboardingContent(
                    uiState = MeetingOnboardingUiState.Data(
                        isMicEnabled = true,
                        isCameraEnabled = false,
                        audioOutput = audioOutput,
                        avatar = MeetingOnboardingAvatar.User(
                            imageFile = null,
                            name = "Jane Doe",
                            color = 0xFF00897B.toInt(),
                        ),
                        isPermissionsEducationRequired = false,
                        enterCallEvent = consumed(),
                        audioOutputChangedEvent = consumed(),
                    ),
                    localVideoFrames = emptyFlow(),
                    primaryActionText = "Start meeting",
                    onPrimaryActionClick = {},
                    onMicChange = {},
                    onCameraChange = {},
                    onSpeakerChange = {},
                    onPermissionsEducationShown = {},
                    onAudioOutputChangedEventConsumed = {},
                )
            }
        }
    }
}
