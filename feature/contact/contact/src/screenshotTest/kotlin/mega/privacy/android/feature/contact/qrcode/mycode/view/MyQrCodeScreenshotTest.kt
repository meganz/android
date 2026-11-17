package mega.privacy.android.feature.contact.qrcode.mycode.view

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.contact.qrcode.mycode.model.MyQrCodeUiState
import mega.privacy.android.feature.contact.qrcode.mycode.model.QrCode
import mega.privacy.android.shared.account.presentation.model.TextAvatarContent

/**
 * Screenshot tests for the personal "My QR code" screen. Renders the stateless [MyQrCodeScreen] so
 * the new shared strings are captured in the context of the full screen for the Weblate upload.
 *
 * String → screenshot coverage:
 * - R.string.contacts_qr_screen_title ("QR code") → both states.
 * - R.string.contacts_qr_scan_action ("Scan QR code") → both states.
 * - R.string.contacts_qr_create_action ("Create QR code") → [MyQrCodeCreate].
 * - R.string.general_share ("Share") → [MyQrCodeAvailable], as the top bar share action.
 *
 * - R.string.contacts_qr_generating ("Generating QR code…") → [MyQrCodeGenerating].
 *
 * The landscape tests cover the two-pane layout that the screen uses when its content area is
 * wider than it is tall, on a phone and on a tablet, and the single column that a narrow window
 * keeps.
 *
 * The snackbar and overflow-menu strings are covered by [MyQrCodeMessagesScreenshotTest], which
 * renders those fleeting components in isolation.
 */
class MyQrCodeScreenshotTest {

    /**
     * QR code available: title, avatar-overlaid QR, contact link and scan action.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyQrCodeAvailable() {
        MyQrCodePreviewScreen(uiState = availableState)
    }

    /**
     * QR code being generated: the loading indicator and its message.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyQrCodeGenerating() {
        MyQrCodePreviewScreen(uiState = MyQrCodeUiState.CreatingQRCode)
    }

    /**
     * No QR code yet: the create-QR-code prompt and scan action.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MyQrCodeCreate() {
        MyQrCodePreviewScreen(uiState = MyQrCodeUiState.QRCodeUnavailable(message = consumed()))
    }

    /**
     * Phone landscape, QR code available: the QR code in the start pane, the contact link and the
     * scan action in the end pane.
     */
    @PreviewTest
    @PhoneLandscapeThemePreviews
    @Composable
    fun MyQrCodeAvailablePhoneLandscape() {
        MyQrCodePreviewScreen(uiState = availableState)
    }

    /**
     * Phone landscape, QR code being generated: the placeholders in the same places as the content.
     */
    @PreviewTest
    @PhoneLandscapeThemePreviews
    @Composable
    fun MyQrCodeGeneratingPhoneLandscape() {
        MyQrCodePreviewScreen(uiState = MyQrCodeUiState.CreatingQRCode)
    }

    /**
     * Phone landscape, no QR code yet: the create action in the start pane, and the scan action at
     * the same position as when the QR code is available.
     */
    @PreviewTest
    @PhoneLandscapeThemePreviews
    @Composable
    fun MyQrCodeCreatePhoneLandscape() {
        MyQrCodePreviewScreen(uiState = MyQrCodeUiState.QRCodeUnavailable(message = consumed()))
    }

    /**
     * Tablet landscape, QR code available: the QR code at its maximum size, `QrCodeSize` (280 dp),
     * in the start pane.
     */
    @PreviewTest
    @TabletLandscapeThemePreviews
    @Composable
    fun MyQrCodeAvailableTabletLandscape() {
        MyQrCodePreviewScreen(uiState = availableState)
    }

    /**
     * Wider than tall but narrow, such as the top half of a split screen: the panes would be
     * narrower than 240 dp, so the screen keeps the single column.
     */
    @PreviewTest
    @NarrowLandscapeThemePreviews
    @Composable
    fun MyQrCodeAvailableNarrowLandscape() {
        MyQrCodePreviewScreen(uiState = availableState)
    }

    @Composable
    private fun MyQrCodePreviewScreen(uiState: MyQrCodeUiState) {
        AndroidThemeForPreviews {
            MyQrCodeScreen(
                uiState = uiState,
                onBackClick = {},
                onCreateQRCode = {},
                onCopyContactLink = {},
                onSaveToFile = {},
                onSaveToCloudDrive = {},
                onResetQRCode = {},
                onDeleteQRCode = {},
                onShareClick = {},
                onShareQRCode = {},
                onShareEventConsumed = {},
                onSettingsClick = {},
                onScanClick = {},
                onMessageConsumed = {},
            )
        }
    }

    private val availableState = MyQrCodeUiState.QRCodeAvailable(
        qrCode = QrCode(
            contactLink = "https://mega.nz/C!abcdef",
            avatarContent = TextAvatarContent(
                avatarText = "A",
                backgroundColor = 0xFFF30C14.toInt(),
                showBorder = true,
                textSize = 38.sp,
            ),
            avatarBgColor = 0xFFF30C14.toInt(),
            qrCodeFilePath = null,
        ),
        message = consumed(),
        shareEvent = consumed(),
        uploadQrCodeEvent = consumed(),
    )
}

@Preview(
    showBackground = true,
    locale = "en",
    backgroundColor = 0xFF151616,
    name = "1-Dark theme",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    device = "spec:width=800dp,height=360dp",
)
@Preview(
    showBackground = true,
    locale = "en",
    name = "2-Light theme",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    device = "spec:width=800dp,height=360dp",
)
internal annotation class PhoneLandscapeThemePreviews

@Preview(
    showBackground = true,
    locale = "en",
    backgroundColor = 0xFF151616,
    name = "1-Dark theme",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    device = "spec:width=1280dp,height=800dp",
)
@Preview(
    showBackground = true,
    locale = "en",
    name = "2-Light theme",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    device = "spec:width=1280dp,height=800dp",
)
internal annotation class TabletLandscapeThemePreviews

@Preview(
    showBackground = true,
    locale = "en",
    backgroundColor = 0xFF151616,
    name = "1-Dark theme",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    device = "spec:width=420dp,height=360dp",
)
@Preview(
    showBackground = true,
    locale = "en",
    name = "2-Light theme",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    device = "spec:width=420dp,height=360dp",
)
internal annotation class NarrowLandscapeThemePreviews
