package mega.privacy.android.feature.devicecenter.navigation

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.destination.DeviceCenterNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.DeviceCentreBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuDeviceCentreNavigationItemEvent
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeviceCentreNavItemTest {
    private val underTest = DeviceCentreNavItem()

    @Test
    fun `test that id is stable`() {
        assertThat(underTest.id).isEqualTo("device_centre")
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
    fun `test that destination is the device centre nav key`() {
        assertThat(underTest.destination).isEqualTo(DeviceCenterNavKey)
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
    fun `test that label is the device centre string`() {
        assertThat(underTest.label).isEqualTo(sharedR.string.general_section_device_centre)
    }

    @Test
    fun `test that analytics event identifier is the device centre bottom navigation event`() {
        assertThat(underTest.analyticsEventIdentifier)
            .isEqualTo(DeviceCentreBottomNavigationItemEvent)
    }

    @Test
    fun `test that drawer analytics event identifier is the device centre drawer event`() {
        assertThat(underTest.drawerAnalyticsEventIdentifier)
            .isEqualTo(MyMenuDeviceCentreNavigationItemEvent)
    }
}
