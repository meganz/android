package mega.privacy.android.data.mapper.login

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.login.RestoreMaterial
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreMaterialMapperTest {
    private lateinit var underTest: RestoreMaterialMapper

    private val material = RestoreMaterial(
        credentialId = "credential-Ü-1",
        wrappingKey = ByteArray(32) { it.toByte() },
        accessToken = ByteArray(64) { (255 - it).toByte() },
    )

    @BeforeEach
    fun setUp() {
        underTest = RestoreMaterialMapper()
    }

    @Test
    fun `test that the material written by RestoreMaterialBytesMapper is read back`() {
        val bytes = RestoreMaterialBytesMapper()(material)

        assertThat(underTest(bytes)).isEqualTo(material)
    }

    @Test
    fun `test that empty fields are read back`() {
        val empty = RestoreMaterial(
            credentialId = "",
            wrappingKey = byteArrayOf(),
            accessToken = byteArrayOf(),
        )
        val bytes = RestoreMaterialBytesMapper()(empty)

        assertThat(underTest(bytes)).isEqualTo(empty)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideUnreadableBytes")
    fun `test that invoke returns null when the bytes are unreadable`(
        @Suppress("UNUSED_PARAMETER") description: String,
        bytes: ByteArray,
    ) {
        assertThat(underTest(bytes)).isNull()
    }

    private fun provideUnreadableBytes(): Stream<Arguments> {
        val valid = RestoreMaterialBytesMapper()(material)
        return Stream.of(
            Arguments.of("empty", byteArrayOf()),
            Arguments.of("unknown version", valid.copyOf().also { it[0] = 2 }),
            Arguments.of("version 0", valid.copyOf().also { it[0] = 0 }),
            Arguments.of("version only", byteArrayOf(RESTORE_MATERIAL_FORMAT_VERSION)),
            Arguments.of("truncated", valid.copyOf(valid.size - 1)),
            Arguments.of("trailing bytes", valid + byteArrayOf(0)),
            Arguments.of(
                "negative length",
                byteArrayOf(RESTORE_MATERIAL_FORMAT_VERSION, -1, -1, -1, -1),
            ),
            Arguments.of(
                "length larger than the data",
                byteArrayOf(RESTORE_MATERIAL_FORMAT_VERSION, 0, 0, 0, 10, 1, 2),
            ),
            Arguments.of(
                "invalid UTF-8 credential id",
                byteArrayOf(
                    RESTORE_MATERIAL_FORMAT_VERSION,
                    0, 0, 0, 1, 0xC3.toByte(),
                    0, 0, 0, 0,
                    0, 0, 0, 0,
                ),
            ),
            Arguments.of("random bytes", ByteArray(40) { (it * 37 + 1).toByte() }),
        )
    }
}
