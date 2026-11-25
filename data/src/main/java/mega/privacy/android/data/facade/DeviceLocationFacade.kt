package mega.privacy.android.data.facade

import android.annotation.SuppressLint
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import mega.privacy.android.data.gateway.DeviceLocationGateway
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * [DeviceLocationGateway] implementation backed by [FusedLocationProviderClient].
 */
internal class DeviceLocationFacade @Inject constructor(
    private val fusedLocationProviderClient: FusedLocationProviderClient,
) : DeviceLocationGateway {

    @SuppressLint("MissingPermission")
    override fun monitorLocation(): Flow<Location> = callbackFlow {
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        fusedLocationProviderClient.lastLocation.addOnSuccessListener { location ->
            location?.let { trySend(it) }
        }
        fusedLocationProviderClient.requestLocationUpdates(
            LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                LOCATION_UPDATE_INTERVAL.inWholeMilliseconds,
            ).build(),
            callback,
            Looper.getMainLooper(),
        )
        awaitClose { fusedLocationProviderClient.removeLocationUpdates(callback) }
    }

    companion object {
        private val LOCATION_UPDATE_INTERVAL = 3.seconds
    }
}
