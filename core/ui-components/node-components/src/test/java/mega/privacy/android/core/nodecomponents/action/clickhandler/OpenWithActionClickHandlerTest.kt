package mega.privacy.android.core.nodecomponents.action.clickhandler

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.util.AndroidRuntimeException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.OpenWithMenuAction
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.ZipFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.file.GetFileUriUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerStartUseCase
import mega.privacy.android.domain.usecase.node.GetNodePreviewFileUseCase
import mega.privacy.android.domain.usecase.streaming.GetStreamingUriStringForNode
import mega.privacy.android.shared.resources.R as sharedResR
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.robolectric.Shadows.shadowOf
import java.io.File
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OpenWithActionClickHandlerTest {

    private val targetContext: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * A context whose activity launch is cancelled by the system after the intent was resolved,
     * as some OEM intent interceptors do.
     */
    private val cancellingContext = object : ContextWrapper(targetContext) {
        override fun startActivity(intent: Intent?) {
            throw AndroidRuntimeException("Activity could not be started for $intent")
        }
    }

    private val getFileUriUseCase = mock<GetFileUriUseCase>()
    private val getNodePreviewFileUseCase = mock<GetNodePreviewFileUseCase>()
    private val httpServerStartUseCase = mock<MegaApiHttpServerStartUseCase>()
    private val httpServerIsRunningUseCase = mock<MegaApiHttpServerIsRunningUseCase>()
    private val getStreamingUriStringForNode = mock<GetStreamingUriStringForNode>()

    private val underTest = OpenWithActionClickHandler(
        getFileUriUseCase = getFileUriUseCase,
        getNodePreviewFileUseCase = getNodePreviewFileUseCase,
        httpServerStartUseCase = httpServerStartUseCase,
        httpServerIsRunningUseCase = httpServerIsRunningUseCase,
        getStreamingUriStringForNode = getStreamingUriStringForNode,
    )

    @Before
    fun setUp() {
        getFileUriUseCase.stub {
            onBlocking { invoke(any(), any()) } doReturn
                    "content://mega.privacy.android.app.providers.fileprovider/cache/file"
        }
        getNodePreviewFileUseCase.stub {
            onBlocking { invoke(any()) } doReturn File("file")
        }
    }

    @Test
    fun `test that handle shows an error when the system cancels opening a not streamable file`() =
        runTest(UnconfinedTestDispatcher()) {
            val fileType = ZipFileTypeInfo(mimeType = "application/zip", extension = "zip")
            registerViewerFor(fileType.mimeType)
            val messages = mutableListOf<String>()

            underTest.handle(
                action = mock<OpenWithMenuAction>(),
                node = fileNode(fileType),
                provider = provider(this, messages),
            )

            assertThat(messages)
                .containsExactly(targetContext.getString(sharedResR.string.intent_not_available))
        }

    @Test
    fun `test that handle shows an error when the system cancels opening an audio or video file`() =
        runTest(UnconfinedTestDispatcher()) {
            val fileType = VideoFileTypeInfo(
                mimeType = "video/mp4",
                extension = "mp4",
                duration = 10.seconds,
            )
            registerViewerFor(fileType.mimeType)
            val messages = mutableListOf<String>()

            underTest.handle(
                action = mock<OpenWithMenuAction>(),
                node = fileNode(fileType),
                provider = provider(this, messages),
            )

            assertThat(messages)
                .containsExactly(targetContext.getString(sharedResR.string.intent_not_available_file))
        }

    private fun registerViewerFor(mimeType: String) {
        val viewer = ComponentName("com.example.viewer", "com.example.viewer.ViewerActivity")
        with(shadowOf(targetContext.packageManager)) {
            addActivityIfNotPresent(viewer)
            addIntentFilterForActivity(
                viewer,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addDataType(mimeType)
                },
            )
        }
    }

    private fun fileNode(fileType: FileTypeInfo) = mock<TypedFileNode> {
        on { type } doReturn fileType
    }

    private fun provider(
        scope: CoroutineScope,
        messages: MutableList<String>,
    ) = mock<SingleNodeActionProvider> {
        on { context } doReturn cancellingContext
        on { coroutineScope } doReturn scope
        on { postMessage } doReturn { message: String -> messages.add(message) }
        on { viewModel } doReturn mock()
    }
}
