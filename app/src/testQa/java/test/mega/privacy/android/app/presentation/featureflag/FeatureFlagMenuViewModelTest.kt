package mega.privacy.android.app.presentation.featureflag

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.app.domain.usecase.ClearAllFeatureFlagsUseCase
import mega.privacy.android.app.domain.usecase.ClearFeatureFlagUseCase
import mega.privacy.android.app.domain.usecase.GetAllFeatureFlags
import mega.privacy.android.app.domain.usecase.MonitorLocalFeatureFlagNamesUseCase
import mega.privacy.android.app.domain.usecase.SetFeatureFlag
import mega.privacy.android.app.presentation.featureflag.FeatureFlagMenuViewModel
import mega.privacy.android.app.presentation.featureflag.model.toFeatureFlag
import mega.privacy.android.domain.entity.Feature
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@ExperimentalCoroutinesApi
class FeatureFlagMenuViewModelTest {
    private lateinit var underTest: FeatureFlagMenuViewModel
    private val setFeatureFlag = mock<SetFeatureFlag>()
    private val getAllFeatureFlags = mock<GetAllFeatureFlags> {
        on { invoke() }.thenReturn(emptyFlow())
    }
    private val clearFeatureFlagUseCase = mock<ClearFeatureFlagUseCase>()
    private val monitorLocalFeatureFlagNamesUseCase = mock<MonitorLocalFeatureFlagNamesUseCase> {
        on { invoke() }.thenReturn(flowOf(emptySet()))
    }
    private val clearAllFeatureFlagsUseCase = mock<ClearAllFeatureFlagsUseCase>()
    private val scheduler = TestCoroutineScheduler()
    private val standardDispatcher = StandardTestDispatcher(scheduler)

    @Before
    fun setUp() {
        Dispatchers.setMain(standardDispatcher)
        initViewModel()
    }

    private fun initViewModel() {
        underTest =
            FeatureFlagMenuViewModel(
                setFeatureFlag = setFeatureFlag,
                getAllFeatureFlags = getAllFeatureFlags,
                featureFlagMapper = ::toFeatureFlag,
                clearFeatureFlagUseCase = clearFeatureFlagUseCase,
                monitorLocalFeatureFlagNamesUseCase = monitorLocalFeatureFlagNamesUseCase,
                clearAllFeatureFlagsUseCase = clearAllFeatureFlagsUseCase,
            )
    }

    @Test
    fun `test that state marks only the features with a local value as set locally`() =
        runTest(standardDispatcher) {
            val localFeature = testFeature("local")
            val remoteFeature = testFeature("remote")
            whenever(getAllFeatureFlags())
                .thenReturn(flowOf(mapOf(localFeature to false, remoteFeature to true)))
            whenever(monitorLocalFeatureFlagNamesUseCase()).thenReturn(flowOf(setOf("local")))
            initViewModel()

            scheduler.advanceUntilIdle()

            val flags = underTest.state.value.featureFlags.associateBy { it.featureName }
            assertThat(flags.getValue("local").isSetLocally).isTrue()
            assertThat(flags.getValue("remote").isSetLocally).isFalse()
        }

    @Test
    fun `test that state has local feature flags when one feature has a local value`() =
        runTest(standardDispatcher) {
            whenever(getAllFeatureFlags()).thenReturn(
                flowOf(mapOf(testFeature("local") to false, testFeature("remote") to true))
            )
            whenever(monitorLocalFeatureFlagNamesUseCase()).thenReturn(flowOf(setOf("local")))
            initViewModel()

            scheduler.advanceUntilIdle()

            assertThat(underTest.state.value.hasLocalFeatureFlags).isTrue()
        }

    @Test
    fun `test that state has no local feature flags when no feature has a local value`() =
        runTest(standardDispatcher) {
            whenever(getAllFeatureFlags())
                .thenReturn(flowOf(mapOf(testFeature("remote") to true)))
            initViewModel()

            scheduler.advanceUntilIdle()

            assertThat(underTest.state.value.hasLocalFeatureFlags).isFalse()
        }

    @Test
    fun `test that resetAllFeatures calls clearAllFeatureFlagsUseCase`() =
        runTest(standardDispatcher) {
            underTest.resetAllFeatures()
            scheduler.advanceUntilIdle()

            verify(clearAllFeatureFlagsUseCase).invoke()
        }

    @Test
    fun `test that resetFeature calls clearFeatureFlagUseCase`() = runTest(standardDispatcher) {
        underTest.resetFeature("featureName")
        scheduler.advanceUntilIdle()

        verify(clearFeatureFlagUseCase).invoke("featureName")
    }


    @Test
    fun `test that initial state is returned as empty`() {
        runTest {
            underTest.state.test {
                val initial = awaitItem()
                assertTrue(initial.featureFlags.isEmpty())
            }
        }
    }

    @Test
    fun `test that features list is not empty`() {
        val feature = mock<Feature> { on { name }.thenReturn("featureName") }
        val map = mapOf(feature to false)
        runTest {
            whenever(getAllFeatureFlags()).thenReturn(flowOf(map))
            underTest.state.map {
                assertEquals(it.featureFlags[0].featureName, "featureName")
                assertEquals(it.featureFlags[0].isEnabled, false)
            }
        }
    }

    @Test
    fun `test that insert feature flag use case gets called`() {
        runTest {
            underTest.setFeatureEnabled("featureName", false)
            scheduler.advanceUntilIdle()
            verify(setFeatureFlag, times(1))("featureName", false)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testFeature(featureName: String) = object : Feature {
        override val name = featureName
        override val description = "$featureName description"
    }
}