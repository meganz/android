package mega.privacy.android.feature.chat.meeting.onboarding

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.entity.chat.ChatVideoUpdate
import mega.privacy.android.domain.usecase.GetMyAvatarColorUseCase
import mega.privacy.android.domain.usecase.GetUserFullNameUseCase
import mega.privacy.android.domain.usecase.avatar.GetMyAvatarFileUseCase
import mega.privacy.android.domain.usecase.call.GetDefaultCallAudioDeviceUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import mega.privacy.android.domain.usecase.call.RouteCallAudioUseCase
import mega.privacy.android.domain.usecase.call.SetCallSpeakerUseCase
import mega.privacy.android.domain.usecase.call.SetChatVideoInDeviceUseCase
import mega.privacy.android.domain.usecase.chat.GetChatLocalVideoUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.IsMeetingPermissionsEducationShownUseCase
import mega.privacy.android.domain.usecase.meeting.SetMeetingPermissionsEducationShownUseCase
import mega.privacy.android.domain.usecase.meeting.StartVideoDeviceUseCase
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingAudioOutput
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingAvatar
import mega.privacy.android.feature.chat.meeting.onboarding.model.MeetingOnboardingUiState
import mega.privacy.android.navigation.destination.CallStartSettings
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
class MeetingOnboardingViewModelTest {

    private lateinit var underTest: MeetingOnboardingViewModel
    private lateinit var applicationScope: CoroutineScope

    private val getMyAvatarFileUseCase = mock<GetMyAvatarFileUseCase>()
    private val getMyAvatarColorUseCase = mock<GetMyAvatarColorUseCase>()
    private val getUserFullNameUseCase = mock<GetUserFullNameUseCase>()
    private val getDefaultCallAudioDeviceUseCase = mock<GetDefaultCallAudioDeviceUseCase>()
    private val routeCallAudioUseCase = mock<RouteCallAudioUseCase>()
    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val setCallSpeakerUseCase = mock<SetCallSpeakerUseCase>()
    private val setChatVideoInDeviceUseCase = mock<SetChatVideoInDeviceUseCase>()
    private val startVideoDeviceUseCase = mock<StartVideoDeviceUseCase>()
    private val getChatLocalVideoUpdatesUseCase = mock<GetChatLocalVideoUpdatesUseCase>()
    private val isMeetingPermissionsEducationShownUseCase =
        mock<IsMeetingPermissionsEducationShownUseCase>()
    private val setMeetingPermissionsEducationShownUseCase =
        mock<SetMeetingPermissionsEducationShownUseCase>()

