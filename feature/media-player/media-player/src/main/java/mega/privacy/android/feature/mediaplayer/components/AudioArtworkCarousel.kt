package mega.privacy.android.feature.mediaplayer.components

import android.graphics.Bitmap
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import mega.android.core.ui.theme.AndroidTheme
import mega.privacy.android.feature.mediaplayer.presentation.model.TrackArtwork
import kotlin.math.roundToInt

internal const val AUDIO_PLAYER_ARTWORK_TAG = "audio_player:artwork"
internal const val AUDIO_PLAYER_CURRENT_ARTWORK_TAG = "audio_player:artwork_current"
internal const val AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG = "audio_player:artwork_neighbour"

/**
 * Holds the coroutine that settles the strip after a release.
 *
 * Not snapshot state: nothing composable reads it, and a state write from the drag callbacks
 * would recompose the strip at the start and end of every gesture.
 */
private class SettleJob {
    var job: Job? = null
}

/**
 * Space between the artwork row and the next card. Taken from the handoff frames, which show
 * about 25dp at a 360dp screen width; the note gives no value.
 *
 * It is measured from the row rather than from the card so that it also clears the screen edge.
 * The card is square and takes the smaller of the row's two dimensions, so on a short screen it
 * is narrower than the row; a pitch of one card plus a gap would then leave the neighbours
 * resting on screen. Measured from the row, 24dp clears the row's own 16dp inset by 8dp on every
 * screen, and on a screen where the card fills the row the two measurements are the same.
 */
private val CARD_GAP = 24.dp

/**
 * Distance the drag must travel before the release changes track.
 *
 * Taken from the mini player's threshold for the same gesture as a starting point. The two are
 * free to diverge: the mini player is a bar barely taller than a finger, and this is a square
 * most of the screen wide, so the movement that reads as deliberate is not obviously the same
 * on both. The design note gives no value for either.
 */
private val CHANGE_TRACK_DISTANCE = 72.dp

/**
 * Speed at release that changes track even when the drag did not pass [CHANGE_TRACK_DISTANCE],
 * so that a short flick works.
 *
 * Also taken from the mini player. The collapse gesture happens to use the same number, but it
 * dismisses the player rather than naming a track, so it is not a value to keep in step with.
 */
private val CHANGE_TRACK_VELOCITY_PER_SECOND = 400.dp

/**
 * How long the card takes to travel the rest of the way after the finger leaves it. Short enough
 * that the track does not feel late, because the change is asked for only once it has arrived.
 */
private const val TRAVEL_DURATION_MS = 220

private const val ARTWORK_SCALE_PLAYING = 1f

// Design asks for a smaller artwork while paused but gives no value; 0.85 keeps the change
// readable without pushing the artwork away from the metadata below it.
private const val ARTWORK_SCALE_PAUSED = 0.85f

private const val ARTWORK_SCALE_DURATION_MS = 400

