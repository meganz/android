package mega.privacy.android.data.facade

import com.google.android.gms.auth.blockstore.BlockstoreClient
import com.google.android.gms.auth.blockstore.DeleteBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import kotlinx.coroutines.tasks.await
import mega.privacy.android.data.gateway.BlockStoreGateway
import javax.inject.Inject

/**
 * [BlockStoreGateway] implementation backed by [BlockstoreClient].
 */
internal class BlockStoreFacade @Inject constructor(
    private val blockstoreClient: BlockstoreClient,
) : BlockStoreGateway {

    override suspend fun isEndToEndEncryptionAvailable(): Boolean =
        blockstoreClient.isEndToEndEncryptionAvailable().await()

    override suspend fun storeBytes(
        key: String,
        bytes: ByteArray,
        shouldBackupToCloud: Boolean,
    ): Int = blockstoreClient.storeBytes(
        StoreBytesData.Builder()
            .setKey(key)
            .setBytes(bytes)
            .setShouldBackupToCloud(shouldBackupToCloud)
            .build()
    ).await()

    override suspend fun retrieveBytes(key: String): ByteArray? =
        blockstoreClient.retrieveBytes(
            RetrieveBytesRequest.Builder()
                .setKeys(listOf(key))
                .build()
        ).await().blockstoreDataMap[key]?.bytes

    override suspend fun deleteBytes(key: String): Boolean =
        blockstoreClient.deleteBytes(
            DeleteBytesRequest.Builder()
                .setKeys(listOf(key))
                .build()
        ).await()
}
