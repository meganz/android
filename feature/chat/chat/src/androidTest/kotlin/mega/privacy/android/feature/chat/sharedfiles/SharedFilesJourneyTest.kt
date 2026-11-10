package mega.privacy.android.feature.chat.sharedfiles

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.fromPluralId
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.node.MoveRequestResult
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileOpening
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesActionResult
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import mega.privacy.android.feature.chat.sharedfiles.navigation.SharedFilesEvents
import mega.privacy.android.feature.chat.sharedfiles.view.REMOVE_SHARED_FILES_DIALOG_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILES_APP_BAR_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILES_LIST_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILES_LOADING_MORE_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILES_LOADING_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILES_SELECTION_APP_BAR_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_DOWNLOAD_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_FORWARD_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_HEADER_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_IMPORT_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_OFFLINE_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_REMOVE_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SHARED_FILE_OPTIONS_SHEET_TAG
import mega.privacy.android.feature.chat.sharedfiles.view.SharedFilesPreviewData
import mega.privacy.android.feature.chat.sharedfiles.view.SharedFilesScreen
import mega.privacy.android.feature.chat.sharedfiles.view.sharedFileRowTag
import mega.privacy.android.navigation.contract.NavOptions
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.ShowChatMessagesNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneOffset
import kotlin.reflect.KClass
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Drives the stateless shared files screen together with its one-time events on a device. The
 * test plays the part of the ViewModel: it records the callbacks of the screen and answers them
 * with the state that the ViewModel would emit.
 */
