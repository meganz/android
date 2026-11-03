package mega.privacy.android.app.appstate.global.initialisation.postlogin

import android.content.Context
import coil3.SingletonImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.catch
import mega.privacy.android.app.fetcher.MegaThumbnailKeyer
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DeletePreviewUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.DeleteThumbnailUseCase
import mega.privacy.android.navigation.contract.initialisation.initialisers.PostLoginInitialiserAction
import timber.log.Timber
import javax.inject.Inject

/**
 * Post login initialiser that deletes the cached thumbnail and preview of a node when the SDK reports
 * a [NodeChanges.File_attributes] change for it.
 * The cache files and the Coil memory cache keys are derived from the node id only, so after another
 * client replaces a thumbnail the app keeps showing the old one until the stale entries are removed.
 */
class RefreshChangedThumbnailsInitialiser @Inject constructor(
    @ApplicationContext context: Context,
    monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    deleteThumbnailUseCase: DeleteThumbnailUseCase,
    deletePreviewUseCase: DeletePreviewUseCase,
) : PostLoginInitialiserAction({ _, _ ->
    monitorNodeUpdatesUseCase()
        .catch {
            Timber.e(it, "Error monitoring node updates in RefreshChangedThumbnailsInitialiser")
        }
        .collect { update ->
            update.changes.filterValues { NodeChanges.File_attributes in it }.keys.forEach { node ->
                runCatching {
                    Timber.d(
                        "File attributes of node %s changed, dropping its cached thumbnail and preview",
                        node.base64Id
                    )
                    deleteThumbnailUseCase(node.id.longValue)
                    deletePreviewUseCase(node.id.longValue)
                    SingletonImageLoader.get(context).memoryCache?.let {
                        MegaThumbnailKeyer.removeEntriesOf(node, it)
                    }
                }.onFailure {
                    Timber.e(it, "Could not drop the cached thumbnail of node %s", node.base64Id)
                }
            }
        }
})
