package mega.privacy.mobile.home.presentation.home.widget.chips

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.android.navigation.contract.PreferredSlot
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@ExtendWith(CoroutineMainDispatcherExtension::class)
class HomeChipsWidgetViewModelTest {
    private lateinit var underTest: HomeChipsWidgetViewModel

    private val getEnabledFlaggedItemsUseCase = mock<GetEnabledFlaggedItemsUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorNavigationItemsPreferenceUseCase =
        mock<MonitorNavigationItemsPreferenceUseCase>()

    private val mainNavItems = setOf(
        navItem(id = "home", preferredSlot = PreferredSlot.First),
        navItem(id = "drive", preferredSlot = PreferredSlot.Ordered(1)),
        navItem(id = "media", preferredSlot = PreferredSlot.Ordered(2)),
        navItem(id = HomeChipSectionIds.CHAT, preferredSlot = PreferredSlot.None),
        navItem(id = HomeChipSectionIds.FAVOURITES, preferredSlot = PreferredSlot.None),
        navItem(id = HomeChipSectionIds.OFFLINE, preferredSlot = PreferredSlot.None),
        navItem(id = "menu", preferredSlot = PreferredSlot.Last),
    )

    @BeforeEach
    fun setUp() {
        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(any<Set<MainNavItem>>()) } doReturn flowOf(mainNavItems)
        }
        underTest = HomeChipsWidgetViewModel(
            mainNavItems = mainNavItems,
            getEnabledFlaggedItemsUseCase = getEnabledFlaggedItemsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorNavigationItemsPreferenceUseCase = monitorNavigationItemsPreferenceUseCase,
            mainNavigationBarReconciler = MainNavigationBarReconciler(),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getEnabledFlaggedItemsUseCase,
            getFeatureFlagValueUseCase,
            monitorNavigationItemsPreferenceUseCase,
        )
    }

    @Test
    fun `test that initial state hides no chips`() = runTest {
        stubFeatureFlag(enabled = true)
        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() } doReturn flow { awaitCancellation() }
        }

        assertThat(underTest.uiState.value.hiddenSectionIds).isEmpty()
    }

    @Test
    fun `test that no chips are hidden when the feature flag is off`() = runTest {
        stubFeatureFlag(enabled = false)
        stubPreference(
            NavigationItemsPreference(
                listOf(
                    HomeChipSectionIds.FAVOURITES,
                    HomeChipSectionIds.OFFLINE,
                    HomeChipSectionIds.CHAT,
                )
            )
        )

        underTest.uiState.test {
            assertThat(expectMostRecentItem().hiddenSectionIds).isEmpty()
        }
    }

    @Test
    fun `test that the default bar ids are hidden when the flag is on but no preference is saved`() =
        runTest {
            stubFeatureFlag(enabled = true)
            stubPreference(null)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().hiddenSectionIds)
                    .containsExactly("home", "drive", "media", "menu")
            }
        }

    @Test
    fun `test that the bar ids are hidden when the flag is on`() = runTest {
        stubFeatureFlag(enabled = true)
        stubPreference(
            NavigationItemsPreference(listOf(HomeChipSectionIds.FAVOURITES, "drive", "media"))
        )

        underTest.uiState.test {
            assertThat(expectMostRecentItem().hiddenSectionIds)
                .containsExactly("home", HomeChipSectionIds.FAVOURITES, "drive", "media", "menu")
        }
    }

    @Test
    fun `test that the chat id is hidden when the flag is on and the preference contains chat`() =
        runTest {
            stubFeatureFlag(enabled = true)
            stubPreference(NavigationItemsPreference(listOf(HomeChipSectionIds.CHAT, "drive")))

            underTest.uiState.test {
                assertThat(expectMostRecentItem().hiddenSectionIds)
                    .contains(HomeChipSectionIds.CHAT)
            }
        }

    @Test
    fun `test that a saved id after the bar limit is not hidden when the flag is on`() = runTest {
        stubFeatureFlag(enabled = true)
        stubPreference(
            NavigationItemsPreference(
                listOf(
                    HomeChipSectionIds.CHAT,
                    "drive",
                    HomeChipSectionIds.FAVOURITES,
                    HomeChipSectionIds.OFFLINE,
                )
            )
        )

        underTest.uiState.test {
            val hiddenSectionIds = expectMostRecentItem().hiddenSectionIds
            assertThat(hiddenSectionIds).containsExactly(
                "home",
                HomeChipSectionIds.CHAT,
                "drive",
                HomeChipSectionIds.FAVOURITES,
                "menu",
            )
            assertThat(hiddenSectionIds).doesNotContain(HomeChipSectionIds.OFFLINE)
        }
    }

    private fun stubFeatureFlag(enabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.CustomisableBottomNavigation) } doReturn enabled
        }
    }

    private fun stubPreference(preference: NavigationItemsPreference?) {
        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() } doReturn flow {
                emit(preference)
                awaitCancellation()
            }
        }
    }

    private fun navItem(id: String, preferredSlot: PreferredSlot) = mock<MainNavItem> {
        on { this.id } doReturn id
        on { this.preferredSlot } doReturn preferredSlot
    }
}
