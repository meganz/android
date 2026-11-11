package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class RemoveAccountDialogTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onRemoveClicked = mock<() -> Unit>()
    private val onDismiss = mock<() -> Unit>()

    private fun setContent() {
        composeRule.setContent {
            RemoveAccountDialog(
                onRemoveClicked = onRemoveClicked,
                onDismiss = onDismiss,
            )
        }
    }

    @Test
    fun `test that a click on the remove button calls onRemoveClicked`() {
        setContent()

        composeRule.onNodeWithTag(RemoveAccountDialogTestTags.REMOVE_BUTTON).performClick()

        verify(onRemoveClicked).invoke()
        verify(onDismiss, never()).invoke()
    }

    @Test
    fun `test that a click on the cancel button calls onDismiss`() {
        setContent()

        composeRule.onNodeWithTag(RemoveAccountDialogTestTags.CANCEL_BUTTON).performClick()

        verify(onDismiss).invoke()
        verify(onRemoveClicked, never()).invoke()
    }
}
