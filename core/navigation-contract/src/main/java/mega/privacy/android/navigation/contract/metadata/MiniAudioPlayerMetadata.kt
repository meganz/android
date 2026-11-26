package mega.privacy.android.navigation.contract.metadata

import androidx.navigation3.runtime.NavEntry

/**
 * Places the mini audio player below this destination, for a screen the user browses while audio
 * plays.
 *
 * A destination that places its own mini audio player must not call [withMiniAudioPlayer],
 * because the screen would then show two mini audio players.
 */
fun NavEntryMetadataScope.withMiniAudioPlayer() {
    set(MINI_AUDIO_PLAYER_KEY, true)
}

/**
 * Whether the host must place the mini audio player below this destination.
 */
fun NavEntry<*>.hasMiniAudioPlayer(): Boolean = metadata[MINI_AUDIO_PLAYER_KEY] == true

private const val MINI_AUDIO_PLAYER_KEY = "mini_audio_player"
