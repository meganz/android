package mega.privacy.android.domain.usecase.chat.location

import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.domain.repository.GeocoderRepository
import javax.inject.Inject

/**
 * Gets the address of a place on the map, so that the user sees where a location message points
 * to before sending it.
 */
class GetLocationAddressUseCase @Inject constructor(
    private val geocoderRepository: GeocoderRepository,
) {

    /**
     * Invoke.
     *
     * @param latitude Latitude of the place, in degrees.
     * @param longitude Longitude of the place, in degrees.
     * @return The place with its address, or null when the geocoder does not know it.
     */
    suspend operator fun invoke(latitude: Double, longitude: Double): LocationAddress? =
        geocoderRepository.getLocationAddress(latitude = latitude, longitude = longitude)
}
