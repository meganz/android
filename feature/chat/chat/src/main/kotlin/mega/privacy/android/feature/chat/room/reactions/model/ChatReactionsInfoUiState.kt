package mega.privacy.android.feature.chat.room.reactions.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import kotlinx.collections.immutable.ImmutableList
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction

/**
 * State of the reactions information sheet of a message.
 */
@Stable
sealed interface ChatReactionsInfoUiState {

    /**
     * The reactions are still being loaded.
     */
    data object Loading : ChatReactionsInfoUiState

    /**
     * The reactions of the message.
     *
     * @property reactions The reactions of the message. The name of each user is the full name,
     * or empty while the name is not resolved. Empty if the reactions could not be loaded.
     * @property myUserHandle Handle of the current user, or null if it is not known. The sheet
     * shows the name of the current user in a different form.
     * @property userClickEvent Carries what the sheet must do for the user that was clicked.
     */
    data class Data(
        val reactions: ImmutableList<UIReaction>,
        val myUserHandle: Long?,
        val userClickEvent: StateEventWithContent<ReactionUserClick>,
    ) : ChatReactionsInfoUiState
}

/**
 * What the sheet must do after the user clicked a user who gave a reaction.
 */
sealed interface ReactionUserClick {

    /**
     * The user clicked the current user, who has no contact information.
     */
    data object Me : ReactionUserClick

    /**
     * The contact information of the contact must open.
     *
     * @property email Email of the contact.
     */
    data class Contact(val email: String) : ReactionUserClick

    /**
     * The user is not a contact, so there is nothing to open.
     */
    data object NotContact : ReactionUserClick
}
