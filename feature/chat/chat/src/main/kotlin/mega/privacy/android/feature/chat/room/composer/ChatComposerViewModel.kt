package mega.privacy.android.feature.chat.room.composer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.ChatRoomChange
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.EnableGeolocationUseCase
import mega.privacy.android.domain.usecase.chat.GetChatMessageUseCase
import mega.privacy.android.domain.usecase.chat.IsGeolocationEnabledUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatPendingChangesUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomConnectedUseCase
import mega.privacy.android.domain.usecase.chat.MonitorChatRoomUpdatesUseCase
import mega.privacy.android.domain.usecase.chat.RecordAudioUseCase
import mega.privacy.android.domain.usecase.chat.SetChatDraftMessageUseCase
import mega.privacy.android.domain.usecase.chat.SetUserTypingStatusUseCase
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipCacheFileUseCase
import mega.privacy.android.domain.usecase.chat.message.SendGiphyMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.SendLocationMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.SendTextMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.edit.EditLocationMessageUseCase
import mega.privacy.android.domain.usecase.chat.message.edit.EditMessageUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.contact.GetParticipantFirstNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.DeleteFileUseCase
import mega.privacy.android.domain.usecase.transfers.paused.MonitorPausedTransfersUseCase
import mega.privacy.android.domain.usecase.transfers.paused.PauseTransfersQueueUseCase
import mega.privacy.android.feature.chat.components.composer.recorder.VoiceClipRecordEvent
import mega.privacy.android.feature.chat.room.composer.model.ChatComposerUiState
import mega.privacy.android.feature.chat.room.composer.model.EditingMessage
import mega.privacy.android.feature.chat.runCatchingCancellable
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

/**
 * Drives the message composer of the chat room: sends and edits text messages, keeps the draft
 * and the typing status, records voice clips, and sends locations and GIFs.
 *
 * The draft and the message that the user edits are kept in the chat pending changes, so that
 * they are restored when the user opens the chat room again.
 */
