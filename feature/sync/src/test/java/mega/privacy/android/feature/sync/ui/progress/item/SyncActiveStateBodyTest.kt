package mega.privacy.android.feature.sync.ui.progress.item

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.R
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
internal class SyncActiveStateBodyTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val messageTags = listOf(
        TEST_TAG_SYNC_ACTIVE_PREPARING,
        TEST_TAG_SYNC_ACTIVE_BUSY,
        TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS,
    )

    @Test
    fun `test that the preparing body shows the number of files to prepare`() {
        setBody(SyncProgressBody.Preparing(1_309))

        val title = fromPluralId(sharedR.plurals.sync_progress_preparing_title, 1_309, "1,309")
        composeTestRule.onNode(hasTestTag(TEST_TAG_SYNC_ACTIVE_PREPARING) and hasText(title))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the preparing body uses the singular title for one file`() {
        setBody(SyncProgressBody.Preparing(1))

        val singular = fromPluralId(sharedR.plurals.sync_progress_preparing_title, 1, "1")
        assertThat(singular)
            .isNotEqualTo(fromPluralId(sharedR.plurals.sync_progress_preparing_title, 2, "1"))
        composeTestRule.onNodeWithText(singular).assertIsDisplayed()
    }

    @Test
    fun `test that the busy body shows the checking title when the engine scans`() {
        setBody(SyncProgressBody.Busy(SyncEngineWork.Scanning))

        val title = fromId(sharedR.string.sync_card_panel_checking)
        composeTestRule.onNode(hasTestTag(TEST_TAG_SYNC_ACTIVE_BUSY) and hasText(title))
            .assertIsDisplayed()
    }

    @Test
    fun `test that the busy body shows the syncing title when the engine syncs waits or transfers`() {
        val body = setBody(SyncProgressBody.Busy(SyncEngineWork.Syncing))
        val title = fromId(R.string.sync_list_sync_state_syncing)

        listOf(SyncEngineWork.Syncing, SyncEngineWork.Waiting, SyncEngineWork.Transferring)
            .forEach { work ->
                body.value = SyncProgressBody.Busy(work)
                composeTestRule.waitForIdle()

                composeTestRule.onNode(hasTestTag(TEST_TAG_SYNC_ACTIVE_BUSY) and hasText(title))
                    .assertIsDisplayed()
            }
    }

    @Test
    fun `test that the up to date body shows no active transfers`() {
        setBody(SyncProgressBody.UpToDate(isAccountFull = false))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS) and hasText(noActiveTransfersText())
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the up to date body shows no active transfers when the account is full`() {
        setBody(SyncProgressBody.UpToDate(isAccountFull = true))

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS) and hasText(noActiveTransfersText())
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the paused body shows no active transfers for every pause cause`() {
        val causes = listOf(
            SyncEnginePauseCause.TransfersPaused,
            SyncEnginePauseCause.Syncs(SyncPauseCause.User),
            SyncEnginePauseCause.Syncs(SyncPauseCause.Condition(SyncPauseReason.NoWifi)),
            SyncEnginePauseCause.Syncs(SyncPauseCause.StorageOverQuota),
        )
        val body = setBody(SyncProgressBody.Paused(causes.first(), filesLeft = 10))

        causes.forEach { cause ->
            body.value = SyncProgressBody.Paused(cause, filesLeft = 10)
            composeTestRule.waitForIdle()

            composeTestRule.onNode(
                hasTestTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS) and hasText(noActiveTransfersText())
            ).assertIsDisplayed()
        }
    }

    @Test
    fun `test that the paused body shows no file count`() {
        setBody(
            SyncProgressBody.Paused(
                SyncEnginePauseCause.Syncs(SyncPauseCause.User),
                filesLeft = 4_100,
            )
        )

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS).assertIsDisplayed()
        listOf("4,100", "4100").forEach { count ->
            composeTestRule.onAllNodes(hasText(count, substring = true)).assertCountEquals(0)
        }
    }

    @Test
    fun `test that the completed body shows no active transfers`() {
        setBody(SyncProgressBody.Completed)

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS) and hasText(noActiveTransfersText())
        ).assertIsDisplayed()
    }

    @Test
    fun `test that the loading body shows the skeleton and no message`() {
        setBody(SyncProgressBody.Loading)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG).assertExists()
        assertNoMessage()
    }

    @Test
    fun `test that the no syncs body shows the skeleton and no message`() {
        setBody(SyncProgressBody.NoSyncs)

        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG).assertExists()
        assertNoMessage()
        composeTestRule.onNodeWithText(noActiveTransfersText()).assertDoesNotExist()
    }

    @Test
    fun `test that the transfers body draws nothing`() {
        setBody(SyncProgressBody.Transfers(persistentListOf(SyncActiveListItem.MoreWaiting(1))))

        assertNoMessage()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that a message body reads as one node`() {
        val body = setBody(SyncProgressBody.Preparing(5))

        listOf(
            SyncProgressBody.Preparing(5) to TEST_TAG_SYNC_ACTIVE_PREPARING,
            SyncProgressBody.UpToDate(isAccountFull = false) to TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS,
        ).forEach { (state, tag) ->
            body.value = state
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(tag).assertExists()
            composeTestRule.onAllNodes(hasAnyAncestor(hasTestTag(tag))).assertCountEquals(0)
        }
    }

    @Test
    fun `test that a message body scrolls when it does not fit`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    SyncActiveStateBody(
                        body = SyncProgressBody.UpToDate(isAccountFull = false),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS).performScrollTo()
        composeTestRule.onNodeWithText(noActiveTransfersText()).assertIsDisplayed()
    }

    @Test
    fun `test that the active tab shows the state body when the slot is filled with it`() {
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncItemProgressScreen(
                    uiState = SyncItemProgressUiState(
                        title = SyncItemTitle("Assets", SyncType.TYPE_TWOWAY),
                        activeBody = SyncProgressBody.UpToDate(isAccountFull = false),
                    ),
                    onAction = {},
                    onNavigateUp = {},
                    slots = SyncItemProgressSlots(
                        activeState = { body, modifier -> SyncActiveStateBody(body, modifier) },
                    ),
                )
            }
        }

        composeTestRule.onNode(
            hasTestTag(TEST_TAG_SYNC_ACTIVE_NO_ACTIVE_TRANSFERS) and
                hasAnyAncestor(hasTestTag(SYNC_ITEM_PROGRESS_ACTIVE_BODY_TAG))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SYNC_ITEM_PROGRESS_LOADING_TAG).assertDoesNotExist()
    }

    private fun setBody(initial: SyncProgressBody): MutableState<SyncProgressBody> {
        val body = mutableStateOf(initial)
        composeTestRule.setContent {
            AndroidThemeForPreviews {
                SyncActiveStateBody(body.value, Modifier.fillMaxSize())
            }
        }
        return body
    }

    private fun assertNoMessage() {
        messageTags.forEach { tag -> composeTestRule.onNodeWithTag(tag).assertDoesNotExist() }
    }

    // The screen shows the title without the [A] marks that the shared string carries.
    private fun noActiveTransfersText(): String =
        fromId(sharedR.string.transfers_no_active_transfers_empty_text)
            .replace("[A]", "")
            .replace("[/A]", "")
}
