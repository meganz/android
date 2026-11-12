package mega.privacy.android.app.nav

import android.app.Activity
import android.content.ComponentName
import androidx.navigation3.runtime.NavKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.globalmanagement.ActivityLifecycleHandler
import mega.privacy.android.app.mediaplayer.Nav3AudioPlayerRouteLauncher
import mega.privacy.android.app.presentation.meeting.managechathistory.view.screen.ManageChatHistoryActivity
import mega.privacy.android.app.presentation.meeting.managechathistory.view.screen.ManageChatHistoryComposeActivity
import mega.privacy.android.app.presentation.settings.compose.navigation.SettingsNavigatorImpl
import mega.privacy.android.app.presentation.videoplayer.Nav3VideoPlayerRouteLauncher
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.destination.ChatNavKey
import nz.mega.sdk.MegaChatApiJava
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class MegaNavigatorImplManageChatHistoryTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val navigationQueue = mock<NavigationEventQueue>()

    private fun createNavigator(dispatcher: CoroutineDispatcher) = MegaNavigatorImpl(
        applicationScope = CoroutineScope(dispatcher),
        nodeContentUriIntentMapper = mock<NodeContentUriIntentMapper>(),
        getFileTypeInfoUseCase = mock<GetFileTypeInfoUseCase>(),
        getFileTypeInfoByNameUseCase = mock<GetFileTypeInfoByNameUseCase>(),
        settingsNavigator = mock<SettingsNavigatorImpl>(),
        getDomainNameUseCase = mock<GetDomainNameUseCase>(),
        mediaPlayerIntentMapper = mock<MediaPlayerIntentMapper>(),
        nav3VideoPlayerRouteLauncher = mock<Nav3VideoPlayerRouteLauncher>(),
        nav3AudioPlayerRouteLauncher = mock<Nav3AudioPlayerRouteLauncher>(),
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        navigationQueue = navigationQueue,
        activityLifecycleHandler = mock<ActivityLifecycleHandler>(),
        snackbarEventQueue = mock<SnackbarEventQueue>(),
        mainDispatcher = dispatcher,
    )

    private val activity: Activity =
        Robolectric.buildActivity(Activity::class.java).create().get()

    private fun nextStartedIntent() = shadowOf(activity).nextStartedActivity

    @Test
    fun `test that openManageChatHistoryActivity launches the Compose host when CustomisableBottomNavigation is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(true)
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openManageChatHistoryActivity(activity, CHAT_ID, EMAIL)
            advanceUntilIdle()

            val intent = nextStartedIntent()
            assertThat(intent.component)
                .isEqualTo(ComponentName(activity, ManageChatHistoryComposeActivity::class.java))
            assertThat(
                intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, MegaChatApiJava.MEGACHAT_INVALID_HANDLE)
            ).isEqualTo(CHAT_ID)
            assertThat(intent.getStringExtra(Constants.EMAIL)).isEqualTo(EMAIL)
            verify(navigationQueue, never()).emit(any<NavKey>(), any(), any())
        }

    @Test
    fun `test that openManageChatHistoryActivity launches the legacy activity when CustomisableBottomNavigation is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenReturn(false)
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openManageChatHistoryActivity(activity, CHAT_ID, EMAIL)
            advanceUntilIdle()

            val intent = nextStartedIntent()
            assertThat(intent.component)
                .isEqualTo(ComponentName(activity, ManageChatHistoryActivity::class.java))
            assertThat(
                intent.getLongExtra(ChatNavKey.LEGACY_CHAT_ID, MegaChatApiJava.MEGACHAT_INVALID_HANDLE)
            ).isEqualTo(CHAT_ID)
            assertThat(intent.getStringExtra(Constants.EMAIL)).isEqualTo(EMAIL)
            verify(navigationQueue, never()).emit(any<NavKey>(), any(), any())
        }

    @Test
    fun `test that openManageChatHistoryActivity launches the legacy activity when the flag read fails`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.CustomisableBottomNavigation))
                .thenThrow(RuntimeException())
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openManageChatHistoryActivity(activity, CHAT_ID, null)
            advanceUntilIdle()

            assertThat(nextStartedIntent().component)
                .isEqualTo(ComponentName(activity, ManageChatHistoryActivity::class.java))
        }

    private companion object {
        const val CHAT_ID = 123L
        const val EMAIL = "contact@mega.co.nz"
    }
}
