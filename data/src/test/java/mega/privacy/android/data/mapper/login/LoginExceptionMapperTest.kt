package mega.privacy.android.data.mapper.login

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.exception.LoginBlockedAccount
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.LoginMultiFactorAuthRequired
import mega.privacy.android.domain.exception.LoginRequireValidation
import mega.privacy.android.domain.exception.LoginTooManyAttempts
import mega.privacy.android.domain.exception.LoginUnknownStatus
import mega.privacy.android.domain.exception.LoginWrongEmailOrPassword
import mega.privacy.android.domain.exception.LoginWrongMultiFactorAuth
import nz.mega.sdk.MegaError
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.stream.Stream

class LoginExceptionMapperTest {

    private lateinit var underTest: LoginExceptionMapper

    @BeforeEach
    fun setUp() {
        underTest = LoginExceptionMapper()
    }

    @ParameterizedTest(name = "when the error code is {0}")
    @MethodSource("provideParameters")
    fun `test that invoke returns the login exception of the error code`(
        errorCode: Int,
        expected: Class<*>,
    ) {
        assertThat(underTest(megaError(errorCode), "login")).isInstanceOf(expected)
    }

    @Test
    fun `test that invoke stores the request name when the error is unknown`() {
        val result = underTest(megaError(MegaError.API_EINTERNAL), "fastLogin")

        assertThat((result as LoginUnknownStatus).megaException.methodName).isEqualTo("fastLogin")
    }

    private fun megaError(code: Int) = mock<MegaError> { on { errorCode } doReturn code }

    companion object {
        @JvmStatic
        fun provideParameters(): Stream<Arguments> = Stream.of(
            Arguments.of(MegaError.API_ESID, LoginLoggedOutFromOtherLocation::class.java),
            Arguments.of(MegaError.API_EFAILED, LoginWrongMultiFactorAuth::class.java),
            Arguments.of(MegaError.API_EEXPIRED, LoginWrongMultiFactorAuth::class.java),
            Arguments.of(MegaError.API_EMFAREQUIRED, LoginMultiFactorAuthRequired::class.java),
            Arguments.of(MegaError.API_ENOENT, LoginWrongEmailOrPassword::class.java),
            Arguments.of(MegaError.API_ETOOMANY, LoginTooManyAttempts::class.java),
            Arguments.of(MegaError.API_EINCOMPLETE, LoginRequireValidation::class.java),
            Arguments.of(MegaError.API_EBLOCKED, LoginBlockedAccount::class.java),
            Arguments.of(MegaError.API_EINTERNAL, LoginUnknownStatus::class.java),
        )
    }
}
