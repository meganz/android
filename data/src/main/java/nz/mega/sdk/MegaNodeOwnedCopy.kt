package nz.mega.sdk

/**
 * Returns a copy of this node that owns its native memory.
 *
 * Use it for a node that is owned by another object (for example a node from a
 * [MegaChatMessage] node list), when the node must stay valid after that object is released.
 * The SDK bindings make [MegaNode.copy] package-private, so this function must be in the
 * `nz.mega.sdk` package.
 */
internal fun MegaNode.ownedCopy(): MegaNode? = copy()
