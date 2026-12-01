import mega.privacy.android.build.isServerBuild

plugins {
    alias(plugin.plugins.kotlin.compose) apply false
    alias(plugin.plugins.ksp) apply false
    alias(plugin.plugins.mega.android.cicd)
    alias(plugin.plugins.mega.android.release)
    alias(plugin.plugins.jfrog.artifactory) apply false
    alias(plugin.plugins.mega.artifactory.publish.convention) apply false
}

// Define versions in a single place
// App
extra["appVersion"] = "16.17"

// Sdk and tools
extra["compileSdkVersion"] = 37
// Compose 1.13 requires compileSdk 37.1 or later.
extra["compileSdkMinorVersion"] = 1
extra["minSdkVersion"] = 28
extra["targetSdkVersion"] = 37

extra["buildTools"] = "37.0.0"

// Prebuilt MEGA SDK version
extra["megaSdkVersion"] = "20261201.023103-rel"

//JDK and Java Version
extra["jdk"] = "25"
extra["javaVersion"] = JavaVersion.VERSION_25

// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    repositories {
        google()
        maven { url = uri("https://plugins.gradle.org/m2/") }
        mavenCentral()
    }
    dependencies {
        classpath(plugin.build.tools)
        classpath(plugin.kotlin.gradle)
        classpath(plugin.navigation.safeargs)
        classpath(plugin.google.services)
        classpath(plugin.hilt.android)
        classpath(plugin.firebase.crashlytics)
        classpath(plugin.firebase.performance)
        classpath(plugin.firebase.app.distribution)
        classpath(plugin.jacoco)
        classpath(plugin.jfrog)
        classpath(plugin.kotlin.gradle)
        classpath(lib.kotlin.serialisation)
        classpath(plugin.benchmark.baseline.profile)
        classpath(lib.okhttp3)
        classpath(lib.okio)
        classpath("org.jfrog.buildinfo:build-info-extractor-gradle:${plugin.versions.jfrog.artifactory.get()}")
    }
}

/**
 * Declares the MEGA Artifactory repository [repository] as the only source of the groups that
 * [content] includes. Gradle then never searches a public repository for those groups, so an
 * artifact published there under the same coordinates cannot replace the MEGA artifact.
 */
fun RepositoryHandler.megaArtifactory(
    repository: String,
    content: InclusiveRepositoryContentDescriptor.() -> Unit,
) {
    exclusiveContent {
        forRepository {
            maven {
                url =
                    uri("${System.getenv("ARTIFACTORY_BASE_URL")}/artifactory/mega-gradle/$repository")
            }
        }
        filter(content)
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            // JitPack builds any public GitHub repository on demand, so it must serve only the
            // groups that MEGA takes from it.
            content {
                includeGroup("com.github.zhpanvip")
                includeGroup("com.github.tony19")
                includeGroup("com.github.nirhart")
                includeGroup("com.github.leonard-palm")
                includeGroup("com.github.skydoves")
            }
        }
        megaArtifactory("mega-sdk-android") { includeGroup("nz.mega.sdk") }
        megaArtifactory("mobile-analytics") { includeGroup("mega.privacy.mobile") }
        megaArtifactory("core-ui") { includeGroup("mega.android.core") }
        megaArtifactory("dev-tools") {
            includeGroup("mega.privacy.android.memory")
            includeGroup("mega.privacy.android.nocturn")
            includeGroup("mega.privacy.android.xray")
        }
        megaArtifactory("mega-telephoto") { includeGroup("me.saket.telephoto.mega") }
        megaArtifactory("mega-ucrop-n-edit") { includeGroup("com.github.jens-muenker.mega") }
        exclusiveContent {
            forRepository {
                flatDir {
                    dirs("${rootProject.projectDir}/third-party-lib/pdfiumAndroid")
                }
            }
            filter { includeGroup("com.shockwave") }
        }
    }
    configurations.all {
        resolutionStrategy.cacheDynamicVersionsFor(5, "minutes")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
    }
}

