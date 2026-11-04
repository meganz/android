package mega.privacy.android.app.presentation.sessiontransfer.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class SessionTransferTargetTest {

    @ParameterizedTest(name = "input \"{0}\" gives path \"{1}\" and origin \"{2}\"")
    @CsvSource(
        "https://20221-sitetransfer-other-account.developers.mega.co.nz/d, d, https://20221-sitetransfer-other-account.developers.mega.co.nz",
        "https://test.developers.mega.co.nz/#pro, pro, https://test.developers.mega.co.nz",
        "http://localhost:8080/fm/account/, fm/account, http://localhost:8080",
        "https://test.developers.mega.co.nz, '', https://test.developers.mega.co.nz",
        "'  https://test.developers.mega.co.nz/d  ', d, https://test.developers.mega.co.nz",
        "HTTPS://test.developers.mega.co.nz/d, d, https://test.developers.mega.co.nz",
        "test.developers.mega.co.nz/d, d, https://test.developers.mega.co.nz",
        "mtool, mtool,",
        "fm/account, fm/account,",
        "/cookie, cookie,",
        "#pro, pro,",
        "'', '',",
    )
    fun `test that parse returns the path and the origin of the input`(
        input: String,
        path: String,
        origin: String?,
    ) {
        assertThat(SessionTransferTarget.parse(input))
            .isEqualTo(SessionTransferTarget(path = path, origin = origin))
    }

    @Test
    fun `test that retarget replaces the host of the SDK link when an origin is set`() {
        val underTest = SessionTransferTarget(path = "d", origin = "https://test.developers.mega.co.nz")

        assertThat(underTest.retarget("https://mega.app/#sitetransfer!key!session!d"))
            .isEqualTo("https://test.developers.mega.co.nz/#sitetransfer!key!session!d")
    }

    @Test
    fun `test that retarget keeps the SDK link when no origin is set`() {
        val link = "https://mega.app/#sitetransfer!key!session!mtool"

        assertThat(SessionTransferTarget(path = "mtool", origin = null).retarget(link))
            .isEqualTo(link)
    }

    @Test
    fun `test that retarget keeps the SDK link when the link has no fragment`() {
        val link = "https://mega.app/"

        assertThat(SessionTransferTarget(path = "", origin = "https://test.mega.co.nz").retarget(link))
            .isEqualTo(link)
    }
}
