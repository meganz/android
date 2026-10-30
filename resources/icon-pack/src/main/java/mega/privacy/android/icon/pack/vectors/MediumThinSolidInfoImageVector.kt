//
// Generated automatically by IndividualFileGenerator.
// Do not modify this file manually.
//
// Icon: info
//
package mega.privacy.android.icon.pack.vectors

import androidx.compose.material.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

public fun createMediumThinSolidInfoImageVector(): ImageVector = ImageVector.Builder(
    name = "icon_info_medium_thin_solid",
    defaultWidth = 24.0.dp,
    defaultHeight = 24.0.dp,
    viewportWidth = 24.0f,
    viewportHeight = 24.0f
).apply {
    path(
        fill = SolidColor(Color(0xFF303233)),
        fillAlpha = 1.0f,
        stroke = null,
        strokeAlpha = 1.0f,
        strokeLineWidth = 0.0f,
        strokeLineCap = StrokeCap.Butt,
        strokeLineJoin = StrokeJoin.Miter,
        strokeLineMiter = 4.0f,
        pathFillType = PathFillType.EvenOdd,
    ) {
        // Subpath 1
        moveTo(12.0f, 1.25f)
        curveTo(6.06294f, 1.25f, 1.25f, 6.06294f, 1.25f, 12.0f)
        curveTo(1.25f, 17.9371f, 6.06294f, 22.75f, 12.0f, 22.75f)
        curveTo(17.9371f, 22.75f, 22.75f, 17.9371f, 22.75f, 12.0f)
        curveTo(22.75f, 6.06294f, 17.9371f, 1.25f, 12.0f, 1.25f)
        close()
        // Subpath 2 (hole)
        moveTo(11.25f, 8.0f)
        curveTo(11.25f, 7.58579f, 11.5858f, 7.25f, 12.0f, 7.25f)
        lineTo(12.01f, 7.25f)
        curveTo(12.4242f, 7.25f, 12.76f, 7.58579f, 12.76f, 8.0f)
        curveTo(12.76f, 8.41421f, 12.4242f, 8.75f, 12.01f, 8.75f)
        lineTo(12.0f, 8.75f)
        curveTo(11.5858f, 8.75f, 11.25f, 8.41421f, 11.25f, 8.0f)
        close()
        // Subpath 3 (hole)
        moveTo(12.0f, 11.25f)
        curveTo(12.4142f, 11.25f, 12.75f, 11.5858f, 12.75f, 12.0f)
        lineTo(12.75f, 16.0f)
        curveTo(12.75f, 16.4142f, 12.4142f, 16.75f, 12.0f, 16.75f)
        curveTo(11.5858f, 16.75f, 11.25f, 16.4142f, 11.25f, 16.0f)
        lineTo(11.25f, 12.0f)
        curveTo(11.25f, 11.5858f, 11.5858f, 11.25f, 12.0f, 11.25f)
        close()
    }
}.build()

@Preview
@Composable
private fun MediumThinSolidInfoImageVectorPreview() {
    Icon(
        createMediumThinSolidInfoImageVector(),
        contentDescription = "Info"
    )
}
