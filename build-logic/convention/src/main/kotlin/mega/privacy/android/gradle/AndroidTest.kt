package mega.privacy.android.gradle


import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.UnitTestOptions
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.gradle.internal.tasks.ManagedDeviceInstrumentationTestTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.withType

/**
 * Make sure unit tests are run in parallel. taking full use of all multiple CPU cores
 *
 * Each fork needs a heap of its own, sized with headroom. A fork runs many classes back to back
 * and Robolectric holds a sandbox per class, so without this the app's suite exhausts Gradle's
 * 512 MB default. Which fork receives which classes depends on the fork count and on how many
 * test classes there are, so that failure moves between branches and build agents instead of
 * pointing at whatever change exposed it. The agents that run tests do nothing else, so the
 * memory costs nothing.
 */
fun Project.enableParallelTest() = tasks.withType<Test> {
    maxParallelForks =
        (Runtime.getRuntime().availableProcessors() / 2).takeIf { it > 0 } ?: 1
    maxHeapSize = "2g"
    failOnNoDiscoveredTests.set(false)
}

/**
 * Use JUnit5 in unit tests
 *
 */
fun Project.useJUnit5() {
    tasks.withType<Test> {
        useJUnitPlatform()
        failOnNoDiscoveredTests.set(false)
    }
}

/**
 * configure test options for Android application
 */
fun Project.configureTestOptionsIfAndroidApplication() {
    extensions.findByType<ApplicationExtension>()?.let {
        extensions.configure<ApplicationExtension> {
            testOptions.unitTests {
                isIncludeAndroidResources = true
                isReturnDefaultValues = true
                setTestReportPath(this)
            }
        }
    }
}

/**
 * configure test options for Android library
 */
fun Project.configureTestOptionsIfAndroidLibrary() {
    extensions.findByType<LibraryExtension>()?.let {
        extensions.configure<LibraryExtension> {
            testOptions.unitTests {
                isIncludeAndroidResources = true
                isReturnDefaultValues = true
                setTestReportPath(this)
            }
        }
    }
}

private fun Project.setTestReportPath(unitTestOptions: UnitTestOptions) {
    unitTestOptions.all {
        it.reports {
            val path = "${layout.buildDirectory.get()}/unittest"

            html.required.set(true)
            html.outputLocation.set(file("$path/html"))

            junitXml.required.set(true)
            junitXml.outputLocation.set(file("$path/junit"))
        }
    }
}

private const val DEFAULT_STALL_TIMEOUT_MINUTES = 10L

/**
 * Report the instrumented test a Gradle Managed Device task is currently running.
 *
 * AGP prints nothing between the start of such a task and its report at the end, which leaves a
 * full run of `:app:ciPixelGmsDebugAndroidTest` opaque for the best part of an hour. Set the
 * `mega.androidTest.progress` Gradle property to `false` to turn this off.
 *
 * The progress monitor also stops the emulator when no test starts for
 * `mega.androidTest.stallTimeoutMinutes` (default [DEFAULT_STALL_TIMEOUT_MINUTES], 0 turns off the
 * stall check). The longest test takes about 75 s, so the default leaves a wide margin before a run
 * counts as stalled. A stalled run leaves `stall.txt` (the stall summary) and `stall-logcat.txt` (the
 * logcat of the emulator) beside `test-list.txt`, for the CI pipeline to report.
 *
 * The progress monitor also disables DocumentsUI on the managed device emulator, because it can
 * start the app between two tests and stall the run (see [ManagedEmulatorDocumentsUiDisabler]).
 * Turning the progress off turns this off too.
 */
fun Project.logManagedDeviceTestProgress() {
    if (providers.gradleProperty("mega.androidTest.progress").orNull?.toBoolean() == false) return

    val testListFile = layout.buildDirectory.file("androidTestProgress/test-list.txt")
    val stallReportFile = layout.buildDirectory.file("androidTestProgress/stall.txt")
    val stallLogcatFile = layout.buildDirectory.file("androidTestProgress/stall-logcat.txt")
    val stallTimeoutMinutes = providers.gradleProperty("mega.androidTest.stallTimeoutMinutes")
        .map { it.toLong() }
        .orElse(DEFAULT_STALL_TIMEOUT_MINUTES)

    tasks.withType<ManagedDeviceInstrumentationTestTask>().configureEach {
        // Scoped to the project: convention plugin classes reach separate projects through
        // separate classloaders, and one shared name hands them an instance they cannot cast.
        val progressService = project.gradle.sharedServices.registerIfAbsent(
            "megaAndroidTestProgress${project.path}",
            AndroidTestProgressService::class.java,
        ) {}
        usesService(progressService)
        val resultsDir = getResultsDir()
        val adb = project.extensions.getByType(AndroidComponentsExtension::class.java).sdkComponents.adb
        doFirst {
            val taskLogger = logger
            progressService.get().start(
                resultsDir = resultsDir.get().asFile,
                testListFile = testListFile.get().asFile,
                stallReportFile = stallReportFile.get().asFile,
                stallLogcatFile = stallLogcatFile.get().asFile,
                adb = adb.orNull?.asFile,
                stallTimeoutMinutes = stallTimeoutMinutes.get(),
                log = { line -> taskLogger.lifecycle(line) },
            )
        }
        doLast {
            val stallSummary = progressService.get().stallSummary(resultsDir.get().asFile)
            if (stallSummary != null) {
                throw GradleException(
                    "The managed device run $stallSummary. Its emulator was stopped, so the " +
                        "remaining tests did not run. See the $LOG_PREFIX lines above."
                )
            }
        }
    }
}
