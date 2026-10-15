package mega.privacy.android.data.repository.security

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.exception.login.RestoreSecretException
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreSecretRepositoryImplTest {
    private lateinit var underTest: RestoreSecretRepositoryImpl

    private val secret = "opaque restore secret".toByteArray()
    private val associatedData = "credential-id|user-handle".toByteArray()

    @BeforeAll
    fun setUp() {
        underTest = RestoreSecretRepositoryImpl(
            defaultDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `test that generateRestoreSecretKey returns a 32 byte key`() = runTest {
        assertThat(underTest.generateRestoreSecretKey()).hasLength(32)
    }

    @Test
    fun `test that generateRestoreSecretKey returns a different key on each call`() = runTest {
        val first = underTest.generateRestoreSecretKey()
        val second = underTest.generateRestoreSecretKey()

        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `test that unwrapRestoreSecret returns the secret that wrapRestoreSecret wrapped`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)

            val actual = underTest.unwrapRestoreSecret(wrapped, key, associatedData)

            assertThat(actual).isEqualTo(secret)
        }

    @Test
    fun `test that unwrapRestoreSecret returns an empty secret when an empty secret was wrapped`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(ByteArray(0), key, associatedData)

            val actual = underTest.unwrapRestoreSecret(wrapped, key, associatedData)

            assertThat(actual).isEmpty()
        }

    @Test
    fun `test that unwrapRestoreSecret returns the secret when the associated data is empty`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(secret, key, ByteArray(0))

            val actual = underTest.unwrapRestoreSecret(wrapped, key, ByteArray(0))

            assertThat(actual).isEqualTo(secret)
        }

    @Test
    fun `test that wrapRestoreSecret returns a different wrapped secret on each call`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()

            val first = underTest.wrapRestoreSecret(secret, key, associatedData)
            val second = underTest.wrapRestoreSecret(secret, key, associatedData)

            assertThat(first).isNotEqualTo(second)
        }

    @Test
    fun `test that wrapRestoreSecret starts the wrapped secret with version 1`() = runTest {
        val key = underTest.generateRestoreSecretKey()

        val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)

        assertThat(wrapped[0]).isEqualTo(1.toByte())
        assertThat(wrapped).hasLength(1 + 12 + secret.size + 16)
    }

    @Test
    fun `test that wrapRestoreSecret throws when the key is not 32 bytes`() = runTest {
        assertThrows<IllegalArgumentException> {
            underTest.wrapRestoreSecret(secret, ByteArray(16), associatedData)
        }
    }

    @Test
    fun `test that unwrapRestoreSecret throws UnwrapFailed when the key is wrong`() = runTest {
        val wrapped = underTest.wrapRestoreSecret(
            secret,
            underTest.generateRestoreSecretKey(),
            associatedData,
        )

        assertThrows<RestoreSecretException.UnwrapFailed> {
            underTest.unwrapRestoreSecret(
                wrapped,
                underTest.generateRestoreSecretKey(),
                associatedData,
            )
        }
    }

    @Test
    fun `test that unwrapRestoreSecret throws UnwrapFailed when the key is not 32 bytes`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)

            assertThrows<RestoreSecretException.UnwrapFailed> {
                underTest.unwrapRestoreSecret(wrapped, key.copyOf(16), associatedData)
            }
        }

    @Test
    fun `test that unwrapRestoreSecret throws UnwrapFailed when the associated data is wrong`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)

            assertThrows<RestoreSecretException.UnwrapFailed> {
                underTest.unwrapRestoreSecret(wrapped, key, "other-context".toByteArray())
            }
        }

    @ParameterizedTest(name = "at index {0}")
    @ValueSource(ints = [1, 12, 13, -1])
    fun `test that unwrapRestoreSecret throws UnwrapFailed when a byte of the wrapped secret is flipped`(
        index: Int,
    ) = runTest {
        val key = underTest.generateRestoreSecretKey()
        val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)
        val position = if (index < 0) wrapped.size + index else index
        wrapped[position] = (wrapped[position].toInt() xor 0x01).toByte()

        assertThrows<RestoreSecretException.UnwrapFailed> {
            underTest.unwrapRestoreSecret(wrapped, key, associatedData)
        }
    }

    @Test
    fun `test that unwrapRestoreSecret throws UnwrapFailed when the wrapped secret is truncated`() =
        runTest {
            val key = underTest.generateRestoreSecretKey()
            val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)

            assertThrows<RestoreSecretException.UnwrapFailed> {
                underTest.unwrapRestoreSecret(wrapped.copyOf(10), key, associatedData)
            }
        }

    @Test
    fun `test that unwrapRestoreSecret throws UnwrapFailed when the wrapped secret is empty`() =
        runTest {
            assertThrows<RestoreSecretException.UnwrapFailed> {
                underTest.unwrapRestoreSecret(
                    ByteArray(0),
                    underTest.generateRestoreSecretKey(),
                    associatedData,
                )
            }
        }

    @ParameterizedTest(name = "version {0}")
    @ValueSource(ints = [0, 2, 255])
    fun `test that unwrapRestoreSecret throws UnsupportedVersion when the version is unknown`(
        version: Int,
    ) = runTest {
        val key = underTest.generateRestoreSecretKey()
        val wrapped = underTest.wrapRestoreSecret(secret, key, associatedData)
        wrapped[0] = version.toByte()

        val exception = assertThrows<RestoreSecretException.UnsupportedVersion> {
            underTest.unwrapRestoreSecret(wrapped, key, associatedData)
        }
        assertThat(exception.version).isEqualTo(version)
    }
}
