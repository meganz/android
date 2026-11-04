package mega.privacy.android.app.presentation.sessiontransfer.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SessionTransferLinkStateTest {

    @Test
    fun `test that Ready toString does not contain the link`() {
        val link = "https://mega.app/#sitetransfer!key!session!mtool"

        assertThat(SessionTransferLinkState.Ready(link).toString()).doesNotContain("sitetransfer")
    }
}
