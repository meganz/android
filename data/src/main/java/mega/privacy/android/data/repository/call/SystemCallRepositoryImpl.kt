package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.CellularCallStateGateway
import mega.privacy.android.data.gateway.call.SystemCallControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.gateway.call.SystemCallListener
import mega.privacy.android.data.mapper.call.SystemCallDisconnectCauseMapper
import mega.privacy.android.domain.entity.call.SystemCallAction
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.repository.SystemCallRepository
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SystemCallRepository] implementation that keeps one system call for each registered `chatId`.
 *
 * The system call of a chat lives in a coroutine of the [applicationScope], because
 * [SystemCallGateway.addCall] suspends until the call ends. The registration is removed when the
 * call ends, when the system disconnects it, or when [disconnect] is called.
 */
@Singleton
internal class SystemCallRepositoryImpl @Inject constructor(
    private val systemCallGateway: SystemCallGateway,
    private val cellularCallStateGateway: CellularCallStateGateway,
    private val systemCallDisconnectCauseMapper: SystemCallDisconnectCauseMapper,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : SystemCallRepository {

    private val registrations = ConcurrentHashMap<Long, Registration>()

    private val actions = MutableSharedFlow<SystemCallAction>(
        extraBufferCapacity = ACTION_BUFFER_CAPACITY,
    )

    override fun isSupported(): Boolean = systemCallGateway.isSupported()

    override suspend fun register(
        chatId: Long,
        direction: SystemCallDirection,
        isVideo: Boolean,
    ) {
        if (!systemCallGateway.isSupported()) return
        val registration = Registration(chatId, direction, isVideo)
        if (registrations.putIfAbsent(chatId, registration) == null) {
            registration.job.start()
        } else {
            registration.job.cancel()
        }
    }

    override suspend fun answer(chatId: Long, isVideo: Boolean) {
        val registration = registrations[chatId] ?: return
        // The system answers the call itself when the user answers from the system UI, so the
        // call is already answered when the call state of the chat changes to in progress.
        if (!registration.isAnswered.compareAndSet(false, true)) return
        registration.isActive.set(true)
        val control = registration.control.await() ?: return
        if (!control.answer(isVideo)) {
            // isAnswered is not reset, because the answer is requested only once for a call and
            // nothing retries it.
            Timber.w("The system did not accept the answer of the call of chat $chatId")
        }
    }

    override suspend fun setActive(chatId: Long) {
        val registration = registrations[chatId] ?: return
        if (!registration.isActive.compareAndSet(false, true)) return
        val control = registration.control.await() ?: return
        if (!control.setActive()) {
            registration.isActive.set(false)
            Timber.w("The system did not set the call of chat $chatId as active")
        }
    }

    override suspend fun setInactive(chatId: Long) {
        val registration = registrations[chatId] ?: return
        if (!registration.isActive.compareAndSet(true, false)) return
        val control = registration.control.await() ?: return
        if (!control.setInactive()) {
            registration.isActive.set(true)
            Timber.w("The system did not put the call of chat $chatId on hold")
        }
    }

    override suspend fun disconnect(chatId: Long, reason: SystemCallDisconnectReason) {
        val registration = registrations.remove(chatId) ?: return
        try {
            registration.control.await()?.disconnect(systemCallDisconnectCauseMapper(reason))
        } finally {
            registration.job.cancel()
        }
    }

    override fun monitorActions(): Flow<SystemCallAction> = actions.asSharedFlow()

    override fun isRegistered(chatId: Long): Boolean = registrations.containsKey(chatId)

    override fun monitorIsCellularCallInProgress(): Flow<Boolean> =
        cellularCallStateGateway.monitorIsCellularCallInProgress()

    private suspend fun addCall(registration: Registration) {
        try {
            systemCallGateway.addCall(
                isIncoming = registration.direction == SystemCallDirection.Incoming,
                isVideo = registration.isVideo,
                listener = registration,
                onAdded = { registration.control.complete(it) },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to add the call of chat ${registration.chatId} to the system")
        } finally {
            registration.control.complete(null)
            registrations.remove(registration.chatId, registration)
        }
    }

    private inner class Registration(
        val chatId: Long,
        val direction: SystemCallDirection,
        val isVideo: Boolean,
    ) : SystemCallListener {

        val control = CompletableDeferred<SystemCallControl?>()
        val isAnswered = AtomicBoolean(direction == SystemCallDirection.Outgoing)
        val isActive = AtomicBoolean(false)
        val job: Job = applicationScope.launch(start = CoroutineStart.LAZY) {
            addCall(this@Registration)
        }

        override fun onAnswer(isVideo: Boolean) {
            if (!isAnswered.compareAndSet(false, true)) return
            isActive.set(true)
            actions.tryEmit(SystemCallAction.Answer(chatId, isVideo))
        }

        override fun onDisconnect() {
            registrations.remove(chatId, this)
            actions.tryEmit(SystemCallAction.Disconnect(chatId))
        }

        override fun onSetActive() {
            isActive.set(true)
            actions.tryEmit(SystemCallAction.SetActive(chatId))
        }

        override fun onSetInactive() {
            isActive.set(false)
            actions.tryEmit(SystemCallAction.SetInactive(chatId))
        }

        override fun onMuteChanged(isMuted: Boolean) {
            actions.tryEmit(SystemCallAction.Mute(chatId, isMuted))
        }
    }

    private companion object {
        const val ACTION_BUFFER_CAPACITY = 64
    }
}
