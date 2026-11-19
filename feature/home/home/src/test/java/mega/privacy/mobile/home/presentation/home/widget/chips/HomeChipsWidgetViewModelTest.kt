package mega.privacy.mobile.home.presentation.home.widget.chips

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.android.navigation.contract.PreferredSlot
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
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
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val monitorIsAvailableOfflineUseCase = mock<MonitorIsAvailableOfflineUseCase>()

    private val offlineFeature = ApiFeatures.OfflineModeMenusPhase1

    private val mainNavItems = setOf(
        navItem(id = "home", preferredSlot = PreferredSlot.First),
        navItem(id = "drive", preferredSlot = PreferredSlot.Ordered(1)),
        navItem(id = "media", preferredSlot = PreferredSlot.Ordered(2)),
        navItem(id = HomeChipSectionIds.CHAT, preferredSlot = PreferredSlot.None),
        navItem(
            id = HomeChipSectionIds.FAVOURITES,
            preferredSlot = PreferredSlot.None,
            offlineFeature = offlineFeature,
        ),
        navItem(
            id = HomeChipSectionIds.OFFLINE,
            preferredSlot = PreferredSlot.None,
            availableOffline = true,
        ),
        navItem(id = "menu", preferredSlot = PreferredSlot.Last),
    )

    @BeforeEach
    fun setUp() {
        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(any<Set<MainNavItem>>()) } doReturn flowOf(mainNavItems)
        }
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flowOf(true)
        }
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(any(), anyOrNull()) } doAnswer { flowOf(it.getArgument<Boolean>(0)) }
        }
        underTest = HomeChipsWidgetViewModel(
            mainNavItems = mainNavItems,
            getEnabledFlaggedItemsUseCase = getEnabledFlaggedItemsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorNavigationItemsPreferenceUseCase = monitorNavigationItemsPreferenceUseCase,
            mainNavigationBarReconciler = MainNavigationBarReconciler(),
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorIsAvailableOfflineUseCase = monitorIsAvailableOfflineUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getEnabledFlaggedItemsUseCase,
            getFeatureFlagValueUseCase,
            monitorNavigationItemsPreferenceUseCase,
            monitorConnectivityUseCase,
            monitorIsAvailableOfflineUseCase,
        )
    }

    @Test
    fun `test that initial state hides no chips`() = runTest {
        stubFeatureFlag(enabled = true)
        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() } doReturn flow { awaitCancellation() }
        }

        assertThat(underTest.uiState.value.hiddenSectionIds).isEmpty()
        assertThat(underTest.uiState.value.disabledSectionIds).isEmpty()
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

    @Test
    fun `test that the favourites chip is disabled when offline and the offline feature is off`() =
        runTest {
            stubFeatureFlag(enabled = false)
            stubPreference(null)
            stubConnectivity(isConnected = false)
            stubOfflineFeature(enabled = false)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().disabledSectionIds)
                    .contains(HomeChipSectionIds.FAVOURITES)
            }
        }

    @Test
    fun `test that the favourites chip is not disabled when offline and the offline feature is on`() =
        runTest {
            stubFeatureFlag(enabled = false)
            stubPreference(null)
            stubConnectivity(isConnected = false)
            stubOfflineFeature(enabled = true)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().disabledSectionIds)
                    .doesNotContain(HomeChipSectionIds.FAVOURITES)
            }
        }

    @Test
    fun `test that the offline chip is not disabled when offline`() = runTest {
        stubFeatureFlag(enabled = false)
        stubPreference(null)
        stubConnectivity(isConnected = false)
        stubOfflineFeature(enabled = false)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().disabledSectionIds)
                .doesNotContain(HomeChipSectionIds.OFFLINE)
        }
    }

    @Test
    fun `test that no chips are disabled when online`() = runTest {
        stubFeatureFlag(enabled = false)
        stubPreference(null)
        stubConnectivity(isConnected = true)
        stubOfflineFeature(enabled = false)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().disabledSectionIds).isEmpty()
        }
    }

    @Test
    fun `test that the disabled chips update when the connectivity changes`() = runTest {
        val connectivity = MutableStateFlow(true)
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn connectivity
        }
        stubFeatureFlag(enabled = false)
        stubPreference(null)
        stubOfflineFeature(enabled = false)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().disabledSectionIds).isEmpty()
            connectivity.value = false
            assertThat(awaitItem().disabledSectionIds).contains(HomeChipSectionIds.FAVOURITES)
        }
    }

    @Test
    fun `test that the favourites chip is disabled when offline and its navigation item is not enabled`() =
        runTest {
            val enabledItems =
                mainNavItems.filterNot { it.id == HomeChipSectionIds.FAVOURITES }.toSet()
            getEnabledFlaggedItemsUseCase.stub {
                on { invoke(any<Set<MainNavItem>>()) } doReturn flowOf(enabledItems)
            }
            stubFeatureFlag(enabled = false)
            stubPreference(null)
            stubConnectivity(isConnected = false)
            stubOfflineFeature(enabled = false)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().disabledSectionIds)
                    .contains(HomeChipSectionIds.FAVOURITES)
            }
        }

    @Test
    fun `test that the favourites chip is disabled when offline and the navigation items preference fails`() =
        runTest {
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() } doReturn flow { throw RuntimeException("preference failed") }
            }
            stubFeatureFlag(enabled = true)
            stubConnectivity(isConnected = false)
            stubOfflineFeature(enabled = false)

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.hiddenSectionIds).isEmpty()
                assertThat(state.disabledSectionIds).contains(HomeChipSectionIds.FAVOURITES)
            }
        }

    @Test
    fun `test that no chips are disabled when monitoring the connectivity fails`() = runTest {
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException("connectivity failed") }
        }
        stubFeatureFlag(enabled = false)
        stubPreference(null)
        stubOfflineFeature(enabled = false)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().disabledSectionIds).isEmpty()
        }
    }

    @Test
    fun `test that sections without a chip are not in the disabled section ids`() = runTest {
        stubFeatureFlag(enabled = false)
        stubPreference(null)
        stubConnectivity(isConnected = false)
        stubOfflineFeature(enabled = false)

        underTest.uiState.test {
            assertThat(expectMostRecentItem().disabledSectionIds)
                .containsExactly(HomeChipSectionIds.FAVOURITES, HomeChipSectionIds.CHAT)
        }
    }

    private fun stubConnectivity(isConnected: Boolean) {
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flowOf(isConnected)
        }
    }

    private fun stubOfflineFeature(enabled: Boolean) {
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(false, offlineFeature) } doReturn flowOf(enabled)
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

    private fun navItem(
        id: String,
        preferredSlot: PreferredSlot,
        availableOffline: Boolean = false,
        offlineFeature: Feature? = null,
    ) = mock<MainNavItem> {
        on { this.id } doReturn id
        on { this.preferredSlot } doReturn preferredSlot
        on { this.availableOffline } doReturn availableOffline
        on { this.offlineFeature } doReturn offlineFeature
    }
}
