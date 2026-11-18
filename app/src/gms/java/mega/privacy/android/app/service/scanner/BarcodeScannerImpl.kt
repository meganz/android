package mega.privacy.android.app.service.scanner

import android.content.Context
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import mega.privacy.android.core.passcode.PasscodeProcessLifecycleOwner
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanResult
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScannerModuleIsNotInstalled
import mega.privacy.android.core.sharedcomponents.scanner.BarcodeScanner
import mega.privacy.android.domain.qualifier.IoDispatcher
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/**
 * Default implementation of [BarcodeScanner]
 */
class BarcodeScannerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BarcodeScanner {

    /**
     * The ML Kit Barcode Scanner
     */
    private val barcodeScanner: GmsBarcodeScanner by lazy {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(context, options)
    }

    override suspend fun scanBarcode() = withContext(ioDispatcher) {
        try {
            startScan()
        } finally {
            // The scanner result is delivered after the return to the app has used the skip, so
            // this only removes a skip that the scanner did not use.
            PasscodeProcessLifecycleOwner.get().cancelReturnSkip()
        }
    }

    private suspend fun startScan(): BarcodeScanResult =
        suspendCancellableCoroutine { continuation ->
            val moduleInstall = ModuleInstall.getClient(context)
            val moduleInstallRequest = ModuleInstallRequest.newBuilder()
                .addApi(GmsBarcodeScanning.getClient(context))
                .build()
            moduleInstall
                .installModules(moduleInstallRequest)
                .addOnSuccessListener { moduleResponse ->
                    if (moduleResponse.areModulesAlreadyInstalled()) {
                        // The scanner is a Google Play services screen, so the app goes to the
                        // background while it is open. Without the skip, the passcode screen
                        // covers the scan result when the scanner closes. startScan starts the
                        // ML Kit delegate activity in this process, which is recorded as the
                        // return activity.
                        PasscodeProcessLifecycleOwner.get().skipPasscodeCheckOnReturnToNextActivity(
                            maxDuration = SCANNER_MAX_DURATION,
                        )
                        barcodeScanner.startScan()
                            .addOnSuccessListener {
                                continuation.resumeWith(Result.success(BarcodeScanResult.Success(it.rawValue)))
                            }
                            .addOnCanceledListener {
                                continuation.resumeWith(Result.success(BarcodeScanResult.Cancelled))
                            }
                            .addOnFailureListener {
                                continuation.resumeWith(Result.failure(it))
                            }
                    } else {
                        continuation.resumeWith(Result.failure(BarcodeScannerModuleIsNotInstalled()))
                    }
                }
                .addOnFailureListener {
                    continuation.resumeWith(Result.failure(it))
                }
        }

    companion object {
        private val SCANNER_MAX_DURATION = 2.minutes
    }
}