// Material 3 emphasized easing.
private val ARTWORK_SCALE_EASING = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * The artwork of the current track with its neighbours either side, as one strip that follows a
 * horizontal drag.
 *
 * The strip is laid out so that the card for the current track sits in the centre and the
 * neighbours sit one pitch away on each side, where a pitch is the row plus [CARD_GAP]. A drag
 * moves all three together, so the next track's artwork is already on screen before the release
 * decides anything, which is what the handoff frames show.
 *
 * On release past [CHANGE_TRACK_DISTANCE], or faster than [CHANGE_TRACK_VELOCITY_PER_SECOND], the
 * strip travels the remaining distance and the track changes. The offset clears on the new track,
 * and moves nothing on screen when it does: the card that travelled into the centre is the card
 * the new track draws at the centre. A track that ends by itself part way through that travel is
 * the exception, and the strip finishes in one frame rather than animating.
 *
 * A second swipe before the first has changed the track does nothing, because the strip is
 * already held against its stop. Changing two tracks in one movement is not supported.
 *
 * The track metadata below the artwork is deliberately not part of the strip. It belongs to the
 * track that is playing, and the handoff frames keep showing the old title until the change
 * lands.
 *
 * A release that is still travelling when the strip leaves the composition, as it does on
 * rotation, is cancelled with it and changes no track.
 *
 * The strip reads horizontal drags only, so a vertical drag that starts on it still reaches the
 * collapse gesture above it: each one claims a drag only once it passes the touch slop on its own
 * axis, and a diagonal drag goes to whichever axis it crosses first.
 *
 * @param artwork Artwork of the current track.
 * @param previousArtwork Artwork of the track before it, or `null` for no card on that side.
 * @param nextArtwork Artwork of the track after it, or `null` for no card on that side.
 * @param trackKey Identity of the current track. The strip returns to the centre when it changes,
 * so this must change exactly once per track change.
 * @param isPlaybackActive Whether playback is running or getting ready to run; the cards shrink
 * while it is not. Buffering counts as active: a track change buffers for a moment, and shrinking
 * and growing the artwork again across it reads as a pause the user did not ask for.
 * @param isPhaseTwoEnabled Whether the second phase of the revamped player is on. Here it gates
 * the shrink; the caller folds it into [swipeEnabled] for the gesture, so that the player keeps
 * one gating point rather than two.
 * @param swipeEnabled Whether the swipe may change track right now.
 * @param onSwipeToNext Called when the released drag names the next track.
 * @param onSwipeToPrevious Called when the released drag names the previous track.
 * @param onArtworkLoaded Called with the playing track's bitmap for the background colour. Only
 * the centre card reports: a neighbour is on screen while its track is not playing, and letting
 * it set the colour would tint the background for a track the user has not reached.
 * @param modifier Modifier.
 */
