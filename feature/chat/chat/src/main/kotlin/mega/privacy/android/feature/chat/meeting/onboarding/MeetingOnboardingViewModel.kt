package mega.privacy.android.feature.chat.meeting.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.entity.chat.ChatVideoUpdate
import mega.privacy.android.domain.qualifier.ApplicationScope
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
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

/**
 * View model for the meeting onboarding that the create, join and guest join screens share. The
 * user sets the microphone, the camera and the speaker here before the call starts.
 *
 * From the first collection of [uiState] until [onEnterCall] or until the view model is cleared,
 * the view model routes the call audio, so that the speaker button and a connected headset work
 * before the call starts. [onEnterCall] ends the onboarding: it
 * releases the camera and the call audio, so that the in-call screen can take them.
 */
@HiltViewModel(assistedFactory = MeetingOnboardingViewModel.Factory::class)
internal class MeetingOnboardingViewModel @AssistedInject constructor(
    private val getMyAvatarFileUseCase: GetMyAvatarFileUseCase,
    private val getMyAvatarColorUseCase: GetMyAvatarColorUseCase,
    private val getUserFullNameUseCase: GetUserFullNameUseCase,
    private val getDefaultCallAudioDeviceUseCase: GetDefaultCallAudioDeviceUseCase,
    private val routeCallAudioUseCase: RouteCallAudioUseCase,
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val setCallSpeakerUseCase: SetCallSpeakerUseCase,
    private val setChatVideoInDeviceUseCase: SetChatVideoInDeviceUseCase,
    private val startVideoDeviceUseCase: StartVideoDeviceUseCase,
    private val getChatLocalVideoUpdatesUseCase: GetChatLocalVideoUpdatesUseCase,
    private val isMeetingPermissionsEducationShownUseCase: IsMeetingPermissionsEducationShownUseCase,
    private val setMeetingPermissionsEducationShownUseCase: SetMeetingPermissionsEducationShownUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val isGuest: Boolean,
) : ViewModel() {

    /**
     * Factory for [MeetingOnboardingViewModel].
     */
    @AssistedFactory
    interface Factory {

        /**
         * @param isGuest True if the user joins as a guest without an account, so that no avatar
         * is loaded.
         */
        fun create(isGuest: Boolean): MeetingOnboardingViewModel
    }

    private val isMicEnabled = MutableStateFlow(false)
    private val isCameraEnabled = MutableStateFlow(false)
    private val isPermissionsEducationAcknowledged = MutableStateFlow(false)
    private val enterCallEvents = Channel<StateEventWithContent<CallStartSettings>>(Channel.BUFFERED)
    private val audioOutputChangedEvents =
        Channel<StateEventWithContent<MeetingAudioOutput>>(Channel.BUFFERED)
    private var lastAudioOutput: MeetingAudioOutput? = null
    private var requestedSpeakerState: Boolean? = null
    private val cameraMutex = Mutex()
    private val isEnteringCall = AtomicBoolean(false)

    private val audioRouting: Job = viewModelScope.launch(start = CoroutineStart.LAZY) {
        try {
            routeCallAudioUseCase(
                getDefaultCallAudioDeviceUseCase(CallAudioScenario.MeetingOnboarding)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Meeting onboarding call audio routing failed")
        }
    }

    /**
     * UI state of the meeting onboarding.
     */
    val uiState: StateFlow<MeetingOnboardingUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            combine(isMicEnabled, isCameraEnabled, ::Pair),
            monitorAudioOutput(),
            flow { emit(loadAvatar()) },
            monitorPermissionsEducationRequired(),
            combine(
                enterCallEvents.receiveAsFlow().onStart { emit(consumed()) },
                audioOutputChangedEvents.receiveAsFlow().onStart { emit(consumed()) },
                ::Pair,
            ),
        ) { (isMicEnabled, isCameraEnabled), audioOutput, avatar, isEducationRequired, events ->
            val (enterCallEvent, audioOutputChangedEvent) = events
            MeetingOnboardingUiState.Data(
                isMicEnabled = isMicEnabled,
                isCameraEnabled = isCameraEnabled,
                audioOutput = audioOutput,
                avatar = avatar,
                isPermissionsEducationRequired = isEducationRequired,
                enterCallEvent = enterCallEvent,
                audioOutputChangedEvent = audioOutputChangedEvent,
            )
        }.onStart {
            audioRouting.start()
        }.catch {
            Timber.e(it, "Failed to load the meeting onboarding state")
        }.asUiStateFlow(viewModelScope, MeetingOnboardingUiState.Loading)
    }

    /**
     * Returns the frames of the local camera preview. The frames are not part of [uiState],
     * because they arrive many times each second.
     */
    fun getLocalVideoFrames(): Flow<ChatVideoUpdate> =
        getChatLocalVideoUpdatesUseCase()
            .catch { Timber.e(it, "Failed to get the local video frames") }

    /**
     * Sets whether the call starts with the microphone on. The caller must have the microphone
     * permission before it enables the microphone.
     */
    fun onMicChanged(enabled: Boolean) {
        isMicEnabled.value = enabled
    }

    /**
     * Opens or releases the camera. Before it opens the camera, the view model selects the front
     * camera, so that the preview shows the user. The caller must have the camera permission before
     * it enables the camera.
     */
    fun onCameraChanged(enabled: Boolean) {
        viewModelScope.launch {
            cameraMutex.withLock {
                if (isEnteringCall.get() || isCameraEnabled.value == enabled) return@withLock
                runCatching {
                    if (enabled) setChatVideoInDeviceUseCase(isFrontCamera = true)
                    startVideoDeviceUseCase(enabled)
                }
                    .onSuccess { isCameraEnabled.value = enabled }
                    .onFailure { Timber.e(it, "Failed to change the camera to enabled=$enabled") }
            }
        }
    }

    /**
     * Routes the call audio to the speaker, or to a headset or the earpiece. The route change that
     * this call causes does not trigger [MeetingOnboardingUiState.Data.audioOutputChangedEvent],
     * because the speaker button already shows the new state.
     */
    fun onSpeakerChanged(enabled: Boolean) {
        requestedSpeakerState = enabled
        viewModelScope.launch {
            runCatching { setCallSpeakerUseCase(enabled) }
                .onFailure {
                    requestedSpeakerState = null
                    Timber.e(it, "Failed to change the speaker to enabled=$enabled")
                }
        }
    }

    /**
     * Records that the user saw the permission education, so that it does not show again.
     */
    fun onPermissionsEducationShown() {
        isPermissionsEducationAcknowledged.value = true
        viewModelScope.launch {
            runCatching { setMeetingPermissionsEducationShownUseCase() }
                .onFailure { Timber.e(it, "Failed to save that the permission education showed") }
        }
    }

    /**
     * Ends the onboarding. Releases the camera and stops the call audio routing, then triggers
     * [MeetingOnboardingUiState.Data.enterCallEvent] with the settings that the user chose. The
     * release must complete first, because the in-call screen opens the camera and starts a call
     * audio session of its own. Calls after the first one do nothing.
     */
    fun onEnterCall() {
        if (!isEnteringCall.compareAndSet(false, true)) return
        viewModelScope.launch {
            val settings = CallStartSettings(
                isMicEnabled = isMicEnabled.value,
                isCameraEnabled = isCameraEnabled.value,
                isSpeakerEnabled = (uiState.value as? MeetingOnboardingUiState.Data)
                    ?.audioOutput == MeetingAudioOutput.Speaker,
            )
            cameraMutex.withLock { releaseCamera() }
            audioRouting.cancelAndJoin()
            enterCallEvents.send(triggered(settings))
        }
    }

    /**
     * Consumes [MeetingOnboardingUiState.Data.enterCallEvent].
     */
    fun onEnterCallEventConsumed() {
        enterCallEvents.trySend(consumed())
    }

    /**
     * Consumes [MeetingOnboardingUiState.Data.audioOutputChangedEvent].
     */
    fun onAudioOutputChangedEventConsumed() {
        audioOutputChangedEvents.trySend(consumed())
    }

    override fun onCleared() {
        applicationScope.launch { cameraMutex.withLock { releaseCamera() } }
        super.onCleared()
    }

    private suspend fun releaseCamera() {
        if (!isCameraEnabled.value) return
        runCatching { startVideoDeviceUseCase(false) }
            .onSuccess { isCameraEnabled.value = false }
            .onFailure { Timber.e(it, "Failed to release the camera") }
    }

    private fun monitorAudioOutput(): Flow<MeetingAudioOutput> =
        monitorCallAudioRouteUseCase()
            .map { it.current.toAudioOutput() }
            .distinctUntilChanged()
            .onEach(::notifyAutomaticAudioOutputChange)
            .catch {
                Timber.e(it, "Failed to monitor the call audio route")
                emit(MeetingAudioOutput.Unavailable)
            }

    /**
     * Triggers [MeetingOnboardingUiState.Data.audioOutputChangedEvent] when the call audio moves
     * to another device without a tap on the speaker button, for example when the user connects
     * or disconnects a headset. The first device after [MeetingAudioOutput.Unavailable] is the
     * initial route of the onboarding, so it does not trigger the event.
     */
    private fun notifyAutomaticAudioOutputChange(output: MeetingAudioOutput) {
        val previous = lastAudioOutput
        lastAudioOutput = output
        if (output == MeetingAudioOutput.Unavailable) return
        val requested = requestedSpeakerState
        if (requested != null && requested == (output == MeetingAudioOutput.Speaker)) {
            requestedSpeakerState = null
            return
        }
        if (previous != null && previous != MeetingAudioOutput.Unavailable) {
            audioOutputChangedEvents.trySend(triggered(output))
        }
    }

    private fun monitorPermissionsEducationRequired(): Flow<Boolean> = combine(
        flow {
            emit(
                runCatching { !isMeetingPermissionsEducationShownUseCase() }
                    .onFailure { Timber.e(it, "Failed to check the permission education") }
                    .getOrDefault(false)
            )
        },
        isPermissionsEducationAcknowledged,
    ) { isRequired, isAcknowledged -> isRequired && !isAcknowledged }

    private suspend fun loadAvatar(): MeetingOnboardingAvatar {
        if (isGuest) return MeetingOnboardingAvatar.Guest
        return coroutineScope {
            val imageFile = async {
                runCatching { getMyAvatarFileUseCase(isForceRefresh = false) }
                    .onFailure { Timber.e(it, "Failed to get the avatar file") }
                    .getOrNull()
            }
            val name = async {
                runCatching { getUserFullNameUseCase(forceRefresh = false) }
                    .onFailure { Timber.e(it, "Failed to get the user name") }
                    .getOrNull()
            }
            val color = async {
                runCatching { getMyAvatarColorUseCase() }
                    .onFailure { Timber.e(it, "Failed to get the avatar colour") }
                    .getOrNull()
            }
            MeetingOnboardingAvatar.User(
                imageFile = imageFile.await(),
                name = name.await(),
                color = color.await(),
            )
        }
    }

    private fun AudioDevice.toAudioOutput() = when (this) {
        AudioDevice.SpeakerPhone -> MeetingAudioOutput.Speaker
        AudioDevice.Earpiece -> MeetingAudioOutput.Earpiece
        AudioDevice.WiredHeadset,
        AudioDevice.Bluetooth,
            -> MeetingAudioOutput.Headphones

        AudioDevice.None -> MeetingAudioOutput.Unavailable
    }
}
