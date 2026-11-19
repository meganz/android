package mega.privacy.android.feature.transfers.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompletedTransferBottomSheetHeaderTest {

    @get:Rule
    var composeRule = createComposeRule()

    @Test
    fun `test that header shows correctly`() {
        val completedTransferHeaderUI = CompletedTransferHeaderUI.default

        initComposeRuleContent(completedTransferHeaderUI)

        with(composeRule) {
            onNodeWithTag(TEST_TAG_COMPLETED_TRANSFER_SHEET_HEADER).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_COMPLETED_TRANSFER_IMAGE).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_COMPLETED_TRANSFER_NAME).assertIsDisplayed()
            onNodeWithText(completedTransferHeaderUI.fileName).assertIsDisplayed()
            onNodeWithText(completedTransferHeaderUI.size, substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `test that header shows the upload arrow when the transfer is an upload`() {
        initComposeRuleContent(CompletedTransferHeaderUI.default, isDownload = false)

        composeRule.onNodeWithTag(TEST_TAG_UPLOAD_LEADING_INDICATOR, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(TEST_TAG_DOWNLOAD_LEADING_INDICATOR, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that header shows the download arrow when the transfer is a download`() {
        initComposeRuleContent(CompletedTransferHeaderUI.default, isDownload = true)

        composeRule.onNodeWithTag(TEST_TAG_DOWNLOAD_LEADING_INDICATOR, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that header shows no arrow when the direction is not given`() {
        initComposeRuleContent(CompletedTransferHeaderUI.default)

        composeRule.onNodeWithTag(TEST_TAG_UPLOAD_LEADING_INDICATOR, useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag(TEST_TAG_DOWNLOAD_LEADING_INDICATOR, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun initComposeRuleContent(
        completedTransferHeaderUI: CompletedTransferHeaderUI,
        isDownload: Boolean? = null,
    ) = with(completedTransferHeaderUI) {
        composeRule.setContent {
            CompletedTransferBottomSheetHeader(
                fileName = fileName,
                size = size,
                date = date,
                fileTypeResId = fileTypeResId,
                previewUri = null,
                isDownload = isDownload,
            )
        }
    }
}