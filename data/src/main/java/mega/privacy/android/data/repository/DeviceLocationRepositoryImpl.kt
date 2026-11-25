package mega.privacy.android.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mega.privacy.android.data.gateway.DeviceLocationGateway
import mega.privacy.android.domain.entity.location.DeviceLocation
import mega.privacy.android.domain.repository.DeviceLocationRepository
import javax.inject.Inject

/**
 * Default implementation of [DeviceLocationRepository].
 */
internal class DeviceLocationRepositoryImpl @Inject constructor(
    private val deviceLocationGateway: DeviceLocationGateway,
) : DeviceLocationRepository {

    override fun monitorDeviceLocation(): Flow<DeviceLocation> =
        deviceLocationGateway.monitorLocation().map { location ->
            DeviceLocation(latitude = location.latitude, longitude = location.longitude)
        }
}
