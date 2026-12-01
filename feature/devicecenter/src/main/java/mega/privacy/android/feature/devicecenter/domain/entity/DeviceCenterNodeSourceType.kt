package mega.privacy.android.feature.devicecenter.domain.entity

import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * When node source is a folder row of this device in Device centre.
 *
 * The values must not change, because navigation keys and saved state contain them in serialized
 * form.
 */
val NodeSourceType.Companion.DEVICE_CENTER: NodeSourceType
    get() = NodeSourceType("DEVICE_CENTER")

/**
 * When node source is a folder row of another device in Device centre. It is a source of its own
 * because only these rows offer "Remove connection": on this device the option would remove the
 * backup record of a sync that still runs.
 */
val NodeSourceType.Companion.DEVICE_CENTER_OTHER_DEVICE: NodeSourceType
    get() = NodeSourceType("DEVICE_CENTER_OTHER_DEVICE")
