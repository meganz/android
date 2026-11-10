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
import mega.privacy.android.app.main.megachat.NodeAttachmentHistoryActivity
import mega.privacy.android.app.mediaplayer.Nav3AudioPlayerRouteLauncher
import mega.privacy.android.app.presentation.chat.sharedfiles.SharedFilesComposeActivity
import mega.privacy.android.app.presentation.settings.compose.navigation.SettingsNavigatorImpl
import mega.privacy.android.app.presentation.videoplayer.Nav3VideoPlayerRouteLauncher
import mega.privacy.android.core.nodecomponents.mapper.NodeContentUriIntentMapper
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileTypeInfoUseCase
import mega.privacy.android.navigation.contract.queue.NavigationEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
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
class MegaNavigatorImplChatSharedFilesTest {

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
    fun `test that openChatSharedFiles launches the Compose host when ChatSharedFilesCompose is enabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ChatSharedFilesCompose))
                .thenReturn(true)
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openChatSharedFiles(activity, CHAT_ID)
            advanceUntilIdle()

            val intent = nextStartedIntent()
            assertThat(intent.component)
                .isEqualTo(ComponentName(activity, SharedFilesComposeActivity::class.java))
            assertThat(intent.getLongExtra(CHAT_ID_EXTRA, -1L)).isEqualTo(CHAT_ID)
            verify(navigationQueue, never()).emit(any<NavKey>(), any(), any())
        }

    @Test
    fun `test that openChatSharedFiles launches the legacy activity when ChatSharedFilesCompose is disabled`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ChatSharedFilesCompose))
                .thenReturn(false)
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openChatSharedFiles(activity, CHAT_ID)
            advanceUntilIdle()

            val intent = nextStartedIntent()
            assertThat(intent.component)
                .isEqualTo(ComponentName(activity, NodeAttachmentHistoryActivity::class.java))
            assertThat(intent.getLongExtra(CHAT_ID_EXTRA, -1L)).isEqualTo(CHAT_ID)
            verify(navigationQueue, never()).emit(any<NavKey>(), any(), any())
        }

    @Test
    fun `test that openChatSharedFiles launches the legacy activity when the flag read fails`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.ChatSharedFilesCompose))
                .thenThrow(RuntimeException())
            val navigator = createNavigator(UnconfinedTestDispatcher(testScheduler))

            navigator.openChatSharedFiles(activity, CHAT_ID)
            advanceUntilIdle()

            assertThat(nextStartedIntent().component)
                .isEqualTo(ComponentName(activity, NodeAttachmentHistoryActivity::class.java))
        }

    private companion object {
        const val CHAT_ID = 123L
        const val CHAT_ID_EXTRA = "chatId"
    }
}
