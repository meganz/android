package mega.privacy.android.domain.entity

import mega.privacy.android.domain.entity.chat.ChatScheduledMeeting
import mega.privacy.android.domain.entity.chat.ChatScheduledMeetingOccurr

/**
 * User alert
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 */
sealed interface UserAlert {
    val id: Long
    val seen: Boolean
    val createdTime: Long
    val isOwnChange: Boolean
}

/**
 * Custom alert
 *
 * @property heading
 */
sealed interface CustomAlert {
    val heading: String?
}

/**
 * Contact alert
 *
 * @property contact
 */
interface ContactAlert {
    val contact: Contact
}

/**
 * Incoming share alert
 *
 * @property nodeId
 */
sealed interface IncomingShareAlert {
    val nodeId: Long?
    val contact: Contact
    val destination: UserAlertDestination?
}

/**
 * Scheduled meeting alert
 *
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
sealed interface ScheduledMeetingAlert {
    val chatId: Long
    val title: String
    val email: String?
    val startDate: Long?
    val endDate: Long?
    val isRecurring: Boolean
    val isOccurrence: Boolean
    val scheduledMeeting: ChatScheduledMeeting?
}

/**
 * Unknown alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property title
 */
data class UnknownAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    val title: String?,
) : UserAlert

/**
 * Incoming pending contact request alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class IncomingPendingContactRequestAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Incoming pending contact cancelled alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class IncomingPendingContactCancelledAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Incoming pending contact reminder alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class IncomingPendingContactReminderAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Contact change deleted you alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class ContactChangeDeletedYouAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Contact change contact established alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class ContactChangeContactEstablishedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Contact change account deleted alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class ContactChangeAccountDeletedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Contact change blocked you alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class ContactChangeBlockedYouAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Updated pending contact incoming ignored alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class UpdatedPendingContactIncomingIgnoredAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Updated pending contact incoming accepted alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class UpdatedPendingContactIncomingAcceptedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Updated pending contact incoming denied alert
 *
 * @property id
 * @property seen
 * @property userId
 * @property createdTime
 * @property isOwnChange
 * @property email
 * @property contact
 */
data class UpdatedPendingContactIncomingDeniedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Updated pending contact outgoing accepted alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class UpdatedPendingContactOutgoingAcceptedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * Updated pending contact outgoing denied alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property contact
 */
data class UpdatedPendingContactOutgoingDeniedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val contact: Contact,
) : UserAlert, ContactAlert {}

/**
 * New share alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property contact
 */
data class NewShareAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    override val contact: Contact,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}

/**
 * Deleted share alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property nodeName
 * @property contact
 */
data class DeletedShareAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    val nodeName: String?,
    override val contact: Contact,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}


/**
 * Removed from share by owner alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property contact
 */
data class RemovedFromShareByOwnerAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    override val contact: Contact,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}

/**
 * New shared nodes alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property contact
 * @property folderCount
 * @property fileCount
 */
data class NewSharedNodesAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    override val contact: Contact,
    val folderCount: Int,
    val fileCount: Int,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}

/**
 * Removed shared nodes alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property contact
 * @property itemCount
 */
data class RemovedSharedNodesAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    override val contact: Contact,
    val itemCount: Int,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}

/**
 * Updated shared nodes alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property contact
 * @property itemCount
 */
data class UpdatedSharedNodesAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val nodeId: Long?,
    override val contact: Contact,
    val itemCount: Int,
    override val destination: UserAlertDestination?,
) : UserAlert, IncomingShareAlert {}

/**
 * Payment succeeded alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property heading
 * @property planName the Pro plan name the payment was for, e.g. "Pro I"
 */
data class PaymentSucceededAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val heading: String?,
    val planName: String?,
) : UserAlert, CustomAlert {}

/**
 * Payment failed alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property heading
 * @property planName the Pro plan name the payment was for, e.g. "Pro I"
 */
