package mega.privacy.android.domain.zipbrowser

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * When node source is an entry inside an archive being browsed.
 *
 * The value must not change, because navigation keys and saved state contain it in serialized
 * form.
 */
val NodeSourceType.Companion.ZIP_BROWSER: NodeSourceType
    get() = NodeSourceType("ZIP_BROWSER")
