package mega.privacy.android.core.nodecomponents.policy

import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl

/**
 * Creates the real [NodeSourceUiPolicyRegistry] that contains only the built-in UI policies. Tests
 * use it instead of a stub so that they follow the production UI policy of each source.
 */
internal fun builtInNodeSourceUiPolicyRegistry(): NodeSourceUiPolicyRegistry =
    NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)
