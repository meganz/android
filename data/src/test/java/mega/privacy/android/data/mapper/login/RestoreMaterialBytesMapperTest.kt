package mega.privacy.android.data.mapper.login

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.login.RestoreMaterial
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class RestoreMaterialBytesMapperTest {
    private lateinit var underTest: RestoreMaterialBytesMapper

    @BeforeEach
    fun setUp() {
        underTest = RestoreMaterialBytesMapper()
    }

    @Test
    fun `test that the material is written with the version and length prefixed fields`() {
        val material = RestoreMaterial(
            credentialId = "id",
            wrappingKey = byteArrayOf(1, 2, 3),
            accessToken = byteArrayOf(4),
        )

        val actual = underTest(material)

        assertThat(actual).isEqualTo(
            byteArrayOf(
                RESTORE_MATERIAL_FORMAT_VERSION,
                0, 0, 0, 2, 'i'.code.toByte(), 'd'.code.toByte(),
                0, 0, 0, 3, 1, 2, 3,
                0, 0, 0, 1, 4,
            )
        )
    }

    @Test
    fun `test that empty fields are written with a zero length`() {
        val material = RestoreMaterial(
            credentialId = "",
            wrappingKey = byteArrayOf(),
            accessToken = byteArrayOf(),
        )

        val actual = underTest(material)

        assertThat(actual).isEqualTo(
            byteArrayOf(RESTORE_MATERIAL_FORMAT_VERSION, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        )
    }
}