    private val avatarFile = File("avatar.jpg")
    private val audioRoute = MutableStateFlow(
        AudioRoute(
            current = AudioDevice.SpeakerPhone,
            available = setOf(AudioDevice.SpeakerPhone, AudioDevice.Earpiece),
        )
    )

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        getMyAvatarFileUseCase.stub { onBlocking { invoke(any()) } doReturn avatarFile }
        getMyAvatarColorUseCase.stub { onBlocking { invoke() } doReturn AVATAR_COLOR }
        getUserFullNameUseCase.stub { onBlocking { invoke(any()) } doReturn USER_NAME }
        getDefaultCallAudioDeviceUseCase.stub {
            on { invoke(CallAudioScenario.MeetingOnboarding) } doReturn AudioDevice.SpeakerPhone
        }
        monitorCallAudioRouteUseCase.stub { on { invoke() } doReturn audioRoute }
        isMeetingPermissionsEducationShownUseCase.stub { onBlocking { invoke() } doReturn false }
        underTest = createViewModel(isGuest = false)
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            getMyAvatarFileUseCase,
            getMyAvatarColorUseCase,
            getUserFullNameUseCase,
            getDefaultCallAudioDeviceUseCase,
            routeCallAudioUseCase,
            monitorCallAudioRouteUseCase,
            setCallSpeakerUseCase,
            setChatVideoInDeviceUseCase,
            startVideoDeviceUseCase,
            getChatLocalVideoUpdatesUseCase,
            isMeetingPermissionsEducationShownUseCase,
            setMeetingPermissionsEducationShownUseCase,
        )
    }

    @Test
    fun `test that uiState starts with the microphone and the camera off`() = runTest {
        underTest.uiState.test {
            val actual = awaitDataState()
            assertThat(actual.isMicEnabled).isFalse()
            assertThat(actual.isCameraEnabled).isFalse()
            assertThat(actual.audioOutput).isEqualTo(MeetingAudioOutput.Speaker)
            assertThat(actual.enterCallEvent).isEqualTo(StateEventWithContentConsumed)
            assertThat(actual.audioOutputChangedEvent).isEqualTo(StateEventWithContentConsumed)
        }
    }

    @Test
    fun `test that uiState contains the user avatar when the user is logged in`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().avatar).isEqualTo(
                MeetingOnboardingAvatar.User(
                    imageFile = avatarFile,
                    name = USER_NAME,
                    color = AVATAR_COLOR,
                )
            )
        }
    }

    @Test
    fun `test that uiState contains the user avatar without an image when the avatar file fails`() =
        runTest {
            getMyAvatarFileUseCase.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException("No avatar")
            }

            underTest.uiState.test {
                assertThat(awaitDataState().avatar).isEqualTo(
                    MeetingOnboardingAvatar.User(
                        imageFile = null,
                        name = USER_NAME,
                        color = AVATAR_COLOR,
                    )
                )
            }
        }

    @Test
    fun `test that uiState contains the guest avatar when the user is a guest`() = runTest {
        underTest = createViewModel(isGuest = true)

        underTest.uiState.test {
            assertThat(awaitDataState().avatar).isEqualTo(MeetingOnboardingAvatar.Guest)
        }
        verifyNoInteractions(getMyAvatarFileUseCase, getUserFullNameUseCase, getMyAvatarColorUseCase)
    }

    @Test
    fun `test that uiState starts the call audio routing on the onboarding default device`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
            }

            verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone)
        }

    @ParameterizedTest(name = "when the current device is {0}")
    @MethodSource("provideAudioOutputs")
    fun `test that uiState maps the current call audio device to the audio output`(
        device: AudioDevice,
        expected: MeetingAudioOutput,
    ) = runTest {
        audioRoute.value = AudioRoute(current = device, available = emptySet())

        underTest.uiState.test {
            assertThat(awaitDataState().audioOutput).isEqualTo(expected)
        }
    }

    @Test
    fun `test that uiState updates the audio output when the call audio route changes`() =
        runTest {
            underTest.uiState.test {
                assertThat(awaitDataState().audioOutput).isEqualTo(MeetingAudioOutput.Speaker)

                audioRoute.value = AudioRoute(
                    current = AudioDevice.Bluetooth,
                    available = setOf(AudioDevice.Bluetooth, AudioDevice.SpeakerPhone),
                )

                assertThat(awaitDataState().audioOutput).isEqualTo(MeetingAudioOutput.Headphones)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that uiState triggers the audio output changed event when the call audio route changes without a tap`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()

                audioRoute.value = AudioRoute(
                    current = AudioDevice.WiredHeadset,
                    available = setOf(AudioDevice.WiredHeadset, AudioDevice.SpeakerPhone),
                )

                assertThat(awaitAudioOutputChangedEvent().content)
                    .isEqualTo(MeetingAudioOutput.Headphones)
            }
        }

    @Test
    fun `test that uiState does not trigger the audio output changed event when the user changes the speaker`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()

                underTest.onSpeakerChanged(false)
                audioRoute.value = AudioRoute(
                    current = AudioDevice.Earpiece,
                    available = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone),
                )

                val actual = awaitDataState()
                assertThat(actual.audioOutput).isEqualTo(MeetingAudioOutput.Earpiece)
                assertThat(actual.audioOutputChangedEvent).isEqualTo(StateEventWithContentConsumed)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState triggers the audio output changed event when the route changes without a tap after a user change`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onSpeakerChanged(false)
                audioRoute.value = AudioRoute(
                    current = AudioDevice.Earpiece,
                    available = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone),
                )
                awaitDataState()

                audioRoute.value = AudioRoute(
                    current = AudioDevice.Bluetooth,
                    available = setOf(AudioDevice.Bluetooth, AudioDevice.SpeakerPhone),
                )

                assertThat(awaitAudioOutputChangedEvent().content)
                    .isEqualTo(MeetingAudioOutput.Headphones)
            }
        }

    @Test
    fun `test that uiState does not trigger the audio output changed event for the initial route`() =
        runTest {
            audioRoute.value = AudioRoute(current = AudioDevice.None, available = emptySet())

            underTest.uiState.test {
                assertThat(awaitDataState().audioOutput).isEqualTo(MeetingAudioOutput.Unavailable)

                audioRoute.value = AudioRoute(
                    current = AudioDevice.SpeakerPhone,
                    available = setOf(AudioDevice.SpeakerPhone, AudioDevice.Earpiece),
                )

                val actual = awaitDataState()
                assertThat(actual.audioOutput).isEqualTo(MeetingAudioOutput.Speaker)
                assertThat(actual.audioOutputChangedEvent).isEqualTo(StateEventWithContentConsumed)
                expectNoEvents()
            }
        }

    @Test
    fun `test that onAudioOutputChangedEventConsumed consumes the event`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            audioRoute.value = AudioRoute(
                current = AudioDevice.WiredHeadset,
                available = setOf(AudioDevice.WiredHeadset, AudioDevice.SpeakerPhone),
            )
            awaitAudioOutputChangedEvent()

            underTest.onAudioOutputChangedEventConsumed()

            assertThat(awaitDataState().audioOutputChangedEvent)
                .isEqualTo(StateEventWithContentConsumed)
        }
    }

    @Test
    fun `test that uiState requires the permission education when it has not shown`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().isPermissionsEducationRequired).isTrue()
        }
    }

    @Test
    fun `test that uiState does not require the permission education when it has shown`() =
        runTest {
            isMeetingPermissionsEducationShownUseCase.stub { onBlocking { invoke() } doReturn true }

            underTest.uiState.test {
                assertThat(awaitDataState().isPermissionsEducationRequired).isFalse()
            }
        }

    @Test
    fun `test that onPermissionsEducationShown saves the state and clears the requirement`() =
        runTest {
            underTest.uiState.test {
                assertThat(awaitDataState().isPermissionsEducationRequired).isTrue()

                underTest.onPermissionsEducationShown()

                assertThat(awaitDataState().isPermissionsEducationRequired).isFalse()
            }
            verify(setMeetingPermissionsEducationShownUseCase).invoke()
        }

    @Test
    fun `test that onMicChanged updates the microphone state`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().isMicEnabled).isFalse()

            underTest.onMicChanged(true)

            assertThat(awaitDataState().isMicEnabled).isTrue()
        }
    }

    @Test
    fun `test that onCameraChanged opens the camera and updates the camera state`() = runTest {
        underTest.uiState.test {
            assertThat(awaitDataState().isCameraEnabled).isFalse()

            underTest.onCameraChanged(true)

            assertThat(awaitDataState().isCameraEnabled).isTrue()
        }
        verify(startVideoDeviceUseCase).invoke(true)
    }

    @Test
    fun `test that onCameraChanged selects the front camera before it opens the camera`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()

                underTest.onCameraChanged(true)

                assertThat(awaitDataState().isCameraEnabled).isTrue()
            }
            inOrder(setChatVideoInDeviceUseCase, startVideoDeviceUseCase) {
                verify(setChatVideoInDeviceUseCase).invoke(true)
                verify(startVideoDeviceUseCase).invoke(true)
            }
        }

    @Test
    fun `test that onCameraChanged keeps the camera closed when the front camera selection fails`() =
        runTest {
            setChatVideoInDeviceUseCase.stub {
                onBlocking { invoke(any()) } doThrow IllegalStateException("Camera not found")
            }

            underTest.uiState.test {
                awaitDataState()

                underTest.onCameraChanged(true)

                expectNoEvents()
                assertThat((underTest.uiState.value as MeetingOnboardingUiState.Data).isCameraEnabled)
                    .isFalse()
            }
            verify(startVideoDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that onCameraChanged does not select a camera when it releases the camera`() =
        runTest {
            underTest.uiState.test {
                awaitDataState()
                underTest.onCameraChanged(true)
                awaitDataState()

                underTest.onCameraChanged(false)

                assertThat(awaitDataState().isCameraEnabled).isFalse()
            }
            verify(setChatVideoInDeviceUseCase, times(1)).invoke(any())
            verify(startVideoDeviceUseCase).invoke(false)
        }

    @Test
    fun `test that onCameraChanged keeps the camera off when the camera fails to open`() =
        runTest {
            startVideoDeviceUseCase.stub {
                onBlocking { invoke(true) } doThrow RuntimeException("No camera")
            }

            underTest.uiState.test {
                awaitDataState()

                underTest.onCameraChanged(true)

                expectNoEvents()
                assertThat((underTest.uiState.value as MeetingOnboardingUiState.Data).isCameraEnabled)
                    .isFalse()
            }
        }

    @Test
    fun `test that onSpeakerChanged routes the call audio to the speaker`() = runTest {
        underTest.onSpeakerChanged(false)

        verify(setCallSpeakerUseCase).invoke(false)
    }

    @Test
    fun `test that getLocalVideoFrames returns the local video updates`() = runTest {
        val frame = ChatVideoUpdate(width = 2, height = 1, byteBuffer = ByteArray(8))
        getChatLocalVideoUpdatesUseCase.stub { on { invoke(any()) } doReturn flowOf(frame) }

        underTest.getLocalVideoFrames().test {
            assertThat(awaitItem()).isSameInstanceAs(frame)
            awaitComplete()
        }
    }

    @Test
    fun `test that onEnterCall triggers the event with the chosen settings`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onMicChanged(true)
            underTest.onCameraChanged(true)
            awaitDataState()

            underTest.onEnterCall()

            val event = awaitEnterCallEvent()
            assertThat(event.content).isEqualTo(
                CallStartSettings(
                    isMicEnabled = true,
                    isCameraEnabled = true,
                    isSpeakerEnabled = true,
                )
            )
        }
    }

    @Test
    fun `test that onEnterCall releases the camera before the event is triggered`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onCameraChanged(true)

            underTest.onEnterCall()

            awaitEnterCallEvent()
            verify(startVideoDeviceUseCase).invoke(false)
        }
    }

    @Test
    fun `test that onEnterCall ends the call audio routing before the event is triggered`() =
        runTest {
            var isRoutingEnded = false
            routeCallAudioUseCase.stub {
                onBlocking { invoke(any(), any()) } doSuspendableAnswer {
                    try {
                        awaitCancellation()
                    } finally {
                        isRoutingEnded = true
                    }
                }
            }

            underTest.uiState.test {
                awaitDataState()
                assertThat(isRoutingEnded).isFalse()

                underTest.onEnterCall()

                awaitEnterCallEvent()
                assertThat(isRoutingEnded).isTrue()
            }
        }

    @Test
    fun `test that onEnterCall does not release the camera when the camera is off`() = runTest {
        underTest.uiState.test {
            awaitDataState()

            underTest.onEnterCall()

            awaitEnterCallEvent()
        }
        verify(startVideoDeviceUseCase, never()).invoke(any())
    }

    @Test
    fun `test that onEnterCall triggers the event once when it is called twice`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onCameraChanged(true)

            underTest.onEnterCall()
            underTest.onEnterCall()

            awaitEnterCallEvent()
            expectNoEvents()
        }
        verify(startVideoDeviceUseCase, times(1)).invoke(false)
    }

    @Test
    fun `test that onEnterCallEventConsumed consumes the event`() = runTest {
        underTest.uiState.test {
            awaitDataState()
            underTest.onEnterCall()
            awaitEnterCallEvent()

            underTest.onEnterCallEventConsumed()

            assertThat(awaitDataState().enterCallEvent).isEqualTo(StateEventWithContentConsumed)
        }
    }

    @Test
    fun `test that clearing the view model releases the camera when it is open`() = runTest {
        underTest.onCameraChanged(true)

        clearViewModel()

        verify(startVideoDeviceUseCase).invoke(false)
    }

    @Test
    fun `test that clearing the view model does not use the camera when it is off`() = runTest {
        clearViewModel()

        verifyNoInteractions(startVideoDeviceUseCase)
    }

    private fun createViewModel(isGuest: Boolean) = MeetingOnboardingViewModel(
        getMyAvatarFileUseCase = getMyAvatarFileUseCase,
        getMyAvatarColorUseCase = getMyAvatarColorUseCase,
        getUserFullNameUseCase = getUserFullNameUseCase,
        getDefaultCallAudioDeviceUseCase = getDefaultCallAudioDeviceUseCase,
        routeCallAudioUseCase = routeCallAudioUseCase,
        monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
        setCallSpeakerUseCase = setCallSpeakerUseCase,
        setChatVideoInDeviceUseCase = setChatVideoInDeviceUseCase,
        startVideoDeviceUseCase = startVideoDeviceUseCase,
        getChatLocalVideoUpdatesUseCase = getChatLocalVideoUpdatesUseCase,
        isMeetingPermissionsEducationShownUseCase = isMeetingPermissionsEducationShownUseCase,
        setMeetingPermissionsEducationShownUseCase = setMeetingPermissionsEducationShownUseCase,
        applicationScope = applicationScope,
        isGuest = isGuest,
    )

    private fun clearViewModel() {
        ViewModelStore().apply {
            put(VIEW_MODEL_KEY, underTest)
            clear()
        }
    }

    private suspend fun ReceiveTurbine<MeetingOnboardingUiState>.awaitDataState():
            MeetingOnboardingUiState.Data {
        var item = awaitItem()
        while (item !is MeetingOnboardingUiState.Data) {
            item = awaitItem()
        }
        return item
    }

    private suspend fun ReceiveTurbine<MeetingOnboardingUiState>.awaitEnterCallEvent():
            StateEventWithContentTriggered<CallStartSettings> {
        var event = awaitDataState().enterCallEvent
        while (event !is StateEventWithContentTriggered<CallStartSettings>) {
            event = awaitDataState().enterCallEvent
        }
        return event
    }

    private suspend fun ReceiveTurbine<MeetingOnboardingUiState>.awaitAudioOutputChangedEvent():
            StateEventWithContentTriggered<MeetingAudioOutput> {
        var event = awaitDataState().audioOutputChangedEvent
        while (event !is StateEventWithContentTriggered<MeetingAudioOutput>) {
            event = awaitDataState().audioOutputChangedEvent
        }
        return event
    }

    companion object {
        private const val USER_NAME = "Jane Doe"
        private const val AVATAR_COLOR = 0xFF00AA00.toInt()
        private const val VIEW_MODEL_KEY = "meeting_onboarding"

        @JvmStatic
        fun provideAudioOutputs() = listOf(
            Arguments.of(AudioDevice.SpeakerPhone, MeetingAudioOutput.Speaker),
            Arguments.of(AudioDevice.Earpiece, MeetingAudioOutput.Earpiece),
            Arguments.of(AudioDevice.WiredHeadset, MeetingAudioOutput.Headphones),
            Arguments.of(AudioDevice.Bluetooth, MeetingAudioOutput.Headphones),
            Arguments.of(AudioDevice.None, MeetingAudioOutput.Unavailable),
        )
    }
}
