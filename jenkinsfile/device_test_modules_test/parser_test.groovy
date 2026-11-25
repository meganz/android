/**
 * Checks how common.groovy reads the marker lines that printDeviceTestModules writes to stdout,
 * and that the merge request pipeline still runs no instrumented tests.
 *
 * The device test pipeline derives its whole run from those lines: the tasks it invokes, the
 * results it publishes, the reports it zips and the summary it posts. A line the parser drops is
 * therefore a module whose instrumented tests quietly stop being run, which is the failure the
 * discovery replaced a hand written list of two modules to end. The fixture is real task output
 * from a server build, noise lines kept.
 *
 * Run from the repository root:
 *
 *     groovy -cp jenkinsfile/affected_modules_test/stubs \
 *         jenkinsfile/device_test_modules_test/parser_test.groovy
 *
 * The stub supplies the one Jenkins class common.groovy names, so it compiles outside Jenkins.
 */
def repoRoot = new File(".").absoluteFile.parentFile

def common = new GroovyShell().evaluate(new File(repoRoot, "jenkinsfile/common.groovy"))
int failed = 0
def check = { String name, boolean ok, Object detail = null ->
    if (ok) { println "PASS  ${name}" } else { failed++; println "FAIL  ${name}  ${detail}" }
}

def real = common.parseDeviceTestModules(
    new File(repoRoot, "jenkinsfile/device_test_modules_test/fixtures/print_device_test_modules_output.txt").text
)
check("real output reads every module", real.modules.size() == 5, real.modules.size())
check("real output keeps the task order",
      real.modules.collect { it.name } == ["a11y-test", "app", "data", "feature/share-link", "feature/chat/chat"],
      real.modules.collect { it.name })
check("real output reads the flavoured task",
      real.modules.find { it.name == "app" }.task == ":app:ciPixelGmsDebugAndroidTest",
      real.modules.find { it.name == "app" }.task)
check("real output reads the accessibility check task",
      real.modules.find { it.name == "feature/share-link" }.a11yTask == ":feature:share-link:accessibilityCheck",
      real.modules.find { it.name == "feature/share-link" }.a11yTask)
check("a module without accessibility checks has no task",
      real.modules.find { it.name == "app" }.a11yTask == "")
check("real output reads the results folder",
      real.modules.find { it.name == "data" }.results == "data/build/outputs/androidTest-results/managedDevice",
      real.modules.find { it.name == "data" }.results)
check("real output reads the additional test output folder",
      real.modules.find { it.name == "a11y-test" }.additionalOutput ==
          "a11y-test/build/outputs/managed_device_android_test_additional_output",
      real.modules.find { it.name == "a11y-test" }.additionalOutput)
check("real output reads the progress folder",
      real.modules.find { it.name == "feature/chat/chat" }.progress == "feature/chat/chat/build/androidTestProgress",
      real.modules.find { it.name == "feature/chat/chat" }.progress)
check("real output reads nothing as malformed", real.malformed == [], real.malformed)

// :sdk owns instrumented tests and has no managed device, so nothing can run them. The pipeline
// reports it; it must not be mistaken for a module that was covered.
check("a module without a device is reported separately", real.withoutDevice == ["sdk"], real.withoutDevice)
check("a module without a device is not run", !real.modules.any { it.name == "sdk" })

// An empty accessibility check field is the common case, and a split that drops trailing empty
// fields would shift every field after it and point the pipeline at the wrong folders.
def empties = common.parseDeviceTestModules("DEVICE-TEST-MODULE: m|:m:test|||||")
check("trailing empty fields are kept", empties.modules.size() == 1, empties.malformed)
check("empty folders read as empty, not shifted",
      empties.modules[0].results == "" && empties.modules[0].progress == "", empties.modules[0])

// A line the parser cannot read is a module that would be run with no task or collected from no
// folder. It is reported, never dropped: dropping it is the silence this discovery removes.
def short_ = common.parseDeviceTestModules("DEVICE-TEST-MODULE: m|:m:test|")
check("too few fields is malformed", short_.malformed.size() == 1 && short_.modules.isEmpty(), short_)
def long_ = common.parseDeviceTestModules("DEVICE-TEST-MODULE: a|b|c|d|e|f|g|h")
check("too many fields is malformed", long_.malformed.size() == 1 && long_.modules.isEmpty(), long_)
def noName = common.parseDeviceTestModules("DEVICE-TEST-MODULE: |:m:test|||||")
check("a nameless module is malformed", noName.malformed.size() == 1, noName)
def noTask = common.parseDeviceTestModules("DEVICE-TEST-MODULE: m||||||")
check("a module with no task is malformed", noTask.malformed.size() == 1, noTask)
def noDeviceName = common.parseDeviceTestModules("DEVICE-TEST-MODULE-WITHOUT-DEVICE:")
check("a nameless without-device line is malformed", noDeviceName.malformed.size() == 1, noDeviceName)

// Gradle prints plenty that is not a marker line, and the task output is read whole.
def noise = common.parseDeviceTestModules("use remote pre-built SDK\n> Task :printDeviceTestModules")
check("noise alone lists nothing", noise.modules.isEmpty() && noise.malformed.isEmpty(), noise)
check("null output lists nothing", common.parseDeviceTestModules(null).modules.isEmpty())
check("empty output lists nothing", common.parseDeviceTestModules("").modules.isEmpty())

// The marker names are a contract with build.gradle.kts, so a rename here has to be a rename
// there. Written out rather than read from the constants, which would agree with themselves.
check("the module marker is the one Gradle writes", common.DEVICE_TEST_MODULE_MARKER == "DEVICE-TEST-MODULE:")
check("the without-device marker is the one Gradle writes",
      common.DEVICE_TEST_MODULE_WITHOUT_DEVICE_MARKER == "DEVICE-TEST-MODULE-WITHOUT-DEVICE:")

def rootBuild = new File(repoRoot, "build.gradle.kts").text
check("build.gradle.kts registers the discovery task", rootBuild.contains('tasks.register("printDeviceTestModules")'))
check("build.gradle.kts writes the module marker", rootBuild.contains('"DEVICE-TEST-MODULE: '))
check("build.gradle.kts writes the without-device marker",
      rootBuild.contains('"DEVICE-TEST-MODULE-WITHOUT-DEVICE: '))


// The merge request pipeline runs no instrumented tests, and the nightly runs all of them. That
// split is a decision rather than an accident of the stage list, so it is pinned here: an
// instrumented test added to the merge request build would put an emulator boot on every push.
def buildStatus = new File(repoRoot, "jenkinsfile/android_build_status.groovy").text
// Anchored to the start of the line, so the `} //stage('...')` closing comments do not count.
def stages = (buildStatus =~ /(?m)^\s*stage\(["']([^"']+)["']\)/).collect { it[1] }
check("the merge request pipeline keeps its five stages plus their parent",
      stages == ["Build, Test, Lint and Code Review", "Build APK (GMS+QA)", "Unit Test and Code Coverage",
                 "Lint Check", "Weblate Strings Check", "Code Review"],
      stages)
["ciPixel", "AndroidTest", "connectedAndroid", "accessibilityCheck", "runAllAccessibilityChecks"].each { token ->
    check("the merge request pipeline does not mention ${token}", !buildStatus.contains(token))
}

println failed == 0 ? "\nALL PASSED" : "\n${failed} FAILED"
System.exit(failed)
