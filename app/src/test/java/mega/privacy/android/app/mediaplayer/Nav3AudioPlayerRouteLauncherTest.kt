package mega.privacy.android.app.mediaplayer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.mediaplayer.miniplayer.hostKeyOf
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerCurrentLaunch
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.navigation.AudioPlayerScreenNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

// ComponentName is a final class in Android SDK — its constructor is a stub in JVM unit tests
// (does not store arguments), so getClassName() always returns null. To avoid this, the
// Android-dependent check is extracted to targetsAudioPlayer() which is stubbed via spy.

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class Nav3AudioPlayerRouteLauncherTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val context = mock<Context>()

    // The host key is the launching activity's class name, so the launch context has to be
    // an activity for the lookup to have anything to ask about.
    private val launchContext = mock<Activity>()
    private var launchSourceHolder = AudioPlayerLaunchSourceHolder()
    private var sessionSignals = AudioPlayerSessionSignals()
    private var currentLaunch = AudioPlayerCurrentLaunch()
    private var underTest = spy(
        Nav3AudioPlayerRouteLauncher(
            context = context,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            launchSourceHolder = launchSourceHolder,
            sessionSignals = sessionSignals,
            currentLaunch = currentLaunch,
        )
    )

    private val audioPlayerIntent: Intent = mock()
    private val otherIntent: Intent = mock()

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase, context)
        launchSourceHolder = AudioPlayerLaunchSourceHolder()
        sessionSignals = AudioPlayerSessionSignals()
        currentLaunch = AudioPlayerCurrentLaunch()
        underTest = spy(
            Nav3AudioPlayerRouteLauncher(
                context = context,
                getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
                launchSourceHolder = launchSourceHolder,
                sessionSignals = sessionSignals,
                currentLaunch = currentLaunch,
            )
        )
        doReturn(true).whenever(underTest).targetsAudioPlayer(audioPlayerIntent)
        doReturn(false).whenever(underTest).targetsAudioPlayer(otherIntent)
    }

    @Test
    fun `test that routeOrNull returns null when feature flag is disabled`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(false)

        val result = underTest.routeOrNull(audioPlayerIntent)

        assertThat(result).isNull()
    }

    @Test
    fun `test that routeOrNull returns null when feature flag check throws`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp))
            .thenThrow(RuntimeException("flag error"))

        val result = underTest.routeOrNull(audioPlayerIntent)

        assertThat(result).isNull()
    }

    @Test
    fun `test that routeOrNull returns null when intent does not target audio player`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)

        val result = underTest.routeOrNull(otherIntent)

        assertThat(result).isNull()
    }

    @Test
    fun `test that routeOrNull returns AudioPlayerScreenNavKey when flag is enabled and component matches`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)

            val result = underTest.routeOrNull(audioPlayerIntent)

            assertThat(result).isInstanceOf(AudioPlayerScreenNavKey::class.java)
        }

    @Test
    fun `test that routeOrNull stashes intent in holder when routing succeeds`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)

        val key = underTest.routeOrNull(audioPlayerIntent) as AudioPlayerScreenNavKey

        assertThat(launchSourceHolder.consume(key.launchId)).isEqualTo(audioPlayerIntent)
    }

    @Test
    fun `test that playInVisibleMiniPlayer hands the launch to the service when a bar is visible`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)
            whenever(audioPlayerIntent.extras).thenReturn(mock<Bundle>())
            sessionSignals.setMiniPlayerVisible(hostKeyOf(launchContext), "bar-1", visible = true)
            val wasRunning = AudioPlayerService.isRunning
            AudioPlayerService.isRunning = true
            try {
                val handled = underTest.playInVisibleMiniPlayer(launchContext, audioPlayerIntent)

                assertThat(handled).isTrue()
                // The player screen reads the source of the track it shows from the launch
                // intent, and this launch never opened it.
                assertThat(currentLaunch.intent.value).isEqualTo(audioPlayerIntent)
            } finally {
                AudioPlayerService.isRunning = wasRunning
            }
            // The intent reaches the service. Its extras are not asserted: this is a plain JVM
            // test, where the stubbed android.jar drops what is written to an Intent.
            verify(context).startService(any())
        }

    @Test
    fun `test that playInVisibleMiniPlayer does nothing when the service is not running`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)
            whenever(audioPlayerIntent.extras).thenReturn(mock<Bundle>())
            sessionSignals.setMiniPlayerVisible(hostKeyOf(launchContext), "bar-1", visible = true)
            val wasRunning = AudioPlayerService.isRunning
            AudioPlayerService.isRunning = false

            try {
                val handled = underTest.playInVisibleMiniPlayer(launchContext, audioPlayerIntent)

                // Starting the service here would create the session the stale signal only
                // claimed, with nothing on screen to show for the tap.
                assertThat(handled).isFalse()
            } finally {
                AudioPlayerService.isRunning = wasRunning
            }
            verify(context, never()).startService(any())
        }

    @Test
    fun `test that playInVisibleMiniPlayer does nothing when no bar is visible`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)
        whenever(audioPlayerIntent.extras).thenReturn(mock<Bundle>())

        val handled = underTest.playInVisibleMiniPlayer(launchContext, audioPlayerIntent)

        assertThat(handled).isFalse()
        verify(context, never()).startService(any())
        // Nothing was handed to the service, so the player screen has nothing to adopt.
        assertThat(currentLaunch.intent.value).isNull()
    }

    @Test
    fun `test that playInVisibleMiniPlayer does nothing when the revamp flag is off`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(false)
        whenever(audioPlayerIntent.extras).thenReturn(mock<Bundle>())
        sessionSignals.setMiniPlayerVisible(hostKeyOf(launchContext), "bar-1", visible = true)

        val handled = underTest.playInVisibleMiniPlayer(launchContext, audioPlayerIntent)

        assertThat(handled).isFalse()
        verify(context, never()).startService(any())
    }

    @Test
    fun `test that playInVisibleMiniPlayer does nothing when the intent is not for the audio player`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerRevamp)).thenReturn(true)
            whenever(otherIntent.extras).thenReturn(mock<Bundle>())
            sessionSignals.setMiniPlayerVisible(hostKeyOf(launchContext), "bar-1", visible = true)

            val handled = underTest.playInVisibleMiniPlayer(launchContext, otherIntent)

            assertThat(handled).isFalse()
            verify(context, never()).startService(any())
        }

    @Test
    fun `test that targetsAudioPlayer returns false when component class name is null`() {
        val result = Nav3AudioPlayerRouteLauncher(
            context = context,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            launchSourceHolder = launchSourceHolder,
            sessionSignals = sessionSignals,
            currentLaunch = currentLaunch,
        ).targetsAudioPlayer(audioPlayerIntent)

        // In JVM unit tests ComponentName.getClassName() is a stub returning null,
        // so this validates the false branch — instrumented tests cover the true branch.
        assertThat(result).isFalse()
    }

    @Test
    fun `test that consume clears the stored intent`() {
        launchSourceHolder.put("id", mock())
        launchSourceHolder.consume("id")
        assertThat(launchSourceHolder.consume("id")).isNull()
    }
}
