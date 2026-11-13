package mega.privacy.android.app.presentation.imagepreview.slideshow.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.MonitorSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.MonitorSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowOrderSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowRepeatSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowSpeedSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideoSoundSettingUseCase
import mega.privacy.android.domain.usecase.SaveSlideshowVideosSettingUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel for slideshow
 *
 */
@HiltViewModel
class SlideshowSettingViewModel @Inject constructor(
    private val monitorSlideshowOrderSettingUseCase: MonitorSlideshowOrderSettingUseCase,
    private val monitorSlideshowSpeedSettingUseCase: MonitorSlideshowSpeedSettingUseCase,
    private val monitorSlideshowRepeatSettingUseCase: MonitorSlideshowRepeatSettingUseCase,
    private val saveSlideshowOrderSettingUseCase: SaveSlideshowOrderSettingUseCase,
    private val saveSlideshowSpeedSettingUseCase: SaveSlideshowSpeedSettingUseCase,
    private val saveSlideshowRepeatSettingUseCase: SaveSlideshowRepeatSettingUseCase,
    private val monitorSlideshowVideosSettingUseCase: MonitorSlideshowVideosSettingUseCase,
    private val saveSlideshowVideosSettingUseCase: SaveSlideshowVideosSettingUseCase,
    private val monitorSlideshowVideoSoundSettingUseCase: MonitorSlideshowVideoSoundSettingUseCase,
    private val saveSlideshowVideoSoundSettingUseCase: SaveSlideshowVideoSoundSettingUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(SlideshowSettingViewState())
    val state = _state.asStateFlow()

    init {
        monitorOrderSetting()
        monitorSpeedSetting()
        monitorRepeatSetting()
        monitorVideosSetting()
        monitorVideoSoundSetting()
        checkVideoPlaybackFeature()
    }

    private fun monitorOrderSetting() = monitorSlideshowOrderSettingUseCase()
        .distinctUntilChanged().onEach { order ->
            _state.update {
                it.copy(
                    order = order ?: SlideshowOrder.Shuffle,
                )
            }
        }.launchIn(viewModelScope)

    private fun monitorSpeedSetting() = monitorSlideshowSpeedSettingUseCase()
        .distinctUntilChanged().onEach { speed ->
            _state.update {
                it.copy(speed = speed ?: SlideshowSpeed.Normal)
            }
        }.launchIn(viewModelScope)

    private fun monitorRepeatSetting() = monitorSlideshowRepeatSettingUseCase()
        .distinctUntilChanged().onEach { isRepeat ->
            _state.update {
                it.copy(repeat = isRepeat ?: false)
            }
        }.launchIn(viewModelScope)

    private fun monitorVideosSetting() = monitorSlideshowVideosSettingUseCase()
        .distinctUntilChanged()
        .catch { Timber.e(it, "Failed to monitor the slideshow videos setting") }
        .onEach { isEnabled ->
            _state.update {
                it.copy(videos = isEnabled ?: false)
            }
        }.launchIn(viewModelScope)

    private fun monitorVideoSoundSetting() = monitorSlideshowVideoSoundSettingUseCase()
        .distinctUntilChanged()
        .catch { Timber.e(it, "Failed to monitor the slideshow video sound setting") }
        .onEach { isEnabled ->
            _state.update {
                it.copy(videoSound = isEnabled ?: true)
            }
        }.launchIn(viewModelScope)

    private fun checkVideoPlaybackFeature() = viewModelScope.launch {
        runCatching {
            getFeatureFlagValueUseCase(ApiFeatures.SlideshowVideoPlayback)
        }.onSuccess { isEnabled ->
            _state.update { it.copy(isVideoPlaybackFeatureEnabled = isEnabled) }
        }.onFailure {
            Timber.e(it, "Failed to read the slideshow video playback flag")
        }
    }

    fun saveOrderSetting(order: SlideshowOrder) = viewModelScope.launch {
        saveSlideshowOrderSettingUseCase(order)
    }

    fun saveSpeedSetting(speed: SlideshowSpeed) = viewModelScope.launch {
        saveSlideshowSpeedSettingUseCase(speed)
    }

    fun saveRepeatSetting(isRepeat: Boolean) = viewModelScope.launch {
        saveSlideshowRepeatSettingUseCase(isRepeat)
    }

    fun saveVideosSetting(isEnabled: Boolean) = viewModelScope.launch {
        runCatching { saveSlideshowVideosSettingUseCase(isEnabled) }
            .onFailure { Timber.e(it, "Failed to save the slideshow videos setting") }
    }

    fun saveVideoSoundSetting(isEnabled: Boolean) = viewModelScope.launch {
        runCatching { saveSlideshowVideoSoundSettingUseCase(isEnabled) }
            .onFailure { Timber.e(it, "Failed to save the slideshow video sound setting") }
    }
}
