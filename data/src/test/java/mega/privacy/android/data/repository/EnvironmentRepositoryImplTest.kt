package mega.privacy.android.data.repository

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.R
import mega.privacy.android.data.gateway.DeviceGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.AppVersionMapper
import mega.privacy.android.data.mapper.environment.AppStandbyBucketMapper
import mega.privacy.android.data.mapper.environment.DevicePowerConnectionStateMapper
import mega.privacy.android.data.mapper.environment.ThermalStateMapper
import mega.privacy.android.data.wrapper.ApplicationIpAddressWrapper
import mega.privacy.android.domain.entity.BatteryInfo
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.entity.environment.DevicePowerConnectionState
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.entity.environment.ScreenLockState
import mega.privacy.android.domain.entity.environment.ThermalState
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import java.util.Locale
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class EnvironmentRepositoryImplTest {
    private lateinit var underTest: EnvironmentRepository

    private val deviceGateway = mock<DeviceGateway>()

    private val context = mock<Context>()

    private val megaApiGateway = mock<MegaApiGateway>()
    private val applicationIpAddressWrapper = mock<ApplicationIpAddressWrapper>()
    private val thermalStateMapper = mock<ThermalStateMapper>()
    private val devicePowerConnectionStateMapper = mock<DevicePowerConnectionStateMapper>()
    private val appVersionMapper = mock<AppVersionMapper>()
    private val appStandbyBucketMapper = mock<AppStandbyBucketMapper>()

    @BeforeAll
    fun setUp() {
        underTest = EnvironmentRepositoryImpl(
            deviceGateway = deviceGateway,
            context = context,
            megaApiGateway = megaApiGateway,
            ioDispatcher = UnconfinedTestDispatcher(),
            applicationIpAddressWrapper = applicationIpAddressWrapper,
            thermalStateMapper = thermalStateMapper,
            devicePowerConnectionStateMapper = devicePowerConnectionStateMapper,
            appVersionMapper = appVersionMapper,
            appStandbyBucketMapper = appStandbyBucketMapper,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            deviceGateway,
            context,
            megaApiGateway,
            applicationIpAddressWrapper,
            thermalStateMapper,
            devicePowerConnectionStateMapper,
            appVersionMapper,
            appStandbyBucketMapper,
        )
        whenever(deviceGateway.getCurrentDeviceLanguage()).thenReturn("en")
    }

    @Test
    fun `test that device manufacturer and model are included in device name`() = runTest {
        val manufacturer = "manufacturer"
        val model = "model"
        whenever(deviceGateway.getManufacturerName()).thenReturn(manufacturer)
        whenever(deviceGateway.getDeviceModel()).thenReturn(model)

        val (device, _) = underTest.getDeviceInfo()

        assertThat(device).isEqualTo("$manufacturer $model")
    }

    @Test
    fun `test that htc is capitalised`() = runTest {
        val manufacturer = "htc"
        val model = "model"
        whenever(deviceGateway.getManufacturerName()).thenReturn(manufacturer.lowercase())
        whenever(deviceGateway.getDeviceModel()).thenReturn(model)

        val (device, _) = underTest.getDeviceInfo()

        assertThat(device).isEqualTo("${manufacturer.uppercase()} $model")
    }

    @Test
    fun `test that getDeviceName returns the device name from the gateway`() = runTest {
        val expected = "manufacturer deviceName"
        whenever(deviceGateway.getDeviceName()).thenReturn(expected)

        assertThat(underTest.getDeviceName()).isEqualTo(expected)
    }

    @Test
    fun `test that application information is returned`() = runTest {
        val expectedVersion = "expectedVersion"
        val expectedSdkVersion = "expectedSdkVersion"

        whenever(context.getString(R.string.app_version)).thenReturn(expectedVersion)
        whenever(megaApiGateway.getSdkVersion()).thenReturn(expectedSdkVersion)

        val (appVersion, sdkVersion) = underTest.getAppInfo()
        assertThat(appVersion).isEqualTo(expectedVersion)
        assertThat(sdkVersion).isEqualTo(expectedSdkVersion)
    }

    @Test
    fun `test that thermal state is correctly returned`() =
        runTest {
            val expected = ThermalState.ThermalStateCritical
            val thermalStatus = 1
            whenever(deviceGateway.monitorThermalState).thenReturn(
                flowOf(thermalStatus)
            )
            whenever(thermalStateMapper(thermalStatus)).thenReturn(expected)
            underTest.monitorThermalState().test {
                assertThat(awaitItem()).isEqualTo(expected)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @ParameterizedTest(name = "device charging: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that charging state is correctly returned`(
        isCharging: Boolean,
    ) = runTest {
        whenever(deviceGateway.getBatteryInfo(null)).thenReturn(
            BatteryInfo(100, isCharging)
        )
        whenever(deviceGateway.monitorBatteryInfo).thenReturn(
            flowOf(BatteryInfo(100, isCharging))
        )
        assertThat(underTest.getBatteryInfo().isCharging).isEqualTo(isCharging)
        underTest.monitorBatteryInfo().test {
            assertThat(awaitItem().isCharging).isEqualTo(isCharging)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that battery level is correctly returned`() = runTest {
        val batteryLevel = 100
        whenever(deviceGateway.getBatteryInfo(null)).thenReturn(
            BatteryInfo(batteryLevel, true)
        )
        whenever(deviceGateway.monitorBatteryInfo).thenReturn(
            flowOf(BatteryInfo(batteryLevel, true))
        )
        assertThat(underTest.getBatteryInfo().level).isEqualTo(batteryLevel)
        underTest.monitorBatteryInfo().test {
            assertThat(awaitItem().level).isEqualTo(batteryLevel)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the correct device power connection state is returned`() = runTest {
        val expectedState = DevicePowerConnectionState.Connected
        val powerType = Intent.ACTION_POWER_CONNECTED
        whenever(devicePowerConnectionStateMapper(powerType)).thenReturn(expectedState)
        whenever(deviceGateway.monitorDevicePowerConnectionState).thenReturn(
            flowOf(powerType)
        )

        underTest.monitorDevicePowerConnectionState().test {
            assertThat(awaitItem()).isEqualTo(expectedState)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorPowerSaveMode emits the current state followed by updates`() = runTest {
        whenever(deviceGateway.isInPowerSaveMode()).thenReturn(false)
        whenever(deviceGateway.monitorPowerSaveState).thenReturn(flowOf(true))

        underTest.monitorPowerSaveMode().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the screen lock state is returned from the gateway`() = runTest {
        whenever(deviceGateway.monitorScreenLockState()).thenReturn(
            flowOf(ScreenLockState.Locked, ScreenLockState.Unlocked)
        )

        underTest.monitorScreenLockState().test {
            assertThat(awaitItem()).isEqualTo(ScreenLockState.Locked)
            assertThat(awaitItem()).isEqualTo(ScreenLockState.Unlocked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that getTimezone returns the correct timezone`() = runTest {
        val expectedTimezone = "expectedTimezone"
        whenever(deviceGateway.getTimezone()).thenReturn(expectedTimezone)

        assertThat(underTest.getTimezone()).isEqualTo(expectedTimezone)
    }

    @Test
    fun `test that getLocale returns the first locale from configuration when available`() {
        val expectedLocale = Locale("fr", "FR")
        val localeList = mock<LocaleList> {
            on { size() }.thenReturn(1)
            on { get(0) }.thenReturn(expectedLocale)
        }
        val configuration = mock<Configuration>()
        val resources = mock<Resources>()
        whenever(context.resources).thenReturn(resources)
        whenever(resources.configuration).thenReturn(configuration)
        whenever(configuration.locales).thenReturn(localeList)

        val actual = underTest.getLocale()

        assertThat(actual).isEqualTo(expectedLocale)
    }

    @Test
    fun `test that getLocale returns default locale when configuration locales list is empty`() {
        val defaultLocale = Locale.getDefault()
        val localeList = mock<LocaleList> {
            on { size() }.thenReturn(0)
        }
        val configuration = mock<Configuration>()
        val resources = mock<Resources>()
        whenever(context.resources).thenReturn(resources)
        whenever(resources.configuration).thenReturn(configuration)
        whenever(configuration.locales).thenReturn(localeList)

        val actual = underTest.getLocale()

        assertThat(actual).isEqualTo(defaultLocale)
    }

    @Test
    fun `test that getBackgroundExecutionState returns the gateway values`() = runTest {
        val bucket = 40
        whenever(deviceGateway.isIgnoringBatteryOptimizations()).thenReturn(true)
        whenever(deviceGateway.isBackgroundRestricted()).thenReturn(true)
        whenever(deviceGateway.getAppStandbyBucket()).thenReturn(bucket)
        whenever(appStandbyBucketMapper(bucket)).thenReturn(AppStandbyBucket.Rare)
        whenever(deviceGateway.isInPowerSaveMode()).thenReturn(true)
        whenever(deviceGateway.isDeviceIdleMode()).thenReturn(true)

        assertThat(underTest.getBackgroundExecutionState()).isEqualTo(
            BackgroundExecutionState(
                isIgnoringBatteryOptimizations = true,
                isBackgroundRestricted = true,
                standbyBucket = AppStandbyBucket.Rare,
                isPowerSaveMode = true,
                isDeviceIdleMode = true,
            )
        )
    }

    @ParameterizedTest(name = "exit reason: {0}")
    @ValueSource(ints = [10, 11])
    fun `test that getLastProcessExitReason maps a user force stop`(reason: Int) = runTest {
        whenever(deviceGateway.getLastProcessExitReason()).thenReturn(reason)

        assertThat(underTest.getLastProcessExitReason()).isEqualTo(ProcessExitReason.UserForceStop)
    }

    @ParameterizedTest(name = "exit reason: {0}")
    @ValueSource(ints = [0, 2, 4, 5, 13])
    fun `test that getLastProcessExitReason returns Other when the reason is not a force stop`(
        reason: Int,
    ) = runTest {
        whenever(deviceGateway.getLastProcessExitReason()).thenReturn(reason)

        assertThat(underTest.getLastProcessExitReason()).isEqualTo(ProcessExitReason.Other)
    }

    @Test
    fun `test that getLastProcessExitReason returns Unknown when no reason is recorded`() = runTest {
        whenever(deviceGateway.getLastProcessExitReason()).thenReturn(null)

        assertThat(underTest.getLastProcessExitReason()).isEqualTo(ProcessExitReason.Unknown)
    }

    @Test
    fun `test that getBootCount returns null when the setting is missing`() = runTest {
        whenever(deviceGateway.getBootCount()).thenReturn(null)

        assertThat(underTest.getBootCount()).isNull()
    }

    @Test
    fun `test that getBootCount returns the gateway value`() = runTest {
        whenever(deviceGateway.getBootCount()).thenReturn(42)

        assertThat(underTest.getBootCount()).isEqualTo(42)
    }

    @Test
    fun `test that getProcessStartElapsedRealtime returns the gateway value`() {
        whenever(deviceGateway.getProcessStartElapsedRealtime()).thenReturn(123_456L)

        assertThat(underTest.getProcessStartElapsedRealtime()).isEqualTo(123_456L)
    }

    @Test
    fun `test that getAppVersionCode returns the gateway value`() = runTest {
        whenever(deviceGateway.getAppVersionCode()).thenReturn(261_600_123L)

        assertThat(underTest.getAppVersionCode()).isEqualTo(261_600_123L)
    }
}
