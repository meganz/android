package mega.privacy.android.feature.sync.ui.progress.item

import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.feature.transfers.components.TEST_TAG_COMPLETED_TRANSFER_ITEM
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTransferMoreButtonPressedEvent
import mega.privacy.mobile.analytics.event.SyncProgressCompletedTransferSwipeToClearEvent
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Date
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h1980dp")
internal class SyncItemCompletedListTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val actions = mutableListOf<SyncItemProgressAction>()
    private lateinit var defaultTimeZone: TimeZone

    private val dateDay = SyncCompletedDay.Date(LocalDate.of(2025, 11, 26).toEpochDay())

    private val recordingSlot: SyncCompletedRowActionsSlot = { row, onDismiss ->
        Column(modifier = Modifier.testTag(SLOT_TAG)) {
            BasicText(text = row.fileName, modifier = Modifier.testTag(SLOT_TEXT_TAG))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag(SLOT_DISMISS_TAG)
                    .clickable(onClick = onDismiss),
            )
        }
    }

    @Before
    fun setUp() {
        defaultTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(defaultTimeZone)
    }

    @Test
    fun `test that a header is displayed for each day when the body has several days`() {
        setList(
            days(
                SyncCompletedDay.Today to listOf(row(3)),
                SyncCompletedDay.Yesterday to listOf(row(2)),
                dateDay to listOf(row(1)),
            ),
        )

        listOf(SyncCompletedDay.Today, SyncCompletedDay.Yesterday, dateDay).forEach { day ->
            composeTestRule.onNodeWithTag(completedHeaderTestTag(day)).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the today header shows the today label when the day is today`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))

        assertThat(textsUnder(completedHeaderTestTag(SyncCompletedDay.Today)))
            .containsExactly(fromId(sharedR.string.search_dropdown_chip_filter_type_date_today))
    }

    @Test
    fun `test that the yesterday header shows the yesterday label when the day is yesterday`() {
        setList(days(SyncCompletedDay.Yesterday to listOf(row(3))))

        assertThat(textsUnder(completedHeaderTestTag(SyncCompletedDay.Yesterday)))
            .containsExactly(fromId(sharedR.string.label_yesterday))
    }

    @Test
    fun `test that a date header shows the date of its day when the day is a date`() {
        setList(days(dateDay to listOf(row(3))))

        val texts = textsUnder(completedHeaderTestTag(dateDay))
        assertThat(texts.any { it.contains("2025") }).isTrue()
        assertThat(texts).containsNoneOf(
            fromId(sharedR.string.search_dropdown_chip_filter_type_date_today),
            fromId(sharedR.string.label_yesterday),
        )
    }

    @Test
    fun `test that a row is displayed under the header of its day when the body has several days`() {
        setList(
            days(
                SyncCompletedDay.Today to listOf(row(3), row(2)),
                SyncCompletedDay.Yesterday to listOf(row(1)),
            ),
        )

        val tops = listOf(
            completedHeaderTestTag(SyncCompletedDay.Today),
            completedRowTestTag(3),
            completedRowTestTag(2),
            completedHeaderTestTag(SyncCompletedDay.Yesterday),
            completedRowTestTag(1),
        ).map { topOf(it) }
        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that the rows keep the order of the input when a day has several rows`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3), row(2), row(1))))

        val tops = listOf(3, 2, 1).map { topOf(completedRowTestTag(it)) }
        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that a header has no click action when the list is displayed`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))

        composeTestRule
            .onNodeWithText(fromId(sharedR.string.search_dropdown_chip_filter_type_date_today))
            .assertHasNoClickAction()
    }

    @Test
    fun `test that the row shows the file name and the folder name when the row has both`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))

        assertThat(textsUnder(completedRowTestTag(3))).containsAtLeast("IMG_3.jpg", "Camera")
    }

    @Test
    fun `test that the row shows the size and the time of day when the row finished at a fixed instant`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))

        val activity = composeTestRule.activity
        val expected = "${formatFileSize(2_048L, activity)} · " +
                DateFormat.getTimeFormat(activity).format(Date(FINISHED_AT_MILLIS))
        assertThat(textsUnder(completedRowTestTag(3))).contains(expected)
    }

    @Test
    fun `test that the row shows no date when the row is displayed`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))

        val texts = textsUnder(completedRowTestTag(3))
        assertThat(texts).isNotEmpty()
        assertThat(texts.none { it.contains("2025") }).isTrue()
    }

    @Test
    fun `test that the rows are keyed by tag when a row is added above them`() {
        val state = mutableStateOf(days(SyncCompletedDay.Today to listOf(row(3), row(1))))
        setList(state)
        val before = composeTestRule.onNodeWithTag(completedRowTestTag(3)).fetchSemanticsNode().id

        state.value = days(SyncCompletedDay.Today to listOf(row(4), row(3), row(1)))
        composeTestRule.waitForIdle()

        val after = composeTestRule.onNodeWithTag(completedRowTestTag(3)).fetchSemanticsNode().id
        assertThat(after).isEqualTo(before)
    }

    @Test
    fun `test that a day header is removed when its last row is cleared`() {
        val state = mutableStateOf(
            days(
                SyncCompletedDay.Today to listOf(row(3)),
                SyncCompletedDay.Yesterday to listOf(row(1)),
            ),
        )
        setList(state)

        state.value = days(SyncCompletedDay.Yesterday to listOf(row(1)))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(completedHeaderTestTag(SyncCompletedDay.Today))
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(completedHeaderTestTag(SyncCompletedDay.Yesterday))
            .assertIsDisplayed()
    }

    @Test
    fun `test that swiping a row to the left sends its tag when the swipe passes the threshold`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3), row(1))))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_COMPLETED_TRANSFER_ITEM) and
                    hasAnyAncestor(hasTestTag(completedRowTestTag(1))),
            useUnmergedTree = true,
        ).performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SyncItemProgressAction.ClearCompletedRow(1))
    }

    @Test
    fun `test that the row actions are not composed when no more button was clicked`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))), rowActions = recordingSlot)

        composeTestRule.onNodeWithTag(SLOT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the more button opens the row actions of its row when it is clicked`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))), rowActions = recordingSlot)

        moreButtonOf(3).performClick()

        composeTestRule.onNodeWithTag(SLOT_TEXT_TAG).assertTextEquals("IMG_3.jpg")
    }

    @Test
    fun `test that the more button hands the clicked row to the slot when the list has two rows`() {
        setList(
            days(SyncCompletedDay.Today to listOf(row(3), row(1))),
            rowActions = recordingSlot,
        )

        moreButtonOf(1).performClick()

        composeTestRule.onAllNodes(hasTestTag(SLOT_TAG)).assertCountEquals(1)
        composeTestRule.onNodeWithTag(SLOT_TEXT_TAG).assertTextEquals("IMG_1.jpg")
    }

    @Test
    fun `test that the row actions close when the dismiss callback runs`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))), rowActions = recordingSlot)
        moreButtonOf(3).performClick()
        composeTestRule.onNodeWithTag(SLOT_TAG).assertExists()

        composeTestRule.onNodeWithTag(SLOT_DISMISS_TAG).performClick()

        composeTestRule.onNodeWithTag(SLOT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the row actions close when their row leaves the list`() {
        val state = mutableStateOf(days(SyncCompletedDay.Today to listOf(row(3), row(1))))
        setList(state, rowActions = recordingSlot)
        moreButtonOf(1).performClick()
        composeTestRule.onNodeWithTag(SLOT_TAG).assertExists()

        state.value = days(SyncCompletedDay.Today to listOf(row(3)))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SLOT_TAG).assertDoesNotExist()

        state.value = days(SyncCompletedDay.Today to listOf(row(3), row(1)))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SLOT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the more button does nothing when no slot is given`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))))
        val nodesBefore = allNodeCount()

        moreButtonOf(3).performClick()
        composeTestRule.waitForIdle()

        assertThat(allNodeCount()).isEqualTo(nodesBefore)
        composeTestRule.onNodeWithTag(SYNC_ITEM_COMPLETED_LIST_TAG).assertIsDisplayed()
        assertThat(actions).isEmpty()
    }

    @Test
    fun `test that the loading body shows the loading skeleton and no list when the body is loading`() {
        setList(SyncItemCompletedBody.Loading)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_ITEM_COMPLETED_LIST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SYNC_ITEM_COMPLETED_EMPTY_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that the empty body shows the empty state text and no list when the body is empty`() {
        setList(SyncItemCompletedBody.Empty)

        val title = fromId(sharedR.string.transfers_no_completed_transfers_empty_text)
            .removePrefix("[A]")
            .removeSuffix("[/A]")
        composeTestRule.onNodeWithTag(SYNC_ITEM_COMPLETED_EMPTY_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText(title, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onAllNodes(hasText("[A]", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
        composeTestRule.onNodeWithTag(SYNC_ITEM_COMPLETED_LIST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that swiping a row tracks the swipe to clear event when the swipe passes the threshold`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3), row(1))))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_COMPLETED_TRANSFER_ITEM) and
                    hasAnyAncestor(hasTestTag(completedRowTestTag(1))),
            useUnmergedTree = true,
        ).performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events)
            .containsExactly(SyncProgressCompletedTransferSwipeToClearEvent)
    }

    @Test
    fun `test that the more button tracks the more event when it is clicked`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))), rowActions = recordingSlot)

        moreButtonOf(3).performClick()

        assertThat(analyticsRule.events)
            .containsExactly(SyncProgressCompletedTransferMoreButtonPressedEvent)
    }

    @Test
    fun `test that a slot dismiss tracks no further event when the menu is closed`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3))), rowActions = recordingSlot)
        moreButtonOf(3).performClick()

        composeTestRule.onNodeWithTag(SLOT_DISMISS_TAG).performClick()
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events)
            .containsExactly(SyncProgressCompletedTransferMoreButtonPressedEvent)
    }

    @Test
    fun `test that displaying the list tracks no event when nothing is clicked`() {
        setList(days(SyncCompletedDay.Today to listOf(row(3), row(1))))
        composeTestRule.waitForIdle()

        assertThat(analyticsRule.events).isEmpty()
    }

    private fun setList(
        body: SyncItemCompletedBody,
        rowActions: SyncCompletedRowActionsSlot? = null,
    ) = setList(mutableStateOf(body), rowActions)

    private fun setList(
        state: MutableState<SyncItemCompletedBody>,
        rowActions: SyncCompletedRowActionsSlot? = null,
    ) {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                if (rowActions == null) {
                    SyncItemCompletedList(body = state.value, onAction = { actions.add(it) })
                } else {
                    SyncItemCompletedList(
                        body = state.value,
                        onAction = { actions.add(it) },
                        rowActions = rowActions,
                    )
                }
            }
        }
    }

    private fun moreButtonOf(tag: Int): SemanticsNodeInteraction = composeTestRule.onNode(
        hasAnyAncestor(hasTestTag(completedRowTestTag(tag))) and hasClickAction(),
        useUnmergedTree = true,
    )

    private fun textsUnder(tag: String): List<String> = composeTestRule
        .onAllNodes(
            hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag)),
            useUnmergedTree = true,
        )
        .fetchSemanticsNodes()
        .flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        }

    private fun topOf(tag: String) =
        composeTestRule.onNodeWithTag(tag).getBoundsInRoot().top.value

    private fun allNodeCount() = composeTestRule
        .onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .size

    private fun row(
        tag: Int,
        name: String = "IMG_$tag.jpg",
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        location: String = "Camera",
        sizeBytes: Long = 2_048L,
        finishedAtMillis: Long = FINISHED_AT_MILLIS,
    ) = SyncCompletedTransferUiModel(
        tag = tag,
        fileName = name,
        direction = direction,
        location = location,
        sizeBytes = sizeBytes,
        finishedAtMillis = finishedAtMillis,
        averageSpeed = 0L,
    )

    private fun days(
        vararg pairs: Pair<SyncCompletedDay, List<SyncCompletedTransferUiModel>>,
    ): SyncItemCompletedBody = SyncItemCompletedBody.Days(
        pairs.map { (day, items) ->
            SyncItemCompletedDay(day = day, items = items.toImmutableList())
        }.toImmutableList(),
    )

    @Test
    fun `test that the empty state scrolls when it does not fit`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    SyncItemCompletedList(
                        body = SyncItemCompletedBody.Empty,
                        onAction = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        val title = fromId(sharedR.string.transfers_no_completed_transfers_empty_text)
            .removePrefix("[A]")
            .removeSuffix("[/A]")

        composeTestRule.onNodeWithText(title, useUnmergedTree = true).performScrollTo()
        composeTestRule.onNodeWithText(title, useUnmergedTree = true).assertIsDisplayed()
    }

    private companion object {
        const val FINISHED_AT_MILLIS = 1_760_538_420_000L
        const val SLOT_TAG = "test:row_actions"
        const val SLOT_TEXT_TAG = "test:row_actions_text"
        const val SLOT_DISMISS_TAG = "test:row_actions_dismiss"
    }
}
