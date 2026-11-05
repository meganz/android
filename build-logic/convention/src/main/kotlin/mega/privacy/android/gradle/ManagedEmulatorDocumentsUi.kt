package mega.privacy.android.gradle

import java.io.File

private const val DOCUMENTS_UI_PACKAGE_FILTER = "documentsui"
private const val PACKAGE_LINE_PREFIX = "package:"
private const val ADB_SHELL_TIMEOUT_SECONDS = 30L

/**
 * Disables DocumentsUI on the managed device emulators of this Gradle daemon.
 *
 * The test orchestrator clears the app data before each test. DocumentsUI receives the
 * `PACKAGE_DATA_CLEARED` broadcast and asks the app's DocumentsProvider for its roots, which
 * starts the app process. When that start lands in the same few milliseconds as the `am instrument`
 * of the next test, which force-stops the app, ActivityManager kills both new processes ("start
 * not valid") and the instrumentation never starts, so the run stalls. No test uses DocumentsUI:
 * the tests that open the system file picker stub it with Espresso-Intents.
 *
 * Only emulators whose `-id` marks them as managed devices are changed, so a developer's own
 * device or emulator keeps its file picker. A managed device emulator is discarded after the run,
 * so the change is not undone.
 *
 * @param adb the adb executable
 * @param log sink for the status lines
 */
internal class ManagedEmulatorDocumentsUiDisabler(
    private val adb: File,
    private val log: (String) -> Unit,
) {
    private val emulatorIdBySerial = mutableMapOf<String, String>()
    private val doneSerials = mutableSetOf<String>()

    /**
     * Disable DocumentsUI on each managed device emulator that has booted and was not done yet.
     * Call it repeatedly, because the emulator boots after the test task starts.
     */
    fun disableOnBootedEmulators() {
        val managedIds = ProcessHandle.current().descendants()
            .map { it.managedEmulatorId() }
            .toList()
            .filterNotNull()
            .toSet()
        if (managedIds.isEmpty()) return
        connectedSerials(adb)
            .filterNot { it in doneSerials }
            .filter { serial -> emulatorIdOf(serial) in managedIds }
            .filter { isBooted(it) }
            .forEach { serial -> if (disableDocumentsUi(serial)) doneSerials += serial }
    }

    /** A failed query is not kept, because the emulator console can answer only after adb does. */
    private fun emulatorIdOf(serial: String): String? =
        emulatorIdBySerial[serial]
            ?: emulatorIdOfSerial(adb, serial)?.also { emulatorIdBySerial[serial] = it }

    private fun isBooted(serial: String) =
        shell(serial, "getprop", "sys.boot_completed")?.trim() == "1"

    /**
     * The package name differs between images (`com.google.android.documentsui` on Google APIs
     * images, `com.android.documentsui` on AOSP images), so every enabled match is disabled.
     *
     * A package that cannot be disabled is reported once and not tried again, because the next
     * attempt would fail the same way.
     *
     * @return false when the packages could not be listed, so that the next call tries again
     */
    private fun disableDocumentsUi(serial: String): Boolean {
        val enabled = shell(serial, "pm", "list", "packages", "-e", DOCUMENTS_UI_PACKAGE_FILTER)
            ?.lineSequence()
            ?.map { it.trim().removePrefix(PACKAGE_LINE_PREFIX) }
            ?.filter { it.isNotEmpty() }
            ?.toList()
            ?: return false
        enabled.forEach { packageName ->
            if (shell(serial, "pm", "disable-user", "--user", "0", packageName) != null) {
                log("$LOG_PREFIX disabled $packageName on $serial so that it does not start the app between tests")
            } else {
                log("$LOG_PREFIX could not disable $packageName on $serial")
            }
        }
        return true
    }

    private fun shell(serial: String, vararg command: String): String? =
        runAdb(adb, listOf("-s", serial, "shell") + command, ADB_SHELL_TIMEOUT_SECONDS)
}