@Composable
internal fun AudioArtworkCarousel(
    artwork: TrackArtwork?,
    previousArtwork: TrackArtwork?,
    nextArtwork: TrackArtwork?,
    trackKey: String?,
    isPlaybackActive: Boolean,
    isPhaseTwoEnabled: Boolean,
    swipeEnabled: Boolean,
    onSwipeToNext: () -> Unit,
    onSwipeToPrevious: () -> Unit,
    onArtworkLoaded: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (!isPhaseTwoEnabled || isPlaybackActive) {
            ARTWORK_SCALE_PLAYING
        } else {
            ARTWORK_SCALE_PAUSED
        },
        animationSpec = tween(
            durationMillis = ARTWORK_SCALE_DURATION_MS,
            easing = ARTWORK_SCALE_EASING,
        ),
        label = "artworkScale",
    )

    // The offset belongs to one track. Keying the state on the track clears it in the same
    // composition the track changes in; an effect would clear it one frame later, and that frame
    // draws the card for the track before the new one in the centre. It also retires the state
    // object a settle animation from the previous track is still writing to, so those writes are
    // dropped instead of fighting the new track's.
    var offsetPx by remember(trackKey) { mutableFloatStateOf(0f) }
    // Where this drag started, so the threshold measures the drag alone rather than whatever the
    // previous one left on screen. Keyed with the offset it is measured against: a track that
    // changes under a held finger zeroes one, and a baseline left behind would then measure the
    // drag across that jump.
    var dragStartOffsetPx by remember(trackKey) { mutableFloatStateOf(0f) }
    val currentTrackKey by rememberUpdatedState(trackKey)
    val currentSwipeEnabled by rememberUpdatedState(swipeEnabled)

    val settleScope = rememberCoroutineScope()
    val settle = remember { SettleJob() }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // The card is square and has to fit the slot in both directions, the same size the
        // artwork took before it had neighbours.
        val cardSize: Dp = minOf(maxWidth, maxHeight)
        val density = LocalDensity.current
        val pitchPx = with(density) { (maxWidth + CARD_GAP).toPx() }
        val distancePx = with(density) { CHANGE_TRACK_DISTANCE.toPx() }
        val velocityPx = with(density) { CHANGE_TRACK_VELOCITY_PER_SECOND.toPx() }

        // The strip mirrors under a right to left layout, as the platform's own carousels do:
        // the previous track sits on the right and a drag towards the right names the next one.
        // Naming the cards by the side they are drawn on keeps the rest of this free of the
        // question, because the drag reports physical pixels either way.
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val leftArtwork = if (isRtl) nextArtwork else previousArtwork
        val rightArtwork = if (isRtl) previousArtwork else nextArtwork
        // Dragging left brings the card on the right to the centre, and the reverse.
        val onSwipeLeft = if (isRtl) onSwipeToPrevious else onSwipeToNext
        val onSwipeRight = if (isRtl) onSwipeToNext else onSwipeToPrevious

        // Nothing clips the strip, so the neighbours are drawn past the slot and off the screen
        // edges until a drag brings them in.
        ArtworkCard(
            artwork = leftArtwork,
            cardSize = cardSize,
            restingOffsetPx = -pitchPx,
            offsetPx = { offsetPx },
            scale = { scale },
            isPhaseTwoEnabled = isPhaseTwoEnabled,
            onArtworkLoaded = null,
        )
        ArtworkCard(
            artwork = artwork,
            cardSize = cardSize,
            restingOffsetPx = 0f,
            offsetPx = { offsetPx },
            scale = { scale },
            isPhaseTwoEnabled = isPhaseTwoEnabled,
            onArtworkLoaded = onArtworkLoaded,
            isCurrent = true,
        )
        ArtworkCard(
            artwork = rightArtwork,
            cardSize = cardSize,
            restingOffsetPx = pitchPx,
            offsetPx = { offsetPx },
            scale = { scale },
            isPhaseTwoEnabled = isPhaseTwoEnabled,
            onArtworkLoaded = null,
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .draggable(
                    state = rememberDraggableState { delta ->
                        // One pitch each way, and nothing at all towards an end of the queue:
                        // without this the card can be dragged off the screen into empty space.
                        val upper = if (leftArtwork != null) pitchPx else 0f
                        val lower = if (rightArtwork != null) -pitchPx else 0f
                        offsetPx = (offsetPx + delta).coerceIn(lower, upper)
                    },
                    orientation = Orientation.Horizontal,
                    enabled = swipeEnabled,
                    onDragStarted = {
                        // The new drag owns the strip. Whatever the previous release still has
                        // running has to stop here: left alone it finishes its travel and asks
                        // for a track change the user has already taken back. A finger resting on
                        // the strip without moving does not reach this, because the drag only
                        // starts once it has passed the touch slop.
                        settle.job?.cancel()
                        dragStartOffsetPx = offsetPx
                    },
                    onDragStopped = { velocity ->
                        // A short flick names a track as clearly as a long drag, so either the
                        // distance or the speed can carry the gesture. Distance is read first: a
                        // drag that already went far enough must not be reversed by the direction
                        // the finger happened to be moving as it left the screen.
                        val travelled = offsetPx - dragStartOffsetPx
                        val target = when {
                            (travelled <= -distancePx || velocity <= -velocityPx) &&
                                    rightArtwork != null -> -pitchPx

                            (travelled >= distancePx || velocity >= velocityPx) &&
                                    leftArtwork != null -> pitchPx

                            else -> 0f
                        }
                        val keyAtRelease = currentTrackKey

                        settle.job?.cancel()
                        settle.job = settleScope.launch {
                            // Disabling the drag cancels it and still reports a release, so the
                            // gesture can already be off by the time this runs. Bringing the card
                            // back is this coroutine's job alone: an effect that also cleared the
                            // offset would cancel the travel and snap the card instead.
                            if (!currentSwipeEnabled) {
                                offsetPx = 0f
                                return@launch
                            }

                            // The card travels the rest of the way first, and the track changes
                            // only once it has arrived. Asking for the change at release instead
                            // lets it land mid-travel, and clearing the offset then moves the
                            // strip by the distance it had not yet covered, which reads as a jump.
                            animate(
                                offsetPx,
                                target,
                                animationSpec = tween(TRAVEL_DURATION_MS),
                            ) { value, _ -> offsetPx = value }

                            if (target == 0f) return@launch
                            // A track that ends during the travel moves the player on by itself,
                            // which retires this offset and centres the card already; asking
                            // again would skip a second track.
                            if (currentTrackKey != keyAtRelease) return@launch
                            // The gesture can be switched off during the travel, by the queue
                            // covering the player. The card comes back rather than staying on a
                            // neighbour, and the release names nothing.
                            if (!currentSwipeEnabled) {
                                animate(
                                    offsetPx,
                                    0f,
                                    animationSpec = tween(TRAVEL_DURATION_MS),
                                ) { value, _ -> offsetPx = value }
                                return@launch
                            }

                            // The strip is left on the card it travelled to. The offset clears
                            // when the new track arrives, and clears nothing on screen when it
                            // does, because that card is the one the new track draws in the
                            // centre. A request the player refuses, which it does during a call,
                            // leaves the neighbour's artwork over the playing track's title until
                            // the track changes for some other reason. The player does not report
                            // a refusal to this layer, so nothing here can tell the two apart; a
                            // follow-up change turns the gesture off for the length of a call,
                            // which stops the strip from moving at all.
                            if (target < 0f) onSwipeLeft() else onSwipeRight()
                        }
                    },
                ),
        )
    }
}

