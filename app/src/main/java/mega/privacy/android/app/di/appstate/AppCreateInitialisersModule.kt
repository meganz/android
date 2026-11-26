package mega.privacy.android.app.di.appstate

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.app.appstate.global.initialisation.appcreate.AnalyticsInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.ApiServerInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.BackgroundWorkLatenessAnalyticsInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CallAudioInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CallObserverInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CameraUploadsWorkerNotificationInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.ChatApiInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.ClearImageMemoryCacheOnLogoutInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CloudDriveDocumentProviderInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CoilImageLoaderInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.CrashReportingInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.EmojiInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.FcmTopicInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.FolderApiSetupInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.GreeterInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.LoggingInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.MiscFlagsInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.NetworkStateInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.NotificationChannelsInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.PasscodeInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.PendingLogoutCleanupInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.RemoteConfigInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SdkBootInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SdkSetupInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SessionCheckState
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SessionCheckStateInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.StaticContextInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SyncMonitorInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SyncProgressMonitoringInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.SystemCallIntegrationInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.ThemeInitialiser
import mega.privacy.android.app.appstate.global.initialisation.appcreate.ZipCacheCleanupInitialiser
import mega.privacy.android.app.appstate.global.lifecycle.AppLifecycleInitialiser
import mega.privacy.android.navigation.contract.initialisation.AsyncAppCreateInitialiser
import mega.privacy.android.navigation.contract.initialisation.CriticalAsyncAppCreateInitialiser
import mega.privacy.android.navigation.contract.initialisation.SynchronousAppCreateInitialiser

/**
 * Provides the app-create initialisers as a single explicitly ordered list.
 *
 * Ordering is part of the boot contract: critical units run synchronously in this order, so any
 * addition or reordering must be deliberate and reviewed.
 */
@Module
@InstallIn(SingletonComponent::class)
internal class AppCreateInitialisersModule {

    /**
     * The critical SDK boot phase, run sequentially in this order: the native library must be
     * loaded and the loggers attached before any SDK instance exists, and the folder API mirrors
     * configuration from the already configured core instance.
     */
    @Provides
    fun provideCriticalAsyncAppCreateInitialisers(
        sdkBootInitialiser: SdkBootInitialiser,
        sdkSetupInitialiser: SdkSetupInitialiser,
        folderApiSetupInitialiser: FolderApiSetupInitialiser,
        callObserverInitialiser: CallObserverInitialiser,
        systemCallIntegrationInitialiser: SystemCallIntegrationInitialiser,
        callAudioInitialiser: CallAudioInitialiser,
        chatApiInitialiser: ChatApiInitialiser,
        pendingLogoutCleanupInitialiser: PendingLogoutCleanupInitialiser,
    ): List<@JvmSuppressWildcards CriticalAsyncAppCreateInitialiser> = listOf(
        sdkBootInitialiser,
        sdkSetupInitialiser,
        folderApiSetupInitialiser,
        callObserverInitialiser,
        systemCallIntegrationInitialiser,
        callAudioInitialiser,
        chatApiInitialiser,
        pendingLogoutCleanupInitialiser,
    )

    @Provides
    fun provideAppCreateInitialisers(
        miscFlagsInitialiser: MiscFlagsInitialiser,
        apiServerInitialiser: ApiServerInitialiser,
        greeterInitialiser: GreeterInitialiser,
        networkStateInitialiser: NetworkStateInitialiser,
        fcmTopicInitialiser: FcmTopicInitialiser,
        emojiInitialiser: EmojiInitialiser,
        remoteConfigInitialiser: RemoteConfigInitialiser,
        cameraUploadsWorkerNotificationInitialiser: CameraUploadsWorkerNotificationInitialiser,
        syncMonitorInitialiser: SyncMonitorInitialiser,
        syncProgressMonitoringInitialiser: SyncProgressMonitoringInitialiser,
        cloudDriveDocumentProviderInitialiser: CloudDriveDocumentProviderInitialiser,
        sessionCheckStateInitialiser: SessionCheckStateInitialiser,
        zipCacheCleanupInitialiser: ZipCacheCleanupInitialiser,
        clearImageMemoryCacheOnLogoutInitialiser: ClearImageMemoryCacheOnLogoutInitialiser,
        backgroundWorkLatenessAnalyticsInitialiser: BackgroundWorkLatenessAnalyticsInitialiser,
    ): Set<@JvmSuppressWildcards AsyncAppCreateInitialiser> = setOf(
        miscFlagsInitialiser,
        apiServerInitialiser,
        greeterInitialiser,
        fcmTopicInitialiser,
        networkStateInitialiser,
        emojiInitialiser,
        remoteConfigInitialiser,
        cameraUploadsWorkerNotificationInitialiser,
        syncMonitorInitialiser,
        syncProgressMonitoringInitialiser,
        cloudDriveDocumentProviderInitialiser,
        sessionCheckStateInitialiser,
        zipCacheCleanupInitialiser,
        clearImageMemoryCacheOnLogoutInitialiser,
        backgroundWorkLatenessAnalyticsInitialiser,
    )

    @Provides
    fun provideSessionCheckState(
        initialiser: SessionCheckStateInitialiser,
    ): SessionCheckState = initialiser

    @Provides
    fun provideSyncAppCreateInitialisers(
        loggingInitialiser: LoggingInitialiser,
        crashReportingInitialiser: CrashReportingInitialiser,
        themeInitialiser: ThemeInitialiser,
        coilImageLoaderInitialiser: CoilImageLoaderInitialiser,
        staticContextInitialiser: StaticContextInitialiser,
        analyticsInitialiser: AnalyticsInitialiser,
        passcodeInitialiser: PasscodeInitialiser,
        notificationChannelsInitialiser: NotificationChannelsInitialiser,
        appLifecycleInitialiser: AppLifecycleInitialiser,
    ): List<@JvmSuppressWildcards SynchronousAppCreateInitialiser> = listOf(
        loggingInitialiser,
        crashReportingInitialiser,
        themeInitialiser,
        coilImageLoaderInitialiser,
        staticContextInitialiser,
        analyticsInitialiser,
        passcodeInitialiser,
        notificationChannelsInitialiser,
        appLifecycleInitialiser,
    )
}
