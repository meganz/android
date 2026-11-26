package mega.privacy.android.feature.sync.domain.usecase.sync

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class StopSyncUseCaseImplTest {

    private lateinit var underTest: StopSyncUseCaseImpl

    private val removeFolderPairUseCase = mock<RemoveFolderPairUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = StopSyncUseCaseImpl(removeFolderPairUseCase = removeFolderPairUseCase)
    }

    @BeforeEach
    fun resetMocks() {
        reset(removeFolderPairUseCase)
    }

    @Test
    fun `test that invoke removes the folder pair of the sync`() = runTest {
        underTest(syncId = 5L)

        verify(removeFolderPairUseCase).invoke(5L)
    }

    @Test
    fun `test that invoke throws when removing the folder pair fails`() = runTest {
        whenever(removeFolderPairUseCase(5L)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(syncId = 5L) }
    }
}
