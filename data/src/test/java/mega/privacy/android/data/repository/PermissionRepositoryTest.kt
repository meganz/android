package mega.privacy.android.data.repository

import android.os.Build
import android.os.Environment
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.PermissionGateway
import mega.privacy.android.data.gateway.preferences.UIPreferencesGateway
import mega.privacy.android.domain.repository.PermissionRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PermissionRepositoryTest {

    private val permissionGateway: PermissionGateway = mock()
    private val uiPreferencesGateway: UIPreferencesGateway = mock()

    private lateinit var permissionRepository: PermissionRepository

    @OptIn(ExperimentalCoroutinesApi::class)
    @BeforeAll
    fun setUp() {
        permissionRepository = PermissionRepositoryImpl(
            permissionGateway,
            uiPreferencesGateway,
            UnconfinedTestDispatcher()
        )
    }

    @BeforeEach
    fun reset() {
        reset(permissionGateway)
    }

    @Test
    fun `test hasMediaPermission returns true when permissions are granted`() {
        whenever(
            permissionGateway.hasPermissions(
                permissionGateway.getImagePermissionByVersion(),
                permissionGateway.getVideoPermissionByVersion()
            )
        ).thenReturn(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            whenever(permissionGateway.hasPermissions(permissionGateway.getPartialMediaPermission()))
                .thenReturn(true)
        }

        val result = permissionRepository.hasMediaPermission()
        assertThat(result).isTrue()
    }

    @Test
    fun `test hasMediaPermission returns false when permissions are not granted`() {
        whenever(
            permissionGateway.hasPermissions(
                permissionGateway.getImagePermissionByVersion(),
                permissionGateway.getVideoPermissionByVersion()
            )
        ).thenReturn(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            whenever(permissionGateway.hasPermissions(permissionGateway.getPartialMediaPermission()))
                .thenReturn(false)
        }

        val result = permissionRepository.hasMediaPermission()
        assertThat(result).isFalse()
    }

    @ParameterizedTest
    @MethodSource("provideAudioPermissions")
    fun `test hasAudioPermission returns correct value based on permission`(
        audioPermissionGranted: Boolean,
        expected: Boolean,
    ) {
        whenever(permissionGateway.hasPermissions(permissionGateway.getAudioPermissionByVersion()))
            .thenReturn(audioPermissionGranted)

        val result = permissionRepository.hasAudioPermission()
        assertThat(result).isEqualTo(expected)
    }

    @ParameterizedTest(name = "granted: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that hasRecordAudioPermission returns the record audio permission state`(
        granted: Boolean,
    ) {
        whenever(permissionGateway.hasPermissions(android.Manifest.permission.RECORD_AUDIO))
            .thenReturn(granted)

        val result = permissionRepository.hasRecordAudioPermission()
        assertThat(result).isEqualTo(granted)
    }

    @Test
    fun `test hasManageExternalStoragePermission returns true when permission is granted`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            whenever(Environment.isExternalStorageManager()).thenReturn(true)
        } else {
            whenever(permissionGateway.hasPermissions(permissionGateway.getReadExternalStoragePermission()))
                .thenReturn(true)
        }

        val result = permissionRepository.hasManageExternalStoragePermission()
        assertThat(result).isTrue()
    }

    @Test
    fun `test hasManageExternalStoragePermission returns false when permission is not granted`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            whenever(Environment.isExternalStorageManager()).thenReturn(false)
        } else {
            whenever(permissionGateway.hasPermissions(permissionGateway.getReadExternalStoragePermission()))
                .thenReturn(false)
        }

        val result = permissionRepository.hasManageExternalStoragePermission()
        assertThat(result).isFalse()
    }

    @ParameterizedTest
    @MethodSource("provideLocationPermissions")
    fun `test isLocationPermissionGranted returns correct value based on permissions`(
        fineLocationGranted: Boolean,
        coarseLocationGranted: Boolean,
        expected: Boolean,
    ) {
        whenever(permissionGateway.hasPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION))
            .thenReturn(fineLocationGranted)
        whenever(permissionGateway.hasPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION))
            .thenReturn(coarseLocationGranted)

        val result = permissionRepository.isLocationPermissionGranted()
        assertThat(result).isEqualTo(expected)
    }

    @Test
    fun `test setNotificationPermissionShownTimestamp sets the timestamp`() = runTest {
        val timestamp = System.currentTimeMillis()
        permissionRepository.setNotificationPermissionShownTimestamp(timestamp)

        verify(uiPreferencesGateway).setNotificationPermissionShownTimestamp(timestamp)
    }

    @Test
    fun `test monitorNotificationPermissionShownTimestamp returns the correct flow`() = runTest {
        val timestamp = System.currentTimeMillis()
        whenever(uiPreferencesGateway.monitorNotificationPermissionShownTimestamp())
            .thenReturn(flowOf(timestamp))

        permissionRepository.monitorNotificationPermissionShownTimestamp().test {
            assertThat(awaitItem()).isEqualTo(timestamp)
            awaitComplete()
        }
    }

    @Test
    fun `test that setMeetingPermissionsEducationShown marks the education as shown in the gateway`() =
        runTest {
            permissionRepository.setMeetingPermissionsEducationShown()

            verify(uiPreferencesGateway).setMeetingPermissionsEducationShown()
        }

    @ParameterizedTest(name = "stored value: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that isMeetingPermissionsEducationShown returns the stored value`(stored: Boolean) =
        runTest {
            whenever(uiPreferencesGateway.monitorMeetingPermissionsEducationShown())
                .thenReturn(flowOf(stored))

            assertThat(permissionRepository.isMeetingPermissionsEducationShown()).isEqualTo(stored)
        }

    @Test
    fun `test that isMeetingPermissionsEducationShown returns false when nothing is stored`() =
        runTest {
            whenever(uiPreferencesGateway.monitorMeetingPermissionsEducationShown())
                .thenReturn(flowOf(null))

            assertThat(permissionRepository.isMeetingPermissionsEducationShown()).isFalse()
        }

    @Test
    fun `test hasNotificationPermission returns true when permission is granted on TIRAMISU+`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
            ).thenReturn(true)

            val result = permissionRepository.hasNotificationPermission()
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `test hasNotificationPermission returns false when permission is not granted on TIRAMISU+`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
            ).thenReturn(false)

            val result = permissionRepository.hasNotificationPermission()
            assertThat(result).isFalse()
        }
    }

    @Test
    fun `test hasNotificationPermission returns true on pre-TIRAMISU devices`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val result = permissionRepository.hasNotificationPermission()
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns true when permissions are granted on Android 34 and above`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion(),
                    permissionGateway.getPartialMediaPermission(),
                )
            ) doReturn true

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isTrue()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns false when permissions are not granted on Android 34 and above`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion(),
                    permissionGateway.getPartialMediaPermission(),
                )
            ) doReturn false

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isFalse()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns true when permissions are granted on Android 33 and above`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion()
                )
            ) doReturn true

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isTrue()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns false when permissions are not granted on Android 33 and above`() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion()
                )
            ) doReturn false

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isFalse()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns true when permissions are granted on Android pre 33`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion()
                )
            ) doReturn true

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isTrue()
        }
    }

    @Test
    fun `test hasCameraUploadsPermission returns false when permissions are not granted on Android pre 33`() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            whenever(
                permissionGateway.hasPermissions(
                    permissionGateway.getImagePermissionByVersion(),
                    permissionGateway.getVideoPermissionByVersion()
                )
            ) doReturn false

            val result = permissionRepository.hasCameraUploadsPermission()

            assertThat(result).isFalse()
        }
    }

    companion object {
        @JvmStatic
        private fun provideLocationPermissions(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(true, false, true),
                Arguments.of(false, true, true),
                Arguments.of(false, false, false)
            )
        }

        @JvmStatic
        private fun provideAudioPermissions(): Stream<Arguments> {
            return Stream.of(
                Arguments.of(true, true),
                Arguments.of(false, false)
            )
        }
    }
}