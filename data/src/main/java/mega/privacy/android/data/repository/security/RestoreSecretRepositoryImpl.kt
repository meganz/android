package mega.privacy.android.data.repository.security

import com.google.crypto.tink.Aead
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AesGcmKey
import com.google.crypto.tink.aead.AesGcmParameters
import com.google.crypto.tink.util.SecretBytes
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.exception.login.RestoreSecretException
import mega.privacy.android.domain.qualifier.DefaultDispatcher
import mega.privacy.android.domain.repository.security.RestoreSecretRepository
import java.security.GeneralSecurityException
import javax.inject.Inject

/**
 * Implementation of [RestoreSecretRepository] with Tink AES-256-GCM.
 *
 * The wrapped secret has this format:
 * `version (1 byte) || nonce (12 bytes) || ciphertext || tag (16 bytes)`.
 *
 * The key is a raw 32-byte key and not an Android Keystore key, because the key must leave the
 * device to restore the secret on a new device.
 */
internal class RestoreSecretRepositoryImpl @Inject constructor(
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : RestoreSecretRepository {

    override suspend fun generateRestoreSecretKey(): ByteArray =
        withContext(defaultDispatcher) {
            SecretBytes.randomBytes(KEY_SIZE_BYTES).toByteArray(InsecureSecretKeyAccess.get())
        }

    override suspend fun wrapRestoreSecret(
        secret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = withContext(defaultDispatcher) {
        require(key.size == KEY_SIZE_BYTES) { "Key must be $KEY_SIZE_BYTES bytes" }
        val ciphertext = createAead(key).encrypt(
            secret,
            authenticatedData(CURRENT_VERSION, associatedData),
        )
        byteArrayOf(CURRENT_VERSION) + ciphertext
    }

    override suspend fun unwrapRestoreSecret(
        wrappedSecret: ByteArray,
        key: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = withContext(defaultDispatcher) {
        if (wrappedSecret.isEmpty()) throw RestoreSecretException.UnwrapFailed()
        val version = wrappedSecret[0]
        if (version != CURRENT_VERSION) {
            throw RestoreSecretException.UnsupportedVersion(version.toInt() and 0xFF)
        }
        // A key of the wrong size cannot be the key that wrapped the secret, so it is reported
        // the same way as any other wrong key.
        if (key.size != KEY_SIZE_BYTES) throw RestoreSecretException.UnwrapFailed()
        try {
            createAead(key).decrypt(
                wrappedSecret.copyOfRange(1, wrappedSecret.size),
                authenticatedData(version, associatedData),
            )
        } catch (e: GeneralSecurityException) {
            throw RestoreSecretException.UnwrapFailed(e)
        }
    }

    private fun createAead(key: ByteArray): Aead {
        AeadConfig.register()
        val aesGcmKey = AesGcmKey.builder()
            .setParameters(AES_GCM_PARAMETERS)
            .setKeyBytes(SecretBytes.copyFrom(key, InsecureSecretKeyAccess.get()))
            .build()
        return KeysetHandle.newBuilder()
            .addEntry(KeysetHandle.importKey(aesGcmKey).withRandomId().makePrimary())
            .build()
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    // The version byte is authenticated with the caller's associated data, so that a changed
    // version byte makes the unwrap fail even after a later version also uses AES-GCM.
    private fun authenticatedData(version: Byte, associatedData: ByteArray): ByteArray =
        byteArrayOf(version) + associatedData

    companion object {
        private const val KEY_SIZE_BYTES = 32
        private const val CURRENT_VERSION: Byte = 1

        private val AES_GCM_PARAMETERS: AesGcmParameters = AesGcmParameters.builder()
            .setKeySizeBytes(KEY_SIZE_BYTES)
            .setIvSizeBytes(12)
            .setTagSizeBytes(16)
            .setVariant(AesGcmParameters.Variant.NO_PREFIX)
            .build()
    }
}
