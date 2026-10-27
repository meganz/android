package mega.privacy.android.app.mediaplayer.miniplayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import timber.log.Timber
import javax.inject.Inject

/**
 * Decides which mini player a host renders.
 */
@HiltViewModel
class MiniAudioPlayerHostViewModel @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val sessionSignals: AudioPlayerSessionSignals,
) : ViewModel() {

    /**
     * Whether the Compose mini player should be used, or `null` until the flags have been read.
     *
     * Both flags have to be on. The Compose bar only connects to a revamped session, so with the
     * revamp off the hosts still need the Media3 bar to serve legacy playback; and the bar is
     * second-phase work, so it stays off until that phase ships even once the revamp is on.
     *
     * Hosts render nothing while this is `null`. Defaulting to the legacy bar instead would
     * connect it to the session and then swap it for the Compose one a frame later.
     */
    val isComposeMiniPlayerEnabled: StateFlow<Boolean?> by lazy(LazyThreadSafetyMode.NONE) {
        flow {
            emit(
                getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)
                        && getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)
            )
        }
            .catch {
                Timber.e(it, "Failed to read the audio player feature flags")
                emit(false)
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)
    }

    private val visibleBars = mutableSetOf<Pair<String, String>>()

    /**
     * Records whether a host's bar is on screen, for callers that hand a launch to the running
     * session instead of opening the full-screen player.
     *
     * One ViewModel serves every host of its activity, so the caller identifies itself: a host
     * leaving must not withdraw the record of a bar another one still shows.
     */
    fun onBarVisibilityChanged(hostKey: String, instanceId: String, visible: Boolean) {
        val bar = hostKey to instanceId
        if (visible) visibleBars.add(bar) else visibleBars.remove(bar)
        sessionSignals.setMiniPlayerVisible(hostKey, instanceId, visible)
    }

    override fun onCleared() {
        // Backstop for a composition torn down without disposing. Only this activity's bars.
        visibleBars.toList().forEach { (hostKey, instanceId) ->
            sessionSignals.setMiniPlayerVisible(hostKey, instanceId, visible = false)
        }
        visibleBars.clear()
        super.onCleared()
    }
}
