package mega.privacy.android.app.presentation.imagepreview.model

/**
 * Request to open the photo editor.
 *
 * @property imageUri URI of the full-size image to edit.
 * @property outputFileName Name of the file in the cache folder that the editor writes to. It is
 * one plain path segment, so that the editor cannot write outside the cache folder.
 */
internal data class PhotoEditorRequest(
    val imageUri: String,
    val outputFileName: String,
)
