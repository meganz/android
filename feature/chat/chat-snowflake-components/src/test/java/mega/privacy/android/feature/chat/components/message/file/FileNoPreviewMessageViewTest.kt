package mega.privacy.android.feature.chat.components.message.file

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.icon.pack.R as iconPackR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FileNoPreviewMessageViewTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test that file name is shown`() {
        val fileName = "my pdf.pdf"
        initComposeRuleContent(fileName = fileName)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_NAME_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText(fileName).assertExists()
    }

    @Test
    fun `test that file size is shown`() {
        val fileSize = "30 MB"
        initComposeRuleContent(fileSize = fileSize)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_SIZE_TAG, useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText(fileSize).assertExists()
    }

    @Test
    fun `test that file type icon is shown when the resource is set`() {
        initComposeRuleContent(fileTypeResId = iconPackR.drawable.ic_pdf_medium_solid)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that file type icon is not shown when the resource is null`() {
        initComposeRuleContent(fileTypeResId = null)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_TYPE_ICON_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun initComposeRuleContent(
        fileName: String = "my pdf.pdf",
        fileSize: String = "30 MB",
        fileTypeResId: Int? = iconPackR.drawable.ic_pdf_medium_solid,
    ) {
        composeRule.setContent {
            FileNoPreviewMessageView(
                isMine = true,
                fileTypeResId = fileTypeResId,
                fileName = fileName,
                fileSize = fileSize,
            )
        }
    }
}
