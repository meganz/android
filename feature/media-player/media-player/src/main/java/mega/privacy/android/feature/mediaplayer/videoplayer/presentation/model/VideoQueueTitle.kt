package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model

import androidx.annotation.StringRes

/**
 * Title of the play queue. A section has a fixed name that the UI reads from the resources, and
 * a folder or a search has a name that only exists at run time.
 */
sealed interface VideoQueueTitle {

    /** @property value Name of the folder, or the title that the launch passed in. */
    data class Text(val value: String) : VideoQueueTitle

    /** @property id String resource of the section name. */
    data class Resource(@StringRes val id: Int) : VideoQueueTitle
}
