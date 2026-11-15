package mega.privacy.android.app.presentation.settings.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.app.presentation.settings.model.cameraUploadsTargetPreference
import mega.privacy.android.app.presentation.settings.model.customiseNavigationTargetPreference
import mega.privacy.android.app.presentation.settings.model.startScreenTargetPreference
import mega.privacy.android.app.presentation.settings.model.storageTargetPreference
import mega.privacy.android.navigation.destination.CustomiseNavigationNavKey
import mega.privacy.android.navigation.destination.SecuritySettingsNavKey
import mega.privacy.android.navigation.destination.SettingsCameraUploadsNavKey
import mega.privacy.android.navigation.destination.SettingsHomeNavKey
import mega.privacy.android.navigation.destination.qrCodeSettingsTargetPreference
import mega.privacy.android.navigation.settings.arguments.TargetPreference
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SettingsNavKeysMapperTest {

    private lateinit var underTest: SettingsNavKeysMapper

    @BeforeEach
    fun setUp() {
        underTest = SettingsNavKeysMapper()
    }

    @Test
    fun `test that invoke returns the landing screen only when the target is null`() {
        assertThat(underTest(null)).containsExactly(SettingsHomeNavKey)
    }

    @Test
    fun `test that invoke returns the camera uploads screen above the landing screen when the target is camera uploads`() {
        assertThat(underTest(cameraUploadsTargetPreference))
            .containsExactly(SettingsHomeNavKey, SettingsCameraUploadsNavKey())
            .inOrder()
    }

    @Test
    fun `test that invoke returns the customise navigation screen above the landing screen when the target is customise navigation`() {
        assertThat(underTest(customiseNavigationTargetPreference))
            .containsExactly(SettingsHomeNavKey, CustomiseNavigationNavKey(returnToSettings = false))
            .inOrder()
    }

    @Test
    fun `test that invoke returns the security screen above the landing screen when the target is the QR code settings`() {
        assertThat(underTest(qrCodeSettingsTargetPreference))
            .containsExactly(SettingsHomeNavKey, SecuritySettingsNavKey)
            .inOrder()
    }

    @ParameterizedTest(name = "target: {0}")
    @MethodSource("provideTargetsWithoutComposeScreen")
    fun `test that invoke returns the landing screen only when the target has no Compose screen`(
        targetPreference: TargetPreference,
    ) {
        assertThat(underTest(targetPreference)).containsExactly(SettingsHomeNavKey)
    }

    private fun provideTargetsWithoutComposeScreen() = listOf(
        Arguments.of(startScreenTargetPreference),
        Arguments.of(storageTargetPreference),
        Arguments.of(
            TargetPreference(
                preferenceId = "unknown",
                requiresNavigation = true,
                rootKey = "unknown",
            )
        ),
    )
}
