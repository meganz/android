package mega.privacy.android.feature_flags

import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.featuretoggle.FeatureFlagValuePriority
import mega.privacy.android.domain.featuretoggle.FeatureFlagValueProvider


/**
 * App features
 *
 * @property description
 * @property defaultValue
 *
 * Note: Please register your feature flag to the top of the list to minimize git-diff changes.
 */
enum class AppFeatures(override val description: String, private val defaultValue: Boolean) :
    Feature {

    /**
     * Enable compose implementation of the file versions screen
     */
    VersionsFileComposeUI(
        "Enable compose implementation of the file versions screen",
        false,
    ),

    /**
     * Switching between the accounts registered on this device without logging out.
     */
    MultiAccountSwitch(
        "Show the switch account button in Menu, to switch between accounts without logging out",
        false,
    ),

    /**
     * Enable compose implementation of the edit profile screen
     */
    EditProfileComposeUI(
        "Enable compose implementation of the edit profile screen",
        false,
    ),

    /**
     * Custom chat avatar
     */
    CustomChatAvatar(
        "Ability to add a custom avatar to group chats",
        false,
    ),

    /**
     * Feature flag to route the revamped video player to its ComposeUI single-activity destination
     * instead of launching VideoPlayerActivity.
     */
    VideoPlayerActivityRefactor(
        "Open the revamped video player as a Compose route in the single activity",
        false,
    ),

    CameraUploadsPausedWarningBanner(
        "Enable Camera Uploads paused warning banner",
        true
    ),

    CameraUploadsTransferScreen(
        "Enable Camera Uploads transfer screen",
        true
    ),

    /**
     * UI-driven photo monitoring lifecycle
     */
    UIDrivenPhotoMonitoring(
        "Enable UI-driven photo monitoring lifecycle to prevent race conditions",
        true
    ),

    /**
     * Enables prefetch timeline photos as soon initialization screen completed
     */
    PrefetchTimeline(
        "Enables prefetch timeline photos as soon initialization screen completed",
        false,
    ),

    /**
     * App Test toggle
     */
    AppTest("This is a test toggle. It does nothing", false),

    /**
     * Enables Picture in Picture (Pip) in Meeting
     */
    PictureInPicture(
        "Enable Picture in Picture in Meeting",
        false
    ),

    /**
     * Call settings implemented with the new components library
     */
    CallSettingsNewComponents(
        "Call settings implemented with the new components library",
        false,
    ),

    /**
     *  Enable pagination in timeline photos
     */
    TimelinePhotosPagination(
        "Enable pagination in timeline photos",
        false,
    ),

    /**
     * Feature flag to control the migration of FileExplorerActivity to ComposeUI and single activity.
     */
    CloudExplorer(
        "Enable Cloud explorer revamp with ComposeUI and single activity",
        true
    );

    companion object : FeatureFlagValueProvider {
        override suspend fun isEnabled(feature: Feature) =
            entries.firstOrNull { it == feature }?.defaultValue

        override val priority: FeatureFlagValuePriority = FeatureFlagValuePriority.Default
    }
}
