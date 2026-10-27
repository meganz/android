package mega.privacy.android.app.utils.permission

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Sends the result of a runtime permission request from [PermissionFragment] to the
 * [PermissionsRequesterImpl] that started the request.
 */
class PermissionViewModel : ViewModel() {
    private val latestResult = MutableStateFlow<PermissionRequestResult?>(null)

    private var latestRequestId = 0L

    /**
     * Starts a new permission request. Only the latest request receives a result, because all
     * requesters of an activity share this ViewModel.
     *
     * @return The id to give to [awaitPermissionRequestResult]
     */
    fun startPermissionRequest(): Long {
        latestResult.value = null
        return ++latestRequestId
    }

    /**
     * Sets the result of the latest permission request
     */
    fun postPermissionRequestResult(results: Map<String, PermissionResult>) {
        latestResult.value = PermissionRequestResult(latestRequestId, results)
    }

    /**
     * Suspends until a result is posted for the request [requestId] or for a newer request.
     *
     * @return The result of the request [requestId], or null if a newer request started
     */
    suspend fun awaitPermissionRequestResult(requestId: Long): Map<String, PermissionResult>? =
        latestResult.filterNotNull()
            .first { it.requestId >= requestId }
            .takeIf { it.requestId == requestId }
            ?.results

    private data class PermissionRequestResult(
        val requestId: Long,
        val results: Map<String, PermissionResult>,
    )
}
