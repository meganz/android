package mega.privacy.android.app.notifications

import mega.privacy.android.icon.pack.R as iconPackR
import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.RequiresPermission
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.PendingIntentCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import mega.privacy.android.app.R
import mega.privacy.android.thirdpartylib.twemoji.EmojiUtilsShortcodes
import mega.privacy.android.app.meeting.CallNotificationIntentService
import mega.privacy.android.app.meeting.activity.MeetingActivity
import mega.privacy.android.app.meeting.activity.MeetingActivity.Companion.MEETING_CHAT_ID
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.Constants.CHAT_ID_OF_INCOMING_CALL
import mega.privacy.android.app.utils.Constants.NOTIFICATION_CHANNEL_CHAT_SUMMARY_ID_V2
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.pushes.PushMessage.CallPushMessage
import mega.privacy.android.domain.usecase.call.StartIncomingCallAlertUseCase
import mega.privacy.android.domain.usecase.call.StopIncomingCallAlertUseCase
import nz.mega.sdk.MegaApiAndroid
import timber.log.Timber
import javax.inject.Inject

/**
 * Manager class show a device Notification given a [CallPushMessage]
 *
 * @property notificationManagerCompat  [NotificationManagerCompat]
 */
class CallPushMessageNotificationManager @Inject constructor(
    private val notificationManagerCompat: NotificationManagerCompat,
    private val startIncomingCallAlertUseCase: StartIncomingCallAlertUseCase,
    private val stopIncomingCallAlertUseCase: StopIncomingCallAlertUseCase,
    private val callStyleNotificationFactory: CallStyleNotificationFactory,
) {
    private val channelId = NOTIFICATION_CHANNEL_CHAT_SUMMARY_ID_V2

    /**
     * Show Notification given a [CallPushMessage]
     *
     * @param context       [Context]
     * @param chatId        Chat id
     */
    suspend fun show(context: Context, chatId: Long) {
        Timber.d("Show call push message notification")
        val title = context.getString(R.string.title_mega_info_empty_screen)
        val id = getNotificationId(chatId)

        // The caller collects with collectLatest. The notification must still show if the caller
        // is cancelled during the check, because the incoming call alert already started.
        withContext(NonCancellable) {
            if (ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                startIncomingCallAlertUseCase(chatId)
                notify(
                    context = context,
                    chatId = chatId,
                    title = title,
                    hasInfo = false,
                    notifId = id,
                    useCallStyle = callStyleNotificationFactory.shouldUseCallStyle(),
                )
            }
        }
    }

    /**
     * Remove notification (hide it and stop sounds)
     *
     * @param chatId    Chat Id
     */
    fun remove(chatId: Long) {
        Timber.d("Remove call push message notification")
        hide(chatId)
        stopIncomingCallAlertUseCase(chatId)
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun notify(
        context: Context,
        chatId: Long,
        title: String,
        isOneToOne: Boolean? = null,
        hasInfo: Boolean,
        notifId: Int,
        useCallStyle: Boolean,
    ) {
        if (useCallStyle) {
            createCallStyleNotification(
                context = context,
                chatId = chatId,
                title = title,
                isOneToOne = isOneToOne.takeIf { hasInfo },
            )?.let {
                notificationManagerCompat.notify(notifId, it)
                return
            }
        }

        val description = context.getString(R.string.title_notification_incoming_call)
        val priority = NotificationCompat.PRIORITY_HIGH

        val notificationColor = ContextCompat.getColor(context, R.color.red_600_red_300)
        val notificationTitle = EmojiUtilsShortcodes.emojify(title)

        val person =
            if (hasInfo) Person.Builder().apply { setName(notificationTitle) }.build() else null

        val notification = NotificationCompat.Builder(context, channelId)
            .setContentTitle(notificationTitle)
            .setContentText(description)
            .setContentIntent(getMeetingIntent(context = context, chatId = chatId))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(priority)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setDeleteIntent(
                getPendingIntent(
                    context = context,
                    chatId = chatId,
                    intentAction = CallNotificationIntentService.DISMISS
                )
            )
            .setSmallIcon(iconPackR.drawable.ic_stat_notify)
            .setColor(notificationColor)
            .apply {
                if (hasInfo) {
                    person?.let { addPerson(it) }
                }

                if (hasInfo && isOneToOne != null) {
                    addAction(
                        NotificationCompat.Action.Builder(
                            null,
                            if (isOneToOne) context.getString(R.string.answer_call_incoming) else context.getString(
                                R.string.meetings_list_join_scheduled_meeting_option
                            ),
                            getPendingIntent(
                                context = context,
                                chatId = chatId,
                                intentAction = CallNotificationIntentService.ANSWER
                            )
                        ).build()
                    )
                    addAction(
                        NotificationCompat.Action.Builder(
                            null,
                            if (isOneToOne) context.getString(R.string.contact_decline) else context.getString(
                                R.string.ignore_call_incoming
                            ),
                            getPendingIntent(
                                context = context,
                                chatId = chatId,
                                intentAction = if (isOneToOne) CallNotificationIntentService.DECLINE else CallNotificationIntentService.IGNORE
                            )
                        ).build()
                    )
                }
            }.build()

        notificationManagerCompat.notify(notifId, notification)
    }

    /**
     * Update Notification given a [ChatRoom]
     *
     * @param context       [Context]
     * @param chat          [ChatRoom]
     */
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    suspend fun update(context: Context, chat: ChatRoom) {
        Timber.d("Update call push message notification")
        notify(
            context = context,
            chatId = chat.chatId,
            isOneToOne = !chat.isMeeting && !chat.isGroup,
            title = chat.title,
            hasInfo = true,
            notifId = getNotificationId(chat.chatId),
            useCallStyle = callStyleNotificationFactory.shouldUseCallStyle(),
        )
    }

    /**
     * Creates the [NotificationCompat.CallStyle] notification, or returns null if a
     * [PendingIntent] cannot be created.
     *
     * @param isOneToOne Null before the chat is known. The answer action then opens the ringing
     * screen and the decline action dismisses the notification, because the call is not available
     * yet to answer, decline or ignore.
     */
    private fun createCallStyleNotification(
        context: Context,
        chatId: Long,
        title: String,
        isOneToOne: Boolean?,
    ): Notification? {
        val ringingIntent = getMeetingIntent(
            context = context,
            chatId = chatId,
            showOnLockScreen = true,
        ) ?: return null
        val fullScreenIntent = getMeetingIntent(
            context = context,
            chatId = chatId,
            requestCode = chatId.toInt() + 1,
            showOnLockScreen = true,
        ) ?: return null
        val dismissIntent = getPendingIntent(
            context = context,
            chatId = chatId,
            intentAction = CallNotificationIntentService.DISMISS
        ) ?: return null
        val answerIntent: PendingIntent
        val declineIntent: PendingIntent
        if (isOneToOne == null) {
            answerIntent = ringingIntent
            declineIntent = dismissIntent
        } else {
            answerIntent = getPendingIntent(
                context = context,
                chatId = chatId,
                intentAction = CallNotificationIntentService.ANSWER
            ) ?: return null
            declineIntent = getPendingIntent(
                context = context,
                chatId = chatId,
                intentAction = if (isOneToOne) CallNotificationIntentService.DECLINE else CallNotificationIntentService.IGNORE
            ) ?: return null
        }

        return callStyleNotificationFactory.createIncomingCallNotification(
            channelId = channelId,
            callerName = EmojiUtilsShortcodes.emojify(title),
            callerAvatar = null,
            answerIntent = answerIntent,
            declineIntent = declineIntent,
            fullScreenIntent = fullScreenIntent,
            contentIntent = ringingIntent,
            deleteIntent = dismissIntent,
        )
    }

    /**
     * Hides the notification of [chatId]. The notification is cancelled even when [show] was not
     * called for [chatId], because [update] also posts the notification, and because [show] can
     * be called for another chat while the notification of [chatId] is still shown.
     *
     * @param chatId    Chat id
     */
    fun hide(chatId: Long) {
        Timber.d("Cancel call push message notification")
        notificationManagerCompat.cancel(getNotificationId(chatId))
    }

    private fun getMeetingIntent(
        context: Context,
        chatId: Long,
        requestCode: Int = chatId.toInt(),
        showOnLockScreen: Boolean = false,
    ): PendingIntent? {
        val intent = Intent(
            context,
            MeetingActivity::class.java
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            action = MeetingActivity.MEETING_ACTION_RINGING
            putExtra(MEETING_CHAT_ID, chatId)
            putExtra(MeetingActivity.MEETING_SHOW_ON_LOCK_SCREEN, showOnLockScreen)
        }

        return PendingIntentCompat.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT,
            false
        )
    }

    /**
     * Get pending intent
     *
     * @param context       [Context]
     * @param chatId        Chat id
     * @param intentAction  Intent action
     */
    private fun getPendingIntent(
        context: Context,
        chatId: Long,
        intentAction: String,
    ): PendingIntent? = PendingIntent.getService(
        context,
        0,
        Intent(context, CallNotificationIntentService::class.java).apply {
            action = intentAction
            putExtra(CHAT_ID_OF_INCOMING_CALL, chatId)
        },
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_MUTABLE
    )

    /**
     * Get notification id
     *
     * @param chatId    Chat id
     */
    private fun getNotificationId(chatId: Long): Int = MegaApiAndroid.userHandleToBase64(chatId)
        .hashCode() + Constants.NOTIFICATION_CALL_IN_PROGRESS
}