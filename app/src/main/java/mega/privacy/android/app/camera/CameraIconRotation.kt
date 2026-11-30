package mega.privacy.android.app.camera

import android.view.Surface

/**
 * Gets the clockwise rotation in degrees to apply to the camera icons and zoom labels so that they
 * stay upright for the user.
 *
 * The icon rotation is relative to the current display rotation, because the activity is locked
 * to portrait in a compact window only. In a larger window the activity rotates with the device,
 * so the display rotation already turns the UI and the icons must not be turned again.
 *
 * @param deviceOrientation the device orientation in degrees from
 * [android.view.OrientationEventListener], clockwise from the natural orientation (0 to 359).
 * @param displayRotation the display rotation as a [Surface] rotation constant, for example
 * [Surface.ROTATION_90].
 * @return the rotation in degrees: 0, 90, 180 or 270.
 */
internal fun getCameraIconRotation(deviceOrientation: Int, displayRotation: Int): Int {
    val deviceDegrees = when (deviceOrientation) {
        in 45 until 135 -> 90
        in 135 until 225 -> 180
        in 225 until 315 -> 270
        else -> 0
    }
    val displayDegrees = when (displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
    return (720 - deviceDegrees - displayDegrees) % 360
}
