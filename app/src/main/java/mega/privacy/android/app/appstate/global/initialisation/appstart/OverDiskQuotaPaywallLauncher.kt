package mega.privacy.android.app.appstate.global.initialisation.appstart

/**
 * Opens the over disk quota paywall over the resumed activity of the app.
 */
fun interface OverDiskQuotaPaywallLauncher {

    /**
     * Opens the paywall. Suspends until an activity of the app is resumed, because the paywall
     * opens over the resumed activity. Does nothing when the paywall is already open.
     */
    suspend fun launch()
}
