package mega.privacy.android.feature.zipbrowser.presentation.browser

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.feature.zipbrowser.model.ZipEntryOpenState
import mega.privacy.android.navigation.OpenTextEditorParams
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.resources.R as sharedR
import timber.log.Timber
import java.io.File

/**
 * Sends an entry that has been taken out of the archive to whichever viewer handles its type.
 *
 * Images never arrive here: they are paged inside the browser instead, which is what lets a swipe
 * move between them.
 *
 * @param onOpenPdf receives the content uri and the title of a PDF entry, so that the destination
 * builds the key of the PDF viewer
 * @param showMessage shows why an entry cannot be opened
 */
@Composable
internal fun rememberZipEntryOpener(
    onOpenArchive: (archivePath: String, name: String) -> Unit,
    onOpenPdf: (contentUri: String, title: String) -> Unit,
    showMessage: suspend (String) -> Unit,
): (ZipEntryOpenState.Extracted) -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val megaNavigator = rememberMegaNavigator()
    val scope = rememberCoroutineScope()

    return remember(context, resources, megaNavigator, scope, onOpenArchive, onOpenPdf, showMessage) {
        { entry ->
            val file = File(entry.localPath)
            when {
                entry.isNestedArchive -> onOpenArchive(entry.localPath, entry.name)

                entry.type is PdfFileTypeInfo -> {
                    val uri = zipFileProviderUri(context, file)
                    if (uri != null) {
                        onOpenPdf(uri.toString(), entry.name)
                    } else {
                        scope.launch {
                            showMessage(
                                resources.getString(sharedR.string.zip_browser_error_entry_failed_title)
                            )
                        }
                    }
                }

                entry.type.isOpenableText(entry.size) -> megaNavigator.openTextEditor(
                    context = context,
                    params = OpenTextEditorParams.LocalFile(
                        localPath = entry.localPath,
                        fileName = entry.name,
                        nodeSourceType = ZIP_ADAPTER,
                    ),
                )

                entry.type is VideoFileTypeInfo || entry.type is AudioFileTypeInfo ->
                    scope.launch {
                        runCatching {
                            megaNavigator.openMediaPlayerActivityByLocalFile(
                                context = context,
                                localFile = file,
                                fileTypeInfo = entry.type,
                                viewType = ZIP_ADAPTER,
                                handle = entry.name.hashCode().toLong(),
                                localFilePath = entry.localPath,
                            )
                        }.onFailure { Timber.e(it, "Could not open a media entry of the archive") }
                    }

                else -> context.viewLocalFile(file, entry.type.mimeType)
            }
        }
    }
}

/**
 * A text file too big for the editor is handed to whatever else can open it rather than opening an
 * editor that would have to give up on it.
 */
private fun FileTypeInfo.isOpenableText(size: Long) =
    this is TextFileTypeInfo && size <= TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE

/**
 * Falls back to the share sheet when nothing on the device claims the type, which is what the
 * browser this replaces did.
 */
private fun Context.viewLocalFile(file: File, mimeType: String) {
    val uri = zipFileProviderUri(this, file) ?: return
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { startActivity(view) }
        .recoverCatching { startActivity(Intent.createChooser(buildShareIntent(listOf(uri)), null)) }
        .onFailure { Timber.e(it, "Nothing on the device can open %s", file.name) }
}


/**
 * The legacy view type of a file opened from a zip file. It must stay equal to `ZIP_ADAPTER` in
 * the app module's `Constants`, because the legacy text editor and media player read that value
 * to treat the file as a zip entry.
 */
private const val ZIP_ADAPTER = 2008
