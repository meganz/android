package mega.privacy.android.feature.sync.domain.entity.progress

/** The local folder of one sync as the SDK reports it; [path] is compared as text and never parsed as a URI. */
internal data class SyncRoot(val syncId: Long, val path: String)
