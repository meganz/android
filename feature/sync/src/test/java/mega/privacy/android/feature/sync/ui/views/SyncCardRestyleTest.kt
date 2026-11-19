package mega.privacy.android.feature.sync.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.ui.model.SyncUiItem
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Uses `GraphicsMode.Mode.NATIVE` because it measures real glyphs. Without real glyphs, the line
 * count and the text width in these tests are not meaningful.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1980dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SyncCardRestyleTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private var expandClicks = 0

    @Test
    fun `test that tapping the header calls the expand callback once`() {
        setCard()

        composeTestRule.onNodeWithText(SYNC_NAME, useUnmergedTree = true).performClick()

        assertThat(expandClicks).isEqualTo(1)
    }

    @Test
    fun `test that tapping the info button calls the expand callback once`() {
        setCard()

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_INFO_BUTTON).performClick()

        assertThat(expandClicks).isEqualTo(1)
    }

    @Test
    fun `test that tapping an action does not call the expand callback`() {
        setCard()

        composeTestRule.onNodeWithText(fromId(sharedR.string.general_open_button))
            .performClick()
        val actions = composeTestRule.onNodeWithText(fromId(sharedR.string.general_open_button))
            .getBoundsInRoot()
        composeTestRule.onNodeWithTag(CARD_TAG).performTouchInput {
            click(Offset(x = 24.dp.toPx(), y = actions.top.toPx() + 8.dp.toPx()))
        }

        assertThat(expandClicks).isEqualTo(0)
    }

    @Test
    fun `test that tapping the panel does not call the expand callback`() {
        setCard(progress = progress(SyncCardStatus.Updating))

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_PROGRESS_PANEL).performClick()

        assertThat(expandClicks).isEqualTo(0)
    }

    @Test
    fun `test that tapping the type line still expands the card when the flag is off`() {
        setCard(isSyncProgressEnabled = false)

        composeTestRule.onNodeWithText(fromId(R.string.sync_two_way), useUnmergedTree = true)
            .performClick()

        assertThat(expandClicks).isEqualTo(1)
    }

    @Test
    fun `test that the info button describes the action by the expanded state`() {
        var expanded by mutableStateOf(false)
        composeTestRule.setContent {
            SyncCard(
                sync = sync(expanded = expanded),
                expandClicked = { expanded = !expanded },
                pauseRunClicked = {},
                removeFolderClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                errorRes = null,
                deviceName = DEVICE_NAME,
                isSyncProgressEnabled = true,
            )
        }

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_INFO_BUTTON)
            .assertContentDescriptionEquals(fromId(sharedR.string.sync_card_details_show))
            .performClick()

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_INFO_BUTTON)
            .assertContentDescriptionEquals(fromId(sharedR.string.sync_card_details_hide))
    }

    @Test
    fun `test that the header click is labelled with the details action`() {
        setCard()

        val onClick = composeTestRule.onNodeWithText(SYNC_NAME)
            .fetchSemanticsNode().config[SemanticsActions.OnClick]

        assertThat(onClick.label).isEqualTo(fromId(sharedR.string.sync_card_details_show))
    }

    @Test
    fun `test that the info button has a touch target of at least 48 dp`() {
        setCard()

        val bounds = composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_INFO_BUTTON).getBoundsInRoot()

        assertThat(bounds.right - bounds.left).isAtLeast(48.dp)
        assertThat(bounds.bottom - bounds.top).isAtLeast(48.dp)
    }

    @Test
    fun `test that a details row is read as one node with its label and value`() {
        setCard(sync = sync(expanded = true))
        val megaLabel = fromId(R.string.sync_folders_mega_storage)
        val deviceLabel = fromId(R.string.sync_folders_device_storage)

        val megaRow = composeTestRule.onNodeWithText(megaLabel).fetchSemanticsNode().config
        val deviceRow = composeTestRule.onNodeWithText(deviceLabel).fetchSemanticsNode().config

        assertThat(megaRow[SemanticsProperties.Text]).hasSize(2)
        assertThat(deviceRow[SemanticsProperties.Text]).hasSize(2)
        assertThat(deviceRow[SemanticsProperties.Role]).isEqualTo(Role.Button)
        assertThat(deviceRow[SemanticsActions.OnClick].label)
            .isEqualTo(fromId(sharedR.string.general_open_button))
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `test that a long sync name uses one line with a middle ellipsis`() {
        val longName = "Quarterly reports and invoices ".repeat(4).take(120)
        setCard(sync = sync(folderPairName = longName))

        val layout = textLayout(longName)

        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.layoutInput.overflow).isEqualTo(TextOverflow.MiddleEllipsis)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `test that a short sync name uses one line`() {
        setCard()

        assertThat(textLayout(SYNC_NAME).lineCount).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 2.0f)
    fun `test that the status line is limited to two lines at the largest font`() {
        // A narrow card, so that the status needs more than two lines and the limit is exercised.
        setCard(
            sync = sync(status = SyncStatus.PAUSED),
            progress = progress(SyncCardStatus.Paused(SyncPauseCause.Condition(SyncPauseReason.NoWifi))),
            modifier = Modifier.width(240.dp),
        )

        val layout = textLayout(fromId(sharedR.string.sync_card_status_paused_no_wifi))

        assertThat(layout.lineCount).isEqualTo(2)
        assertThat(layout.hasVisualOverflow).isTrue()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 2.0f)
    fun `test that the type line uses one line`() {
        setCard(sync = sync(syncType = SyncType.TYPE_BACKUP))

        val layout = textLayout(fromId(sharedR.string.sync_add_new_backup_card_sync_type_text))

        assertThat(layout.lineCount).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `test that every footer action stays on screen at the narrowest supported width`() {
        setCard(progress = progress(SyncCardStatus.Updating), isExclusionsEnabled = true)
        val rootWidth = composeTestRule.onNodeWithTag(CARD_TAG).getBoundsInRoot().right

        listOf(
            sharedR.string.general_open_button,
            sharedR.string.sync_exclusions_card_action,
            R.string.sync_card_pause_sync,
            sharedR.string.sync_stop_sync_button,
        ).forEach {
            val action = composeTestRule.onNodeWithText(fromId(it))
            action.assertIsDisplayed()
            val bounds = action.getBoundsInRoot()
            assertThat(bounds.left).isAtLeast(0.dp)
            assertThat(bounds.right).isAtMost(rootWidth)
            assertThat(bounds.right - bounds.left).isAtLeast(64.dp)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `test that every footer action can be scrolled into view when a stalled card shows five actions`() {
        setCard(sync = sync(hasStalledIssues = true), isExclusionsEnabled = true)
        val rootWidth = composeTestRule.onNodeWithTag(CARD_TAG).getBoundsInRoot().right

        listOf(
            R.string.sync_card_sync_issues_info,
            sharedR.string.general_open_button,
            sharedR.string.sync_exclusions_card_action,
            R.string.sync_card_pause_sync,
            sharedR.string.sync_stop_sync_button,
        ).forEach {
            val action = composeTestRule.onNodeWithText(fromId(it))
            action.performScrollTo().assertIsDisplayed()
            val bounds = action.getBoundsInRoot()
            assertThat(bounds.left).isAtLeast(0.dp)
            assertThat(bounds.right).isAtMost(rootWidth)
        }
    }

    @Test
    fun `test that the details rows follow the design order`() {
        setCard(sync = sync(expanded = true))

        val tops = listOf(
            R.string.sync_folders_device_storage,
            R.string.sync_folders_mega_storage,
            sharedR.string.info_content,
            sharedR.string.info_added,
        ).map {
            composeTestRule.onNodeWithText(fromId(it), useUnmergedTree = true)
                .getBoundsInRoot().top
        }

        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that the contains row joins the content and the size`() {
        setCard(sync = sync(expanded = true))
        val content = fromPluralId(sharedR.plurals.info_num_folders_and_files, 12, 12) +
                fromPluralId(sharedR.plurals.info_num_files, 300, 300)
        val size = formatFileSize(TOTAL_SIZE, composeTestRule.activity)

        composeTestRule.onNodeWithText(
            fromId(sharedR.string.sync_card_details_contains_with_size, content, size),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the details show no total size row`() {
        var isSyncProgressEnabled by mutableStateOf(true)
        composeTestRule.setContent {
            SyncCard(
                sync = sync(expanded = true),
                expandClicked = {},
                pauseRunClicked = {},
                removeFolderClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                errorRes = null,
                deviceName = DEVICE_NAME,
                isSyncProgressEnabled = isSyncProgressEnabled,
            )
        }
        val totalSize = fromId(sharedR.string.info_total_size)

        composeTestRule.onNodeWithText(totalSize, useUnmergedTree = true).assertDoesNotExist()

        isSyncProgressEnabled = false

        composeTestRule.onNodeWithText(totalSize, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `test that tapping a camera uploads card outside the info button still expands it`() {
        setCard(sync = sync(syncType = SyncType.TYPE_CAMERA_UPLOADS))

        composeTestRule.onNodeWithText(
            fromId(sharedR.string.general_camera_uploads),
            useUnmergedTree = true,
        ).performClick()
        assertThat(expandClicks).isEqualTo(1)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_CARD_INFO_BUTTON).performClick()
        assertThat(expandClicks).isEqualTo(2)

        // The blank start of the footer is outside the header, so only a whole-card tap expands.
        val actions = composeTestRule.onNodeWithText(fromId(sharedR.string.general_open_button))
            .getBoundsInRoot()
        composeTestRule.onNodeWithTag(CARD_TAG).performTouchInput {
            click(Offset(x = 24.dp.toPx(), y = actions.top.toPx() + 8.dp.toPx()))
        }
        assertThat(expandClicks).isEqualTo(3)
    }

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeTestRule.onNode(hasText(text), useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    private fun setCard(
        sync: SyncUiItem = sync(),
        progress: SyncCardProgress? = null,
        isSyncProgressEnabled: Boolean = true,
        isExclusionsEnabled: Boolean = false,
        modifier: Modifier = Modifier,
    ) {
        composeTestRule.setContent {
            SyncCard(
                sync = sync,
                expandClicked = { expandClicks++ },
                pauseRunClicked = {},
                removeFolderClicked = {},
                issuesInfoClicked = {},
                onOpenDeviceFolderClicked = {},
                onOpenMegaFolderClicked = {},
                onCameraUploadsSettingsClicked = {},
                isLowBatteryLevel = false,
                isStorageOverQuota = false,
                errorRes = null,
                deviceName = DEVICE_NAME,
                modifier = modifier.testTag(CARD_TAG),
                isExclusionsEnabled = isExclusionsEnabled,
                progress = progress,
                isSyncProgressEnabled = isSyncProgressEnabled,
            )
        }
    }

    private fun sync(
        syncType: SyncType = SyncType.TYPE_TWOWAY,
        folderPairName: String = SYNC_NAME,
        status: SyncStatus = SyncStatus.SYNCING,
        hasStalledIssues: Boolean = false,
        expanded: Boolean = false,
    ) = SyncUiItem(
        id = 1L,
        syncType = syncType,
        folderPairName = folderPairName,
        status = status,
        hasStalledIssues = hasStalledIssues,
        deviceStoragePath = "/storage/emulated/0/Assets",
        megaStoragePath = "/Assets",
        megaStorageNodeId = NodeId(1111L),
        expanded = expanded,
        numberOfFiles = 300,
        numberOfFolders = 12,
        totalSizeInBytes = TOTAL_SIZE,
        creationTime = 1_699_454_365L,
        uriPath = UriPath("content://com.android.externalstorage.documents/document/primary%3AAssets"),
    )

    private fun progress(status: SyncCardStatus) = SyncCardProgress(
        status = status,
        percent = 42,
        itemsLeft = 172,
        uploadSpeed = 4_404_019L,
        downloadSpeed = null,
        pauseAction = SyncPauseAction.Pause,
    )
}

private const val SYNC_NAME = "Assets"
private const val DEVICE_NAME = "Device Name"
private const val CARD_TAG = "sync_card_restyle_test:card"
private const val TOTAL_SIZE = 1_288_490_189L
