package mega.privacy.android.data.gateway

import android.content.Intent
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.environment.ScreenLockState

/**
 * Device gateway
 *
 * @constructor Create empty Device gateway
 */
interface DeviceGateway {
    /**
     * Get manufacturer name
     */
    fun getManufacturerName(): String

    /**
     * Get device model
     */
    fun getDeviceModel(): String

    /**
     * Get the consumer friendly device name, always starting with the manufacturer
     * and followed by the user set device name.
     *
     * @return device name
     */
    fun getDeviceName(): String

    /**
     * Get current device language
     */
    fun getCurrentDeviceLanguage(): String

    /**
     * Get sdk version int
     *
     */
    fun getSdkVersionInt(): Int

    /**
     * Get sdk version name
     *
     */
    fun getSdkVersionName(): String

    /**
     * Get current time in millis
     *
     */
    fun getCurrentTimeInMillis(): Long

    /**
     * Elapsed realtime
     *
     */
    fun getElapsedRealtime(): Long

    /**
     * Get device memory
     *
     * @return the total device memory if available
     */
    suspend fun getDeviceMemory(): Long?

    /**
     * Get disk space bytes
     *
     * @param path
     */
    suspend fun getDiskSpaceBytes(path: String): Long

    /**
     * Based on the device locale and other preferences, check if times should be
     * formatted as 24 hour times or 12 hour (AM/PM).
     *
     * @return true if 24 hour time format is selected, false otherwise.
     */
    fun is24HourFormat(): Boolean

    /**
     * get current time
     */
    val now: Long

    /**
     * get nano time
     */
    val nanoTime: Long

    /**
     * Get Local Ip Address
     * @return [String]
     */
    suspend fun getLocalIpAddress(): String?

    /**
     * Get current hour of day
     *
     * @return hour of day
     */
    fun getCurrentHourOfDay(): Int


    /**
     * Get current minute
     *
     * @return minute
     */
    fun getCurrentMinute(): Int

    /**
     * Get battery info
     */
    fun getBatteryInfo(intent: Intent?): BatteryInfo

    /**
     * Monitor battery info
     */
    val monitorBatteryInfo: Flow<BatteryInfo>

    /**
     * Monitors the Device Power Connection state
     */
    val monitorDevicePowerConnectionState: Flow<String?>

    /**
     * Check if the device is in power save mode (Battery Saver)
     */
    fun isInPowerSaveMode(): Boolean

    /**
     * Check if the user removed the battery optimisation for the app
     */
    fun isIgnoringBatteryOptimizations(): Boolean

    /**
     * Check if the user restricted the app's background activity
     */
    fun isBackgroundRestricted(): Boolean

    /**
     * Get the app standby bucket as the raw `UsageStatsManager` value
     */
    fun getAppStandbyBucket(): Int

    /**
     * Check if the device is in Doze
     */
    fun isDeviceIdleMode(): Boolean

    /**
     * Get the number of device boots, or null when the device does not record it
     */
    fun getBootCount(): Int?

    /**
     * Get the raw `ApplicationExitInfo` reason of the most recent process exit of the app,
     * or null when none is recorded or the Android version is below 11
     */
    fun getLastProcessExitReason(): Int?

    /**
     * Get the elapsed realtime in milliseconds at which the current process started
     */
    fun getProcessStartElapsedRealtime(): Long

    /**
     * Get the version code of the installed app
     */
    fun getAppVersionCode(): Long

    /**
     * Monitor power save mode (Battery Saver) changes
     */
    val monitorPowerSaveState: Flow<Boolean>

    /**
     * Monitor the device screen lock state.
     *
     * Emits [ScreenLockState.Locked] when the screen turns off and [ScreenLockState.Unlocked] when
     * the user is present again. Event driven: it does not emit an initial state on subscribe.
     */
    fun monitorScreenLockState(): Flow<ScreenLockState>

    /**
     * Monitor thermal state
     */
    val monitorThermalState: Flow<Int>

    /**
     * Get the number of available processors
     */
    fun getAvailableProcessors(): Int

    /**
     * Get current timezone
     */
    fun getTimezone(): String

    /**
     * Get the device's current UTC offset formatted as ±HH:MM (e.g. "+09:00", "-05:30").
     */
    fun getCurrentTimezoneOffset(): String
}
