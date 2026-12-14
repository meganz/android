package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.contacts.UserChatStatus
import mega.privacy.android.feature.myaccount.presentation.editprofile.model.EditProfileDialog
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.CHANGE_EMAIL_DIALOG_TAG
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.CHANGE_EMAIL_RESULT_DIALOG_TAG
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.CHANGE_NAME_DIALOG_TAG
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.DELETE_PHOTO_DIALOG_TAG
import mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog.REMOVE_PHONE_NUMBER_DIALOG_TAG
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class EditProfileScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onNavigateBack = mock<() -> Unit>()
    private val onChangeNameClick = mock<() -> Unit>()
    private val onChangeEmailClick = mock<() -> Unit>()
    private val onChangePasswordClick = mock<() -> Unit>()
    private val onPhoneNumberClick = mock<() -> Unit>()
    private val onTakePictureClick = mock<() -> Unit>()
    private val onChoosePictureClick = mock<() -> Unit>()
    private val onChoosePictureFromCloudDriveClick = mock<() -> Unit>()
    private val onDeletePictureClick = mock<() -> Unit>()
    private val onBackUpRecoveryKeyClick = mock<() -> Unit>()
    private val onLogoutClick = mock<() -> Unit>()
    private val onConfirmRemovePhoneNumber = mock<(Boolean) -> Unit>()

    @Test
    fun `test that change name and change email are displayed when canEditNameAndEmail is true`() {
        setContent(canEditNameAndEmail = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_NAME_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_EMAIL_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that change name and change email are hidden when canEditNameAndEmail is false`() {
        setContent(canEditNameAndEmail = false)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_NAME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_EMAIL_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the phone number option shows modify when the phone number is registered`() {
        setContent(isPhoneNumberRegistered = true)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_modify_phone_number_title)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `test that the phone number option shows add when the user can add a phone number`() {
        setContent(canAddPhoneNumber = true)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_add_phone_number_option)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `test that the phone number option is hidden when no phone number action is available`() {
        setContent()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PHONE_NUMBER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that each option invokes its callback when it is clicked`() {
        setContent(canAddPhoneNumber = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_NAME_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_EMAIL_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PASSWORD_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PHONE_NUMBER_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(RECOVERY_KEY_SECTION_BACK_UP_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(LOGOUT_SECTION_BUTTON_TAG).performScrollTo().performClick()

        verify(onChangeNameClick).invoke()
        verify(onChangeEmailClick).invoke()
        verify(onChangePasswordClick).invoke()
        verify(onPhoneNumberClick).invoke()
        verify(onBackUpRecoveryKeyClick).invoke()
        verify(onLogoutClick).invoke()
    }

    @Test
    fun `test that the picture sheet is displayed when change picture is clicked`() {
        setContent()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_SHEET_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_SHEET_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that onTakePictureClick is invoked and the picture sheet closes when take picture is clicked`() {
        setContent()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_TAKE_TAG).performClick()
        composeTestRule.waitForIdle()

        verify(onTakePictureClick).invoke()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_SHEET_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onDeletePictureClick is invoked when delete picture is clicked`() {
        setContent(canDeletePicture = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_DELETE_TAG).performClick()
        composeTestRule.waitForIdle()

        verify(onDeletePictureClick).invoke()
    }

    @Test
    fun `test that onChoosePictureClick is invoked when choose picture is clicked`() {
        setContent(canChoosePictureFromCloudDrive = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_CHOOSE_TAG).performClick()
        composeTestRule.waitForIdle()

        verify(onChoosePictureClick).invoke()
        verifyNoInteractions(onChoosePictureFromCloudDriveClick)
    }

    @Test
    fun `test that onChoosePictureFromCloudDriveClick is invoked when choose from cloud drive is clicked`() {
        setContent(canChoosePictureFromCloudDrive = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_CLOUD_DRIVE_TAG).performClick()
        composeTestRule.waitForIdle()

        verify(onChoosePictureFromCloudDriveClick).invoke()
        verifyNoInteractions(onChoosePictureClick)
    }

    @Test
    fun `test that onTakePictureClick is invoked once when take picture is clicked twice`() {
        setContent()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_CHANGE_PICTURE_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_TAKE_TAG).assertIsDisplayed()
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_TAKE_TAG).performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_TAKE_TAG).performClick()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        verify(onTakePictureClick, times(1)).invoke()
    }

    @Test
    fun `test that onNavigateBack is invoked when the back button is clicked`() {
        setContent()

        composeTestRule.onNodeWithTag(EDIT_PROFILE_HEADER_BACK_TAG).performClick()

        verify(onNavigateBack).invoke()
    }

    @Test
    fun `test that the loading indicator is displayed when isLoading is true`() {
        setContent(isLoading = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_LOADING_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the loading indicator is hidden when isLoading is false`() {
        setContent(isLoading = false)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that no dialog is displayed when dialog is null`() {
        setContent(dialog = null)

        composeTestRule.onNodeWithTag(CHANGE_NAME_DIALOG_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CHANGE_EMAIL_DIALOG_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DELETE_PHOTO_DIALOG_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(REMOVE_PHONE_NUMBER_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the change name dialog is displayed when dialog is ChangeName`() {
        setContent(dialog = EditProfileDialog.ChangeName)

        composeTestRule.onNodeWithTag(CHANGE_NAME_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the change email dialog is displayed when dialog is ChangeEmail`() {
        setContent(dialog = EditProfileDialog.ChangeEmail)

        composeTestRule.onNodeWithTag(CHANGE_EMAIL_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the delete photo dialog is displayed when dialog is DeletePhoto`() {
        setContent(dialog = EditProfileDialog.DeletePhoto)

        composeTestRule.onNodeWithTag(DELETE_PHOTO_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that onConfirmRemovePhoneNumber is invoked with isModify when the remove phone number dialog is confirmed`() {
        setContent(dialog = EditProfileDialog.RemovePhoneNumber(isModify = true))

        composeTestRule.onNodeWithTag(REMOVE_PHONE_NUMBER_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.general_ok).performClick()

        verify(onConfirmRemovePhoneNumber).invoke(true)
    }

    @Test
    fun `test that the change email result dialog is displayed when changeEmailResult is not null`() {
        setContent(changeEmailResult = Result.success("new@example.com"))

        composeTestRule.onNodeWithTag(CHANGE_EMAIL_RESULT_DIALOG_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the change email result dialog is hidden when changeEmailResult is null`() {
        setContent(changeEmailResult = null)

        composeTestRule.onNodeWithTag(CHANGE_EMAIL_RESULT_DIALOG_TAG).assertDoesNotExist()
    }

    private fun setContent(
        canEditNameAndEmail: Boolean = true,
        isPhoneNumberRegistered: Boolean = false,
        canAddPhoneNumber: Boolean = false,
        canDeletePicture: Boolean = false,
        canChoosePictureFromCloudDrive: Boolean = false,
        isLoading: Boolean = false,
        dialog: EditProfileDialog? = null,
        changeEmailResult: Result<String>? = null,
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                EditProfileScreen(
                    avatarFile = null,
                    avatarFileLastModified = 0L,
                    avatarColor = 0xFF2E7D32.toInt(),
                    name = "Alice Anderson",
                    email = "alice@example.com",
                    userChatStatus = UserChatStatus.Online,
                    firstName = "Alice",
                    lastName = "Anderson",
                    canEditNameAndEmail = canEditNameAndEmail,
                    isPhoneNumberRegistered = isPhoneNumberRegistered,
                    canAddPhoneNumber = canAddPhoneNumber,
                    canChoosePictureFromCloudDrive = canChoosePictureFromCloudDrive,
                    canDeletePicture = canDeletePicture,
                    offlineFilesExist = false,
                    transfersExist = false,
                    isLoading = isLoading,
                    dialog = dialog,
                    changeEmailResult = changeEmailResult,
                    onNavigateBack = onNavigateBack,
                    onChangeNameClick = onChangeNameClick,
                    onChangeEmailClick = onChangeEmailClick,
                    onChangePasswordClick = onChangePasswordClick,
                    onPhoneNumberClick = onPhoneNumberClick,
                    onTakePictureClick = onTakePictureClick,
                    onChoosePictureClick = onChoosePictureClick,
                    onChoosePictureFromCloudDriveClick = onChoosePictureFromCloudDriveClick,
                    onDeletePictureClick = onDeletePictureClick,
                    onBackUpRecoveryKeyClick = onBackUpRecoveryKeyClick,
                    onLogoutClick = onLogoutClick,
                    onConfirmChangeName = { _, _ -> },
                    onConfirmChangeEmail = {},
                    onConfirmDeletePhoto = {},
                    onConfirmRemovePhoneNumber = onConfirmRemovePhoneNumber,
                    onDismissDialog = {},
                    onChangeEmailResultShown = {},
                )
            }
        }
    }
}