data class PaymentFailedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val heading: String?,
    val planName: String?,
) : UserAlert, CustomAlert {}

/**
 * Payment reminder alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property heading
 * @property endTimestamp the Pro plan expiry time, in seconds
 */
data class PaymentReminderAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val heading: String?,
    val endTimestamp: Long,
) : UserAlert, CustomAlert {}

/**
 * Take down alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property heading
 * @property rootNodeId
 * @property name
 * @property path
 */
data class TakeDownAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val heading: String?,
    val rootNodeId: Long?,
    val name: String?,
    val path: String?,
    val destination: UserAlertDestination?,
) : UserAlert, CustomAlert {}

/**
 * Take down reinstated alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property heading
 * @property rootNodeId
 * @property name
 * @property path
 */
data class TakeDownReinstatedAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val heading: String?,
    val rootNodeId: Long?,
    val name: String?,
    val path: String?,
    val destination: UserAlertDestination?,
) : UserAlert, CustomAlert {}

/**
 * Link activity alert
 *
 * [rootNodeId] is null when the linked node is not in the local cache, and [name] and
 * [path] are null when the SDK does not report them. Each is independent of the others.
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property rootNodeId the folder to open: the parent folder for a file link, the folder itself for a folder link
 * @property name
 * @property path
 * @property viewCount
 * @property downloadCount
 * @property destination
 */
data class LinkActivityAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    val rootNodeId: Long?,
    val name: String?,
    val path: String?,
    val viewCount: Int,
    val downloadCount: Int,
    val destination: UserAlertDestination?,
) : UserAlert

/**
 * File request upload alert
 *
 * The person who uploaded is anonymous, so this alert carries no contact. [nodeId], [name]
 * and [path] describe the folder the nodes were uploaded to, and each is null when the SDK
 * does not report it, for example after the uploaded nodes were removed.
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property nodeId
 * @property name
 * @property path
 * @property folderCount
 * @property fileCount
 * @property destination
 */
data class FileRequestUploadAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    val nodeId: Long?,
    val name: String?,
    val path: String?,
    val folderCount: Int,
    val fileCount: Int,
    val destination: UserAlertDestination?,
) : UserAlert

/**
 * New scheduled meeting alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class NewScheduledMeetingAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Deleted scheduled meeting alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class DeletedScheduledMeetingAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting title alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property oldTitle
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingTitleAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
    val oldTitle: String,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting description alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingDescriptionAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting date time alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property hasDateChanged
 * @property hasDayOfWeekChanged
 * @property hasTimeChanged
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingDateTimeAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
    val hasDateChanged: Boolean,
    val hasDayOfWeekChanged: Boolean,
    val hasTimeChanged: Boolean,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting cancel alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property occurrenceChanged
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingCancelAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    val occurrenceChanged: ChatScheduledMeetingOccurr?,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting timezone alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property timezone
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingTimezoneAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    val timezone: String?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting rules alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property hasDateChanged
 * @property hasDayOfWeekChanged
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingRulesAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    val hasDateChanged: Boolean,
    val hasDayOfWeekChanged: Boolean,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert

/**
 * Updated scheduled meeting fields alert
 *
 * @property id
 * @property seen
 * @property createdTime
 * @property isOwnChange
 * @property chatId
 * @property title
 * @property email
 * @property startDate
 * @property endDate
 * @property isRecurring
 * @property isOccurrence
 * @property scheduledMeeting
 */
data class UpdatedScheduledMeetingFieldsAlert(
    override val id: Long,
    override val seen: Boolean,
    override val createdTime: Long,
    override val isOwnChange: Boolean,
    override val chatId: Long,
    override val title: String,
    override val email: String?,
    override val startDate: Long?,
    override val endDate: Long?,
    override val isRecurring: Boolean,
    override val isOccurrence: Boolean,
    override val scheduledMeeting: ChatScheduledMeeting?,
) : UserAlert, ScheduledMeetingAlert
