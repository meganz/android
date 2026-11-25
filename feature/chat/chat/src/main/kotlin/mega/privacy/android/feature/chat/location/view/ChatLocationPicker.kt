package mega.privacy.android.feature.chat.location.view

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.LocationManager
import android.provider.Settings
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.feature.chat.location.model.ChatLocationPickerUiState
import timber.log.Timber
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/**
 * The chat location picker with the Google map: it follows the location of the device, reports
 * the place that the user moves the map to, and creates the image of the map that the location
 * message shows.
 *
 * When the picker opens with an initial place, the map shows that place and does not move to the
 * location of the device.
 *
 * @param uiState State of the picker.
 * @param texts Texts that the caller supplies.
 * @param isEditing True when the user changes the location of a location message.
 * @param initialLatitude Latitude of the place that the map shows when it opens, in degrees, or
 * null to show the location of the device.
 * @param initialLongitude Longitude of the place that the map shows when it opens, in degrees, or
 * null to show the location of the device.
 * @param onBack Leaves the picker.
 * @param onEnableGeolocation Accepts the maps provider.
 * @param onCanFollowDeviceChanged Starts or stops following the location of the device.
 * @param onMapMoved Selects the place at the centre of the map after the user moves the map.
 * @param onSend Sends a place with the image of the map at the place, as a JPEG.
 */
