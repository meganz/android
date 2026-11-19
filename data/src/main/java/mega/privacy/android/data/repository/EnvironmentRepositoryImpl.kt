package mega.privacy.android.data.repository

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import mega.privacy.android.data.R
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.AppVersionMapper
import mega.privacy.android.data.mapper.environment.AppStandbyBucketMapper
import mega.privacy.android.data.mapper.environment.DevicePowerConnectionStateMapper
import mega.privacy.android.data.mapper.environment.ThermalStateMapper
import mega.privacy.android.data.model.protobuf.TombstoneProtos
import mega.privacy.android.data.wrapper.ApplicationIpAddressWrapper
import mega.privacy.android.domain.entity.AppInfo
import mega.privacy.android.domain.entity.AppVersion
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.DeviceInfo
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.EnvironmentRepository
import timber.log.Timber
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * [EnvironmentRepository] Implementation
 *
 */
internal class EnvironmentRepositoryImpl @Inject constructor(
    private val deviceGateway: DeviceGateway,
    @ApplicationContext private val context: Context,
    private val megaApiGateway: MegaApiGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val applicationIpAddressWrapper: ApplicationIpAddressWrapper,
    private val thermalStateMapper: ThermalStateMapper,
    private val devicePowerConnectionStateMapper: DevicePowerConnectionStateMapper,
    private val appVersionMapper: AppVersionMapper,
    private val appStandbyBucketMapper: AppStandbyBucketMapper,
) : EnvironmentRepository {
    private val isHistoricalProcessExitReasonsFetched = AtomicBoolean(false)

    override suspend fun getDeviceInfo() =
        withContext(ioDispatcher) { DeviceInfo(getDeviceInfoName(), getLanguage()) }

    override fun getDeviceName(): String = deviceGateway.getDeviceName()

    private fun getDeviceInfoName(): String {
        val manufacturer = deviceGateway.getManufacturerName().run {
            if (this.equals("HTC", true)) uppercase() else this
        }
        val model = deviceGateway.getDeviceModel()
        return "$manufacturer $model"
    }

    private fun getLanguage(): String = deviceGateway.getCurrentDeviceLanguage()

    override fun getAppInfo(): AppInfo = AppInfo(
        appVersion = context.getString(R.string.app_version),
        sdkVersion = megaApiGateway.getSdkVersion(),
    )

    override fun getAppVersion() = appVersionMapper(context.getString(R.string.app_version))

    override fun getDeviceSdkVersionInt() = deviceGateway.getSdkVersionInt()

    override fun getDeviceSdkVersionName() = deviceGateway.getSdkVersionName()

    override suspend fun getDeviceMemorySizeInBytes() = withContext(ioDispatcher) {
        deviceGateway.getDeviceMemory()
    }

    override val now: Long
        get() = deviceGateway.now

    override val nanoTime: Long
        get() = deviceGateway.nanoTime

    override suspend fun getLocalIpAddress() = withContext(ioDispatcher) {
        deviceGateway.getLocalIpAddress().also {
            Timber.d("Device local ip address $it")
        }
    }

    override fun setIpAddress(ipAddress: String?) =
        applicationIpAddressWrapper.setIpAddress(ipAddress)

    override fun getIpAddress() = applicationIpAddressWrapper.getIpAddress().also {
        Timber.d("Current Ip Address $it")
    }

    override fun monitorThermalState() =
        deviceGateway.monitorThermalState.map { thermalStateMapper(it) }

    override fun getBatteryInfo(): BatteryInfo = deviceGateway.getBatteryInfo(intent = null)

    override fun monitorBatteryInfo() =
        deviceGateway.monitorBatteryInfo
            .onStart { emit(getBatteryInfo()) }
            .flowOn(ioDispatcher)

    override fun monitorDevicePowerConnectionState() =
        deviceGateway.monitorDevicePowerConnectionState.map { devicePowerConnectionStateMapper(it) }

    override fun monitorPowerSaveMode() =
        deviceGateway.monitorPowerSaveState
            .onStart { emit(deviceGateway.isInPowerSaveMode()) }
            .flowOn(ioDispatcher)

    override fun monitorScreenLockState() = deviceGateway.monitorScreenLockState()

    override fun availableProcessors() =
        deviceGateway.getAvailableProcessors()

    override suspend fun getHistoricalProcessExitReasons() {
        if (isHistoricalProcessExitReasonsFetched.get()) return
        withContext(NonCancellable) {
            isHistoricalProcessExitReasonsFetched.set(true)
            withContext(ioDispatcher) {
                (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.let { activityManager ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val exitReasons = activityManager.getHistoricalProcessExitReasons(
                            /* packageName = */null,
                            /* pid = */0,
                            /* maxNum = */3
                        )
                        exitReasons.forEach { exitReason ->
                            if (exitReason.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                                // Get the tombstone input stream.
                                exitReason.traceInputStream?.use {
                                    // The tombstone parser built with protoc uses the tombstone schema, then parses the trace.
                                    val tombstone =
                                        TombstoneProtos.Tombstone.parseFrom(it)
                                    Timber.e("Cause ${tombstone.causesList}")
                                    val tid = tombstone.tid
                                    tombstone.threadsMap[tid]?.let { thread ->
                                        Timber.e("${thread.currentBacktraceList}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override suspend fun getBackgroundExecutionState() = withContext(ioDispatcher) {
        BackgroundExecutionState(
            isIgnoringBatteryOptimizations = deviceGateway.isIgnoringBatteryOptimizations(),
            isBackgroundRestricted = deviceGateway.isBackgroundRestricted(),
            standbyBucket = appStandbyBucketMapper(deviceGateway.getAppStandbyBucket()),
            isPowerSaveMode = deviceGateway.isInPowerSaveMode(),
            isDeviceIdleMode = deviceGateway.isDeviceIdleMode(),
        )
    }

    override suspend fun getLastProcessExitReason() = withContext(ioDispatcher) {
        when (deviceGateway.getLastProcessExitReason()) {
            null -> ProcessExitReason.Unknown
            REASON_USER_REQUESTED, REASON_USER_STOPPED -> ProcessExitReason.UserForceStop
            else -> ProcessExitReason.Other
        }
    }

    override suspend fun getBootCount() = withContext(ioDispatcher) {
        deviceGateway.getBootCount()
    }

    override fun getProcessStartElapsedRealtime() = deviceGateway.getProcessStartElapsedRealtime()

    override fun getElapsedRealtime() = deviceGateway.getElapsedRealtime()

    override suspend fun getAppVersionCode() = withContext(ioDispatcher) {
        deviceGateway.getAppVersionCode()
    }

    override fun getTimezone(): String = deviceGateway.getTimezone()

    override fun getLocale(): Locale = context.resources.configuration.locales
        .takeIf { it.size() > 0 }
        ?.get(0)
        ?: Locale.getDefault()
}

// ApplicationExitInfo values, copied because they need API 30 (minSdk is 28).
private const val REASON_USER_REQUESTED = 10
private const val REASON_USER_STOPPED = 11
