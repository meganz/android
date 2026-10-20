package mega.privacy.android.app.presentation.meeting.chat

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.utils.Constants
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource

class ChatSessionRequirementTest {

    @Test
    fun `test that isChatSessionRequired returns false when action is open chat link`() {
        assertThat(isChatSessionRequired(Constants.ACTION_OPEN_CHAT_LINK)).isFalse()
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
        strings = [
            Constants.ACTION_CHAT_SHOW_MESSAGES,
            Constants.ACTION_JOIN_OPEN_CHAT_LINK,
        ]
    )
    fun `test that isChatSessionRequired returns true when action is not open chat link`(
        action: String?,
    ) {
        assertThat(isChatSessionRequired(action)).isTrue()
    }
}
