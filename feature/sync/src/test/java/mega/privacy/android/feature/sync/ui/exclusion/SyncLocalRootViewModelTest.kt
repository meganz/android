package mega.privacy.android.feature.sync.ui.exclusion

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.RemoteFolder
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.usecase.sync.GetFolderPairsUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncLocalRootViewModelTest {

    private val getFolderPairsUseCase = mock<GetFolderPairsUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    @BeforeEach
    fun resetMocks() {
        reset(getFolderPairsUseCase, snackbarEventQueue)
    }

    @Test
    fun `test that init finds the local root of the sync`() = runTest {
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doReturn listOf(folderPair(1L, "/other"), folderPair(7L, "/root"))
        }

        underTest(syncId = 7L).state.test {
            assertThat(awaitItem()).isEqualTo(SyncLocalRootState.Found(UriPath("/root")))
        }
        verifyNoInteractions(snackbarEventQueue)
    }

    @Test
    fun `test that init reports NotFound when no folder pair has the sync id`() = runTest {
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doReturn listOf(folderPair(1L, "/other"))
        }

        underTest(syncId = 7L).state.test {
            assertThat(awaitItem()).isEqualTo(SyncLocalRootState.NotFound)
        }
        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    @Test
    fun `test that init reports NotFound when the folder pairs cannot be read`() = runTest {
        getFolderPairsUseCase.stub {
            onBlocking { invoke() } doThrow RuntimeException()
        }

        underTest(syncId = 7L).state.test {
            assertThat(awaitItem()).isEqualTo(SyncLocalRootState.NotFound)
        }
        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    private fun underTest(syncId: Long) = SyncLocalRootViewModel(
        syncId = syncId,
        getFolderPairsUseCase = getFolderPairsUseCase,
        snackbarEventQueue = snackbarEventQueue,
    )

    private fun folderPair(id: Long, localFolderPath: String) = FolderPair(
        id = id,
        syncType = SyncType.TYPE_TWOWAY,
        pairName = "pair",
        localFolderPath = localFolderPath,
        remoteFolder = RemoteFolder(id = NodeId(1L), name = "remote"),
        syncStatus = SyncStatus.SYNCED,
    )
}