@HiltViewModel(assistedFactory = ChatComposerViewModel.Factory::class)
class ChatComposerViewModel @AssistedInject constructor(
    private val getChatRoomUseCase: GetChatRoomUseCase,
    private val monitorChatRoomUpdatesUseCase: MonitorChatRoomUpdatesUseCase,
    private val getMyUserHandleUseCase: GetMyUserHandleUseCase,
    private val getParticipantFirstNameUseCase: GetParticipantFirstNameUseCase,
    private val monitorChatPendingChangesUseCase: MonitorChatPendingChangesUseCase,
    private val setChatDraftMessageUseCase: SetChatDraftMessageUseCase,
    private val getChatMessageUseCase: GetChatMessageUseCase,
    private val setUserTypingStatusUseCase: SetUserTypingStatusUseCase,
    private val sendTextMessageUseCase: SendTextMessageUseCase,
    private val editMessageUseCase: EditMessageUseCase,
    private val isGeolocationEnabledUseCase: IsGeolocationEnabledUseCase,
    private val enableGeolocationUseCase: EnableGeolocationUseCase,
    private val sendLocationMessageUseCase: SendLocationMessageUseCase,
    private val editLocationMessageUseCase: EditLocationMessageUseCase,
    private val sendGiphyMessageUseCase: SendGiphyMessageUseCase,
    private val getVoiceClipCacheFileUseCase: GetVoiceClipCacheFileUseCase,
    private val recordAudioUseCase: RecordAudioUseCase,
    private val deleteFileUseCase: DeleteFileUseCase,
    private val monitorPausedTransfersUseCase: MonitorPausedTransfersUseCase,
    private val pauseTransfersQueueUseCase: PauseTransfersQueueUseCase,
    private val monitorChatRoomConnectedUseCase: MonitorChatRoomConnectedUseCase,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @Assisted private val chatId: Long,
) : ViewModel() {

    /**
     * Creates a [ChatComposerViewModel] for the chat room the destination was opened with.
     */
    @AssistedFactory
    interface Factory {
        /**
         * @param chatId Id of the chat room of the composer.
         */
        fun create(chatId: Long): ChatComposerViewModel
    }

    private val textToApplyEventChannel = Channel<StateEventWithContent<String>>(Channel.BUFFERED)
    private val messageCannotBeEditedEventChannel = Channel<StateEvent>(Channel.BUFFERED)
    private val transferEventChannel =
        Channel<StateEventWithContent<TransferTriggerEvent>>(Channel.BUFFERED)
    private val geolocationEnabledChannel = Channel<Boolean>(Channel.BUFFERED)

    // The ui state restarts when the screen collects it again. The saved draft must be put in the
    // text field only once, and not at all after this view model has written the draft, because
    // the text field already shows newer text then.
    private var isDraftRestored = false

    private var voiceClipRecording: VoiceClipRecording? = null

    val uiState: StateFlow<ChatComposerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            monitorChatRoom(),
            monitorEditingMessage(),
            monitorUsersTyping(),
            monitorSettings(),
            monitorEvents(),
        ) { chatRoom, editingMessage, usersTyping, settings, events ->
            if (chatRoom == null) {
                ChatComposerUiState.Unavailable
            } else {
                val hasWritePermission = chatRoom.ownPrivilege == ChatRoomPermission.Standard
                        || chatRoom.ownPrivilege == ChatRoomPermission.Moderator
                ChatComposerUiState.Data(
                    canWrite = hasWritePermission && !settings.isOfflineMode,
                    title = chatRoom.title,
                    isNoteToSelf = chatRoom.isNoteToSelf,
                    editingMessage = editingMessage,
                    usersTyping = usersTyping,
                    isGeolocationEnabled = settings.isGeolocationEnabled,
                    areTransfersPaused = settings.areTransfersPaused,
                    textToApplyEvent = events.textToApplyEvent,
                    messageCannotBeEditedEvent = events.messageCannotBeEditedEvent,
                    transferEvent = events.transferEvent,
                )
            }
        }.catch { Timber.e(it, "Failed to observe the chat composer") }
            .asUiStateFlow(viewModelScope, ChatComposerUiState.Loading)
    }

    private fun monitorChatRoom(): Flow<ChatRoom?> = flow {
        val chatRoom = runCatchingCancellable { getChatRoomUseCase(chatId) }
            .onFailure { Timber.e(it, "Failed to get the chat room") }
            .getOrNull()
        emit(chatRoom)
        if (chatRoom != null) {
            emitAll(
                monitorChatRoomUpdatesUseCase(chatId)
                    .catch { Timber.e(it, "Failed to monitor the chat room") }
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun monitorEditingMessage(): Flow<EditingMessage?> =
        monitorChatPendingChangesUseCase(chatId)
            .map { it.editingMessageId }
            .distinctUntilChanged()
            .mapLatest { editingMessageId -> editingMessageId?.let { getEditableMessage(it) } }
            .onStart { emit(null) }
            .catch { Timber.e(it, "Failed to monitor the chat pending changes") }

    private suspend fun getEditableMessage(messageId: Long): EditingMessage? =
        runCatchingCancellable { getChatMessageUseCase(chatId, messageId) }
            .onFailure { Timber.e(it, "Failed to get the message to edit") }
            .getOrNull()
            ?.takeIf { it.isEditable }
            ?.content
            ?.let { EditingMessage(messageId = messageId, content = it) }

    /**
     * Emits the first names of the other participants that type now. A participant is removed
     * when the participant stops to type, or after [TypingTimeout] without a new typing event,
     * because the stop event can be lost.
     */
    private fun monitorUsersTyping(): Flow<ImmutableList<String>> = channelFlow {
        send(persistentListOf())
        val myUserHandle = runCatchingCancellable { getMyUserHandleUseCase() }
            .onFailure { Timber.e(it, "Failed to get the user handle") }
            .getOrNull()
        // All changes go through this channel, so that only one coroutine changes the names.
        val changes = Channel<TypingChange>(Channel.UNLIMITED)
        val timeouts = mutableMapOf<Long, Job>()
        val names = linkedMapOf<Long, String?>()

        launch {
            monitorChatRoomUpdatesUseCase(chatId)
                .catch { Timber.e(it, "Failed to monitor the users typing") }
                .collect { chatRoom ->
                    val userHandle = chatRoom.userTyping
                    when {
                        userHandle == myUserHandle -> Unit
                        chatRoom.hasChanged(ChatRoomChange.UserTyping) ->
                            changes.send(TypingChange.Started(userHandle))

                        chatRoom.hasChanged(ChatRoomChange.UserStopTyping) ->
                            changes.send(TypingChange.Stopped(userHandle))
                    }
                }
        }

        for (change in changes) {
            when (change) {
                is TypingChange.Started -> {
                    timeouts.remove(change.userHandle)?.cancel()
                    timeouts[change.userHandle] = launch {
                        delay(TypingTimeout)
                        changes.send(TypingChange.Stopped(change.userHandle))
                    }
                    if (!names.containsKey(change.userHandle)) {
                        names[change.userHandle] =
                            runCatchingCancellable { getParticipantFirstNameUseCase(change.userHandle) }
                                .onFailure { Timber.e(it, "Failed to get the participant name") }
                                .getOrNull()
                        send(names.values.filterNotNull().toImmutableList())
                    }
                }

                is TypingChange.Stopped -> {
                    timeouts.remove(change.userHandle)?.cancel()
                    if (names.containsKey(change.userHandle)) {
                        names.remove(change.userHandle)
                        send(names.values.filterNotNull().toImmutableList())
                    }
                }
            }
        }
    }

    private fun monitorSettings(): Flow<Settings> = combine(
        merge(
            flow {
                emit(
                    runCatchingCancellable { isGeolocationEnabledUseCase() }
                        .onFailure { Timber.e(it, "Failed to check if geolocation is enabled") }
                        .getOrDefault(false)
                )
            },
            geolocationEnabledChannel.receiveAsFlow(),
        ),
        monitorPausedTransfersUseCase()
            .catch {
                Timber.e(it, "Failed to monitor the paused transfers")
                emit(false)
            },
        monitorOfflineMode(),
    ) { isGeolocationEnabled, areTransfersPaused, isOfflineMode ->
        Settings(
            isGeolocationEnabled = isGeolocationEnabled,
            areTransfersPaused = areTransfersPaused,
            isOfflineMode = isOfflineMode,
        )
    }

    /**
     * Emits true while the chat room is not connected and Offline Mode is enabled. The chat
     * connection is used instead of the network state, because the chat room cannot send messages
     * while the chat connection is not online, also when the network is available. When the flag
     * is off, the composer must stay as before, so the app is never in Offline Mode then.
     */
    private fun monitorOfflineMode(): Flow<Boolean> = combine(
        flow {
            emit(
                runCatchingCancellable { getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1) }
                    .onFailure { Timber.e(it, "Failed to get the offline mode flag") }
                    .getOrDefault(false)
            )
        },
        monitorChatRoomConnectedUseCase(chatId)
            .catch {
                Timber.e(it, "Failed to monitor the chat connection")
                emit(false)
            },
    ) { isOfflineModeEnabled, isConnected -> isOfflineModeEnabled && !isConnected }
        .distinctUntilChanged()

    private fun monitorEvents(): Flow<Events> = combine(
        merge(
            restoreDraft(),
            textToApplyEventChannel.receiveAsFlow(),
        ).onStart { emit(consumed()) },
        messageCannotBeEditedEventChannel.receiveAsFlow().onStart { emit(consumed) },
        transferEventChannel.receiveAsFlow().onStart { emit(consumed()) },
    ) { textToApplyEvent, messageCannotBeEditedEvent, transferEvent ->
        Events(
            textToApplyEvent = textToApplyEvent,
            messageCannotBeEditedEvent = messageCannotBeEditedEvent,
            transferEvent = transferEvent,
        )
    }

    private fun restoreDraft(): Flow<StateEventWithContent<String>> = flow {
        if (isDraftRestored) return@flow
        val draft = runCatchingCancellable {
            monitorChatPendingChangesUseCase(chatId).firstOrNull()?.draftMessage
        }.onFailure { Timber.e(it, "Failed to get the draft") }
            .getOrNull()
        if (isDraftRestored) return@flow
        isDraftRestored = true
        if (!draft.isNullOrEmpty()) emit(triggered(draft))
    }

    private fun currentEditingMessage(): EditingMessage? =
        (uiState.value as? ChatComposerUiState.Data)?.editingMessage

    /**
     * Sends the text as a new message, or as the new content of the message that the user
     * edits.
     *
     * The message is sent in the application scope, so that it is sent also when the user
     * leaves the chat room immediately.
     *
     * @param text Text of the message.
     */
    fun onSendText(text: String) {
        val editingMessage = currentEditingMessage()
        applicationScope.launch {
            if (editingMessage != null) {
                val editedMessage = runCatchingCancellable {
                    editMessageUseCase(chatId, editingMessage.messageId, text)
                }.onFailure { Timber.e(it, "Failed to edit the message") }
                    .getOrNull()
                clearEditing()
                if (editedMessage == null) {
                    messageCannotBeEditedEventChannel.send(triggered)
                }
            } else {
                runCatchingCancellable { sendTextMessageUseCase(chatId, text) }
                    .onFailure { Timber.e(it, "Failed to send the text message") }
            }
        }
        setTypingStatus(false)
    }

    /**
     * Starts to edit a message. The content of the message goes into the text field.
     *
     * @param messageId Id of the message to edit.
     * @param content Text of the message. A message without text cannot be edited.
     */
    fun onEditMessage(messageId: Long, content: String?) {
        viewModelScope.launch {
            if (content.isNullOrEmpty()) {
                clearEditing()
                textToApplyEventChannel.send(triggered(""))
                messageCannotBeEditedEventChannel.send(triggered)
            } else {
                isDraftRestored = true
                runCatchingCancellable {
                    setChatDraftMessageUseCase(
                        chatId = chatId,
                        draftMessage = content,
                        editingMessageId = messageId,
                    )
                }.onFailure { Timber.e(it, "Failed to start to edit the message") }
                textToApplyEventChannel.send(triggered(content))
            }
        }
    }

    /**
     * Stops to edit the message and clears the text field.
     */
    fun onCloseEditing() {
        viewModelScope.launch {
            clearEditing()
            textToApplyEventChannel.send(triggered(""))
        }
        setTypingStatus(false)
    }

    private suspend fun clearEditing() {
        isDraftRestored = true
        runCatchingCancellable {
            setChatDraftMessageUseCase(chatId = chatId, draftMessage = "", editingMessageId = null)
        }.onFailure { Timber.e(it, "Failed to stop to edit the message") }
    }

    /**
     * Saves the text of the text field as the draft of the chat room.
     *
     * The draft is saved in the application scope, because the screen saves it when it goes to
     * the background, and the view model can be cleared immediately after.
     *
     * @param text Text of the text field.
     */
    fun onSaveDraft(text: String) {
        val editingMessageId = currentEditingMessage()?.messageId
        isDraftRestored = true
        applicationScope.launch {
            runCatchingCancellable {
                setChatDraftMessageUseCase(
                    chatId = chatId,
                    draftMessage = text,
                    editingMessageId = editingMessageId,
                )
            }.onFailure { Timber.e(it, "Failed to save the draft") }
        }
    }

    /**
     * Tells the other participants that the user types. Call it only for text that the user
     * types, not for text that the screen puts in the text field.
     */
    fun onUserTyping() {
        setTypingStatus(true)
    }

    private fun setTypingStatus(isTyping: Boolean) {
        viewModelScope.launch {
            runCatchingCancellable { setUserTypingStatusUseCase(isTyping, chatId) }
                .onFailure { Timber.e(it, "Failed to set the typing status") }
        }
    }

    /**
     * Records, discards or sends a voice clip for each event of the voice clip recorder.
     *
     * @param event The event of the voice clip recorder.
     */
    fun onVoiceClipRecordEvent(event: VoiceClipRecordEvent) {
        when (event) {
            VoiceClipRecordEvent.Start -> startVoiceClipRecording()
            VoiceClipRecordEvent.Lock -> Unit
            VoiceClipRecordEvent.Cancel -> stopVoiceClipRecording(send = false)
            VoiceClipRecordEvent.Finish -> stopVoiceClipRecording(send = true)
        }
    }

    private fun startVoiceClipRecording() {
        stopVoiceClipRecording(send = false)
        val timeStamp = SimpleDateFormat(VOICE_CLIP_TIME_STAMP_PATTERN, Locale.US).format(Date())
        val file = getVoiceClipCacheFileUseCase("note_voice$timeStamp.m4a") ?: run {
            Timber.e("Cannot get the cache file for the voice clip")
            return
        }
        // Started only after it is stored, because the view model scope runs it immediately and a
        // failure must find the recording to clear it.
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            runCatchingCancellable { recordAudioUseCase(file).collect {} }
                .onFailure {
                    Timber.e(it, "Failed to record the voice clip")
                    if (voiceClipRecording?.file == file) voiceClipRecording = null
                    deleteVoiceClip(file)
                }
        }
        voiceClipRecording = VoiceClipRecording(file = file, job = job)
        job.start()
    }

    private fun stopVoiceClipRecording(send: Boolean) {
        val recording = voiceClipRecording ?: return
        voiceClipRecording = null
        viewModelScope.launch {
            // The recorder writes the end of the file when it stops, so the file is complete only
            // after the recording job has finished.
            recording.job.cancelAndJoin()
            if (send) {
                transferEventChannel.send(
                    triggered(TransferTriggerEvent.StartChatUpload.VoiceClip(chatId, recording.file))
                )
            } else {
                deleteVoiceClip(recording.file)
            }
        }
    }

    private fun deleteVoiceClip(file: File) {
        applicationScope.launch {
            runCatchingCancellable { deleteFileUseCase(file.absolutePath) }
                .onFailure { Timber.e(it, "Failed to delete the voice clip") }
        }
    }

    /**
     * Enables geolocation, which the user must accept before sending a location.
     */
    fun onEnableGeolocation() {
        viewModelScope.launch {
            runCatchingCancellable { enableGeolocationUseCase() }
                .onSuccess { geolocationEnabledChannel.send(true) }
                .onFailure { Timber.e(it, "Failed to enable geolocation") }
        }
    }

    /**
     * Sends a location message, or changes the location of a location message that the user
     * edits.
     *
     * @param latitude Latitude of the location.
     * @param longitude Longitude of the location.
     * @param snapshot Image of the map at the location.
     * @param editingMessageId Id of the location message to change, or null to send a new one.
     */
    fun onSendLocation(
        latitude: Float,
        longitude: Float,
        snapshot: ByteArray,
        editingMessageId: Long?,
    ) {
        applicationScope.launch {
            val image = Base64.getEncoder().encodeToString(snapshot)
            if (editingMessageId != null) {
                val editedMessage = runCatchingCancellable {
                    editLocationMessageUseCase(
                        chatId = chatId,
                        msgId = editingMessageId,
                        longitude = longitude,
                        latitude = latitude,
                        image = image,
                    )
                }.onFailure { Timber.e(it, "Failed to edit the location message") }
                    .getOrNull()
                if (editedMessage == null) {
                    messageCannotBeEditedEventChannel.send(triggered)
                }
            } else {
                runCatchingCancellable {
                    sendLocationMessageUseCase(
                        chatId = chatId,
                        longitude = longitude,
                        latitude = latitude,
                        image = image,
                    )
                }.onFailure { Timber.e(it, "Failed to send the location message") }
            }
        }
    }

    /**
     * Sends a GIF.
     *
     * @param giphy The GIF that the user selected.
     */
    fun onSendGiphy(giphy: Giphy) {
        applicationScope.launch {
            runCatchingCancellable {
                sendGiphyMessageUseCase(
                    chatId = chatId,
                    srcMp4 = giphy.mp4Src,
                    srcWebp = giphy.webpSrc,
                    sizeMp4 = giphy.mp4Size.toLong(),
                    sizeWebp = giphy.webpSize.toLong(),
                    width = giphy.width,
                    height = giphy.height,
                    title = giphy.title,
                )
            }.onFailure { Timber.e(it, "Failed to send the GIF") }
        }
    }

    /**
     * Resumes the paused transfers, so that the attachments that wait are sent.
     */
    fun onResumeTransfers() {
        viewModelScope.launch {
            runCatchingCancellable { pauseTransfersQueueUseCase(false) }
                .onFailure { Timber.e(it, "Failed to resume the transfers") }
        }
    }

    /**
     * Clears the text to apply once the screen has put it in the text field.
     */
    fun onTextToApplyEventConsumed() {
        textToApplyEventChannel.trySend(consumed())
    }

    /**
     * Clears the edit failure once it has been shown.
     */
    fun onMessageCannotBeEditedEventConsumed() {
        messageCannotBeEditedEventChannel.trySend(consumed)
    }

    /**
     * Clears the voice clip upload once the transfers implementation has received it.
     */
    fun onTransferEventConsumed() {
        transferEventChannel.trySend(consumed())
    }

    override fun onCleared() {
        // The recording job is cancelled with the view model scope, so a clip that was not
        // finished must not stay in the cache.
        voiceClipRecording?.let { deleteVoiceClip(it.file) }
        voiceClipRecording = null
        super.onCleared()
    }

    private class VoiceClipRecording(val file: File, val job: Job)

    private sealed interface TypingChange {
        val userHandle: Long

        data class Started(override val userHandle: Long) : TypingChange
        data class Stopped(override val userHandle: Long) : TypingChange
    }

    private data class Settings(
        val isGeolocationEnabled: Boolean,
        val areTransfersPaused: Boolean,
        val isOfflineMode: Boolean,
    )

    private data class Events(
        val textToApplyEvent: StateEventWithContent<String>,
        val messageCannotBeEditedEvent: StateEvent,
        val transferEvent: StateEventWithContent<TransferTriggerEvent>,
    )

    private companion object {
        val TypingTimeout = 5.seconds
        const val VOICE_CLIP_TIME_STAMP_PATTERN = "yyyyMMdd_HHmmss"
    }
}
