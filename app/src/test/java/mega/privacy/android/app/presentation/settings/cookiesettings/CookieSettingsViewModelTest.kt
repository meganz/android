package mega.privacy.android.app.presentation.settings.cookiesettings

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.fragments.settingsFragments.cookie.CookieSettingsViewModel
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.settings.cookie.CookieType
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.setting.GetCookieSettingsUseCase
import mega.privacy.android.domain.usecase.setting.UpdateCookieSettingsUseCase
import mega.privacy.android.domain.usecase.setting.UpdateCrashAndPerformanceReportersUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CookieSettingsViewModelTest {

    private lateinit var underTest: CookieSettingsViewModel
    private val getCookieSettingsUseCase = mock<GetCookieSettingsUseCase>()
    private val updateCookieSettingsUseCase = mock<UpdateCookieSettingsUseCase>()
    private val updateCrashAndPerformanceReportersUseCase =
        mock<UpdateCrashAndPerformanceReportersUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val coroutineScope = CoroutineScope(extension.testDispatcher)

    fun initTestClass() {
        underTest = CookieSettingsViewModel(
            getCookieSettingsUseCase = getCookieSettingsUseCase,
            updateCookieSettingsUseCase = updateCookieSettingsUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            updateCrashAndPerformanceReportersUseCase = updateCrashAndPerformanceReportersUseCase,
            applicationScope = coroutineScope,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            getCookieSettingsUseCase,
            updateCookieSettingsUseCase,
            getFeatureFlagValueUseCase,
            updateCrashAndPerformanceReportersUseCase,
        )
    }

    private fun provideShowAdsCookiePreferenceParameters(): Stream<Arguments> {
        return Stream.of(
            Arguments.of(true, true),
            Arguments.of(false, false)
        )
    }

    @ParameterizedTest(name = "when all Feature flags are: {0}, then showAdsCookiePreference is: {1}")
    @MethodSource("provideShowAdsCookiePreferenceParameters")
    fun `test that showAdsCookiePreference is updated when checkForInAppAdvertisementUseCase is successful`(
        input: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(any())).thenReturn(input)
        initTestClass()
        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.showAdsCookiePreference).isEqualTo(expected)
        }
    }

    @Test
    fun `test that showAdsCookiePreference is false when checkForInAppAdvertisementUseCase is not successful`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(any())).thenAnswer {
                throw Exception()
            }
            initTestClass()
            underTest.uiState.test {
                val state = awaitItem()
                assertThat(state.showAdsCookiePreference).isEqualTo(false)
            }
        }

    @Test
    fun `test that updateCrashAndPerformanceReportersUseCase is invoked when updateCookieSettingsUseCase is successful`() =
        runTest {
            val enabledCookies = setOf(CookieType.ESSENTIAL)
            whenever(updateCookieSettingsUseCase(enabledCookies)).thenReturn(Unit)
            initTestClass()
            underTest.saveCookieSettings()
            verify(updateCrashAndPerformanceReportersUseCase).invoke(enabledCookies)
        }

    @Test
    fun `test that update cookie is invoked when changeCookie is called`() = runTest {
        val cookie = CookieType.ESSENTIAL
        val enable = true
        initTestClass()
        underTest.changeCookie(cookie, enable)
        verify(updateCookieSettingsUseCase).invoke(any())
    }

    @Test
    fun `test that toggleCookies is invoked when toggleCookies is called`() = runTest {
        val enable = true
        initTestClass()
        underTest.toggleCookies(enable)
        verify(updateCookieSettingsUseCase).invoke(any())
    }

    @Test
    fun `test that enabledCookies is the saved settings when getCookieSettingsUseCase succeeds`() =
        runTest {
            val savedCookies = setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS)
            whenever(getCookieSettingsUseCase()).thenReturn(savedCookies)
            initTestClass()
            underTest.uiState.test {
                assertThat(awaitItem().enabledCookies).isEqualTo(savedCookies)
            }
        }

    @Test
    fun `test that enabledCookies is reset to essential when getCookieSettingsUseCase fails`() =
        runTest {
            whenever(getCookieSettingsUseCase()).thenAnswer { throw Exception() }
            initTestClass()
            underTest.uiState.test {
                assertThat(awaitItem().enabledCookies).containsExactly(CookieType.ESSENTIAL)
            }
        }

    @Test
    fun `test that changeCookie adds the cookie to enabledCookies when enable is true`() =
        runTest {
            whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
            initTestClass()
            underTest.changeCookie(CookieType.ANALYTICS, true)
            underTest.uiState.test {
                assertThat(awaitItem().enabledCookies)
                    .containsExactly(CookieType.ESSENTIAL, CookieType.ANALYTICS)
            }
            verify(updateCookieSettingsUseCase)
                .invoke(setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS))
        }

    @Test
    fun `test that changeCookie removes the cookie from enabledCookies when enable is false`() =
        runTest {
            whenever(getCookieSettingsUseCase())
                .thenReturn(setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS))
            initTestClass()
            underTest.changeCookie(CookieType.ANALYTICS, false)
            underTest.uiState.test {
                assertThat(awaitItem().enabledCookies).containsExactly(CookieType.ESSENTIAL)
            }
            verify(updateCookieSettingsUseCase).invoke(setOf(CookieType.ESSENTIAL))
        }

    @Test
    fun `test that toggleCookies enables all cookies when enable is true`() = runTest {
        whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
        initTestClass()
        underTest.toggleCookies(true)
        underTest.uiState.test {
            assertThat(awaitItem().enabledCookies).isEqualTo(CookieType.entries.toSet())
        }
        verify(updateCookieSettingsUseCase).invoke(CookieType.entries.toSet())
    }

    @Test
    fun `test that toggleCookies resets to essential cookies when enable is false`() = runTest {
        whenever(getCookieSettingsUseCase())
            .thenReturn(setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS))
        initTestClass()
        underTest.toggleCookies(false)
        underTest.uiState.test {
            assertThat(awaitItem().enabledCookies).containsExactly(CookieType.ESSENTIAL)
        }
        verify(updateCookieSettingsUseCase).invoke(setOf(CookieType.ESSENTIAL))
    }

    @Test
    fun `test that saveCookieSettings adds ADS_CHECK when showAdsCookiePreference is true and cookies changed`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(any())).thenReturn(true)
            whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
            initTestClass()
            underTest.changeCookie(CookieType.ANALYTICS, true)
            val expected = setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS, CookieType.ADS_CHECK)
            underTest.uiState.test {
                assertThat(awaitItem().enabledCookies).isEqualTo(expected)
            }
            verify(updateCookieSettingsUseCase).invoke(expected)
        }

    @Test
    fun `test that saveCookieSettings does not add ADS_CHECK when showAdsCookiePreference is false`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(any())).thenReturn(false)
            whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
            initTestClass()
            underTest.changeCookie(CookieType.ANALYTICS, true)
            verify(updateCookieSettingsUseCase)
                .invoke(setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS))
        }

    @Test
    fun `test that saveCookieSettings keeps the latest cookies when a newer change cancels an earlier save`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(any())).thenReturn(false)
            whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
            stubFirstTwoSavesPending()
            initTestClass()

            underTest.changeCookie(CookieType.ANALYTICS, true)
            underTest.changeCookie(CookieType.ANALYTICS, false)
            underTest.changeCookie(CookieType.ANALYTICS, true)

            val expected = setOf(CookieType.ESSENTIAL, CookieType.ANALYTICS)
            assertThat(underTest.uiState.value.enabledCookies).isEqualTo(expected)
            verify(updateCrashAndPerformanceReportersUseCase).invoke(expected)
            assertThat(underTest.onUpdateResult().value).isTrue()
        }

    @Test
    fun `test that saveCookieSettings does not reload the cookie settings when a newer change cancels an earlier save`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(any())).thenReturn(false)
            whenever(getCookieSettingsUseCase()).thenReturn(setOf(CookieType.ESSENTIAL))
            stubFirstTwoSavesPending()
            initTestClass()

            underTest.changeCookie(CookieType.ANALYTICS, true)
            underTest.changeCookie(CookieType.ANALYTICS, false)
            underTest.changeCookie(CookieType.ANALYTICS, true)

            verify(getCookieSettingsUseCase, times(1)).invoke()
        }

    private fun stubFirstTwoSavesPending() {
        val pendingSave = CompletableDeferred<Unit>()
        var saveCount = 0
        updateCookieSettingsUseCase.stub {
            onBlocking { invoke(any()) } doSuspendableAnswer {
                saveCount++
                if (saveCount <= 2) pendingSave.await()
            }
        }
    }

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension()
    }
}
