package mega.privacy.android.domain.usecase.avatar

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.AvatarRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetUserAvatarUseCaseTest {
    private lateinit var underTest: GetUserAvatarUseCase

    private val avatarRepository = mock<AvatarRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetUserAvatarUseCase(avatarRepository = avatarRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(avatarRepository)
    }

    @Test
    fun `test that invoke returns the avatar file from the repository`() = runTest {
        val expected = File("avatar")
        whenever(avatarRepository.getAvatarFile(USER_HANDLE, false)).thenReturn(expected)

        val actual = underTest(USER_HANDLE)

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `test that invoke passes skipCache to the repository`() = runTest {
        whenever(avatarRepository.getAvatarFile(USER_HANDLE, true)).thenReturn(File("avatar"))

        underTest(USER_HANDLE, skipCache = true)

        verify(avatarRepository).getAvatarFile(USER_HANDLE, true)
    }

    private companion object {
        const val USER_HANDLE = 123L
    }
}
