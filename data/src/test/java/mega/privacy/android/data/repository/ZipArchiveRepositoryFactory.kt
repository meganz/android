package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import mega.privacy.android.data.facade.ZipArchiveFacade
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.gateway.ZipArchiveGateway
import mega.privacy.android.data.gateway.zipremote.RemoteZipArchiveStore
import mega.privacy.android.data.mapper.zipbrowser.ZipArchiveEntryMapper
import mega.privacy.android.data.mapper.zipbrowser.ZipArchiveIndexMapper
import mega.privacy.android.data.mapper.zipbrowser.ZipEntryNameDecoder
import mega.privacy.android.data.repository.zipbrowser.ZipDestinationWriter
import mega.privacy.android.data.repository.zipbrowser.ZipExtractionCache
import org.mockito.kotlin.mock

/**
 * The archive repository with real zip4j reading, for tests that run it against real archives.
 */
internal fun zipArchiveRepository(
    fileGateway: FileGateway,
    remoteZipArchiveStore: RemoteZipArchiveStore,
    ioDispatcher: CoroutineDispatcher,
    zipArchiveGateway: ZipArchiveGateway = ZipArchiveFacade(),
    zipExtractionCache: ZipExtractionCache = mock(),
    zipDestinationWriter: ZipDestinationWriter = mock(),
) = ZipArchiveRepositoryImpl(
    zipArchiveGateway = zipArchiveGateway,
    zipEntryNameDecoder = ZipEntryNameDecoder(zipArchiveGateway),
    zipArchiveIndexMapper = ZipArchiveIndexMapper(ZipArchiveEntryMapper()),
    fileGateway = fileGateway,
    zipExtractionCache = zipExtractionCache,
    remoteZipArchiveStore = remoteZipArchiveStore,
    zipDestinationWriter = zipDestinationWriter,
    ioDispatcher = ioDispatcher,
)
