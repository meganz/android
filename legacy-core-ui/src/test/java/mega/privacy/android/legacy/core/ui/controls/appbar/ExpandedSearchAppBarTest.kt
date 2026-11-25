package mega.privacy.android.legacy.core.ui.controls.appbar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpandedSearchAppBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private var query by mutableStateOf("")
    private val textChanges = mutableListOf<String>()
    private var closeCount = 0
    private val searches = mutableListOf<String>()

    private fun setContent(initialQuery: String = "") {
        query = initialQuery
        composeTestRule.setContent {
            ExpandedSearchAppBar(
                text = query,
                hintId = android.R.string.search_go,
                onSearchTextChange = {
                    textChanges.add(it)
                    query = it
                },
                onCloseClicked = { closeCount++ },
                onSearchClicked = { searches.add(it) },
                elevation = false,
            )
        }
    }

    @Test
    fun `test that the field shows the initial query without calling onSearchTextChange`() {
        setContent("photos")

        composeTestRule.onNode(hasSetTextAction()).assert(hasText("photos"))
        composeTestRule.waitForIdle()
        assertThat(textChanges).isEmpty()
    }

    @Test
    fun `test that onSearchTextChange is called with the full text when the user types`() {
        setContent("pho")

        composeTestRule.onNode(hasSetTextAction()).performTextInput("to")
        composeTestRule.waitForIdle()

        assertThat(textChanges.last()).isEqualTo("photo")
    }

    @Test
    fun `test that the clear button clears the field and sends an empty query`() {
        setContent("photos")

        composeTestRule.onNodeWithTag(SEARCH_TOOLBAR_CLOSE_BUTTON_TEST_TAG).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasSetTextAction()).assert(hasText(""))
        assertThat(textChanges).containsExactly("")
    }

    @Test
    fun `test that the back button calls onCloseClicked without a text change`() {
        setContent("photos")

        composeTestRule.onNodeWithTag(SEARCH_TOOLBAR_BACK_BUTTON_TEST_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(closeCount).isEqualTo(1)
        assertThat(textChanges).isEmpty()
    }

    @Test
    fun `test that onSearchClicked is called with the query when the search key is pressed`() {
        setContent("photos")

        composeTestRule.onNode(hasSetTextAction()).performImeAction()

        assertThat(searches).containsExactly("photos")
    }
}
