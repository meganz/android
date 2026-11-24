package mega.privacy.android.feature.photos.presentation.timeline.component

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.backgroundwork.BackgroundRestriction
import mega.privacy.android.feature.photos.presentation.CUStatusUiState

class CameraUploadsBannerScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerEnableCameraUploads() {
        Banner(status = CUStatusUiState.Disabled(shouldNotifyUser = true))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerLimitedAccess() {
        Banner(status = CUStatusUiState.Warning.HasLimitedAccess)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerLowBattery() {
        Banner(status = CUStatusUiState.Warning.BatteryLevelTooLow)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerChargingRequirementNotMet() {
        Banner(status = CUStatusUiState.Warning.DeviceChargingRequirementNotMet)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerNetworkRequirementNotMet() {
        Banner(status = CUStatusUiState.Warning.NetworkConnectionRequirementNotMet)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerStorageOverQuota() {
        Banner(status = CUStatusUiState.Warning.AccountStorageOverQuota)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerNotificationNotGranted() {
        Banner(status = CUStatusUiState.Warning.NotificationNotGranted)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerBatteryOptimised() {
        Banner(
            status = CUStatusUiState.UpToDate,
            backgroundRestriction = BackgroundRestriction.BatteryOptimised,
        )
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun CameraUploadsBannerBackgroundRestricted() {
        Banner(
            status = CUStatusUiState.UpToDate,
            backgroundRestriction = BackgroundRestriction.BackgroundRestricted,
        )
    }

    @Composable
    private fun Banner(
        status: CUStatusUiState,
        backgroundRestriction: BackgroundRestriction? = null,
    ) {
        AndroidThemeForPreviews {
            CameraUploadsBanner(
                status = status,
                isWarningDismissed = false,
                onEnableCameraUploads = {},
                onDismissRequest = {},
                onChangeCameraUploadsPermissions = {},
                onRequestNotificationPermission = {},
                onNavigateToCameraUploadsSettings = {},
                onNavigateMobileDataSetting = {},
                onNavigateUpgradeScreen = {},
                backgroundRestriction = backgroundRestriction,
                onBackgroundRestrictionAction = {},
                onBackgroundRestrictionDismiss = {},
            )
        }
    }
}
