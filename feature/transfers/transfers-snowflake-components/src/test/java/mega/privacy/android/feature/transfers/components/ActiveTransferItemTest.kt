package mega.privacy.android.feature.transfers.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.google.common.truth.Truth.assertThat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.icon.pack.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@RunWith(AndroidJUnit4::class)
class ActiveTransferItemTest {

    @get:Rule
    var composeRule = createComposeRule()

    private val onPlayPauseClicked = mock<() -> Unit>()
    private val onSetToCancel = mock<() -> Unit>()
    private val name = "File name.pdf"
    private val progressSizeString = "6MB of 10MB"
    private val progressPercentString = "60%"
    private val progress = 0.6f
    private val speed = "4.2MB/s"
    private val tag = 1

    @Test
    fun `test that non paused, active transfer shows correctly`() {
        initComposeRuleContent(
            ActiveTransferUI(
                isDownload = true,
                fileTypeResId = R.drawable.ic_pdf_medium_solid,
                previewUri = null,
                fileName = name,
                progressSizeString = progressSizeString,
                progressPercentageString = progressPercentString,
                progress = progress,
                speed = speed,
                isPaused = false,
                hasIssues = false,
                areTransfersPaused = false,
            )
        )
        with(composeRule) {
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_ITEM + "_$tag").assertIsDisplayed()
            onNodeWithTag(TEST_TAG_QUEUE_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_IMAGE).assertIsDisplayed()
            onNodeWithText(name).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_NAME).assertIsDisplayed()
            onNodeWithText(progressSizeString, substring = true).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_SUBTITLE).assertIsDisplayed()
            onNodeWithText(speed, substring = true).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_PAUSE_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_TYPE_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_PLAY_ICON).assertDoesNotExist()
        }
    }

    @Test
    fun `test that paused, active transfer shows correctly`() {
        initComposeRuleContent(
            ActiveTransferUI(
                isDownload = true,
                fileTypeResId = R.drawable.ic_pdf_medium_solid,
                previewUri = null,
                fileName = name,
                progressSizeString = progressSizeString,
                progressPercentageString = progressPercentString,
                progress = progress,
                speed = speed,
                isPaused = true,
                hasIssues = false,
                areTransfersPaused = false,
            )
        )
        with(composeRule) {
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_ITEM + "_$tag").assertIsDisplayed()
            onNodeWithTag(TEST_TAG_QUEUE_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_IMAGE).assertIsDisplayed()
            onNodeWithText(name).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_NAME).assertIsDisplayed()
            onNodeWithText(progressSizeString, substring = true).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_SUBTITLE).assertIsDisplayed()
            onNodeWithText(speed, substring = true).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_PLAY_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_TYPE_ICON).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_PAUSE_ICON).assertDoesNotExist()
        }
    }

    @Test
    fun `test that selected active transfer shows correctly`() {
        initComposeRuleContent(
            ActiveTransferUI(
                isDownload = true,
                fileTypeResId = R.drawable.ic_pdf_medium_solid,
                previewUri = null,
                fileName = name,
                progressSizeString = progressSizeString,
                progressPercentageString = progressPercentString,
                progress = progress,
                speed = speed,
                isPaused = true,
                hasIssues = false,
                areTransfersPaused = false,
                isSelected = true,
            )
        )
        with(composeRule) {
            onNodeWithTag(TEST_TAG_TRANSFER_SELECTED).assertIsDisplayed()
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_IMAGE).assertIsDisplayed()
        }
    }

    @Test
    fun `test that short swipe to left does not invoke onSetToCancel`() {
        initComposeRuleContent(activeTransferUI())
        with(composeRule) {
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_ITEM + "_$tag").performTouchInput {
                swipeLeft(startX = width.toFloat(), endX = width * 0.8f)
            }
            waitForIdle()
        }
        verifyNoInteractions(onSetToCancel)
    }

    @Test
    fun `test that swipe to left invokes onSetToCancel when passing the dismiss threshold`() {
        initComposeRuleContent(activeTransferUI())
        with(composeRule) {
            onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_ITEM + "_$tag").performTouchInput {
                swipeLeft()
            }
            waitForIdle()
        }
        verify(onSetToCancel).invoke()
    }

    private fun activeTransferUI() = ActiveTransferUI(
        isDownload = true,
        fileTypeResId = R.drawable.ic_pdf_medium_solid,
        previewUri = null,
        fileName = name,
        progressSizeString = progressSizeString,
        progressPercentageString = progressPercentString,
        progress = progress,
        speed = speed,
        isPaused = false,
        hasIssues = false,
        areTransfersPaused = false,
    )

    @Test
    fun `test that the item grows to contain the subtitle when fontScale is 2`() {
        initComposeRuleContent(activeTransferUI(), fontScale = 2f)

        val itemBounds = composeRule.onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_ITEM + "_$tag")
            .getUnclippedBoundsInRoot()
        val subtitleBounds = composeRule.onNodeWithTag(TEST_TAG_ACTIVE_TRANSFER_SUBTITLE)
            .getUnclippedBoundsInRoot()
        assertThat(itemBounds.height).isGreaterThan(68.dp)
        assertThat(subtitleBounds.bottom).isAtMost(itemBounds.bottom)
    }

    private fun initComposeRuleContent(
        activeTransferUI: ActiveTransferUI,
        fontScale: Float = 1f,
    ) =
        with(activeTransferUI) {
            composeRule.setContent {
                WithFontScale(fontScale) {
                    ActiveTransferItem(
                        tag = tag,
                        isDownload = isDownload,
                        fileTypeResId = fileTypeResId,
                        previewUri = previewUri,
                        fileName = fileName,
                        progressPercentageString = this@ActiveTransferItemTest.progressSizeString,
                        progressSizeString = this@ActiveTransferItemTest.progressSizeString,
                        progress = progress,
                        speed = speed,
                        isPaused = isPaused,
                        hasIssues = hasIssues,
                        isSelected = isSelected,
                        enableSwipeToDismiss = true,
                        areTransfersPaused = areTransfersPaused,
                        onPlayPauseClicked = onPlayPauseClicked,
                        onSetToCancel = onSetToCancel,
                    )
                }
            }
        }
}

@Composable
private fun WithFontScale(fontScale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density = density.density, fontScale = fontScale),
        content = content,
    )
}
