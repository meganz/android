package mega.privacy.android.gradle

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.Collections
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class AndroidTestProgressMonitorTest {

    @TempDir
    lateinit var tempDir: File

    private val resultsDir by lazy { File(tempDir, "results").apply { mkdirs() } }
    private val stallReportFile by lazy { File(tempDir, "progress/stall.txt") }
    private val stallLogcatFile by lazy { File(tempDir, "progress/stall-logcat.txt") }
    private val logLines: MutableList<String> = Collections.synchronizedList(mutableListOf())

    @Test
    fun `test that run reports the stall when no test starts within the timeout`() {
        val monitor = createMonitor(stallTimeout = 2.seconds)
        val thread = Thread(monitor::run).apply { start() }

        writeLogcat("a", "04:03:50.984")
        writeLogcat("b", "04:03:50.985")
        writeLogcat("c", "04:03:50.986")
        Thread.sleep(1_000)
        writeLogcat("a", "04:31:38.684")
        waitUntil { monitor.stallSummary != null }
        monitor.stop()
        thread.join(5_000)

        val expected = "stalled after ATest.a started: 1 of 3 tests started, 2 did not start"
        assertThat(monitor.stallSummary).isEqualTo(expected)
        assertThat(stallReportFile.readText()).isEqualTo("$expected\n")
        assertThat(logLines).contains("$LOG_PREFIX $expected")
        assertThat(logLines.filter { it.contains("ATest.b") || it.contains("ATest.c") }).isEmpty()
        assertThat(logLines.filter { it.contains("done,") }).isEmpty()
    }

    @Test
    fun `test that run names the process start race when the stall logcat shows it`() {
        stallLogcatFile.parentFile.mkdirs()
        stallLogcatFile.writeText(
            "11-04 04:33:09.062   641  1234 W ActivityManager: ProcessRecord{1 23780:mega.privacy.android.app/u0a215} " +
                "start not valid, killing pid=23780, seq=306,expected=305;\n"
        )
        val monitor = createMonitor(stallTimeout = 2.seconds)
        val thread = Thread(monitor::run).apply { start() }

        writeLogcat("a", "04:03:50.984")
        writeLogcat("b", "04:03:50.985")
        Thread.sleep(1_000)
        writeLogcat("a", "04:31:38.684")
        waitUntil { monitor.stallSummary?.contains("start not valid") == true }
        monitor.stop()
        thread.join(5_000)

        assertThat(monitor.stallSummary).startsWith(
            "stalled after ATest.a started: 1 of 2 tests started, 1 did not start; the logcat shows"
        )
        assertThat(stallReportFile.readText()).isEqualTo("${monitor.stallSummary}\n")
    }

    @Test
    fun `test that run reports every test as done when the run finishes without a stall`() {
        val monitor = createMonitor(stallTimeout = Duration.ZERO)
        val thread = Thread(monitor::run).apply { start() }

        writeLogcat("a", "04:03:50.984")
        writeLogcat("b", "04:03:50.985")
        Thread.sleep(1_000)
        writeLogcat("a", "04:31:38.684")
        File(resultsDir, "test-result-exit-code.txt").writeText("0")
        thread.join(5_000)

        assertThat(monitor.stallSummary).isNull()
        assertThat(stallReportFile.exists()).isFalse()
        assertThat(logLines).containsAtLeast(
            "$LOG_PREFIX [1/2] ATest.a",
            "$LOG_PREFIX [2/2] ATest.b",
            "$LOG_PREFIX done, 2/2",
        ).inOrder()
    }

    private fun createMonitor(stallTimeout: Duration) = AndroidTestProgressMonitor(
        resultsDir = resultsDir,
        testListFile = File(tempDir, "progress/test-list.txt"),
        stallReportFile = stallReportFile,
        stallLogcatFile = stallLogcatFile,
        adb = null,
        stallTimeout = stallTimeout,
        log = { logLines += it },
    )

    private fun writeLogcat(method: String, time: String) {
        File(resultsDir, "logcat-mega.ATest-$method.txt")
            .writeText("10-27 $time  1234  1235 I TestRunner: started: $method(mega.ATest)\n")
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(100)
    }
}
