package mega.privacy.android.domain.entity.location

/**
 * A place on the map and its address.
 *
 * @property latitude Latitude of the place, in degrees.
 * @property longitude Longitude of the place, in degrees.
 * @property address Full address of the place, or null when the geocoder does not know it.
 */
data class LocationAddress(
    val latitude: Double,
    val longitude: Double,
    val address: String?,
)
