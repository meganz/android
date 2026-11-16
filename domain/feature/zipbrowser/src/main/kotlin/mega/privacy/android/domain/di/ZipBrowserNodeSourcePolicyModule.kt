package mega.privacy.android.domain.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.domain.entity.node.NodeSourcePolicy
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SearchRoot
import mega.privacy.android.domain.entity.node.SortOrderPreference
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER

/**
 * Contributes the [NodeSourcePolicy] of [NodeSourceType.ZIP_BROWSER].
 */
@Module
@InstallIn(SingletonComponent::class)
object ZipBrowserNodeSourcePolicyModule {

    /**
     * Provides the policy of the zip browser source. An archive entry is a local file and not a
     * cloud node, so the source does not track offline availability.
     */
    @Provides
    @IntoSet
    fun provideZipBrowserNodeSourcePolicy(): NodeSourcePolicy = NodeSourcePolicy(
        type = NodeSourceType.ZIP_BROWSER,
        tracksOfflineAvailability = false,
        nodesAreOfflineCopies = false,
        downloadsAsPublicNodes = false,
        sortOrderPreference = SortOrderPreference.Cloud,
        searchTarget = SearchTarget.ROOT_NODES,
        searchRoot = SearchRoot.None,
        isShared = false,
        excludesHiddenNodes = true,
        showsContactVerification = false,
        searchesPublicNodes = false,
        accessCanChange = false,
        listCategory = null,
    )
}
