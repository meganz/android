package mega.privacy.android.feature.chat.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.domain.usecase.chat.EnableGeolocationUseCase
import mega.privacy.android.domain.usecase.chat.IsGeolocationEnabledUseCase
import mega.privacy.android.domain.usecase.chat.location.GetLocationAddressUseCase
import mega.privacy.android.domain.usecase.chat.location.MonitorDeviceLocationUseCase
import mega.privacy.android.feature.chat.location.model.ChatLocationPickerUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber
import kotlin.math.abs

/**
 * Supplies the places that the chat location picker offers to send: the location of the device
 * and the place that the user moves the map to.
 *
 * The view model follows the location of the device only while the screen reports that it can,
 * because following needs the location permission and the location service, which the screen
 * checks. The map position comes from the map, which the screen owns.
 *
 * When the user changes the location of a location message, the place of the message is the
 * selected place until the user moves the map.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ChatLocationPickerViewModel.Factory::class)
internal class ChatLocationPickerViewModel @AssistedInject constructor(
    private val isGeolocationEnabledUseCase: IsGeolocationEnabledUseCase,
    private val enableGeolocationUseCase: EnableGeolocationUseCase,
    private val getLocationAddressUseCase: GetLocationAddressUseCase,
    private val monitorDeviceLocationUseCase: MonitorDeviceLocationUseCase,
    @Assisted args: Args,
) : ViewModel() {

    private val geolocationEnabledChannel = Channel<Boolean>(Channel.BUFFERED)
    private val canFollowDevice = MutableStateFlow(false)
    private val selectedCoordinates = MutableStateFlow(args.initialCoordinates())

    val uiState: StateFlow<ChatLocationPickerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            merge(monitorGeolocationEnabled(), geolocationEnabledChannel.receiveAsFlow()),
            monitorCurrentCoordinates().withAddresses(),
            selectedCoordinates.withAddresses(),
        ) { isGeolocationEnabled, currentLocation, selectedLocation ->
            ChatLocationPickerUiState.Data(
                isGeolocationEnabled = isGeolocationEnabled,
                currentLocation = currentLocation,
                selectedLocation = selectedLocation,
            )
        }.asUiStateFlow(viewModelScope, ChatLocationPickerUiState.Loading)
    }

    /**
     * Enables geolocation after the user accepts that a third party maps provider shows the map.
     */
    fun onEnableGeolocation() {
        viewModelScope.launch {
            runCatchingCancellable { enableGeolocationUseCase() }
                .onSuccess { geolocationEnabledChannel.send(true) }
                .onFailure { Timber.e(it, "Failed to enable geolocation") }
        }
    }

    /**
     * Starts or stops following the location of the device.
     *
     * @param canFollow True when the screen is resumed, the user has enabled geolocation, and the
     * app has the location permission and the location service is on.
     */
    fun onCanFollowDeviceChanged(canFollow: Boolean) {
        canFollowDevice.value = canFollow
    }

    /**
     * Selects the place at the centre of the map after the user moves the map.
     *
     * @param latitude Latitude of the centre of the map, in degrees.
     * @param longitude Longitude of the centre of the map, in degrees.
     */
    fun onMapMoved(latitude: Double, longitude: Double) {
        selectedCoordinates.value = Coordinates(latitude, longitude)
    }

    private fun monitorGeolocationEnabled(): Flow<Boolean> = flow {
        emit(
            runCatchingCancellable { isGeolocationEnabledUseCase() }
                .onFailure { Timber.e(it, "Failed to check if geolocation is enabled") }
                .getOrDefault(false)
        )
    }

    private fun monitorCurrentCoordinates(): Flow<Coordinates?> =
        canFollowDevice.flatMapLatest { canFollow ->
            if (canFollow) {
                monitorDeviceLocationUseCase()
                    .map { Coordinates(it.latitude, it.longitude) }
                    .catch { Timber.e(it, "Failed to get the location of the device") }
            } else {
                emptyFlow()
            }
        }
            // The device reports its location every few seconds. A small change must not request
            // the address again, because the address does not change.
            .distinctUntilChanged { old, new -> old.isNear(new) }
            .onStart<Coordinates?> { emit(null) }

    private fun Flow<Coordinates?>.withAddresses(): Flow<LocationAddress?> =
        transformLatest { coordinates ->
            emit(coordinates?.withoutAddress())
            coordinates?.withAddress()?.let { emit(it) }
        }

    private suspend fun Coordinates.withAddress(): LocationAddress? =
        runCatchingCancellable { getLocationAddressUseCase(latitude, longitude) }
            .onFailure { Timber.e(it, "Failed to get the address of a place") }
            .getOrNull()
            ?.copy(latitude = latitude, longitude = longitude)

    private fun Coordinates.withoutAddress() = LocationAddress(
        latitude = latitude,
        longitude = longitude,
        address = null,
    )

    private fun Args.initialCoordinates(): Coordinates? =
        if (initialLatitude != null && initialLongitude != null) {
            Coordinates(initialLatitude, initialLongitude)
        } else {
            null
        }

    private data class Coordinates(val latitude: Double, val longitude: Double) {
        fun isNear(other: Coordinates) =
            abs(latitude - other.latitude) < SAME_PLACE_DEGREES &&
                    abs(longitude - other.longitude) < SAME_PLACE_DEGREES
    }

    /**
     * Arguments of [ChatLocationPickerViewModel].
     *
     * @property initialLatitude Latitude of the place that is selected when the picker opens, in
     * degrees, or null when no place is selected.
     * @property initialLongitude Longitude of the place that is selected when the picker opens, in
     * degrees, or null when no place is selected.
     */
    data class Args(
        val initialLatitude: Double?,
        val initialLongitude: Double?,
    )

    /**
     * Creates [ChatLocationPickerViewModel].
     */
    @AssistedFactory
    interface Factory {
        /**
         * Creates the view model.
         *
         * @param args Arguments of the view model.
         */
        fun create(args: Args): ChatLocationPickerViewModel
    }

    companion object {
        /**
         * Coordinates nearer than this are the same place, in degrees. It is about 10 m.
         */
        private const val SAME_PLACE_DEGREES = 0.0001
    }
}
