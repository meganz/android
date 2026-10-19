package mega.privacy.android.domain.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl

/**
 * Binds [NodeSourcePolicyRegistry] and contributes the [NodeSourcePolicy] of each built-in
 * [NodeSourceType]. A module that declares its own [NodeSourceType] contributes its policy to the
 * same set.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class NodeSourcePolicyModule {

    @Binds
    abstract fun bindNodeSourcePolicyRegistry(
        implementation: NodeSourcePolicyRegistryImpl,
    ): NodeSourcePolicyRegistry

    companion object {

        @Provides
        @ElementsIntoSet
        fun provideBuiltInNodeSourcePolicies(): Set<NodeSourcePolicy> =
            BuiltInNodeSourcePolicies.policies
    }
}
