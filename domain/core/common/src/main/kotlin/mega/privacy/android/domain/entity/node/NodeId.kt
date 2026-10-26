package mega.privacy.android.domain.entity.node

import kotlinx.serialization.Serializable

/**
 * NodeId id value class
 *
 * @property longValue
 */
@JvmInline
@Serializable
value class NodeId(val longValue: Long) {
    /** True for the SDK's invalid handle */
    fun isInvalid() = this == Invalid

    companion object {
        /** The SDK's invalid handle; a root listing or a missing parent */
        val Invalid = NodeId(-1L)
    }
}