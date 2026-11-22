package mega.privacy.android.domain.di

import dagger.Module
import dagger.Provides
import dagger.hilt.migration.DisableInstallInCheck
import dagger.multibindings.IntoSet
import mega.privacy.android.domain.usecase.logout.ClearBackgroundWorkRunTimingLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearContinueWhereLeftOffDataLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearPasscodeDataLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearPersistedFeatureFlagsLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearPlaybackDataLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearRestoreDataLogoutTask
import mega.privacy.android.domain.usecase.logout.ClearViewedLinksLogoutTask
import mega.privacy.android.domain.usecase.logout.LogoutTask
import mega.privacy.android.domain.usecase.logout.RemoveRegisteredAccountLogoutTask
import mega.privacy.android.domain.usecase.logout.ResetHomeWidgetConfigurationsLogoutTask

@Module
@DisableInstallInCheck
internal abstract class InternalLogoutModule {
    companion object {
        @Provides
        @IntoSet
        fun provideClearPasscodeDataLogoutTask(task: ClearPasscodeDataLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearPlaybackDataLogoutTask(task: ClearPlaybackDataLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearContinueWhereLeftOffDataLogoutTask(task: ClearContinueWhereLeftOffDataLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideResetHomeWidgetConfigurationsLogoutTask(task: ResetHomeWidgetConfigurationsLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearViewedLinksLogoutTask(task: ClearViewedLinksLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearPersistedFeatureFlagsLogoutTask(task: ClearPersistedFeatureFlagsLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearRestoreDataLogoutTask(task: ClearRestoreDataLogoutTask): LogoutTask =
            task

        @Provides
        @IntoSet
        fun provideClearBackgroundWorkRunTimingLogoutTask(
            task: ClearBackgroundWorkRunTimingLogoutTask,
        ): LogoutTask = task

        @Provides
        @IntoSet
        fun provideRemoveRegisteredAccountLogoutTask(
            task: RemoveRegisteredAccountLogoutTask,
        ): LogoutTask = task
    }
}
