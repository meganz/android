package mega.privacy.android.feature.sync.domain.usecase.progress

import javax.inject.Inject
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRoot

/**
 * Returns the sync whose root holds a transfer path, the longest root when several do. Compares
 * strings only, because SAF transfer paths append raw, unencoded names to a content URI and a URI
 * parser fails on `#`, `?` or `%`. A blank root and a root that is only `/` never match.
 */
internal class ResolveSyncTransferSyncUseCase @Inject constructor() {

    /** The sync whose root holds [path], the longest root when several do; null when none does. */
    operator fun invoke(path: String?, roots: List<SyncRoot>): Long? {
        // Every seed row passes through here, so return before any string work when nothing can match.
        if (path.isNullOrBlank() || roots.isEmpty()) return null
        val trimmedPath = path.trimEnd('/')
        var best: SyncRoot? = null
        var bestLength = -1
        for (root in roots) {
            if (root.path.isBlank()) continue
            // A root of only slashes trims to "", and isSubPathOf would then match every absolute path.
            val normalized = root.path.trimEnd('/')
            if (normalized.isEmpty()) continue
            val holds = trimmedPath == normalized || UriPath(path).isSubPathOf(UriPath(root.path))
            if (holds && normalized.length > bestLength) {
                best = root
                bestLength = normalized.length
            }
        }
        return best?.syncId
    }
}
