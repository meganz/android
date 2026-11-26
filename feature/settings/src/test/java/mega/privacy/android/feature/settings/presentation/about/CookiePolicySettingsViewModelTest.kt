package mega.privacy.android.feature.settings.presentation.about

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.login.GetSessionTransferURLUseCase
import mega.privacy.android.feature.settings.presentation.about.model.CookiePolicySettingsUiState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CookiePolicySettingsViewModelTest {

    private lateinit var underTest: CookiePolicySettingsViewModel

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getSessionTransferURLUseCase = mock<GetSessionTransferURLUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = CookiePolicySettingsViewModel(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getSessionTransferURLUseCase = getSessionTransferURLUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getFeatureFlagValueUseCase, getSessionTransferURLUseCase)
    }

    private fun stubAdsFeatureFlag(isEnabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.GoogleAdsFeatureFlag) } doReturn isEnabled
        }
    }

    @Test
    fun `test that uiState has no open cookie policy event initially`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem().openCookiePolicyEvent)
                .isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onClick opens the public cookie policy url when the ads are disabled`() =
        runTest {
            stubAdsFeatureFlag(false)

            underTest.uiState.test {
                awaitItem()
                underTest.onClick()

                assertThat(awaitOpenedUrl()).isEqualTo(PUBLIC_COOKIE_POLICY_URL)
            }
            verifyNoInteractions(getSessionTransferURLUseCase)
        }

    @Test
    fun `test that onClick opens the session cookie policy url when the ads are enabled`() =
        runTest {
            stubAdsFeatureFlag(true)
            getSessionTransferURLUseCase.stub {
                onBlocking { invoke("cookie") } doReturn SESSION_URL
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onClick()

                assertThat(awaitOpenedUrl()).isEqualTo(SESSION_URL)
            }
        }

    @Test
    fun `test that onClick opens the public cookie policy url when the session url fails`() =
        runTest {
            stubAdsFeatureFlag(true)
            getSessionTransferURLUseCase.stub {
                onBlocking { invoke(any()) } doThrow RuntimeException()
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onClick()

                assertThat(awaitOpenedUrl()).isEqualTo(PUBLIC_COOKIE_POLICY_URL)
            }
        }

    @Test
    fun `test that onOpenCookiePolicyEventConsumed consumes the open cookie policy event`() =
        runTest {
            stubAdsFeatureFlag(false)

            underTest.uiState.test {
                awaitItem()
                underTest.onClick()
                awaitItem()
                underTest.onOpenCookiePolicyEventConsumed()

                assertThat(awaitItem().openCookiePolicyEvent)
                    .isInstanceOf(StateEventWithContentConsumed::class.java)
            }
        }

    private suspend fun ReceiveTurbine<CookiePolicySettingsUiState>.awaitOpenedUrl(): String {
        val event = awaitItem().openCookiePolicyEvent
        assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
        return (event as StateEventWithContentTriggered<String>).content
    }

    companion object {
        private const val PUBLIC_COOKIE_POLICY_URL = "https://mega.io/cookie"
        private const val SESSION_URL = "https://mega.nz/#sitetransfer!session"
    }
}
