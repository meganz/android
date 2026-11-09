package mega.privacy.android.domain.usecase.featureflag

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.ConditionallyEnabled
import mega.privacy.android.domain.entity.navigation.Flagged
import mega.privacy.android.domain.entity.navigation.MultiFlagged
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetEnabledFlaggedItemsUseCaseTest {
    private lateinit var underTest: GetEnabledFlaggedItemsUseCase

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val enabledFeature = mock<Feature>()
    private val otherEnabledFeature = mock<Feature>()
    private val disabledFeature = mock<Feature>()

    @BeforeAll
    fun setUp() {
        underTest = GetEnabledFlaggedItemsUseCase(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase)
        wheneverBlocking { getFeatureFlagValueUseCase(enabledFeature) }.thenReturn(true)
        wheneverBlocking { getFeatureFlagValueUseCase(otherEnabledFeature) }.thenReturn(true)
        wheneverBlocking { getFeatureFlagValueUseCase(disabledFeature) }.thenReturn(false)
    }

    @Test
    fun `test that invoke keeps items that are not flagged`() = runTest {
        val item = Any()

        underTest(setOf(item)).test {
            assertThat(awaitItem()).containsExactly(item)
        }
    }

    @Test
    fun `test that invoke keeps a flagged item when its feature is on`() = runTest {
        val item = TestFlagged(enabledFeature)

        underTest(setOf(item)).test {
            assertThat(awaitItem()).containsExactly(item)
        }
    }

    @Test
    fun `test that invoke removes a flagged item when its feature is off`() = runTest {
        underTest(setOf(TestFlagged(disabledFeature))).test {
            assertThat(awaitItem()).isEmpty()
        }
    }

    @Test
    fun `test that invoke keeps a multi flagged item when all its features are on`() = runTest {
        val item = TestMultiFlagged(enabledFeature, setOf(otherEnabledFeature))

        underTest(setOf(item)).test {
            assertThat(awaitItem()).containsExactly(item)
        }
    }

    @Test
    fun `test that invoke removes a multi flagged item when its main feature is off`() = runTest {
        val item = TestMultiFlagged(disabledFeature, setOf(enabledFeature))

        underTest(setOf(item)).test {
            assertThat(awaitItem()).isEmpty()
        }
    }

    @Test
    fun `test that invoke removes a multi flagged item when an additional feature is off`() =
        runTest {
            val item = TestMultiFlagged(enabledFeature, setOf(otherEnabledFeature, disabledFeature))

            underTest(setOf(item)).test {
                assertThat(awaitItem()).isEmpty()
            }
        }

    @Test
    fun `test that invoke keeps a conditionally enabled item when its condition is met`() =
        runTest {
            val item = TestConditionallyEnabled(enabledFeature, isConditionMet = true)

            underTest(setOf(item)).test {
                assertThat(awaitItem()).containsExactly(item)
            }
        }

    @Test
    fun `test that invoke removes a conditionally enabled item when its condition is not met`() =
        runTest {
            val item = TestConditionallyEnabled(enabledFeature, isConditionMet = false)

            underTest(setOf(item)).test {
                assertThat(awaitItem()).isEmpty()
            }
        }

    @Test
    fun `test that invoke does not check the condition when the feature of the item is off`() =
        runTest {
            val item = TestConditionallyEnabled(disabledFeature, isConditionMet = true)

            underTest(setOf(item)).test {
                assertThat(awaitItem()).isEmpty()
            }
            assertThat(item.monitorEnabledCallCount).isEqualTo(0)
        }

    @Test
    fun `test that invoke adds a conditionally enabled item when its condition becomes met`() =
        runTest {
            val staticItem = TestFlagged(enabledFeature)
            val item = TestConditionallyEnabled(enabledFeature, isConditionMet = false)

            underTest(setOf(staticItem, item)).test {
                assertThat(awaitItem()).containsExactly(staticItem)

                item.condition.value = true

                assertThat(awaitItem()).containsExactly(staticItem, item).inOrder()
            }
        }

    @Test
    fun `test that invoke removes a conditionally enabled item when its condition is no longer met`() =
        runTest {
            val staticItem = TestFlagged(enabledFeature)
            val item = TestConditionallyEnabled(enabledFeature, isConditionMet = true)

            underTest(setOf(item, staticItem)).test {
                assertThat(awaitItem()).containsExactly(item, staticItem).inOrder()

                item.condition.value = false

                assertThat(awaitItem()).containsExactly(staticItem)
            }
        }

    @Test
    fun `test that invoke reads the feature flags only once when a condition changes`() =
        runTest {
            val item = TestConditionallyEnabled(enabledFeature, isConditionMet = false)

            underTest(setOf(item)).test {
                awaitItem()
                item.condition.value = true
                awaitItem()
            }
            verify(getFeatureFlagValueUseCase, times(1)).invoke(enabledFeature)
        }

    @Test
    fun `test that invoke removes only the failing item when a condition throws`() = runTest {
        val staticItem = TestFlagged(enabledFeature)
        val failingItem = TestFailingConditionallyEnabled(enabledFeature)
        val item = TestConditionallyEnabled(enabledFeature, isConditionMet = true)

        underTest(setOf(staticItem, failingItem, item)).test {
            assertThat(awaitItem()).containsExactly(staticItem, item).inOrder()
        }
    }

    private data class TestFlagged(override val feature: Feature) : Flagged

    private class TestFailingConditionallyEnabled(
        override val feature: Feature,
    ) : Flagged, ConditionallyEnabled {
        override fun monitorEnabled(): Flow<Boolean> = flow { throw RuntimeException() }
    }

    private class TestConditionallyEnabled(
        override val feature: Feature,
        isConditionMet: Boolean,
    ) : Flagged, ConditionallyEnabled {
        val condition = MutableStateFlow(isConditionMet)
        var monitorEnabledCallCount = 0

        override fun monitorEnabled(): Flow<Boolean> {
            monitorEnabledCallCount++
            return condition
        }
    }

    private data class TestMultiFlagged(
        override val feature: Feature,
        override val additionalFeatures: Set<Feature>,
    ) : MultiFlagged
}
