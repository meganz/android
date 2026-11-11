package mega.privacy.android.feature.myaccount.presentation.editprofile.model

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
