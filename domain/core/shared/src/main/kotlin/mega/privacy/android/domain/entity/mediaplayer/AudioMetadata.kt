package mega.privacy.android.domain.entity.mediaplayer

/**
 * Tags read from an audio file. Each value is null when the file does not have that tag.
 *
 * @property title The title tag
 * @property artist The artist tag
 * @property album The album tag
 */
data class AudioMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
)
