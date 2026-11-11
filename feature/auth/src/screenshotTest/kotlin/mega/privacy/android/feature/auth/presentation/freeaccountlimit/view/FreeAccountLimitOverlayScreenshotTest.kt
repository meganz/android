package mega.privacy.android.feature.auth.presentation.freeaccountlimit.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.auth.presentation.freeaccountlimit.model.FreeAccountLimitReason

/**
 * The free account limit dialog for each reason, the remove confirmation and the logout
 * confirmation.
 */
class FreeAccountLimitOverlayScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FreeAccountLimitDialog() {
        AndroidThemeForPreviews {
            FreeAccountLimitDialog(
                reason = FreeAccountLimitReason.AccountAdded,
                onRemoveOtherFreeAccountClicked = {},
                onLogOutClicked = {},
                onUpgradeClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FreeAccountLimitExpiredDialog() {
        AndroidThemeForPreviews {
            FreeAccountLimitDialog(
                reason = FreeAccountLimitReason.ProPlanExpired,
                onRemoveOtherFreeAccountClicked = {},
                onLogOutClicked = {},
                onUpgradeClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FreeAccountLimitLogOutDialog() {
        AndroidThemeForPreviews {
            FreeAccountLimitLogOutDialog(
                currentAccountEmail = "new.account@mega.io",
                previousAccountEmail = "previous.account@mega.io",
                onLogOutClicked = {},
                onCancelClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FreeAccountLimitRemoveDialog() {
        AndroidThemeForPreviews {
            FreeAccountLimitRemoveDialog(
                otherFreeAccountEmail = "other.account@mega.io",
                onRemoveClicked = {},
                onCancelClicked = {},
            )
        }
    }
}
