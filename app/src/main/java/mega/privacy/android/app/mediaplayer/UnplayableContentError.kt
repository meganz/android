package mega.privacy.android.app.mediaplayer

import androidx.media3.common.PlaybackException

/**
 * Returns whether a playback error describes the content itself, which no retry can change.
 *
 * The player retries a failed track six times with a backoff, which is right for a stream that
 * failed on the way: a weak network recovers. It is wasted on a file the player has read and
 * cannot make sense of — the bytes are the same on every attempt, so the user waits out the
 * whole budget for an answer that was already decided.
 *
 * Only the codes that name the content are matched. A decoder that failed to start or had its
 * resources reclaimed is a device condition, not a property of the file, and another attempt can
 * genuinely succeed once whatever held the codec lets go — those keep their retries. So do all
 * the IO codes, which is also what lets [isStreamingOverQuotaError] recognise a quota failure.
 *
 * The manifest codes are left out: every item is a whole file played through a
 * `ProgressiveMediaSource`, so no manifest is ever parsed and they cannot occur.
 * `ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES` is kept even though the renderers do not
 * currently raise it, because its meaning — this device can never play this file — would make it
 * belong here the moment they do.
 *
 * `ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED` is deliberately **not** here; see
 * [isUnreadableStreamError].
 *
 * @param errorCode the [PlaybackException.errorCode] reported by the player.
 */
internal fun isUnplayableContentError(errorCode: Int): Boolean = errorCode in UNPLAYABLE_CONTENT

/**
 * Returns whether a playback error means no extractor could read the stream.
 *
 * This one is ambiguous, which is why it is kept apart. Media3 reports the same code whether the
 * bytes are genuinely unrecognisable or the stream simply ended before any extractor had enough
 * to go on: the sniffing loop swallows the `EOFException` and reports that nothing could read it
 * (`BundledExtractorsAdapter`), and a `ParserException` that does not claim malformed content
 * becomes `ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED` (`ExoPlayerImplInternal`).
 *
 * An empty body is exactly how a MEGA streaming failure arrives — the local HTTP proxy answers
 * the headers and closes with nothing, as [isStreamingOverQuotaError] describes — so treating
 * this code as final on the first attempt would turn a quota or network failure into "cannot
 * open this file". The caller gives it another attempt first, which is enough for the stream to
 * come back as an IO code, and only then treats it as content nothing can read.
 *
 * @param errorCode the [PlaybackException.errorCode] reported by the player.
 */
internal fun isUnreadableStreamError(errorCode: Int): Boolean =
    errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

private val UNPLAYABLE_CONTENT = setOf(
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
)
