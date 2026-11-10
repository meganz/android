package mega.privacy.android.feature.zipbrowser.presentation.browser

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import timber.log.Timber
import java.io.File

/**
 * Exposes a file the browser has taken out of an archive through the app's file provider.
 *
 * The share sheet and the apps that open the files read them through the content resolver, which
 * cannot open a bare path.
 */
internal fun zipFileProviderUri(context: Context, file: File): Uri? = runCatching {
    FileProvider.getUriForFile(context, "${context.packageName}$FILE_PROVIDER_SUFFIX", file)
}.onFailure {
    Timber.e(it, "Could not expose %s through the file provider", file.name)
}.getOrNull()

private const val FILE_PROVIDER_SUFFIX = ".providers.fileprovider"
