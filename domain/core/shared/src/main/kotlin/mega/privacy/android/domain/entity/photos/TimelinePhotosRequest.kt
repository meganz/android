package mega.privacy.android.domain.entity.photos

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * A model to request timeline photos.
 *
 * @property selectedFilterFlow Used to retrigger the timeline photos result.
 */
data class TimelinePhotosRequest(
    val selectedFilterFlow: Flow<Map<String, String?>?> = flowOf(null),
)