/**
 * Draws [artwork] at [restingOffsetPx] from the centre, shifted by the strip's current offset.
 *
 * Each card scales about its own centre rather than the strip scaling as a whole, which would
 * pull the neighbours towards the centre and bring them on screen as the artwork shrank.
 *
 * [offsetPx] and [scale] are lambdas so that both are read outside composition: the offset in the
 * layout phase and the scale in the draw phase, so an animation frame moves or repaints the strip
 * without recomposing the cards and restarting their image loads.
 */
@Composable
private fun ArtworkCard(
    artwork: TrackArtwork?,
    cardSize: Dp,
    restingOffsetPx: Float,
    offsetPx: () -> Float,
    scale: () -> Float,
    isPhaseTwoEnabled: Boolean,
    onArtworkLoaded: ((Bitmap?) -> Unit)?,
    isCurrent: Boolean = false,
) {
    // The playing track always has a card, as the placeholder when it has no artwork yet; a
    // neighbour that does not exist has none, so the end of the queue has nothing to drag to.
    if (artwork == null && !isCurrent) return
    AudioArtworkCard(
        artwork = artwork,
        isPhaseTwoEnabled = isPhaseTwoEnabled,
        onArtworkLoaded = onArtworkLoaded,
        modifier = Modifier
            .size(cardSize)
            // absoluteOffset rather than offset: the drag reports raw pixels, which a mirrored
            // offset would send the card the opposite way from the finger under a right to left
            // layout direction.
            .absoluteOffset { IntOffset((restingOffsetPx + offsetPx()).roundToInt(), 0) }
            // Scaling in a graphicsLayer draws the card smaller without changing its measured
            // size, so the metadata below the row does not move when playback pauses.
            .graphicsLayer {
                scaleX = scale()
                scaleY = scale()
            }
            // Last, so that the node a test measures is the one the offset has moved. The two
            // roles are told apart, because a test that only counted cards could not see the
            // difference between the playing track being centred and a neighbour stuck there.
            .testTag(
                if (isCurrent) {
                    AUDIO_PLAYER_CURRENT_ARTWORK_TAG
                } else {
                    AUDIO_PLAYER_NEIGHBOUR_ARTWORK_TAG
                }
            ),
    )
}

/**
 * The strip at rest. The neighbours are drawn a pitch away on each side, so they sit off the
 * preview's edges exactly as they sit off the screen until a drag brings them in.
 */
@Preview(name = "Carousel – at rest, neighbours either side", widthDp = 360, heightDp = 360)
@Composable
private fun PreviewAudioArtworkCarousel() {
    AndroidTheme(isDark = true) {
        AudioArtworkCarousel(
            artwork = TrackArtwork(artworkUri = null, thumbnailData = null, previewData = null),
            previousArtwork = TrackArtwork(artworkUri = null, thumbnailData = null, previewData = null),
            nextArtwork = TrackArtwork(artworkUri = null, thumbnailData = null, previewData = null),
            trackKey = "preview",
            isPlaybackActive = true,
            isPhaseTwoEnabled = true,
            swipeEnabled = true,
            onSwipeToNext = {},
            onSwipeToPrevious = {},
            onArtworkLoaded = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        )
    }
}
