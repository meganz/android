package mega.privacy.android.domain.entity.login

/**
 * Secret material that moves to a new device together with the restore credential, so that the
 * app can sign the user in again without interaction.
 *
 * @property credentialId ID of the restore credential that the material belongs to. The material
 * outlives an uninstall but the restore credential does not, so a caller must treat material with
 * a different [credentialId] as stale.
 * @property wrappingKey Key that wraps the secret kept by the server
 * @property accessToken Token that gives access to the wrapped secret on the server
 */
class RestoreMaterial(
    val credentialId: String,
    val wrappingKey: ByteArray,
    val accessToken: ByteArray,
) {

    override fun equals(other: Any?): Boolean =
        this === other || other is RestoreMaterial &&
                credentialId == other.credentialId &&
                wrappingKey.contentEquals(other.wrappingKey) &&
                accessToken.contentEquals(other.accessToken)

    override fun hashCode(): Int {
        var result = credentialId.hashCode()
        result = 31 * result + wrappingKey.contentHashCode()
        result = 31 * result + accessToken.contentHashCode()
        return result
    }

    // Leave out the key and the token because this string can be written to logs and crash
    // reports.
    override fun toString(): String = "RestoreMaterial(credentialId=$credentialId)"
}
