package mega.privacy.android.data.mapper.login

import mega.privacy.android.domain.entity.login.RestoreMaterial
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import javax.inject.Inject

/**
 * Maps the bytes kept in Block Store to a [RestoreMaterial], in the format that
 * [RestoreMaterialBytesMapper] writes.
 *
 * Returns null if the bytes are not in that format or have a different version, because the
 * entry can come from another app version on the old device. A caller then treats the material
 * as missing.
 */
internal class RestoreMaterialMapper @Inject constructor() {

    operator fun invoke(bytes: ByteArray): RestoreMaterial? {
        val buffer = ByteBuffer.wrap(bytes)
        if (!buffer.hasRemaining() || buffer.get() != RESTORE_MATERIAL_FORMAT_VERSION) return null
        val credentialId = buffer.readField() ?: return null
        val wrappingKey = buffer.readField() ?: return null
        val accessToken = buffer.readField() ?: return null
        if (buffer.hasRemaining()) return null
        return try {
            RestoreMaterial(
                credentialId = credentialId.decodeToString(throwOnInvalidSequence = true),
                wrappingKey = wrappingKey,
                accessToken = accessToken,
            )
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private fun ByteBuffer.readField(): ByteArray? {
        if (remaining() < Int.SIZE_BYTES) return null
        val size = getInt()
        if (size < 0 || size > remaining()) return null
        return ByteArray(size).also { get(it) }
    }
}
