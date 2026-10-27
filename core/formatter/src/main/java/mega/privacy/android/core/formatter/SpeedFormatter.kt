package mega.privacy.android.core.formatter

import android.content.Context
import mega.privacy.android.shared.resources.R as SharedR
import java.text.DecimalFormat

/**
 * Formats a transfer speed in 1024-based units with at most two decimals, as the transfer rows
 * do. TB/s is the largest unit because the size strings above it have no "/s" form.
 * A negative speed is shown as zero.
 */
fun formatSpeed(bytesPerSecond: Long, context: Context): String {
    val kilobyte = 1024.0
    val megabyte = kilobyte * 1024
    val gigabyte = megabyte * 1024
    val terabyte = gigabyte * 1024
    val speed = bytesPerSecond.coerceAtLeast(0L)
    val df = DecimalFormat("#.##")

    return when {
        speed < kilobyte -> context.getString(
            SharedR.string.label_file_upload_speed_byte,
            speed.toString()
        )

        speed < megabyte -> context.getString(
            SharedR.string.label_file_upload_speed_kilo_byte,
            df.format(speed / kilobyte)
        )

        speed < gigabyte -> context.getString(
            SharedR.string.label_file_upload_speed_mega_byte,
            df.format(speed / megabyte)
        )

        speed < terabyte -> context.getString(
            SharedR.string.label_file_upload_speed_giga_byte,
            df.format(speed / gigabyte)
        )

        else -> context.getString(
            SharedR.string.label_file_upload_speed_tera_byte,
            df.format(speed / terabyte)
        )
    }
}
