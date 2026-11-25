package mega.privacy.android.data.repository

import android.location.Address
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.location.LocationAddress
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock

class ToLocationAddressTest {

    @Test
    fun `test that toLocationAddress returns the requested coordinates when the address has none`() {
        val address = mock<Address> {
            on { latitude } doThrow IllegalStateException("No latitude")
            on { longitude } doThrow IllegalStateException("No longitude")
            on { getAddressLine(0) } doReturn FULL_ADDRESS
        }

        assertThat(toLocationAddress(address, LATITUDE, LONGITUDE))
            .isEqualTo(LocationAddress(LATITUDE, LONGITUDE, FULL_ADDRESS))
    }

    @Test
    fun `test that toLocationAddress returns the area line when the first address line is blank`() {
        val address = mock<Address> {
            on { getAddressLine(0) } doReturn " "
            on { locality } doReturn "Tauranga"
            on { adminArea } doReturn "Bay of Plenty"
            on { countryName } doReturn "New Zealand"
        }

        assertThat(toLocationAddress(address, LATITUDE, LONGITUDE).address)
            .isEqualTo("Tauranga, Bay of Plenty, New Zealand")
    }

    @Test
    fun `test that toLocationAddress returns no address when the geocoder set no address fields`() {
        val address = mock<Address>()

        assertThat(toLocationAddress(address, LATITUDE, LONGITUDE).address).isNull()
    }

    private companion object {
        const val LATITUDE = -37.7
        const val LONGITUDE = 176.1
        const val FULL_ADDRESS = "1 The Strand, Tauranga 3110, New Zealand"
    }
}
