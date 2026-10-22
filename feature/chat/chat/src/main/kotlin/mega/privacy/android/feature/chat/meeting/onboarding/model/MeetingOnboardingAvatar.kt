package mega.privacy.android.feature.chat.meeting.onboarding.model

import androidx.compose.runtime.Stable
import java.io.File

/**
 * The avatar that the meeting onboarding shows while the camera is off.
 */
@Stable
sealed interface MeetingOnboardingAvatar {

    /**
     * A guest without an account, who has no avatar.
     */
    data object Guest : MeetingOnboardingAvatar

    /**
     * The avatar of the user who is logged in.
     *
     * @property imageFile The avatar image, or null if the user has no avatar image. The initial
     * of [name] is shown instead.
     * @property name The full name of the user, or null if it is not available.
     * @property color The avatar background colour as an ARGB value, or null if it is not available.
     */
    data class User(
        val imageFile: File?,
        val name: String?,
        val color: Int?,
    ) : MeetingOnboardingAvatar
}
