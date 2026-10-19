package mega.privacy.android.domain.usecase.chat.message

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.repository.CacheRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetVoiceClipCacheFileUseCaseTest {
    private lateinit var underTest: GetVoiceClipCacheFileUseCase

    private val cacheRepository = mock<CacheRepository>()

    @BeforeAll
    fun setup() {
        underTest = GetVoiceClipCacheFileUseCase(cacheRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(cacheRepository)
    }

    @Test
    fun `test that invoke returns the voice clip cache file when the repository returns it`() {
        val fileName = "note_voice.m4a"
        val expected = File("voiceClipsMEGA", fileName)
        whenever(cacheRepository.getVoiceClipCacheFile(fileName)).thenReturn(expected)

        assertThat(underTest(fileName)).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns null when the voice clip cache folder is not available`() {
        val fileName = "note_voice.m4a"
        whenever(cacheRepository.getVoiceClipCacheFile(fileName)).thenReturn(null)

        assertThat(underTest(fileName)).isNull()
    }
}
