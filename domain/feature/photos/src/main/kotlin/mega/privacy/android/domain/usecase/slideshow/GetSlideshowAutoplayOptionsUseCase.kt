package mega.privacy.android.domain.usecase.slideshow

import mega.privacy.android.domain.entity.slideshow.SlideshowAutoplayOptions
import mega.privacy.android.domain.entity.slideshow.SlideshowOrder
import mega.privacy.android.domain.entity.slideshow.SlideshowSpeed
import javax.inject.Inject

/**
 * Reads the value of the `autoplay` parameter of a link with the same rules as the web client.
 *
 * The value is a list of tokens separated by commas, for example `fast,shuffle,norepeat`. A token
 * that is not known is ignored. When two tokens set the same option, the last token applies. An
 * option without a token keeps its default value from [SlideshowAutoplayOptions].
 */
class GetSlideshowAutoplayOptionsUseCase @Inject constructor() {

    /**
     * @param autoplay the value of the `autoplay` parameter
     */
    operator fun invoke(autoplay: String): SlideshowAutoplayOptions =
        autoplay.filter { it.isLetterOrDigit() || it in ALLOWED_SYMBOLS }
            .take(MAX_LENGTH)
            .split(',')
            .fold(SlideshowAutoplayOptions()) { options, token ->
                when (token.lowercase()) {
                    "slow" -> options.copy(speed = SlideshowSpeed.Slow)
                    "normal" -> options.copy(speed = SlideshowSpeed.Normal)
                    "fast" -> options.copy(speed = SlideshowSpeed.Fast)
                    "shuffle" -> options.copy(order = SlideshowOrder.Shuffle)
                    "newest" -> options.copy(order = SlideshowOrder.Newest)
                    "oldest" -> options.copy(order = SlideshowOrder.Oldest)
                    "norepeat" -> options.copy(isRepeat = false)
                    "playvideo" -> options.copy(isVideoIncluded = true)
                    "autostart" -> options.copy(isAutoStart = true)
                    "randomstart" -> options.copy(isRandomStart = true)
                    else -> START_AT_REGEX.matchEntire(token)?.let {
                        options.copy(startHandle = it.groupValues[1])
                    } ?: options
                }
            }
}

private const val ALLOWED_SYMBOLS = "_,=-"
private const val MAX_LENGTH = 100
private val START_AT_REGEX = Regex("^startat=([\\w-]{8})$", RegexOption.IGNORE_CASE)
