package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.location.LocationAddress

/**
 * Repository for reverse-geocoding coordinates into human-readable place names.
 */
interface GeocoderRepository {

    /**
     * Reverse-geocode a coordinate into a comma-separated address line
     * (e.g. "Utrecht, Netherlands").
     *
     * @param latitude the GPS latitude
     * @param longitude the GPS longitude
     * @return the address line, or null when it cannot be resolved
     */
    suspend fun getAddressLine(latitude: Double, longitude: Double): String?

    /**
     * Reverse-geocode a coordinate into the full address of the place.
     *
     * @param latitude the GPS latitude
     * @param longitude the GPS longitude
     * @return the place at the coordinate, or null when the geocoder does not know it
     */
    suspend fun getLocationAddress(latitude: Double, longitude: Double): LocationAddress?
}
