package mega.privacy.android.feature.chat.location

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.location.DeviceLocation
import mega.privacy.android.domain.entity.location.LocationAddress
import mega.privacy.android.domain.usecase.chat.EnableGeolocationUseCase
import mega.privacy.android.domain.usecase.chat.IsGeolocationEnabledUseCase
import mega.privacy.android.domain.usecase.chat.location.GetLocationAddressUseCase
import mega.privacy.android.domain.usecase.chat.location.MonitorDeviceLocationUseCase
import mega.privacy.android.feature.chat.location.model.ChatLocationPickerUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatLocationPickerViewModelTest {

    private lateinit var underTest: ChatLocationPickerViewModel

    private val isGeolocationEnabledUseCase = mock<IsGeolocationEnabledUseCase>()
    private val enableGeolocationUseCase = mock<EnableGeolocationUseCase>()
    private val getLocationAddressUseCase = mock<GetLocationAddressUseCase>()
    private val monitorDeviceLocationUseCase = mock<MonitorDeviceLocationUseCase>()

    private val home = LocationAddress(
        latitude = LATITUDE,
        longitude = LONGITUDE,
        address = "1 Queen Street, Auckland",
    )

    @BeforeEach
    fun setUp() {
        isGeolocationEnabledUseCase.stub { onBlocking { invoke() } doReturn true }
        getLocationAddressUseCase.stub {
            onBlocking { invoke(any(), any()) } doReturn home
        }
        initViewModel()
    }

    private fun initViewModel(
        args: ChatLocationPickerViewModel.Args = ChatLocationPickerViewModel.Args(
            initialLatitude = null,
            initialLongitude = null,
        ),
    ) {
        underTest = ChatLocationPickerViewModel(
            isGeolocationEnabledUseCase = isGeolocationEnabledUseCase,
            enableGeolocationUseCase = enableGeolocationUseCase,
            getLocationAddressUseCase = getLocationAddressUseCase,
            monitorDeviceLocationUseCase = monitorDeviceLocationUseCase,
            args = args,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            isGeolocationEnabledUseCase,
            enableGeolocationUseCase,
            getLocationAddressUseCase,
            monitorDeviceLocationUseCase,
        )
    }

    @Test
    fun `test that uiState emits Data with geolocation enabled when the user enabled it`() =
        runTest {
            underTest.uiState.test {
                val state = awaitData()

                assertThat(state.isGeolocationEnabled).isTrue()
                assertThat(state.currentLocation).isNull()
                assertThat(state.selectedLocation).isNull()
            }
        }

    @Test
    fun `test that uiState emits geolocation disabled when the check fails`() = runTest {
        isGeolocationEnabledUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }

        underTest.uiState.test {
            assertThat(awaitData().isGeolocationEnabled).isFalse()
        }
    }

    @Test
    fun `test that onEnableGeolocation enables geolocation and updates the state`() = runTest {
        isGeolocationEnabledUseCase.stub { onBlocking { invoke() } doReturn false }

        underTest.uiState.test {
            assertThat(awaitData().isGeolocationEnabled).isFalse()

            underTest.onEnableGeolocation()

            assertThat(awaitData().isGeolocationEnabled).isTrue()
        }
        verify(enableGeolocationUseCase).invoke()
    }

    @Test
    fun `test that onEnableGeolocation keeps geolocation disabled when enabling fails`() =
        runTest {
            isGeolocationEnabledUseCase.stub { onBlocking { invoke() } doReturn false }
            enableGeolocationUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }

            underTest.uiState.test {
                assertThat(awaitData().isGeolocationEnabled).isFalse()

                underTest.onEnableGeolocation()

                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState does not follow the device before the screen can follow it`() =
        runTest {
            underTest.uiState.test {
                assertThat(awaitData().currentLocation).isNull()
            }
            verifyNoInteractions(monitorDeviceLocationUseCase)
        }

    @Test
    fun `test that onCanFollowDeviceChanged emits the location of the device and then its address`() =
        runTest {
            stubDeviceLocations(flowOf(DeviceLocation(LATITUDE, LONGITUDE)))

            underTest.uiState.test {
                awaitData()

                underTest.onCanFollowDeviceChanged(true)

                val withAddress = awaitLocation { it.currentLocation?.address != null }
                assertThat(withAddress.currentLocation).isEqualTo(home)
            }
        }

    @Test
    fun `test that onCanFollowDeviceChanged keeps the coordinates when the address is unknown`() =
        runTest {
            stubDeviceLocations(flowOf(DeviceLocation(LATITUDE, LONGITUDE)))
            getLocationAddressUseCase.stub {
                onBlocking { invoke(any(), any()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitData()

                underTest.onCanFollowDeviceChanged(true)

                val state = awaitLocation { it.currentLocation != null }
                assertThat(state.currentLocation).isEqualTo(
                    LocationAddress(LATITUDE, LONGITUDE, address = null)
                )
            }
        }

    @Test
    fun `test that onCanFollowDeviceChanged does not get the address again when the device barely moves`() =
        runTest {
            val locations = MutableSharedFlow<DeviceLocation>()
            stubDeviceLocations(locations)

            underTest.uiState.test {
                awaitData()

                underTest.onCanFollowDeviceChanged(true)
                locations.emit(DeviceLocation(LATITUDE, LONGITUDE))
                awaitLocation { it.currentLocation?.address != null }
                locations.emit(DeviceLocation(LATITUDE + 0.00001, LONGITUDE))

                expectNoEvents()
            }
            verify(getLocationAddressUseCase, times(1)).invoke(any(), any())
        }

    @Test
    fun `test that onCanFollowDeviceChanged stops following the device when it is false`() =
        runTest {
            val locations = MutableSharedFlow<DeviceLocation>()
            stubDeviceLocations(locations)

            underTest.uiState.test {
                awaitData()

                underTest.onCanFollowDeviceChanged(true)
                locations.emit(DeviceLocation(LATITUDE, LONGITUDE))
                awaitLocation { it.currentLocation?.address != null }
                underTest.onCanFollowDeviceChanged(false)

                expectNoEvents()
                assertThat(locations.subscriptionCount.value).isEqualTo(0)
            }
        }

    @Test
    fun `test that onCanFollowDeviceChanged keeps no current location when the device location fails`() =
        runTest {
            stubDeviceLocations(flow { throw SecurityException() })

            underTest.uiState.test {
                awaitData()

                underTest.onCanFollowDeviceChanged(true)

                expectNoEvents()
            }
        }

    @Test
    fun `test that onMapMoved selects the centre of the map with its address`() = runTest {
        val centre = LocationAddress(
            latitude = 10.0,
            longitude = 20.0,
            address = "Centre address",
        )
        getLocationAddressUseCase.stub { onBlocking { invoke(10.0, 20.0) } doReturn centre }

        underTest.uiState.test {
            awaitData()

            underTest.onMapMoved(10.0, 20.0)

            val state = awaitLocation { it.selectedLocation?.address != null }
            assertThat(state.selectedLocation).isEqualTo(centre)
        }
    }

    @Test
    fun `test that uiState selects the initial place with its address when the picker opens with a place`() =
        runTest {
            initViewModel(
                ChatLocationPickerViewModel.Args(
                    initialLatitude = LATITUDE,
                    initialLongitude = LONGITUDE,
                )
            )

            underTest.uiState.test {
                val state = awaitLocation { it.selectedLocation?.address != null }

                assertThat(state.selectedLocation).isEqualTo(home)
                assertThat(state.currentLocation).isNull()
            }
        }

    @Test
    fun `test that onMapMoved replaces the initial place`() = runTest {
        val centre = LocationAddress(
            latitude = 10.0,
            longitude = 20.0,
            address = "Centre address",
        )
        getLocationAddressUseCase.stub { onBlocking { invoke(10.0, 20.0) } doReturn centre }
        initViewModel(
            ChatLocationPickerViewModel.Args(
                initialLatitude = LATITUDE,
                initialLongitude = LONGITUDE,
            )
        )

        underTest.uiState.test {
            awaitLocation { it.selectedLocation?.address != null }

            underTest.onMapMoved(10.0, 20.0)

            val state = awaitLocation { it.selectedLocation == centre }
            assertThat(state.selectedLocation).isEqualTo(centre)
        }
    }

    private fun stubDeviceLocations(locations: Flow<DeviceLocation>) {
        whenever(monitorDeviceLocationUseCase()).thenReturn(locations)
    }

    private suspend fun ReceiveTurbine<ChatLocationPickerUiState>.awaitData(): ChatLocationPickerUiState.Data {
        var state = awaitItem()
        while (state !is ChatLocationPickerUiState.Data) state = awaitItem()
        return state
    }

    private suspend fun ReceiveTurbine<ChatLocationPickerUiState>.awaitLocation(
        predicate: (ChatLocationPickerUiState.Data) -> Boolean,
    ): ChatLocationPickerUiState.Data {
        var state = awaitData()
        while (!predicate(state)) state = awaitData()
        return state
    }

    private companion object {
        const val LATITUDE = -36.8485
        const val LONGITUDE = 174.7633
    }
}
