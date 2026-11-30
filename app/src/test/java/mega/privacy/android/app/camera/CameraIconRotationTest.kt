package mega.privacy.android.app.camera

import android.view.Surface
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CameraIconRotationTest {

    @ParameterizedTest(name = "device orientation {0}, display rotation {1} -> {2}")
    @MethodSource("portraitLockedCases")
    fun `test that getCameraIconRotation counter rotates the icons when the display does not rotate`(
        deviceOrientation: Int,
        displayRotation: Int,
        expected: Int,
    ) {
        assertThat(getCameraIconRotation(deviceOrientation, displayRotation)).isEqualTo(expected)
    }

    @ParameterizedTest(name = "device orientation {0}, display rotation {1}")
    @MethodSource("rotatingDisplayCases")
    fun `test that getCameraIconRotation returns 0 when the display rotates with the device`(
        deviceOrientation: Int,
        displayRotation: Int,
    ) {
        assertThat(getCameraIconRotation(deviceOrientation, displayRotation)).isEqualTo(0)
    }

    @ParameterizedTest(name = "device orientation {0}, display rotation {1} -> {2}")
    @MethodSource("landscapeNaturalPortraitLockedCases")
    fun `test that getCameraIconRotation keeps the icons upright when a portrait locked activity runs on a landscape natural device`(
        deviceOrientation: Int,
        displayRotation: Int,
        expected: Int,
    ) {
        assertThat(getCameraIconRotation(deviceOrientation, displayRotation)).isEqualTo(expected)
    }

    private fun portraitLockedCases(): Stream<Arguments> = Stream.of(
        Arguments.of(0, Surface.ROTATION_0, 0),
        Arguments.of(44, Surface.ROTATION_0, 0),
        Arguments.of(45, Surface.ROTATION_0, 270),
        Arguments.of(90, Surface.ROTATION_0, 270),
        Arguments.of(135, Surface.ROTATION_0, 180),
        Arguments.of(180, Surface.ROTATION_0, 180),
        Arguments.of(225, Surface.ROTATION_0, 90),
        Arguments.of(270, Surface.ROTATION_0, 90),
        Arguments.of(315, Surface.ROTATION_0, 0),
        Arguments.of(359, Surface.ROTATION_0, 0),
    )

    // The display rotation turns the content in the opposite direction to the device, so a
    // device turned clockwise by 90 degrees has the display rotation ROTATION_270.
    private fun rotatingDisplayCases(): Stream<Arguments> = Stream.of(
        Arguments.of(0, Surface.ROTATION_0),
        Arguments.of(90, Surface.ROTATION_270),
        Arguments.of(180, Surface.ROTATION_180),
        Arguments.of(270, Surface.ROTATION_90),
    )

    // A landscape natural device that shows a portrait locked activity has the display rotation
    // ROTATION_90 or ROTATION_270 while the user holds the device upright in portrait.
    private fun landscapeNaturalPortraitLockedCases(): Stream<Arguments> = Stream.of(
        Arguments.of(90, Surface.ROTATION_270, 0),
        Arguments.of(0, Surface.ROTATION_270, 90),
        Arguments.of(180, Surface.ROTATION_270, 270),
    )
}
