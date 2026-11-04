package mega.privacy.android.data.constant

/**
 * Cache folder constant
 *
 * refer to [mega.privacy.android.app.utils.CacheFolderManager]
 */
object CacheFolderConstant {
    /**
     * Thumbnail Folder
     */
    const val THUMBNAIL_FOLDER = "thumbnailsMEGA"

    /**
     * Preview Folder
     */
    const val PREVIEW_FOLDER = "previewsMEGA"

    /**
     * Temporary Folder
     */
    const val TEMPORARY_FOLDER = "tempMEGA"

    /**
     * Chat temporary files goes to this specific folder in files dir
     */
    const val CHAT_TEMPORARY_FOLDER = "chatTempMEGA"

    /**
     * Avatar Folder
     */
    const val AVATAR_FOLDER = "avatarsMEGA"

    /**
     * QR code file folder
     */
    const val QR_FOLDER = "qrMEGA"

    /**
     * Scan upload folder. Each scan is in a subfolder with a random name, so that an external
     * app cannot guess the path of a scan.
     */
    const val SCAN_UPLOAD_FOLDER = "scansMEGA"

    /**
     * Folder of the copies of content that other apps send to MEGA. Each copy is in a subfolder
     * with a random name. The value must be the same as the folder of
     * `CopyExternalContentToCacheUseCase`.
     */
    const val EXTERNAL_CONTENT_FOLDER = "external_content"

    /**
     * Camera Uploads Cache Folder
     */
    const val CAMERA_UPLOADS_CACHE_FOLDER = "cu"

    /**
     * Voice clip folder. Recorded and downloaded chat voice clips are kept in it.
     */
    const val VOICE_CLIP_FOLDER = "voiceClipsMEGA"
}