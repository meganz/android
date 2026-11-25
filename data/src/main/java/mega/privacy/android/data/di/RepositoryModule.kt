package mega.privacy.android.data.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.data.repository.AdsRepositoryImpl
import mega.privacy.android.data.repository.AndroidBillingRepository
import mega.privacy.android.data.repository.BackupRepositoryImpl
import mega.privacy.android.data.repository.CacheRepositoryImpl
import mega.privacy.android.data.repository.CallRepositoryImpl
import mega.privacy.android.data.repository.CameraUploadsRepositoryImpl
import mega.privacy.android.data.repository.ChatRepositoryImpl
import mega.privacy.android.data.repository.DefaultAlbumRepository
import mega.privacy.android.data.repository.DefaultAvatarRepository
import mega.privacy.android.data.repository.DefaultBillingRepository
import mega.privacy.android.data.repository.DefaultCancelTokenRepository
import mega.privacy.android.data.repository.DefaultChatParticipantsRepository
import mega.privacy.android.data.repository.DefaultClipboardRepository
import mega.privacy.android.data.repository.DefaultContactsRepository
import mega.privacy.android.data.repository.DefaultContinueWhereLeftOffRepository
import mega.privacy.android.data.repository.DefaultFavouritesRepository
import mega.privacy.android.data.repository.DefaultFeatureFlagRepository
import mega.privacy.android.data.repository.DefaultGalleryFilesRepository
import mega.privacy.android.data.repository.DefaultGlobalStatesRepository
import mega.privacy.android.data.repository.DefaultLoginRepository
import mega.privacy.android.data.repository.DefaultMediaPlayerRepository
import mega.privacy.android.data.repository.DefaultNetworkRepository
import mega.privacy.android.data.repository.DefaultNotificationsRepository
import mega.privacy.android.data.repository.DefaultPinnedItemsRepository
import mega.privacy.android.data.repository.DefaultPushesRepository
import mega.privacy.android.data.repository.DefaultQRCodeRepository
import mega.privacy.android.data.repository.DefaultRecentActionsRepository
import mega.privacy.android.data.repository.DefaultSettingsRepository
import mega.privacy.android.data.repository.DefaultSortOrderRepository
import mega.privacy.android.data.repository.DefaultStatisticsRepository
import mega.privacy.android.data.repository.DefaultSupportRepository
import mega.privacy.android.data.repository.DefaultTimeSystemRepository
import mega.privacy.android.data.repository.DefaultTransfersRepository
import mega.privacy.android.data.repository.DefaultVerificationRepository
import mega.privacy.android.data.repository.DocumentSectionRepositoryImpl
import mega.privacy.android.data.repository.DomainNameMigrationRepositoryImpl
import mega.privacy.android.data.repository.EnvironmentRepositoryImpl
import mega.privacy.android.data.repository.FileLinkRepositoryImpl
import mega.privacy.android.data.repository.FileServiceRepositoryImpl
import mega.privacy.android.data.repository.FileSystemRepositoryImpl
import mega.privacy.android.data.repository.FirebaseAnalyticsRepositoryImpl
import mega.privacy.android.data.repository.FolderLinkRepositoryImpl
import mega.privacy.android.data.repository.FolderPreferenceRepositoryImpl
import mega.privacy.android.data.repository.DeviceLocationRepositoryImpl
import mega.privacy.android.data.repository.GeocoderRepositoryImpl
import mega.privacy.android.data.repository.GlobalStatesRepository
import mega.privacy.android.data.repository.HttpConnectionRepositoryImpl
import mega.privacy.android.data.repository.InAppUpdateRepositoryImpl
import mega.privacy.android.data.repository.InitializationRepositoryImpl
import mega.privacy.android.data.repository.LegacyNotificationRepository
import mega.privacy.android.data.repository.LinksRepositoryImpl
import mega.privacy.android.data.repository.MediaRecorderRepositoryImpl
import mega.privacy.android.data.repository.MegaNodeRepository
import mega.privacy.android.data.repository.MegaNodeRepositoryImpl
import mega.privacy.android.data.repository.MultiAccountRepositoryImpl
import mega.privacy.android.data.repository.NodeRepositoryImpl
import mega.privacy.android.data.repository.PermissionRepositoryImpl
import mega.privacy.android.data.repository.RegexRepositoryImpl
import mega.privacy.android.data.repository.RemoteConfigRepositoryImpl
import mega.privacy.android.data.repository.RemotePreferencesRepositoryImpl
import mega.privacy.android.data.repository.SearchRepositoryImpl
import mega.privacy.android.data.repository.SlideshowRepositoryImpl
import mega.privacy.android.data.repository.StreamingServerRepositoryImpl
import mega.privacy.android.data.repository.VideoRepositoryImpl
import mega.privacy.android.data.repository.VideoSectionRepositoryImpl
import mega.privacy.android.data.repository.ViewTypeRepositoryImpl
import mega.privacy.android.data.repository.ViewedLinksRepositoryImpl
import mega.privacy.android.data.repository.ZipArchiveRepositoryImpl
import mega.privacy.android.data.repository.ZipBrowserRepositoryImpl
import mega.privacy.android.data.repository.account.BusinessRepositoryImpl
import mega.privacy.android.data.repository.account.DefaultAccountRepository
import mega.privacy.android.data.repository.agesignal.AgeSignalRepositoryImpl
import mega.privacy.android.data.repository.apiserver.ApiServerRepositoryImpl
import mega.privacy.android.data.repository.backgroundwork.DefaultBackgroundWorkRunTimingRepository
import mega.privacy.android.data.repository.banner.BannerRepositoryImpl
import mega.privacy.android.data.repository.call.OutgoingCallRepositoryImpl
import mega.privacy.android.data.repository.chat.ChatMessageRepositoryImpl
import mega.privacy.android.data.repository.chat.ChatNodeHistoryRepositoryImpl
import mega.privacy.android.data.repository.chat.DefaultGiphyRepository
import mega.privacy.android.data.repository.filemanagement.ShareRepositoryImpl
import mega.privacy.android.data.repository.files.FingerprintRepositoryImpl
import mega.privacy.android.data.repository.files.PdfRepositoryImpl
import mega.privacy.android.data.repository.monitoring.PerformanceReporterRepositoryImpl
import mega.privacy.android.data.repository.photos.DefaultPhotosRepository
import mega.privacy.android.data.repository.psa.PsaRepositoryImpl
import mega.privacy.android.data.repository.security.PasscodeRepositoryImpl
import mega.privacy.android.data.repository.security.RestoreCredentialRepositoryImpl
import mega.privacy.android.data.repository.security.RestoreMaterialRepositoryImpl
import mega.privacy.android.data.repository.security.RestoreOptInRepositoryImpl
import mega.privacy.android.data.repository.security.RestoreSecretRepositoryImpl
import mega.privacy.android.data.repository.thumbnailpreview.ThumbnailPreviewRepositoryImpl
import mega.privacy.android.domain.repository.AccountRepository
import mega.privacy.android.domain.repository.AdsRepository
import mega.privacy.android.domain.repository.AlbumRepository
import mega.privacy.android.domain.repository.AvatarRepository
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.BackupRepository
import mega.privacy.android.domain.repository.BannerRepository
import mega.privacy.android.domain.repository.BillingRepository
import mega.privacy.android.domain.repository.BusinessRepository
import mega.privacy.android.domain.repository.CacheRepository
import mega.privacy.android.domain.repository.CallRepository
import mega.privacy.android.domain.repository.CameraUploadsRepository
import mega.privacy.android.domain.repository.CancelTokenRepository
import mega.privacy.android.domain.repository.ChatParticipantsRepository
import mega.privacy.android.domain.repository.ChatRepository
import mega.privacy.android.domain.repository.ClipboardRepository
import mega.privacy.android.domain.repository.ContactsRepository
import mega.privacy.android.domain.repository.ContinueWhereLeftOffRepository
import mega.privacy.android.domain.repository.DocumentSectionRepository
import mega.privacy.android.domain.repository.DomainNameMigrationRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import mega.privacy.android.domain.repository.FavouritesRepository
import mega.privacy.android.domain.repository.FeatureFlagRepository
import mega.privacy.android.domain.repository.FileLinkRepository
import mega.privacy.android.domain.repository.FileServiceRepository
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.domain.repository.FirebaseAnalyticsRepository
import mega.privacy.android.domain.repository.FolderLinkRepository
import mega.privacy.android.domain.repository.FolderPreferenceRepository
import mega.privacy.android.domain.repository.GalleryFilesRepository
import mega.privacy.android.domain.repository.DeviceLocationRepository
import mega.privacy.android.domain.repository.GeocoderRepository
import mega.privacy.android.domain.repository.HttpConnectionRepository
import mega.privacy.android.domain.repository.InAppUpdateRepository
import mega.privacy.android.domain.repository.InitializationRepository
import mega.privacy.android.domain.repository.LinksRepository
import mega.privacy.android.domain.repository.MediaPlayerRepository
import mega.privacy.android.domain.repository.MediaRecorderRepository
import mega.privacy.android.domain.repository.MultiAccountRepository
import mega.privacy.android.domain.repository.NetworkRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.repository.NotificationsRepository
import mega.privacy.android.domain.repository.OutgoingCallRepository
import mega.privacy.android.domain.repository.PermissionRepository
import mega.privacy.android.domain.repository.PhotosRepository
import mega.privacy.android.domain.repository.PinnedItemsRepository
import mega.privacy.android.domain.repository.PushesRepository
import mega.privacy.android.domain.repository.QRCodeRepository
import mega.privacy.android.domain.repository.RecentActionsRepository
import mega.privacy.android.domain.repository.RegexRepository
import mega.privacy.android.domain.repository.RemoteConfigRepository
import mega.privacy.android.domain.repository.RemotePreferencesRepository
import mega.privacy.android.domain.repository.SearchRepository
import mega.privacy.android.domain.repository.SettingsRepository
import mega.privacy.android.domain.repository.SlideshowRepository
import mega.privacy.android.domain.repository.SortOrderRepository
import mega.privacy.android.domain.repository.StatisticsRepository
import mega.privacy.android.domain.repository.StreamingServerRepository
import mega.privacy.android.domain.repository.SupportRepository
import mega.privacy.android.domain.repository.TimeSystemRepository
import mega.privacy.android.domain.repository.TransferRepository
import mega.privacy.android.domain.repository.VerificationRepository
import mega.privacy.android.domain.repository.VideoRepository
import mega.privacy.android.domain.repository.VideoSectionRepository
import mega.privacy.android.domain.repository.ViewTypeRepository
import mega.privacy.android.domain.repository.ViewedLinksRepository
import mega.privacy.android.domain.repository.ZipArchiveRepository
import mega.privacy.android.domain.repository.ZipBrowserRepository
import mega.privacy.android.domain.repository.agesignal.AgeSignalRepository
import mega.privacy.android.domain.repository.apiserver.ApiServerRepository
import mega.privacy.android.domain.repository.chat.ChatMessageRepository
import mega.privacy.android.domain.repository.chat.ChatNodeHistoryRepository
import mega.privacy.android.domain.repository.chat.GiphyRepository
import mega.privacy.android.domain.repository.filemanagement.ShareRepository
import mega.privacy.android.domain.repository.files.FingerprintRepository
import mega.privacy.android.domain.repository.files.PdfRepository
import mega.privacy.android.domain.repository.monitoring.PerformanceReporterRepository
import mega.privacy.android.domain.repository.psa.PsaRepository
import mega.privacy.android.domain.repository.security.LoginRepository
import mega.privacy.android.domain.repository.security.PasscodeRepository
import mega.privacy.android.domain.repository.security.RestoreCredentialRepository
import mega.privacy.android.domain.repository.security.RestoreMaterialRepository
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import mega.privacy.android.domain.repository.thumbnailpreview.ThumbnailPreviewRepository
import mega.privacy.android.domain.usecase.logout.LogoutTask
import javax.inject.Singleton
import kotlin.contracts.ExperimentalContracts

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds
    abstract fun bindGeocoderRepository(repository: GeocoderRepositoryImpl): GeocoderRepository

    @Binds
    abstract fun bindDeviceLocationRepository(repository: DeviceLocationRepositoryImpl): DeviceLocationRepository

    @Binds
    abstract fun bindRemoteConfigRepository(repository: RemoteConfigRepositoryImpl): RemoteConfigRepository

    @Binds
    abstract fun bindFirebaseAnalyticsRepository(repository: FirebaseAnalyticsRepositoryImpl): FirebaseAnalyticsRepository

    @Binds
    abstract fun bindFolderPreferenceRepository(implementation: FolderPreferenceRepositoryImpl): FolderPreferenceRepository

    @Binds
    abstract fun bindSlideshowRepository(implementation: SlideshowRepositoryImpl): SlideshowRepository

    @Binds
    abstract fun bindPinnedItemsRepository(implementation: DefaultPinnedItemsRepository): PinnedItemsRepository

    @Binds
    abstract fun bindAlbumRepository(repository: DefaultAlbumRepository): AlbumRepository

    @Binds
    @Singleton
    abstract fun bindContactsRepository(repository: DefaultContactsRepository): ContactsRepository

    @Binds
    abstract fun bindNetworkRepository(repository: DefaultNetworkRepository): NetworkRepository

    @Binds
    @Singleton
    abstract fun bindDeviceRepository(implementation: EnvironmentRepositoryImpl): EnvironmentRepository

    @Binds
    @Singleton
    abstract fun bindFeatureFlagRepository(repository: DefaultFeatureFlagRepository): FeatureFlagRepository

    @Binds
    abstract fun bindStatisticsRepository(repository: DefaultStatisticsRepository): StatisticsRepository

    @Binds
    abstract fun bindGalleryFilesRepository(repository: DefaultGalleryFilesRepository): GalleryFilesRepository

    /**
     * Bind recent actions repository
     */
    @Binds
    @Singleton
    abstract fun bindRecentActionsRepository(repository: DefaultRecentActionsRepository): RecentActionsRepository

    @Binds
    abstract fun bindSupportRepository(implementation: DefaultSupportRepository): SupportRepository

    @Binds
    abstract fun bindNotificationsRepository(repository: DefaultNotificationsRepository): NotificationsRepository

    @Binds
    abstract fun bindLegacyNotificationsRepository(repository: DefaultNotificationsRepository): LegacyNotificationRepository

    /**
     * Bind sort order repository
     */
    @Binds
    @Singleton
    abstract fun bindSortOrderRepository(repository: DefaultSortOrderRepository): SortOrderRepository

    @Binds
    abstract fun bindChatRepository(repository: ChatRepositoryImpl): ChatRepository

    @Binds
    @IntoSet
    abstract fun bindChatRepositoryLogoutTask(repository: ChatRepositoryImpl): LogoutTask

    @Binds
    abstract fun bindPushesRepository(repository: DefaultPushesRepository): PushesRepository

    /**
     * Bind domain transfers repository
     */
    @Binds
    abstract fun bindDomainTransfersRepository(repository: DefaultTransfersRepository): TransferRepository

    @ExperimentalContracts
    @Binds
    @IntoSet
    abstract fun bindDefaultTransfersRepositoryLogoutTask(repository: DefaultTransfersRepository): LogoutTask

    @Binds
    abstract fun bindCameraUploadsRepository(repository: CameraUploadsRepositoryImpl): CameraUploadsRepository

    @Binds
    abstract fun bindGlobalUpdatesRepository(repository: DefaultGlobalStatesRepository): GlobalStatesRepository

    @Binds
    abstract fun bindFilesRepository(repository: MegaNodeRepositoryImpl): MegaNodeRepository

    @Binds
    abstract fun bindDomainFilesRepository(repository: FileSystemRepositoryImpl): FileSystemRepository

    @Binds
    abstract fun bindNodeRepository(repository: NodeRepositoryImpl): NodeRepository

    @Binds
    @Singleton
    abstract fun bindAvatarRepository(repository: DefaultAvatarRepository): AvatarRepository

    @ExperimentalContracts
    @Singleton
    @Binds
    abstract fun bindSettingsRepository(repository: DefaultSettingsRepository): SettingsRepository

    @Binds
    abstract fun bindFavouritesRepository(repository: DefaultFavouritesRepository): FavouritesRepository

    @ExperimentalContracts
    @Singleton
    @Binds
    abstract fun bindAccountRepository(repository: DefaultAccountRepository): AccountRepository

    companion object {
        @ExperimentalContracts
        @Provides
        @IntoSet
        fun provideAccountRepositoryLogoutTask(repository: DefaultAccountRepository): LogoutTask =
            repository
    }

    @Binds
    abstract fun bindTimeSystemRepository(repository: DefaultTimeSystemRepository): TimeSystemRepository

    @Binds
    @Singleton
    abstract fun bindMediaPlayerRepository(repository: DefaultMediaPlayerRepository): MediaPlayerRepository

    @Binds
    abstract fun bindLoginRepository(repository: DefaultLoginRepository): LoginRepository

    @Binds
    abstract fun bindPhotosRepository(repository: DefaultPhotosRepository): PhotosRepository

    @Singleton
    @Binds
    abstract fun bindVerificationRepository(repository: DefaultVerificationRepository): VerificationRepository

    @Binds
    abstract fun bindBillingRepository(repository: DefaultBillingRepository): BillingRepository

    @Binds
    abstract fun bindChatParticipantsRepository(repository: DefaultChatParticipantsRepository): ChatParticipantsRepository

    @Binds
    abstract fun bindCallRepository(repository: CallRepositoryImpl): CallRepository

    @Binds
    abstract fun bindOutgoingCallRepository(repository: OutgoingCallRepositoryImpl): OutgoingCallRepository

    @ExperimentalContracts
    @Binds
    abstract fun bindQRCodeRepository(repository: DefaultQRCodeRepository): QRCodeRepository

    @Binds
    abstract fun bindClipboardRepository(repository: DefaultClipboardRepository): ClipboardRepository

    @Binds
    abstract fun bindAndroidBillingRepository(repository: DefaultBillingRepository): AndroidBillingRepository

    @Binds
    @Singleton
    abstract fun bindStreamingServerRepository(implementation: StreamingServerRepositoryImpl): StreamingServerRepository

    @Binds
    abstract fun bindViewTypeRepository(implementation: ViewTypeRepositoryImpl): ViewTypeRepository

    @Binds
    abstract fun bindFolderLinkRepository(implementation: FolderLinkRepositoryImpl): FolderLinkRepository

    @Binds
    abstract fun bindBusinessRepository(implementation: BusinessRepositoryImpl): BusinessRepository

    @Binds
    abstract fun bindShareRepository(implementation: ShareRepositoryImpl): ShareRepository

    @Binds
    abstract fun bindCancelTokenRepository(implementation: DefaultCancelTokenRepository): CancelTokenRepository

    @Binds
    abstract fun bindFileLinkRepository(implementation: FileLinkRepositoryImpl): FileLinkRepository

    @Binds
    abstract fun bindLinksRepository(implementation: LinksRepositoryImpl): LinksRepository

    @Binds
    @Singleton
    abstract fun bindPasscodeRepository(implementation: PasscodeRepositoryImpl): PasscodeRepository

    @Binds
    abstract fun bindRemotePreferencesRepository(implementation: RemotePreferencesRepositoryImpl): RemotePreferencesRepository

    @Binds
    @Singleton
    abstract fun bindPermissionRepository(implementation: PermissionRepositoryImpl): PermissionRepository

    @Binds
    abstract fun bindThumbnailPreviewRepository(implementation: ThumbnailPreviewRepositoryImpl): ThumbnailPreviewRepository

    @Binds
    abstract fun bindInAppUpdateRepository(implementation: InAppUpdateRepositoryImpl): InAppUpdateRepository


    @Binds
    abstract fun bindPdfRepository(implementation: PdfRepositoryImpl): PdfRepository

    @Singleton
    @Binds
    abstract fun providePerformanceReporterRepository(implementation: PerformanceReporterRepositoryImpl): PerformanceReporterRepository

    @Binds
    abstract fun bindSearchRepository(implementation: SearchRepositoryImpl): SearchRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(implementation: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindAdsRepository(implementation: AdsRepositoryImpl): AdsRepository

    @Binds
    abstract fun bindPsaRepository(implementation: PsaRepositoryImpl): PsaRepository

    @Binds
    abstract fun bindHttpConnectionRepository(implementation: HttpConnectionRepositoryImpl): HttpConnectionRepository

    @Binds
    abstract fun bindVideoRepository(implementation: VideoRepositoryImpl): VideoRepository

    @Binds
    abstract fun bindCacheRepository(implementation: CacheRepositoryImpl): CacheRepository

    @Binds
    abstract fun bindApiServerRepository(implementation: ApiServerRepositoryImpl): ApiServerRepository

    @Binds
    abstract fun bindVideoSectionRepository(implementation: VideoSectionRepositoryImpl): VideoSectionRepository

    @Binds
    abstract fun bindDocumentSectionRepository(implementation: DocumentSectionRepositoryImpl): DocumentSectionRepository

    @Binds
    @Singleton
    abstract fun bindRegexRepository(implementation: RegexRepositoryImpl): RegexRepository

    @Binds
    abstract fun bindChatMessageRepository(implementation: ChatMessageRepositoryImpl): ChatMessageRepository

    @Binds
    abstract fun bindChatNodeHistoryRepository(implementation: ChatNodeHistoryRepositoryImpl): ChatNodeHistoryRepository

    @Binds
    abstract fun bindGiphyRepository(implementation: DefaultGiphyRepository): GiphyRepository

    @Binds
    @Singleton
    abstract fun bindMediaRecorderRepository(implementation: MediaRecorderRepositoryImpl): MediaRecorderRepository

    @Binds
    abstract fun bindZipBrowserRepository(implementation: ZipBrowserRepositoryImpl): ZipBrowserRepository

    @Binds
    abstract fun bindZipArchiveRepository(implementation: ZipArchiveRepositoryImpl): ZipArchiveRepository

    @Binds
    abstract fun bindFingerprintRepository(implementation: FingerprintRepositoryImpl): FingerprintRepository

    @Binds
    @Singleton
    abstract fun bindBannerRepository(repository: BannerRepositoryImpl): BannerRepository

    @Binds
    @Singleton
    abstract fun bindDomainNameMigrationRepository(repository: DomainNameMigrationRepositoryImpl): DomainNameMigrationRepository

    @Binds
    @Singleton
    abstract fun bindInitializationRepository(implementation: InitializationRepositoryImpl): InitializationRepository

    @Binds
    @Singleton
    abstract fun bindAgeSignalRepository(implementation: AgeSignalRepositoryImpl): AgeSignalRepository

    @Binds
    @Singleton
    abstract fun bindMultiAccountRepository(implementation: MultiAccountRepositoryImpl): MultiAccountRepository

    @Binds
    @Singleton
    abstract fun bindFileServiceRepository(implementation: FileServiceRepositoryImpl): FileServiceRepository

    @Binds
    @Singleton
    abstract fun bindViewedLinksRepository(implementation: ViewedLinksRepositoryImpl): ViewedLinksRepository

    @Binds
    @Singleton
    abstract fun bindContinueWhereLeftOffRepository(
        implementation: DefaultContinueWhereLeftOffRepository,
    ): ContinueWhereLeftOffRepository

    @Binds
    @Singleton
    abstract fun bindRestoreCredentialRepository(
        implementation: RestoreCredentialRepositoryImpl,
    ): RestoreCredentialRepository

    @Binds
    @Singleton
    abstract fun bindRestoreMaterialRepository(
        implementation: RestoreMaterialRepositoryImpl,
    ): RestoreMaterialRepository

    @Binds
    @Singleton
    abstract fun bindRestoreOptInRepository(
        implementation: RestoreOptInRepositoryImpl,
    ): RestoreOptInRepository

    @Binds
    @Singleton
    abstract fun bindRestoreSecretRepository(
        implementation: RestoreSecretRepositoryImpl,
    ): RestoreSecretRepository

    @Binds
    abstract fun bindBackgroundWorkRunTimingRepository(
        implementation: DefaultBackgroundWorkRunTimingRepository,
    ): BackgroundWorkRunTimingRepository
}
