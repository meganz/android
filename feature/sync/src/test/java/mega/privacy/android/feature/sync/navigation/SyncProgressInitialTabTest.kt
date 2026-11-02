package mega.privacy.android.feature.sync.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressInitialTabTest {

    @Test
    fun `test that toSyncItemProgressTab maps each initial tab to the tab of the same name`() {
        SyncProgressInitialTab.entries.forEach { initialTab ->
            assertThat(initialTab.toSyncItemProgressTab().name).isEqualTo(initialTab.name)
        }
    }
}
