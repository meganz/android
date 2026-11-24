package mega.privacy.android.app.monitoring

import com.google.firebase.crashlytics.FirebaseCrashlytics
import mega.privacy.android.app.BuildConfig
import mega.privacy.android.domain.monitoring.CrashReporter

/**
 * Report logs to FirebaseCrashlytics
 */
class FirebaseCrashReporter(
    private val crashlytics: FirebaseCrashlytics,
    private val isDebugBuildType: Boolean = BuildConfig.BUILD_TYPE == "debug",
) : CrashReporter {

    override fun report(e: Throwable) {
        crashlytics.recordException(e)
        // `sendUnsentReports()` uploads the cached reports even when Crashlytics collection is
        // disabled, so it must only be called when `isCrashlyticsCollectionEnabled` is true.
        if (crashlytics.isCrashlyticsCollectionEnabled) {
            crashlytics.sendUnsentReports()
        }
    }

    override fun setEnabled(enabled: Boolean) {
        val isCollectionEnabled = enabled && !isDebugBuildType
        crashlytics.setCrashlyticsCollectionEnabled(isCollectionEnabled)
        // The reports cached while collection is disabled are uploaded when collection is
        // enabled again, so they must be deleted now.
        if (!isCollectionEnabled) {
            crashlytics.deleteUnsentReports()
        }
    }

    override fun log(message: String) {
        crashlytics.log(message)
    }
}
