package mega.privacy.android.app.presentation.settings.exportrecoverykey.view

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.print.PrintHelper
import timber.log.Timber
import java.io.File

/**
 * Sends the recovery key image to the system print service.
 *
 * Some devices do not have a print service, so the system cannot open the print dialog and
 * throws [ActivityNotFoundException]. In that case [onPrintRecoveryKeyCompleted] is still called,
 * so that the caller deletes the temporary file.
 *
 * @return true if the print dialog opened, false if [ActivityNotFoundException] was thrown
 *   because no print service is available.
 */
internal fun printRecoveryKeyFile(
    printHelper: PrintHelper,
    file: File,
    onPrintRecoveryKeyCompleted: (File) -> Unit,
): Boolean = try {
    printHelper.scaleMode = PrintHelper.SCALE_MODE_FIT
    printHelper.printBitmap("rKPrint", Uri.fromFile(file)) {
        onPrintRecoveryKeyCompleted(file)
    }
    true
} catch (e: ActivityNotFoundException) {
    Timber.w(e, "No print service is available")
    onPrintRecoveryKeyCompleted(file)
    false
}
