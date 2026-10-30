package mega.privacy.android.app.utils

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.R
import nz.mega.sdk.MegaChatRoom
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MeetingUtilTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `test that getAppropriateStringForCallEnded shows only the hours when the call lasted whole hours`() {
        assertThat(callEndedText(durationSeconds = 2 * HOUR)).isEqualTo(
            expected(hoursText(2))
        )
    }

    @Test
    fun `test that getAppropriateStringForCallEnded shows only the minutes when the call lasted whole minutes`() {
        assertThat(callEndedText(durationSeconds = 5 * MINUTE)).isEqualTo(
            expected(minutesText(5))
        )
    }

    @Test
    fun `test that getAppropriateStringForCallEnded separates the hours and the seconds when the minutes are zero`() {
        assertThat(callEndedText(durationSeconds = HOUR + 4)).isEqualTo(
            expected(hoursText(1) + ", " + secondsText(4))
        )
    }

    @Test
    fun `test that getAppropriateStringForCallEnded shows hours minutes and seconds when the call has all parts`() {
        assertThat(callEndedText(durationSeconds = HOUR + 2 * MINUTE + 3)).isEqualTo(
            expected(hoursText(1) + ", " + minutesText(2) + ", " + secondsText(3))
        )
    }

    @Test
    fun `test that getAppropriateStringForCallEnded shows zero seconds when a one to one call has no duration`() {
        assertThat(callEndedText(durationSeconds = 0)).isEqualTo(
            expected(secondsText(0))
        )
    }

    @Test
    fun `test that getAppropriateStringForCallEnded shows the no duration message when a group call has no duration`() {
        val chat = mock<MegaChatRoom> { on { isGroup } doReturn true }

        assertThat(
            MeetingUtil.getAppropriateStringForCallEnded(chat, 0, context).toString()
        ).isEqualTo(
            TextUtil.replaceFormatCallEndedMessage(
                context.getString(R.string.group_call_ended_no_duration_message)
            ).toString()
        )
    }

    private fun callEndedText(durationSeconds: Long): String {
        val chat = mock<MegaChatRoom> {
            on { isGroup } doReturn false
            on { isMeeting } doReturn false
        }
        return MeetingUtil.getAppropriateStringForCallEnded(chat, durationSeconds, context)
            .toString()
    }

    private fun expected(durationText: String): String =
        TextUtil.replaceFormatCallEndedMessage(
            context.getString(R.string.call_ended_message) + durationText
        ).toString()

    private fun hoursText(hours: Int): String = context.resources.getQuantityString(
        R.plurals.plural_call_ended_messages_hours, hours, hours,
    )

    private fun minutesText(minutes: Int): String = context.resources.getQuantityString(
        R.plurals.plural_call_ended_messages_minutes, minutes, minutes,
    )

    private fun secondsText(seconds: Int): String = context.resources.getQuantityString(
        R.plurals.plural_call_ended_messages_seconds, seconds, seconds,
    )

    companion object {
        private const val MINUTE = 60L
        private const val HOUR = 60 * MINUTE
    }
}