/**
 * Which modules CI has to verify for a given merge request.
 *
 * Paths in alwaysFullPaths are the ones whose blast radius is the whole build. Paths in
 * ignoredPaths change nothing the build produces. Everything else is owned by a declared module
 * or, belonging to no module, forces a full run anyway.
 *
 * ignoredPaths is the only list here that can select too *few* modules, so an entry must be unable
 * to change a build output; anything arguable belongs in alwaysFullPaths, which costs time and
 * nothing else. The other direction is deliberate: selecting too many modules only costs time,
 * while selecting too few silently skips tests that would have failed.
 *
 * AffectedModulesConfigTest in build-logic keeps this list honest against the repository layout.
 */
affectedModules {
    targetBranch = "develop"
    alwaysFullPaths = listOf(
        ".gitattributes",
        ".gitlab-ci.yml",
        ".gitmodules",
        "build-logic",
        "build.gradle.kts",
        "buildSrc",
        "custom_lint.xml",
        "gradle",
        "gradle.properties",
        "gradlew",
        "gradlew.bat",
        "jenkinsfile",
        "settings.gradle.kts",
        "tools",
    )
    releaseBranchPrefixes = listOf("release/")
    excludedModules = listOf(":baselineprofile")
    narrowableResourceModules = listOf(":resources:string-resources")
    ignoredPaths = listOf(
        ".claude",
        ".cursor",
        ".github",
        ".gitignore",
        ".gitleaks",
        ".gitleaksignore",
        ".idea",
        ".testrail",
        "CREDITS.md",
        "LICENCE.md",
        "README.md",
    )
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory.get())
}

/**
 * Checks whether to Suppress Warnings
 */
val shouldSuppressWarnings by extra(
    fun(): Boolean = isServerBuild() && System.getenv("DO_NOT_SUPPRESS_WARNINGS") != "true"
)

tasks.register("printSubprojectPaths") {
    doLast {
        rootProject.subprojects.forEach {
            println("SUBPROJECT_PATH: " + it.path.removePrefix(":").replace(":", "/"))
        }
    }
}

tasks.register("runAllUnitTestsWithCoverage") {
    group = "Verification"
    description = "Runs all unit tests same as CI/CD pipeline"
    val testTasks = rootProject.subprojects.flatMap { sub ->
        listOfNotNull(
            // We only add one test task for each module, which is the most fitted one.
            sub.tasks.findByName("testDebugUnitTestCoverage")?.path   // for Android library
                ?: sub.tasks.findByName("createUnitTestCoverageReport")?.path // for Android app
                ?: sub.tasks.findByName("jacocoTestReport")?.path     // for JVM module
        )
    }.distinct()
    println("Running Test Tasks: $testTasks")
    dependsOn(testTasks)
}

/**
 * Runs every module's unit tests and screenshot golden validations, without coverage, for a
 * local check of the whole project.
 */
abstract class RunLocalTask : DefaultTask() {

    /**
     * Excludes the screenshot golden validations, because they fail when the local renderer
     * differs from the one that recorded the goldens.
     */
    @get:Input
    @get:Option(option = "noGolden", description = "Skips the screenshot golden validations")
    abstract val noGolden: Property<Boolean>
}

tasks.register<RunLocalTask>("runLocal") {
    group = "Verification"
    description = "Runs all unit tests and screenshot golden validations without coverage"
    noGolden.convention(false)
    val unitTestTasks = rootProject.subprojects.mapNotNull { sub ->
        // One debug task for each module, because the other build types run the same tests again.
        (sub.tasks.findByName("testDebugUnitTest")   // for Android library
            ?: sub.tasks.findByName("testGmsDebugUnitTest") // for Android app
            ?: sub.tasks.findByName("test"))?.path    // for JVM module
    }
    val goldenTasks = rootProject.subprojects.mapNotNull { sub ->
        (sub.tasks.findByName("validateDebugScreenshotTest")
            ?: sub.tasks.findByName("validateGmsDebugScreenshotTest"))?.path
    }
    // The provider is read after the command line sets noGolden.
    dependsOn(noGolden.map { skip -> if (skip) unitTestTasks else unitTestTasks + goldenTasks })
}

// The Jacoco convention plugins attach the agent to every Test task. runLocal does not report
// coverage, so the agent only makes the tests slower.
gradle.taskGraph.whenReady {
    if (hasTask(":runLocal")) {
        allTasks.filterIsInstance<Test>().forEach { test ->
            test.extensions.findByType<JacocoTaskExtension>()?.isEnabled = false
        }
    }
}

