package mega.privacy.android.domain.entity.backgroundwork

/**
 * System restriction that delays the app's background work, and that the user can remove.
 */
enum class BackgroundRestriction {
    /**
     * The app is not on the battery optimisation exemption list.
     */
    BatteryOptimised,

    /**
     * The user restricted the app's background activity.
     */
    BackgroundRestricted,
}
