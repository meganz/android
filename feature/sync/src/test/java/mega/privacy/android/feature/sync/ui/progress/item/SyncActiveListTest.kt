package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h1980dp")
internal class SyncActiveListTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `test that a row is displayed for each transfer in list order`() {
        setList(
            body(row(3), row(1), row(2, status = SyncTransferStatus.Queued)),
            inProgressCount = 2,
            queuedCount = 1,
        )

        val tops = listOf(3, 1, 2).map { tag ->
            composeTestRule.onNodeWithTag(rowTag(tag)).assertIsDisplayed()
            topOf(rowTag(tag))
        }
        assertThat(tops).isInStrictOrder()
    }

    @Test
    fun `test that the in progress header shows the count from the state`() {
        setList(body(row(1), row(2)), inProgressCount = 2, queuedCount = 0)

        headerText(
            TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER,
            fromId(sharedR.string.sync_progress_in_progress_header, "2"),
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the queued header counts the files that have no row`() {
        setList(
            body(row(1, status = SyncTransferStatus.Queued), SyncActiveListItem.MoreWaiting(166)),
            inProgressCount = 0,
            queuedCount = 170,
        )

        headerText(
            TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER,
            fromId(sharedR.string.sync_progress_queued_header, "170"),
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the counts are grouped for the locale`() {
        setList(body(row(1)), inProgressCount = 1_309, queuedCount = 0)

        headerText(
            TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER,
            fromId(sharedR.string.sync_progress_in_progress_header, "1,309"),
        ).assertIsDisplayed()
    }

    @Test
    fun `test that no in progress header is displayed when no row is in progress`() {
        setList(
            body(
                row(1, status = SyncTransferStatus.Queued),
                row(2, status = SyncTransferStatus.Queued),
            ),
            inProgressCount = 0,
            queuedCount = 2,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER).assertExists()
    }

    @Test
    fun `test that no queued header is displayed when no row is queued and no file waits`() {
        setList(body(row(1), row(2)), inProgressCount = 2, queuedCount = 0)

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER).assertExists()
    }

    @Test
    fun `test that SyncActiveList shows no queued header when only the footer is present`() {
        setList(
            body(row(1), row(2), SyncActiveListItem.MoreWaiting(4)),
            inProgressCount = 2,
            queuedCount = 0,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_MORE_WAITING).assertIsDisplayed()
        assertThat(topOf(TEST_TAG_SYNC_ACTIVE_MORE_WAITING)).isGreaterThan(topOf(rowTag(2)))
    }

    @Test
    fun `test that an in progress row shows the percent then the size then the speed`() {
        setList(body(row(7)), inProgressCount = 1, queuedCount = 0)
        val context = composeTestRule.activity
        val size = fromId(
            sharedR.string.transfers_completed_transfer_size_indicator,
            formatFileSize(419_430L, context),
            formatFileSize(1_048_576L, context),
        )

        val subtitle = subtitleOf(7)

        assertThat(subtitle).startsWith("40% · ")
        assertThat(subtitle.indexOf(size)).isGreaterThan("40% · ".length - 1)
        assertThat(subtitle).endsWith(fromId(sharedR.string.label_file_upload_speed_mega_byte, "4.2"))
    }

    @Test
    fun `test that an in progress row shows a progress line and a queued row does not`() {
        setList(
            body(row(1), row(2, status = SyncTransferStatus.Queued)),
            inProgressCount = 1,
            queuedCount = 1,
        )

        nodeUnderRow(1, TEST_TAG_SYNC_ACTIVE_ROW_PROGRESS).assertExists()
        nodeUnderRow(2, TEST_TAG_SYNC_ACTIVE_ROW_PROGRESS).assertDoesNotExist()
    }

    @Test
    fun `test that a queued row shows only the queued label`() {
        setList(body(row(1, status = SyncTransferStatus.Queued)), inProgressCount = 0, queuedCount = 1)

        assertThat(subtitleOf(1))
            .isEqualTo(fromId(sharedR.string.camera_uploads_progress_screen_label_transfer_queued))
    }

    @Test
    fun `test that an upload row shows the up arrow and a download row shows the down arrow`() {
        setList(
            body(row(1), row(2, direction = SyncTransferDirection.Download)),
            inProgressCount = 2,
            queuedCount = 0,
        )

        nodeUnderRow(1, TEST_TAG_SYNC_ACTIVE_ROW_UPLOAD_ARROW).assertExists()
        nodeUnderRow(1, TEST_TAG_SYNC_ACTIVE_ROW_DOWNLOAD_ARROW).assertDoesNotExist()
        nodeUnderRow(2, TEST_TAG_SYNC_ACTIVE_ROW_DOWNLOAD_ARROW).assertExists()
        nodeUnderRow(2, TEST_TAG_SYNC_ACTIVE_ROW_UPLOAD_ARROW).assertDoesNotExist()
    }

    @Test
    fun `test that a row over the storage quota shows the storage quota label`() {
        setList(
            body(
                row(
                    1,
                    status = SyncTransferStatus.OutOfStorageSpace,
                    isStorageOverQuota = true,
                    hasIssues = true,
                ),
            ),
            inProgressCount = 0,
            queuedCount = 1,
        )

        assertThat(subtitleOf(1))
            .isEqualTo(fromId(sharedR.string.camera_uploads_progress_screen_label_storage_over_quota))
    }

    @Test
    fun `test that a download row over the transfer quota shows the transfer quota label`() {
        setList(
            body(
                row(
                    1,
                    direction = SyncTransferDirection.Download,
                    status = SyncTransferStatus.OutOfTransferQuota,
                    isTransferOverQuota = true,
                    hasIssues = true,
                ),
                row(2, status = SyncTransferStatus.Queued),
            ),
            inProgressCount = 0,
            queuedCount = 2,
        )
        val label = fromId(sharedR.string.camera_uploads_progress_screen_label_transfer_over_quota)

        assertThat(subtitleOf(1)).isEqualTo(label)
        assertThat(subtitleOf(2)).isNotEqualTo(label)
    }

    @Test
    fun `test that a paused row shows the paused label`() {
        setList(
            body(row(1), row(2, status = SyncTransferStatus.Paused)),
            inProgressCount = 1,
            queuedCount = 1,
        )

        assertThat(subtitleOf(2))
            .isEqualTo(fromId(sharedR.string.camera_uploads_progress_screen_label_transfer_paused))
        assertThat(topOf(rowTag(2))).isGreaterThan(topOf(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER))
    }

    @Test
    fun `test that a completing row is in progress and shows the completing label`() {
        setList(
            body(
                row(1, status = SyncTransferStatus.Queued),
                row(2, status = SyncTransferStatus.Completing, progressPermille = 1000),
            ),
            inProgressCount = 1,
            queuedCount = 1,
        )

        val rowTop = topOf(rowTag(2))
        assertThat(rowTop).isGreaterThan(topOf(TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER))
        assertThat(rowTop).isLessThan(topOf(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER))
        assertThat(subtitleOf(2))
            .endsWith(fromId(sharedR.string.camera_uploads_progress_screen_label_transfer_completing))
    }

    @Test
    fun `test that the more waiting footer is displayed with a grouped count`() {
        val withFooter = body(
            row(1),
            row(2, status = SyncTransferStatus.Queued),
            SyncActiveListItem.MoreWaiting(4_793),
        )
        val state = setList(withFooter, inProgressCount = 1, queuedCount = 4_794)

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_MORE_WAITING) and hasText(
                fromPluralId(sharedR.plurals.sync_progress_more_files_waiting, 4_793, "4,793")
            )
        ).assertIsDisplayed()

        state.value = body(row(1), row(2, status = SyncTransferStatus.Queued))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_MORE_WAITING).assertDoesNotExist()
    }

    @Test
    fun `test that the list has no control`() {
        setList(
            body(
                row(1),
                row(2, status = SyncTransferStatus.Queued),
                SyncActiveListItem.MoreWaiting(10),
            ),
            inProgressCount = 1,
            queuedCount = 11,
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER).assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_QUEUED_HEADER).assertExists()
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_MORE_WAITING).assertExists()
        composeTestRule.onAllNodes(
            hasClickAction() or SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    fun `test that swiping a row to the left changes nothing`() {
        setList(
            body(row(1), row(2), row(3, status = SyncTransferStatus.Queued)),
            inProgressCount = 2,
            queuedCount = 1,
        )

        composeTestRule.onNodeWithTag(rowTag(2)).performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        listOf(1, 2, 3).forEach { tag ->
            composeTestRule.onNodeWithTag(rowTag(tag)).assertIsDisplayed()
        }
    }

    @Test
    fun `test that a row reads as one node with its name and no separate progress bar`() {
        setList(body(row(1)), inProgressCount = 1, queuedCount = 0)

        composeTestRule.onNodeWithTag(rowTag(1)).assert(hasText("IMG_1.jpg", substring = true))
        composeTestRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    fun `test that a row grows with the font scale instead of clipping`() {
        val longName = "A".repeat(116) + ".jpg"
        composeTestRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                AndroidThemeForPreviews {
                    SyncActiveList(
                        body = body(row(1, name = longName)),
                        inProgressCount = 1,
                        queuedCount = 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val rowBounds = composeTestRule.onNodeWithTag(rowTag(1)).getUnclippedBoundsInRoot()
        val subtitleBounds = nodeUnderRow(1, TEST_TAG_SYNC_ACTIVE_ROW_SUBTITLE)
            .getUnclippedBoundsInRoot()
        // At font scale 2.0 the text needs more than 68 dp, so a row of exactly 68 dp has clipped it.
        assertThat(rowBounds.bottom - rowBounds.top).isGreaterThan(68.dp)
        assertThat(subtitleBounds.bottom).isAtMost(rowBounds.bottom)
    }

    @Test
    fun `test that the active tab shows the list when the slot is filled with it`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressScreen(
                    uiState = SyncItemProgressUiState(
                        activeBody = body(row(1)),
                        inProgressCount = 1,
                    ),
                    onAction = {},
                    onNavigateUp = {},
                    slots = SyncItemProgressSlots(
                        activeTransfers = { body, inProgressCount, queuedCount, modifier ->
                            SyncActiveList(body, inProgressCount, queuedCount, modifier)
                        },
                    ),
                )
            }
        }

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_LIST) and
                hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG)),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the first visible row stays when rows above it finish`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)

        state.value = transferring(21..150)

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)
    }

    @Test
    fun `test that the next row is at the top when the first visible row finishes`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)

        state.value = transferring((21..150).filter { it != 60 })

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(61)
    }

    @Test
    fun `test that the next row is at the top when the first visible row starts completing`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)

        state.value = body(
            row(60, status = SyncTransferStatus.Completing, progressPermille = 1000),
            *(1..150).filter { it != 60 }.map { row(it) }.toTypedArray(),
        )

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(61)
    }

    @Test
    fun `test that the next row is at the top when the first visible queued row starts`() {
        val queued = { tags: Iterable<Int> ->
            tags.map { row(it, status = SyncTransferStatus.Queued) }.toTypedArray()
        }
        val (state, lazyListState) = setScrolledList(
            body(*(1..50).map { row(it) }.toTypedArray(), *queued(51..150)),
            firstVisibleIndex = 101,
        )
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(100)

        state.value = body(
            *(1..50).map { row(it) }.toTypedArray(),
            row(100),
            *queued((51..150).filter { it != 100 }),
        )

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(101)
    }

    @Test
    fun `test that the list stays at the top when a row starts completing`() {
        val lazyListState = LazyListState()
        val state = setList(transferring(1..150), lazyListState)

        state.value = body(
            row(5, status = SyncTransferStatus.Completing, progressPermille = 1000),
            *(1..150).filter { it != 5 }.map { row(it) }.toTypedArray(),
        )
        composeTestRule.mainClock.advanceTimeBy(1_000)

        assertThat(lazyListState.firstVisibleItemIndex).isEqualTo(0)
        assertThat(topOf(rowTag(5))).isLessThan(topOf(rowTag(1)))
        composeTestRule.onNodeWithTag(rowTag(5)).assertIsDisplayed()
    }

    @Test
    fun `test that the list stays at the top when an in progress section is added above the queued section`() {
        val lazyListState = LazyListState()
        val state = setList(allQueued(1..150), lazyListState)

        state.value = body(row(1), *allQueued(2..150).items.toTypedArray())
        composeTestRule.mainClock.advanceTimeBy(1_000)

        assertThat(composeTestRule.runOnIdle { lazyListState.firstVisibleItemIndex }).isEqualTo(0)
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_IN_PROGRESS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(rowTag(1)).assertIsDisplayed()
    }

    @Test
    fun `test that the list keeps its reading position when an in progress section is added while scrolled`() {
        val (state, lazyListState) = setScrolledList(allQueued(1..150), firstVisibleIndex = 60)
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)

        state.value = body(row(100), *allQueued((1..150).filter { it != 100 }).items.toTypedArray())

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)
    }

    @Test
    fun `test that a row moves without animation when the list is scrolled`() {
        val (state, _) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        composeTestRule.mainClock.autoAdvance = false
        val movingRowTop = topOf(rowTag(65))

        state.value = body(
            row(65, status = SyncTransferStatus.Completing, progressPermille = 1000),
            *(1..150).filter { it != 65 }.map { row(it) }.toTypedArray(),
        )
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        composeTestRule.onNodeWithTag(rowTag(65)).assertIsNotDisplayed()
        assertThat(topOf(rowTag(66))).isEqualTo(movingRowTop)
        assertNoRowsOverlap(55..95)
    }

    @Test
    fun `test that a row moves with animation when the list is at the top`() {
        val state = setList(transferring(1..150), LazyListState())
        composeTestRule.mainClock.autoAdvance = false
        val startTop = topOf(rowTag(5))
        val endTop = topOf(rowTag(1))

        state.value = body(
            row(5, status = SyncTransferStatus.Completing, progressPermille = 1000),
            *(1..150).filter { it != 5 }.map { row(it) }.toTypedArray(),
        )
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertThat(topOf(rowTag(5))).isGreaterThan(endTop)
        assertThat(topOf(rowTag(5))).isLessThan(startTop)
    }

    @Test
    fun `test that no row is drawn over the first visible row when a row below it starts completing`() {
        val (state, lazyListState) = setScrolledList(
            transferring(1..150),
            firstVisibleIndex = 60,
            clipFirstRow = true,
        )
        composeTestRule.mainClock.autoAdvance = false

        state.value = completing(listOf(65), others = 1..150)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertNoRowsOverlap(55..95)
        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)
    }

    @Test
    fun `test that the next row is at the top when the first visible row starts completing after a row below it`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        composeTestRule.mainClock.autoAdvance = false

        state.value = completing(listOf(65), others = 1..150)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)
        state.value = completing(listOf(60, 65), others = 1..150)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(61)
    }

    @Test
    fun `test that the next row is at the top when the first visible row finishes after rows below it start completing`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        composeTestRule.mainClock.autoAdvance = false

        state.value = completing(listOf(63, 65, 67), others = 1..150)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)
        state.value = completing(listOf(63, 65, 67), others = (1..150).filter { it != 60 })
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(61)
    }

    @Test
    fun `test that the first visible row stays when rows below it start completing`() {
        val (state, lazyListState) = setScrolledList(transferring(1..150), firstVisibleIndex = 60)
        composeTestRule.mainClock.autoAdvance = false

        state.value = completing(listOf(63, 65, 67), others = 1..150)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(60)
    }

    @Test
    fun `test that the next row is at the top when the first visible row starts completing after a fling`() {
        val (state, lazyListState) = setScrolledList(transferring(1..1000), firstVisibleIndex = 30)
        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_LIST).performTouchInput { swipeUp() }
        composeTestRule.mainClock.advanceTimeBy(5_000)
        val first = firstVisibleKey(lazyListState) as Int
        assertThat(first).isIn(31..900)
        composeTestRule.mainClock.autoAdvance = false

        state.value = completing(listOf(first + 3), others = 1..1000)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)
        state.value = completing(listOf(first, first + 3), others = 1..1000)
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(ANIMATION_SAMPLE_MILLIS)

        assertThat(firstVisibleKey(lazyListState)).isEqualTo(first + 1)
    }

    private fun completing(tags: List<Int>, others: Iterable<Int>) = body(
        *tags.map { row(it, status = SyncTransferStatus.Completing, progressPermille = 1000) }
            .toTypedArray(),
        *others.filter { it !in tags }.map { row(it) }.toTypedArray(),
    )

    private fun assertNoRowsOverlap(tags: IntRange) {
        val bounds = tags.mapNotNull { tag ->
            composeTestRule.onAllNodes(hasTestTag(rowTag(tag))).fetchSemanticsNodes()
                .singleOrNull()
                ?.let { composeTestRule.onNodeWithTag(rowTag(tag)).getUnclippedBoundsInRoot() }
        }.sortedBy { it.top }
        bounds.zipWithNext().forEach { (upper, lower) ->
            assertThat(lower.top).isAtLeast(upper.bottom)
        }
    }

    private fun setList(
        body: SyncProgressBody.Transfers,
        lazyListState: LazyListState,
    ): MutableState<SyncProgressBody.Transfers> {
        val state = mutableStateOf(body)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncActiveList(
                    body = state.value,
                    inProgressCount = 0,
                    queuedCount = 0,
                    modifier = Modifier.fillMaxSize(),
                    lazyListState = lazyListState,
                )
            }
        }
        return state
    }

    private fun setScrolledList(
        body: SyncProgressBody.Transfers,
        firstVisibleIndex: Int,
        clipFirstRow: Boolean = false,
    ): Pair<MutableState<SyncProgressBody.Transfers>, LazyListState> {
        val lazyListState = LazyListState()
        val state = setList(body, lazyListState)
        composeTestRule.runOnIdle { lazyListState.requestScrollToItem(firstVisibleIndex) }
        composeTestRule.waitForIdle()
        if (clipFirstRow) {
            composeTestRule.runOnIdle {
                val rowHeight = lazyListState.layoutInfo.visibleItemsInfo.first().size
                lazyListState.requestScrollToItem(firstVisibleIndex, rowHeight / 2)
            }
            composeTestRule.waitForIdle()
        }
        return state to lazyListState
    }

    private fun firstVisibleKey(lazyListState: LazyListState): Any {
        composeTestRule.mainClock.advanceTimeBy(1_000)
        return composeTestRule.runOnIdle {
            lazyListState.layoutInfo.visibleItemsInfo
                .first { it.index == lazyListState.firstVisibleItemIndex }
                .key
        }
    }

    private fun transferring(tags: Iterable<Int>) = body(*tags.map { row(it) }.toTypedArray())

    private fun allQueued(tags: Iterable<Int>) =
        body(*tags.map { row(it, status = SyncTransferStatus.Queued) }.toTypedArray())

    private fun setList(
        body: SyncProgressBody.Transfers,
        inProgressCount: Int,
        queuedCount: Int,
    ): MutableState<SyncProgressBody.Transfers> {
        val state = mutableStateOf(body)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncActiveList(
                    body = state.value,
                    inProgressCount = inProgressCount,
                    queuedCount = queuedCount,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return state
    }

    private fun headerText(headerTag: String, text: String) = composeTestRule.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag(headerTag)),
        useUnmergedTree = true,
    )

    private fun nodeUnderRow(tag: Int, nodeTag: String) = composeTestRule.onNode(
        hasTestTag(nodeTag) and hasAnyAncestor(hasTestTag(rowTag(tag))),
        useUnmergedTree = true,
    )

    private fun subtitleOf(tag: Int): String =
        nodeUnderRow(tag, TEST_TAG_SYNC_ACTIVE_ROW_SUBTITLE).fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .joinToString(separator = "") { it.text }

    private fun topOf(testTag: String) =
        composeTestRule.onNodeWithTag(testTag).getBoundsInRoot().top

    private fun rowTag(tag: Int) = syncActiveRowTag(tag)

    private fun body(vararg items: SyncActiveListItem) =
        SyncProgressBody.Transfers(items.toList().toImmutableList())

    private fun row(
        tag: Int,
        name: String = "IMG_$tag.jpg",
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        status: SyncTransferStatus = SyncTransferStatus.Transferring,
        progressPermille: Int = 400,
        speed: Long = 4_404_019L,
        isOwnPause: Boolean = false,
        isStorageOverQuota: Boolean = false,
        isTransferOverQuota: Boolean = false,
        hasIssues: Boolean = false,
    ) = SyncActiveListItem.Row(
        model(
            tag = tag,
            name = name,
            direction = direction,
            status = status,
            progressPermille = progressPermille,
            speed = speed,
            isOwnPause = isOwnPause,
            isStorageOverQuota = isStorageOverQuota,
            isTransferOverQuota = isTransferOverQuota,
            hasIssues = hasIssues,
        )
    )

    private fun model(
        tag: Int,
        name: String,
        direction: SyncTransferDirection,
        status: SyncTransferStatus,
        progressPermille: Int,
        speed: Long,
        isOwnPause: Boolean,
        isStorageOverQuota: Boolean,
        isTransferOverQuota: Boolean,
        hasIssues: Boolean,
    ) = SyncActiveTransferUiModel(
        tag = tag,
        fileName = name,
        direction = direction,
        status = status,
        transferredBytes = 1_048_576L * progressPermille / 1000,
        totalBytes = 1_048_576L,
        progressPermille = progressPermille,
        speed = speed,
        etaSeconds = null,
        isOwnPause = isOwnPause,
        isStorageOverQuota = isStorageOverQuota,
        isTransferOverQuota = isTransferOverQuota,
        hasIssues = hasIssues,
        lastErrorCode = null,
        isDraggable = status != SyncTransferStatus.Completing,
        band = if (status == SyncTransferStatus.Completing) 0 else 1,
    )
}

private const val ANIMATION_SAMPLE_MILLIS = 50L
