package mega.privacy.android.data.facade.call

import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import mega.privacy.android.data.gateway.call.CellularCallStateGateway
import java.util.concurrent.Executor
import javax.inject.Inject

/**
 * [CellularCallStateGateway] implementation for API 31 and higher, which uses the audio mode.
 *
 * The system sets [AudioManager.MODE_IN_CALL] only while a cellular call is in progress. A ringing
 * call sets [AudioManager.MODE_RINGTONE], and a VoIP call sets
 * [AudioManager.MODE_IN_COMMUNICATION]. The phone state listener of [android.telephony] needs the
 * phone state permission from API 31, but the audio mode listener needs no permission.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal class AudioModeCellularCallStateFacade @Inject constructor(
    private val audioManager: AudioManager,
) : CellularCallStateGateway {

    override fun monitorIsCellularCallInProgress(): Flow<Boolean> = callbackFlow {
        val listener = AudioManager.OnModeChangedListener { mode ->
            trySend(mode == AudioManager.MODE_IN_CALL)
        }
        audioManager.addOnModeChangedListener(Executor(Runnable::run), listener)
        trySend(audioManager.mode == AudioManager.MODE_IN_CALL)
        awaitClose { audioManager.removeOnModeChangedListener(listener) }
    }.distinctUntilChanged()
}
