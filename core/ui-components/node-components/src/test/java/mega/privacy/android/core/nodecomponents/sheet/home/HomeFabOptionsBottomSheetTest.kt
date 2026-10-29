package mega.privacy.android.core.nodecomponents.sheet.home

import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.onNodeWithText
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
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
import mega.privacy.android.shared.nodes.R as NodesR
import mega.privacy.android.shared.resources.R as sharedResR
import mega.privacy.mobile.analytics.event.HomeImportFromAnotherCloudMenuToolbarEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class HomeFabOptionsBottomSheetTest {
    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val onUploadFilesClicked = mock<() -> Unit>()
    private val onUploadFolderClicked = mock<() -> Unit>()
    private val onImportFromAnotherCloudClicked = mock<() -> Unit>()
    private val onScanDocumentClicked = mock<() -> Unit>()
    private val onCaptureClicked = mock<() -> Unit>()
    private val onCreateNewTextFileClicked = mock<() -> Unit>()
    private val onAddNewSyncClicked = mock<() -> Unit>()
    private val onAddNewBackupClicked = mock<() -> Unit>()
    private val onNewChatClicked = mock<() -> Unit>()
    private val onOpenLinkClicked = mock<() -> Unit>()

    @Test
    fun `test that sheet shows correctly`() {
        initComposeTestRule()

        with(composeTestRule) {
            onNodeWithTag(TEST_TAG_HOME_FAB_OPTIONS_SHEET).assertExists()
            onNodeWithTag(TEST_TAG_UPLOAD_SECTION_HEADER).assertExists()
            onNodeWithTag(TEST_TAG_UPLOAD_FILES_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_UPLOAD_FOLDER_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_SCAN_DOCUMENT_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_CAPTURE_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_NEW_TEXT_FILE_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_SYNC_SECTION_HEADER).assertExists()
            onNodeWithTag(TEST_TAG_ADD_NEW_SYNC_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_ADD_NEW_BACKUP_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_CHAT_SECTION_HEADER).assertExists()
            onNodeWithTag(TEST_TAG_NEW_CHAT_ACTION).assertExists()
            onNodeWithTag(TEST_TAG_OPEN_LINK_ACTION).assertExists()
        }
    }

    @Test
    fun `test that all text items are displayed`() {
        initComposeTestRule()

        with(composeTestRule) {
            onNodeWithText(sharedResR.string.upload_bottom_sheet_action_upload_files).assertExists()
            onNodeWithText(sharedResR.string.upload_bottom_sheet_action_upload_folder).assertExists()
            onNodeWithText(sharedResR.string.upload_bottom_sheet_action_menu_scan_document).assertExists()
            onNodeWithText(sharedResR.string.upload_bottom_sheet_action_menu_take_picture).assertExists()
            onNodeWithText(sharedResR.string.general_new_text_file).assertExists()
            onNodeWithText(sharedResR.string.device_center_sync_add_new_syn_button_option).assertExists()
            onNodeWithText(sharedResR.string.device_center_sync_add_new_backup_button_option).assertExists()
        }
    }

    @Test
    fun `test that section headers are displayed`() {
        initComposeTestRule()

        with(composeTestRule) {
            onNodeWithText(sharedResR.string.general_upload_label).assertExists()
            onNodeWithText(sharedResR.string.settings_section_sync).assertExists()
            onNodeWithText(sharedResR.string.general_chat).assertExists()
            onNodeWithText(NodesR.string.fab_label_new_chat).assertExists()
        }
    }

    @Test
    fun `test that clicking on upload files option invokes onUploadFilesClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_UPLOAD_FILES_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onUploadFilesClicked).invoke()
    }

    @Test
    fun `test that clicking on upload folder option invokes onUploadFolderClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_UPLOAD_FOLDER_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onUploadFolderClicked).invoke()
    }

    @Test
    fun `test that clicking on scan document option invokes onScanDocumentClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_SCAN_DOCUMENT_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onScanDocumentClicked).invoke()
    }

    @Test
    fun `test that clicking on capture option invokes onCaptureClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_CAPTURE_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onCaptureClicked).invoke()
    }

    @Test
    fun `test that clicking on new text file option invokes onCreateNewTextFileClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_NEW_TEXT_FILE_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onCreateNewTextFileClicked).invoke()
    }

    @Test
    fun `test that clicking on add new sync option invokes onAddNewSyncClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_ADD_NEW_SYNC_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onAddNewSyncClicked).invoke()
    }

    @Test
    fun `test that clicking on add new backup option invokes onAddNewBackupClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_ADD_NEW_BACKUP_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onAddNewBackupClicked).invoke()
    }

    @Test
    fun `test that clicking on new chat option invokes onNewChatClicked and onDismissSheet`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_NEW_CHAT_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onNewChatClicked).invoke()
    }

    @Test
    fun `test that clicking on open link option invokes onOpenLinkClicked`() {
        initComposeTestRule()

        composeTestRule.onNodeWithTag(TEST_TAG_OPEN_LINK_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onOpenLinkClicked).invoke()
    }

    @Test
    fun `test that import from another cloud option is shown when the migration tool flag is enabled`() {
        initComposeTestRule(isMigrationToolEnabled = true)

        with(composeTestRule) {
            onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION).assertExists()
            onNodeWithText(sharedResR.string.upload_bottom_sheet_action_import_from_another_cloud)
                .assertExists()
        }
    }

    @Test
    fun `test that import from another cloud option is not shown when the migration tool flag is disabled`() {
        initComposeTestRule(isMigrationToolEnabled = false)

        composeTestRule.onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION).assertDoesNotExist()
    }

    @Test
    fun `test that clicking on import from another cloud option invokes onImportFromAnotherCloudClicked and tracks the event`() {
        initComposeTestRule(isMigrationToolEnabled = true)

        composeTestRule.onNodeWithTag(TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION)
            .performSemanticsAction(SemanticsActions.OnClick)

        verify(onImportFromAnotherCloudClicked).invoke()
        assertThat(analyticsRule.events).contains(HomeImportFromAnotherCloudMenuToolbarEvent)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun initComposeTestRule(isMigrationToolEnabled: Boolean = false) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalFeatureFlagResolver provides FeatureFlagResolver { feature ->
                    feature == ApiFeatures.MigrationTool && isMigrationToolEnabled
                }
            ) {
                HomeFabOptionsBottomSheet(
                    onUploadFilesClicked = onUploadFilesClicked,
                    onUploadFolderClicked = onUploadFolderClicked,
                    onImportFromAnotherCloudClicked = onImportFromAnotherCloudClicked,
                    onScanDocumentClicked = onScanDocumentClicked,
                    onCaptureClicked = onCaptureClicked,
                    onCreateNewTextFileClicked = onCreateNewTextFileClicked,
                    onAddNewSyncClicked = onAddNewSyncClicked,
                    onAddNewBackupClicked = onAddNewBackupClicked,
                    onNewChatClicked = onNewChatClicked,
                    onOpenLinkClicked = onOpenLinkClicked,
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}

