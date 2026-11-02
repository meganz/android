package mega.privacy.android.feature.sync.navigation

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssueTarget
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.SyncSettingsNavKey
import mega.privacy.android.navigation.destination.SyncStalledIssueResolutionNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncProgressNavigatorTest {

    private val navigationHandler = mock<NavigationHandler>()
    private val key = SyncProgressNavKey(syncId = 42L, initialTab = SyncProgressInitialTab.Issues)
    private var upgradeCalls = 0

    private lateinit var underTest: SyncProgressNavigator

    @BeforeEach
    fun setUp() {
        reset(navigationHandler)
        upgradeCalls = 0
        underTest = SyncProgressNavigator(
            key = key,
            navigationHandler = navigationHandler,
            openUpgradeAccountPage = { upgradeCalls++ },
        )
    }

    @Test
    fun `test that back goes back one screen`() {
        underTest.back()

        verify(navigationHandler).back()
    }

    @Test
    fun `test that openIssue opens the resolution of the issue for the sync of the target`() {
        underTest.openIssue(SyncItemIssueTarget(syncId = 7L, issueId = "issue-3"))

        verify(navigationHandler).navigate(
            SyncStalledIssueResolutionNavKey(issueId = "issue-3", syncId = 7L),
            null,
        )
    }

    @Test
    fun `test that openSettings opens the sync settings`() {
        underTest.openSettings()

        verify(navigationHandler).navigate(SyncSettingsNavKey, null)
    }

    @Test
    fun `test that openUpgrade calls the upgrade callback when called`() {
        underTest.openUpgrade()

        assertThat(upgradeCalls).isEqualTo(1)
        verifyNoInteractions(navigationHandler)
    }

    @Test
    fun `test that closed removes the key of the screen and does not go back`() {
        underTest.closed()

        verify(navigationHandler).remove(key)
        verify(navigationHandler, never()).back()
    }
}
