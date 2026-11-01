package mega.privacy.android.core.nodecomponents.action

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.UnknownFileTypeInfo
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(AndroidJUnit4::class)
class BaseHandleNodeActionTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun `test that openOtherFile shows the unable to open file message when applyNodeContentUri throws`() {
        val messages = mutableListOf<String>()

        openOtherFile(
            onOpenZipBrowser = { _, _, _ -> },
            file = File("content://com.android.externalstorage.documents/tree/primary%3AFolder/file.apk"),
            typedFileNode = null,
            isOpenWith = false,
            fileTypeInfo = UnknownFileTypeInfo(
                mimeType = "application/vnd.android.package-archive",
                extension = "apk",
            ),
            context = context,
            showSnackbar = { messages.add(it) },
            applyNodeContentUri = { _, _, _, _ ->
                throw IllegalArgumentException("Failed to find configured root")
            },
        )

        assertThat(messages)
            .containsExactly(context.getString(sharedR.string.unable_to_open_selected_file_message))
        assertThat(shadowOf(context as Application).nextStartedActivity).isNull()
    }

    @Test
    fun `test that openOtherFile shows the intent not available message when startActivity throws`() {
        val messages = mutableListOf<String>()
        val activityContext = mock<Context> {
            on { startActivity(any()) } doThrow ActivityNotFoundException()
            on { getString(sharedR.string.intent_not_available) } doReturn "intent not available"
        }

        openOtherFile(
            onOpenZipBrowser = { _, _, _ -> },
            file = File("/data/user/0/mega/cache/file.apk"),
            typedFileNode = null,
            isOpenWith = false,
            fileTypeInfo = UnknownFileTypeInfo(
                mimeType = "application/vnd.android.package-archive",
                extension = "apk",
            ),
            context = activityContext,
            showSnackbar = { messages.add(it) },
            applyNodeContentUri = { _, _, _, _ -> },
        )

        assertThat(messages).containsExactly("intent not available")
    }

    @Test
    fun `test that openOtherFile starts the activity when applyNodeContentUri succeeds`() {
        val messages = mutableListOf<String>()
        val activityContext = mock<Context>()

        openOtherFile(
            onOpenZipBrowser = { _, _, _ -> },
            file = File("/data/user/0/mega/cache/file.apk"),
            typedFileNode = null,
            isOpenWith = false,
            fileTypeInfo = UnknownFileTypeInfo(
                mimeType = "application/vnd.android.package-archive",
                extension = "apk",
            ),
            context = activityContext,
            showSnackbar = { messages.add(it) },
            applyNodeContentUri = { _, _, _, _ -> },
        )

        assertThat(messages).isEmpty()
        verify(activityContext).startActivity(any())
    }
}
