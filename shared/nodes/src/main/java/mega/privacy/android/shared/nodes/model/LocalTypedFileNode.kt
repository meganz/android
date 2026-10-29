package mega.privacy.android.shared.nodes.model

import mega.privacy.android.domain.entity.node.TypedFileNode

/**
 * A [LocalNode] file. It has no cloud thumbnail, preview or fingerprint.
 */
interface LocalTypedFileNode : TypedFileNode, LocalNode {
    override val thumbnailPath: String? get() = null
    override val previewPath: String? get() = null
    override val fullSizePath: String? get() = null
    override val fingerprint: String? get() = null
    override val originalFingerprint: String? get() = null
    override val hasThumbnail: Boolean get() = false
    override val hasPreview: Boolean get() = false
}
