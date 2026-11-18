package mega.privacy.android.domain.usecase.slideshow

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.NetworkRepository
import mega.privacy.android.domain.repository.SettingsRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

class IsSlideshowVideoPreloadLimitedUseCaseTest {

    private val networkRepository = mock<NetworkRepository>()
    private val settingsRepository = mock<SettingsRepository>()

    private val underTest =
        IsSlideshowVideoPreloadLimitedUseCase(networkRepository, settingsRepository)

    @BeforeEach
    fun resetMocks() {
        reset(networkRepository, settingsRepository)
    }

    @ParameterizedTest(name = "metered: {0}, mobile data allowed: {1}, limited: {2}")
    @MethodSource("cases")
    fun `test that the preload is limited only on a metered connection without mobile data allowed`(
        isMetered: Boolean?,
        isMobileDataAllowed: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(networkRepository.isMeteredConnection()).thenReturn(isMetered)
        whenever(settingsRepository.isMobileDataAllowed()).thenReturn(isMobileDataAllowed)

        assertThat(underTest()).isEqualTo(expected)
    }

    companion object {
        @JvmStatic
        private fun cases() = Stream.of(
            Arguments.of(true, false, true),
            Arguments.of(true, true, false),
            Arguments.of(false, false, false),
            Arguments.of(false, true, false),
            Arguments.of(null, false, false),
        )
    }
}
