package mega.privacy.android.feature.chat.room.mapper

import mega.privacy.android.thirdpartylib.twemoji.EmojiUtilsShortcodes
import javax.inject.Inject

/**
 * Maps an emoji to its short code. For example, the short code of "😄" is ":smile:".
 */
class EmojiShortCodeMapper @Inject constructor() {

    /**
     * Maps [emoji] to its short code.
     */
    operator fun invoke(emoji: String): String = EmojiUtilsShortcodes.shortCodify(emoji)
}
