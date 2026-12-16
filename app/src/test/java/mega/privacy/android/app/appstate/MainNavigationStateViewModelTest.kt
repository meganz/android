package mega.privacy.android.app.appstate

import android.R as androidR
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.Serializable
import mega.privacy.android.app.appstate.content.mapper.ScreenPreferenceDestinationMapper
import mega.privacy.android.navigation.contract.MainNavigationBarReconciler
import mega.privacy.android.app.appstate.content.navigation.MainNavigationStateViewModel
import mega.privacy.android.app.appstate.content.navigation.NavigationResultManager
import mega.privacy.android.app.appstate.content.navigation.model.MainNavState
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.Flagged
import mega.privacy.android.domain.entity.preference.NavigationItemsPreference
import mega.privacy.android.domain.entity.preference.StartScreenDestinationPreference
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.network.MonitorIsAvailableOfflineUseCase
import mega.privacy.android.domain.usecase.preference.MonitorNavigationItemsPreferenceUseCase
import mega.privacy.android.domain.usecase.preference.MonitorStartScreenPreferenceDestinationUseCase
import mega.privacy.android.navigation.contract.DefaultNumberBadge
import mega.privacy.android.navigation.contract.MainNavItem
import mega.privacy.android.navigation.contract.MainNavItemBadge
import mega.privacy.android.navigation.contract.PreferredSlot
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.KStubbing
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MainNavigationStateViewModelTest {
    private lateinit var underTest: MainNavigationStateViewModel

    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val getEnabledFlaggedItemsUseCase = mock<GetEnabledFlaggedItemsUseCase>()
    private val monitorNavigationItemsPreferenceUseCase =
        mock<MonitorNavigationItemsPreferenceUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorIsAvailableOfflineUseCase = mock<MonitorIsAvailableOfflineUseCase>()
    private val monitorStartScreenPreferenceDestinationUseCase =
        mock<MonitorStartScreenPreferenceDestinationUseCase>()
    private val screenPreferenceDestinationMapper = mock<ScreenPreferenceDestinationMapper>()
    private val defaultStartScreen = TestMainNavItemNavKey
    private val navigationResultManager = mock<NavigationResultManager>()

    @BeforeAll
    fun initialisation() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterAll
    fun cleanUp() {
        Dispatchers.resetMain()
    }

    @BeforeEach
    fun setUp() {
        reset(
            getEnabledFlaggedItemsUseCase,
            monitorNavigationItemsPreferenceUseCase,
            getFeatureFlagValueUseCase,
            monitorIsAvailableOfflineUseCase,
            monitorConnectivityUseCase,
            monitorStartScreenPreferenceDestinationUseCase,
            screenPreferenceDestinationMapper,
            navigationResultManager,
        )
        stubNavigationItemsPreference(preference = null)
        stubCustomisableNavigationFlag(enabled = false)
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(any(), anyOrNull()) } doAnswer { flowOf(it.getArgument<Boolean>(0)) }
        }
        stubOfflineFeatureAvailability(isAvailable = false)
    }

    @Test
    fun `test that initial state is loading`() = runTest {
        val mainDestinations = emptySet<@JvmSuppressWildcards MainNavItem>()
        stubAllEnabledFlaggedItems()
        initUnderTest(mainDestinations)
        assertThat(underTest.state.value).isEqualTo(MainNavState.Loading)
    }

    @Test
    fun `test that main destinations are added`() = runTest {
        stubConnectivity()
        stubAllEnabledFlaggedItems()
        val mainNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(true)
            on { label }.thenReturn(androidR.string.ok)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { icon }.thenReturn(Icons.Default.Home)
        }

        val expected = setOf(mainNavItem)

        stubEmptyStartScreenPreference()

        initUnderTest(expected)

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.map { it.label }).containsExactlyElementsIn(
                    expected.map { it.label }
                )
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that main nav items are returned without a badge until the badge is loaded`() = runTest {
        stubConnectivity()
        stubAllEnabledFlaggedItems()
        stubEmptyStartScreenPreference()
        val expectedBadge = DefaultNumberBadge(3)
        val badgeFlow = MutableSharedFlow<MainNavItemBadge?>()
        val mainNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(true)
            on { label }.thenReturn(androidR.string.ok)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { icon }.thenReturn(Icons.Default.Home)
            on { badge }.thenReturn(badgeFlow)
        }

        initUnderTest(setOf(mainNavItem))

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.single().badge).isNull()
                badgeFlow.emit(expectedBadge)
                assertThat(awaitItem().mainNavItems.single().badge).isEqualTo(expectedBadge)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun `test that main nav items with disabled feature flags are not returned`() = runTest {
        stubConnectivity()
        stubEmptyStartScreenPreference()
        val expected = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(true)
            on { label }.thenReturn(androidR.string.ok)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { icon }.thenReturn(Icons.Default.Home)
        }
        val disabledFeature = mock<Feature>()
        val notExpected =
            mock<Flagged>(extraInterfaces = arrayOf(MainNavItem::class))
        notExpected.stub {
            on { feature }.thenReturn(disabledFeature)
            with(this as KStubbing<MainNavItem>) {
                // Using KStubbing to allow for more readable stubbing
                on { destination }.thenReturn(TestMainNavItemNavKey)
                on { preferredSlot }.thenReturn(PreferredSlot.Ordered(2))
                on { availableOffline }.thenReturn(true)
                on { label }.thenReturn(androidR.string.cancel)
                on { analyticsEventIdentifier }.thenReturn(mock())
                on { icon }.thenReturn(Icons.Default.Settings)
            }
        }
        val mainDestinations = setOf(expected, notExpected as MainNavItem)

        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(mainDestinations) }.thenReturn(flow { emit(setOf(expected)) })
        }

        initUnderTest(mainDestinations)

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(expected.label)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun `test that main nav items with enabled feature flags are returned`() = runTest {
        stubConnectivity()
        stubEmptyStartScreenPreference()
        val expected = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(true)
            on { label }.thenReturn(androidR.string.ok)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { icon }.thenReturn(Icons.Default.Home)
        }
        val enabledFeature = mock<Feature>()
        val alsoExpected =
            mock<Flagged>(extraInterfaces = arrayOf(MainNavItem::class))
        alsoExpected.stub {
            on { feature }.thenReturn(enabledFeature)
            with(this as KStubbing<MainNavItem>) {
                // Using KStubbing to allow for more readable stubbing
                on { destination }.thenReturn(TestMainNavItemNavKey)
                on { preferredSlot }.thenReturn(PreferredSlot.Ordered(2))
                on { availableOffline }.thenReturn(true)
                on { label }.thenReturn(androidR.string.cancel)
                on { analyticsEventIdentifier }.thenReturn(mock())
                on { icon }.thenReturn(Icons.Default.Settings)
            }
        }
        val mainDestinations = setOf(expected, alsoExpected as MainNavItem)
        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(mainDestinations) }.thenReturn(flow {
                emit(
                    setOf(
                        expected,
                        alsoExpected
                    )
                )
            })
        }
        initUnderTest(mainDestinations)
        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(
                    expected.label,
                    alsoExpected.label
                )
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that items are enabled if available offline and connectivity is offline`() = runTest {
        stubEmptyStartScreenPreference()
        stubAllEnabledFlaggedItems()
        val mainNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(true)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { label }.thenReturn(androidR.string.ok)
            on { icon }.thenReturn(Icons.Default.Home)
        }
        val expected = setOf(mainNavItem)

        stubConnectivity(connected = false)

        initUnderTest(expected)

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.all { it.isEnabled }).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that items are not enabled if not available offline and connectivity is offline`() =
        runTest {
            stubEmptyStartScreenPreference()
            stubAllEnabledFlaggedItems()
            val mainNavItem = mock<MainNavItem> {
                on { destination }.thenReturn(TestMainNavItemNavKey)
                on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
                on { availableOffline }.thenReturn(false)
                on { analyticsEventIdentifier }.thenReturn(mock())
                on { label }.thenReturn(androidR.string.ok)
                on { icon }.thenReturn(Icons.Default.Home)
            }
            val expected = setOf(mainNavItem)

            stubConnectivity(connected = false)

            initUnderTest(expected)

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavItems.all { it.isEnabled }).isFalse()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that exception in connectivity use case returns default connected state`() = runTest {
        stubEmptyStartScreenPreference()
        stubAllEnabledFlaggedItems()
        val mainNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(false)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { label }.thenReturn(androidR.string.ok)
            on { icon }.thenReturn(Icons.Default.Home)
        }
        val expected = setOf(mainNavItem)

        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    throw Exception("Connectivity error")
                }
            )
        }

        initUnderTest(expected)

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                assertThat(awaitItem().mainNavItems.all { it.isEnabled }).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that start screen destination is set if returned`() = runTest {
        stubConnectivity()
        stubAllEnabledFlaggedItems()
        val expected = TestMainNavItemNavKey
        stubStartScreenPreference(mock<StartScreenDestinationPreference>())
        screenPreferenceDestinationMapper.stub {
            on { invoke(any<StartScreenDestinationPreference>()) }.thenReturn(
                expected
            )
        }
        initUnderTest(
            mainDestinations = stubDefaultMainNavigationItems()
        )

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                val item = awaitItem()
                assertThat(item.initialDestination).isEqualTo(expected)
                cancelAndIgnoreRemainingEvents()
            }
    }

    @Test
    fun `test that default start screen destination is set if no preference is returned`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            val expected = defaultStartScreen
            stubStartScreenPreference(mock<StartScreenDestinationPreference>())
            screenPreferenceDestinationMapper.stub {
                on { invoke(any<StartScreenDestinationPreference>()) }.thenReturn(
                    null
                )
            }
            initUnderTest(
                mainDestinations = stubDefaultMainNavigationItems()
            )

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    val item = awaitItem()
                    assertThat(item.initialDestination).isEqualTo(expected)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that NavigationItems update correctly when network connectivity changes`() = runTest {
        stubEmptyStartScreenPreference()
        stubAllEnabledFlaggedItems()

        val onlineNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
            on { availableOffline }.thenReturn(false)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { label }.thenReturn(androidR.string.ok)
            on { icon }.thenReturn(Icons.Default.Home)
            on { badge }.thenReturn(null)
        }

        val offlineNavItem = mock<MainNavItem> {
            on { destination }.thenReturn(TestMainNavItemNavKey)
            on { preferredSlot }.thenReturn(PreferredSlot.Ordered(2))
            on { availableOffline }.thenReturn(true)
            on { analyticsEventIdentifier }.thenReturn(mock())
            on { label }.thenReturn(androidR.string.cancel)
            on { icon }.thenReturn(Icons.Default.Settings)
            on { badge }.thenReturn(null)
        }

        val mainDestinations = setOf(onlineNavItem, offlineNavItem)

        // Use MutableStateFlow to better match StateFlow behavior
        // Start with true, then we can change it during the test
        val connectivityFlow = MutableStateFlow(true)
        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(connectivityFlow)
        }

        initUnderTest(mainDestinations)

        underTest.state
            .filterIsInstance<MainNavState.Data>()
            .test {
                // Initial state should be connected
                val connectedState = awaitItem()
                // Both items should be enabled when connected
                assertThat(connectedState.mainNavItems.size).isEqualTo(2)
                assertThat(connectedState.mainNavItems.all { it.isEnabled }).isTrue()
                assertThat(connectedState.isConnected).isTrue()

                // Change connectivity to false
                connectivityFlow.value = false
                awaitItem()
                val disconnectedState = awaitItem()
                // Verify isConnected is false
                assertThat(disconnectedState.isConnected).isFalse()
                // Only offline-available item should be enabled when disconnected
                // Find items by their properties to ensure we get the right ones
                val onlineItem = disconnectedState.mainNavItems.firstOrNull {
                    it.label == onlineNavItem.label && it.preferredSlot == onlineNavItem.preferredSlot
                }
                val offlineItem = disconnectedState.mainNavItems.firstOrNull {
                    it.label == offlineNavItem.label && it.preferredSlot == offlineNavItem.preferredSlot
                }
                assertThat(onlineItem).isNotNull()
                assertThat(offlineItem).isNotNull()
                // Verify the online item (availableOffline = false) is disabled when disconnected
                assertThat(onlineItem?.isEnabled).isFalse()
                // Verify the offline item (availableOffline = true) is still enabled when disconnected
                assertThat(offlineItem?.isEnabled).isTrue()

                // Change connectivity back to true
                connectivityFlow.value = true
                awaitItem()
                val reconnectedState = awaitItem()
                // Both items should be enabled again when reconnected
                assertThat(reconnectedState.mainNavItems.all { it.isEnabled }).isTrue()
                assertThat(reconnectedState.isConnected).isTrue()

                cancelAndIgnoreRemainingEvents()
            }
    }


    @Test
    fun `test that main nav items keep the default order when the customisation flag is disabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(
                NavigationItemsPreference(listOf("media", "home", "drive"))
            )
            stubCustomisableNavigationFlag(enabled = false)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    val item = awaitItem()
                    assertThat(item.mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.cancel,
                        androidR.string.copy,
                        androidR.string.paste,
                    ).inOrder()
                    assertThat(item.initialDestination).isEqualTo(defaultStartScreen)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav items follow the preference order when the customisation flag is enabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "drive")))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.copy,
                        androidR.string.cancel,
                        androidR.string.paste,
                    ).inOrder()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav items emit the new order when the saved preference is reordered`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            val preference = MutableStateFlow<NavigationItemsPreference?>(
                NavigationItemsPreference(listOf("home", "drive", "media"))
            )
            monitorNavigationItemsPreferenceUseCase.stub {
                on { invoke() }.thenReturn(preference)
            }
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.cancel,
                        androidR.string.copy,
                        androidR.string.paste,
                    ).inOrder()

                    preference.value = NavigationItemsPreference(listOf("home", "media", "drive"))

                    assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.copy,
                        androidR.string.cancel,
                        androidR.string.paste,
                    ).inOrder()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav items show a saved item when the item becomes enabled`() =
        runTest {
            stubConnectivity()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(
                NavigationItemsPreference(listOf("home", "drive", "media"))
            )
            stubCustomisableNavigationFlag(enabled = true)
            val home = homeItem()
            val drive = driveItem()
            val media = mediaItem()
            val menu = menuItem()
            val enabledItems = MutableStateFlow(setOf(home, drive, menu))
            getEnabledFlaggedItemsUseCase.stub {
                on { invoke(any<Set<MainNavItem>>()) }.thenReturn(enabledItems)
            }

            initUnderTest(setOf(home, drive, media, menu))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.cancel,
                        androidR.string.paste,
                    ).inOrder()

                    enabledItems.value = setOf(home, drive, media, menu)

                    assertThat(expectMostRecentItem().mainNavItems.map { it.label })
                        .containsExactly(
                            androidR.string.ok,
                            androidR.string.cancel,
                            androidR.string.copy,
                            androidR.string.paste,
                        ).inOrder()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that initial destination is the pinned first item destination when the customisation flag is enabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "drive")))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().initialDestination).isEqualTo(TestNavKey("home"))
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that initial destination ignores the start screen preference when the customisation flag is enabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubStartScreenPreference(mock<StartScreenDestinationPreference>())
            screenPreferenceDestinationMapper.stub {
                on { invoke(any<StartScreenDestinationPreference>()) }
                    .thenReturn(TestNavKey("media"))
            }
            stubNavigationItemsPreference(preference = null)
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().initialDestination).isEqualTo(TestNavKey("home"))
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav screens contain hidden item screens when the customisation flag is enabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "home")))
            stubCustomisableNavigationFlag(enabled = true)
            val hiddenItem = driveItem()
            val noSlotItem = navItem(
                id = "offline",
                label = androidR.string.cut,
                preferredSlot = PreferredSlot.None,
            )

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), hiddenItem, noSlotItem))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    val item = awaitItem()
                    assertThat(item.mainNavScreens).hasSize(5)
                    assertThat(item.mainNavScreens).contains(hiddenItem.screen)
                    assertThat(item.mainNavScreens).contains(noSlotItem.screen)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav destinations contain the destinations of enabled items that are not in the bar`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "home")))
            stubCustomisableNavigationFlag(enabled = true)
            val noSlotItem = navItem(
                id = "contacts",
                label = androidR.string.cut,
                preferredSlot = PreferredSlot.None,
            )

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem(), noSlotItem))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavDestinations).containsExactly(
                        TestNavKey("media"),
                        TestNavKey("menu"),
                        TestNavKey("home"),
                        TestNavKey("drive"),
                        TestNavKey("contacts"),
                    )
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that main nav destinations do not contain the destinations of disabled items`() =
        runTest {
            stubConnectivity()
            stubEmptyStartScreenPreference()
            val enabledItem = homeItem()
            val disabledItem = navItem(
                id = "contacts",
                label = androidR.string.cut,
                preferredSlot = PreferredSlot.None,
            )
            val mainDestinations = setOf(enabledItem, disabledItem)
            getEnabledFlaggedItemsUseCase.stub {
                on { invoke(mainDestinations) }.thenReturn(flow { emit(setOf(enabledItem)) })
            }

            initUnderTest(mainDestinations)

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().mainNavDestinations)
                        .containsExactly(TestNavKey("home"))
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that the default bar and the pinned first item are used when no preferred id matches an enabled item`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("unknown")))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    val item = awaitItem()
                    assertThat(item.mainNavItems.map { it.label }).containsExactly(
                        androidR.string.ok,
                        androidR.string.cancel,
                        androidR.string.copy,
                        androidR.string.paste,
                    ).inOrder()
                    assertThat(item.initialDestination).isEqualTo(TestNavKey("home"))
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that state reports a customised arrangement when the bar uses a saved preference`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "home")))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().isCustomisedArrangement).isTrue()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that state reports a default arrangement when the customisation flag is disabled`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("media", "home")))
            stubCustomisableNavigationFlag(enabled = false)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().isCustomisedArrangement).isFalse()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that state reports a default arrangement when no preference is saved`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(preference = null)
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().isCustomisedArrangement).isFalse()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that state reports a default arrangement when no preferred id matches an enabled item`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf("unknown")))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(mediaItem(), menuItem(), homeItem(), driveItem()))

            underTest.state
                .filterIsInstance<MainNavState.Data>()
                .test {
                    assertThat(awaitItem().isCustomisedArrangement).isFalse()
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `test that an item is enabled without a connection when its offline feature is on`() =
        runTest {
            stubEmptyStartScreenPreference()
            stubAllEnabledFlaggedItems()
            stubConnectivity(connected = false)
            stubOfflineFeatureAvailability(isAvailable = true)

            initUnderTest(setOf(offlineFeatureItem()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().mainNavItems.single().isEnabled).isTrue()
            }
        }

    @Test
    fun `test that an item is disabled without a connection when its offline feature is off`() =
        runTest {
            stubEmptyStartScreenPreference()
            stubAllEnabledFlaggedItems()
            stubConnectivity(connected = false)
            stubOfflineFeatureAvailability(isAvailable = false)

            initUnderTest(setOf(offlineFeatureItem()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().mainNavItems.single().isEnabled).isFalse()
            }
        }

    @Test
    fun `test that offline capable destinations contain offline capable items that are not in the bar`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf(SHARES_ID)))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(sharesSection(), offlineSection(), menuSection()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().offlineCapableDestinations)
                    .containsExactly(OfflineSectionKey::class, MenuSectionKey::class)
            }
        }

    @Test
    fun `test that offline capable destinations contain an item when its offline feature is on`() =
        runTest {
            stubConnectivity()
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubOfflineFeatureAvailability(isAvailable = true)

            initUnderTest(setOf(offlineFeatureItem()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().offlineCapableDestinations).containsExactly(TestNavKey::class)
            }
        }

    @Test
    fun `test that initial destination is the first offline capable bar item when offline and the start destination is not offline capable`() =
        runTest {
            stubConnectivity(connected = false)
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf(SHARES_ID, OFFLINE_ID)))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(sharesSection(), offlineSection(), menuSection()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().initialDestination).isEqualTo(OfflineSectionKey)
            }
        }

    @Test
    fun `test that initial destination is the start destination when offline and the start destination is offline capable`() =
        runTest {
            stubConnectivity(connected = false)
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf(OFFLINE_ID, SHARES_ID)))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(sharesSection(), offlineSection(), menuSection()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().initialDestination).isEqualTo(OfflineSectionKey)
            }
        }

    @Test
    fun `test that initial destination is the start destination when connected and the start destination is not offline capable`() =
        runTest {
            stubConnectivity(connected = true)
            stubAllEnabledFlaggedItems()
            stubEmptyStartScreenPreference()
            stubNavigationItemsPreference(NavigationItemsPreference(listOf(SHARES_ID, OFFLINE_ID)))
            stubCustomisableNavigationFlag(enabled = true)

            initUnderTest(setOf(sharesSection(), offlineSection(), menuSection()))

            underTest.state.filterIsInstance<MainNavState.Data>().test {
                assertThat(awaitItem().initialDestination).isEqualTo(SharesSectionKey)
            }
        }

    private fun sharesSection() = section(SHARES_ID, SharesSectionKey, availableOffline = false)

    private fun offlineSection() = section(OFFLINE_ID, OfflineSectionKey, availableOffline = true)

    private fun menuSection() = section(
        id = "menu",
        destination = MenuSectionKey,
        availableOffline = true,
        preferredSlot = PreferredSlot.Last,
    )

    /** An item with its own destination class, because offline capability is matched by class. */
    private fun section(
        id: String,
        destination: MainNavItemNavKey,
        availableOffline: Boolean,
        preferredSlot: PreferredSlot = PreferredSlot.None,
    ) = navItem(id = id, label = androidR.string.ok, preferredSlot = preferredSlot).stub {
        on { this.destination }.thenReturn(destination)
        on { this.availableOffline }.thenReturn(availableOffline)
    }

    private fun initUnderTest(
        mainDestinations: Set<MainNavItem>,
    ) {
        underTest = MainNavigationStateViewModel(
            mainDestinations = mainDestinations,
            getEnabledFlaggedItemsUseCase = getEnabledFlaggedItemsUseCase,
            monitorNavigationItemsPreferenceUseCase = monitorNavigationItemsPreferenceUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            mainNavigationBarReconciler = MainNavigationBarReconciler(),
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorIsAvailableOfflineUseCase = monitorIsAvailableOfflineUseCase,
            monitorStartScreenPreferenceDestinationUseCase = monitorStartScreenPreferenceDestinationUseCase,
            screenPreferenceDestinationMapper = screenPreferenceDestinationMapper,
            defaultStartScreen = defaultStartScreen,
            navigationResultManager = navigationResultManager
        )
    }

    private fun stubDefaultMainNavigationItems() = setOf(mock<MainNavItem> {
        on { destination }.thenReturn(TestMainNavItemNavKey)
        on { preferredSlot }.thenReturn(PreferredSlot.Ordered(1))
        on { availableOffline }.thenReturn(true)
        on { analyticsEventIdentifier }.thenReturn(mock())
        on { label }.thenReturn(androidR.string.ok)
        on { icon }.thenReturn(Icons.Default.Home)
    })

    private fun stubEmptyStartScreenPreference() {
        monitorStartScreenPreferenceDestinationUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    emit(null)
                    awaitCancellation()
                }
            )
        }
    }

    private fun stubStartScreenPreference(destination: StartScreenDestinationPreference) {
        monitorStartScreenPreferenceDestinationUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    emit(destination)
                    awaitCancellation()
                }
            )
        }
    }

    private fun stubConnectivity(connected: Boolean = true) {
        monitorConnectivityUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    emit(connected)
                    awaitCancellation()
                }
            )
        }
    }

    private fun stubAllEnabledFlaggedItems() {
        getEnabledFlaggedItemsUseCase.stub {
            on { invoke(any<Set<Any>>()) }.thenAnswer { flow { emit(it.arguments.first()) } }
        }
    }

    private fun stubNavigationItemsPreference(preference: NavigationItemsPreference?) {
        monitorNavigationItemsPreferenceUseCase.stub {
            on { invoke() }.thenReturn(
                flow {
                    emit(preference)
                    awaitCancellation()
                }
            )
        }
    }

    private fun stubCustomisableNavigationFlag(enabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.CustomisableBottomNavigation) }.thenReturn(enabled)
        }
    }

    private fun homeItem() = navItem(
        id = "home",
        label = androidR.string.ok,
        preferredSlot = PreferredSlot.First,
    )

    private fun driveItem() = navItem(
        id = "drive",
        label = androidR.string.cancel,
        preferredSlot = PreferredSlot.Ordered(1),
    )

    private fun mediaItem() = navItem(
        id = "media",
        label = androidR.string.copy,
        preferredSlot = PreferredSlot.Ordered(2),
    )

    private fun menuItem() = navItem(
        id = "menu",
        label = androidR.string.paste,
        preferredSlot = PreferredSlot.Last,
    )

    private fun stubOfflineFeatureAvailability(isAvailable: Boolean) {
        monitorIsAvailableOfflineUseCase.stub {
            on { invoke(false, ApiFeatures.OfflineModePhase1) } doReturn flowOf(isAvailable)
        }
    }

    /** An item that is only usable offline while [ApiFeatures.OfflineModePhase1] is on */
    private fun offlineFeatureItem() = driveItem().stub {
        on { availableOffline }.thenReturn(false)
        on { offlineFeature }.thenReturn(ApiFeatures.OfflineModePhase1)
    }

    private fun navItem(
        id: String,
        label: Int,
        preferredSlot: PreferredSlot,
    ) = mock<MainNavItem> {
        on { this.id }.thenReturn(id)
        on { destination }.thenReturn(TestNavKey(id))
        on { this.preferredSlot }.thenReturn(preferredSlot)
        on { availableOffline }.thenReturn(true)
        on { this.label }.thenReturn(label)
        on { analyticsEventIdentifier }.thenReturn(mock())
        on { icon }.thenReturn(Icons.Default.Home)
        // Capture id so each mock gets a distinct lambda instance
        on { screen }.thenReturn({ _, _, _ -> id.hashCode() })
    }
}

@Serializable
private data object TestMainNavItemNavKey : MainNavItemNavKey

@Serializable
private data class TestNavKey(val id: String) : MainNavItemNavKey

@Serializable
private data object SharesSectionKey : MainNavItemNavKey

@Serializable
private data object OfflineSectionKey : MainNavItemNavKey

@Serializable
private data object MenuSectionKey : MainNavItemNavKey

private const val SHARES_ID = "shares"
private const val OFFLINE_ID = "offline"