@RunWith(AndroidJUnit4::class)
class SharedFilesJourneyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = FakeNavigationHandler()
    private val transferHandler = FakeTransferHandler()
    private val snackbarHostState = SnackbarHostState()

    private var uiState by mutableStateOf<SharedFilesUiState>(SharedFilesUiState.Loading)
    private val loadMoreCalls = mutableListOf<Unit>()
    private val downloads = mutableListOf<List<Long>>()
    private val savedOffline = mutableListOf<Long>()
    private val removedOffline = mutableListOf<Long>()
    private val imports = mutableListOf<List<Long>>()
    private val forwards = mutableListOf<List<Long>>()
    private val removals = mutableListOf<List<Long>>()

    private var onLoadMore: () -> Unit = {}
    private var onDownload: (List<Long>) -> Unit = {}
    private var onImport: (List<Long>) -> Unit = {}
    private var onForward: (List<Long>) -> Unit = {}

    @Test
    fun test_that_the_list_requests_the_next_page_when_the_user_scrolls_to_its_end() {
        onLoadMore = { updateData { copy(isLoadingMore = true) } }
        setScreen(SharedFilesPreviewData.data(items = page(1L..PAGE_SIZE), hasMore = true))

        composeRule.onNodeWithTag(sharedFileRowTag(1L)).assertIsDisplayed()
        composeRule.runOnIdle { assertThat(loadMoreCalls).isEmpty() }

        composeRule.onNodeWithTag(SHARED_FILES_LIST_TAG)
            .performScrollToNode(hasTestTag(sharedFileRowTag(PAGE_SIZE)))
        composeRule.onNodeWithTag(SHARED_FILES_LIST_TAG)
            .performScrollToNode(hasTestTag(SHARED_FILES_LOADING_MORE_TAG))
        composeRule.onNodeWithTag(SHARED_FILES_LOADING_MORE_TAG).assertIsDisplayed()
        composeRule.runOnIdle { assertThat(loadMoreCalls).hasSize(1) }

        updateData {
            copy(
                items = (items + page(PAGE_SIZE + 1..2 * PAGE_SIZE)).toImmutableList(),
                hasMore = false,
                isLoadingMore = false,
            )
        }
        composeRule.onNodeWithTag(SHARED_FILES_LIST_TAG)
            .performScrollToNode(hasTestTag(sharedFileRowTag(2 * PAGE_SIZE)))

        composeRule.onNodeWithTag(sharedFileRowTag(2 * PAGE_SIZE)).assertIsDisplayed()
        composeRule.onNodeWithTag(SHARED_FILES_LOADING_MORE_TAG).assertDoesNotExist()
        composeRule.runOnIdle { assertThat(loadMoreCalls).hasSize(1) }
    }

    @Test
    fun test_that_the_list_replaces_the_skeleton_when_the_first_page_loads() {
        setScreen(SharedFilesUiState.Loading)
        composeRule.onNodeWithTag(SHARED_FILES_LOADING_TAG).assertIsDisplayed()

        uiState = SharedFilesPreviewData.data()

        composeRule.onNodeWithTag(SHARED_FILES_LOADING_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Quarterly report.pdf").assertIsDisplayed()
    }

    @Test
    fun test_that_tapping_a_row_opens_the_options_sheet_when_no_viewer_opens_the_file() {
        setScreen()

        composeRule.onNodeWithTag(sharedFileRowTag(1L)).performClick()

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_HEADER_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
            .assert(hasAnyDescendant(hasText("Quarterly report.pdf")))
        composeRule.runOnIdle { assertThat(navigationHandler.destinations).isEmpty() }
    }

    @Test
    fun test_that_tapping_a_row_opens_the_viewer_when_a_viewer_opens_the_file() {
        setScreen()

        composeRule.onNodeWithTag(sharedFileRowTag(3L)).performClick()

        composeRule.runOnIdle {
            assertThat(navigationHandler.destinations).containsExactly(textViewer)
        }
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
    }

    @Test
    fun test_that_tapping_an_image_row_opens_the_image_viewer() {
        setScreen()

        composeRule.onNodeWithTag(sharedFileRowTag(2L)).performClick()

        composeRule.runOnIdle {
            assertThat(navigationHandler.destinations).containsExactly(imageViewer)
        }
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
    }

    @Test
    fun test_that_the_options_sheet_hands_the_download_over_when_download_is_tapped() {
        val downloadEvent = TransferTriggerEvent.StartDownloadNode(
            nodes = emptyList(),
            withStartMessage = true,
        )
        onDownload = { updateData { copy(transferEvent = triggered(downloadEvent)) } }
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_DOWNLOAD_TAG).performClick()

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
        composeRule.runOnIdle {
            assertThat(downloads).containsExactly(listOf(2L))
            assertThat(transferHandler.events).containsExactly(downloadEvent)
        }
    }

    @Test
    fun test_that_the_options_sheet_saves_the_file_offline_when_the_file_is_not_offline() {
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_OFFLINE_TAG).performClick()

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
        composeRule.runOnIdle {
            assertThat(savedOffline).containsExactly(2L)
            assertThat(removedOffline).isEmpty()
        }
    }

    @Test
    fun test_that_the_options_sheet_removes_the_file_from_offline_when_the_file_is_offline() {
        setScreen()

        openOptions(1L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_OFFLINE_TAG).performClick()

        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
        composeRule.runOnIdle {
            assertThat(removedOffline).containsExactly(1L)
            assertThat(savedOffline).isEmpty()
        }
    }

    @Test
    fun test_that_the_options_sheet_shows_the_import_result_when_the_import_succeeds() {
        onImport = {
            actionResult(
                SharedFilesActionResult.Imported(
                    MoveRequestResult.GeneralMovement(count = 1, errorCount = 0)
                )
            )
        }
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_IMPORT_TAG).performClick()

        waitForSnackbar(fromPluralId(sharedR.plurals.copy_node_general_snackbar_success, 1))
        composeRule.runOnIdle { assertThat(imports).containsExactly(listOf(2L)) }
    }

    @Test
    fun test_that_the_forward_snackbar_opens_the_chat_when_the_messages_went_to_one_chat() {
        onForward = {
            actionResult(
                SharedFilesActionResult.Forwarded(
                    ForwardMessagesResult.AllSucceeded(chatId = RECEIVING_CHAT_ID, messagesCount = 1)
                )
            )
        }
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_FORWARD_TAG).performClick()
        waitForSnackbar(fromPluralId(sharedR.plurals.messages_forwarded_success_plural, 1))
        composeRule.onNodeWithText(fromId(sharedR.string.general_view_button)).performClick()

        composeRule.runOnIdle {
            assertThat(forwards).containsExactly(listOf(2L))
            assertThat(navigationHandler.destinations)
                .containsExactly(ShowChatMessagesNavKey(RECEIVING_CHAT_ID))
        }
    }

    @Test
    fun test_that_the_forward_snackbar_has_no_view_action_when_the_messages_went_to_several_chats() {
        onForward = {
            actionResult(
                SharedFilesActionResult.Forwarded(
                    ForwardMessagesResult.AllSucceeded(chatId = null, messagesCount = 2)
                )
            )
        }
        setScreen()

        openOptions(2L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_FORWARD_TAG).performClick()

        waitForSnackbar(fromPluralId(sharedR.plurals.messages_forwarded_success_plural, 2))
        composeRule.onNodeWithText(fromId(sharedR.string.general_view_button)).assertDoesNotExist()
    }

    @Test
    fun test_that_the_remove_dialog_removes_the_message_when_the_user_confirms() {
        setScreen()

        openOptions(1L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_REMOVE_TAG).performClick()
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(
            fromPluralId(sharedR.plurals.chat_shared_files_remove_confirmation, 1)
        ).assertIsDisplayed()
        composeRule.onNodeWithText(fromId(sharedR.string.general_remove)).performClick()

        composeRule.onNodeWithTag(REMOVE_SHARED_FILES_DIALOG_TAG).assertDoesNotExist()
        composeRule.runOnIdle { assertThat(removals).containsExactly(listOf(1L)) }
    }

    @Test
    fun test_that_the_remove_dialog_keeps_the_message_when_the_user_cancels() {
        setScreen()

        openOptions(1L)
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_REMOVE_TAG).performClick()
        composeRule.onNodeWithText(fromId(sharedR.string.general_dialog_cancel_button))
            .performClick()

        composeRule.onNodeWithTag(REMOVE_SHARED_FILES_DIALOG_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(sharedFileRowTag(1L)).assertIsDisplayed()
        composeRule.runOnIdle { assertThat(removals).isEmpty() }
    }

    @Test
    fun test_that_the_app_bar_back_button_goes_back_when_it_is_tapped() {
        setScreen()

        composeRule.onNodeWithContentDescription(NAVIGATION_ICON_DESCRIPTION).performClick()

        composeRule.runOnIdle { assertThat(navigationHandler.backCalls).isEqualTo(1) }
    }

    @Test
    fun test_that_system_back_clears_the_selection_when_the_screen_is_in_selection_mode() {
        setScreen()

        composeRule.onNodeWithTag(sharedFileRowTag(2L)).performTouchInput { longClick() }
        composeRule.onNodeWithTag(SHARED_FILES_SELECTION_APP_BAR_TAG).assertIsDisplayed()
        composeRule.waitForIdle()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)

        composeRule.onNodeWithTag(SHARED_FILES_SELECTION_APP_BAR_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(SHARED_FILES_APP_BAR_TAG).assertIsDisplayed()
        composeRule.runOnIdle { assertThat(navigationHandler.backCalls).isEqualTo(0) }
    }

    @Test
    fun test_that_the_events_go_back_when_the_chat_becomes_unavailable() {
        setScreen(SharedFilesUiState.Loading)

        uiState = SharedFilesUiState.Unavailable

        composeRule.runOnIdle { assertThat(navigationHandler.backCalls).isEqualTo(1) }
    }

    private fun setScreen(initialState: SharedFilesUiState = SharedFilesPreviewData.data()) {
        uiState = initialState
        composeRule.setContent {
            var requestedOptionsMessageId by remember { mutableStateOf<Long?>(null) }
            AndroidThemeForPreviews {
                CompositionLocalProvider(LocalSnackBarHostState provides snackbarHostState) {
                    SharedFilesEvents(
                        uiState = uiState,
                        navigationHandler = navigationHandler,
                        transferHandler = transferHandler,
                        onShowOptions = { requestedOptionsMessageId = it },
                        onLaunchNameCollisions = {},
                        onTransferEventConsumed = { updateData { copy(transferEvent = consumed()) } },
                        onNameCollisionEventConsumed = {
                            updateData { copy(nameCollisionEvent = consumed()) }
                        },
                        onActionResultEventConsumed = {
                            updateData { copy(actionResultEvent = consumed()) }
                        },
                        onPaywallEventConsumed = { updateData { copy(paywallEvent = consumed) } },
                        onOpenFileEventConsumed = { updateData { copy(openFileEvent = consumed()) } },
                    )
                    SharedFilesScreen(
                        uiState = uiState,
                        onBackClick = navigationHandler::back,
                        onLoadMore = {
                            loadMoreCalls += Unit
                            onLoadMore()
                        },
                        onFileClick = ::openFile,
                        onDownload = {
                            downloads += it
                            onDownload(it)
                        },
                        onSaveOffline = { savedOffline += it },
                        onRemoveOffline = { removedOffline += it },
                        onImport = {
                            imports += it
                            onImport(it)
                        },
                        onForward = {
                            forwards += it
                            onForward(it)
                        },
                        onRemove = { removals += it },
                        requestedOptionsMessageId = requestedOptionsMessageId,
                        onOptionsRequestHandled = { requestedOptionsMessageId = null },
                        zoneId = ZoneOffset.UTC,
                    )
                }
            }
        }
    }

    /**
     * Answers a row tap: the text file and the image open in their viewers, and every other file
     * shows its options.
     */
    private fun openFile(message: SharedFileMessage) {
        val opening = when (message.file.type) {
            is TextFileTypeInfo -> SharedFileOpening.Viewer(textViewer)
            is ImageFileTypeInfo -> SharedFileOpening.Viewer(imageViewer)
            else -> SharedFileOpening.Options(message.messageId)
        }
        updateData { copy(openFileEvent = triggered(opening)) }
    }

    private fun actionResult(result: SharedFilesActionResult) {
        updateData { copy(actionResultEvent = triggered(result)) }
    }

    private fun updateData(update: SharedFilesUiState.Data.() -> SharedFilesUiState.Data) {
        (uiState as? SharedFilesUiState.Data)?.let { uiState = it.update() }
    }

    private fun openOptions(messageId: Long) {
        composeRule.onNode(
            hasTestTag(MORE_ICON_TAG) and hasAnyAncestor(hasTestTag(sharedFileRowTag(messageId)))
        ).performClick()
        composeRule.onNodeWithTag(SHARED_FILE_OPTIONS_SHEET_TAG).assertIsDisplayed()
    }

    private fun waitForSnackbar(message: String) {
        composeRule.waitUntil(SNACKBAR_TIMEOUT_MS) {
            composeRule.onAllNodes(hasText(message)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun page(ids: LongRange) = ids.map { id ->
        SharedFilesPreviewData.message(
            messageId = id,
            sender = SharedFileSender.Participant("Jane Smith"),
            name = "Photo $id.jpg",
            type = StaticImageFileTypeInfo("image/jpeg", "jpg"),
        )
    }.toImmutableList()

    private val textViewer = LegacyTextEditorNavKey(chatId = 100L, messageId = 3L)

    private val imageViewer = LegacyChatImageViewerNavKey(
        chatId = 100L,
        nodeHandle = 2L,
        messageIds = listOf(1L, 2L, 3L),
    )

    private class FakeTransferHandler : TransferHandler {
        val events = mutableListOf<TransferTriggerEvent>()

        override fun setTransferEvent(event: TransferTriggerEvent) {
            events += event
        }
    }

    private class FakeNavigationHandler : NavigationHandler {
        val destinations = mutableListOf<NavKey>()
        var backCalls = 0

        override fun back() {
            backCalls++
        }

        override fun remove(navKey: NavKey) = Unit

        override fun removeAll(navKeyClass: KClass<out NavKey>) = Unit

        override fun navigate(destination: NavKey, navOptions: NavOptions?) {
            destinations += destination
        }

        override fun navigate(destinations: List<NavKey>, navOptions: NavOptions?) {
            this.destinations += destinations
        }

        override fun backTo(destination: NavKey, inclusive: Boolean) = Unit

        override fun navigateAndClearBackStack(destination: NavKey, navOptions: NavOptions?) = Unit

        override fun navigateAndClearTo(
            destination: List<NavKey>,
            newParent: NavKey,
            inclusive: Boolean,
            navOptions: NavOptions?,
        ) = Unit

        override fun <T> returnResult(key: String, value: T) = Unit

        override fun clearResult(key: String) = Unit

        override fun <T> monitorResult(key: String): Flow<T?> = emptyFlow()

        override fun <T> takeResult(key: String): T? = null

        override fun clearAllResults() = Unit
    }

    private companion object {
        const val PAGE_SIZE = 30L
        const val RECEIVING_CHAT_ID = 10L
        const val SNACKBAR_TIMEOUT_MS = 5_000L
        const val NAVIGATION_ICON_DESCRIPTION = "Navigation Icon"

        /**
         * Test tag that `NodeListViewItem` of `:shared:nodes` puts on its more button.
         */
        const val MORE_ICON_TAG = "node_list_view_item:more_icon"
    }
}
