package mega.privacy.android.core.nodecomponents.policy

import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl

/**
 * Creates the real [NodeSourcePolicyRegistry] that contains only the built-in policies. Tests use it
 * instead of a stub so that they follow the production policy of each source.
 */
internal fun builtInNodeSourcePolicyRegistry(): NodeSourcePolicyRegistry =
    NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies)
