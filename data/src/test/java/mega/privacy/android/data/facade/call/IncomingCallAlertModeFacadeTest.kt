package mega.privacy.android.data.facade.call

import android.media.AudioManager
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.data.gateway.call.IncomingCallAlertMode
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingCallAlertModeFacadeTest {

    private lateinit var underTest: IncomingCallAlertModeFacade

    private val audioManager = mock<AudioManager>()

    @BeforeEach
    fun setUp() {
        reset(audioManager)
        underTest = IncomingCallAlertModeFacade(audioManager = audioManager)
    }

    @ParameterizedTest(name = "ringer mode {0}, audio mode {1}")
    @MethodSource("provideAlertModes")
    fun `test that getAlertMode returns the mode for the ringer mode and the audio mode`(
        ringerMode: Int,
        audioMode: Int,
        playRingtone: Boolean,
        playCallWaitingTone: Boolean,
        vibrate: Boolean,
        requestAudioFocus: Boolean,
    ) {
        whenever(audioManager.ringerMode).thenReturn(ringerMode)
        whenever(audioManager.mode).thenReturn(audioMode)

        assertThat(underTest.getAlertMode()).isEqualTo(
            IncomingCallAlertMode(
                playRingtone = playRingtone,
                playCallWaitingTone = playCallWaitingTone,
                vibrate = vibrate,
                requestAudioFocus = requestAudioFocus,
            )
        )
    }

    private fun provideAlertModes() = listOf(
        Arguments.of(
            AudioManager.RINGER_MODE_NORMAL,
            AudioManager.MODE_NORMAL,
            true,
            false,
            true,
            true,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_NORMAL,
            AudioManager.MODE_IN_COMMUNICATION,
            false,
            true,
            false,
            false,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_NORMAL,
            AudioManager.MODE_IN_CALL,
            false,
            true,
            false,
            false,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_VIBRATE,
            AudioManager.MODE_NORMAL,
            false,
            false,
            true,
            false,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_VIBRATE,
            AudioManager.MODE_IN_COMMUNICATION,
            false,
            false,
            false,
            false,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_SILENT,
            AudioManager.MODE_NORMAL,
            false,
            false,
            false,
            false,
        ),
        Arguments.of(
            AudioManager.RINGER_MODE_SILENT,
            AudioManager.MODE_IN_COMMUNICATION,
            false,
            false,
            false,
            false,
        ),
    )
}
