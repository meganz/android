package mega.privacy.android.domain.entity.environment

/**
 * System state that decides whether the app's background work can run on time
 *
 * @property isIgnoringBatteryOptimizations True when the user removed the battery optimisation for the app
 * @property isBackgroundRestricted True when the user restricted the app's background activity
 * @property standbyBucket App standby bucket that the system assigned to the app
 * @property isPowerSaveMode True when Battery Saver is on
 * @property isDeviceIdleMode True when the device is in Doze
 */
data class BackgroundExecutionState(
    val isIgnoringBatteryOptimizations: Boolean,
    val isBackgroundRestricted: Boolean,
    val standbyBucket: AppStandbyBucket,
    val isPowerSaveMode: Boolean,
    val isDeviceIdleMode: Boolean,
)
