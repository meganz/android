package mega.privacy.android.feature.texteditor.components.rtf

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.theme.AndroidThemeForPreviews
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class RtfPreviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clickedLinks = mutableListOf<String>()

    private fun setContent(body: String) {
        val document = RtfParser().apply { feed(listOf("{\\rtf1\\ansi $body}")) }.finish().document
        composeRule.setContent {
            AndroidThemeForPreviews {
                RtfPreview(
                    document = document,
                    lazyListState = rememberLazyListState(),
                    onLinkClick = { clickedLinks += it },
                    imagePlaceholder = "Image not supported",
                )
            }
        }
    }

    @Test
    fun `test that paragraphs show their text`() {
        setContent("First {\\b bold} paragraph\\par Second paragraph\\par")

        composeRule.onNodeWithText("First bold paragraph").assertIsDisplayed()
        composeRule.onNodeWithText("Second paragraph").assertIsDisplayed()
    }

    @Test
    fun `test that a list item shows its marker beside its text`() {
        setContent("{\\listtext 1.\\tab}\\pard\\fi-360\\li720 Item\\par")

        composeRule.onNodeWithText("1.").assertIsDisplayed()
        composeRule.onNodeWithText("Item").assertIsDisplayed()
    }

    @Test
    fun `test that a page break shows a divider`() {
        setContent("One\\par\\page Two\\par")

        composeRule.onNodeWithTag(RTF_PAGE_BREAK_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that a table shows the text of its cells`() {
        setContent("\\trowd\\cellx2000\\cellx4000\\intbl Item\\cell Price\\cell\\row\\pard After\\par")

        composeRule.onNodeWithTag(RTF_TABLE_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Item").assertIsDisplayed()
        composeRule.onNodeWithText("Price").assertIsDisplayed()
        composeRule.onNodeWithText("After").assertIsDisplayed()
    }

    @Test
    fun `test that a picture in a format that cannot be shown shows the placeholder`() {
        setContent("{\\pict\\wmetafile8 0100}\\par")

        composeRule.onNodeWithTag(RTF_IMAGE_PLACEHOLDER_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("Image not supported").assertIsDisplayed()
    }

    // Uses `GraphicsMode.Mode.NATIVE` because the default graphics of Robolectric accept any
    // bytes as a picture, and only the native graphics fail to decode bytes that are not an image.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `test that a picture whose data is not an image shows the placeholder`() {
        setContent("{\\pict\\pngblip 00112233}\\par")

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(hasText("Image not supported")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `test that a tap on a link calls onLinkClick with its url`() {
        setContent("{\\field{\\*\\fldinst HYPERLINK \"https://mega.io/\"}{\\fldrslt Open MEGA}}\\par")

        // The text node is as wide as the screen, and only the link at its start takes the tap.
        composeRule.onNode(hasText("Open MEGA")).performTouchInput {
            click(Offset(20f, height / 2f))
        }

        assertThat(clickedLinks).containsExactly("https://mega.io/")
    }

    @Test
    fun `test that a document above the full selection limit shows in the virtualized list`() {
        val paragraphs = (1..600).joinToString("") { "Line $it\\par " }
        setContent(paragraphs)

        composeRule.onNodeWithText("Line 1").assertIsDisplayed()
        composeRule.onNodeWithText("Line 600").assertDoesNotExist()
    }

    @Test
    fun `test that a split table keeps its sideways scroll position when the state is restored`() {
        val cells = (1..8).joinToString("") { "\\cellx${it * 3000}" }
        val row = "\\trowd$cells\\intbl ${"Cell\\cell ".repeat(8)}\\row"
        val document = RtfParser().apply { feed(listOf("{\\rtf1\\ansi ${row.repeat(51)}}")) }.finish().document
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent {
            AndroidThemeForPreviews {
                RtfPreview(
                    document = document,
                    lazyListState = rememberLazyListState(),
                    onLinkClick = {},
                    imagePlaceholder = "Image not supported",
                )
            }
        }
        val table = { composeRule.onAllNodesWithTag(RTF_TABLE_TAG).onFirst() }
        val scrollPosition = {
            table().fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange].value()
        }
        table().performSemanticsAction(SemanticsActions.ScrollBy) { it(300f, 0f) }
        composeRule.waitForIdle()
        assertThat(scrollPosition()).isEqualTo(300f)

        restorationTester.emulateSavedInstanceStateRestore()

        assertThat(scrollPosition()).isEqualTo(300f)
    }
}
