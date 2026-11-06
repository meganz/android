package mega.privacy.android.feature.chat.room.contact.model

/**
 * What the chat room must do after the user tapped the contact of a contact attachment message.
 */
enum class ContactAttachmentClickResult {

    /**
     * The contact information of the contact must open.
     */
    OpenContactInfo,

    /**
     * The user is not a contact. The chat room must offer to invite the user as a contact.
     */
    OfferInvitation,

    /**
     * The current user already sent an invitation to the user. The chat room must tell this and
     * offer to open the sent contact requests.
     */
    InvitationAlreadySent,
}
