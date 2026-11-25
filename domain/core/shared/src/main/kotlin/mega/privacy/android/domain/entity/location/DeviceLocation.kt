package mega.privacy.android.domain.entity.location

/**
 * A location of the device.
 *
 * @property latitude Latitude, in degrees.
 * @property longitude Longitude, in degrees.
 */
data class DeviceLocation(
    val latitude: Double,
    val longitude: Double,
)
