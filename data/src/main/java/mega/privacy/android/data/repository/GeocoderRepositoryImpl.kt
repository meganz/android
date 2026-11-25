package mega.privacy.android.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.GeocoderRepository
import timber.log.Timber
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * Default implementation of [GeocoderRepository] backed by the Android [Geocoder].
 */
internal class GeocoderRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : GeocoderRepository {

    override suspend fun getAddressLine(latitude: Double, longitude: Double): String? =
        getAddress(latitude, longitude)?.let { toAddressLine(it) }

    override suspend fun getLocationAddress(
        latitude: Double,
        longitude: Double,
    ): LocationAddress? = getAddress(latitude, longitude)?.let {
        toLocationAddress(it, latitude, longitude)
    }

    private suspend fun getAddress(latitude: Double, longitude: Double): Address? =
        withContext(ioDispatcher) {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getFirstAddressFromListener(geocoder, latitude, longitude)
            } else {
                getFirstAddressBlocking(geocoder, latitude, longitude)
            }
        }
}

/**
 * Returns the place at the coordinates that the caller asked for, with the full address from
 * [address]. The coordinates do not come from [address], because [Address.getLatitude] and
 * [Address.getLongitude] throw [IllegalStateException] when the geocoder did not set them.
 */
internal fun toLocationAddress(address: Address, latitude: Double, longitude: Double) =
    LocationAddress(
        latitude = latitude,
        longitude = longitude,
        address = address.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: toAddressLine(address),
    )

/**
 * Returns the area, city, region and country of [address], or null when the geocoder set none.
 */
internal fun toAddressLine(address: Address): String? =
    with(address) { listOfNotNull(subLocality, locality, adminArea, countryName) }
        .filter { it.isNotBlank() }
        .joinToString(separator = ", ")
        .ifEmpty { null }

/**
 * Returns the first address that [geocoder] finds for the coordinates, or null when it finds none,
 * reports an error or does not answer within [timeoutMillis].
 *
 * The geocoder service needs the network, so a lookup can fail or never answer. A failure must
 * not hang the caller, because callers such as the chat location picker ask again each time the
 * map moves.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal suspend fun getFirstAddressFromListener(
    geocoder: Geocoder,
    latitude: Double,
    longitude: Double,
    timeoutMillis: Long = GEOCODER_TIMEOUT_MILLIS,
): Address? = withTimeoutOrNull(timeoutMillis) {
    suspendCancellableCoroutine { continuation ->
        geocoder.getFromLocation(
            latitude,
            longitude,
            1,
            object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    Timber.w("Geocoder lookup failed: $errorMessage")
                    if (continuation.isActive) continuation.resume(null)
                }
            },
        )
    }
}

/**
 * Returns the first address that [geocoder] finds for the coordinates, or null when it finds none
 * or the lookup fails. The blocking call throws [IOException] when the network or the geocoder
 * service is not available, and it cannot be cancelled, so it has no timeout.
 */
internal fun getFirstAddressBlocking(
    geocoder: Geocoder,
    latitude: Double,
    longitude: Double,
): Address? = try {
    @Suppress("DEPRECATION")
    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
} catch (e: IOException) {
    Timber.w(e, "Geocoder lookup failed")
    null
}

private const val GEOCODER_TIMEOUT_MILLIS = 10_000L
