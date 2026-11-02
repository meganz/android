package mega.privacy.mobile.home.presentation.home.widget.recents

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.RecentActionBucket
import mega.privacy.android.domain.entity.RecentActionsSharesType
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.mobile.analytics.event.RecentsChildNodeMoreButtonPressedEvent
import mega.privacy.mobile.home.presentation.home.widget.common.HOME_WIDGET_EMPTY_ACTION_TEST_TAG
import mega.privacy.mobile.home.presentation.home.widget.common.HOME_WIDGET_EMPTY_TEXT_TEST_TAG
import mega.privacy.mobile.home.presentation.home.widget.common.HOME_WIDGET_HEADER_TITLE_TEST_TAG
import mega.privacy.mobile.home.presentation.home.widget.recents.RECENTS_MENU_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.RecentsWidgetConstants.WIDGET_MAX_BUCKETS
import mega.privacy.mobile.home.presentation.recents.model.RecentActionTitleText
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiItem
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState
import mega.privacy.mobile.home.presentation.recents.view.DATE_HEADER_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.view.FIRST_LINE_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.view.MENU_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.view.RECENTS_HIDDEN_BUTTON_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.view.RECENTS_HIDDEN_TEXT_TEST_TAG
import mega.privacy.mobile.home.presentation.recents.view.RECENTS_LOADING_TEST_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class RecentsWidgetTest {

    private val composeRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeRule)

    @Test
    fun `test that title is displayed`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(HOME_WIDGET_HEADER_TITLE_TEST_TAG, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `test that items are displayed when list is not empty`() {
        val item1 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item2 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Image.jpg"),
            parentFolderName = LocalizedText.Literal("Photos"),
            timestamp = System.currentTimeMillis() / 1000 - 3600,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item1, item2),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)
            .assertCountEquals(2)
    }

    @Test
    fun `test that date header is displayed when dates change between items`() {
        // Use timestamps that are guaranteed to be on different days
        // 7 days ago and 14 days ago to ensure different date formatting
        val sevenDaysAgo = System.currentTimeMillis() / 1000 - (7 * 86400)
        val fourteenDaysAgo = System.currentTimeMillis() / 1000 - (14 * 86400)

        val item1 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = sevenDaysAgo,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item2 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Image.jpg"),
            parentFolderName = LocalizedText.Literal("Photos"),
            timestamp = fourteenDaysAgo,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item1, item2),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Verify items are displayed
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)
            .assertCountEquals(2)
        // Verify date headers are shown - first item always has a header, second item has one since dates differ
        composeRule.onAllNodesWithTag(DATE_HEADER_TEST_TAG, true)
            .assertCountEquals(2)
    }

    @Test
    fun `test that date header is displayed for first item`() {
        val timestamp = System.currentTimeMillis() / 1000
        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = timestamp,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        // First item should always show a date header
        composeRule.onNodeWithTag(FIRST_LINE_TEST_TAG, true).assertIsDisplayed()
        composeRule.onNodeWithTag(DATE_HEADER_TEST_TAG, true).assertIsDisplayed()
    }

    @Test
    fun `test that multiple items with same date show only one date header`() {
        val timestamp = System.currentTimeMillis() / 1000

        val item1 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document1.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = timestamp,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item2 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document2.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = timestamp, // Same timestamp
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item3 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document3.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = timestamp, // Same timestamp
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item1, item2, item3),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        // All items should be displayed (at least 3 items)
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)
            .assertCountEquals(3)
        // Only one date header should be shown since all items have the same date
        composeRule.onAllNodesWithTag(DATE_HEADER_TEST_TAG, true).assertCountEquals(1)
    }

    @Test
    fun `test that items with different dates show multiple date headers`() {
        // Use timestamps that are guaranteed to be on different days
        // 7, 14, and 21 days ago to ensure different date formatting
        val sevenDaysAgo = System.currentTimeMillis() / 1000 - (7 * 86400)
        val fourteenDaysAgo = System.currentTimeMillis() / 1000 - (14 * 86400)
        val twentyOneDaysAgo = System.currentTimeMillis() / 1000 - (21 * 86400)

        val item1 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Item1.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = sevenDaysAgo,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item2 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Item2.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = fourteenDaysAgo,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )
        val item3 = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Item3.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = twentyOneDaysAgo,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item1, item2, item3),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        // All items should be displayed
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)
            .assertCountEquals(3)
        // Verify date headers are shown - first item always has a header, subsequent items have one if dates differ
        // Since all three items have different dates, we should have 3 date headers
        composeRule.onAllNodesWithTag(DATE_HEADER_TEST_TAG, true)
            .assertCountEquals(3)
    }

    @Test
    fun `test that onFileClicked is called with correct node and INCOMING_SHARES source type when item from incoming shares is clicked`() {
        val mockNode = createMockTypedFileNode(name = "SharedDocument.pdf")
        var clickedNode: TypedFileNode? = null
        var clickedSourceType: NodeSourceType? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("SharedDocument.pdf"),
            parentFolderName = LocalizedText.Literal("Incoming Shares"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = listOf(mockNode),
            parentFolderSharesType = RecentActionsSharesType.INCOMING_SHARES,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { node, sourceType ->
                        clickedNode = node
                        clickedSourceType = sourceType
                    },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedNode).isEqualTo(mockNode)
        assertThat(clickedSourceType).isEqualTo(NodeSourceType.INCOMING_SHARES)
    }

    @Test
    fun `test that onFileClicked is called with CLOUD_DRIVE source type for OUTGOING_SHARES parent folder`() {
        val mockNode = createMockTypedFileNode(name = "OutgoingDocument.pdf")
        var clickedNode: TypedFileNode? = null
        var clickedSourceType: NodeSourceType? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("OutgoingDocument.pdf"),
            parentFolderName = LocalizedText.Literal("Outgoing Shares"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = listOf(mockNode),
            parentFolderSharesType = RecentActionsSharesType.OUTGOING_SHARES,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { node, sourceType ->
                        clickedNode = node
                        clickedSourceType = sourceType
                    },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedNode).isEqualTo(mockNode)
        assertThat(clickedSourceType).isEqualTo(NodeSourceType.CLOUD_DRIVE)
    }

    @Test
    fun `test that onFileClicked is not called when media bucket item is clicked`() {
        val mockNode = createMockTypedFileNode(name = "Image.jpg")
        var clickedNode: TypedFileNode? = null
        var clickedSourceType: NodeSourceType? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.MediaBucketImagesOnly(5),
            parentFolderName = LocalizedText.Literal("Photos"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_image_stack_medium_solid,
            isMediaBucket = true,
            nodes = listOf(mockNode, mockNode),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { node, sourceType ->
                        clickedNode = node
                        clickedSourceType = sourceType
                    },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedNode).isNull()
        assertThat(clickedSourceType).isNull()
    }

    @Test
    fun `test that onFileClicked is not called when firstNode is null for single node item`() {
        var clickedNode: TypedFileNode? = null
        var clickedSourceType: NodeSourceType? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = emptyList(), // Empty nodes list means firstNode will be null
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { node, sourceType ->
                        clickedNode = node
                        clickedSourceType = sourceType
                    },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedNode).isNull()
        assertThat(clickedSourceType).isNull()
    }

    @Test
    fun `test that onBucketClicked is called with correct item when regular bucket item is clicked`() {
        val mockNode1 = createMockTypedFileNode(name = "File1.pdf")
        val mockNode2 = createMockTypedFileNode(name = "File2.pdf")
        val mockNode3 = createMockTypedFileNode(name = "File3.pdf")
        var clickedItem: RecentsUiItem? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.RegularBucket("Presentation.pptx", 3),
            parentFolderName = LocalizedText.Literal("Work"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            isMediaBucket = false,
            nodes = listOf(mockNode1, mockNode2, mockNode3),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onBucketClicked = { clickedItem = it },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedItem).isNotNull()
        assertThat(clickedItem).isEqualTo(item)
        assertThat(clickedItem?.bucket?.id).isEqualTo(item.bucket.id)
        assertThat(clickedItem?.bucket?.nodes).hasSize(3)
    }

    @Test
    fun `test that onMenuClicked is called with correct node and CLOUD_DRIVE source type when menu is clicked on single node item`() {
        val mockNode = createMockTypedFileNode(name = "Document.pdf")
        var clickedNode: TypedFileNode? = null
        var clickedSourceType: NodeSourceType? = null

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = listOf(mockNode),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { node, sourceType ->
                        clickedNode = node
                        clickedSourceType = sourceType
                    },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(MENU_TEST_TAG, true)[0]
            .performClick()

        assertThat(clickedNode).isEqualTo(mockNode)
        assertThat(clickedSourceType).isEqualTo(NodeSourceType.CLOUD_DRIVE)
    }

    @Test
    fun `test that menu button is not displayed for bucket items`() {
        val mockNode = createMockTypedFileNode(name = "Image.jpg")

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.MediaBucketImagesOnly(5),
            parentFolderName = LocalizedText.Literal("Photos"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_image_stack_medium_solid,
            isMediaBucket = true,
            nodes = listOf(mockNode, mockNode),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(MENU_TEST_TAG, true)
            .assertCountEquals(0)
    }

    @Test
    fun `test that onMenuClicked is not called when firstNode is null`() {
        var menuClicked = false

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = emptyList(),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ ->
                        menuClicked = true
                    },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(MENU_TEST_TAG, true)
            .assertCountEquals(0)

        assertThat(menuClicked).isFalse()
    }

    @Test
    fun `test that onWidgetOptionsClicked is called when menu button is clicked`() {
        var optionsClicked = false

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = { optionsClicked = true },
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(RECENTS_MENU_TEST_TAG).performClick()

        assertThat(optionsClicked).isTrue()
    }

    @Test
    fun `test that hidden view is displayed when isHideRecentsEnabled is true`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                        isHideRecentsEnabled = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(RECENTS_HIDDEN_TEXT_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(RECENTS_HIDDEN_BUTTON_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that items are not displayed when isHideRecentsEnabled is true`() {
        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                        isHideRecentsEnabled = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(RECENTS_HIDDEN_TEXT_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onAllNodesWithTag(FIRST_LINE_TEST_TAG, true)
            .assertCountEquals(0)
    }

    @Test
    fun `test that onShowRecentActivity is called when show activity button is clicked`() {
        var showActivityClicked = false

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                        isHideRecentsEnabled = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = { showActivityClicked = true },
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(RECENTS_HIDDEN_BUTTON_TEST_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(showActivityClicked).isTrue()
    }

    @Test
    fun `test that view all button is displayed when there are MAX_BUCKETS items`() {
        val timestamp = System.currentTimeMillis() / 1000
        val items = (0..WIDGET_MAX_BUCKETS).map { index ->
            createMockRecentsUiItem(
                title = RecentActionTitleText.SingleNode("Document$index.pdf"),
                parentFolderName = LocalizedText.Literal("Cloud Drive"),
                timestamp = timestamp,
                icon = IconPackR.drawable.ic_generic_medium_solid,
            )
        }

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = items,
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag(RECENTS_VIEW_ALL_BUTTON_TEST_TAG, true)
            .assertExists()
    }

    @Test
    fun `test that view all button is not displayed when there are fewer than MAX_BUCKETS items`() {
        val timestamp = System.currentTimeMillis() / 1000
        val items = (0..2).map { index ->
            createMockRecentsUiItem(
                title = RecentActionTitleText.SingleNode("Document$index.pdf"),
                parentFolderName = LocalizedText.Literal("Cloud Drive"),
                timestamp = timestamp,
                icon = IconPackR.drawable.ic_generic_medium_solid,
            )
        }

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = items,
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(RECENTS_VIEW_ALL_BUTTON_TEST_TAG)
            .assertCountEquals(0)
    }

    @Test
    fun `test that view all button is not displayed when recents are hidden`() {
        val timestamp = System.currentTimeMillis() / 1000
        val items = (0..3).map { index ->
            createMockRecentsUiItem(
                title = RecentActionTitleText.SingleNode("Document$index.pdf"),
                parentFolderName = LocalizedText.Literal("Cloud Drive"),
                timestamp = timestamp,
                icon = IconPackR.drawable.ic_generic_medium_solid,
            )
        }

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = items,
                        isNodesLoading = false,
                        isHideRecentsEnabled = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(RECENTS_VIEW_ALL_BUTTON_TEST_TAG)
            .assertCountEquals(0)
    }

    @Test
    fun `test that empty view is displayed when isEmpty is true`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(HOME_WIDGET_EMPTY_TEXT_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(HOME_WIDGET_EMPTY_ACTION_TEST_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that empty view is not displayed when loading`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = true,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onAllNodesWithTag(HOME_WIDGET_EMPTY_TEXT_TEST_TAG)
            .assertCountEquals(0)
    }

    @Test
    fun `test that empty view is not displayed when items exist`() {
        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag(HOME_WIDGET_EMPTY_TEXT_TEST_TAG)
            .assertCountEquals(0)
    }

    @Test
    fun `test that onUploadClicked is called when upload button is clicked in empty view`() {
        var uploadClicked = false

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = { uploadClicked = true },
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(HOME_WIDGET_EMPTY_ACTION_TEST_TAG, useUnmergedTree = true)
            .performClick()

        assertThat(uploadClicked).isTrue()
    }

    @Test
    fun `test that empty view is not displayed when isHideRecentsEnabled is true`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                        isHideRecentsEnabled = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onAllNodesWithTag(HOME_WIDGET_EMPTY_TEXT_TEST_TAG)
            .assertCountEquals(0)
    }

    @Test
    fun `test that loading view is shown when isLoading is true`() {
        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = emptyList(),
                        isNodesLoading = true,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag(RECENTS_LOADING_TEST_TAG)
            .assertExists()
    }

    @Test
    fun `test that RecentsChildNodeMoreButtonPressedEvent is tracked when menu button is clicked`() {
        val mockNode = createMockTypedFileNode(name = "Document.pdf")

        val item = createMockRecentsUiItem(
            title = RecentActionTitleText.SingleNode("Document.pdf"),
            parentFolderName = LocalizedText.Literal("Cloud Drive"),
            timestamp = System.currentTimeMillis() / 1000,
            icon = IconPackR.drawable.ic_generic_medium_solid,
            nodes = listOf(mockNode),
            parentFolderSharesType = RecentActionsSharesType.NONE,
        )

        composeRule.setContent {
            AndroidThemeForPreviews {
                RecentsView(
                    uiState = RecentsUiState(
                        recentActionItems = listOf(item),
                        isNodesLoading = false,
                        isHiddenNodeSettingsLoading = false,
                    ),
                    onFileClicked = { _, _ -> },
                    onMenuClicked = { _, _ -> },
                    onWidgetOptionsClicked = {},
                    onShowRecentActivity = {},
                    onUploadClicked = {},
                    onViewAllClicked = {}
                )
            }
        }

        composeRule.waitForIdle()
        analyticsRule.events.clear()

        composeRule.onAllNodesWithTag(MENU_TEST_TAG, true)[0]
            .performClick()

        assertThat(analyticsRule.events).contains(RecentsChildNodeMoreButtonPressedEvent)
        assertThat(analyticsRule.events).hasSize(1)
    }

    private fun createMockTypedFileNode(
        name: String = "testFile.txt",
    ): TypedFileNode = mock {
        on { it.name }.thenReturn(name)
        on { it.id }.thenReturn(NodeId(1L))
        on { it.type }.thenReturn(TextFileTypeInfo("text/plain", "txt"))
    }

    private fun createMockRecentsUiItem(
        title: RecentActionTitleText,
        parentFolderName: LocalizedText,
        timestamp: Long,
        icon: Int = IconPackR.drawable.ic_generic_medium_solid,
        shareIcon: Int? = null,
        isMediaBucket: Boolean = false,
        isUpdate: Boolean = false,
        updatedByText: LocalizedText? = null,
        userName: String? = null,
        isFavourite: Boolean = false,
        nodeLabel: NodeLabel? = null,
        nodes: List<TypedFileNode> = emptyList(),
        parentFolderSharesType: RecentActionsSharesType = RecentActionsSharesType.NONE,
        isSensitive: Boolean = false,
    ): RecentsUiItem {
        val isSingleNode = nodes.size == 1
        val dateTimestamp = Instant.ofEpochSecond(timestamp)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .atStartOfDay(ZoneId.systemDefault())
            .toEpochSecond()
        val mockBucket = RecentActionBucket(
            id = "id1",
            timestamp = timestamp,
            dateTimestamp = dateTimestamp,
            userEmail = "test@example.com",
            parentNodeId = NodeId(1L),
            isUpdate = isUpdate,
            isMedia = isMediaBucket,
            nodes = nodes,
            parentFolderSharesType = parentFolderSharesType,
        )
        return RecentsUiItem(
            title = title,
            icon = icon,
            shareIcon = shareIcon,
            parentFolderName = parentFolderName,
            isMediaBucket = isMediaBucket,
            isUpdate = isUpdate,
            updatedByText = updatedByText,
            userName = userName,
            isFavourite = isFavourite,
            nodeLabel = nodeLabel,
            bucket = mockBucket,
            isSingleNode = isSingleNode,
            isSensitive = isSensitive
        )
    }
}
