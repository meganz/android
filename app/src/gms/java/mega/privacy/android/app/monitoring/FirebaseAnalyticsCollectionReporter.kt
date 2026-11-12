package mega.privacy.android.app.monitoring

import com.google.firebase.analytics.FirebaseAnalytics
import mega.privacy.android.domain.monitoring.AnalyticsCollectionReporter

/**
 * Turns Firebase Analytics collection on or off. Firebase keeps the value across app restarts.
 */
class FirebaseAnalyticsCollectionReporter(
    private val firebaseAnalytics: FirebaseAnalytics,
) : AnalyticsCollectionReporter {

    override fun setEnabled(enabled: Boolean) {
        firebaseAnalytics.setAnalyticsCollectionEnabled(enabled)
    }
}
