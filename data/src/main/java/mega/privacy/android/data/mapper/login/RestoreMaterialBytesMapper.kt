package mega.privacy.android.data.mapper.login

import mega.privacy.android.domain.entity.login.RestoreMaterial
import java.nio.ByteBuffer
import javax.inject.Inject

/**
 * Version of the byte format written by [RestoreMaterialBytesMapper] and read by
 * [RestoreMaterialMapper]. The material can be read by an older or newer app version on the new
 * device, so a format change must use a new version.
 */
internal const val RESTORE_MATERIAL_FORMAT_VERSION: Byte = 1

/**
 * Maps a [RestoreMaterial] to the bytes kept in Block Store.
 *
 * The format is one version byte, followed by the credential ID as UTF-8, the wrapping key and the
 * access token. Each of these 3 fields has a prefix with its length in bytes, as a big-endian
 * 4-byte integer.
 */
internal class RestoreMaterialBytesMapper @Inject constructor() {

    operator fun invoke(material: RestoreMaterial): ByteArray {
        val fields = listOf(
            material.credentialId.encodeToByteArray(),
            material.wrappingKey,
            material.accessToken,
        )
        val buffer = ByteBuffer.allocate(
            Byte.SIZE_BYTES + fields.sumOf { Int.SIZE_BYTES + it.size }
        )
        buffer.put(RESTORE_MATERIAL_FORMAT_VERSION)
        fields.forEach { buffer.putInt(it.size).put(it) }
        return buffer.array()
    }
}
