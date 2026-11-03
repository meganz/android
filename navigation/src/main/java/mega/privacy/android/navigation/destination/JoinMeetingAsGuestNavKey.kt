package mega.privacy.android.navigation.destination

import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Navigation key of the screen where a user without an account types a name and sets the
 * microphone, the camera and the speaker before joining a meeting as a guest.
 *
 * @property chatId The chat ID of the meeting.
 * @property meetingName The name of the meeting.
 * @property link The meeting link that the user opened.
 */
@Serializable
data class JoinMeetingAsGuestNavKey(
    val chatId: Long,
    val meetingName: String,
    val link: String,
) : NoSessionNavKey.Optional {
    override fun toString() = "JoinMeetingAsGuestNavKey(chatId=$chatId)"
}
