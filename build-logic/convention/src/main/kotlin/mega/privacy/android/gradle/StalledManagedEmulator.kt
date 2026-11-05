package mega.privacy.android.gradle

import java.io.File
import java.util.concurrent.TimeUnit

private const val GRADLE_MANAGED_DEVICE_ID_SUFFIX = "_GradleManagedDevice"
private const val EMULATOR_ID_OPTION = "-id"
private const val EMULATOR_EXIT_TIMEOUT_SECONDS = 15L
private const val ADB_QUERY_TIMEOUT_SECONDS = 10L
private const val ADB_LOGCAT_TIMEOUT_SECONDS = 60L

/**
 * Stop the emulator of a managed device test run that is stalled. The test task then fails because
 * its device is gone, instead of waiting until the pipeline timeout.
 *
 * The emulator is a child process of the Gradle daemon and has an `-id` option that ends in
 * `_GradleManagedDevice`. More than one managed device task can run at the same time, and the
 * process list does not show which task an emulator belongs to. The function therefore stops an
 * emulator only when exactly one managed device emulator runs, so that it never stops the emulator
 * of a task that is not stalled.
 *
 * Before the emulator stops, its whole logcat is written to [logcatFile]. AGP keeps only the logcat
 * of each test, so the time between two tests, which is where a run stalls, is otherwise lost.
 *
 * @param adb the adb executable, or null when it is not known, in which case no logcat is written
 * @param logcatFile where the logcat of the emulator is written
 * @param log sink for the status lines
 */
internal fun stopStalledManagedEmulator(adb: File?, logcatFile: File, log: (String) -> Unit) {
    val emulators = ProcessHandle.current().descendants()
        .filter { it.managedEmulatorId() != null }
        .toList()
    val emulator = emulators.singleOrNull()
    if (emulator == null) {
        log("$LOG_PREFIX found ${emulators.size} managed device emulators instead of 1, so none is stopped")
        return
    }
    if (adb != null) {
        saveLogcat(adb, emulator.managedEmulatorId().orEmpty(), logcatFile, log)
    }
    log("$LOG_PREFIX stopping the managed device emulator (pid ${emulator.pid()})")
    emulator.destroy()
    val exited = try {
        emulator.onExit().get(EMULATOR_EXIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        true
    } catch (error: Exception) {
        false
    }
    if (!exited) emulator.destroyForcibly()
}

/**
 * Write the whole logcat of the emulator with [emulatorId] to [logcatFile].
 *
 * The adb serial of the emulator is not in its command line, so it is found the same way AGP finds
 * it: each connected emulator is asked for its id.
 */
private fun saveLogcat(adb: File, emulatorId: String, logcatFile: File, log: (String) -> Unit) {
    val serial = connectedSerials(adb).firstOrNull { serial -> emulatorIdOfSerial(adb, serial) == emulatorId }
    if (serial == null) {
        log("$LOG_PREFIX could not find the adb serial of $emulatorId, so its logcat is not saved")
        return
    }
    logcatFile.parentFile?.mkdirs()
    val saved = runAdb(
        adb = adb,
        arguments = listOf("-s", serial, "logcat", "-d", "-b", "all", "-v", "threadtime"),
        timeoutSeconds = ADB_LOGCAT_TIMEOUT_SECONDS,
        output = logcatFile,
    ) != null
    if (saved) {
        log("$LOG_PREFIX saved the logcat of the stalled emulator to ${logcatFile.absolutePath}")
    } else {
        log("$LOG_PREFIX could not save the logcat of the stalled emulator")
    }
}

/** The serials of the devices that adb lists as online. */
internal fun connectedSerials(adb: File): List<String> =
    runAdb(adb, listOf("devices"), ADB_QUERY_TIMEOUT_SECONDS)
        ?.lineSequence()
        ?.map { it.trim().split(Regex("\\s+")) }
        ?.filter { it.size == 2 && it[1] == "device" }
        ?.map { it[0] }
        ?.toList()
        .orEmpty()

/** The `emu avd id` reply is the id followed by a line that contains only `OK`. */
internal fun emulatorIdOfSerial(adb: File, serial: String): String? =
    runAdb(adb, listOf("-s", serial, "emu", "avd", "id"), ADB_QUERY_TIMEOUT_SECONDS)
        ?.lineSequence()
        ?.map { it.trim() }
        ?.lastOrNull { it.isNotEmpty() && it != "OK" }

/**
 * Run adb and wait at most [timeoutSeconds], because a stalled emulator can stop answering.
 *
 * Stdout always goes to a file because reading it from a pipe blocks until adb closes the pipe, so
 * `waitFor` with [timeoutSeconds] would not be reached while a stalled adb is still running.
 *
 * @param output where stdout is written, or null to return it
 * @return stdout, an empty string when it went to [output], or null when adb failed or timed out
 */
internal fun runAdb(adb: File, arguments: List<String>, timeoutSeconds: Long, output: File? = null): String? {
    val stdoutFile = output ?: File.createTempFile("adb", ".txt")
    return try {
        val process = ProcessBuilder(listOf(adb.absolutePath) + arguments)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .redirectOutput(stdoutFile)
            .start()
        when {
            !process.waitFor(timeoutSeconds, TimeUnit.SECONDS) -> {
                process.destroyForcibly()
                null
            }

            process.exitValue() != 0 -> null
            output != null -> ""
            else -> stdoutFile.readText()
        }
    } catch (error: Exception) {
        null
    } finally {
        if (output == null) stdoutFile.delete()
    }
}

internal fun ProcessHandle.managedEmulatorId(): String? {
    val arguments = info().arguments().orElse(null) ?: return null
    val index = arguments.indexOf(EMULATOR_ID_OPTION)
    return arguments.getOrNull(index + 1)
        ?.takeIf { index >= 0 && it.endsWith(GRADLE_MANAGED_DEVICE_ID_SUFFIX) }
}
