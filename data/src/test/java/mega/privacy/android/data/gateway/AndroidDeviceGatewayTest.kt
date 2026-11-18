package mega.privacy.android.data.gateway

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.TimeZone

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class AndroidDeviceGatewayTest {

    private val context = mock<Context>()
    private val powerManager = mock<PowerManager>()
    private val activityManager = mock<ActivityManager>()
    private val usageStatsManager = mock<UsageStatsManager>()
    private val packageManager = mock<PackageManager>()

    private val underTest = AndroidDeviceGateway(
        context = context,
        appScope = TestScope(StandardTestDispatcher()),
    )

    private val originalTimeZone = TimeZone.getDefault()

    @BeforeEach
    fun setUp() {
        reset(context, powerManager, activityManager, usageStatsManager, packageManager)
        whenever(context.packageName).thenReturn(PACKAGE_NAME)
        whenever(context.packageManager).thenReturn(packageManager)
        whenever(context.getSystemService(Context.POWER_SERVICE)).thenReturn(powerManager)
        whenever(context.getSystemService(Context.ACTIVITY_SERVICE)).thenReturn(activityManager)
        whenever(context.getSystemService(Context.USAGE_STATS_SERVICE))
            .thenReturn(usageStatsManager)
    }

    @AfterEach
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `test that getCurrentTimezoneOffset returns positive offset with sign for east of UTC`() {
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+09:00"))

        assertThat(underTest.getCurrentTimezoneOffset()).isEqualTo("+09:00")
    }

    @Test
    fun `test that getCurrentTimezoneOffset returns negative offset with sign for west of UTC`() {
        TimeZone.setDefault(TimeZone.getTimeZone("GMT-05:30"))

        assertThat(underTest.getCurrentTimezoneOffset()).isEqualTo("-05:30")
    }

    @Test
    fun `test that getCurrentTimezoneOffset returns plus zero zero for UTC`() {
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+00:00"))

        assertThat(underTest.getCurrentTimezoneOffset()).isEqualTo("+00:00")
    }

    @ParameterizedTest(name = "ignoring: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isIgnoringBatteryOptimizations returns the power manager value for the app`(
        isIgnoring: Boolean,
    ) {
        whenever(powerManager.isIgnoringBatteryOptimizations(PACKAGE_NAME)).thenReturn(isIgnoring)

        assertThat(underTest.isIgnoringBatteryOptimizations()).isEqualTo(isIgnoring)
    }

    @ParameterizedTest(name = "restricted: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isBackgroundRestricted returns the activity manager value`(
        isRestricted: Boolean,
    ) {
        whenever(activityManager.isBackgroundRestricted).thenReturn(isRestricted)

        assertThat(underTest.isBackgroundRestricted()).isEqualTo(isRestricted)
    }

    @Test
    fun `test that getAppStandbyBucket returns the usage stats manager value`() {
        whenever(usageStatsManager.appStandbyBucket).thenReturn(40)

        assertThat(underTest.getAppStandbyBucket()).isEqualTo(40)
    }

    @ParameterizedTest(name = "idle: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isDeviceIdleMode returns the power manager value`(isIdle: Boolean) {
        whenever(powerManager.isDeviceIdleMode).thenReturn(isIdle)

        assertThat(underTest.isDeviceIdleMode()).isEqualTo(isIdle)
    }

    @Test
    fun `test that the background state methods return false and bucket zero when the services are missing`() {
        whenever(context.getSystemService(any<String>())).thenReturn(null)

        assertThat(underTest.isIgnoringBatteryOptimizations()).isFalse()
        assertThat(underTest.isBackgroundRestricted()).isFalse()
        assertThat(underTest.isDeviceIdleMode()).isFalse()
        assertThat(underTest.getAppStandbyBucket()).isEqualTo(0)
    }

    @Test
    fun `test that getBootCount returns null when the setting is missing`() {
        mockStatic(Settings.Global::class.java).use {
            it.`when`<Int> {
                Settings.Global.getInt(anyOrNull<ContentResolver>(), eq(Settings.Global.BOOT_COUNT), eq(-1))
            }.thenReturn(-1)

            assertThat(underTest.getBootCount()).isNull()
        }
    }

    @Test
    fun `test that getBootCount returns the setting value`() {
        mockStatic(Settings.Global::class.java).use {
            it.`when`<Int> {
                Settings.Global.getInt(anyOrNull<ContentResolver>(), eq(Settings.Global.BOOT_COUNT), eq(-1))
            }.thenReturn(7)

            assertThat(underTest.getBootCount()).isEqualTo(7)
        }
    }

    @Test
    fun `test that getAppVersionCode returns the long version code of the app`() {
        val packageInfo = mock<PackageInfo> {
            on { longVersionCode }.thenReturn(261_600_123L)
        }
        whenever(packageManager.getPackageInfo(PACKAGE_NAME, 0)).thenReturn(packageInfo)

        assertThat(underTest.getAppVersionCode()).isEqualTo(261_600_123L)
    }

    companion object {
        private const val PACKAGE_NAME = "mega.privacy.android.app"
    }
}