tasks.register("runAllAccessibilityChecks") {
    group = "Verification"
    description = "Runs every module's accessibility checks same as CI/CD pipeline"
    val checkTasks = rootProject.subprojects.mapNotNull { sub ->
        // Registered by the mega.android.a11y.test convention plugin, so the aggregate covers
        // whatever set of modules currently owns accessibility checks.
        sub.tasks.findByName("accessibilityCheck")?.path
    }.distinct()
    println("Running Accessibility Check Tasks: $checkTasks")
    dependsOn(checkTasks)
}

/**
 * Name of the shared CI managed device, as `CI_MANAGED_DEVICE_NAME` in
 * build-logic/convention/src/main/kotlin/mega/privacy/android/gradle/ManagedDevices.kt declares
 * it. That constant is internal to the convention build, so it is repeated here.
 */
val ciManagedDeviceName = "ciPixel"

/**
 * Name of the managed device test task of this module, or null when the module has no managed
 * device.
 *
 * A module gets the device, and with it the task, by applying `mega.android.managed.device`,
 * directly or through `mega.android.a11y.test`. A module with product flavours has one task per
 * flavour, so the lowest name is taken to make the choice deterministic. `:app` has the single
 * `gms` flavour, and no module has more than one today.
 *
 * Read from the task names rather than from the task instances, because the managed device task
 * type is internal to AGP and deprecated there.
 */
fun Project.managedDeviceTestTaskName(): String? =
    tasks.names
        .filter { it.startsWith(ciManagedDeviceName) && it.endsWith("DebugAndroidTest") }
        .minOrNull()

/** True when the module owns at least one file under `src/androidTest`. */
fun Project.hasInstrumentedTestSources(): Boolean =
    projectDir.resolve("src/androidTest").walkTopDown().any { it.isFile }

/** [path] under this module's build folder, relative to the repository root, as CI addresses it. */
fun Project.buildFolder(path: String): String =
    layout.buildDirectory.dir(path).get().asFile.relativeTo(rootDir).path

/**
 * Lists the modules whose instrumented tests CI runs on the shared managed device, one marker
 * line per module, with the tasks to invoke and the folders the run writes into.
 *
 * `jenkinsfile/android_device_test.groovy` builds its whole run from these lines - the tasks it
 * invokes, the results it publishes, the reports it zips and the summary it posts - so a module
 * that gains instrumented tests joins the nightly run without a Jenkinsfile edit.
 *
 * The folders are the roots AGP writes the managed device outputs under. The pipeline searches
 * below them, so neither it nor this task has to know that a module with product flavours writes
 * one level deeper (`:app` under `debug/flavors/gms`) than a module without.
 *
 * A module that owns `src/androidTest` sources but has no managed device gets a
 * DEVICE-TEST-MODULE-WITHOUT-DEVICE line instead. Its instrumented tests can run on no device,
 * so the pipeline must report it; that silence is the failure this listing exists to prevent.
 *
 * Fields of a DEVICE-TEST-MODULE line, separated by "|": module path, test task, accessibility
 * check task (empty when the module has none), results folder, report folder, additional test
 * output folder, progress folder.
 */
tasks.register("printDeviceTestModules") {
    group = "Verification"
    description = "Lists the modules whose instrumented tests CI runs on the managed device"
    doLast {
        rootProject.subprojects.forEach { sub ->
            if (!sub.hasInstrumentedTestSources()) return@forEach
            val modulePath = sub.path.removePrefix(":").replace(":", "/")
            val testTaskName = sub.managedDeviceTestTaskName()
            if (testTaskName == null) {
                println("DEVICE-TEST-MODULE-WITHOUT-DEVICE: $modulePath")
                return@forEach
            }
            val fields = listOf(
                modulePath,
                "${sub.path}:$testTaskName",
                sub.tasks.findByName("accessibilityCheck")?.path.orEmpty(),
                sub.buildFolder("outputs/androidTest-results/managedDevice"),
                sub.buildFolder("reports/androidTests/managedDevice"),
                sub.buildFolder("outputs/managed_device_android_test_additional_output"),
                sub.buildFolder("androidTestProgress"),
            )
            println("DEVICE-TEST-MODULE: ${fields.joinToString("|")}")
        }
    }
}

