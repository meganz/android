package mega.privacy.android.shared.search.presentation.component

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class SearchResultsBarTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onPrev = mock<() -> Unit>()
    private val onNext = mock<() -> Unit>()

    private fun setContent(label: String = "2/5") {
        composeRule.setContent {
            AndroidThemeForPreviews {
                SearchResultsBar(label = label, onPrev = onPrev, onNext = onNext)
            }
        }
    }

    @Test
    fun `test that the label is displayed`() {
        setContent(label = "3/120")

        composeRule.onNodeWithText("3/120").assertIsDisplayed()
    }

    @Test
    fun `test that onPrev is called when the previous button is clicked`() {
        setContent()

        composeRule.onNodeWithTag(SEARCH_RESULTS_BAR_PREVIOUS_TAG).performClick()

        verify(onPrev).invoke()
        verify(onNext, never()).invoke()
    }

    @Test
    fun `test that onNext is called when the next button is clicked`() {
        setContent()

        composeRule.onNodeWithTag(SEARCH_RESULTS_BAR_NEXT_TAG).performClick()

        verify(onNext).invoke()
        verify(onPrev, never()).invoke()
    }
}
