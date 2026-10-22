package mega.privacy.android.feature.chat.room.actions.model

/**
 * An action that the user can do on one or more messages of the chat room, from the message
 * options sheet or from the toolbar in select mode.
 *
 * The entries are in the order that the actions show.
 *
 * @property group The group of the action. The options sheet shows a divider between groups.
 * @property isAvailableInToolbar True if the toolbar in select mode shows the action. The other
 * actions show only in the message options sheet.
 */
enum class MessageAction(
    val group: MessageActionGroup,
    val isAvailableInToolbar: Boolean,
) {

    /**
     * Opens the file of the message in another app.
     */
    OpenWith(MessageActionGroup.Open, isAvailableInToolbar = false),

    /**
     * Opens the contact information of the contact in the message.
     */
    ContactInfo(MessageActionGroup.Contact, isAvailableInToolbar = false),

    /**
     * Opens the chat with the contacts in the messages.
     */
    SendMessage(MessageActionGroup.Contact, isAvailableInToolbar = true),

    /**
     * Invites the users in the messages as contacts.
     */
    Invite(MessageActionGroup.Contact, isAvailableInToolbar = true),

    /**
     * Edits the text of the message.
     */
    Edit(MessageActionGroup.Modify, isAvailableInToolbar = true),

    /**
     * Edits the location of the location message.
     */
    EditLocation(MessageActionGroup.Modify, isAvailableInToolbar = true),

    /**
     * Copies the text of the messages.
     */
    Copy(MessageActionGroup.Modify, isAvailableInToolbar = true),

    /**
     * Forwards the messages to other chats.
     */
    Forward(MessageActionGroup.Share, isAvailableInToolbar = true),

    /**
     * Shares the files of the messages with other apps.
     */
    Share(MessageActionGroup.Share, isAvailableInToolbar = true),

    /**
     * Starts select mode.
     */
    Select(MessageActionGroup.Select, isAvailableInToolbar = false),

    /**
     * Adds the files of the messages to the cloud drive.
     */
    Import(MessageActionGroup.Transfer, isAvailableInToolbar = true),

    /**
     * Downloads the files of the messages to the device.
     */
    SaveToDevice(MessageActionGroup.Transfer, isAvailableInToolbar = true),

    /**
     * Makes the file of the message available offline, or removes it from offline.
     */
    AvailableOffline(MessageActionGroup.Transfer, isAvailableInToolbar = false),

    /**
     * Sends again the messages that could not be sent.
     */
    Retry(MessageActionGroup.Retry, isAvailableInToolbar = true),

    /**
     * Resumes the paused transfers, so that the attachments that wait are sent.
     */
    ResumeTransfers(MessageActionGroup.Retry, isAvailableInToolbar = true),

    /**
     * Deletes the messages.
     */
    Delete(MessageActionGroup.Delete, isAvailableInToolbar = true),
}

/**
 * A group of related [MessageAction]s, in the order that the groups show.
 */
enum class MessageActionGroup {

    /**
     * Actions that open the file of the message.
     */
    Open,

    /**
     * Actions on the contact in the message.
     */
    Contact,

    /**
     * Actions that change or copy the content of the message.
     */
    Modify,

    /**
     * Actions that send the message to other chats or apps.
     */
    Share,

    /**
     * Actions that start select mode.
     */
    Select,

    /**
     * Actions that copy the file of the message to the cloud drive or to the device.
     */
    Transfer,

    /**
     * Actions that send again a message that is not sent.
     */
    Retry,

    /**
     * Actions that delete the message.
     */
    Delete,
}
