package mega.privacy.android.gradle

import java.util.concurrent.TimeUnit

private const val GRADLE_MANAGED_DEVICE_ID_SUFFIX = "_GradleManagedDevice"
private const val EMULATOR_ID_OPTION = "-id"
private const val EMULATOR_EXIT_TIMEOUT_SECONDS = 15L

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
 * @param log sink for the status lines
 */
internal fun stopStalledManagedEmulator(log: (String) -> Unit) {
    val emulators = ProcessHandle.current().descendants()
        .filter { it.isGradleManagedEmulator() }
        .toList()
    val emulator = emulators.singleOrNull()
    if (emulator == null) {
        log("$LOG_PREFIX found ${emulators.size} managed device emulators instead of 1, so none is stopped")
        return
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

private fun ProcessHandle.isGradleManagedEmulator(): Boolean {
    val arguments = info().arguments().orElse(null) ?: return false
    val index = arguments.indexOf(EMULATOR_ID_OPTION)
    return index >= 0 && arguments.getOrNull(index + 1)?.endsWith(GRADLE_MANAGED_DEVICE_ID_SUFFIX) == true
}
