package mega.privacy.android.feature.chat.files.view

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.chat.files.model.ForwardMessagesResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import mega.privacy.android.shared.resources.R as sharedR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ForwardMessagesResultTextTest {

    private val resources: Resources =
        ApplicationProvider.getApplicationContext<android.content.Context>().resources

    @Test
    fun `test that forwardMessagesResultText reports the forwarded messages when all succeed`() {
        assertThat(
            forwardMessagesResultText(resources, ForwardMessagesResult.AllSucceeded(1L, 2))
        ).isEqualTo(
            resources.getQuantityString(sharedR.plurals.messages_forwarded_success_plural, 2)
        )
    }

    @Test
    fun `test that forwardMessagesResultText reports unavailable content when none is available`() {
        assertThat(
            forwardMessagesResultText(resources, ForwardMessagesResult.AllNotAvailable(3))
        ).isEqualTo(
            resources.getQuantityString(sharedR.plurals.messages_forwarded_error_not_available, 3)
        )
    }

    @Test
    fun `test that forwardMessagesResultText reports unavailable content when some is not available`() {
        assertThat(
            forwardMessagesResultText(resources, ForwardMessagesResult.SomeNotAvailable(null, 1))
        ).isEqualTo(
            resources.getQuantityString(sharedR.plurals.messages_forwarded_error_not_available, 1)
        )
    }

    @Test
    fun `test that forwardMessagesResultText reports every message when all fail`() {
        assertThat(
            forwardMessagesResultText(resources, ForwardMessagesResult.AllFailed(4))
        ).isEqualTo(
            resources.getQuantityString(sharedR.plurals.messages_forwarded_partial_error, 4, 4)
        )
    }

    @Test
    fun `test that forwardMessagesResultText reports the failed messages when some fail`() {
        assertThat(
            forwardMessagesResultText(resources, ForwardMessagesResult.SomeFailed(1L, 1))
        ).isEqualTo(
            resources.getQuantityString(sharedR.plurals.messages_forwarded_partial_error, 1, 1)
        )
    }

    @Test
    fun `test that receivingChatId is the chat of a result that has one`() {
        assertThat(ForwardMessagesResult.AllSucceeded(5L, 1).receivingChatId).isEqualTo(5L)
        assertThat(ForwardMessagesResult.SomeNotAvailable(6L, 1).receivingChatId).isEqualTo(6L)
        assertThat(ForwardMessagesResult.SomeFailed(7L, 1).receivingChatId).isEqualTo(7L)
    }

    @Test
    fun `test that receivingChatId is null when no message was forwarded`() {
        assertThat(ForwardMessagesResult.AllNotAvailable(1).receivingChatId).isNull()
        assertThat(ForwardMessagesResult.AllFailed(1).receivingChatId).isNull()
    }
}