@Composable
internal fun ChatLocationPicker(
    uiState: ChatLocationPickerUiState,
    texts: ChatLocationPickerTexts,
    isEditing: Boolean,
    initialLatitude: Double?,
    initialLongitude: Double?,
    onBack: () -> Unit,
    onEnableGeolocation: () -> Unit,
    onCanFollowDeviceChanged: (canFollow: Boolean) -> Unit,
    onMapMoved: (latitude: Double, longitude: Double) -> Unit,
    onSend: (latitude: Double, longitude: Double, snapshot: ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val initialPlace = if (initialLatitude != null && initialLongitude != null) {
        LatLng(initialLatitude, initialLongitude)
    } else {
        null
    }
    val cameraPositionState = rememberCameraPositionState {
        initialPlace?.let { position = CameraPosition.fromLatLngZoom(it, PLACE_ZOOM) }
    }
    // Not saveable and read again on every resume, because the user can change them in the
    // system settings, and the system revokes a one-time location grant in the background.
    var isLocationServiceEnabled by remember { mutableStateOf(isLocationServiceEnabled(context)) }
    var hasLocationPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isLocationServiceEnabled = isLocationServiceEnabled(context)
        hasLocationPermission = hasLocationPermission(context)
    }
    var hasMovedToCurrentLocation by rememberSaveable { mutableStateOf(initialPlace != null) }
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    var sendingPlace by remember { mutableStateOf<LocationAddress?>(null) }
    val data = uiState as? ChatLocationPickerUiState.Data
    val canFollowDevice = data?.isGeolocationEnabled == true &&
            hasLocationPermission && isLocationServiceEnabled
    val currentOnMapMoved by rememberUpdatedState(onMapMoved)
    val currentOnCanFollowDeviceChanged by rememberUpdatedState(onCanFollowDeviceChanged)

    LifecycleResumeEffect(canFollowDevice) {
        currentOnCanFollowDeviceChanged(canFollowDevice)
        onPauseOrDispose { currentOnCanFollowDeviceChanged(false) }
    }

    val currentLocation = data?.currentLocation
    LaunchedEffect(currentLocation != null) {
        if (currentLocation != null && !hasMovedToCurrentLocation) {
            hasMovedToCurrentLocation = true
            cameraPositionState.animate(currentLocation.zoomedCameraUpdate())
        }
    }

    LaunchedEffect(cameraPositionState) {
        snapshotFlow { cameraPositionState.isMoving }
            .filter { isMoving -> !isMoving }
            .collect {
                // Only a move of the user selects a place. The picker also moves the map to the
                // device.
                if (cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) {
                    val target = cameraPositionState.position.target
                    currentOnMapMoved(target.latitude, target.longitude)
                }
            }
    }

    sendingPlace?.let { place ->
        LaunchedEffect(place) {
            val snapshot = googleMap?.createSnapshot(cameraPositionState, place)
            if (snapshot != null) {
                onSend(place.latitude, place.longitude, snapshot)
            } else {
                Timber.w("The map could not create the image of the location")
                sendingPlace = null
            }
        }
    }

    ChatLocationPickerScreen(
        uiState = uiState,
        texts = texts,
        isLocationServiceEnabled = isLocationServiceEnabled,
        isSending = sendingPlace != null,
        isEditing = isEditing,
        onBack = onBack,
        onEnableGeolocation = onEnableGeolocation,
        onOpenLocationSettings = {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        },
        onSendLocation = { place -> if (sendingPlace == null) sendingPlace = place },
    ) { contentPadding ->
        ChatLocationGoogleMap(
            cameraPositionState = cameraPositionState,
            // The image of the location message must show the place at its centre, so the map
            // has no padding while it creates the image.
            contentPadding = if (sendingPlace == null) contentPadding else PaddingValues(),
            showsDevice = canFollowDevice,
            sendingPlace = sendingPlace,
            onMapAvailable = { googleMap = it },
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun BoxScope.ChatLocationGoogleMap(
    cameraPositionState: CameraPositionState,
    contentPadding: PaddingValues,
    showsDevice: Boolean,
    sendingPlace: LocationAddress?,
    onMapAvailable: (GoogleMap) -> Unit,
) {
    // The user must not move the map while the picker creates the image, because the image must
    // show the place at its centre.
    val gesturesEnabled = sendingPlace == null
    GoogleMap(
        modifier = Modifier.matchParentSize(),
        cameraPositionState = cameraPositionState,
        contentPadding = contentPadding,
        properties = MapProperties(isMyLocationEnabled = showsDevice),
        uiSettings = MapUiSettings(
            compassEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = showsDevice,
            zoomControlsEnabled = false,
            rotationGesturesEnabled = gesturesEnabled,
            scrollGesturesEnabled = gesturesEnabled,
            tiltGesturesEnabled = gesturesEnabled,
            zoomGesturesEnabled = gesturesEnabled,
        ),
    ) {
        MapEffect(Unit) { map -> onMapAvailable(map) }
        // The image of the location message shows a marker at the place, and the pin of the
        // picker is not part of the map image.
        sendingPlace?.let { place ->
            val markerState = remember(place) { MarkerState(place.latLng()) }
            Marker(state = markerState)
        }
    }
}

/**
 * Moves the map to [place] and creates a square JPEG of the map, so that the location message
 * shows the place in the middle of its image.
 */
private suspend fun GoogleMap.createSnapshot(
    cameraPositionState: CameraPositionState,
    place: LocationAddress,
): ByteArray? {
    // The map applies a new content padding later, so the padding is removed here before the
    // camera moves to the place.
    setPadding(0, 0, 0, 0)
    cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(place.latLng(), SNAPSHOT_ZOOM))
    // The map can report that it has loaded before it draws the new position, so the image is
    // still created when the callback does not come.
    withTimeoutOrNull(MAP_LOADED_TIMEOUT) {
        suspendCancellableCoroutine { continuation ->
            setOnMapLoadedCallback { if (continuation.isActive) continuation.resume(Unit) }
        }
    }
    val bitmap = suspendCancellableCoroutine<Bitmap?> { continuation ->
        snapshot { bitmap -> if (continuation.isActive) continuation.resume(bitmap) }
    } ?: return null
    return withContext(Dispatchers.Default) { bitmap.toLocationMessageImage() }
}

/**
 * Returns a square JPEG of the centre of this bitmap and recycles this bitmap, because the map
 * snapshot is not shown on the screen.
 */
private fun Bitmap.toLocationMessageImage(): ByteArray {
    // createBitmap and createScaledBitmap can return their source, so only the new bitmaps are
    // recycled.
    val bitmaps = mutableSetOf(this)
    try {
        val side = minOf(width, height)
        val square = Bitmap.createBitmap(this, (width - side) / 2, (height - side) / 2, side, side)
            .also { bitmaps += it }
        val scaled = Bitmap.createScaledBitmap(square, SNAPSHOT_SIZE_PX, SNAPSHOT_SIZE_PX, true)
            .also { bitmaps += it }
        var quality = MAX_JPEG_QUALITY
        var bytes = scaled.toJpeg(quality)
        // The chat SDK limits the size of the image of a location message.
        while (bytes.size > MAX_SNAPSHOT_BYTES && quality > MIN_JPEG_QUALITY) {
            quality -= JPEG_QUALITY_STEP
            bytes = scaled.toJpeg(quality)
        }
        return bytes
    } finally {
        bitmaps.forEach { it.recycle() }
    }
}

private fun Bitmap.toJpeg(quality: Int): ByteArray =
    ByteArrayOutputStream().use { stream ->
        compress(Bitmap.CompressFormat.JPEG, quality, stream)
        stream.toByteArray()
    }

private fun LocationAddress.latLng() = LatLng(latitude, longitude)

private fun LocationAddress.zoomedCameraUpdate() =
    CameraUpdateFactory.newLatLngZoom(latLng(), PLACE_ZOOM)

private fun isLocationServiceEnabled(context: Context): Boolean =
    context.getSystemService(LocationManager::class.java)
        ?.let(LocationManagerCompat::isLocationEnabled) == true

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

private val MAP_LOADED_TIMEOUT = 5.seconds
private const val PLACE_ZOOM = 17f
private const val SNAPSHOT_ZOOM = 15f
private const val SNAPSHOT_SIZE_PX = 750
private const val MAX_SNAPSHOT_BYTES = 45_000
private const val MAX_JPEG_QUALITY = 100
private const val MIN_JPEG_QUALITY = 10
private const val JPEG_QUALITY_STEP = 10
