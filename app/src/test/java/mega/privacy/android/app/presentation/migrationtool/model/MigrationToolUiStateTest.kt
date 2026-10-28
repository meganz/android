package mega.privacy.android.app.presentation.migrationtool.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MigrationToolUiStateTest {

    @Test
    fun `test that toString does not contain the url`() {
        val url = "https://mega.nz/#sitetransfer!abc"

        assertThat(MigrationToolUiState.Ready(url).toString()).doesNotContain(url)
    }
}
