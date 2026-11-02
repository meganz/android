package mega.privacy.mobile.home.presentation.configuration

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.home.HomeWidgetConfiguration
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetEnabledFlaggedItemsUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.home.MonitorHomeWidgetConfigurationUseCase
import mega.privacy.android.domain.usecase.home.ResetHomeWidgetConfigurationsUseCase
import mega.privacy.android.domain.usecase.home.UpdateWidgetConfigurationsUseCase
import mega.privacy.android.navigation.contract.home.HomeWidget
import mega.privacy.android.navigation.contract.home.HomeWidgetOrder
import mega.privacy.android.navigation.contract.home.HomeWidgetProvider
import mega.privacy.mobile.home.presentation.configuration.mapper.WidgetConfigurationItemMapper
import mega.privacy.mobile.home.presentation.configuration.model.HomeConfigurationUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@ExtendWith(CoroutineMainDispatcherExtension::class)
class HomeConfigurationViewModelTest {
    private lateinit var underTest: HomeConfigurationViewModel

    private val dynamicWidgetsProvider = mock<HomeWidgetProvider>()
    private val staticWidgetsProvider = mock<HomeWidgetProvider>()
    private val homeWidgetProviders = setOf(
        staticWidgetsProvider,
        dynamicWidgetsProvider,
    )
    private val monitorHomeWidgetConfigurationUseCase =
        mock<MonitorHomeWidgetConfigurationUseCase>()
    private val updateWidgetConfigurationsUseCase = mock<UpdateWidgetConfigurationsUseCase>()
    private val getEnabledFlaggedItemsUseCase = mock<GetEnabledFlaggedItemsUseCase>()
    private val resetHomeWidgetConfigurationsUseCase = mock<ResetHomeWidgetConfigurationsUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    @BeforeEach
    fun setUp() {
        stubCustomisableBottomNavigationFlag(false)
        underTest = HomeConfigurationViewModel(
            widgetProviders = homeWidgetProviders,
            monitorHomeWidgetConfigurationUseCase = monitorHomeWidgetConfigurationUseCase,
            widgetConfigurationItemMapper = WidgetConfigurationItemMapper(),
            updateWidgetConfigurationsUseCase = updateWidgetConfigurationsUseCase,
            getEnabledFlaggedItemsUseCase = getEnabledFlaggedItemsUseCase,
            resetHomeWidgetConfigurationsUseCase = resetHomeWidgetConfigurationsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            dynamicWidgetsProvider,
            staticWidgetsProvider,
            monitorHomeWidgetConfigurationUseCase,
            updateWidgetConfigurationsUseCase,
            getEnabledFlaggedItemsUseCase,
            resetHomeWidgetConfigurationsUseCase,
            getFeatureFlagValueUseCase,
        )
    }

