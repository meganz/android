/**
 * Checks how common.parseBuildFailure reads a failed build log for the develop build failure
 * message in Slack.
 *
 * The logs below are lines copied from two real develop build failures:
 * - build 15783: a compile error in the main source set
 * - build 15827: compile errors in a unit test, with multi-line error messages
 *
 * Run from the repository root:
 *
 *     groovy -cp jenkinsfile/affected_modules_test/stubs \\
 *         jenkinsfile/build_failure_test/report_test.groovy
 *
 * The stub supplies the one Jenkins class common.groovy names, so it compiles outside Jenkins.
 */
def repoRoot = new File(".").absoluteFile.parentFile

def common = new GroovyShell().evaluate(new File(repoRoot, "jenkinsfile/common.groovy"))
int failed = 0
def check = { String name, boolean ok, Object detail = null ->
    if (ok) { println "PASS  ${name}" } else { failed++; println "FAIL  ${name}  ${detail}" }
}

String workspace = "file:///private/var/lib/jenkins/workspace/Android-Upload"
String mapperFile = "feature/media-player/media-player/src/main/java/mega/privacy/android/feature/mediaplayer/data/mapper/AudioNodeToMediaItemMapper.kt"
String testFile = "app/src/test/java/mega/privacy/android/app/providers/documentprovider/CloudDriveDocumentProviderTest.kt"

String log15783 = """
> Task :app:processGmsReleaseResources

> Task :feature:media-player:media-player:compileReleaseKotlin FAILED
w: The argument '-Xannotation-default-target=param-property' is redundant for the current language version 2.4.
e: ${workspace}/${mapperFile}:57:52 Argument type mismatch: actual type is 'Long?', but 'Long' was expected.

> Task :feature:cloud-drive:cloud-drive:kspReleaseKotlin

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':feature:media-player:media-player:compileReleaseKotlin' (registered by plugin 'com.android.internal.library').
> A failure occurred while executing org.jetbrains.kotlin.compilerRunner.btapi.BuildToolsApiCompilationWork
   > Compilation error. See log for more details

* Try:
> Run with --stacktrace option to get the stack trace.
"""

String log15827 = """
> Task :app:compileGmsDebugUnitTestKotlin FAILED
e: ${workspace}/${testFile}:142:13 Conflicting overloads:
fun notifiedUris(): List<Uri!>
e: ${workspace}/${testFile}:164:13 Conflicting overloads:
fun notifiedUris(): List<Uri!>
e: ${workspace}/${testFile}:591:24 Overload resolution ambiguity between candidates:
fun notifiedUris(): List<Uri!>
fun notifiedUris(): List<Uri!>
e: ${workspace}/${testFile}:603:40 Unresolved reference 'doesNotContain'.

FAILURE: Build failed with an exception.
"""

def failure15783 = common.parseBuildFailure(log15783, 5)
check("15783 summary", failure15783.summary == [
    "Failed task: :feature:media-player:media-player:compileReleaseKotlin",
    "e: ${mapperFile}:57:52 Argument type mismatch: actual type is 'Long?', but 'Long' was expected.".toString(),
], failure15783.summary)
check("15783 files", failure15783.files == [mapperFile], failure15783.files)

def failure15827 = common.parseBuildFailure(log15827, 2)
check("15827 summary is capped", failure15827.summary == [
    "Failed task: :app:compileGmsDebugUnitTestKotlin",
    "e: ${testFile}:142:13 Conflicting overloads:".toString(),
    "e: ${testFile}:164:13 Conflicting overloads:".toString(),
    "... and 2 more errors",
], failure15827.summary)
check("15827 file is listed once", failure15827.files == [testFile], failure15827.files)

def noKotlinError = common.parseBuildFailure("""
> Task :app:uploadCrashlyticsMappingFileGmsRelease FAILED

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:uploadCrashlyticsMappingFileGmsRelease'.
> Host name may not be null

* Try:
> Run with --stacktrace option to get the stack trace.
""", 5)
check("summary falls back to What went wrong", noKotlinError.summary == [
    "Failed task: :app:uploadCrashlyticsMappingFileGmsRelease",
    "Host name may not be null",
], noKotlinError.summary)
check("no Kotlin error gives no files", noKotlinError.files == [], noKotlinError.files)

def errorWithoutFile = common.parseBuildFailure("e: java.lang.OutOfMemoryError: Java heap space", 5)
check("error without a file is in the summary", errorWithoutFile.summary == ["e: java.lang.OutOfMemoryError: Java heap space"], errorWithoutFile.summary)
check("error without a file gives no files", errorWithoutFile.files == [], errorWithoutFile.files)

def unsafePath = common.parseBuildFailure("e: ${workspace}/app/a'\$(id).kt:1:1 boom", 5)
check("path with shell characters is not passed to git", unsafePath.files == [], unsafePath.files)

check("Slack control characters are escaped",
    common.slackEscape("List<Uri!> & Map<K, V>") == "List&lt;Uri!&gt; &amp; Map&lt;K, V&gt;",
    common.slackEscape("List<Uri!> & Map<K, V>"))

check("empty log gives nothing", common.parseBuildFailure("", 5) == [summary: [], files: []])
check("null log gives nothing", common.parseBuildFailure(null, 5) == [summary: [], files: []])

if (failed > 0) {
    println "${failed} check(s) failed"
    System.exit(1)
}
println "all checks passed"
