package mega.privacy.android.data.repository

import android.location.Address
import android.location.Geocoder
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.IOException

class GetFirstAddressTest {

    private val address = mock<Address>()

    @Test
    fun `test that getFirstAddressFromListener returns the first address from the listener`() =
        runTest {
            val geocoder = mock<Geocoder> {
                on { getFromLocation(eq(LATITUDE), eq(LONGITUDE), eq(1), any()) } doAnswer {
                    it.getArgument<Geocoder.GeocodeListener>(3)
                        .onGeocode(mutableListOf(address, mock()))
                }
            }

            assertThat(getFirstAddressFromListener(geocoder, LATITUDE, LONGITUDE)).isEqualTo(address)
        }

    @Test
    fun `test that getFirstAddressFromListener returns null when the listener reports an error`() =
        runTest {
            val geocoder = mock<Geocoder> {
                on { getFromLocation(eq(LATITUDE), eq(LONGITUDE), eq(1), any()) } doAnswer {
                    it.getArgument<Geocoder.GeocodeListener>(3).onError("Service not available")
                }
            }

            assertThat(getFirstAddressFromListener(geocoder, LATITUDE, LONGITUDE)).isNull()
        }

    @Test
    fun `test that getFirstAddressFromListener returns null when the listener never answers`() =
        runTest {
            val geocoder = mock<Geocoder>()

            assertThat(
                getFirstAddressFromListener(geocoder, LATITUDE, LONGITUDE, timeoutMillis = 1_000)
            ).isNull()
        }

    @Test
    fun `test that getFirstAddressBlocking returns the first address`() =
        runTest {
            val geocoder = mock<Geocoder> {
                @Suppress("DEPRECATION")
                on { getFromLocation(LATITUDE, LONGITUDE, 1) } doReturn listOf(address)
            }

            assertThat(getFirstAddressBlocking(geocoder, LATITUDE, LONGITUDE)).isEqualTo(address)
        }

    @Test
    fun `test that getFirstAddressBlocking returns null when the call throws an IOException`() =
        runTest {
            val geocoder = mock<Geocoder>()
            @Suppress("DEPRECATION")
            whenever(geocoder.getFromLocation(LATITUDE, LONGITUDE, 1)) doThrow IOException("No network")

            assertThat(getFirstAddressBlocking(geocoder, LATITUDE, LONGITUDE)).isNull()
        }

    @Test
    fun `test that getFirstAddressBlocking returns null when it finds no address`() =
        runTest {
            val geocoder = mock<Geocoder> {
                @Suppress("DEPRECATION")
                on { getFromLocation(LATITUDE, LONGITUDE, 1) } doReturn null
            }

            assertThat(getFirstAddressBlocking(geocoder, LATITUDE, LONGITUDE)).isNull()
        }

    private companion object {
        const val LATITUDE = -37.7
        const val LONGITUDE = 176.1
    }
}
