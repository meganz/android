package mega.privacy.android.feature.photos.presentation.albums.create

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat

/**
 * Makes the text fields in [content] accept and drop keyboard rich content (GIFs, stickers), so
 * that the keyboard does not share it to the app with an `ACTION_SEND` intent.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun IgnoreKeyboardRichContent(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            val ignoringRequest = PlatformTextInputMethodRequest { outAttributes ->
                val connection = request.createInputConnection(outAttributes)
                EditorInfoCompat.setContentMimeTypes(outAttributes, RICH_CONTENT_MIME_TYPES)
                InputConnectionCompat.createWrapper(connection, outAttributes) { _, _, _ -> true }
            }
            nextHandler.startInputMethod(ignoringRequest)
        },
        content = content,
    )
}

private val RICH_CONTENT_MIME_TYPES = arrayOf("image/*", "video/*")
