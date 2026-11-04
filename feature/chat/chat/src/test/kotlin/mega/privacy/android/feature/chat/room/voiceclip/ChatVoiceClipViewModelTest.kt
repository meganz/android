package mega.privacy.android.feature.chat.room.voiceclip

import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.transfer.TransferAppData
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.repository.VoiceClipPlayerRepository
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipAudioUsageUseCase
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipCacheFileUseCase
import mega.privacy.android.domain.usecase.chat.message.PlayVoiceClipUseCase
import mega.privacy.android.domain.usecase.chat.message.UpdateDoesNotExistInMessageUseCase
import mega.privacy.android.domain.usecase.proximity.KeepScreenOffWhileNearUseCase
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.DownloadNodeInBatchUseCase
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatVoiceClipViewModelTest {

    private lateinit var underTest: ChatVoiceClipViewModel
    private lateinit var applicationScope: CoroutineScope
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var proximity: MutableSharedFlow<ProximitySensorState>

    @TempDir
    lateinit var cacheFolder: File

    private val getVoiceClipCacheFileUseCase = mock<GetVoiceClipCacheFileUseCase>()
    private val downloadNodeInBatchUseCase = mock<DownloadNodeInBatchUseCase>()
    private val updateDoesNotExistInMessageUseCase = mock<UpdateDoesNotExistInMessageUseCase>()
    private val getVoiceClipAudioUsageUseCase = mock<GetVoiceClipAudioUsageUseCase>()
    private val monitorProximityUseCase = mock<MonitorProximityUseCase>()
    private val keepScreenOffWhileNearUseCase = mock<KeepScreenOffWhileNearUseCase>()
    private val player = FakeVoiceClipPlayerRepository()

    @BeforeEach
    fun setUp() {
        reset(
            getVoiceClipCacheFileUseCase,
            downloadNodeInBatchUseCase,
            updateDoesNotExistInMessageUseCase,
            getVoiceClipAudioUsageUseCase,
            monitorProximityUseCase,
            keepScreenOffWhileNearUseCase,
        )
        player.playbacks.clear()
        proximity = MutableSharedFlow()
        whenever(getVoiceClipCacheFileUseCase(any())).thenAnswer {
            File(cacheFolder, it.getArgument<String>(0))
        }
        whenever(monitorProximityUseCase()).thenReturn(proximity)
        wheneverBlocking { getVoiceClipAudioUsageUseCase(isNearEar = false) }
            .thenReturn(VoiceClipAudioUsage.Media)
        wheneverBlocking { getVoiceClipAudioUsageUseCase(isNearEar = true) }
            .thenReturn(VoiceClipAudioUsage.VoiceCommunication)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        viewModelStore = ViewModelStore()
        underTest = ChatVoiceClipViewModel(
            getVoiceClipCacheFileUseCase = getVoiceClipCacheFileUseCase,
            downloadNodeInBatchUseCase = downloadNodeInBatchUseCase,
            updateDoesNotExistInMessageUseCase = updateDoesNotExistInMessageUseCase,
            playVoiceClipUseCase = PlayVoiceClipUseCase(player),
            getVoiceClipAudioUsageUseCase = getVoiceClipAudioUsageUseCase,
            monitorProximityUseCase = monitorProximityUseCase,
            keepScreenOffWhileNearUseCase = keepScreenOffWhileNearUseCase,
            durationInSecondsTextMapper = DurationInSecondsTextMapper(),
            ioDispatcher = UnconfinedTestDispatcher(),
            applicationScope = applicationScope,
            chatId = CHAT_ID,
        ).also { viewModelStore.put("voiceClip", it) }
    }

    @AfterEach
    fun tearDown() {
        viewModelStore.clear()
        applicationScope.cancel()
    }

    @Test
    fun `test that onVoiceClipShown loads the voice clip without a download when the file is in the cache`() =
        runTest {
            val message = voiceClipMessage()
            cacheFile(message)

            underTest.onVoiceClipShown(message)

            assertThat(voiceClip(MSG_ID)).isEqualTo(loaded(position = null, timestamp = "0:30"))
            verify(downloadNodeInBatchUseCase, never()).invoke(any(), any(), anyOrNull(), any())
        }

    @Test
    fun `test that onVoiceClipShown downloads the voice clip in a batch when the file is not in the cache`() =
        runTest {
            val message = voiceClipMessage()
            whenever(downloadNodeInBatchUseCase(any(), any(), anyOrNull(), any()))
                .thenReturn(flowOf(TransferEvent.TransferFinishEvent(mock(), null)))

            underTest.onVoiceClipShown(message)

            verify(downloadNodeInBatchUseCase).invoke(
                node = message.fileNode,
                destinationPath = "${cacheFolder.path}${File.separator}",
                appData = listOf(TransferAppData.VoiceClip),
                isHighPriority = true,
            )
            assertThat(voiceClip(MSG_ID)).isEqualTo(loaded(position = null, timestamp = "0:30"))
        }

    @Test
    fun `test that onVoiceClipShown shows the download progress while the voice clip downloads`() =
        runTest {
            val events = MutableSharedFlow<TransferEvent>()
            whenever(downloadNodeInBatchUseCase(any(), any(), anyOrNull(), any()))
                .thenReturn(events)

            underTest.onVoiceClipShown(voiceClipMessage())

            assertThat(voiceClip(MSG_ID)).isEqualTo(VoiceClipUiState.Loading(0f))
        }

    @Test
    fun `test that onVoiceClipShown marks the voice clip as not available when the download fails`() =
        runTest {
            whenever(downloadNodeInBatchUseCase(any(), any(), anyOrNull(), any())).thenReturn(
                flowOf(TransferEvent.TransferFinishEvent(mock(), mock()))
            )

            underTest.onVoiceClipShown(voiceClipMessage())

            assertThat(voiceClip(MSG_ID)).isEqualTo(VoiceClipUiState.Unavailable)
            verify(updateDoesNotExistInMessageUseCase).invoke(CHAT_ID, MSG_ID)
        }

    @Test
    fun `test that onVoiceClipShown marks the voice clip as not available when the message has no file`() =
        runTest {
            underTest.onVoiceClipShown(voiceClipMessage(exists = false))

            assertThat(voiceClip(MSG_ID)).isEqualTo(VoiceClipUiState.Unavailable)
            verify(downloadNodeInBatchUseCase, never()).invoke(any(), any(), anyOrNull(), any())
        }

    @Test
    fun `test that onVoiceClipShown does not load the voice clip when the message is sending`() =
        runTest {
            underTest.onVoiceClipShown(voiceClipMessage(status = ChatMessageStatus.SENDING))

            assertThat(voiceClip(MSG_ID)).isNull()
            verify(downloadNodeInBatchUseCase, never()).invoke(any(), any(), anyOrNull(), any())
        }

    @Test
    fun `test that onVoiceClipShown downloads the voice clip once when the row is shown again`() =
        runTest {
            whenever(downloadNodeInBatchUseCase(any(), any(), anyOrNull(), any()))
                .thenReturn(MutableSharedFlow())
            val message = voiceClipMessage()

            underTest.onVoiceClipShown(message)
            underTest.onVoiceClipShown(message)

            verify(downloadNodeInBatchUseCase).invoke(any(), any(), anyOrNull(), any())
        }

    @Test
    fun `test that onPlayOrPauseClick plays the voice clip from the start as media`() = runTest {
        val message = loadedMessage()

        underTest.onPlayOrPauseClick(message)
        player.last.positions.send(2.seconds)

        assertThat(player.last.file).isEqualTo(File(cacheFolder, message.name))
        assertThat(player.last.startPosition).isEqualTo(Duration.ZERO)
        assertThat(player.last.usage).isEqualTo(VoiceClipAudioUsage.Media)
        assertThat(voiceClip(MSG_ID))
            .isEqualTo(loaded(position = 2.seconds, isPlaying = true, timestamp = "0:02"))
    }

    @Test
    fun `test that onPlayOrPauseClick pauses the voice clip that plays`() = runTest {
        val message = loadedMessage()
        underTest.onPlayOrPauseClick(message)
        player.last.positions.send(2.seconds)

        underTest.onPlayOrPauseClick(message)

        assertThat(player.last.isCancelled).isTrue()
        assertThat(voiceClip(MSG_ID))
            .isEqualTo(loaded(position = 2.seconds, isPlaying = false, timestamp = "0:02"))
    }

    @Test
    fun `test that onPlayOrPauseClick resumes a paused voice clip from its position`() = runTest {
        val message = loadedMessage()
        underTest.onPlayOrPauseClick(message)
        player.last.positions.send(2.seconds)
        underTest.onPlayOrPauseClick(message)

        underTest.onPlayOrPauseClick(message)

        assertThat(player.playbacks).hasSize(2)
        assertThat(player.last.startPosition).isEqualTo(2.seconds)
    }

    @Test
    fun `test that onPlayOrPauseClick pauses the other voice clip when a voice clip starts`() =
        runTest {
            val first = loadedMessage(msgId = MSG_ID)
            val second = loadedMessage(msgId = OTHER_MSG_ID)
            underTest.onPlayOrPauseClick(first)
            val firstPlayback = player.last
            firstPlayback.positions.send(2.seconds)

            underTest.onPlayOrPauseClick(second)

            assertThat(firstPlayback.isCancelled).isTrue()
            assertThat(voiceClip(MSG_ID))
                .isEqualTo(loaded(position = 2.seconds, isPlaying = false, timestamp = "0:02"))
            assertThat(player.last.file).isEqualTo(File(cacheFolder, second.name))
        }

    @Test
    fun `test that the voice clip shows its duration again when it plays to the end`() = runTest {
        val message = loadedMessage()
        underTest.onPlayOrPauseClick(message)
        player.last.positions.send(29.seconds)

        player.last.positions.close()

        assertThat(voiceClip(MSG_ID)).isEqualTo(loaded(position = null, timestamp = "0:30"))
    }

    @Test
    fun `test that the voice clip is marked as not available when the player cannot play the file`() =
        runTest {
            val message = loadedMessage()
            underTest.onPlayOrPauseClick(message)

            player.last.positions.close(IOException("Cannot play"))

            assertThat(voiceClip(MSG_ID)).isEqualTo(VoiceClipUiState.Unavailable)
            verify(updateDoesNotExistInMessageUseCase).invoke(CHAT_ID, MSG_ID)
        }

    @Test
    fun `test that the voice clip stops without a change of availability when the playback fails after it started`() =
        runTest {
            val message = loadedMessage()
            underTest.onPlayOrPauseClick(message)
            player.last.positions.send(2.seconds)

            player.last.positions.close(IOException("Playback error"))

            assertThat(voiceClip(MSG_ID)).isEqualTo(loaded(position = null, timestamp = "0:30"))
            verify(updateDoesNotExistInMessageUseCase, never()).invoke(any(), any())
        }

    @Test
    fun `test that onPlayOrPauseClick marks the voice clip as not available when the file is not in the cache`() =
        runTest {
            val message = loadedMessage()
            File(cacheFolder, message.name).delete()

            underTest.onPlayOrPauseClick(message)

            assertThat(player.playbacks).isEmpty()
            assertThat(voiceClip(MSG_ID)).isEqualTo(VoiceClipUiState.Unavailable)
        }

    @Test
    fun `test that onSeek moves the position of a voice clip that does not play`() = runTest {
        val message = loadedMessage()

        underTest.onSeek(message, 0.5f)

        assertThat(voiceClip(MSG_ID))
            .isEqualTo(loaded(position = 15.seconds, timestamp = "0:15"))
        underTest.onPlayOrPauseClick(message)
        assertThat(player.last.startPosition).isEqualTo(15.seconds)
    }

    @Test
    fun `test that onSeek plays the voice clip that plays from the new position`() = runTest {
        val message = loadedMessage()
        underTest.onPlayOrPauseClick(message)
        val firstPlayback = player.last
        firstPlayback.positions.send(2.seconds)

        underTest.onSeek(message, 0.5f)

        assertThat(firstPlayback.isCancelled).isTrue()
        assertThat(player.last.startPosition).isEqualTo(15.seconds)
        assertThat(player.last.usage).isEqualTo(VoiceClipAudioUsage.Media)
    }

    @Test
    fun `test that the voice clip plays as voice communication from its position when the phone is near the ear`() =
        runTest {
            val message = loadedMessage()
            underTest.onPlayOrPauseClick(message)
            val firstPlayback = player.last
            firstPlayback.positions.send(4.seconds)

            proximity.emit(ProximitySensorState.Near)

            assertThat(firstPlayback.isCancelled).isTrue()
            assertThat(player.last.startPosition).isEqualTo(4.seconds)
            assertThat(player.last.usage).isEqualTo(VoiceClipAudioUsage.VoiceCommunication)
        }

    @Test
    fun `test that the voice clip does not play again near the ear when the audio usage does not change`() =
        runTest {
            wheneverBlocking { getVoiceClipAudioUsageUseCase(isNearEar = false) }
                .thenReturn(VoiceClipAudioUsage.VoiceCommunication)
            underTest.onPlayOrPauseClick(loadedMessage())

            proximity.emit(ProximitySensorState.Near)

            assertThat(player.playbacks).hasSize(1)
        }

    @Test
    fun `test that the voice clip pauses when the phone moves away from the ear`() = runTest {
        val message = loadedMessage()
        underTest.onPlayOrPauseClick(message)
        proximity.emit(ProximitySensorState.Near)
        player.last.positions.send(4.seconds)

        proximity.emit(ProximitySensorState.Far)

        assertThat(player.last.isCancelled).isTrue()
        assertThat(voiceClip(MSG_ID))
            .isEqualTo(loaded(position = 4.seconds, isPlaying = false, timestamp = "0:04"))
    }

    @Test
    fun `test that the voice clip does not pause when the phone is far from the ear at the start`() =
        runTest {
            underTest.onPlayOrPauseClick(loadedMessage())

            proximity.emit(ProximitySensorState.Far)

            assertThat(player.last.isCancelled).isFalse()
        }

    @Test
    fun `test that the screen turns off near the ear while the voice clip plays`() = runTest {
        underTest.onPlayOrPauseClick(loadedMessage())

        verify(keepScreenOffWhileNearUseCase).invoke()
    }

    @Test
    fun `test that the playback stops when the view model is cleared`() = runTest {
        underTest.onPlayOrPauseClick(loadedMessage())

        viewModelStore.clear()

        assertThat(player.last.isCancelled).isTrue()
    }

    private suspend fun TestScope.voiceClip(msgId: Long): VoiceClipUiState? {
        var state: VoiceClipUiState? = null
        underTest.uiState.test {
            state = expectMostRecentItem().voiceClips[msgId]
        }
        return state
    }

    private fun loaded(
        position: Duration?,
        timestamp: String,
        isPlaying: Boolean = false,
    ) = VoiceClipUiState.Loaded(
        duration = DURATION,
        position = position,
        isPlaying = isPlaying,
        timestamp = timestamp,
    )

    private fun loadedMessage(msgId: Long = MSG_ID): VoiceClipMessage =
        voiceClipMessage(msgId = msgId).also {
            cacheFile(it)
            underTest.onVoiceClipShown(it)
        }

    private fun cacheFile(message: VoiceClipMessage) {
        File(cacheFolder, message.name).writeBytes(ByteArray(message.size.toInt()))
    }

    private fun voiceClipMessage(
        msgId: Long = MSG_ID,
        exists: Boolean = true,
        status: ChatMessageStatus = ChatMessageStatus.SEEN,
    ) = VoiceClipMessage(
        chatId = CHAT_ID,
        msgId = msgId,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = true,
        userHandle = 3L,
        reactions = emptyList(),
        status = status,
        content = null,
        exists = exists,
        rowId = 4L,
        fileNode = mock<ChatDefaultFile>(),
        name = "voice_clip_$msgId.m4a",
        size = 8L,
        duration = DURATION,
    )

    /**
     * Plays nothing. Each playback emits the positions that the test sends, completes when the
     * test closes [Playback.positions], and fails when the test closes it with an exception.
     */
    private class FakeVoiceClipPlayerRepository : VoiceClipPlayerRepository {

        val playbacks = mutableListOf<Playback>()

        val last: Playback
            get() = playbacks.last()

        override fun playVoiceClip(
            file: File,
            startPosition: Duration,
            usage: VoiceClipAudioUsage,
        ): Flow<Duration> {
            val playback = Playback(file, startPosition, usage)
            playbacks.add(playback)
            return playback.positions.consumeAsFlow().onCompletion { cause ->
                playback.isCancelled = cause is CancellationException
            }
        }

        class Playback(
            val file: File,
            val startPosition: Duration,
            val usage: VoiceClipAudioUsage,
        ) {
            val positions = Channel<Duration>(Channel.UNLIMITED)
            var isCancelled = false
        }
    }

    private companion object {
        const val CHAT_ID = 1L
        const val MSG_ID = 2L
        const val OTHER_MSG_ID = 5L
        val DURATION = 30.seconds
    }
}
