package mega.privacy.android.feature.photos.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.backgroundwork.BackgroundRestriction
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsFinishedReason
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRestartMode
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsStatusInfo
import mega.privacy.android.domain.usecase.SetInitialCUPreferences
import mega.privacy.android.domain.usecase.backgroundwork.GetBackgroundRestrictionPromptUseCase
import mega.privacy.android.domain.usecase.backgroundwork.SetBackgroundRestrictionPromptDismissedUseCase
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.camerauploads.MonitorCameraUploadsStatusInfoUseCase
import mega.privacy.android.domain.usecase.permisison.HasCameraUploadsPermissionUseCase
import mega.privacy.android.domain.usecase.permisison.HasMediaPermissionUseCase
import mega.privacy.android.domain.usecase.permisison.HasNotificationPermissionUseCase
import mega.privacy.android.domain.usecase.photos.MonitorCameraUploadShownUseCase
import mega.privacy.android.domain.usecase.photos.MonitorEnableCameraUploadBannerVisibilityUseCase
import mega.privacy.android.domain.usecase.photos.ResetEnableCameraUploadBannerVisibilityUseCase
import mega.privacy.android.domain.usecase.photos.SetCameraUploadShownUseCase
import mega.privacy.android.domain.usecase.photos.SetEnableCameraUploadBannerDismissedTimestampUseCase
import mega.privacy.android.domain.usecase.workers.StartCameraUploadUseCase
import mega.privacy.android.domain.usecase.workers.StopCameraUploadsUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MediaCameraUploadViewModelTest {

    private lateinit var underTest: MediaCameraUploadViewModel

    private val monitorCameraUploadsStatusInfoUseCase: MonitorCameraUploadsStatusInfoUseCase =
        mock()
    private val startCameraUploadUseCase: StartCameraUploadUseCase = mock()
    private val hasMediaPermissionUseCase: HasMediaPermissionUseCase = mock()
    private val setInitialCUPreferences: SetInitialCUPreferences = mock()
    private val isCameraUploadsEnabledUseCase: IsCameraUploadsEnabledUseCase = mock()
    private val stopCameraUploadsUseCase: StopCameraUploadsUseCase = mock()
    private val monitorCameraUploadShownUseCase: MonitorCameraUploadShownUseCase = mock()
    private val setCameraUploadShownUseCase: SetCameraUploadShownUseCase = mock()
    private val monitorEnableCameraUploadBannerVisibilityUseCase: MonitorEnableCameraUploadBannerVisibilityUseCase =
        mock()
    private val resetEnableCameraUploadBannerVisibilityUseCase: ResetEnableCameraUploadBannerVisibilityUseCase =
        mock()
    private val setEnableCameraUploadBannerDismissedTimestampUseCase: SetEnableCameraUploadBannerDismissedTimestampUseCase =
        mock()
    private val hasCameraUploadsPermissionUseCase: HasCameraUploadsPermissionUseCase = mock()

    private var cameraUploadsStatusFlow =
        MutableStateFlow<CameraUploadsStatusInfo>(CameraUploadsStatusInfo.Unknown)
    private var cameraUploadShownFlow = MutableStateFlow(false)
    private var enableCameraUploadBannerVisibilityFlow = MutableStateFlow(false)
    private var isCameraUploadsEnabledFlow = MutableStateFlow(false)
    private val hasNotificationPermissionUseCase: HasNotificationPermissionUseCase = mock()
    private val getBackgroundRestrictionPromptUseCase: GetBackgroundRestrictionPromptUseCase = mock()
    private val setBackgroundRestrictionPromptDismissedUseCase: SetBackgroundRestrictionPromptDismissedUseCase =
        mock()

    @BeforeEach
    fun setup() = runTest {
        cameraUploadsStatusFlow = MutableStateFlow(CameraUploadsStatusInfo.Unknown)
        whenever(monitorCameraUploadsStatusInfoUseCase()) doReturn cameraUploadsStatusFlow
        cameraUploadShownFlow = MutableStateFlow(false)
        whenever(
            monitorCameraUploadShownUseCase.cameraUploadShownFlow
        ) doReturn cameraUploadShownFlow
        whenever(hasMediaPermissionUseCase()) doReturn true
        whenever(isCameraUploadsEnabledUseCase()) doReturn true
        enableCameraUploadBannerVisibilityFlow = MutableStateFlow(false)
        whenever(
            monitorEnableCameraUploadBannerVisibilityUseCase.enableCameraUploadBannerVisibilityFlow
        ) doReturn enableCameraUploadBannerVisibilityFlow
        isCameraUploadsEnabledFlow = MutableStateFlow(false)
        whenever(isCameraUploadsEnabledUseCase.monitorCameraUploadsEnabled) doReturn isCameraUploadsEnabledFlow

        underTest = MediaCameraUploadViewModel(
            monitorCameraUploadsStatusInfoUseCase = monitorCameraUploadsStatusInfoUseCase,
            startCameraUploadUseCase = startCameraUploadUseCase,
            hasMediaPermissionUseCase = hasMediaPermissionUseCase,
            setInitialCUPreferences = setInitialCUPreferences,
            isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
            stopCameraUploadsUseCase = stopCameraUploadsUseCase,
            monitorCameraUploadShownUseCase = monitorCameraUploadShownUseCase,
            setCameraUploadShownUseCase = setCameraUploadShownUseCase,
            monitorEnableCameraUploadBannerVisibilityUseCase = monitorEnableCameraUploadBannerVisibilityUseCase,
            resetEnableCameraUploadBannerVisibilityUseCase = resetEnableCameraUploadBannerVisibilityUseCase,
            setEnableCameraUploadBannerDismissedTimestampUseCase = setEnableCameraUploadBannerDismissedTimestampUseCase,
            hasCameraUploadsPermissionUseCase = hasCameraUploadsPermissionUseCase,
            hasNotificationPermissionUseCase = hasNotificationPermissionUseCase,
            getBackgroundRestrictionPromptUseCase = getBackgroundRestrictionPromptUseCase,
            setBackgroundRestrictionPromptDismissedUseCase = setBackgroundRestrictionPromptDismissedUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorCameraUploadsStatusInfoUseCase,
            startCameraUploadUseCase,
            hasMediaPermissionUseCase,
            setInitialCUPreferences,
            isCameraUploadsEnabledUseCase,
            stopCameraUploadsUseCase,
            monitorCameraUploadShownUseCase,
            setCameraUploadShownUseCase,
            monitorEnableCameraUploadBannerVisibilityUseCase,
            resetEnableCameraUploadBannerVisibilityUseCase,
            setEnableCameraUploadBannerDismissedTimestampUseCase,
            hasCameraUploadsPermissionUseCase,
            hasNotificationPermissionUseCase,
            getBackgroundRestrictionPromptUseCase,
            setBackgroundRestrictionPromptDismissedUseCase,
        )
    }

    @Test
    fun `test that the monitoring starts and feature flags are checked when uiState is collected`() =
        runTest {
            underTest.uiState.test { cancelAndConsumeRemainingEvents() }
            verify(monitorCameraUploadsStatusInfoUseCase).invoke()
            verify(monitorCameraUploadShownUseCase).cameraUploadShownFlow
            verify(startCameraUploadUseCase).invoke()
        }

    @Test
    fun `test that setInitialPreferences and setCameraUploadShown are called when cameraUploadShownFlow emits true`() =
        runTest {
            cameraUploadShownFlow.value = true

            underTest.uiState.test { cancelAndConsumeRemainingEvents() }
            verify(setInitialCUPreferences).invoke()
            verify(setCameraUploadShownUseCase).invoke()
        }

    @Test
    fun `test that the Cu status is set to sync when the status info is checking files for upload and the CU status shouldn't be updated for warning`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            cameraUploadsStatusFlow.value = CameraUploadsStatusInfo.CheckFilesForUpload
            underTest.uiState.test {
                val item = expectMostRecentItem()
                assertThat(item.status).isEqualTo(CUStatusUiState.Sync)
            }
        }

    @Test
    fun `test that the UI state shows Uploading toolbar action with progress when status is UploadProgress`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            val totalToUpload = 100
            val totalUploaded = 25
            val progress = Progress(0.25F)
            val progressInfo = CameraUploadsStatusInfo.UploadProgress(
                totalToUpload = totalToUpload,
                totalUploaded = totalUploaded,
                totalUploadedBytes = 0L,
                totalUploadBytes = 0L,
                progress = progress,
                areUploadsPaused = false
            )

            cameraUploadsStatusFlow.value = progressInfo

            underTest.uiState.test {
                val item = expectMostRecentItem()
                assertThat(item.status).isEqualTo(
                    CUStatusUiState.UploadInProgress(
                        progress = progress.floatValue,
                        pending = totalToUpload - totalUploaded,
                    )
                )
            }
        }

    @Test
    fun `test that the status is set to upload complete when the finish reason is completed`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            val totalToUpload = 5
            cameraUploadsStatusFlow.value = CameraUploadsStatusInfo.UploadProgress(
                totalUploaded = 10,
                totalToUpload = totalToUpload,
                totalUploadedBytes = 50,
                totalUploadBytes = 0L,
                progress = Progress(0.25F),
                areUploadsPaused = false
            )

            underTest.uiState.test {
                // Initial emission
                expectMostRecentItem()

                cameraUploadsStatusFlow.value = CameraUploadsStatusInfo.Finished(
                    reason = CameraUploadsFinishedReason.COMPLETED
                )

                val completeState = awaitItem()
                assertThat(completeState.status).isEqualTo(
                    CUStatusUiState.UploadComplete(
                        totalUploaded = totalToUpload
                    )
                )
                assertThat(completeState.uploadComplete).isEqualTo(triggered(content = totalToUpload))
                val upToDateState = awaitItem()
                assertThat(upToDateState.status).isEqualTo(CUStatusUiState.UpToDate)
            }
        }

    @Test
    fun `test that the warning banner is shown when status is Finished with network requirement`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            cameraUploadsStatusFlow.value =
                CameraUploadsStatusInfo.Finished(CameraUploadsFinishedReason.NETWORK_CONNECTION_REQUIREMENT_NOT_MET)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().status).isEqualTo(
                    CUStatusUiState.Warning.NetworkConnectionRequirementNotMet
                )
            }
        }

    @Test
    fun `test that the limited access banner and action are displayed when permissions are denied and handleCameraUploadsPermissionsResult called`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            whenever(hasMediaPermissionUseCase()) doReturn false

            underTest.handleCameraUploadsPermissionsResult()

            underTest.uiState.test {
                assertThat(expectMostRecentItem().status).isEqualTo(
                    CUStatusUiState.Warning.HasLimitedAccess
                )
            }
        }

    @Test
    fun `test that the camera upload is stopped successfully`() = runTest {
        underTest.stopCameraUploads()

        verify(stopCameraUploadsUseCase).invoke(CameraUploadsRestartMode.StopAndDisable)
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `test that the correct CU status is set when CU is disabled`(isVisible: Boolean) =
        runTest {
            isCameraUploadsEnabledFlow.value = false
            enableCameraUploadBannerVisibilityFlow.emit(isVisible)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().status).isEqualTo(
                    CUStatusUiState.Disabled(shouldNotifyUser = isVisible)
                )
            }
        }

    @Test
    fun `test that enable CU banner visibility is reset if visible`() =
        runTest {
            enableCameraUploadBannerVisibilityFlow.emit(true)
            isCameraUploadsEnabledFlow.emit(false)

            underTest.uiState.test { cancelAndConsumeRemainingEvents() }
            verify(resetEnableCameraUploadBannerVisibilityUseCase).invoke()
        }

    @Test
    fun `test that the enable CU banner is successfully dismissed`() = runTest {
        val status = CUStatusUiState.Disabled()

        underTest.dismissCUBanner(status = status)

        verify(setEnableCameraUploadBannerDismissedTimestampUseCase).invoke()
    }

    @Test
    fun `test that the CU access is successfully limited when CU permissions are not granted`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            whenever(hasCameraUploadsPermissionUseCase()) doReturn false

            underTest.checkCameraUploadsPermissions()

            underTest.uiState.test {
                assertThat(expectMostRecentItem().status).isEqualTo(
                    CUStatusUiState.Warning.HasLimitedAccess
                )
            }
        }

    @Test
    fun `test that camera uploads warning action is visible when CU permissions are not granted`() =
        runTest {
            isCameraUploadsEnabledFlow.value = true
            whenever(hasCameraUploadsPermissionUseCase()) doReturn false
            cameraUploadsStatusFlow.emit(
                CameraUploadsStatusInfo.Finished(
                    reason = CameraUploadsFinishedReason.NETWORK_CONNECTION_REQUIREMENT_NOT_MET
                )
            )

            underTest.uiState.test {
                underTest.checkCameraUploadsPermissions()

                assertThat(expectMostRecentItem().status).isEqualTo(
                    CUStatusUiState.Warning.HasLimitedAccess
                )
            }
        }

    @ParameterizedTest
    @EnumSource(
        value = CameraUploadsFinishedReason::class,
        names = ["DEVICE_CHARGING_REQUIREMENT_NOT_MET", "BATTERY_LEVEL_TOO_LOW", "NETWORK_CONNECTION_REQUIREMENT_NOT_MET"]
    )
    fun `test that camera uploads warning action is visible when should show warning action based on the finish reason`(
        finishReason: CameraUploadsFinishedReason,
    ) = runTest {
        isCameraUploadsEnabledFlow.value = true
        whenever(hasCameraUploadsPermissionUseCase()) doReturn true
        cameraUploadsStatusFlow.emit(
            CameraUploadsStatusInfo.Finished(
                reason = finishReason
            )
        )

        underTest.checkCameraUploadsPermissions()

        underTest.uiState.test {
            val expected = when (finishReason) {
                CameraUploadsFinishedReason.DEVICE_CHARGING_REQUIREMENT_NOT_MET -> {
                    CUStatusUiState.Warning.DeviceChargingRequirementNotMet
                }

                CameraUploadsFinishedReason.BATTERY_LEVEL_TOO_LOW -> {
                    CUStatusUiState.Warning.BatteryLevelTooLow
                }

                CameraUploadsFinishedReason.NETWORK_CONNECTION_REQUIREMENT_NOT_MET -> {
                    CUStatusUiState.Warning.NetworkConnectionRequirementNotMet
                }

                else -> CUStatusUiState.None
            }
            assertThat(expectMostRecentItem().status).isEqualTo(expected)
        }
    }

    @Test
    fun `test that the banner is successfully dismissed`() = runTest {
        val status = CUStatusUiState.Disabled()

        underTest.dismissCUBanner(status = status)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().status).isEqualTo(CUStatusUiState.None)
        }
    }

    @Test
    fun `test that dismissing the warning banner leaves the status alone`() = runTest {
        isCameraUploadsEnabledFlow.value = true
        whenever(hasCameraUploadsPermissionUseCase()) doReturn false
        underTest.checkCameraUploadsPermissions()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().status)
                .isEqualTo(CUStatusUiState.Warning.HasLimitedAccess)

            underTest.dismissCUBanner(status = CUStatusUiState.Warning.HasLimitedAccess)

            val after = awaitItem()
            assertThat(after.isWarningBannerDismissed).isTrue()
            assertThat(after.status).isEqualTo(CUStatusUiState.Warning.HasLimitedAccess)
        }
    }

    @Test
    fun `test that tapping the warning icon brings a dismissed banner back`() = runTest {
        underTest.dismissCUBanner(status = CUStatusUiState.Warning.NotificationNotGranted)

        underTest.onWarningStatusClicked()

        underTest.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.isWarningBannerDismissed).isFalse()
            assertThat(state.revealWarningBannerRequest).isEqualTo(1)
        }
    }

    @ParameterizedTest(name = "restriction {0}")
    @EnumSource(BackgroundRestriction::class)
    fun `test that the prompt is set when the use case returns a restriction`(
        restriction: BackgroundRestriction,
    ) = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn restriction

        underTest.checkBackgroundRestriction()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isEqualTo(restriction)
        }
    }

    @Test
    fun `test that the prompt is cleared when the use case returns null`() = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn BackgroundRestriction.BatteryOptimised
        underTest.checkBackgroundRestriction()
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn null

        underTest.checkBackgroundRestriction()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
    }

    @Test
    fun `test that the prompt is cleared on dismiss`() = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn BackgroundRestriction.BackgroundRestricted
        underTest.checkBackgroundRestriction()

        underTest.dismissBackgroundRestrictionPrompt()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
        verify(setBackgroundRestrictionPromptDismissedUseCase).invoke()
    }

    @Test
    fun `test that a check started before the dismiss does not show the prompt again`() = runTest {
        val pending = CompletableDeferred<BackgroundRestriction?>()
        getBackgroundRestrictionPromptUseCase.stub {
            onBlocking { invoke() } doSuspendableAnswer { pending.await() }
        }
        underTest.checkBackgroundRestriction()

        underTest.dismissBackgroundRestrictionPrompt()
        pending.complete(BackgroundRestriction.BatteryOptimised)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
    }

    @Test
    fun `test that the prompt is cleared when the use case fails`() = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn BackgroundRestriction.BatteryOptimised
        underTest.checkBackgroundRestriction()
        whenever(getBackgroundRestrictionPromptUseCase()).thenThrow(RuntimeException("failure"))

        underTest.checkBackgroundRestriction()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
    }

    @Test
    fun `test that a check after the dismiss does not show the prompt again`() = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn BackgroundRestriction.BatteryOptimised
        underTest.checkBackgroundRestriction()
        underTest.dismissBackgroundRestrictionPrompt()

        underTest.checkBackgroundRestriction()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
    }

    @Test
    fun `test that errors from the dismiss use case are ignored`() = runTest {
        whenever(getBackgroundRestrictionPromptUseCase()) doReturn BackgroundRestriction.BatteryOptimised
        underTest.checkBackgroundRestriction()
        whenever(setBackgroundRestrictionPromptDismissedUseCase()).thenThrow(RuntimeException("failure"))

        underTest.dismissBackgroundRestrictionPrompt()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().backgroundRestrictionPrompt).isNull()
        }
    }
}
