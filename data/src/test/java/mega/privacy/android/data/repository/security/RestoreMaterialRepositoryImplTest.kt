package mega.privacy.android.data.repository.security

import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.BlockStoreGateway
import mega.privacy.android.data.mapper.login.RestoreMaterialBytesMapper
import mega.privacy.android.data.mapper.login.RestoreMaterialMapper
import mega.privacy.android.domain.entity.login.RestoreMaterial
import mega.privacy.android.domain.exception.login.RestoreMaterialException
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreMaterialRepositoryImplTest {
    private lateinit var underTest: RestoreMaterialRepositoryImpl

    private val blockStoreGateway = mock<BlockStoreGateway>()
    private val restoreMaterialBytesMapper = mock<RestoreMaterialBytesMapper>()
    private val restoreMaterialMapper = mock<RestoreMaterialMapper>()

    private val key = "mega_restore_material"
    private val bytes = byteArrayOf(1, 2, 3)
    private val material = RestoreMaterial(
        credentialId = "credentialId",
        wrappingKey = byteArrayOf(4, 5, 6),
        accessToken = byteArrayOf(7, 8, 9),
    )

    @BeforeAll
    fun setUp() {
        underTest = RestoreMaterialRepositoryImpl(
            blockStoreGateway = blockStoreGateway,
            restoreMaterialBytesMapper = restoreMaterialBytesMapper,
            restoreMaterialMapper = restoreMaterialMapper,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() = runTest {
        reset(blockStoreGateway, restoreMaterialBytesMapper, restoreMaterialMapper)
        whenever(blockStoreGateway.storeBytes(any(), any(), any())).thenReturn(bytes.size)
        whenever(blockStoreGateway.deleteBytes(any())).thenReturn(true)
    }

    @ParameterizedTest(name = "end to end encryption available: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that saveRestoreMaterial sets the cloud backup flag to the end to end encryption availability`(
        isEndToEndEncryptionAvailable: Boolean,
    ) = runTest {
        whenever(blockStoreGateway.isEndToEndEncryptionAvailable())
            .thenReturn(isEndToEndEncryptionAvailable)
        whenever(restoreMaterialBytesMapper(material)).thenReturn(bytes)

        underTest.saveRestoreMaterial(material)

        verify(blockStoreGateway).storeBytes(
            key = key,
            bytes = bytes,
            shouldBackupToCloud = isEndToEndEncryptionAvailable,
        )
    }

    @Test
    fun `test that saveRestoreMaterial throws RestoreMaterialException when the platform fails`() =
        runTest {
            whenever(blockStoreGateway.isEndToEndEncryptionAvailable()).thenReturn(true)
            whenever(restoreMaterialBytesMapper(material)).thenReturn(bytes)
            whenever(blockStoreGateway.storeBytes(any(), any(), any()))
                .thenAnswer { throw apiException() }

            val exception = assertThrows<RestoreMaterialException> {
                underTest.saveRestoreMaterial(material)
            }
            assertThat(exception.cause).isInstanceOf(ApiException::class.java)
        }

    @Test
    fun `test that getRestoreMaterial returns the mapped material`() = runTest {
        whenever(blockStoreGateway.retrieveBytes(key)).thenReturn(bytes)
        whenever(restoreMaterialMapper(bytes)).thenReturn(material)

        assertThat(underTest.getRestoreMaterial()).isEqualTo(material)
    }

    @Test
    fun `test that getRestoreMaterial returns null when no entry is stored`() = runTest {
        whenever(blockStoreGateway.retrieveBytes(key)).thenReturn(null)

        assertThat(underTest.getRestoreMaterial()).isNull()
        verify(restoreMaterialMapper, never()).invoke(any())
    }

    @Test
    fun `test that getRestoreMaterial returns null when the entry is unreadable`() = runTest {
        whenever(blockStoreGateway.retrieveBytes(key)).thenReturn(bytes)
        whenever(restoreMaterialMapper(bytes)).thenReturn(null)

        assertThat(underTest.getRestoreMaterial()).isNull()
    }

    @Test
    fun `test that getRestoreMaterial throws RestoreMaterialException when the platform fails`() =
        runTest {
            whenever(blockStoreGateway.retrieveBytes(any())).thenAnswer { throw apiException() }

            assertThrows<RestoreMaterialException> { underTest.getRestoreMaterial() }
        }

    @Test
    fun `test that deleteRestoreMaterial deletes the entry`() = runTest {
        underTest.deleteRestoreMaterial()

        verify(blockStoreGateway).deleteBytes(key)
    }

    @Test
    fun `test that deleteRestoreMaterial throws RestoreMaterialException when the platform fails`() =
        runTest {
            whenever(blockStoreGateway.deleteBytes(any())).thenAnswer { throw apiException() }

            assertThrows<RestoreMaterialException> { underTest.deleteRestoreMaterial() }
        }

    @Test
    fun `test that refreshRestoreMaterialCloudBackupPolicy stores the entry on the device only when end to end encryption is unavailable`() =
        runTest {
            whenever(blockStoreGateway.isEndToEndEncryptionAvailable()).thenReturn(false)
            whenever(blockStoreGateway.retrieveBytes(key)).thenReturn(bytes)

            underTest.refreshRestoreMaterialCloudBackupPolicy()

            verify(blockStoreGateway).storeBytes(
                key = key,
                bytes = bytes,
                shouldBackupToCloud = false,
            )
        }

    @Test
    fun `test that refreshRestoreMaterialCloudBackupPolicy does not store when end to end encryption is available`() =
        runTest {
            whenever(blockStoreGateway.isEndToEndEncryptionAvailable()).thenReturn(true)

            underTest.refreshRestoreMaterialCloudBackupPolicy()

            verify(blockStoreGateway, never()).retrieveBytes(any())
            verify(blockStoreGateway, never()).storeBytes(any(), any(), any())
        }

    @Test
    fun `test that refreshRestoreMaterialCloudBackupPolicy does not store when no entry is stored`() =
        runTest {
            whenever(blockStoreGateway.isEndToEndEncryptionAvailable()).thenReturn(false)
            whenever(blockStoreGateway.retrieveBytes(key)).thenReturn(null)

            underTest.refreshRestoreMaterialCloudBackupPolicy()

            verify(blockStoreGateway, never()).storeBytes(any(), any(), any())
        }

    @Test
    fun `test that refreshRestoreMaterialCloudBackupPolicy throws RestoreMaterialException when the platform fails`() =
        runTest {
            whenever(blockStoreGateway.isEndToEndEncryptionAvailable())
                .thenAnswer { throw apiException() }

            assertThrows<RestoreMaterialException> {
                underTest.refreshRestoreMaterialCloudBackupPolicy()
            }
        }

    @Test
    fun `test that an exception that is not from the platform is not mapped`() = runTest {
        whenever(blockStoreGateway.retrieveBytes(key)).thenAnswer { throw IllegalStateException() }

        assertThrows<IllegalStateException> { underTest.getRestoreMaterial() }
        verify(restoreMaterialMapper, never()).invoke(any())
    }

    private fun apiException() = ApiException(Status(CommonStatusCodes.INTERNAL_ERROR))
}
