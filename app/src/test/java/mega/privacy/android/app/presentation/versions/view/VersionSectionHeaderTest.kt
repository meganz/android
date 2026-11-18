package mega.privacy.android.app.presentation.versions.view

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VersionSectionHeaderTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `test that the header shows the title and the size when the size is not null`() {
        composeTestRule.setContent {
            VersionSectionHeader(title = "Previous versions", size = "4.5 MB")
        }

        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_TITLE_TAG, useUnmergedTree = true)
            .assertTextEquals("Previous versions")
        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_SIZE_TAG, useUnmergedTree = true)
            .assertTextEquals("4.5 MB")
    }

    @Test
    fun `test that the header shows no size when the size is null`() {
        composeTestRule.setContent {
            VersionSectionHeader(title = "Current version", size = null)
        }

        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_TITLE_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_SIZE_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that versionSectionTitle returns the current version title when isCurrentVersion is true`() {
        composeTestRule.setContent {
            VersionSectionHeader(
                title = versionSectionTitle(isCurrentVersion = true, previousVersionsCount = 2),
                size = null,
            )
        }

        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_TITLE_TAG, useUnmergedTree = true)
            .assertTextEquals(fromId(R.string.header_current_section_item))
    }

    @Test
    fun `test that versionSectionTitle returns the previous versions plural when isCurrentVersion is false`() {
        composeTestRule.setContent {
            VersionSectionHeader(
                title = versionSectionTitle(isCurrentVersion = false, previousVersionsCount = 2),
                size = null,
            )
        }

        composeTestRule.onNodeWithTag(VERSION_SECTION_HEADER_TITLE_TAG, useUnmergedTree = true)
            .assertTextEquals(fromPluralId(R.plurals.header_previous_section_item, 2))
    }
}
