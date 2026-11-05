package mega.privacy.android.feature.chat.room.view.row

import timber.log.Timber
import java.util.Base64

/**
 * Decodes an image that the message meta gives as a Base64 string, for example the image of a
 * rich preview or the map of a location message.
 *
 * The result is a Coil model: Coil decodes the bytes to a bitmap on a background thread. The
 * MIME decoder ignores line breaks, because the chat SDK can wrap long Base64 values.
 *
 * @param value The Base64 string, or null.
 * @return The bytes of the image, or null if [value] is null, empty or not valid Base64.
 */
internal fun decodeBase64Image(value: String?): ByteArray? {
    if (value.isNullOrEmpty()) return null
    return runCatching { Base64.getMimeDecoder().decode(value) }
        .onFailure { Timber.w(it, "Cannot decode a Base64 image of a chat message") }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
}
