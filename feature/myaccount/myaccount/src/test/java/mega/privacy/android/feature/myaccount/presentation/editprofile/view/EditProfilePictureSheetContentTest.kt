package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class EditProfilePictureSheetContentTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val onTakePictureClick = mock<() -> Unit>()
    private val onChoosePictureClick = mock<() -> Unit>()
    private val onChooseFromCloudDriveClick = mock<() -> Unit>()
    private val onDeletePictureClick = mock<() -> Unit>()

    @Test
    fun `test that take picture and choose picture are always displayed`() {
        setContent(canChooseFromCloudDrive = false, canDeletePicture = false)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_take_picture_option)
            .assertIsDisplayed()
        composeTestRule.onNodeWithText(sharedR.string.edit_profile_choose_picture_option)
            .assertIsDisplayed()
    }

    @Test
    fun `test that choose from Cloud drive is displayed when canChooseFromCloudDrive is true`() {
        setContent(canChooseFromCloudDrive = true)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_choose_picture_from_cloud_drive_option)
            .assertIsDisplayed()
    }

    @Test
    fun `test that choose from Cloud drive is hidden when canChooseFromCloudDrive is false`() {
        setContent(canChooseFromCloudDrive = false)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_CLOUD_DRIVE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that delete picture is displayed when canDeletePicture is true`() {
        setContent(canDeletePicture = true)

        composeTestRule.onNodeWithText(sharedR.string.edit_profile_delete_picture_option)
            .assertIsDisplayed()
    }

    @Test
    fun `test that delete picture is hidden when canDeletePicture is false`() {
        setContent(canDeletePicture = false)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_DELETE_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that each option invokes its callback when it is clicked`() {
        setContent(canChooseFromCloudDrive = true, canDeletePicture = true)

        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_TAKE_TAG).performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_CHOOSE_TAG).performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_CLOUD_DRIVE_TAG).performClick()
        composeTestRule.onNodeWithTag(EDIT_PROFILE_PICTURE_DELETE_TAG).performClick()

        verify(onTakePictureClick).invoke()
        verify(onChoosePictureClick).invoke()
        verify(onChooseFromCloudDriveClick).invoke()
        verify(onDeletePictureClick).invoke()
    }

    private fun setContent(
        canChooseFromCloudDrive: Boolean = false,
        canDeletePicture: Boolean = false,
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                EditProfilePictureSheetContent(
                    canChooseFromCloudDrive = canChooseFromCloudDrive,
                    canDeletePicture = canDeletePicture,
                    onTakePictureClick = onTakePictureClick,
                    onChoosePictureClick = onChoosePictureClick,
                    onChooseFromCloudDriveClick = onChooseFromCloudDriveClick,
                    onDeletePictureClick = onDeletePictureClick,
                )
            }
        }
    }
}
