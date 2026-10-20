package mega.privacy.android.feature.pdfviewer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.pdfviewer.navigation.PdfExternalContentHandler
import mega.privacy.android.feature.pdfviewer.search.DefaultPdfSearchEngineFactory
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineFactory
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PdfViewerModule {

    @Binds
    abstract fun bindPdfSearchEngineFactory(impl: DefaultPdfSearchEngineFactory): PdfSearchEngineFactory

    @Binds
    @IntoSet
    abstract fun bindPdfExternalContentHandler(impl: PdfExternalContentHandler): ExternalContentHandler
}
