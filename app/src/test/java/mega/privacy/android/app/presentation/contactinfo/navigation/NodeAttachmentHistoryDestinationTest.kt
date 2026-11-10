package mega.privacy.android.app.presentation.contactinfo.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.transparent.TransparentMetadata
import mega.privacy.android.navigation.destination.NodeAttachmentHistoryNavKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeAttachmentHistoryDestinationTest {

    private val underTest: (NavKey) -> NavEntry<NavKey> =
        entryProvider {
            nodeAttachmentHistoryDestination(
                navigationHandler = mock<NavigationHandler>(),
                transferHandler = mock<TransferHandler>(),
            )
        }

    /**
     * A transparent entry renders as an overlay above the scene beneath it, which composes the
     * Compose shared files screen a second time while a pop onto it settles.
     */
    @Test
    fun `test that the shared files entry is not transparent`() {
        val entry = underTest(NodeAttachmentHistoryNavKey(chatId = 1L))

        assertThat(entry.metadata).doesNotContainKey(TransparentMetadata.KEY)
    }
}
