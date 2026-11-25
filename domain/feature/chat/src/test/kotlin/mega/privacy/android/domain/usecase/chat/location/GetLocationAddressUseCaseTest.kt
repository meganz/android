package mega.privacy.android.domain.usecase.chat.location

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.domain.repository.GeocoderRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetLocationAddressUseCaseTest {

    private lateinit var underTest: GetLocationAddressUseCase

    private val geocoderRepository = mock<GeocoderRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetLocationAddressUseCase(geocoderRepository = geocoderRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(geocoderRepository)
    }

    @Test
    fun `test that invoke returns the place from the repository`() = runTest {
        val expected = LocationAddress(
            latitude = 52.09,
            longitude = 5.12,
            address = "Domplein 21, Utrecht, Netherlands",
        )
        whenever(geocoderRepository.getLocationAddress(52.09, 5.12)).thenReturn(expected)

        assertThat(underTest(52.09, 5.12)).isEqualTo(expected)
    }

    @Test
    fun `test that invoke returns null when the repository does not know the place`() = runTest {
        whenever(geocoderRepository.getLocationAddress(0.0, 0.0)).thenReturn(null)

        assertThat(underTest(0.0, 0.0)).isNull()
    }
}
