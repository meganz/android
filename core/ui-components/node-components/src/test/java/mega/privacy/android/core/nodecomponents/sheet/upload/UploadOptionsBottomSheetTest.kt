package mega.privacy.android.core.nodecomponents.sheet.upload

import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CloudDriveImportFromAnotherCloudMenuToolbarEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class UploadOptionsBottomSheetTest {
    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val onUploadFilesClicked = mock<() -> Unit>()
    private val onUploadFolderClicked = mock<() -> Unit>()
    private val onScanDocumentClicked = mock<() -> Unit>()
    private val onCaptureClicked = mock<() -> Unit>()
    private val onNewFolderClicked = mock<() -> Unit>()
    private val onNewTextFileClicked = mock<() -> Unit>()
    private val onOpenLinkClicked = mock<() -> Unit>()
    private val onDismissSheet = mock<() -> Unit>()
    private val onImportFromAnotherCloudClicked = mock<() -> Unit>()

    @Test
    fun `test that sheet shows correctly`() {
        initComposeTestRule()

        with(composeTestRule) {
            onNodeWithTag(TEST_TAG_UPLOAD_OPTIONS_SHEET).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_UPLOAD_FILES_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_UPLOAD_FOLDER_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_SCAN_DOCUMENT_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_CAPTURE_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_NEW_FOLDER_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_NEW_TEXT_FILE_ACTION).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_OPEN_LINK_ACTION).assertIsDisplayed()
        }
    }

    @Test
    fun `test that all text items are displayed`() {
        initComposeTestRule()

        with(composeTestRule) {
            onNodeWithText(sharedR.string.upload_bottom_sheet_action_upload_files).assertIsDisplayed()
            onNodeWithText(sharedR.string.upload_bottom_sheet_action_upload_folder).assertIsDisplayed()
            onNodeWithText(sharedR.string.upload_bottom_sheet_action_menu_scan_document).assertIsDisplayed()
            onNodeWithText(sharedR.string.upload_bottom_sheet_action_menu_take_picture).assertIsDisplayed()
            onNodeWithText(sharedR.string.general_new_folder).assertIsDisplayed()
            onNodeWithText(sharedR.string.general_new_text_file).assertIsDisplayed()
        }
    }

    @Test
    fun `test that clicking on upload files option invokes onUploadFilesClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_UPLOAD_FILES_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onUploadFilesClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on upload folder option invokes onUploadFolderClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_UPLOAD_FOLDER_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onUploadFolderClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on scan document option invokes onScanDocumentClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_SCAN_DOCUMENT_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onScanDocumentClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on capture option invokes onCaptureClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_CAPTURE_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onCaptureClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on new folder option invokes onNewFolderClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_NEW_FOLDER_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onNewFolderClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on new text file option invokes onNewTextFileClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_NEW_TEXT_FILE_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onNewTextFileClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that clicking on open link option invokes onOpenLinkClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_OPEN_LINK_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onOpenLinkClicked).invoke()
        verify(onDismissSheet).invoke()
    }

    @Test
    fun `test that import from another cloud option is shown when the callback is given and the migration tool flag is enabled`() {
        initComposeTestRule(
            isMigrationToolEnabled = true,
            onImportFromAnotherCloudClicked = onImportFromAnotherCloudClicked,
        )

        with(composeTestRule) {
            onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION).assertIsDisplayed()
            onNodeWithText(sharedR.string.upload_bottom_sheet_action_import_from_another_cloud)
                .assertIsDisplayed()
        }
    }

    @Test
    fun `test that import from another cloud option is not shown when the migration tool flag is disabled`() {
        initComposeTestRule(
            isMigrationToolEnabled = false,
            onImportFromAnotherCloudClicked = onImportFromAnotherCloudClicked,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION).assertDoesNotExist()
    }

    @Test
    fun `test that import from another cloud option is not shown when the callback is null`() {
        initComposeTestRule(isMigrationToolEnabled = true, onImportFromAnotherCloudClicked = null)

        composeTestRule.onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION).assertDoesNotExist()
    }

    @Test
    fun `test that clicking on import from another cloud option invokes the callback, tracks the event and dismisses the sheet`() {
        initComposeTestRule(
            isMigrationToolEnabled = true,
            onImportFromAnotherCloudClicked = onImportFromAnotherCloudClicked,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onImportFromAnotherCloudClicked).invoke()
        verify(onDismissSheet).invoke()
        assertThat(analyticsRule.events).contains(CloudDriveImportFromAnotherCloudMenuToolbarEvent)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun initComposeTestRule(
        isMigrationToolEnabled: Boolean = false,
        onImportFromAnotherCloudClicked: (() -> Unit)? = null,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                    feature == ApiFeatures.MigrationTool && isMigrationToolEnabled
                }
            ) {
                UploadOptionsBottomSheet(
                    onUploadFilesClicked = onUploadFilesClicked,
                    onUploadFolderClicked = onUploadFolderClicked,
                    onScanDocumentClicked = onScanDocumentClicked,
                    onCaptureClicked = onCaptureClicked,
                    onNewFolderClicked = onNewFolderClicked,
                    onNewTextFileClicked = onNewTextFileClicked,
                    onOpenLinkClicked = onOpenLinkClicked,
                    onDismissSheet = onDismissSheet,
                    onImportFromAnotherCloudClicked = onImportFromAnotherCloudClicked,
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
