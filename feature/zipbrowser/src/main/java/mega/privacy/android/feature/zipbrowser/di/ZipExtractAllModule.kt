package mega.privacy.android.feature.zipbrowser.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.feature.zipbrowser.presentation.extractall.WorkManagerZipExtractAllScheduler
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllScheduler

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ZipExtractAllModule {

    @Binds
    abstract fun bindZipExtractAllScheduler(
        implementation: WorkManagerZipExtractAllScheduler,
    ): ZipExtractAllScheduler
}
