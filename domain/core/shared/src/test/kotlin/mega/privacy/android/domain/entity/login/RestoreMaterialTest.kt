package mega.privacy.android.domain.entity.login

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class RestoreMaterialTest {

    @Test
    fun `test that equals compares the content of the byte arrays`() {
        val first = createMaterial()
        val second = createMaterial()

        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
    }

    @Test
    fun `test that equals returns false when the wrapping key differs`() {
        assertThat(createMaterial()).isNotEqualTo(createMaterial(wrappingKey = byteArrayOf(9)))
    }

    @Test
    fun `test that equals returns false when the access token differs`() {
        assertThat(createMaterial()).isNotEqualTo(createMaterial(accessToken = byteArrayOf(9)))
    }

    @Test
    fun `test that equals returns false when the credential id differs`() {
        assertThat(createMaterial()).isNotEqualTo(createMaterial(credentialId = "other"))
    }

    @Test
    fun `test that toString does not contain the secret values`() {
        assertThat(createMaterial().toString())
            .isEqualTo("RestoreMaterial(credentialId=credentialId)")
    }

    private fun createMaterial(
        credentialId: String = "credentialId",
        wrappingKey: ByteArray = byteArrayOf(1, 2, 3),
        accessToken: ByteArray = byteArrayOf(4, 5, 6),
    ) = RestoreMaterial(
        credentialId = credentialId,
        wrappingKey = wrappingKey,
        accessToken = accessToken,
    )
}
