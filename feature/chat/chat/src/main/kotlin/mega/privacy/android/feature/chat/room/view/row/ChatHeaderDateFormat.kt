package mega.privacy.android.feature.chat.room.view.row

import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Formats the date separator of the chat room message list: [todayText] for today,
 * [yesterdayText] for yesterday, and the day of the week with the full date for an older day.
 *
 * @param timeInSeconds Time of the message, in seconds.
 * @param todayText Text for a message sent today.
 * @param yesterdayText Text for a message sent yesterday.
 * @param today The current date in [zoneId].
 * @param zoneId Time zone that decides the day of the message.
 * @param locale Locale of the date pattern.
 */
internal fun formatChatDate(
    timeInSeconds: Long,
    todayText: String,
    yesterdayText: String,
    today: LocalDate,
    zoneId: ZoneId,
    locale: Locale,
): String {
    val dateTime = Instant.ofEpochSecond(timeInSeconds).atZone(zoneId)
    return when (dateTime.toLocalDate()) {
        today -> todayText
        today.minusDays(1) -> yesterdayText
        else -> DateTimeFormatter
            .ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEE, d MMM yyyy"), locale)
            .format(dateTime)
    }
}

/**
 * Formats the time separator of the chat room message list in the short time format of
 * [locale].
 *
 * @param timeInSeconds Time of the message, in seconds.
 * @param zoneId Time zone of the time.
 * @param locale Locale of the time format.
 */
internal fun formatChatTime(
    timeInSeconds: Long,
    zoneId: ZoneId,
    locale: Locale,
): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    .withLocale(locale)
    .format(Instant.ofEpochSecond(timeInSeconds).atZone(zoneId))
