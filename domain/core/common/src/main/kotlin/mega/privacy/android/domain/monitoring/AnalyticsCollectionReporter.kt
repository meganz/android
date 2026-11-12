package mega.privacy.android.domain.monitoring

/**
 * Enables or disables usage analytics collection in a third-party platform, for example
 * Firebase Analytics.
 */
interface AnalyticsCollectionReporter {

    /**
     * Enables or disables the collection and upload of usage analytics. The value must follow
     * the analytics cookie setting: true only when the user accepts the analytics cookie.
     *
     * @param enabled true to allow collection, false to stop it.
     */
    fun setEnabled(enabled: Boolean)
}
