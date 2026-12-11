package mega.privacy.android.feature.photos.presentation.albums.create

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.dialog.MAX_ALBUM_NAME_LENGTH
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.shared.resources.R as sharedResR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@Config(sdk = [33])
@RunWith(AndroidJUnit4::class)
class CreateAlbumDialogBodyTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var confirmedName: String? = null

    private fun setContent() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CreateAlbumDialogBody(
                    placeholder = "New album",
                    errorText = null,
                    onConfirm = { confirmedName = it },
                    resetErrorMessage = {},
                    onDismiss = {},
                )
            }
        }
    }

    private fun typeAlbumName(name: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextInput(name)
    }

    @Test
    fun `test that create button is enabled when the album name is empty`() {
        setContent()

        composeTestRule.onNodeWithText(sharedResR.string.general_create_label)
            .assertIsEnabled()
            .performClick()

        assertThat(confirmedName).isEmpty()
    }

    @Test
    fun `test that create button is disabled when the album name contains only spaces`() {
        setContent()

        typeAlbumName("     ")

        composeTestRule.onNodeWithText(sharedResR.string.general_create_label)
            .assertIsNotEnabled()
            .performClick()
        assertThat(confirmedName).isNull()
    }

    @Test
    fun `test that create button is enabled when the album name contains text and spaces`() {
        setContent()

        typeAlbumName("  Trip  ")

        composeTestRule.onNodeWithText(sharedResR.string.general_create_label)
            .assertIsEnabled()
            .performClick()
        assertThat(confirmedName).isEqualTo("  Trip  ")
    }

    @Test
    fun `test that typed characters are rejected when the album name is at the maximum length`() {
        setContent()

        typeAlbumName("a".repeat(MAX_ALBUM_NAME_LENGTH))
        typeAlbumName("bcdefghijk")

        composeTestRule.onNodeWithText(sharedResR.string.general_create_label).performClick()
        assertThat(confirmedName).isEqualTo("a".repeat(MAX_ALBUM_NAME_LENGTH))
    }
}
