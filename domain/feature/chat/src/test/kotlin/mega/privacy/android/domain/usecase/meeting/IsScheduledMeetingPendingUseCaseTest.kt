package mega.privacy.android.domain.usecase.meeting

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.entity.chat.ChatScheduledRules
import mega.privacy.android.domain.usecase.environment.GetCurrentTimeInMillisUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsScheduledMeetingPendingUseCaseTest {

    private lateinit var underTest: IsScheduledMeetingPendingUseCase

    private val getCurrentTimeInMillisUseCase = mock<GetCurrentTimeInMillisUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = IsScheduledMeetingPendingUseCase(
            getCurrentTimeInMillisUseCase = getCurrentTimeInMillisUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getCurrentTimeInMillisUseCase)
        whenever(getCurrentTimeInMillisUseCase()).thenReturn(NOW_SECONDS * 1000)
    }

    @Test
    fun `test that invoke returns true when the recurring meeting has no end date`() {
        val meeting = ChatScheduledMeeting(
            endDateTime = NOW_SECONDS - 100,
            rules = ChatScheduledRules(until = 0L),
        )

        assertThat(underTest(meeting)).isTrue()
    }

    @Test
    fun `test that invoke returns true when the recurrence ends after now`() {
        val meeting = ChatScheduledMeeting(rules = ChatScheduledRules(until = NOW_SECONDS + 100))

        assertThat(underTest(meeting)).isTrue()
    }

    @Test
    fun `test that invoke returns false when the recurrence ended before now`() {
        val meeting = ChatScheduledMeeting(
            endDateTime = NOW_SECONDS + 100,
            rules = ChatScheduledRules(until = NOW_SECONDS - 100),
        )

        assertThat(underTest(meeting)).isFalse()
    }

    @Test
    fun `test that invoke returns true when the meeting ends after now`() {
        val meeting = ChatScheduledMeeting(endDateTime = NOW_SECONDS + 100)

        assertThat(underTest(meeting)).isTrue()
    }

    @Test
    fun `test that invoke returns false when the meeting ended before now`() {
        val meeting = ChatScheduledMeeting(endDateTime = NOW_SECONDS - 100)

        assertThat(underTest(meeting)).isFalse()
    }

    @Test
    fun `test that invoke returns true when the meeting has no end date`() {
        val meeting = ChatScheduledMeeting(endDateTime = null, rules = null)

        assertThat(underTest(meeting)).isTrue()
    }

    companion object {
        private const val NOW_SECONDS = 1_700_000_000L
    }
}
