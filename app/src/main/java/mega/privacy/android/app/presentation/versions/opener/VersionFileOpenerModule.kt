package mega.privacy.android.app.presentation.versions.opener

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Provides the [VersionFileOpener]
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class VersionFileOpenerModule {

    /**
     * Binds the [VersionFileOpener]
     */
    @Binds
    abstract fun bindVersionFileOpener(implementation: VersionFileOpenerImpl): VersionFileOpener
}
