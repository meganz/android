package mega.privacy.android.shared.nodes.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.model.NodeSourceUiPolicy
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl

/**
 * Binds [NodeSourceUiPolicyRegistry] and contributes the [NodeSourceUiPolicy] of each built-in
 * [NodeSourceType]. A module that declares its own [NodeSourceType] contributes its policy to the
 * same set.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class NodeSourceUiPolicyModule {

    @Binds
    abstract fun bindNodeSourceUiPolicyRegistry(
        implementation: NodeSourceUiPolicyRegistryImpl,
    ): NodeSourceUiPolicyRegistry

    companion object {

        @Provides
        @ElementsIntoSet
        fun provideBuiltInNodeSourceUiPolicies(): Set<NodeSourceUiPolicy> =
            BuiltInNodeSourceUiPolicies.policies
    }
}
