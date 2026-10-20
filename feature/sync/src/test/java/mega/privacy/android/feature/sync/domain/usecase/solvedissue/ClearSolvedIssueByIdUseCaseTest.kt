package mega.privacy.android.feature.sync.domain.usecase.solvedissue

import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.sync.domain.repository.SyncSolvedIssuesRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class ClearSolvedIssueByIdUseCaseTest {

    private val syncSolvedIssuesRepository = mock<SyncSolvedIssuesRepository>()

    private lateinit var underTest: ClearSolvedIssueByIdUseCase

    @BeforeAll
    fun setUp() {
        underTest = ClearSolvedIssueByIdUseCase(syncSolvedIssuesRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(syncSolvedIssuesRepository)
    }

    @Test
    fun `test that invoke removes the solved issue with the given id through the repository`() =
        runTest {
            underTest(7)

            verify(syncSolvedIssuesRepository, times(1)).removeById(7)
        }

    @Test
    fun `test that invoke does not clear the other solved issues`() = runTest {
        underTest(7)

        verify(syncSolvedIssuesRepository, never()).clear()
        verify(syncSolvedIssuesRepository, never()).removeBySyncId(any())
    }

    @Test
    fun `test that invoke does not read the solved issues before removing one`() = runTest {
        underTest(7)

        verify(syncSolvedIssuesRepository, never()).monitorSolvedIssues()
    }

    @Test
    fun `test that invoke throws when the repository fails to remove the solved issue`() =
        runTest {
            whenever(syncSolvedIssuesRepository.removeById(7)).thenThrow(IllegalStateException("db"))

            assertThrows<IllegalStateException> { underTest(7) }
        }
}
