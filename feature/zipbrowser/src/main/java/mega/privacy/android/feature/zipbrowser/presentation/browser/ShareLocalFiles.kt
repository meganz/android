package mega.privacy.android.feature.zipbrowser.presentation.browser

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import timber.log.Timber
import java.io.File

/**
 * Hands several files the browser has taken out of an archive to the system share sheet.
 *
 * The files live in the app's own cache, so they are exposed through the file provider rather than
 * as file:// uris, which the platform refuses.
 */
internal fun shareLocalFiles(context: Context, paths: List<String>) {
    val uris = paths.mapNotNull { path -> zipFileProviderUri(context, File(path)) }
    if (uris.isEmpty()) return

    runCatching {
        context.startActivity(
            Intent.createChooser(buildShareIntent(uris), null)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }.onFailure {
        Timber.e(it, "Could not open the share sheet for %d files", uris.size)
    }
}

/**
 * Read access travels with the clip data, not with the stream extra: without it the chooser cannot
 * even draw its previews and the app the user picks is denied the files.
 */
internal fun buildShareIntent(uris: List<Uri>): Intent {
    val action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
    return Intent(action).apply {
        type = MIME_TYPE_ANY
        if (uris.size == 1) {
            putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        clipData = ClipData.newRawUri(null, uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

private const val MIME_TYPE_ANY = "*/*"
