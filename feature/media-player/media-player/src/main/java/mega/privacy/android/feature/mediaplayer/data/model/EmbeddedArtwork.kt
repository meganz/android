package mega.privacy.android.feature.mediaplayer.data.model

/**
 * Cover art stored in the track's own tags, as Media3 read it out of the file.
 *
 * Do not modify [bytes] in place: an edit to a held array is not reported as a change.
 *
 * @property mediaId Media id of the track the artwork was read from.
 * @property bytes The encoded image, in whatever format the tag holds.
 */
class EmbeddedArtwork(val mediaId: String, val bytes: ByteArray) {
    override fun equals(other: Any?) = other is EmbeddedArtwork &&
        other.mediaId == mediaId &&
        (other.bytes === bytes || other.bytes.contentEquals(bytes))

    override fun hashCode() = mediaId.hashCode()
}
