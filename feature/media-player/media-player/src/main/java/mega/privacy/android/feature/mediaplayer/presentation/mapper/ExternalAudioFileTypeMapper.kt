package mega.privacy.android.feature.mediaplayer.presentation.mapper

import javax.inject.Inject

/**
 * Maps the name of the copy of an audio file to the `fileType` value of the external audio
 * analytics events. The audio file is a file that another app sent to MEGA.
 *
 * The value comes from the name of the copy, not from the MIME type of the intent, because the
 * save events know only the path of the copy. This way, `ExternalAudioOpenedEvent` and the save
 * events report the same value for the same file.
 * `ExternalAudioContentHandler` gives the copy an audio extension, so the name is enough.
 */
internal class ExternalAudioFileTypeMapper @Inject constructor() {

    /**
     * Invoke
     *
     * @param fileName the name of the copy of the audio file
     * @return `mp3` or `other`
     */
    operator fun invoke(fileName: String): String =
        if (fileName.substringAfterLast('.', missingDelimiterValue = "")
                .equals(MP3_EXTENSION, ignoreCase = true)
        ) {
            MP3
        } else {
            OTHER
        }

    private companion object {
        const val MP3_EXTENSION = "mp3"
        const val MP3 = "mp3"
        const val OTHER = "other"
    }
}
