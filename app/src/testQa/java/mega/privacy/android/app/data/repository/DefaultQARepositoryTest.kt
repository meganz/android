package mega.privacy.android.app.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.app.data.gateway.FeatureFlagPreferencesGateway
import mega.privacy.android.app.domain.repository.QARepository
import mega.privacy.android.domain.entity.Feature
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultQARepositoryTest{
    private lateinit var underTest: QARepository

    private val features = (0..4).map {
        object : Feature {
            override val name: String = it.toString()
            override val description: String = it.toString()
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val featureFlagPreferencesGateway = mock<FeatureFlagPreferencesGateway>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        underTest = DefaultQARepository(
            distributionGateway = mock(),
            ioDispatcher = dispatcher,
            features = features.toSet(),
            featureFlagPreferencesGateway = featureFlagPreferencesGateway,
            booleanPreferenceMapper = mock()
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test that all features are returned`() = runTest {
        assertThat(underTest.getAllFeatures()).containsExactlyElementsIn(features)
    }

    @Test
    fun `test that clearFeature removes the local value from the gateway`() =
        runTest(dispatcher) {
            underTest.clearFeature("featureName")

            verify(featureFlagPreferencesGateway).clearFeature("featureName")
        }

    @Test
    fun `test that clearAllFeatures removes all local values from the gateway`() =
        runTest(dispatcher) {
            underTest.clearAllFeatures()

            verify(featureFlagPreferencesGateway).clearAllFeatures()
        }

}