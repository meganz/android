package mega.privacy.android.feature.pdfviewer.presentation

import android.content.ClipboardManager
import android.content.Context
import android.graphics.PointF
import android.graphics.RectF
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import mega.android.core.ui.components.LocalMegaScaffoldTopBanner
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.GetLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.TrashMenuAction
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.feature.pdfviewer.presentation.components.PDF_PAGE_INDICATOR_TAG
import mega.privacy.android.feature.pdfviewer.presentation.components.PDF_VIEWER_ERROR_CONTENT_TAG
import mega.privacy.android.feature.pdfviewer.presentation.components.PDF_VIEWER_PASSWORD_DIALOG_TAG
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfSaveToMegaAction
import mega.privacy.android.feature.pdfviewer.presentation.components.PdfShareAction
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextPosition
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelection
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfTextSelectionCallbacks
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerError
import mega.privacy.android.feature.pdfviewer.presentation.model.PdfViewerSource
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.reset
import org.mockito.Mockito.verify
import org.robolectric.annotation.Config

/**
 * Unit tests for [PdfViewerScreen].
 *
 * Covers BackHandler priority (password → search → back) and top bar title visibility.
 * and password/error dialogs.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp-xhdpi")
class PdfViewerScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    // Callback mocks
    private val onBack = mock<() -> Unit>()
    private val onMoreClicked = mock<() -> Unit>()
    private val onPageChanged = mock<(Int, Int) -> Unit>()
    private val onLoadComplete = mock<(Int) -> Unit>()
    private val onError = mock<(PdfViewerError) -> Unit>()
    private val onSubmitPassword = mock<(String) -> Unit>()
    private val onDismissPasswordDialog = mock<() -> Unit>()
    private val onPasswordInputChanged = mock<() -> Unit>()
    private val onRetry = mock<() -> Unit>()
    private val onUploadToCloudDrive = mock<() -> Unit>()
    private val onActivateSearch = mock<() -> Unit>()
    private val onDeactivateSearch = mock<() -> Unit>()
    private val onSearchQueryChanged = mock<(String) -> Unit>()
    private val onNavigateToNextMatch = mock<() -> Unit>()
    private val onNavigateToPreviousMatch = mock<() -> Unit>()
    private val onSelectionCleared = mock<() -> Unit>()
    private val onCopyTextEventConsumed = mock<() -> Unit>()
    private val onTextCopied = mock<() -> Unit>()
    private val onCopyTextFailedEventConsumed = mock<() -> Unit>()

    private val textSelection = PdfTextSelection(
        start = PdfTextPosition(0, 2),
        end = PdfTextPosition(0, 6),
        pageRects = mapOf(0 to listOf(RectF(10f, 30f, 60f, 20f))),
        startAnchor = PointF(10f, 20f),
        endAnchor = PointF(60f, 20f),
        pagesStart = PdfTextPosition(0, 0),
        pagesEnd = PdfTextPosition(0, 9),
    )

    @Before
    fun setup() {
        reset(
            onBack,
            onMoreClicked,
            onPageChanged,
            onLoadComplete,
            onError,
            onSubmitPassword,
            onDismissPasswordDialog,
            onPasswordInputChanged,
            onRetry,
            onUploadToCloudDrive,
            onActivateSearch,
            onDeactivateSearch,
            onSearchQueryChanged,
            onNavigateToNextMatch,
            onNavigateToPreviousMatch,
            onSelectionCleared,
            onCopyTextEventConsumed,
            onTextCopied,
            onCopyTextFailedEventConsumed,
        )
    }

    // Captured (action, node) pairs from the floating-toolbar handler in toolbar tests.
    private val capturedToolbarActions = mutableListOf<Pair<MenuAction, TypedNode>>()
    private val capturingActionHandler = SingleNodeActionHandler { action, node ->
        capturedToolbarActions += action to node
    }

    private fun setContent(
        uiState: PdfViewerState = defaultState(),
        bottomBarActions: List<MenuActionWithIcon> = emptyList(),
        singleNodeActionHandler: SingleNodeActionHandler = SingleNodeActionHandler { _, _ -> },
        onShare: (() -> Unit)? = null,
        topBanner: (@Composable () -> Unit)? = null,
        clipboard: Clipboard? = null,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalMegaScaffoldTopBanner provides topBanner,
                LocalClipboard provides (clipboard ?: LocalClipboard.current),
            ) {
                PdfViewerScreen(
                    uiState = uiState,
                    onBack = onBack,
                    onMoreClicked = onMoreClicked,
                    onPageChanged = onPageChanged,
                    onLoadComplete = onLoadComplete,
                    onError = onError,
                    onSubmitPassword = onSubmitPassword,
                    onDismissPasswordDialog = onDismissPasswordDialog,
                    onPasswordInputChanged = onPasswordInputChanged,
                    onRetry = onRetry,
                    onUploadToCloudDrive = onUploadToCloudDrive,
                    onActivateSearch = onActivateSearch,
                    onDeactivateSearch = onDeactivateSearch,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onNavigateToNextMatch = onNavigateToNextMatch,
                    onNavigateToPreviousMatch = onNavigateToPreviousMatch,
                    textSelectionCallbacks = PdfTextSelectionCallbacks(
                        onSelectionCleared = onSelectionCleared,
                        onCopyTextEventConsumed = onCopyTextEventConsumed,
                        onTextCopied = onTextCopied,
                        onCopyTextFailedEventConsumed = onCopyTextFailedEventConsumed,
                    ),
                    bottomBarActions = bottomBarActions,
                    singleNodeActionHandler = singleNodeActionHandler,
                    onShare = onShare,
                )
            }
        }
    }

    private fun defaultState(
        source: PdfViewerSource? = PdfViewerSource.CloudNode(
            nodeHandle = 12345L,
            contentUri = "content://test.pdf",
            isLocalContent = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE,
        ),
        title: String? = "Test Document.pdf",
        error: PdfViewerError? = null,
        searchState: PdfViewerSearchState = PdfViewerSearchState(),
        currentPage: Int = 1,
        totalPages: Int = 0,
        isExternalFile: Boolean = false,
        currentNode: TypedNode? = null,
        isLoading: Boolean = false,
        pdfBytes: PdfBytes? = null,
        textSelection: PdfTextSelection? = null,
        copyTextEvent: StateEventWithContent<String> = consumed(),
        copyTextFailedEvent: StateEvent = consumed,
    ) = PdfViewerState(
        isLoading = isLoading,
        pdfBytes = pdfBytes,
        source = source,
        title = title,
        error = error,
        searchState = searchState,
        currentPage = currentPage,
        totalPages = totalPages,
        isExternalFile = isExternalFile,
        currentNode = currentNode,
        textSelection = textSelection,
        copyTextEvent = copyTextEvent,
        copyTextFailedEvent = copyTextFailedEvent,
    )

    @Test
    fun `test that onDeactivateSearch is called when back is pressed and search is active`() {
        setContent(
            defaultState(
                searchState = PdfViewerSearchState(isSearchActive = true)
            )
        )

        pressBack()

        verify(onDeactivateSearch).invoke()
        verify(onBack, never()).invoke()
        verify(onDismissPasswordDialog, never()).invoke()
    }

    @Test
    fun `test that title is displayed in top bar`() {
        setContent(defaultState(title = "My Document.pdf"))

        composeTestRule.onNodeWithText("My Document.pdf").assertIsDisplayed()
    }

    @Test
    fun `test that the top banner is not displayed when the host provides one`() {
        setContent(
            topBanner = { Box(modifier = Modifier.testTag(TOP_BANNER_TAG)) },
        )

        composeTestRule.onNodeWithTag(TOP_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that regular top bar is displayed when search is not active`() {
        setContent(defaultState(searchState = PdfViewerSearchState(isSearchActive = false)))

        composeTestRule.onNodeWithText("Test Document.pdf").assertIsDisplayed()
    }

    @Test
    fun `test that password dialog is displayed when password error`() {
        setContent(
            defaultState(
                error = PdfViewerError.PasswordProtected,
            )
        )

        composeTestRule
            .onNodeWithTag(PDF_VIEWER_PASSWORD_DIALOG_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that password dialog is displayed when invalid password error`() {
        setContent(
            defaultState(
                error = PdfViewerError.InvalidPassword,
            )
        )
        // InvalidPassword path delays 500ms before showing the dialog to avoid keyboard flicker.
        composeTestRule.mainClock.advanceTimeBy(600)

        composeTestRule
            .onNodeWithTag(PDF_VIEWER_PASSWORD_DIALOG_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that error content is displayed when non-password error`() {
        setContent(
            defaultState(
                error = PdfViewerError.FileNotFound,
            )
        )

        composeTestRule
            .onNodeWithTag(PDF_VIEWER_ERROR_CONTENT_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that error content is displayed when remote content fails to load`() {
        setContent(
            defaultState(
                source = PdfViewerSource.CloudNode(
                    nodeHandle = 12345L,
                    contentUri = "https://stream.example/test.pdf",
                    isLocalContent = false,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                ),
                error = PdfViewerError.StreamingError(null),
            )
        )

        composeTestRule
            .onNodeWithTag(PDF_VIEWER_ERROR_CONTENT_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the loading indicator is shown while the remote content is loading`() {
        setContent(
            defaultState(
                source = PdfViewerSource.CloudNode(
                    nodeHandle = 12345L,
                    contentUri = "https://stream.example/test.pdf",
                    isLocalContent = false,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                ),
            ).copy(isLoading = true)
        )

        val loadingLabel =
            composeTestRule.activity.getString(sharedR.string.transfers_fake_preview_text)
        composeTestRule.onNodeWithContentDescription(loadingLabel).assertIsDisplayed()
    }

    @Test
    fun `test that the loading indicator is shown while the source is being resolved`() {
        setContent(defaultState(source = null).copy(isLoading = true))

        val loadingLabel =
            composeTestRule.activity.getString(sharedR.string.transfers_fake_preview_text)
        composeTestRule.onNodeWithContentDescription(loadingLabel).assertIsDisplayed()
    }

    @Test
    fun `test that the loading indicator is not shown when the load is not in flight`() {
        setContent(
            // Remote with no bytes yet, so the in-flight load is the only thing left deciding.
            defaultState(
                source = PdfViewerSource.CloudNode(
                    nodeHandle = 12345L,
                    contentUri = "https://stream.example/test.pdf",
                    isLocalContent = false,
                    nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                ),
            )
        )

        val loadingLabel =
            composeTestRule.activity.getString(sharedR.string.transfers_fake_preview_text)
        composeTestRule.onNodeWithContentDescription(loadingLabel).assertDoesNotExist()
    }

    @Test
    fun `test that onRetry is invoked when try again button is clicked on error content`() {
        setContent(defaultState(error = PdfViewerError.FileNotFound))

        val retryLabel = composeTestRule.activity.getString(sharedR.string.general_try_again)
        composeTestRule.onNodeWithText(retryLabel).performClick()

        verify(onRetry).invoke()
    }

    @Test
    fun `test that the file not found dialog replaces the error content when the folder link file is not found`() {
        setContent(defaultState(error = PdfViewerError.FolderLinkFileNotFound))

        composeTestRule.onNodeWithTag(PDF_VIEWER_FILE_NOT_FOUND_DIALOG_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(PDF_VIEWER_ERROR_CONTENT_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onBack is invoked when the button of the file not found dialog is clicked`() {
        setContent(defaultState(error = PdfViewerError.FolderLinkFileNotFound))

        val confirmLabel =
            composeTestRule.activity.getString(sharedR.string.error_dialog_confirm_button)
        composeTestRule.onNodeWithText(confirmLabel).performClick()

        verify(onBack).invoke()
    }

    @Test
    fun `test that onDismissPasswordDialog is invoked when cancel button is clicked on password dialog`() {
        setContent(defaultState(error = PdfViewerError.PasswordProtected))

        val cancelLabel =
            composeTestRule.activity.getString(sharedR.string.general_dialog_cancel_button)
        composeTestRule.onNodeWithText(cancelLabel).performClick()

        verify(onDismissPasswordDialog).invoke()
    }

    @Test
    fun `test that page indicator is not displayed when totalPages is 1`() {
        setContent(defaultState(currentPage = 1, totalPages = 1))

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that PdfPageIndicator is displayed when page changes during active search`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(
            defaultState(
                currentPage = 2,
                totalPages = 4,
                searchState = PdfViewerSearchState(isSearchActive = true),
            )
        )
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that PdfPageIndicator is hidden when auto-hide delay elapses during active search`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(
            defaultState(
                currentPage = 2,
                totalPages = 4,
                searchState = PdfViewerSearchState(isSearchActive = true),
            )
        )
        // Advance past auto-hide delay (2000ms) and the exit animation (900ms delay + fade)
        composeTestRule.mainClock.advanceTimeBy(5000)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that PdfPageIndicator remains visible when scrubbing during active search`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(
            defaultState(
                currentPage = 2,
                totalPages = 4,
                searchState = PdfViewerSearchState(isSearchActive = true),
            )
        )
        composeTestRule.mainClock.advanceTimeBy(100)

        // Begin scrubbing — sets scrubProgress to non-null, keeping indicator alive past auto-hide
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput {
                down(center)
                moveBy(Offset(0f, 10f))
            }

        // Advance past the auto-hide delay while the scrub is still active
        composeTestRule.mainClock.advanceTimeBy(2100)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()

        // End scrub — finger up should allow auto-hide to proceed
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput { up() }

        // Advance past auto-hide delay (2000ms) and exit animation
        composeTestRule.mainClock.advanceTimeBy(5000)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that page indicator is displayed when totalPages is greater than 1`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(defaultState(currentPage = 2, totalPages = 4))
        composeTestRule.mainClock.advanceTimeBy(100)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that PdfPageIndicator remains visible when scrubbing after auto-hide delay`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(defaultState(currentPage = 2, totalPages = 4))
        composeTestRule.mainClock.advanceTimeBy(100)

        // Advance past auto-hide delay without search active
        composeTestRule.mainClock.advanceTimeBy(2100)

        // Begin scrubbing — scrubProgress != null keeps indicator alive
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput {
                down(center)
                moveBy(Offset(0f, 10f))
            }

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()

        // End scrub — finger up should allow auto-hide to proceed
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput { up() }

        // Advance past auto-hide delay (2000ms) and exit animation
        composeTestRule.mainClock.advanceTimeBy(5000)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that PdfPageIndicator remains visible while thumb is pressed without dragging`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(defaultState(currentPage = 2, totalPages = 4))
        composeTestRule.mainClock.advanceTimeBy(100)

        // Press the thumb without moving — isScrubPressed should keep the indicator visible
        // past the auto-hide delay even though scrubProgress is still null.
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput { down(center) }

        composeTestRule.mainClock.advanceTimeBy(5000)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that PdfPageIndicator is hidden after release when thumb was pressed without dragging`() {
        composeTestRule.mainClock.autoAdvance = false
        setContent(defaultState(currentPage = 2, totalPages = 4))
        composeTestRule.mainClock.advanceTimeBy(100)

        // Press without dragging, then release. Auto-hide should resume after release.
        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput {
                down(center)
                up()
            }

        // Advance past auto-hide delay (2000ms) and exit animation
        composeTestRule.mainClock.advanceTimeBy(5000)

        composeTestRule
            .onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that onPasswordInputChanged is invoked when user types in password field`() {
        setContent(defaultState(error = PdfViewerError.PasswordProtected))

        composeTestRule
            .onNode(hasSetTextAction())
            .performTextInput("a")
        composeTestRule.waitForIdle()

        verify(onPasswordInputChanged).invoke()
    }

    // region top bar save to MEGA
    private val saveToMegaTag = PdfSaveToMegaAction.testTag

    private fun externalFileState() = defaultState(
        source = PdfViewerSource.ExternalFile(
            contentUri = "content://external/sample.pdf",
            fileName = "sample.pdf",
        ),
        isExternalFile = true,
        totalPages = 1,
    )

    @Test
    fun `test that onUploadToCloudDrive is invoked when the save to MEGA action is clicked for an external file`() {
        setContent(externalFileState())

        composeTestRule.onNodeWithTag(saveToMegaTag).performClick()

        verify(onUploadToCloudDrive).invoke()
    }

    @Test
    fun `test that save to MEGA action is not displayed when the file is not external`() {
        setContent(defaultState())

        composeTestRule.onNodeWithTag(saveToMegaTag).assertDoesNotExist()
    }

    @Test
    fun `test that save to MEGA action is not displayed while an external file is loading`() {
        setContent(externalFileState().copy(isLoading = true))

        composeTestRule.onNodeWithTag(saveToMegaTag).assertDoesNotExist()
    }

    @Test
    fun `test that save to cloud drive bottom button is not displayed for an external file`() {
        setContent(externalFileState())

        val uploadLabel =
            composeTestRule.activity.getString(sharedR.string.photos_save_to_cloud_drive_button_text)
        composeTestRule.onNodeWithText(uploadLabel).assertDoesNotExist()
    }

    @Test
    fun `test that top bar shows search then save to MEGA then share for an external file`() {
        setContent(uiState = externalFileState(), onShare = {})

        val searchX = composeTestRule.onNodeWithTag(CommonMenuAction.Search.testTag)
            .fetchSemanticsNode().boundsInRoot.left
        val saveX = composeTestRule.onNodeWithTag(saveToMegaTag)
            .fetchSemanticsNode().boundsInRoot.left
        val shareX = composeTestRule.onNodeWithTag(PdfShareAction.testTag)
            .fetchSemanticsNode().boundsInRoot.left

        assertThat(listOf(searchX, saveX, shareX)).isInStrictOrder()
    }
    // endregion top bar save to MEGA

    // region floating bottom toolbar
    private val downloadAction = DownloadMenuAction()
    private val getLinkAction = GetLinkMenuAction()
    private val shareAction = ShareMenuAction()
    private val trashAction = TrashMenuAction()
    private val toolbarActions: List<MenuActionWithIcon> =
        listOf(downloadAction, getLinkAction, shareAction, trashAction)

    @Test
    fun `test that floating toolbar is displayed when actions are not empty and currentNode is set`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(currentNode = node),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(getLinkAction.testTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(shareAction.testTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(trashAction.testTag).assertIsDisplayed()
    }

    @Test
    fun `test that floating toolbar is not displayed while the document is still rendering`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(
                currentNode = node,
                isLoading = true,
                pdfBytes = PdfBytes(ByteArray(1)),
            ),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when bottomBarActions is empty`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(currentNode = node),
            bottomBarActions = emptyList(),
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when currentNode is null`() {
        setContent(
            uiState = defaultState(currentNode = null),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when isExternalFile is true`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(isExternalFile = true, currentNode = node),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when search is active`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(
                currentNode = node,
                searchState = PdfViewerSearchState(isSearchActive = true),
            ),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when error is non-null`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(
                currentNode = node,
                error = PdfViewerError.FileNotFound,
            ),
            bottomBarActions = toolbarActions,
        )

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that floating toolbar is not displayed when password error`() {
        val node = mock(TypedFileNode::class.java)
        setContent(
            uiState = defaultState(
                currentNode = node,
                error = PdfViewerError.PasswordProtected,
            ),
            bottomBarActions = toolbarActions,
        )
        composeTestRule.mainClock.advanceTimeBy(600)

        composeTestRule.onNodeWithTag(downloadAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that singleNodeActionHandler is invoked with the current node when a toolbar action is clicked`() {
        val node = mock(TypedFileNode::class.java)
        capturedToolbarActions.clear()
        setContent(
            uiState = defaultState(currentNode = node),
            bottomBarActions = toolbarActions,
            singleNodeActionHandler = capturingActionHandler,
        )

        composeTestRule.onNodeWithTag(trashAction.testTag).performClick()

        assertThat(capturedToolbarActions).hasSize(1)
        val (action, capturedNode) = capturedToolbarActions.single()
        assertThat(action).isSameInstanceAs(trashAction)
        assertThat(capturedNode).isSameInstanceAs(node)
    }

    @Test
    fun `test that singleNodeActionHandler is invoked once per action when a toolbar action is clicked repeatedly`() {
        capturedToolbarActions.clear()
        setContent(
            uiState = defaultState(currentNode = mock(TypedFileNode::class.java)),
            bottomBarActions = toolbarActions,
            singleNodeActionHandler = capturingActionHandler,
        )

        repeat(3) { composeTestRule.onNodeWithTag(trashAction.testTag).performClick() }
        composeTestRule.onNodeWithTag(downloadAction.testTag).performClick()

        assertThat(capturedToolbarActions.map { it.first })
            .containsExactly(trashAction, downloadAction).inOrder()
    }

    // region top bar share
    @Test
    fun `test that share action is displayed when onShare is provided`() {
        setContent(
            uiState = defaultState(),
            onShare = {},
        )

        composeTestRule.onNodeWithTag(PdfShareAction.testTag).assertIsDisplayed()
    }

    @Test
    fun `test that share action is not displayed when onShare is null`() {
        setContent(
            uiState = defaultState(),
            onShare = null,
        )

        composeTestRule.onNodeWithTag(PdfShareAction.testTag).assertDoesNotExist()
    }

    @Test
    fun `test that share action is displayed for an external file when onShare is provided`() {
        setContent(
            uiState = defaultState(isExternalFile = true),
            onShare = {},
        )

        composeTestRule.onNodeWithTag(PdfShareAction.testTag).assertIsDisplayed()
    }

    @Test
    fun `test that onShare is invoked when the share action is clicked`() {
        var shared = false
        setContent(
            uiState = defaultState(),
            onShare = { shared = true },
        )

        composeTestRule.onNodeWithTag(PdfShareAction.testTag).performClick()

        assertThat(shared).isTrue()
    }

    @Test
    fun `test that onShare is invoked once when the share action is clicked repeatedly`() {
        var shareCount = 0
        setContent(
            uiState = defaultState(),
            onShare = { shareCount++ },
        )

        repeat(3) { composeTestRule.onNodeWithTag(PdfShareAction.testTag).performClick() }

        assertThat(shareCount).isEqualTo(1)
    }
    // endregion top bar share
    @Test
    fun `test that back clears the text selection`() {
        // An external file closes the viewer on back, so this proves the selection handler wins.
        setContent(defaultState(textSelection = textSelection, isExternalFile = true))

        pressBack()

        verify(onSelectionCleared).invoke()
        verify(onBack, never()).invoke()
    }

    @Test
    fun `test that back clears the text selection before it closes the search`() {
        setContent(
            defaultState(
                textSelection = textSelection,
                searchState = PdfViewerSearchState(isSearchActive = true),
            )
        )

        pressBack()

        verify(onSelectionCleared).invoke()
        verify(onDeactivateSearch, never()).invoke()
    }

    @Test
    fun `test that tap clears the text selection without toggling the toolbar`() {
        var chromeToggles = 0

        onDocumentTap(
            hasTextSelection = true,
            isSearchActive = false,
            onSelectionCleared = onSelectionCleared,
            onToggleChrome = { chromeToggles++ },
        )

        verify(onSelectionCleared).invoke()
        assertThat(chromeToggles).isEqualTo(0)
    }

    @Test
    fun `test that tap toggles the toolbar when there is no text selection`() {
        var chromeToggles = 0

        onDocumentTap(
            hasTextSelection = false,
            isSearchActive = false,
            onSelectionCleared = onSelectionCleared,
            onToggleChrome = { chromeToggles++ },
        )

        verify(onSelectionCleared, never()).invoke()
        assertThat(chromeToggles).isEqualTo(1)
    }

    @Test
    fun `test that pressing the page scrubber clears the text selection`() {
        setContent(defaultState(textSelection = textSelection, totalPages = 10))

        composeTestRule.onNodeWithTag(PDF_PAGE_INDICATOR_TAG, useUnmergedTree = true)
            .performTouchInput { down(center) }
        composeTestRule.waitForIdle()

        verify(onSelectionCleared).invoke()
    }

    @Test
    fun `test that the copy event writes the text to the clipboard`() {
        setContent(defaultState(copyTextEvent = triggered("Selected text")))
        composeTestRule.waitForIdle()

        val clipboard = composeTestRule.activity
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertThat(clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            .isEqualTo("Selected text")
        verify(onCopyTextEventConsumed).invoke()
        verify(onTextCopied).invoke()
    }

    @Test
    fun `test that a failed clipboard write shows the error and keeps the selection`() {
        val failingClipboard = object : Clipboard {
            override val nativeClipboard: NativeClipboard
                get() = composeTestRule.activity
                    .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

            override suspend fun getClipEntry(): ClipEntry? = null

            override suspend fun setClipEntry(clipEntry: ClipEntry?) {
                throw RuntimeException("android.os.TransactionTooLargeException")
            }
        }
        setContent(
            defaultState(copyTextEvent = triggered("Selected text")),
            clipboard = failingClipboard,
        )
        composeTestRule.waitForIdle()

        val message = composeTestRule.activity.getString(sharedR.string.general_text_error)
        composeTestRule.onNodeWithText(message).assertExists()
        verify(onCopyTextEventConsumed).invoke()
        verify(onTextCopied, never()).invoke()
    }

    @Test
    fun `test that the copy failed event shows the error`() {
        setContent(defaultState(copyTextFailedEvent = triggered))
        composeTestRule.waitForIdle()

        val message = composeTestRule.activity.getString(sharedR.string.general_text_error)
        composeTestRule.onNodeWithText(message).assertExists()
        verify(onCopyTextFailedEventConsumed).invoke()
    }

    @Test
    @Config(sdk = [32])
    fun `test that the copy event shows the snackbar on API 32`() {
        setContent(defaultState(copyTextEvent = triggered("Selected text")))
        composeTestRule.waitForIdle()

        val message = composeTestRule.activity
            .getString(sharedR.string.pdf_viewer_text_copied_snackbar)
        composeTestRule.onNodeWithText(message).assertExists()
    }

    @Test
    @Config(sdk = [33])
    fun `test that the copy event shows no snackbar on API 33`() {
        setContent(defaultState(copyTextEvent = triggered("Selected text")))
        composeTestRule.waitForIdle()

        val message = composeTestRule.activity
            .getString(sharedR.string.pdf_viewer_text_copied_snackbar)
        composeTestRule.onNodeWithText(message).assertDoesNotExist()
    }
}

private const val TOP_BANNER_TAG = "pdf_viewer_screen_test:top_banner"
