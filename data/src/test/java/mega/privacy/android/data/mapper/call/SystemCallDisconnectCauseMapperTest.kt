package mega.privacy.android.data.mapper.call

import android.telecom.DisconnectCause
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SystemCallDisconnectCauseMapperTest {

    private lateinit var underTest: SystemCallDisconnectCauseMapper

    @BeforeEach
    fun setUp() {
        underTest = SystemCallDisconnectCauseMapper()
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("reasons")
    fun `test that invoke maps the reason to the disconnect cause code`(
        reason: SystemCallDisconnectReason,
        expected: Int,
    ) {
        assertThat(underTest(reason)).isEqualTo(expected)
    }

    private fun reasons(): Stream<Arguments> = Stream.of(
        Arguments.of(SystemCallDisconnectReason.Local, DisconnectCause.LOCAL),
        Arguments.of(SystemCallDisconnectReason.Remote, DisconnectCause.REMOTE),
        Arguments.of(SystemCallDisconnectReason.Rejected, DisconnectCause.REJECTED),
        Arguments.of(SystemCallDisconnectReason.Missed, DisconnectCause.MISSED),
        Arguments.of(
            SystemCallDisconnectReason.AnsweredElsewhere,
            DisconnectCause.ANSWERED_ELSEWHERE,
        ),
        Arguments.of(SystemCallDisconnectReason.Error, DisconnectCause.ERROR),
    )
}
