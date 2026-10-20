package mega.privacy.android.feature.chat.room.mapper

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.domain.entity.chat.messages.reactions.Reaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReaction
import mega.privacy.android.feature.chat.components.reaction.model.UIReactionUser
import javax.inject.Inject

/**
 * Maps a [Reaction] of a message to the [UIReaction] that the message row shows.
 */
class UiReactionMapper @Inject constructor(
    private val emojiShortCodeMapper: EmojiShortCodeMapper,
) {

    /**
     * Maps [reaction] to a [UIReaction].
     */
    operator fun invoke(reaction: Reaction): UIReaction = UIReaction(
        reaction = reaction.reaction,
        count = reaction.count,
        shortCode = emojiShortCodeMapper(reaction.reaction),
        hasMe = reaction.hasMe,
        userList = reaction.userHandles.map { UIReactionUser(userHandle = it) },
    )

    /**
     * Maps [reactions] to a list of [UIReaction].
     *
     * The emoji library can throw for an emoji it cannot read, for example after code shrinking.
     * A reaction that fails is left out so that the message row still shows the other reactions.
     */
    operator fun invoke(reactions: List<Reaction>): ImmutableList<UIReaction> =
        reactions.mapNotNull { runCatching { invoke(it) }.getOrNull() }.toImmutableList()
}
