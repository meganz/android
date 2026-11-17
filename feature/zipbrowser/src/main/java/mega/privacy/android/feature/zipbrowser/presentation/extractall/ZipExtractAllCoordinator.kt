package mega.privacy.android.feature.zipbrowser.presentation.extractall

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Connects the background extraction with the zip browser on screen, in memory only.
 *
 * A result is shown inside the browser when one is on screen and as a notification otherwise, and
 * an archive password travels from the browser to the worker here rather than through the work
 * request, which WorkManager writes to its database.
 */
@Singleton
class ZipExtractAllCoordinator @Inject constructor() {

    private val visibleBrowsers = AtomicInteger(0)
    private val passwords = ConcurrentHashMap<String, CharArray>()
    private val _result = MutableStateFlow<ZipExtractAllResult?>(null)

    /**
     * The result waiting for a browser on screen to show it, null when there is none.
     */
    val result: StateFlow<ZipExtractAllResult?> = _result.asStateFlow()

    val isBrowserVisible: Boolean get() = visibleBrowsers.get() > 0

    fun onBrowserShown() {
        visibleBrowsers.incrementAndGet()
    }

    fun onBrowserHidden() {
        visibleBrowsers.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    /**
     * @return true when a browser on screen will show [result], false when the caller has to tell
     * the user some other way
     */
    fun deliver(result: ZipExtractAllResult): Boolean {
        if (!isBrowserVisible) return false
        _result.value = result
        return true
    }

    fun onResultShown(result: ZipExtractAllResult) {
        _result.compareAndSet(result, null)
    }

    fun holdPassword(requestId: String, password: CharArray) {
        passwords[requestId] = password.copyOf()
    }

    /**
     * Returns the password held for [requestId] and removes it, so that it can be taken once only.
     */
    fun takePassword(requestId: String): CharArray? = passwords.remove(requestId)
}
