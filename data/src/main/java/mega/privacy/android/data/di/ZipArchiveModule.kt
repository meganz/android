package mega.privacy.android.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.repository.zipbrowser.ZipExtractionCache
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object ZipArchiveModule {

    @Provides
    @Singleton
    @Named(ZipExtractionCache.ZIP_EXTRACTION_CACHE_MAX_BYTES)
    fun provideZipExtractionCacheMaxBytes(): Long = ZipExtractionCache.DEFAULT_MAX_BYTES
}
