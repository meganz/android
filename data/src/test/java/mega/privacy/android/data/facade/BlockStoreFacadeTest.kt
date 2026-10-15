package mega.privacy.android.data.facade

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.auth.blockstore.BlockstoreClient
import com.google.android.gms.auth.blockstore.DeleteBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesResponse
import com.google.android.gms.auth.blockstore.StoreBytesData
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BlockStoreFacadeTest {
    private lateinit var underTest: BlockStoreFacade

    private val blockstoreClient = mock<BlockstoreClient>()

    private val key = "key"
    private val bytes = byteArrayOf(1, 2, 3)

    @Before
    fun setUp() {
        underTest = BlockStoreFacade(blockstoreClient = blockstoreClient)
    }

    @Test
    fun `test that isEndToEndEncryptionAvailable returns the client result`() = runTest {
        whenever(blockstoreClient.isEndToEndEncryptionAvailable()).thenReturn(Tasks.forResult(true))

        assertThat(underTest.isEndToEndEncryptionAvailable()).isTrue()
    }

    @Test
    fun `test that storeBytes sends the key, the bytes and the cloud backup flag`() = runTest {
        whenever(blockstoreClient.storeBytes(any())).thenReturn(Tasks.forResult(bytes.size))

        val actual = underTest.storeBytes(key = key, bytes = bytes, shouldBackupToCloud = false)

        assertThat(actual).isEqualTo(bytes.size)
        argumentCaptor<StoreBytesData> {
            verify(blockstoreClient).storeBytes(capture())
            assertThat(firstValue.key).isEqualTo(key)
            assertThat(firstValue.bytes).isEqualTo(bytes)
            assertThat(firstValue.shouldBackupToCloud()).isFalse()
        }
    }

    @Test
    fun `test that retrieveBytes returns the bytes stored under the key`() = runTest {
        val data = mock<RetrieveBytesResponse.BlockstoreData> {
            on { bytes } doReturn bytes
        }
        val response = mock<RetrieveBytesResponse> {
            on { blockstoreDataMap } doReturn mapOf(key to data)
        }
        whenever(blockstoreClient.retrieveBytes(any<RetrieveBytesRequest>()))
            .thenReturn(Tasks.forResult(response))

        assertThat(underTest.retrieveBytes(key)).isEqualTo(bytes)
        argumentCaptor<RetrieveBytesRequest> {
            verify(blockstoreClient).retrieveBytes(capture())
            assertThat(firstValue.keys).containsExactly(key)
        }
    }

    @Test
    fun `test that retrieveBytes returns null when no entry exists for the key`() = runTest {
        val response = mock<RetrieveBytesResponse> {
            on { blockstoreDataMap } doReturn emptyMap()
        }
        whenever(blockstoreClient.retrieveBytes(any<RetrieveBytesRequest>()))
            .thenReturn(Tasks.forResult(response))

        assertThat(underTest.retrieveBytes(key)).isNull()
    }

    @Test
    fun `test that deleteBytes deletes the key`() = runTest {
        whenever(blockstoreClient.deleteBytes(any())).thenReturn(Tasks.forResult(true))

        assertThat(underTest.deleteBytes(key)).isTrue()
        argumentCaptor<DeleteBytesRequest> {
            verify(blockstoreClient).deleteBytes(capture())
            assertThat(firstValue.keys).containsExactly(key)
        }
    }

    @Test
    fun `test that a failed task throws the task exception`() {
        val exception = ApiException(Status(CommonStatusCodes.INTERNAL_ERROR))
        whenever(blockstoreClient.isEndToEndEncryptionAvailable())
            .thenReturn(Tasks.forException(exception))

        val actual = assertThrows(ApiException::class.java) {
            runTest { underTest.isEndToEndEncryptionAvailable() }
        }
        assertThat(actual.statusCode).isEqualTo(CommonStatusCodes.INTERNAL_ERROR)
    }
}
