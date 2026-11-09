package mega.privacy.android.app.presentation.achievements.navigation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.MonitorAchievementsEnabledUseCase
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.destination.AchievementNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AchievementsBottomNavigationItemEvent
import mega.privacy.mobile.analytics.event.MyMenuAchievementsNavigationItemEvent
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AchievementsNavItemTest {
    private val monitorAchievementsEnabledUseCase = mock<MonitorAchievementsEnabledUseCase>()

    private val underTest = AchievementsNavItem(monitorAchievementsEnabledUseCase)

    @BeforeEach
    fun resetMocks() {
        reset(monitorAchievementsEnabledUseCase)
    }

    @Test
    fun `test that id is stable`() {
        assertThat(underTest.id).isEqualTo("achievements")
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
    fun `test that item also requires the compose achievements screen feature`() {
        assertThat(underTest.additionalFeatures)
            .containsExactly(ApiFeatures.ContactComposeFeature)
    }

    @Test
    fun `test that destination is the achievement nav key`() {
        assertThat(underTest.destination).isEqualTo(AchievementNavKey)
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
    fun `test that label is the achievements string`() {
        assertThat(underTest.label).isEqualTo(sharedR.string.general_section_achievements)
    }

    @Test
    fun `test that analytics event identifier is the achievements bottom navigation event`() {
        assertThat(underTest.analyticsEventIdentifier)
            .isEqualTo(AchievementsBottomNavigationItemEvent)
    }

    @Test
    fun `test that drawer analytics event identifier is the achievements drawer event`() {
        assertThat(underTest.drawerAnalyticsEventIdentifier)
            .isEqualTo(MyMenuAchievementsNavigationItemEvent)
    }

    @ParameterizedTest(name = "achievements enabled for the account: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that monitorEnabled emits whether achievements are enabled for the account`(
        isAchievementsEnabled: Boolean,
    ) = runTest {
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(isAchievementsEnabled))

        underTest.monitorEnabled().test {
            assertThat(awaitItem()).isEqualTo(isAchievementsEnabled)
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorEnabled emits true when achievements become enabled`() = runTest {
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flowOf(false, true))

        underTest.monitorEnabled().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorEnabled emits false when checking achievements fails`() = runTest {
        whenever(monitorAchievementsEnabledUseCase()).thenReturn(flow { throw RuntimeException("error") })

        underTest.monitorEnabled().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }
}