    @Test
    fun `test that widget options are displayed even if no configurations are returned`() =
        runTest {
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(emptyList())
                    awaitCancellation()
                }
            }

            val dynamicWidget =
                stubWidget(identifier = "dynamic1", defaultOrder = HomeWidgetOrder.Shortcuts)
            val dynamicWidgets = setOf(dynamicWidget)
            dynamicWidgetsProvider.stub {
                on { getWidgets() } doReturn dynamicWidgets
            }

            val staticWidget =
                stubWidget(identifier = "static1", defaultOrder = HomeWidgetOrder.Banner)
            val staticWidgets = setOf(staticWidget)
            staticWidgetsProvider.stub {
                on { getWidgets() } doReturn staticWidgets
            }

            stubGetEnabledFlaggedItemsUseCase(dynamicWidgets, staticWidgets)

            underTest.state.test {
                val actual = awaitItem() as HomeConfigurationUiState.Data
                assertThat(actual.draggableWidgets).hasSize(2)
            }
        }

    @Test
    fun `test that configurations override enabled state`() = runTest {
        monitorHomeWidgetConfigurationUseCase.stub {
            on { invoke() } doReturn flow {
                emit(
                    listOf(
                        HomeWidgetConfiguration(
                            widgetIdentifier = "dynamic1",
                            widgetOrder = 0,
                            enabled = false,
                        ),
                    ),
                )
                awaitCancellation()
            }
        }

        val dynamicWidget =
            stubWidget(identifier = "dynamic1", defaultOrder = HomeWidgetOrder.Shortcuts)
        val dynamicWidgets = setOf(dynamicWidget)
        dynamicWidgetsProvider.stub {
            on { getWidgets() } doReturn dynamicWidgets
        }

        val staticWidget = stubWidget(identifier = "static1", defaultOrder = HomeWidgetOrder.Banner)
        val staticWidgets = setOf(staticWidget)
        staticWidgetsProvider.stub {
            on { getWidgets() } doReturn staticWidgets
        }

        stubGetEnabledFlaggedItemsUseCase(dynamicWidgets, staticWidgets)

        underTest.state.test {
            val actual = awaitItem() as HomeConfigurationUiState.Data
            assertThat(actual.draggableWidgets).hasSize(2)
            val dynamicItem =
                actual.draggableWidgets.first { it.identifier == "dynamic1" }
            assertThat(dynamicItem.enabled).isFalse()
            val staticItem =
                actual.draggableWidgets.first { it.identifier == "static1" }
            assertThat(staticItem.enabled).isTrue()
        }
    }

    @Test
    fun `test that calling update widget order calls the update configurations use case with the correct new order`() =
        runTest {
            val order1ConfigurationId = "order1"
            val order0ConfigurationId = "order0"
            val configurationList = listOf(
                HomeWidgetConfiguration(
                    widgetIdentifier = order1ConfigurationId,
                    widgetOrder = 1,
                    enabled = true,
                ),
                HomeWidgetConfiguration(
                    widgetIdentifier = order0ConfigurationId,
                    widgetOrder = 0,
                    enabled = true,
                ),
            )
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(configurationList)
                    awaitCancellation()
                }
            }
            stubEmptyWidgetProviders()

            underTest.state.test {
                awaitItem()
                underTest.updateWidgetOrder(configurationList.map {
                    WidgetConfigurationItemMapper().invoke(
                        homeWidget = stubWidget(it.widgetIdentifier, HomeWidgetOrder.Banner),
                        widgetConfiguration = it,
                    )
                })
                cancelAndIgnoreRemainingEvents()
            }

            val captor = argumentCaptor<List<HomeWidgetConfiguration>>()
            verify(updateWidgetConfigurationsUseCase).invoke(captor.capture())
            val actual = captor.firstValue.associateBy { it.widgetIdentifier }
            assertThat(actual[order0ConfigurationId]?.widgetOrder).isEqualTo(1)
            assertThat(actual[order1ConfigurationId]?.widgetOrder).isEqualTo(0)
        }

    @Test
    fun `test that update widget order preserves enabled state from the latest stored configurations`() =
        runTest {
            // Stored state: a is enabled, b is disabled.
            val storedConfigurations = listOf(
                HomeWidgetConfiguration(widgetIdentifier = "a", widgetOrder = 0, enabled = true),
                HomeWidgetConfiguration(widgetIdentifier = "b", widgetOrder = 1, enabled = false),
            )
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(storedConfigurations)
                    awaitCancellation()
                }
            }
            stubEmptyWidgetProviders()
            // Caller passes items with a stale `enabled = true` for both — the VM must
            // ignore that and source enabled from the stored configurations instead.
            val orderedItems = listOf(
                WidgetConfigurationItemMapper().invoke(
                    homeWidget = stubWidget("b", HomeWidgetOrder.Banner),
                    widgetConfiguration = HomeWidgetConfiguration(
                        "b",
                        widgetOrder = 0,
                        enabled = true
                    ),
                ),
                WidgetConfigurationItemMapper().invoke(
                    homeWidget = stubWidget("a", HomeWidgetOrder.Banner),
                    widgetConfiguration = HomeWidgetConfiguration(
                        "a",
                        widgetOrder = 1,
                        enabled = true
                    ),
                ),
            )

            underTest.state.test {
                awaitItem()
                underTest.updateWidgetOrder(orderedItems)
                cancelAndIgnoreRemainingEvents()
            }

            val captor = argumentCaptor<List<HomeWidgetConfiguration>>()
            verify(updateWidgetConfigurationsUseCase).invoke(captor.capture())
            val actual = captor.firstValue.associateBy { it.widgetIdentifier }
            assertThat(actual["a"]?.enabled).isTrue()
            assertThat(actual["b"]?.enabled).isFalse()
            // Order from the caller is still honoured.
            assertThat(actual["b"]?.widgetOrder).isEqualTo(0)
            assertThat(actual["a"]?.widgetOrder).isEqualTo(1)
        }

    @Test
    fun `test that calling update enabled state calls update configuration use case with correct values`() =
        runTest {
            underTest.updateEnabledState(
                item = WidgetConfigurationItemMapper().invoke(
                    homeWidget = stubWidget("id", HomeWidgetOrder.Banner),
                    widgetConfiguration = HomeWidgetConfiguration(
                        widgetIdentifier = "id",
                        widgetOrder = 0,
                        enabled = true,
                    ),
                ),
                enabled = false,
            )
            val captor = argumentCaptor<List<HomeWidgetConfiguration>>()
            verify(updateWidgetConfigurationsUseCase).invoke(captor.capture())
            val actual = captor.firstValue.first()
            assertThat(actual.widgetIdentifier).isEqualTo("id")
            assertThat(actual.enabled).isFalse()
        }

    @Test
    fun `test that widgets are sorted by index ascending`() = runTest {
        val secondWidget =
            stubWidget(identifier = "second", defaultOrder = HomeWidgetOrder.ViewedLinks)
        val thirdWidget =
            stubWidget(identifier = "third", defaultOrder = HomeWidgetOrder.ContinueWhereLeftOff)
        val firstWidget = stubWidget(identifier = "first", defaultOrder = HomeWidgetOrder.MyAccount)

        monitorHomeWidgetConfigurationUseCase.stub {
            on { invoke() } doReturn flow {
                emit(
                    listOf(
                        HomeWidgetConfiguration(
                            widgetIdentifier = "second",
                            widgetOrder = 1,
                            enabled = true,
                        ),
                        HomeWidgetConfiguration(
                            widgetIdentifier = "third",
                            widgetOrder = 2,
                            enabled = true,
                        ),
                        HomeWidgetConfiguration(
                            widgetIdentifier = "first",
                            widgetOrder = 0,
                            enabled = true,
                        ),
                    ),
                )
                awaitCancellation()
            }
        }

        val dynamicWidgets = setOf(secondWidget, thirdWidget)
        dynamicWidgetsProvider.stub {
            on { getWidgets() } doReturn dynamicWidgets
        }

        val staticWidgets = setOf(firstWidget)
        staticWidgetsProvider.stub {
            on { getWidgets() } doReturn staticWidgets
        }

        stubGetEnabledFlaggedItemsUseCase(dynamicWidgets, staticWidgets)

        underTest.state.test {
            val actual = awaitItem() as HomeConfigurationUiState.Data
            assertThat(actual.draggableWidgets.map { it.identifier })
                .containsExactly("first", "second", "third")
                .inOrder()
        }
    }

    @Test
    fun `test that widgets are sorted by default order when no configuration exists`() = runTest {
        val thirdWidget =
            stubWidget(identifier = "third", defaultOrder = HomeWidgetOrder.entries[2])
        val firstWidget =
            stubWidget(identifier = "first", defaultOrder = HomeWidgetOrder.entries[0])
        val secondWidget =
            stubWidget(identifier = "second", defaultOrder = HomeWidgetOrder.entries[1])

        monitorHomeWidgetConfigurationUseCase.stub {
            on { invoke() } doReturn flow {
                emit(emptyList())
                awaitCancellation()
            }
        }

        val dynamicWidgets = setOf(thirdWidget, firstWidget)
        dynamicWidgetsProvider.stub {
            on { getWidgets() } doReturn dynamicWidgets
        }

        val staticWidgets = setOf(secondWidget)
        staticWidgetsProvider.stub {
            on { getWidgets() } doReturn staticWidgets
        }

        stubGetEnabledFlaggedItemsUseCase(dynamicWidgets, staticWidgets)

        underTest.state.test {
            val actual = awaitItem() as HomeConfigurationUiState.Data
            assertThat(actual.draggableWidgets.map { it.identifier })
                .containsExactly("first", "second", "third")
                .inOrder()
        }
    }

    @Test
    fun `test that allowRemoval is false if only one item is enabled`() = runTest {
        val configurationList = listOf(
            HomeWidgetConfiguration(
                widgetIdentifier = "enabledConfigurationId",
                widgetOrder = 1,
                enabled = true,
            ),
            HomeWidgetConfiguration(
                widgetIdentifier = "disabledConfigurationId",
                widgetOrder = 0,
                enabled = false,
            ),
        )

        val homeWidgets = configurationList.map {
            stubWidget(it.widgetIdentifier, HomeWidgetOrder.Banner)
        }.toSet()

        dynamicWidgetsProvider.stub {
            on { getWidgets() } doReturn homeWidgets
        }

        val staticWidgets = emptySet<HomeWidget>()
        staticWidgetsProvider.stub {
            on { getWidgets() } doReturn staticWidgets
        }

        monitorHomeWidgetConfigurationUseCase.stub {
            on { invoke() } doReturn flow {
                emit(configurationList)
                awaitCancellation()
            }
        }

        stubGetEnabledFlaggedItemsUseCase(homeWidgets, staticWidgets)

        underTest.state.test {
            val actual = awaitItem() as HomeConfigurationUiState.Data
            assertThat(actual.draggableWidgets.count { it.enabled }).isEqualTo(1)
            assertThat(actual.allowRemoval).isFalse()
        }
    }


    @Test
    fun `test that non-draggable widgets are placed in fixedWidgets and draggable widgets in draggableWidgets`() =
        runTest {
            val fixedWidget = stubWidget(
                identifier = "fixed",
                defaultOrder = HomeWidgetOrder.Banner,
                isDraggable = false,
            )
            val draggableWidget = stubWidget(
                identifier = "draggable",
                defaultOrder = HomeWidgetOrder.Shortcuts,
                isDraggable = true,
            )
            val staticWidgets = setOf(fixedWidget)
            val dynamicWidgets = setOf(draggableWidget)
            staticWidgetsProvider.stub {
                on { getWidgets() } doReturn staticWidgets
            }
            dynamicWidgetsProvider.stub {
                on { getWidgets() } doReturn dynamicWidgets
            }
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(emptyList())
                    awaitCancellation()
                }
            }
            stubGetEnabledFlaggedItemsUseCase(staticWidgets, dynamicWidgets)

            underTest.state.test {
                val actual = awaitItem() as HomeConfigurationUiState.Data
                assertThat(actual.fixedWidgets.map { it.identifier })
                    .containsExactly("fixed")
                assertThat(actual.draggableWidgets.map { it.identifier })
                    .containsExactly("draggable")
            }
        }

    @Test
    fun `test that resetWidgetStateToDefault invokes resetHomeWidgetConfigurationsUseCase`() =
        runTest {
            underTest.resetWidgetStateToDefault()

            verify(resetHomeWidgetConfigurationsUseCase).invoke()
        }

    @Test
    fun `test that updateWidgetOrder calls updateWidgetConfigurationsUseCase with correct order`() =
        runTest {
            val mapper = WidgetConfigurationItemMapper()
            val orderedItems = listOf("first", "second", "third").map { id ->
                mapper(
                    homeWidget = stubWidget(id, HomeWidgetOrder.Banner),
                    widgetConfiguration = HomeWidgetConfiguration(
                        widgetIdentifier = id,
                        widgetOrder = 0,
                        enabled = true,
                    ),
                )
            }
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(emptyList())
                    awaitCancellation()
                }
            }
            stubEmptyWidgetProviders()

            underTest.state.test {
                awaitItem()
                underTest.updateWidgetOrder(orderedItems)
                cancelAndIgnoreRemainingEvents()
            }

            val captor = argumentCaptor<List<HomeWidgetConfiguration>>()
            verify(updateWidgetConfigurationsUseCase).invoke(captor.capture())
            assertThat(captor.firstValue.map { it.widgetIdentifier to it.widgetOrder })
                .containsExactly("first" to 0, "second" to 1, "third" to 2)
                .inOrder()
        }

    @Test
    fun `test that updateWidgetOrder offsets draggable widget orders past the fixed widgets`() =
        runTest {
            val fixedShortcuts = stubWidget(
                identifier = "fixed_shortcuts",
                defaultOrder = HomeWidgetOrder.Shortcuts,
                isDraggable = false,
            )
            val fixedBanner = stubWidget(
                identifier = "fixed_banner",
                defaultOrder = HomeWidgetOrder.Banner,
                isDraggable = false,
            )
            val draggableB = stubWidget("b", HomeWidgetOrder.Recents)
            val draggableC = stubWidget("c", HomeWidgetOrder.ViewedLinks)
            val staticWidgets = setOf(fixedShortcuts, fixedBanner)
            val dynamicWidgets = setOf(draggableB, draggableC)
            staticWidgetsProvider.stub {
                on { getWidgets() } doReturn staticWidgets
            }
            dynamicWidgetsProvider.stub {
                on { getWidgets() } doReturn dynamicWidgets
            }
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow {
                    emit(emptyList())
                    awaitCancellation()
                }
            }
            stubGetEnabledFlaggedItemsUseCase(staticWidgets, dynamicWidgets)

            val mapper = WidgetConfigurationItemMapper()
            // Simulate the user dragging "c" to the top of the draggable list.
            val orderedItems = listOf(draggableC, draggableB).map {
                mapper(homeWidget = it, widgetConfiguration = null)
            }

            underTest.state.test {
                awaitItem()
                underTest.updateWidgetOrder(orderedItems)
                cancelAndIgnoreRemainingEvents()
            }

            val captor = argumentCaptor<List<HomeWidgetConfiguration>>()
            verify(updateWidgetConfigurationsUseCase).invoke(captor.capture())
            assertThat(captor.firstValue.map { it.widgetIdentifier to it.widgetOrder })
                .containsExactly("c" to 3, "b" to 4)
                .inOrder()
        }

    @Test
    fun `test that updateWidgetOrder does not invoke update use case while state is still loading`() =
        runTest {
            // Upstream flow never emits, so state.value stays at Loading and
            // updateWidgetOrder should short-circuit instead of saving anything.
            monitorHomeWidgetConfigurationUseCase.stub {
                on { invoke() } doReturn flow { awaitCancellation() }
            }
            val orderedItems = listOf(
                WidgetConfigurationItemMapper().invoke(
                    homeWidget = stubWidget("a", HomeWidgetOrder.MyAccount),
                    widgetConfiguration = null,
                ),
            )

            underTest.updateWidgetOrder(orderedItems)

            verifyNoInteractions(updateWidgetConfigurationsUseCase)
        }

    @ParameterizedTest(name = "flag enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that state isCustomiseNavigationEnabled matches the customisable bottom navigation flag`(
        isEnabled: Boolean,
    ) = runTest {
        stubCustomisableBottomNavigationFlag(isEnabled)
        stubEmptyConfigurations()
        stubEmptyWidgetProviders()

        underTest.state.test {
            val actual = awaitItem() as HomeConfigurationUiState.Data
            assertThat(actual.isCustomiseNavigationEnabled).isEqualTo(isEnabled)
        }
    }

    @Test
    fun `test that state isCustomiseNavigationEnabled is false when getting the flag fails`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.CustomisableBottomNavigation) } doThrow
                    RuntimeException("Flag failure")
            }
            stubEmptyConfigurations()
            stubEmptyWidgetProviders()

            underTest.state.test {
                val actual = awaitItem() as HomeConfigurationUiState.Data
                assertThat(actual.isCustomiseNavigationEnabled).isFalse()
            }
        }

    private fun stubCustomisableBottomNavigationFlag(isEnabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.CustomisableBottomNavigation) } doReturn isEnabled
        }
    }

    private fun stubEmptyConfigurations() {
        monitorHomeWidgetConfigurationUseCase.stub {
            on { invoke() } doReturn flow {
                emit(emptyList())
                awaitCancellation()
            }
        }
    }

    private fun stubWidget(
        identifier: String,
        defaultOrder: HomeWidgetOrder,
        isDraggable: Boolean = true,
        isConfigurable: Boolean = true,
    ): HomeWidget {
        return mock<HomeWidget> {
            on { this.identifier } doReturn identifier
            on { this.defaultOrder } doReturn defaultOrder
            on { canDelete } doReturn true
            on { this.isDraggable } doReturn isDraggable
            on { this.isConfigurable } doReturn isConfigurable
            on { getWidgetName() } doReturn LocalizedText.Literal("Test")
        }
    }

    private fun stubGetEnabledFlaggedItemsUseCase(vararg widgetSets: Set<HomeWidget>) {
        getEnabledFlaggedItemsUseCase.stub {
            widgetSets.forEach { set ->
                on { invoke(set) } doReturn flow { emit(set) }
            }
        }
    }

    /**
     * Stubs both widget providers to return empty sets and primes the enabled-flagged
     * lookup so the state flow can materialise into [HomeConfigurationUiState.Data]
     * without contributing any items.
     */
    private fun stubEmptyWidgetProviders() {
        dynamicWidgetsProvider.stub {
            on { getWidgets() } doReturn emptySet()
        }
        staticWidgetsProvider.stub {
            on { getWidgets() } doReturn emptySet()
        }
        stubGetEnabledFlaggedItemsUseCase(emptySet())
    }
}