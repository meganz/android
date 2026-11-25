package mega.privacy.android.feature.chat.location.model

import androidx.compose.runtime.Stable
import mega.privacy.android.domain.entity.location.LocationAddress

/**
 * UI state of the chat location picker.
 */
@Stable
internal sealed interface ChatLocationPickerUiState {

    /**
     * The picker does not know yet whether the user has enabled geolocation.
     */
    data object Loading : ChatLocationPickerUiState

    /**
     * @property isGeolocationEnabled True when the user has accepted that a third party maps
     * provider shows the map. The picker must not show the map before.
     * @property currentLocation The location of the device, or null when it is not known yet.
     * @property selectedLocation The place that the user moved the map to, or null when the
     * user has not moved the map.
     */
    data class Data(
        val isGeolocationEnabled: Boolean,
        val currentLocation: LocationAddress?,
        val selectedLocation: LocationAddress?,
    ) : ChatLocationPickerUiState
}
