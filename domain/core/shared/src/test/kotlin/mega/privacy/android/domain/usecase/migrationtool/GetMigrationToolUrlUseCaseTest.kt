package mega.privacy.android.domain.usecase.migrationtool

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.NullSessionTransferURLException
import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetMigrationToolUrlUseCaseTest {

    private lateinit var underTest: GetMigrationToolUrlUseCase

    private val getSessionTransferURLUseCase = mock<GetSessionTransferURLUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetMigrationToolUrlUseCase(
            getSessionTransferURLUseCase = getSessionTransferURLUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getSessionTransferURLUseCase)
    }

    @Test
    fun `test that invoke returns the session transfer URL for the migration tool path`() =
        runTest {
            val url = "https://mega.nz/#sitetransfer!abc"
            whenever(getSessionTransferURLUseCase("mtool")).thenReturn(url)

            assertThat(underTest()).isEqualTo(url)
        }

    @Test
    fun `test that invoke throws when the session transfer URL cannot be created`() = runTest {
        whenever(getSessionTransferURLUseCase("mtool")).thenThrow(NullSessionTransferURLException())

        assertThrows<NullSessionTransferURLException> { underTest() }
    }
}
