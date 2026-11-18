package mega.privacy.android.domain.entity.backgroundwork

/**
 * Background work whose run times are recorded to find runs that the system delayed.
 */
enum class BackgroundWorkKind {
    /**
     * The Camera Uploads worker.
     */
    CameraUploads,

    /**
     * The Sync worker.
     */
    Sync,
}
