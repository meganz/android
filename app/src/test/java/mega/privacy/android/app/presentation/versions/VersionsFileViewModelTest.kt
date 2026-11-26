package mega.privacy.android.app.presentation.versions

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.versions.VersionsFileViewModel
import mega.privacy.android.core.nodecomponents.mapper.message.NodeVersionHistoryRemoveMessageMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.filenode.DeleteNodeVersionsUseCase
import mega.privacy.android.domain.usecase.node.GetNodeContentUriByHandleUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

/**
 * Test class for [VersionsFileViewModel]
 */
@ExtendWith(CoroutineMainDispatcherExtension::class)
@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VersionsFileViewModelTest {

    private lateinit var underTest: VersionsFileViewModel

    private val isNodeInBackupsUseCase = mock<IsNodeInBackupsUseCase>()
    private val getNodeContentUriByHandleUseCase = mock<GetNodeContentUriByHandleUseCase>()
    private val deleteNodeVersionsUseCase = mock<DeleteNodeVersionsUseCase>()
    private val versionHistoryRemoveMessageMapper = mock<NodeVersionHistoryRemoveMessageMapper>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    @BeforeEach
    fun reset() {
        underTest = VersionsFileViewModel(
            isNodeInBackupsUseCase = isNodeInBackupsUseCase,
            getNodeContentUriByHandleUseCase = getNodeContentUriByHandleUseCase,
            deleteNodeVersionsUseCase = deleteNodeVersionsUseCase,
            versionHistoryRemoveMessageMapper = versionHistoryRemoveMessageMapper,
            snackbarEventQueue = snackbarEventQueue,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
        reset(
            isNodeInBackupsUseCase,
            getNodeContentUriByHandleUseCase,
            deleteNodeVersionsUseCase,
            versionHistoryRemoveMessageMapper,
            snackbarEventQueue,
        )
    }

    @Test
    fun `test that the initial state is returned`() = runTest {
        underTest.state.test {
            val state = awaitItem()
            assertThat(state.isNodeInBackups).isFalse()
        }
    }

    @Test
    fun `test that the node is not a backup node by default when the node handle is null`() =
        runTest {
            underTest.init(null)
            underTest.state.test {
                assertThat(awaitItem().isNodeInBackups).isFalse()
            }

            verifyNoInteractions(isNodeInBackupsUseCase)
        }

    @ParameterizedTest(name = "is node in backups: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that the node can be a backup node when initialized`(isNodeInBackups: Boolean) =
        runTest {
            whenever(isNodeInBackupsUseCase(any())).thenReturn(isNodeInBackups)

            underTest.init(123456L)
            underTest.state.test {
                assertThat(awaitItem().isNodeInBackups).isEqualTo(isNodeInBackups)
            }
        }

    @Test
    fun `test that the action bar delete button is hidden when there are no versions selected`() =
        runTest {
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            underTest.init(123456L)
            val expected = underTest.showDeleteVersionsButton(
                selectedVersions = 0,
                isCurrentVersionSelected = false,
            )
            assertThat(expected).isFalse()
        }

    @ParameterizedTest(name = "when isNodeInBackups is {0} and isCurrentVersionSelected is {1}, show delete versions button is {2}")
    @MethodSource("provideDeleteParameters")
    fun `test that the visibility of the action bar delete button is handled when there are versions selected`(
        isNodeInBackups: Boolean,
        isCurrentVersionSelected: Boolean,
        showDeleteVersionsButton: Boolean,
    ) = runTest {
        whenever(isNodeInBackupsUseCase(any())).thenReturn(isNodeInBackups)

        underTest.init(123456L)
        val expected = underTest.showDeleteVersionsButton(
            selectedVersions = 1,
            isCurrentVersionSelected = isCurrentVersionSelected,
        )
        assertThat(expected).isEqualTo(showDeleteVersionsButton)
    }

    /**
     * Provides parameters for the test concerning the "Delete" button visibility
     *
     * The parameters are ordered into:
     * 1. Is Node in Backups
     * 2. Is Current Version Selected
     * 3. Show Delete Versions Button
     */
    private fun provideDeleteParameters() = Stream.of(
        Arguments.of(true, true, false),
        Arguments.of(true, false, true),
        Arguments.of(false, true, true),
        Arguments.of(false, false, true),
    )

    @Test
    fun `test that the action bar revert button is hidden when there are no versions selected`() =
        runTest {
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)
            underTest.init(123456L)
            val expected = underTest.showRevertVersionButton(
                selectedVersions = 0,
                isCurrentVersionSelected = false,
            )
            assertThat(expected).isFalse()
        }

    @ParameterizedTest(name = "when isNodeInBackups is {0} and isCurrentVersionSelected is {1}, show revert version button is {2}")
    @MethodSource("provideRevertParameters")
    fun `test that the visibility of the action bar revert button is handled when there is only one version selected`(
        isNodeInBackups: Boolean,
        isCurrentVersionSelected: Boolean,
        showRevertVersionButton: Boolean,
    ) = runTest {
        whenever(isNodeInBackupsUseCase(any())).thenReturn(isNodeInBackups)

        underTest.init(123456L)
        val expected = underTest.showRevertVersionButton(
            selectedVersions = 1,
            isCurrentVersionSelected = isCurrentVersionSelected,
        )
        assertThat(expected).isEqualTo(showRevertVersionButton)
    }

    /**
     * Provides parameters for the test concerning the "Revert" button visibility
     *
     * The parameters are ordered into:
     * 1. Is Node in Backups
     * 2. Is Current Version Selected
     * 3. Show Revert Version Button
     */
    private fun provideRevertParameters() = Stream.of(
        Arguments.of(true, true, false),
        Arguments.of(true, false, false),
        Arguments.of(false, true, false),
        Arguments.of(false, false, true),
    )

    @Test
    fun `test that the action bar revert button is hidden when there are more than one version selected`() =
        runTest {
            whenever(isNodeInBackupsUseCase(any())).thenReturn(false)

            underTest.init(123456L)
            val expected = underTest.showRevertVersionButton(
                selectedVersions = 2,
                isCurrentVersionSelected = false,
            )
            assertThat(expected).isFalse()
        }

    @Test
    fun `test that getNodeContentUriByHandleUseCase is invoked and returns as expected`() =
        runTest {
            val paramHandle = 1L
            val expectedContentUri = NodeContentUri.RemoteContentUri("", false)
            whenever(getNodeContentUriByHandleUseCase(paramHandle)).thenReturn(expectedContentUri)
            val actual = underTest.getNodeContentUri(paramHandle)
            assertThat(actual).isEqualTo(expectedContentUri)
            verify(getNodeContentUriByHandleUseCase).invoke(paramHandle)
        }

    @Test
    fun `test that deleteVersionHistory deletes the versions and queues the success message`() =
        runTest {
            whenever(versionHistoryRemoveMessageMapper(null)).thenReturn(SUCCESS_MESSAGE)

            underTest.deleteVersionHistory(NODE_HANDLE)

            verify(deleteNodeVersionsUseCase).invoke(NodeId(NODE_HANDLE))
            verify(snackbarEventQueue).queueMessage(SUCCESS_MESSAGE)
        }

    @Test
    fun `test that deleteVersionHistory queues the error message when the deletion fails`() =
        runTest {
            val error = RuntimeException("delete failed")
            deleteNodeVersionsUseCase.stub { onBlocking { invoke(any()) } doThrow error }
            whenever(versionHistoryRemoveMessageMapper(error)).thenReturn(ERROR_MESSAGE)

            underTest.deleteVersionHistory(NODE_HANDLE)

            verify(snackbarEventQueue).queueMessage(ERROR_MESSAGE)
        }

    companion object {
        private const val NODE_HANDLE = 123456L
        private const val SUCCESS_MESSAGE = "Previous versions deleted"
        private const val ERROR_MESSAGE = "Previous versions not deleted"
    }
}
