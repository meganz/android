package mega.privacy.android.core.sharedcomponents.snackbar

import android.os.Build

/**
 * Returns true when the app must show its own confirmation, such as a snackbar, after it copies
 * content to the clipboard.
 *
 * Android 13 (API 33) and higher show a system confirmation each time an app copies content to the
 * clipboard. On these versions a confirmation from the app shows the same information two times.
 */
fun isClipboardCopyConfirmationRequired(): Boolean =
    Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2
