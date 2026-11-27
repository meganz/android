package mega.privacy.android.feature.sync.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.domain.usecase.backup.GetLocalSyncOrBackupUriPathUseCase
import mega.privacy.android.domain.usecase.logout.LogoutTask
import mega.privacy.android.domain.usecase.sync.ConsumeSelectedSyncFolderUseCase
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import mega.privacy.android.domain.usecase.sync.PauseSyncByNodeUseCase
import mega.privacy.android.domain.usecase.sync.ResumeSyncByNodeUseCase
import mega.privacy.android.domain.usecase.sync.StopBackupUseCase
import mega.privacy.android.domain.usecase.sync.StopSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.logout.ClearSyncSolvedIssuesLogoutTask
import mega.privacy.android.feature.sync.domain.usecase.progress.StartSyncProgressMonitoringUseCase
import mega.privacy.android.feature.sync.domain.usecase.progress.StartSyncProgressMonitoringUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.GetLocalSyncOrBackupUriPathUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.GetSyncByRootNodeUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncsUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.MonitorSyncsUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseResumeSyncsBasedOnBatteryAndWiFiUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseResumeSyncsBasedOnBatteryAndWiFiUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.PauseSyncByNodeUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.ResumeSyncByNodeUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.StopBackupUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.StopSyncUseCaseImpl
import mega.privacy.android.feature.sync.domain.usecase.sync.option.ConsumeSelectedSyncFolderUseCaseImpl
import mega.privacy.android.feature.sync.initialisation.ResumeSyncsAfterStorageStateEventInitialiser
import mega.privacy.android.navigation.contract.initialisation.initialisers.PostLoginInitialiser
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface SyncDomainModule {

    /**
     * Binds the [MonitorSyncsUseCase] to the [MonitorSyncsUseCaseImpl]
     *
     */
    @Binds
    @Singleton
    fun bindMonitorSyncsUseCase(impl: MonitorSyncsUseCaseImpl): MonitorSyncsUseCase

    @Binds
    fun bindPauseResumeSyncsBasedOnBatteryAndWiFiUseCase(impl: PauseResumeSyncsBasedOnBatteryAndWiFiUseCaseImpl): PauseResumeSyncsBasedOnBatteryAndWiFiUseCase

    @Binds
    fun bindGetLocalSyncOrBackupUriPathUseCase(impl: GetLocalSyncOrBackupUriPathUseCaseImpl): GetLocalSyncOrBackupUriPathUseCase

    @Binds
    fun bindStartSyncProgressMonitoringUseCase(impl: StartSyncProgressMonitoringUseCaseImpl): StartSyncProgressMonitoringUseCase

    @Binds
    fun bindGetSyncByRootNodeUseCase(impl: GetSyncByRootNodeUseCaseImpl): GetSyncByRootNodeUseCase

    @Binds
    fun bindPauseSyncByNodeUseCase(impl: PauseSyncByNodeUseCaseImpl): PauseSyncByNodeUseCase

    @Binds
    fun bindResumeSyncByNodeUseCase(impl: ResumeSyncByNodeUseCaseImpl): ResumeSyncByNodeUseCase

    @Binds
    fun bindStopSyncUseCase(impl: StopSyncUseCaseImpl): StopSyncUseCase

    @Binds
    fun bindStopBackupUseCase(impl: StopBackupUseCaseImpl): StopBackupUseCase

    @Binds
    fun bindConsumeSelectedSyncFolderUseCase(impl: ConsumeSelectedSyncFolderUseCaseImpl): ConsumeSelectedSyncFolderUseCase

    companion object {
        @Provides
        @IntoSet
        fun provideClearSyncSolvedIssuesLogoutTask(task: ClearSyncSolvedIssuesLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideResumeSyncsAfterStorageStateEventInitialiser(
            initialiser: ResumeSyncsAfterStorageStateEventInitialiser,
        ): PostLoginInitialiser = initialiser
    }
}
