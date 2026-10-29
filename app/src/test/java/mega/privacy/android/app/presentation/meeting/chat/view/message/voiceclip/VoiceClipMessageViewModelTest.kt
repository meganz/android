package mega.privacy.android.app.presentation.meeting.chat.view.message.voiceclip

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import app.cash.turbine.Event
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.usecase.cache.GetCacheFileUseCase
import mega.privacy.android.domain.usecase.chat.message.GetVoiceClipAudioUsageUseCase
import mega.privacy.android.domain.usecase.chat.message.UpdateDoesNotExistInMessageUseCase
import mega.privacy.android.domain.usecase.proximity.KeepScreenOffWhileNearUseCase
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.DownloadNodeInBatchUseCase
import org.junit.Rule
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File
import java.util.stream.Stream
import kotlin.time.Duration.Companion.milliseconds

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VoiceClipMessageViewModelTest {

    lateinit var underTest: VoiceClipMessageViewModel

    private val voiceClipMessage = VoiceClipMessage(
        chatId = 1,
        msgId = 1,
        name = "name",
        isMine = true,
        time = 1,
        isDeletable = false,
        isEditable = false,
        status = ChatMessageStatus.SERVER_RECEIVED,
        content = null,
        fileNode = mock<ChatDefaultFile>(),
        size = 1,
        duration = 3000.milliseconds,
        userHandle = 1L,
        reactions = emptyList(),
        exists = true,
        rowId = 765L,
    )

    private val voiceClipPlayer: VoiceClipPlayer = mock()
    private val cacheFile: File = mock()
    private val getCacheFileUseCase: GetCacheFileUseCase = mock()
    private val downloadNodeInBatchUseCase: DownloadNodeInBatchUseCase = mock()
    private val monitorProximityUseCase = mock<MonitorProximityUseCase>()
    private val keepScreenOffWhileNearUseCase = mock<KeepScreenOffWhileNearUseCase>()
    private val getVoiceClipAudioUsageUseCase = mock<GetVoiceClipAudioUsageUseCase>()
    private lateinit var proximityFlow: MutableSharedFlow<ProximitySensorState>
    private val voiceClipPlayResultFlow: MutableSharedFlow<VoiceClipPlayState> = MutableSharedFlow()
    private val durationInSecondsTextMapper: DurationInSecondsTextMapper = mock()
    private val updateDoesNotExistInMessageUseCase =
        mock<UpdateDoesNotExistInMessageUseCase>()

    private val cacheFileParentPath = "parent path"
    private val mockTimestamp = "00:03"

    @get:Rule
    var instantTaskExecutorRule = InstantTaskExecutorRule()

    @BeforeEach
    fun resetMocks() {
        reset(
            downloadNodeInBatchUseCase,
            getCacheFileUseCase,
            voiceClipPlayer,
            durationInSecondsTextMapper,
            updateDoesNotExistInMessageUseCase,
            monitorProximityUseCase,
            keepScreenOffWhileNearUseCase,
            getVoiceClipAudioUsageUseCase,
        )
        proximityFlow = MutableSharedFlow()
        whenever(getCacheFileUseCase(any(), any())).thenReturn(cacheFile)
        whenever(
            downloadNodeInBatchUseCase(
                any(),
                any(),
                any(),
                any()
            )
        ).thenReturn(emptyFlow())
        cacheFile.stub {
            on { exists() }.thenReturn(true)
            on { length() }.thenReturn(voiceClipMessage.size)
        }
        whenever(durationInSecondsTextMapper(anyOrNull())).thenReturn(mockTimestamp)
        whenever(monitorProximityUseCase()).thenReturn(proximityFlow)
        getVoiceClipAudioUsageUseCase.stub {
            onBlocking { invoke(any()) }.thenReturn(VoiceClipAudioUsage.Media)
        }
    }

    @BeforeEach
    fun setupUnderTest() {
        underTest = VoiceClipMessageViewModel(
            downloadNodeInBatchUseCase = downloadNodeInBatchUseCase,
            getCacheFileUseCase = getCacheFileUseCase,
            voiceClipPlayer = voiceClipPlayer,
            durationInSecondsTextMapper = durationInSecondsTextMapper,
            updateDoesNotExistInMessageUseCase = updateDoesNotExistInMessageUseCase,
            monitorProximityUseCase = monitorProximityUseCase,
            keepScreenOffWhileNearUseCase = keepScreenOffWhileNearUseCase,
            getVoiceClipAudioUsageUseCase = getVoiceClipAudioUsageUseCase,
        )
    }

    @Test
    fun `test that getUiStateFlow initialise the flow when it is called for the first time`() {
        val msgId = 100L
        underTest.getUiStateFlow(msgId)
        assertThat(underTest.getUiStateFlow(msgId).value.voiceClipMessage).isNull()
    }

    @Test
    fun `test that ui is updated with not available when cache file is not obtained`() = runTest {
        whenever(getCacheFileUseCase(any(), any())).thenReturn(null)
        initUiStateFlow()
        underTest.addVoiceClip(voiceClipMessage)
        testScheduler.advanceUntilIdle()
        underTest.getUiStateFlow(voiceClipMessage.msgId).test {
            val actual = awaitItem()
            assertThat(actual.timestamp).isNull()
            assertThat(actual.loadProgress).isNull()
        }
    }

    @ParameterizedTest(name = "${0}")
    @MethodSource("provideErrorChatMessageStatus")
    fun `test that ui is updated with with not available when chat message status is `(
        status: ChatMessageStatus,
    ) = runTest {
        initUiStateFlow()
        underTest.addVoiceClip(voiceClipMessage.copy(status = status))
        testScheduler.advanceUntilIdle()
        underTest.getUiStateFlow(voiceClipMessage.msgId).test {
            assertThat(awaitItem().timestamp).isNull()
        }
    }

    private fun provideErrorChatMessageStatus() = Stream.of(
        Arguments.of(ChatMessageStatus.SERVER_REJECTED),
        Arguments.of(ChatMessageStatus.SENDING_MANUAL),
        Arguments.of(ChatMessageStatus.SENDING),
    )

    @Test
    fun `test that loading state finishes properly when voice clip has already been downloaded to cache`() =
        runTest {
            initUiStateFlow()
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()
            underTest.getUiStateFlow(voiceClipMessage.msgId).test {
                val state = awaitItem()
                assertThat(state.loadProgress).isNull()
                assertThat(state.timestamp).isEqualTo(mockTimestamp)
            }
        }

    @Test
    fun `test that ui is updated with not available when download throws an exception`() =
        runTest {
            setCacheFileNotExists()
            val downloadNodeResultFlow: MutableSharedFlow<TransferEvent?> = MutableSharedFlow()
            whenever(
                downloadNodeInBatchUseCase(
                    any(),
                    any(),
                    any(),
                    any()
                )
            ).thenReturn(downloadNodeResultFlow.transform {
                if (it == null) {
                    throw RuntimeException("test error")
                } else {
                    emit(it)
                }
            })
            initUiStateFlow()
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()
            downloadNodeResultFlow.emit(null) //this will throw an exception on the transformed flow
            underTest.getUiStateFlow(voiceClipMessage.msgId).test {
                val actual = awaitItem()
                assertThat(actual.timestamp).isNull()
                assertThat(actual.loadProgress).isNull()
            }
        }

    @Test
    fun `test that loading state finishes properly when download completes`() =
        runTest {
            setCacheFileNotExists()
            val endEvent = TransferEvent.TransferFinishEvent(mock(), null)
            whenever(
                downloadNodeInBatchUseCase(
                    any(),
                    any(),
                    any(),
                    any()
                )
            ).thenReturn(
                flowOf(
                    endEvent
                )
            )
            initUiStateFlow()
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()
            underTest.getUiStateFlow(voiceClipMessage.msgId).test {
                val state = (this.cancelAndConsumeRemainingEvents().last() as Event.Item).value
                assertThat(state.loadProgress).isNull()
                assertThat(state.timestamp).isEqualTo(mockTimestamp)
            }
        }

    @Test
    fun `test that voice clip is paused if it is playing and play button is clicked`() = runTest {
        val msgId = 100L
        whenever(voiceClipPlayer.isPlaying(msgId)).thenReturn(true)
        initUiStateFlow()
        testScheduler.advanceUntilIdle()
        underTest.onPlayOrPauseClicked(msgId)
        underTest.getUiStateFlow(msgId).test {
            assertThat(awaitItem().isPlaying).isFalse()
        }
    }

    @Test
    fun `test that voice clip message is played properly when play button is clicked`() = runTest {
        val msgId = voiceClipMessage.msgId
        whenever(voiceClipPlayer.isPlaying(msgId)).thenReturn(false)
        whenever(getCacheFileUseCase(any(), any())).thenReturn(cacheFile)
        initUiStateFlow()
        setCacheFileExists()
        whenever(
            voiceClipPlayer.play(any(), any(), any(), any())
        ).thenReturn(voiceClipPlayResultFlow)
        whenever(voiceClipPlayer.getCurrentPosition(msgId)).thenReturn(0)
        underTest.addVoiceClip(voiceClipMessage)
        testScheduler.advanceUntilIdle()

        underTest.onPlayOrPauseClicked(msgId)

        voiceClipPlayResultFlow.emit(VoiceClipPlayState.Prepared)
        voiceClipPlayResultFlow.emit(VoiceClipPlayState.Playing(1))
        underTest.getUiStateFlow(msgId).test {
            assertThat(awaitItem().isPlaying).isTrue()
        }

        voiceClipPlayResultFlow.emit(VoiceClipPlayState.Playing(2))
        underTest.getUiStateFlow(msgId).test {
            assertThat(awaitItem().isPlaying).isTrue()
        }

        voiceClipPlayResultFlow.emit(VoiceClipPlayState.Completed)
        underTest.getUiStateFlow(msgId).test {
            assertThat(awaitItem().isPlaying).isFalse()
        }
    }

    @Test
    fun `test that ui is updated to not available state when voice clip cache file does not exist and play button is clicked`() =
        runTest {
            val msgId = voiceClipMessage.msgId
            whenever(voiceClipPlayer.isPlaying(msgId)).thenReturn(false)
            whenever(getCacheFileUseCase(any(), any())).thenReturn(null)
            initUiStateFlow()
            whenever(voiceClipPlayer.getCurrentPosition(msgId)).thenReturn(0)
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()

            // action
            underTest.onPlayOrPauseClicked(msgId)

            // verify
            underTest.getUiStateFlow(msgId).test {
                val actual = awaitItem()
                assertThat(actual.timestamp).isNull()
                assertThat(actual.loadProgress).isNull()
            }
        }

    @Test
    fun `test that ui is updated to not available state when play throws exception and play button is clicked`() =
        runTest {
            val msgId = voiceClipMessage.msgId
            whenever(voiceClipPlayer.isPlaying(msgId)).thenReturn(false)
            whenever(getCacheFileUseCase(any(), any())).thenReturn(cacheFile)
            initUiStateFlow()
            setCacheFileExists()
            whenever(
                voiceClipPlayer.play(any(), any(), any(), any())
            ).thenAnswer { throw RuntimeException("voice clip play exception") }
            whenever(voiceClipPlayer.getCurrentPosition(msgId)).thenReturn(0)
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()

            // action
            underTest.onPlayOrPauseClicked(msgId)

            // verify
            underTest.getUiStateFlow(msgId).test {
                val actual = awaitItem()
                assertThat(actual.timestamp).isNull()
                assertThat(actual.loadProgress).isNull()
            }
        }

    @Test
    fun `test that ui is updated to progress when user seek to a position`() =
        runTest {
            val msgId = voiceClipMessage.msgId
            val progress = 0.5f
            val fakeTimestamp = "00:03"
            whenever(durationInSecondsTextMapper(any())).thenReturn(fakeTimestamp)
            initUiStateFlow()
            underTest.addVoiceClip(voiceClipMessage)
            testScheduler.advanceUntilIdle()

            underTest.onSeek(progress, msgId)

            verify(voiceClipPlayer).seekTo(
                key = msgId,
                position = (voiceClipMessage.duration.inWholeMilliseconds * progress).toInt()
            )
            underTest.getUiStateFlow(msgId).test {
                val actual = awaitItem()

                assertThat(actual.playProgress).isEqualTo(Progress(progress))
                assertThat(actual.timestamp).isEqualTo(fakeTimestamp)
            }
        }

    @Test
    fun `test that player seekTo() is not called when duration is missing in the message`() =
        runTest {
            val msgId = voiceClipMessage.msgId
            val progress = 0.5f
            val fakeTimestamp = "00:03"
            whenever(durationInSecondsTextMapper(any())).thenReturn(fakeTimestamp)
            initUiStateFlow()

            testScheduler.advanceUntilIdle()

            underTest.onSeek(progress, msgId)

            verifyNoInteractions(voiceClipPlayer)
        }

    @Test
    fun `test that onPlayOrPauseClicked plays as media and keeps the screen off near the ear`() =
        runTest {
            startPlaying()

            verify(voiceClipPlayer).play(
                key = voiceClipMessage.msgId,
                path = ABSOLUTE_PATH,
                pos = 0,
                usage = VoiceClipAudioUsage.Media,
            )
            verify(getVoiceClipAudioUsageUseCase).invoke(isNearEar = false)
            verify(keepScreenOffWhileNearUseCase).invoke()
            assertThat(proximityFlow.subscriptionCount.value).isEqualTo(1)
        }

    @Test
    fun `test that onPlayOrPauseClicked restarts the voice clip as voice communication when the phone is near the ear`() =
        runTest {
            getVoiceClipAudioUsageUseCase.stub {
                onBlocking { invoke(true) }.thenReturn(VoiceClipAudioUsage.VoiceCommunication)
            }
            whenever(voiceClipPlayer.getCurrentPosition(voiceClipMessage.msgId)).thenReturn(1200)
            startPlaying()

            proximityFlow.emit(ProximitySensorState.Near)

            verify(voiceClipPlayer).play(
                key = voiceClipMessage.msgId,
                path = ABSOLUTE_PATH,
                pos = 1200,
                usage = VoiceClipAudioUsage.VoiceCommunication,
            )
        }

    @Test
    fun `test that onPlayOrPauseClicked does not restart the voice clip near the ear when the usage does not change`() =
        runTest {
            getVoiceClipAudioUsageUseCase.stub {
                onBlocking { invoke(any()) }.thenReturn(VoiceClipAudioUsage.VoiceCommunication)
            }
            startPlaying()

            proximityFlow.emit(ProximitySensorState.Near)

            verify(voiceClipPlayer, times(1)).play(any(), any(), any(), any())
        }

    @Test
    fun `test that onPlayOrPauseClicked pauses the voice clip when the phone moves away from the ear`() =
        runTest {
            startPlaying()

            proximityFlow.emit(ProximitySensorState.Near)
            proximityFlow.emit(ProximitySensorState.Far)

            verify(voiceClipPlayer).pause(voiceClipMessage.msgId)
            assertThat(underTest.getUiStateFlow(voiceClipMessage.msgId).value.isPaused).isTrue()
            assertThat(proximityFlow.subscriptionCount.value).isEqualTo(0)
        }

    @Test
    fun `test that onPlayOrPauseClicked does not pause the voice clip when the phone was not near the ear`() =
        runTest {
            startPlaying()

            proximityFlow.emit(ProximitySensorState.Far)

            verify(voiceClipPlayer, never()).pause(any())
        }

    @Test
    fun `test that onPlayOrPauseClicked stops monitoring the proximity when the voice clip completes`() =
        runTest {
            startPlaying()

            voiceClipPlayResultFlow.emit(VoiceClipPlayState.Completed)

            assertThat(proximityFlow.subscriptionCount.value).isEqualTo(0)
        }

    private suspend fun startPlaying() {
        val msgId = voiceClipMessage.msgId
        whenever(voiceClipPlayer.isPlaying(msgId)).thenReturn(false, true)
        whenever(voiceClipPlayer.play(any(), any(), any(), any())).thenReturn(voiceClipPlayResultFlow)
        setCacheFileExists()
        initUiStateFlow()
        underTest.addVoiceClip(voiceClipMessage).join()

        underTest.onPlayOrPauseClicked(msgId).join()
    }

    private fun setCacheFileNotExists() {
        cacheFile.stub {
            on { exists() }.thenReturn(false)
            on { parent }.thenReturn(cacheFileParentPath)
        }
    }

    private fun setCacheFileExists() {
        cacheFile.stub {
            on { exists() }.thenReturn(true)
            on { parent }.thenReturn(cacheFileParentPath)
            on { absolutePath }.thenReturn(ABSOLUTE_PATH)
        }
    }

    /**
     * Call the [VoiceClipMessageViewModel.getUiStateFlow] method to initialise the flow
     */
    private fun initUiStateFlow() {
        underTest.getUiStateFlow(voiceClipMessage.msgId)
    }

    private companion object {
        const val ABSOLUTE_PATH = "absolute path"
    }
}
