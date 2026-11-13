package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.ImageNode

/**
 * Picks the videos the slideshow player should hold for the slide at [currentIndex].
 *
 * The player never holds more than two: the video that is on screen or coming up next, and, only
 * while a video is on screen, the one after it so that it can be preloaded. A video further away
 * than [lookahead] slides is left out, so nothing is streamed for a slide that is not near.
 *
 * @param nodes the slides in play order
 * @param currentIndex index of the slide on screen
 * @param lookahead how many slides after the current one are considered
 * @param wrapAround whether the slide after the last one is the first one
 * @return the videos to hold, the one to play first at index 0
 */
internal fun upcomingVideos(
    nodes: List<ImageNode>,
    currentIndex: Int,
    lookahead: Int,
    wrapAround: Boolean,
): List<ImageNode> {
    val current = nodes.getOrNull(currentIndex) ?: return emptyList()
    val window = (0..lookahead.coerceAtMost(nodes.size - 1)).mapNotNull { offset ->
        val index = currentIndex + offset
        if (wrapAround) nodes[index % nodes.size] else nodes.getOrNull(index)
    }
    val limit = if (current.isVideo) MAX_HELD_WHILE_PLAYING else MAX_HELD_WHILE_WAITING
    return window.filter { it.isVideo }.take(limit)
}

internal val ImageNode.isVideo: Boolean get() = type is VideoFileTypeInfo

private const val MAX_HELD_WHILE_PLAYING = 2
private const val MAX_HELD_WHILE_WAITING = 1
