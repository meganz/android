package mega.privacy.android.domain.usecase.permisison

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.repository.PermissionRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HasRecordAudioPermissionUseCaseTest {

    private lateinit var underTest: HasRecordAudioPermissionUseCase

    private val permissionRepository = mock<PermissionRepository>()

    @BeforeAll
    fun setUp() {
        underTest = HasRecordAudioPermissionUseCase(permissionRepository = permissionRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(permissionRepository)
    }

    @ParameterizedTest(name = "hasPermission: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke returns the record audio permission of the repository`(
        hasPermission: Boolean,
    ) {
        whenever(permissionRepository.hasRecordAudioPermission()).thenReturn(hasPermission)

        assertThat(underTest()).isEqualTo(hasPermission)
    }
}
