package mega.privacy.android.feature.clouddrive.navigation

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.MyMenuRubbishBinNavigationItemEvent
import mega.privacy.mobile.analytics.event.RubbishBinBottomNavigationItemEvent
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RubbishBinNavItemTest {
    private val underTest = RubbishBinNavItem()

    @Test
    fun `test that id is stable`() {
        assertThat(underTest.id).isEqualTo("rubbish_bin")
    }

    @Test
    fun `test that preferred slot is None`() {
        assertThat(underTest.preferredSlot).isEqualTo(PreferredSlot.None)
    }

    @Test
    fun `test that item is flagged with the customisable bottom navigation feature`() {
        assertThat(underTest.feature).isEqualTo(ApiFeatures.CustomisableBottomNavigation)
    }

    @Test
    fun `test that destination is the rubbish bin root nav key`() {
        assertThat(underTest.destination).isEqualTo(RubbishBinNavKey())
    }

    @Test
    fun `test that item is not available offline`() {
        assertThat(underTest.availableOffline).isFalse()
    }

    @Test
    fun `test that badge is null`() {
        assertThat(underTest.badge).isNull()
    }

    @Test
    fun `test that label is the rubbish bin string`() {
        assertThat(underTest.label).isEqualTo(sharedR.string.general_section_rubbish_bin)
    }

    @Test
    fun `test that analytics event identifier is the rubbish bin bottom navigation event`() {
        assertThat(underTest.analyticsEventIdentifier)
            .isEqualTo(RubbishBinBottomNavigationItemEvent)
    }

    @Test
    fun `test that drawer analytics event identifier is the rubbish bin drawer event`() {
        assertThat(underTest.drawerAnalyticsEventIdentifier)
            .isEqualTo(MyMenuRubbishBinNavigationItemEvent)
    }
}
