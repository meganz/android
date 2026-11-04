package mega.privacy.android.feature.chat.room.voiceclip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.transfer.TransferAppData
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipAudioUsageUseCase
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipCacheFileUseCase
import mega.privacy.android.domain.usecase.chat.message.PlayVoiceClipUseCase
import mega.privacy.android.domain.usecase.chat.message.UpdateDoesNotExistInMessageUseCase
import mega.privacy.android.domain.usecase.proximity.KeepScreenOffWhileNearUseCase
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.DownloadNodeInBatchUseCase
import mega.privacy.android.feature.chat.room.voiceclip.model.ChatVoiceClipUiState
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber
import java.io.File
import kotlin.time.Duration

/**
 * Loads and plays the voice clip messages of one chat room.
 *
 * The view model is shared by all the voice clip rows of the room, because only one voice clip
 * can play at a time: when a voice clip starts, the voice clip that plays pauses. The playback
 * stops when the view model is cleared.
 *
 * While a voice clip plays, the proximity sensor runs. Near the ear, the screen turns off and the
 * voice clip moves to the earpiece. When the phone moves away from the ear, the voice clip pauses.
 * The call audio route does not change.
 */
@HiltViewModel(assistedFactory = ChatVoiceClipViewModel.Factory::class)
class ChatVoiceClipViewModel @AssistedInject constructor(
    private val getVoiceClipCacheFileUseCase: GetVoiceClipCacheFileUseCase,
    private val downloadNodeInBatchUseCase: DownloadNodeInBatchUseCase,
    private val updateDoesNotExistInMessageUseCase: UpdateDoesNotExistInMessageUseCase,
    private val playVoiceClipUseCase: PlayVoiceClipUseCase,
    private val getVoiceClipAudioUsageUseCase: GetVoiceClipAudioUsageUseCase,
    private val monitorProximityUseCase: MonitorProximityUseCase,
    private val keepScreenOffWhileNearUseCase: KeepScreenOffWhileNearUseCase,
    private val durationInSecondsTextMapper: DurationInSecondsTextMapper,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatVoiceClipViewModel] for one chat.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat whose voice clips are shown.
         */
        fun create(chatId: Long): ChatVoiceClipViewModel
    }

    private val changes = Channel<VoiceClipChange>(Channel.UNLIMITED)

    // The state is kept while the screen does not collect it, because a row loads its voice clip
    // only once and does not ask again when the screen collects again.
    private val voiceClips: StateFlow<PersistentMap<Long, VoiceClipUiState>> by lazy(
        LazyThreadSafetyMode.NONE
    ) {
        changes.receiveAsFlow()
            .scan(persistentMapOf<Long, VoiceClipUiState>()) { clips, change ->
                apply(clips, change)
            }
            .catch { Timber.e(it, "Failed to update the voice clip state") }
            .stateIn(viewModelScope, SharingStarted.Eagerly, persistentMapOf())
    }

    /**
     * State of the voice clips of the chat room.
     */
    val uiState: StateFlow<ChatVoiceClipUiState> by lazy(LazyThreadSafetyMode.NONE) {
        voiceClips
            .map { ChatVoiceClipUiState(voiceClips = it) }
            .asUiStateFlow(viewModelScope, ChatVoiceClipUiState(voiceClips = voiceClips.value))
    }

    private val loadJobs = mutableMapOf<Long, Job>()

    private var playback: Playback? = null

    /**
     * Gets the voice clip file of [message] ready to play: from the cache if it is there,
     * otherwise by downloading it. Call it each time a voice clip row is shown. A voice clip
     * loads only once.
     */
    fun onVoiceClipShown(message: VoiceClipMessage) {
        val msgId = message.msgId
        when {
            !message.exists -> changes.trySend(VoiceClipChange.Unavailable(msgId))
            message.status in NOT_SENT_STATUSES || !message.duration.isPositive() -> Unit
            msgId !in loadJobs -> loadJobs[msgId] = viewModelScope.launch { load(message) }
        }
    }

    /**
     * Plays [message] if it does not play, otherwise pauses it. A paused voice clip resumes from
     * the position where it paused.
     */
    fun onPlayOrPauseClick(message: VoiceClipMessage) {
        if (playback?.msgId == message.msgId) pause() else play(message)
    }

    /**
     * Moves the play position of [message].
     *
     * @param progress The new position, from 0 for the start to 1 for the end.
     */
    fun onSeek(message: VoiceClipMessage, progress: Float) {
        if (!message.duration.isPositive()) return
        val position = message.duration * progress.coerceIn(0f, 1f).toDouble()
        changes.trySend(VoiceClipChange.Seeked(message.msgId, position))
        val session = playback?.takeIf { it.msgId == message.msgId } ?: return
        session.position = position
        // The player starts again from the new position. Before the file is found, no player
        // runs, and the first player starts from the new position.
        session.usage?.let { startPlayer(session, it) }
    }

    private suspend fun load(message: VoiceClipMessage) {
        val msgId = message.msgId
        runCatchingCancellable {
            val file = getVoiceClipCacheFileUseCase(message.name) ?: run {
                Timber.e("The voice clip cache folder is not available")
                markUnavailable(msgId)
                return
            }
            val isDownloaded = withContext(ioDispatcher) {
                file.exists() && file.length() == message.size
            }
            if (!isDownloaded) {
                changes.send(VoiceClipChange.Loading(msgId, 0f))
                val isDownloadFailed = download(message, file)
                if (isDownloadFailed) {
                    markUnavailable(msgId)
                    return
                }
            }
            changes.send(VoiceClipChange.Loaded(msgId, message.duration))
        }.onFailure {
            Timber.e(it, "Failed to load the voice clip")
            markUnavailable(msgId)
        }
    }

    /**
     * Downloads the voice clip of [message] to the folder of [file]. The download uses a batch,
     * so that the user is warned when the transfer quota is running low.
     *
     * @return True if the download failed.
     */
    private suspend fun download(message: VoiceClipMessage, file: File): Boolean {
        var isFailed = false
        downloadNodeInBatchUseCase(
            node = message.fileNode,
            destinationPath = "${file.parent}${File.separator}",
            appData = listOf(TransferAppData.VoiceClip),
            isHighPriority = true,
        ).collect { event ->
            when {
                isFailed -> Unit
                event.isFinishedWithErrorEvent() -> isFailed = true
                else -> changes.send(
                    VoiceClipChange.Loading(message.msgId, event.transfer.progress.floatValue)
                )
            }
        }
        return isFailed
    }

    private fun play(message: VoiceClipMessage) {
        pause()
        val loaded = voiceClips.value[message.msgId] as? VoiceClipUiState.Loaded
        val startPosition = loaded?.position?.takeIf { it < message.duration } ?: Duration.ZERO
        val session = Playback(msgId = message.msgId, position = startPosition)
        playback = session
        session.job = viewModelScope.launch {
            session.scope = this
            val file = runCatchingCancellable {
                getVoiceClipCacheFileUseCase(message.name)
                    ?.takeIf { withContext(ioDispatcher) { it.exists() } }
            }.getOrNull() ?: run {
                Timber.e("The voice clip file is not in the cache")
                markUnavailable(message.msgId)
                stop(session)
                return@launch
            }
            session.file = file
            launch { keepScreenOffWhileNear() }
            launch { monitorProximity(session) }
            startPlayer(session, getAudioUsage(isNearEar = false))
        }
    }

    /**
     * Plays the voice clip of [session] from its position as [usage]. The player of the session
     * stops first, because the player applies the audio usage only when it starts.
     */
    private fun startPlayer(session: Playback, usage: VoiceClipAudioUsage) {
        val scope = session.scope ?: return
        val file = session.file ?: return
        val previousJob = session.playerJob
        session.usage = usage
        session.playerJob = scope.launch {
            previousJob?.cancelAndJoin()
            var hasPlayed = false
            try {
                playVoiceClipUseCase(file, session.position, usage).collect { position ->
                    hasPlayed = true
                    session.position = position
                    changes.send(VoiceClipChange.Played(session.msgId, position))
                }
                changes.send(VoiceClipChange.Completed(session.msgId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to play the voice clip")
                // A file that the player cannot open is not usable. A failure during the
                // playback only stops it.
                if (hasPlayed) {
                    changes.send(VoiceClipChange.Completed(session.msgId))
                } else {
                    markUnavailable(session.msgId)
                }
            }
            stop(session)
        }
    }

    private suspend fun monitorProximity(session: Playback) {
        monitorProximityUseCase()
            .catch { Timber.e(it, "Failed to monitor the proximity") }
            .collect { state ->
                when (state) {
                    ProximitySensorState.Near -> {
                        session.isNear = true
                        val usage = getAudioUsage(isNearEar = true)
                        if (usage != session.usage) startPlayer(session, usage)
                    }

                    ProximitySensorState.Far -> if (session.isNear) pause()
                    ProximitySensorState.Unknown -> Unit
                }
            }
    }

    private suspend fun keepScreenOffWhileNear() {
        runCatchingCancellable { keepScreenOffWhileNearUseCase() }
            .onFailure { Timber.e(it, "Failed to turn off the screen near the ear") }
    }

    private suspend fun getAudioUsage(isNearEar: Boolean): VoiceClipAudioUsage =
        runCatchingCancellable { getVoiceClipAudioUsageUseCase(isNearEar = isNearEar) }
            .onFailure { Timber.e(it, "Failed to get the voice clip audio usage") }
            .getOrDefault(VoiceClipAudioUsage.Media)

    private fun pause() {
        val session = playback ?: return
        stop(session)
        changes.trySend(VoiceClipChange.Paused(session.msgId, session.position))
    }

    private fun stop(session: Playback) {
        if (playback === session) playback = null
        session.job?.cancel()
    }

    private fun markUnavailable(msgId: Long) {
        changes.trySend(VoiceClipChange.Unavailable(msgId))
        applicationScope.launch {
            runCatchingCancellable { updateDoesNotExistInMessageUseCase(chatId, msgId) }
                .onFailure { Timber.e(it, "Failed to mark the voice clip as not available") }
        }
    }

    private fun apply(
        clips: PersistentMap<Long, VoiceClipUiState>,
        change: VoiceClipChange,
    ): PersistentMap<Long, VoiceClipUiState> {
        val current = clips[change.msgId]
        val loaded = current as? VoiceClipUiState.Loaded
        val updated = when (change) {
            is VoiceClipChange.Loading -> VoiceClipUiState.Loading(change.progress)
            is VoiceClipChange.Loaded -> loaded(change.duration, position = null, false)
            is VoiceClipChange.Unavailable -> VoiceClipUiState.Unavailable
            is VoiceClipChange.Played -> loaded?.let {
                loaded(it.duration, change.position, isPlaying = true)
            }

            is VoiceClipChange.Seeked -> loaded?.let {
                loaded(it.duration, change.position, it.isPlaying)
            }

            is VoiceClipChange.Paused -> loaded?.let {
                loaded(it.duration, change.position, isPlaying = false)
            }

            is VoiceClipChange.Completed -> loaded?.let {
                loaded(it.duration, position = null, isPlaying = false)
            }
        }
        return updated?.let { clips.put(change.msgId, it) } ?: clips
    }

    private fun loaded(duration: Duration, position: Duration?, isPlaying: Boolean) =
        VoiceClipUiState.Loaded(
            duration = duration,
            position = position,
            isPlaying = isPlaying,
            timestamp = durationInSecondsTextMapper(position ?: duration),
        )

    /**
     * The voice clip that plays, or that is about to play.
     */
    private class Playback(val msgId: Long, var position: Duration) {
        var job: Job? = null
        var scope: CoroutineScope? = null
        var file: File? = null
        var usage: VoiceClipAudioUsage? = null
        var playerJob: Job? = null
        var isNear = false
    }

    private sealed interface VoiceClipChange {
        val msgId: Long

        data class Loading(override val msgId: Long, val progress: Float) : VoiceClipChange
        data class Loaded(override val msgId: Long, val duration: Duration) : VoiceClipChange
        data class Unavailable(override val msgId: Long) : VoiceClipChange
        data class Played(override val msgId: Long, val position: Duration) : VoiceClipChange
        data class Seeked(override val msgId: Long, val position: Duration) : VoiceClipChange
        data class Paused(override val msgId: Long, val position: Duration) : VoiceClipChange
        data class Completed(override val msgId: Long) : VoiceClipChange
    }

    private companion object {
        // A message with these statuses has no file in the cloud yet, so it stays loading.
        val NOT_SENT_STATUSES = setOf(
            ChatMessageStatus.SERVER_REJECTED,
            ChatMessageStatus.SENDING_MANUAL,
            ChatMessageStatus.SENDING,
        )
    }
}
