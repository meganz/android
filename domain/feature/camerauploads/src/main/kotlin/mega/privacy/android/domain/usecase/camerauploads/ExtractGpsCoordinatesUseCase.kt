package mega.privacy.android.domain.usecase.camerauploads

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.yield
import mega.privacy.android.domain.entity.CameraUploadsRecordType
import mega.privacy.android.domain.entity.camerauploads.CameraUploadsRecord
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.usecase.file.GetGPSCoordinatesUseCase
import javax.inject.Inject

/**
 * Extract the gps coordinates from the file and assign `latitude` and `longitude`
 * to the [CameraUploadsRecord]
 * This operation is only needed if the records does not exists yet in the cloud.
 * The coordinates of photos are not extracted when the location tags are disabled.
 */
class ExtractGpsCoordinatesUseCase @Inject constructor(
    private val getGPSCoordinatesUseCase: GetGPSCoordinatesUseCase,
    private val areLocationTagsEnabledUseCase: AreLocationTagsEnabledUseCase,
) {
    /**
     * Extract the gps coordinates from the file corresponding to the [CameraUploadsRecord]
     * and set the record property `latitude` and `longitude` if retrieved
     *
     * @param recordList
     * @return a list of [CameraUploadsRecord] with the gps coordinates populated
     */
    suspend operator fun invoke(
        recordList: List<CameraUploadsRecord>,
    ): List<CameraUploadsRecord> = coroutineScope {
        val semaphore = Semaphore(4)
        val locationTagsDisabled = !areLocationTagsEnabledUseCase()
        return@coroutineScope recordList.map { record ->
            async {
                semaphore.withPermit {
                    yield()
                    val skipPhotoCoordinates =
                        record.type == CameraUploadsRecordType.TYPE_PHOTO && locationTagsDisabled
                    if (record.existingNodeId == null && !skipPhotoCoordinates) {
                        runCatching {
                            getGPSCoordinatesUseCase(
                                UriPath(record.filePath),
                                record.type == CameraUploadsRecordType.TYPE_VIDEO,
                            )?.let { (latitude, longitude) ->
                                record.copy(latitude = latitude, longitude = longitude)
                            } ?: record
                        }.getOrDefault(record)
                    } else record
                }
            }
        }.awaitAll()
    }
}
