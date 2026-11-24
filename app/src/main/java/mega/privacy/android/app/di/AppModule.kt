package mega.privacy.android.app.di

import android.content.Context
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
import mega.privacy.android.app.BuildConfig
import mega.privacy.android.app.LegacyDatabaseMigrationImpl
import mega.privacy.android.app.MegaApplication
import mega.privacy.android.app.NativeLibraryLoader
import mega.privacy.android.app.activities.UpgradeAccountDeepLinkHandler
import mega.privacy.android.app.activities.navigation.WebViewDeepLinkHandler
import mega.privacy.android.app.appstate.global.event.CombinedEventQueueImpl
import mega.privacy.android.app.appstate.global.event.NavigationEventQueueReceiver
import mega.privacy.android.app.consent.ConsentDialogDestinations
import mega.privacy.android.app.deeplinks.DeepLinksDialogDestinations
import mega.privacy.android.app.globalmanagement.ChatApiListenerCoordinator
import mega.privacy.android.app.main.dialog.link.OpenLinkDialogDestinations
import mega.privacy.android.app.main.dialog.newfile.NewTextFileDialogDestinations
import mega.privacy.android.app.main.dialog.newfolder.NewFolderDialogDestinations
import mega.privacy.android.app.myAccount.navigation.MyAccountDeepLinkHandler
import mega.privacy.android.app.nav.MegaActivityResultContractImpl
import mega.privacy.android.app.nav.MegaNavigatorImpl
import mega.privacy.android.app.presentation.achievements.navigation.AchievementsNavItem
import mega.privacy.android.app.presentation.business.BusinessAccountExpiredDialogDestinations
import mega.privacy.android.app.presentation.business.BusinessGraceDialogDestinations
import mega.privacy.android.app.presentation.contact.link.dialog.ContactLinkDialogDestinations
import mega.privacy.android.app.presentation.contact.navigation.ContactsDeepLinkHandler
import mega.privacy.android.app.presentation.contact.navigation.ContactsNavItem
import mega.privacy.android.app.presentation.container.MegaAppContainerProvider
import mega.privacy.android.app.presentation.documentscanner.dialogs.DiscardScanWarningDialogDestinations
import mega.privacy.android.app.presentation.filelink.FileLinkDeepLinkHandler
import mega.privacy.android.app.presentation.fingerprintauth.SecurityUpgradeDialogDestinations
import mega.privacy.android.app.presentation.folderlink.FolderLinkDeepLinkHandler
import mega.privacy.android.app.presentation.imagepreview.ImageExternalContentHandler
import mega.privacy.android.app.presentation.login.LoginDeepLinkHandler
import mega.privacy.android.app.presentation.login.createaccount.AccountInvitationDeepLinkHandler
import mega.privacy.android.app.presentation.login.createaccount.CreateAccountDeepLinkHandler
import mega.privacy.android.app.presentation.login.logoutdialog.RemoteLogoutDialogDestinations
import mega.privacy.android.app.presentation.meeting.navigation.ForceAppUpdateDialogDestination
import mega.privacy.android.app.presentation.meeting.navigation.FreePlanParticipantsLimitDialogDestination
import mega.privacy.android.app.presentation.photos.albums.navigation.AlbumsDeepLinkHandler
import mega.privacy.android.app.presentation.purchase.PurchaseResultDialogDestinations
import mega.privacy.android.app.presentation.settings.SettingsDeepLinkHandler
import mega.privacy.android.app.presentation.settings.exportrecoverykey.ExportRecoveryKeyDeepLinkHandler
import mega.privacy.android.app.presentation.transfers.navigation.TransfersFeatureDestination
import mega.privacy.android.app.presentation.transfers.navigation.TransfersNavItem
import mega.privacy.android.app.presentation.twofactorauthentication.Enable2FADialogDestinations
import mega.privacy.android.app.presentation.whatsnew.WhatsNewDialogDestinations
import mega.privacy.android.app.sslverification.SSLAppDialogDestinations
import mega.privacy.android.core.sharedcomponents.container.AppContainerProvider
import mega.privacy.android.data.database.LegacyDatabaseMigration
import mega.privacy.android.data.filewrapper.FileWrapper
import mega.privacy.android.data.gateway.FileGateway
import mega.privacy.android.data.qualifier.MegaApi
import mega.privacy.android.data.qualifier.MegaApiFolder
import mega.privacy.android.data.qualifier.MegaApiOtherAccount
import mega.privacy.android.domain.usecase.account.MonitorAchievementsEnabledUseCase
import mega.privacy.android.domain.usecase.account.contactrequest.MonitorContactRequestsUseCase
import mega.privacy.android.domain.usecase.login.DisableChatApiUseCase
import mega.privacy.android.feature.chat.navigation.ChatDialogDestinations
import mega.privacy.android.navigation.MegaActivityResultContract
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.deeplinks.DeepLinkHandler
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler
import mega.privacy.android.navigation.contract.dialog.AppDialogDestinations
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogsEventQueue
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaChatApiAndroid
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal class AppModule {
    @MegaApi
    @Singleton
    @Provides
    fun provideMegaApi(
        @ApplicationContext context: Context,
        fileGateway: FileGateway,
    ): MegaApiAndroid {
        NativeLibraryLoader.awaitLoaded()
        FileWrapper.initializeFactory(fileGateway)
        val path = "${context.dataDir.path}/"
        val userAgent = "${BuildConfig.USER_AGENT} ${BuildConfig.ENVIRONMENT}".trim()
        return MegaApiAndroid(MegaApplication.APP_KEY, userAgent, path)
    }

    @MegaApiFolder
    @Singleton
    @Provides
    fun provideMegaApiFolder(@ApplicationContext context: Context): MegaApiAndroid {
        NativeLibraryLoader.awaitLoaded()
        val path = "${context.dataDir.path}/"
        return MegaApiAndroid(MegaApplication.APP_KEY, BuildConfig.USER_AGENT, path)
    }

    /**
     * Uses the base path of the [MegaApi] instance, because an SDK instance removes the cache of a
     * session only from the base path of that SDK instance.
     */
    @MegaApiOtherAccount
    @Singleton
    @Provides
    fun provideMegaApiOtherAccount(@ApplicationContext context: Context): MegaApiAndroid {
        NativeLibraryLoader.awaitLoaded()
        val userAgent = "${BuildConfig.USER_AGENT} ${BuildConfig.ENVIRONMENT}".trim()
        return MegaApiAndroid(MegaApplication.APP_KEY, userAgent, "${context.dataDir.path}/")
    }

    @Singleton
    @Provides
    fun provideMegaChatApi(@MegaApi megaApi: MegaApiAndroid): MegaChatApiAndroid {
        return MegaChatApiAndroid(megaApi)
    }

    @MegaApiOtherAccount
    @Singleton
    @Provides
    fun provideMegaChatApiOtherAccount(
        @MegaApiOtherAccount megaApi: MegaApiAndroid,
    ): MegaChatApiAndroid = MegaChatApiAndroid(megaApi)

    @Singleton
    @Provides
    internal fun provideAppNavigator(navigator: MegaNavigatorImpl): MegaNavigator = navigator

    @Singleton
    @Provides
    internal fun provideMegaActivityResultContract(
        impl: MegaActivityResultContractImpl,
    ): MegaActivityResultContract = impl

    @Singleton
    @Provides
    internal fun provideLegacyDatabaseMigration(databaseMigration: LegacyDatabaseMigrationImpl): LegacyDatabaseMigration =
        databaseMigration

    @Provides
    @ElementsIntoSet
    fun provideMainNavItems(): Set<@JvmSuppressWildcards MainNavItem> = emptySet<MainNavItem>()

    @Provides
    @IntoSet
    fun provideTransferFeatureDestinations(): FeatureDestination = TransfersFeatureDestination()

    @Provides
    @IntoSet
    fun provideTransfersNavItem(): MainNavItem = TransfersNavItem()

    @Provides
    @IntoSet
    fun provideContactsNavItem(
        monitorContactRequestsUseCase: MonitorContactRequestsUseCase,
    ): MainNavItem = ContactsNavItem(monitorContactRequestsUseCase)

    @Provides
    @IntoSet
    fun provideAchievementsNavItem(
        monitorAchievementsEnabledUseCase: MonitorAchievementsEnabledUseCase,
    ): MainNavItem = AchievementsNavItem(monitorAchievementsEnabledUseCase)

    @Provides
    @IntoSet
    fun provideFileLinkDeepLinkHandler(handler: FileLinkDeepLinkHandler): DeepLinkHandler = handler

    @Provides
    @IntoSet
    fun provideFolderLinkDeepLinkHandler(handler: FolderLinkDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideWebViewDeepLinkHandler(handler: WebViewDeepLinkHandler): DeepLinkHandler = handler

    @Provides
    fun provideOrderedDeepLinkHandlers(
        handlers: Set<@JvmSuppressWildcards DeepLinkHandler>,
    ): List<DeepLinkHandler> = handlers.sortedBy { it.priority }

    @Provides
    @IntoSet
    fun provideImageExternalContentHandler(
        handler: ImageExternalContentHandler,
    ): ExternalContentHandler = handler

    @Provides
    fun provideOrderedExternalContentHandlers(
        handlers: Set<@JvmSuppressWildcards ExternalContentHandler>,
    ): List<ExternalContentHandler> = handlers.sortedBy { it.priority }

    @Provides
    @ElementsIntoSet
    fun provideAppDialogDestinations(): Set<@JvmSuppressWildcards AppDialogDestinations> =
        setOf(
            SSLAppDialogDestinations,
            ConsentDialogDestinations,
            RemoteLogoutDialogDestinations,
            ContactLinkDialogDestinations,
            ChatDialogDestinations,
            DeepLinksDialogDestinations,
            PurchaseResultDialogDestinations,
            BusinessAccountExpiredDialogDestinations,
            BusinessGraceDialogDestinations,
            SecurityUpgradeDialogDestinations,
            FreePlanParticipantsLimitDialogDestination,
            ForceAppUpdateDialogDestination,
            Enable2FADialogDestinations,
            WhatsNewDialogDestinations,
            OpenLinkDialogDestinations,
            NewTextFileDialogDestinations,
            NewFolderDialogDestinations,
            DiscardScanWarningDialogDestinations,
        )

    @Provides
    fun provideDisableChatApiUseCase(
        chatApiListenerCoordinator: Lazy<ChatApiListenerCoordinator>,
    ): DisableChatApiUseCase =
        DisableChatApiUseCase { chatApiListenerCoordinator.get().unregister() }

    @Provides
    fun provideNavigationEventQueueReceiver(queue: CombinedEventQueueImpl): NavigationEventQueueReceiver =
        queue

    @Provides
    fun provideNavigationEventQueue(queue: CombinedEventQueueImpl): NavigationEventQueue = queue

    @Provides
    fun provideAppDialogEventQueue(queue: CombinedEventQueueImpl): AppDialogsEventQueue = queue

    @Provides
    fun provideAppContainerProvider(
        provider: MegaAppContainerProvider,
    ): AppContainerProvider = provider

    @Provides
    @IntoSet
    fun provideCreateAccountDeepLinkHandler(handler: CreateAccountDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideLoginDeepLinkHandler(handler: LoginDeepLinkHandler): DeepLinkHandler = handler

    @Provides
    @IntoSet
    fun provideSettingsDeepLinkHandler(handler: SettingsDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideExportRecoveryKeyDeepLinkHandler(handler: ExportRecoveryKeyDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideAccountInvitationDeepLinkHandler(handler: AccountInvitationDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideUpgradeAccountDeepLinkHandler(handler: UpgradeAccountDeepLinkHandler): DeepLinkHandler =
        handler

    @Provides
    @IntoSet
    fun provideContactsDeepLinkHandler(handler: ContactsDeepLinkHandler): DeepLinkHandler = handler

    @Provides
    @IntoSet
    fun provideMyAccountDeepLinkHandle(handler: MyAccountDeepLinkHandler): DeepLinkHandler = handler

    @Provides
    @IntoSet
    fun provideAlbumsDeepLinkHandle(handler: AlbumsDeepLinkHandler): DeepLinkHandler = handler
}
