package mega.privacy.android.app.presentation.editProfile

import mega.privacy.android.domain.entity.contacts.UserChatStatus
import java.io.File

/**
 * @property avatarFile to display avatar, it can be null
 * @property avatarColor extract color from bitmap, use default color if bitmap is null
 * @property avatarFileLastModified Avatar file last modified timestamp that will be updated when the avatar file changes.
 * @property firstName
 * @property lastName
 * @property offlineFilesExist
 * @property transfersExist
 * @property isCloudExplorerEnabled True when the user can choose the profile picture from the Cloud drive
 * @property canEditNameAndEmail false for a business sub-user, because only the business
 * administrator can change the name and the email of a business account.
 * @property userChatStatus chat online status of the current user
 * @property dialog dialog to show, or null if no dialog is shown
 */
data class EditProfileState(
    val avatarFile: File? = null,
    val avatarColor: Int = 0,
    val avatarFileLastModified: Long = 0L,
    val firstName: String = "",
    val lastName: String = "",
    val offlineFilesExist: Boolean = false,
    val transfersExist: Boolean = false,
    val isCloudExplorerEnabled: Boolean = false,
    val canEditNameAndEmail: Boolean = true,
    val userChatStatus: UserChatStatus = UserChatStatus.Invalid,
    val dialog: EditProfileDialog? = null,
)

/**
 * Dialogs of the edit profile screen
 */
sealed interface EditProfileDialog {

    /**
     * Dialog to change the first name and the last name
     */
    data object ChangeName : EditProfileDialog

    /**
     * Dialog to change the email
     */
    data object ChangeEmail : EditProfileDialog

    /**
     * Confirmation to delete the avatar
     */
    data object DeletePhoto : EditProfileDialog

    /**
     * Confirmation to remove or modify the verified phone number
     *
     * @property isModify true to modify the phone number, false to remove it
     */
    data class RemovePhoneNumber(val isModify: Boolean) : EditProfileDialog
}
