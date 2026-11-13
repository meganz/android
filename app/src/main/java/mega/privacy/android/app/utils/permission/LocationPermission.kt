package mega.privacy.android.app.utils.permission

import android.os.Build

/**
 * Returns true when the app can request ACCESS_FINE_LOCATION with the permission dialog.
 *
 * From API 37, the manifest declares ACCESS_FINE_LOCATION only for the system location button,
 * so the system blocks a permission dialog request for it. On lower API levels, the system
 * ignores that declaration and the permission dialog works as before.
 */
internal fun canRequestPreciseLocation(): Boolean = Build.VERSION.SDK_INT < LOCATION_BUTTON_MIN_SDK

private const val LOCATION_BUTTON_MIN_SDK = 37
