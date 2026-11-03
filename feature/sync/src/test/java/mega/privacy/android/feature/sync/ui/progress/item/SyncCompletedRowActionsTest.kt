package mega.privacy.android.feature.sync.ui.progress.item

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressAction
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.CompletedTransferActionsSheetSlot
import mega.privacy.android.navigation.contract.state.LocalCompletedTransferActionsSheet
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SyncCompletedRowActionsTest {

    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()
    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val shownTransfers = mutableListOf<CompletedTransfer>()
    private val shownFileTypeResIds = mutableListOf<Int?>()
    private val shownPreviewUris = mutableListOf<Uri?>()
    private val shownNavigationHandlers = mutableListOf<NavigationHandler?>()
    private val fakeSheet: CompletedTransferActionsSheetSlot =
        { transfer, fileTypeResId, previewUri, navigationHandler, onClear, onDismiss ->
            shownTransfers.add(transfer)
            shownFileTypeResIds.add(fileTypeResId)
            shownPreviewUris.add(previewUri)
            shownNavigationHandlers.add(navigationHandler)
            Column {
                BasicText(
                    text = "Clear",
                    modifier = Modifier
                        .testTag(FAKE_CLEAR_TAG)
                        .clickable { onClear() },
                )
                BasicText(
                    text = "Dismiss",
                    modifier = Modifier
                        .testTag(FAKE_DISMISS_TAG)
                        .clickable { onDismiss() },
                )
            }
        }

    @Test
    fun `test that the row actions pass the mapped completed transfer to the slot`() {
        val row = row(
            tag = 3,
            direction = SyncTransferDirection.Download,
            path = "/storage/emulated/0/Sync/a/IMG_3.jpg",
            nodeHandle = 30L,
            parentHandle = 31L,
        )
        val navigationHandler = mock<NavigationHandler>()

        setRowActions(row, navigationHandler = navigationHandler)

        val transfer = shownTransfers.last()
        assertThat(transfer.type).isEqualTo(TransferType.DOWNLOAD)
        assertThat(transfer.handle).isEqualTo(30L)
        assertThat(transfer.parentHandle).isEqualTo(31L)
        assertThat(transfer.path).isEqualTo("/storage/emulated/0/Sync/a")
        assertThat(transfer.originalPath).isEqualTo("/storage/emulated/0/Sync/a/IMG_3.jpg")
        assertThat(transfer.size).isEqualTo(formatFileSize(SIZE_BYTES, composeTestRule.activity))
        assertThat(transfer.timestamp).isEqualTo(FINISHED_AT_MILLIS)
        assertThat(shownFileTypeResIds.last()).isEqualTo(FileTypeIconMapper()("jpg"))
        assertThat(shownPreviewUris.last()).isNull()
        assertThat(shownNavigationHandlers.last()).isSameInstanceAs(navigationHandler)
    }

    @Test
    fun `test that the row actions of the completed list open for the clicked row only`() {
        val actions = mutableListOf<SyncItemProgressAction>()
        val first = row(tag = 1, fileName = "First.jpg")
        val second = row(tag = 2, fileName = "Second.jpg")
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalCompletedTransferActionsSheet provides fakeSheet) {
                    SyncItemCompletedList(
                        body = SyncItemCompletedBody.Days(
                            persistentListOf(
                                SyncItemCompletedDay(
                                    day = SyncCompletedDay.Today,
                                    items = persistentListOf(first, second),
                                ),
                            ),
                        ),
                        onAction = { actions.add(it) },
                        rowActions = { row, dismiss ->
                            SyncCompletedRowActions(
                                row = row,
                                navigationHandler = null,
                                onClear = { tag ->
                                    actions.add(SyncItemProgressAction.ClearCompletedRow(tag))
                                },
                                onDismiss = dismiss,
                            )
                        },
                    )
                }
            }
        }

        moreButtonOf(2).performClick()
        composeTestRule.onNodeWithTag(FAKE_CLEAR_TAG).performClick()

        assertThat(shownTransfers.map { it.fileName }.distinct()).containsExactly("Second.jpg")
        assertThat(actions).containsExactly(SyncItemProgressAction.ClearCompletedRow(2))
    }

    @Test
    fun `test that the clear action invokes onClear with the row tag`() {
        val cleared = mutableListOf<Int>()
        setRowActions(row(tag = 8), onClear = { cleared.add(it) })

        composeTestRule.onNodeWithTag(FAKE_CLEAR_TAG).performClick()

        assertThat(cleared).containsExactly(8)
    }

    @Test
    fun `test that the dismiss action invokes onDismiss and keeps the row`() {
        val cleared = mutableListOf<Int>()
        var dismissed = 0
        setRowActions(row(tag = 8), onClear = { cleared.add(it) }, onDismiss = { dismissed++ })

        composeTestRule.onNodeWithTag(FAKE_DISMISS_TAG).performClick()

        assertThat(dismissed).isEqualTo(1)
        assertThat(cleared).isEmpty()
    }

    @Test
    fun `test that the row actions draw nothing when the default slot is used`() {
        composeTestRule.setContent {
            val defaultSheet = LocalCompletedTransferActionsSheet.current
            ProvideFakeSheet {
                CompositionLocalProvider(LocalCompletedTransferActionsSheet provides defaultSheet) {
                    SyncCompletedRowActions(
                        row = row(tag = 8),
                        navigationHandler = null,
                        onClear = {},
                        onDismiss = {},
                    )
                }
            }
        }

        composeTestRule.onRoot(useUnmergedTree = true).onChildren().assertCountEquals(0)
        assertThat(shownTransfers).isEmpty()
    }

    private fun setRowActions(
        row: SyncCompletedTransferUiModel,
        onClear: (Int) -> Unit = {},
        onDismiss: () -> Unit = {},
        navigationHandler: NavigationHandler? = null,
    ) {
        composeTestRule.setContent {
            ProvideFakeSheet {
                SyncCompletedRowActions(
                    row = row,
                    navigationHandler = navigationHandler,
                    onClear = onClear,
                    onDismiss = onDismiss,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun ProvideFakeSheet(content: @Composable () -> Unit) {
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalCompletedTransferActionsSheet provides fakeSheet,
                content = content,
            )
        }
    }

    private fun moreButtonOf(tag: Int) = composeTestRule.onNode(
        hasAnyAncestor(hasTestTag(completedRowTestTag(tag))) and hasClickAction(),
        useUnmergedTree = true,
    )

    private fun row(
        tag: Int,
        fileName: String = "IMG_$tag.jpg",
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        path: String = "/storage/emulated/0/Sync/$fileName",
        nodeHandle: Long = 10L,
        parentHandle: Long = 11L,
    ) = SyncCompletedTransferUiModel(
        tag = tag,
        fileName = fileName,
        direction = direction,
        location = "Sync",
        sizeBytes = SIZE_BYTES,
        finishedAtMillis = FINISHED_AT_MILLIS,
        averageSpeed = 0L,
        path = path,
        nodeHandle = nodeHandle,
        parentHandle = parentHandle,
    )

    private companion object {
        const val SIZE_BYTES = 2_048L
        const val FINISHED_AT_MILLIS = 1_760_538_420_000L
        const val FAKE_CLEAR_TAG = "sync_completed_row_actions_test:clear"
        const val FAKE_DISMISS_TAG = "sync_completed_row_actions_test:dismiss"
    }
}
