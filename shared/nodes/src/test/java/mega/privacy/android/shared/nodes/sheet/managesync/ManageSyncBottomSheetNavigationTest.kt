package mega.privacy.android.shared.nodes.sheet.managesync

import androidx.navigation3.runtime.NavKey
import mega.privacy.android.navigation.destination.SyncExclusionsNavKey
import mega.privacy.android.navigation.destination.SyncSettingsNavKey
import org.junit.jupiter.api.Test
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock

class ManageSyncBottomSheetNavigationTest {

    private val sheet = ManageSyncBottomSheetNavKey(syncId = 7L)
    private val remove = mock<(NavKey) -> Unit>()
    private val navigate = mock<(NavKey) -> Unit>()

    @Test
    fun `test that openManageSyncOption removes the sheet before it opens the exclusions`() {
        openManageSyncOption(sheet, SyncExclusionsNavKey(7L), remove, navigate)

        inOrder(remove, navigate) {
            verify(remove).invoke(sheet)
            verify(navigate).invoke(SyncExclusionsNavKey(7L))
        }
    }

    @Test
    fun `test that openManageSyncOption removes the sheet before it opens the sync settings`() {
        openManageSyncOption(sheet, SyncSettingsNavKey, remove, navigate)

        inOrder(remove, navigate) {
            verify(remove).invoke(sheet)
            verify(navigate).invoke(SyncSettingsNavKey)
        }
    }
}
