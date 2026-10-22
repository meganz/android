package mega.privacy.android.app.mediaplayer

import androidx.media3.common.PlaybackException
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnplayableContentErrorTest {

    @ParameterizedTest
    @ValueSource(
        ints = [
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        ]
    )
    fun `test that isUnplayableContentError is true for an error that names the content`(
        errorCode: Int,
    ) {
        assertThat(isUnplayableContentError(errorCode)).isTrue()
    }

    @Test
    fun `test that isUnplayableContentError is false for a stream nothing could read`() {
        // Ambiguous: the same code covers content nothing can read and a stream that ended
        // before any extractor had enough to go on, so it is classified separately.
        assertThat(
            isUnplayableContentError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED)
        ).isFalse()
    }

    @Test
    fun `test that isUnreadableStreamError is true only for the code that names no readable stream`() {
        assertThat(
            isUnreadableStreamError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED)
        ).isTrue()
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_UNSPECIFIED,
        ]
    )
    fun `test that isUnreadableStreamError is false for every other error`(errorCode: Int) {
        assertThat(isUnreadableStreamError(errorCode)).isFalse()
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            // A device condition rather than a property of the file: another attempt can succeed
            // once whatever held the codec lets go.
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
        ]
    )
    fun `test that isUnplayableContentError is false for a decoder condition that can clear`(
        errorCode: Int,
    ) {
        assertThat(isUnplayableContentError(errorCode)).isFalse()
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ]
    )
    fun `test that isUnplayableContentError is false for an IO error`(errorCode: Int) {
        assertThat(isUnplayableContentError(errorCode)).isFalse()
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            PlaybackException.ERROR_CODE_UNSPECIFIED,
            PlaybackException.ERROR_CODE_REMOTE_ERROR,
            PlaybackException.ERROR_CODE_TIMEOUT,
        ]
    )
    fun `test that isUnplayableContentError is false for an error that names no content problem`(
        errorCode: Int,
    ) {
        assertThat(isUnplayableContentError(errorCode)).isFalse()
    }
}
