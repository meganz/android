package mega.privacy.android.data.gateway

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.icu.util.Calendar
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.shareIn
import mega.privacy.android.data.extensions.registerReceiverAsFlow
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.environment.ScreenLockState
import mega.privacy.android.domain.qualifier.ApplicationScope
import timber.log.Timber
import java.net.NetworkInterface
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

/**
 * [DeviceGateway] implementation
 *
 * @property context Application context
 */
internal class AndroidDeviceGateway @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val appScope: CoroutineScope,
) : DeviceGateway {

    override fun getManufacturerName(): String = Build.MANUFACTURER

    override fun getDeviceModel(): String = getDeviceModelPost25()

    private fun getDeviceModelPost25() = Settings.Global.getString(
        context.contentResolver,
        Settings.Global.DEVICE_NAME
    )

    override fun getDeviceName(): String =
        Build.MANUFACTURER + " " + getDeviceModelPost25()

    override fun getCurrentDeviceLanguage(): String = Locale.getDefault().displayLanguage

    override fun getSdkVersionInt() = Build.VERSION.SDK_INT

    override fun getSdkVersionName(): String = "Android ${Build.VERSION.RELEASE}"

    override fun getCurrentTimeInMillis(): Long = System.currentTimeMillis()

    override fun getElapsedRealtime(): Long = SystemClock.elapsedRealtime()

    override suspend fun getDeviceMemory(): Long? {
        val activityManager =
            context.getSystemService(ActivityManager::class.java) ?: return null
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        return memoryInfo.totalMem
    }

    override suspend fun getDiskSpaceBytes(path: String) = with(StatFs(path)) {
        availableBlocksLong * blockSizeLong
    }

    override fun is24HourFormat(): Boolean =
        DateFormat.is24HourFormat(context)

    override val now: Long
        get() = System.currentTimeMillis()

    override val nanoTime: Long
        get() = System.nanoTime()

    override suspend fun getLocalIpAddress(): String? {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                val interfaceName = networkInterface.name
                // Ensure get the IP from the current active network interface
                val connectivityManager =
                    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val activeInterfaceName =
                    connectivityManager.getLinkProperties(connectivityManager.activeNetwork)?.interfaceName
                if (activeInterfaceName != null && interfaceName.compareTo(activeInterfaceName) != 0) {
                    continue
                }
                val enumIpAddress = networkInterface.inetAddresses
                while (enumIpAddress.hasMoreElements()) {
                    val inetAddress = enumIpAddress.nextElement()
                    if (inetAddress != null && !inetAddress.isLoopbackAddress) {
                        return inetAddress.hostAddress
                    }
                }
            }
        }.onFailure {
            Timber.e(it, "Error getting local IP address")
        }
        return null
    }

    override val monitorThermalState = channelFlow {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                trySend(status)
            }
            val powerManager =
                context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
            powerManager.addThermalStatusListener(listener)

            awaitClose {
                powerManager.removeThermalStatusListener(listener)
            }
        } else {
            channel.trySend(0)
        }
    }

    override fun getAvailableProcessors() =
        Runtime.getRuntime().availableProcessors()

    override fun getCurrentHourOfDay(): Int = LocalTime.now().hour

    override fun getCurrentMinute(): Int = LocalTime.now().minute

    override fun getBatteryInfo(intent: Intent?): BatteryInfo {
        val intent = intent ?: context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val status: Int = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pluggedStatus: Int = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val isCharging =
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL || pluggedStatus == BatteryManager.BATTERY_PLUGGED_AC || pluggedStatus == BatteryManager.BATTERY_PLUGGED_USB || pluggedStatus == BatteryManager.BATTERY_PLUGGED_WIRELESS
        Timber.d("monitorBatteryInfo isCharging: $isCharging, level: $level")
        return BatteryInfo(level = level, isCharging = isCharging)
    }

    override fun getTimezone(): String = Calendar.getInstance().timeZone.id

    override fun getCurrentTimezoneOffset(): String {
        val totalSeconds = ZoneId.systemDefault().rules.getOffset(Instant.now()).totalSeconds
        val sign = if (totalSeconds < 0) "-" else "+"
        val absSeconds = abs(totalSeconds)
        return String.format(
            Locale.US,
            "%s%02d:%02d",
            sign,
            absSeconds / 3600,
            (absSeconds % 3600) / 60,
        )
    }

    override val monitorBatteryInfo =
        context.registerReceiverAsFlow(
            flags = ContextCompat.RECEIVER_EXPORTED,
            Intent.ACTION_BATTERY_CHANGED,
        ).map {
            return@map getBatteryInfo(it)
        }.catch {
            Timber.e(it, "MonitorBatteryInfo Exception")
        }.toSharedFlow(appScope)

    override val monitorDevicePowerConnectionState =
        context.registerReceiverAsFlow(
            flags = ContextCompat.RECEIVER_NOT_EXPORTED,
            Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED,
        ).map {
            it.action
        }.catch {
            Timber.e(it, "An Exception occurred when monitoring the device power connection")
        }.toSharedFlow(appScope)

    override fun isInPowerSaveMode(): Boolean {
        val powerManager =
            context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isPowerSaveMode
    }

    override fun isIgnoringBatteryOptimizations(): Boolean =
        powerManager()?.isIgnoringBatteryOptimizations(context.packageName) == true

    override fun isBackgroundRestricted(): Boolean =
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.isBackgroundRestricted == true

    override fun getAppStandbyBucket(): Int =
        (context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager)
            ?.appStandbyBucket ?: 0

    override fun isDeviceIdleMode(): Boolean = powerManager()?.isDeviceIdleMode == true

    override fun getBootCount(): Int? =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            .takeIf { it >= 0 }

    override fun getLastProcessExitReason(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val activityManager =
            context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        return activityManager.getHistoricalProcessExitReasons(context.packageName, 0, 1)
            .firstOrNull()
            ?.reason
    }

    override fun getProcessStartElapsedRealtime(): Long = Process.getStartElapsedRealtime()

    override fun getAppVersionCode(): Long {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return packageInfo.longVersionCode
    }

    private fun powerManager() = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    override val monitorPowerSaveState =
        context.registerReceiverAsFlow(
            flags = ContextCompat.RECEIVER_NOT_EXPORTED,
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED,
        ).map {
            isInPowerSaveMode()
        }.catch {
            Timber.e(it, "An Exception occurred when monitoring the power save mode")
        }.toSharedFlow(appScope)

    override fun monitorScreenLockState(): Flow<ScreenLockState> =
        context.registerReceiverAsFlow(
            flags = ContextCompat.RECEIVER_NOT_EXPORTED,
            Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT,
        ).mapNotNull {
            when (it.action) {
                Intent.ACTION_SCREEN_OFF -> ScreenLockState.Locked
                Intent.ACTION_USER_PRESENT -> ScreenLockState.Unlocked
                else -> null
            }
        }.catch {
            Timber.e(it, "An Exception occurred when monitoring the screen lock state")
        }.toSharedFlow(appScope)
}

private fun <T> Flow<T>.toSharedFlow(
    scope: CoroutineScope,
) = shareIn(scope, started = SharingStarted.WhileSubscribed())
