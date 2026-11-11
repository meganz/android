package mega.privacy.android.data.mapper.call

import android.telecom.DisconnectCause
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import javax.inject.Inject

/**
 * Maps a [SystemCallDisconnectReason] to the code of an `android.telecom.DisconnectCause`.
 */
internal class SystemCallDisconnectCauseMapper @Inject constructor() {

    operator fun invoke(reason: SystemCallDisconnectReason): Int = when (reason) {
        SystemCallDisconnectReason.Local -> DisconnectCause.LOCAL
        SystemCallDisconnectReason.Remote -> DisconnectCause.REMOTE
        SystemCallDisconnectReason.Rejected -> DisconnectCause.REJECTED
        SystemCallDisconnectReason.Missed -> DisconnectCause.MISSED
        SystemCallDisconnectReason.AnsweredElsewhere -> DisconnectCause.ANSWERED_ELSEWHERE
        SystemCallDisconnectReason.Error -> DisconnectCause.ERROR
    }
}
