package mega.privacy.android.feature.mediaplayer.presentation.mapper

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ExternalAudioFileTypeMapperTest {

    private val underTest = ExternalAudioFileTypeMapper()

    @ParameterizedTest(name = "{0} maps to {1}")
    @CsvSource(
        "song.mp3, mp3",
        "SONG.MP3, mp3",
        "my.song.Mp3, mp3",
        "song.m4a, other",
        "song.mp3.wav, other",
        "song, other",
    )
    fun `test that invoke maps the file name of the copy to the file type`(
        fileName: String,
        expected: String,
    ) {
        assertThat(underTest(fileName)).isEqualTo(expected)
    }
}