tasks.register("runAffectedUnitTestsWithCoverage") {
    group = "Verification"
    description = "Runs unit tests for the modules listed in -PaffectedModules, as CI does for a selective build"

    val requested = providers.gradleProperty("affectedModules").orNull
    val directories = requested.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val selected = rootProject.subprojects
        .filter { directories.contains(it.path.removePrefix(":").replace(":", "/")) }
    val testTasks = selected.flatMap { sub ->
        listOfNotNull(
            sub.tasks.findByName("testDebugUnitTestCoverage")?.path
                ?: sub.tasks.findByName("createUnitTestCoverageReport")?.path
                ?: sub.tasks.findByName("jacocoTestReport")?.path
        )
    }.distinct()

    val unknown = directories - selected.map { it.path.removePrefix(":").replace(":", "/") }.toSet()

    dependsOn(testTasks)

    // Read when the task runs, not when it is created. Everything in this block also executes
    // when the task is merely realized - ./gradlew tasks, an IDE sync, any eager iteration of the
    // task container - and a build that never asked for affected tests must not fail because the
    // property is absent. The requirement still holds, it is just enforced where it applies.
    //
    // An absent property is a caller mistake, and the safe reading of "I do not know which modules"
    // is never "run none of them". An empty property is different and legitimate: it is what the
    // detector reports for a change that touches no module, such as documentation only.
    doFirst {
        requireNotNull(requested) {
            "runAffectedUnitTestsWithCoverage needs -PaffectedModules=<comma separated module paths>. " +
                    "Use runAllUnitTestsWithCoverage to run everything."
        }
        if (unknown.isNotEmpty()) {
            logger.warn("runAffectedUnitTestsWithCoverage: no such module(s): ${unknown.sorted()}")
        }
        println("Running ${testTasks.size} test task(s) for ${directories.size} selected module(s): $testTasks")
    }
}

tasks.register("printModulesWithLint") {
    doLast {
        rootProject.subprojects.forEach { sub ->
            if (sub.tasks.findByName("lint") != null) {
                println("LINT-MODULE: ${sub.path.removePrefix(":").replace(":", "/")}")
            }
        }
    }
}

tasks.register("runAffectedLint") {
    group = "Verification"
    description = "Runs lint for the modules listed in -PaffectedModules, as CI does for a selective build"

    val requested = providers.gradleProperty("affectedModules").orNull
    val directories = requested.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val selected = rootProject.subprojects
        .filter { directories.contains(it.path.removePrefix(":").replace(":", "/")) }
    val lintTasks = selected.mapNotNull { it.tasks.findByName("lint")?.path }.distinct()
    val unknown = directories - selected.map { it.path.removePrefix(":").replace(":", "/") }.toSet()

    dependsOn(lintTasks)

    // Read when the task runs, not when it is created. Everything in this block also executes
    // when the task is merely realized - ./gradlew tasks, an IDE sync, any eager iteration of the
    // task container - and a build that never asked for affected lint must not fail because the
    // property is absent. The requirement still holds, it is just enforced where it applies.
    //
    // An absent property is a caller mistake, and the safe reading of "I do not know which modules"
    // is never "lint none of them". An empty property is different and legitimate: it is what the
    // detector reports for a change that touches no module, such as documentation only.
    doFirst {
        requireNotNull(requested) {
            "runAffectedLint needs -PaffectedModules=<comma separated module paths>. " +
                    "Use lint to check everything."
        }
        if (unknown.isNotEmpty()) {
            logger.warn("runAffectedLint: no such module(s): ${unknown.sorted()}")
        }
        println("Running ${lintTasks.size} lint task(s) for ${directories.size} selected module(s): $lintTasks")
    }
}

tasks.register("printModulesWithUnitTest") {
    doLast {
        val unitTestTaskNames = listOf(
            "testDebugUnitTestCoverage", // Android library
            "createUnitTestCoverageReport", // Android app
            "jacocoTestReport" // JVM module
        )
        rootProject.subprojects.forEach { sub ->
            val hasUnitTestTask = unitTestTaskNames.any { sub.tasks.findByName(it) != null }
            if (hasUnitTestTask) {
                println("UNIT-TEST-MODULE: ${sub.path.removePrefix(":").replace(":", "/")}")
            }
        }
    }
}
