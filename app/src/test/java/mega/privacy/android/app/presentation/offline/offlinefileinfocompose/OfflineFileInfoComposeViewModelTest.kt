package mega.privacy.android.app.presentation.offline.offlinefileinfocompose

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.usecase.MonitorThemeModeUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineAudioMetadataUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineFileInformationByIdUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodeUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class OfflineFileInfoComposeViewModelTest {

    private lateinit var underTest: OfflineFileInfoComposeViewModel
    private val getOfflineFileInformationByIdUseCase = mock<GetOfflineFileInformationByIdUseCase>()
    private val getOfflineAudioMetadataUseCase = mock<GetOfflineAudioMetadataUseCase>()
    private val removeOfflineNodeUseCase = mock<RemoveOfflineNodeUseCase>()
    private val monitorThemeModeUseCase = mock<MonitorThemeModeUseCase>()

    @TempDir
    lateinit var temporaryFolder: File

    @BeforeEach
    fun initStubCommon() {
        runBlocking {
            stubCommon()
        }
    }

    private fun stubCommon() {
        val offlineFile = File(temporaryFolder, "OfflineFile.jpg")
        offlineFile.createNewFile()
        whenever(monitorThemeModeUseCase()) doReturn flowOf(ThemeMode.System)
    }

    private fun TestScope.initUnderTest() {
        underTest = OfflineFileInfoComposeViewModel(
            nodeHandle = 1L,
            getOfflineFileInformationByIdUseCase = getOfflineFileInformationByIdUseCase,
            getOfflineAudioMetadataUseCase = getOfflineAudioMetadataUseCase,
            removeOfflineNodeUseCase = removeOfflineNodeUseCase,
            monitorThemeModeUseCase = monitorThemeModeUseCase,
            applicationScope = this,
        )
    }

    @Test
    fun `test that initial state is returned`() = runTest {
        initUnderTest()
        underTest.uiState.test {
            val initial = awaitItem()
            assertThat(initial.offlineFileInformation).isNull()
            assertThat(initial.isLoading).isTrue()
        }
    }

    @Test
    fun `test that removeOfflineNodeUseCase is invoked when removeFromOffline is called`() =
        runTest {
            initUnderTest()
            underTest.removeFromOffline()
            advanceUntilIdle()

            verify(removeOfflineNodeUseCase).invoke(NodeId(1))
        }

    @Test
    fun `test that error event is sent when node is null`() = runTest {
        whenever(getOfflineFileInformationByIdUseCase(NodeId(any()), any())) doReturn null

        initUnderTest()
        val event = underTest.uiState.value.errorEvent
        assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
        val content = (event as StateEventWithContentTriggered).content
        assertThat(content).isTrue()
    }

    @Test
    fun `test that theme mode is updated when monitorThemeModeUseCase emits`() = runTest {
        whenever(monitorThemeModeUseCase()) doReturn flowOf(ThemeMode.Dark)

        initUnderTest()

        underTest.uiState.test {
            assertThat(awaitItem().themeMode).isEqualTo(ThemeMode.Dark)
        }
    }

    @Test
    fun `test that audio metadata is set when the offline file has audio tags`() = runTest {
        val information = offlineFileInformation()
        val metadata = AudioMetadata(title = "Title", artist = "Artist", album = "Album")
        whenever(getOfflineFileInformationByIdUseCase(NodeId(1L), true)) doReturn information
        whenever(getOfflineAudioMetadataUseCase(information)) doReturn metadata

        initUnderTest()
        advanceUntilIdle()

        assertThat(underTest.uiState.value.audioMetadata).isEqualTo(metadata)
    }

    @Test
    fun `test that the offline file is still shown when reading the audio tags fails`() = runTest {
        val information = offlineFileInformation()
        whenever(getOfflineFileInformationByIdUseCase(NodeId(1L), true)) doReturn information
        whenever(getOfflineAudioMetadataUseCase(information)) doThrow RuntimeException()

        initUnderTest()
        advanceUntilIdle()

        val state = underTest.uiState.value
        assertThat(state.offlineFileInformation).isEqualTo(information)
        assertThat(state.audioMetadata).isNull()
        assertThat(state.errorEvent).isNotInstanceOf(StateEventWithContentTriggered::class.java)
    }

    private fun offlineFileInformation() = OfflineFileInformation(
        nodeInfo = OtherOfflineNodeInformation(
            id = 1,
            path = "/",
            name = "song.mp3",
            handle = "1",
            isFolder = false,
            lastModifiedTime = null,
            parentId = -1,
        ),
        absolutePath = "/data/offline/song.mp3",
    )

    @AfterEach
    fun resetMocks() {
        reset(
            getOfflineFileInformationByIdUseCase,
            getOfflineAudioMetadataUseCase,
            removeOfflineNodeUseCase,
            monitorThemeModeUseCase,
        )
    }
}