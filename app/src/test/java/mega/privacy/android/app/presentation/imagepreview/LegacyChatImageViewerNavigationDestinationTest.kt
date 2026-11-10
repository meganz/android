package mega.privacy.android.app.presentation.imagepreview

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.internal.GeneratedComponent
import dagger.hilt.internal.GeneratedComponentManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.components.largebundle.LargeBundleHolder
import mega.privacy.android.app.components.largebundle.LargeBundleHolderEntryPoint
import mega.privacy.android.app.components.largebundle.largeBundleHolder
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.FETCHER_PARAMS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_NODE_FETCHER_SOURCE
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.IMAGE_PREVIEW_MENU_OPTIONS
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewViewModel.Companion.PARAMS_CURRENT_IMAGE_NODE_ID_VALUE
import mega.privacy.android.app.presentation.imagepreview.fetcher.ChatImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.domain.repository.FileSystemRepository
import mega.privacy.android.navigation.contract.transparent.TransparentMetadata
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = LegacyChatImageViewerNavigationDestinationTest.TestApplication::class)
class LegacyChatImageViewerNavigationDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val removeDestination = mock<() -> Unit>()

    private val underTest: (NavKey) -> NavEntry<NavKey> = entryProvider {
        legacyChatImageViewerScreen(removeDestination = removeDestination)
    }

    private val key = LegacyChatImageViewerNavKey(
        chatId = CHAT_ID,
        nodeHandle = NODE_HANDLE,
        messageIds = MESSAGE_IDS,
    )

    @Test
    fun `test that legacyChatImageViewerScreen is transparent when registered`() {
        assertThat(underTest(key).metadata).containsKey(TransparentMetadata.KEY)
    }

    @Test
    fun `test that legacyChatImageViewerScreen opens the chat images on the tapped image`() {
        setContent()

        val intent = nextStartedActivity()
        assertThat(intent.component?.className).isEqualTo(ImagePreviewActivity::class.java.name)
        assertThat(intent.getSerializableExtra(IMAGE_NODE_FETCHER_SOURCE))
            .isEqualTo(ImagePreviewFetcherSource.CHAT)
        assertThat(intent.getSerializableExtra(IMAGE_PREVIEW_MENU_OPTIONS))
            .isEqualTo(ImagePreviewMenuSource.CHAT)
        assertThat(intent.getLongExtra(PARAMS_CURRENT_IMAGE_NODE_ID_VALUE, -1L))
            .isEqualTo(NODE_HANDLE)
    }

    @Test
    fun `test that legacyChatImageViewerScreen gives the chat and its messages to the viewer`() =
        runTest {
            setContent()

            val context = ApplicationProvider.getApplicationContext<Application>()
            val paramsKey = requireNotNull(nextStartedActivity().getStringExtra(FETCHER_PARAMS))
            val params = requireNotNull(context.largeBundleHolder.get(paramsKey))
            assertThat(params.getLong(ChatImageNodeFetcher.CHAT_ROOM_ID)).isEqualTo(CHAT_ID)
            assertThat(params.getLongArray(ChatImageNodeFetcher.MESSAGE_IDS)?.toList())
                .isEqualTo(MESSAGE_IDS)
    }

    @Test
    fun `test that legacyChatImageViewerScreen removes itself after it opens the viewer`() {
        setContent()

        verify(removeDestination).invoke()
    }

    private fun setContent() {
        val entry = underTest(key)
        composeTestRule.setContent { entry.Content() }
        composeTestRule.waitForIdle()
    }

    private fun nextStartedActivity(): Intent = requireNotNull(
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
    )

    /**
     * Gives the image viewer intent a [LargeBundleHolder] without the Hilt graph of the app,
     * because the unit tests of the app do not generate Hilt test components.
     */
    @Suppress("DEPRECATION")
    class TestApplication : Application(), GeneratedComponentManager<Any> {
        private val component = object : GeneratedComponent, LargeBundleHolderEntryPoint {
            override val largeBundleHolder = LargeBundleHolder(
                fileSystemRepository = mock<FileSystemRepository>(),
                ioDispatcher = Dispatchers.Unconfined,
                appScope = CoroutineScope(Dispatchers.Unconfined),
            )
        }

        override fun generatedComponent(): Any = component
    }

    private companion object {
        const val CHAT_ID = 20L
        const val NODE_HANDLE = 10L
        val MESSAGE_IDS = listOf(30L, 31L, 32L)
    }
}
