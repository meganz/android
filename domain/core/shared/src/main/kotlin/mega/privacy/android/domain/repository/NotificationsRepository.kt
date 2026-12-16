package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.Event
import mega.privacy.android.domain.entity.UserAlert
import mega.privacy.android.domain.entity.notifications.PromoNotification

/**
 * Notification repository.
 */
interface NotificationsRepository {

    /**
     * Monitor user alerts
     *
     * @return a flow of all global user alerts
     */
    fun monitorUserAlerts(): Flow<List<UserAlert>>

    /**
     * Monitor not seen user alerts count
     *
     * @return a flow of the number of not seen user alerts, emitted on each user alerts update
     */
    fun monitorNotSeenUserAlertsCount(): Flow<Int>

    /**
     * Enable request status monitor to receive REQSTAT_PROGRESS events
     */
    suspend fun enableRequestStatusMonitor()

    /**
     * Monitor events
     *
     * @return a flow of global [Event]
     */
    fun monitorEvent(): Flow<Event>

    /**
     * Monitor events raised by the folder link instance
     *
     * Media from a folder link streams through that instance, so its streaming transfer quota
     * events never reach [monitorEvent].
     *
     * @return a flow of [Event] raised by the folder link instance
     */
    fun monitorFolderLinkEvent(): Flow<Event>

    /**
     * Get user alerts
     *
     * @return list of current user alerts
     */
    suspend fun getUserAlerts(): List<UserAlert>

    /**
     * Get not seen user alerts count
     *
     * @return the number of current not seen user alerts
     */
    suspend fun getNotSeenUserAlertsCount(): Int

    /**
     * Acknowledge user alerts have been seen
     */
    suspend fun acknowledgeUserAlerts()

    /**
     * Monitor home badge count.
     *
     * @return Flow of the number of pending actions the current logged in account has.
     */
    fun monitorHomeBadgeCount(): Flow<Int>

    /**
     * Broadcast home badge count.
     *
     * @param badgeCount Number of pending actions the current logged in account has.
     */
    suspend fun broadcastHomeBadgeCount(badgeCount: Int)

    /**
     * Returns whether Do-Not-Disturb mode for a chat is enabled or not
     *
     * @param chatId MegaHandle that identifies the chat room
     * @return True if enabled, false otherwise
     */
    suspend fun isChatDndEnabled(chatId: Long): Boolean

    /**
     * Enable or disable notifications for a chat
     *
     * If notifications for this chat are disabled, the DND settings for this chat,
     * if any, will be cleared.
     *
     * @note Settings per chat override any global notification setting.
     *
     * @param chatId    handle of the node that identifies the chat room
     * @param enabled   true to enable, false to disable
     */
    suspend fun setChatEnabled(chatId: Long, enabled: Boolean)

    /**
     * Enable or disable notifications for a list of chats
     *
     * @param chatIdList list of chat IDs
     * @param enabled tru to enable, false to disable
     */
    suspend fun setChatEnabled(chatIdList: List<Long>, enabled: Boolean)

    /**
     * Set the DND mode for a list of chats for a period of time
     *
     * @param chatIdList list of chat IDs
     * @param timestamp Timestamp until DND mode is enabled (in seconds since the Epoch)
     */
    suspend fun setChatDoNotDisturb(chatIdList: List<Long>, timestamp: Long)

    /**
     * Returns whether Do-Not-Disturb mode for a chat is enabled or not
     *
     * @param chatId - handle of the node that identifies the chat room
     * @return true if enabled, false otherwise
     */
    suspend fun isChatDoNotDisturbEnabled(chatId: Long): Boolean

    /**
     * Returns the timestamp until which Do-Not-Disturb mode for a chat is enabled
     *
     * @param chatId handle of the node that identifies the chat room
     * @return timestamp until DND mode is enabled (in seconds since the Epoch), 0 when
     * notifications are muted until turned back on
     */
    suspend fun getChatDoNotDisturbTime(chatId: Long): Long

    /**
     * Set Do-Not-Disturb mode for a chat
     *
     * @param chatId handle of the node that identifies the chat room
     * @param timestamp timestamp until DND mode is enabled (in seconds since the Epoch)
     */
    suspend fun setChatDoNotDisturb(chatId: Long, timestamp: Long)

    /**
     * Enable or disable notifications for all chats
     *
     * @param enabled   true to enable, false to disable
     */
    suspend fun setChatsEnabled(enabled: Boolean)

    /**
     * Set Do-Not-Disturb mode for all chats
     *
     * @param timestamp timestamp until DND mode is enabled (in seconds since the Epoch)
     */
    suspend fun setChatsDoNotDisturb(timestamp: Long)

    /**
     * Returns whether Do-Not-Disturb mode for all chats is enabled or not
     *
     * @return true if enabled, false otherwise
     */
    suspend fun isChatsDoNotDisturbEnabled(): Boolean

    /**
     *  Retrieve the push notification settings from the server and update the data in memory
     */
    suspend fun updatePushNotificationSettings()

    /**
     *  Get list of Promo notifications
     *
     *  @return list of Promo notifications
     */
    suspend fun getPromoNotifications(): List<PromoNotification>

    /**
     * Get the list of IDs for enabled notifications
     *
     * @return List of IDs for enabled notifications
     */
    suspend fun getEnabledNotifications(): List<Int>

    /**
     * Set last read notification for Notification Center
     *
     * @param notificationId ID of the notification to be set as last read. Value `0` is an invalid ID.
     * Passing `0` will clear a previously set last read value.
     */
    suspend fun setLastReadNotification(notificationId: Long)

    /**
     * Get last read notification ID for Notification Center
     *
     * @return ID of the last read Notification
     */
    suspend fun getLastReadNotificationId(): Long

    /**
     * Monitor sdk reload needed
     *
     * @return a flow of [Boolean], true indicating if sdk reload is needed
     */
    fun monitorSdkReloadNeeded(): Flow<Boolean>
}
