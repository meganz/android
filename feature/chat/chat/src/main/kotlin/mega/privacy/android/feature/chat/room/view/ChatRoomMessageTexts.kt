package mega.privacy.android.feature.chat.room.view

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Immutable
import mega.privacy.android.domain.entity.chat.ChatPushNotificationMuteOption
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoMessage
import mega.privacy.android.feature.chat.room.info.model.InviteContactToChatResult
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The texts of the chat room snackbars that the caller supplies. The snackbars show the outcome
 * of the chat room actions.
 *
 * @property notificationsUnmuted Message when the notifications of the chat room are enabled.
 * @property mutedFor Message when the notifications are muted for a period. It receives the
 * period, for example "1 hour".
 * @property mutedUntil Message when the notifications are muted until a time today. It receives
 * the hour of the day that selects the plural form, and the time, for example "08:00".
 * @property mutedUntilTomorrow Message when the notifications are muted until a time tomorrow.
 * It receives the hour of the day that selects the plural form, and the time.
 * @property contactAdded Message when one contact is added to the chat room.
 * @property contactAlreadyParticipates Message when the only contact to add is already in the
 * chat room.
 * @property contactNotAdded Message when the only contact to add is not added.
 * @property contactsAdded Message when more than one contact is added. It receives the number of
 * contacts added.
 * @property someContactsNotAdded Message when some contacts are not added. It receives the number
 * of contacts added and the number of contacts not added.
 */
@Immutable
data class ChatRoomMessageTexts(
    val notificationsUnmuted: String,
    val mutedFor: (period: String) -> String,
    val mutedUntil: (hour: Int, time: String) -> String,
    val mutedUntilTomorrow: (hour: Int, time: String) -> String,
    val contactAdded: String,
    val contactAlreadyParticipates: String,
    val contactNotAdded: String,
    val contactsAdded: (count: Int) -> String,
    val someContactsNotAdded: (added: Int, notAdded: Int) -> String,
)

/**
 * Text of the snackbar that shows this message.
 *
 * @param chatTitle Title of the chat room, for the messages about the archive.
 * @param locale Locale that formats the time of the morning mute options.
 */
internal fun ChatRoomInfoMessage.toSnackbarText(
    resources: Resources,
    texts: ChatRoomMessageTexts,
    chatTitle: String,
    locale: Locale,
): String = when (this) {
    is ChatRoomInfoMessage.MuteResult -> option.toSnackbarText(resources, texts, locale)
    is ChatRoomInfoMessage.InviteResult -> result.toSnackbarText(texts)
    ChatRoomInfoMessage.HistoryCleared -> resources.getString(sharedR.string.clear_history_success)
    ChatRoomInfoMessage.ClearHistoryFailed ->
        resources.getString(sharedR.string.clear_history_error)

    ChatRoomInfoMessage.ArchiveFailed ->
        resources.getString(sharedR.string.error_archive_chat, chatTitle)

    ChatRoomInfoMessage.Unarchived ->
        resources.getString(sharedR.string.success_unarchive_chat, chatTitle)

    ChatRoomInfoMessage.UnarchiveFailed ->
        resources.getString(sharedR.string.error_unarchive_chat, chatTitle)

    ChatRoomInfoMessage.TooManyParticipants ->
        resources.getString(sharedR.string.call_error_too_many_participants)
}

private fun ChatPushNotificationMuteOption.toSnackbarText(
    resources: Resources,
    texts: ChatRoomMessageTexts,
    locale: Locale,
): String = when (this) {
    ChatPushNotificationMuteOption.Mute, ChatPushNotificationMuteOption.MuteUntilTurnBackOn ->
        resources.getString(sharedR.string.chat_list_notifications_muted_message)

    ChatPushNotificationMuteOption.Unmute -> texts.notificationsUnmuted
    ChatPushNotificationMuteOption.Mute30Minutes -> texts.mutedFor(
        resources.getQuantityString(sharedR.plurals.contact_info_mute_option_minutes, 30, 30)
    )

    ChatPushNotificationMuteOption.Mute1Hour -> texts.mutedFor(
        resources.getQuantityString(sharedR.plurals.contact_info_mute_option_hours, 1, 1)
    )

    ChatPushNotificationMuteOption.Mute6Hours -> texts.mutedFor(
        resources.getQuantityString(sharedR.plurals.contact_info_mute_option_hours, 6, 6)
    )

    ChatPushNotificationMuteOption.Mute24Hours -> texts.mutedFor(
        resources.getQuantityString(sharedR.plurals.contact_info_mute_option_hours, 24, 24)
    )

    ChatPushNotificationMuteOption.MuteUntilThisMorning ->
        texts.mutedUntil(MORNING_HOUR, morningTime(locale))

    ChatPushNotificationMuteOption.MuteUntilTomorrowMorning ->
        texts.mutedUntilTomorrow(MORNING_HOUR, morningTime(locale))
}

private fun InviteContactToChatResult.toSnackbarText(texts: ChatRoomMessageTexts): String =
    when (this) {
        InviteContactToChatResult.OnlyOneContactAdded -> texts.contactAdded
        InviteContactToChatResult.AlreadyExistsError -> texts.contactAlreadyParticipates
        InviteContactToChatResult.GeneralError -> texts.contactNotAdded
        is InviteContactToChatResult.MultipleContactsAdded -> texts.contactsAdded(success)
        is InviteContactToChatResult.SomeAddedSomeNot -> texts.someContactsNotAdded(success, error)
    }

/**
 * The morning mute options end at [MORNING_HOUR]:00. The time uses the 24-hour skeleton, so
 * that the locale decides the separator and the order.
 */
private fun morningTime(locale: Locale): String = LocalTime.of(MORNING_HOUR, 0).format(
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "HH:mm"), locale)
)

/**
 * Hour of the day, in 24-hour format, at which the morning mute options end.
 */
internal const val MORNING_HOUR = 8
