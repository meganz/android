/**
 * This script runs the connected device instrumented tests on a Gradle Managed Device.
 *
 * It runs them for every module that owns `src/androidTest` sources, and the accessibility checks
 * of every module that has them. The modules are listed by the `printDeviceTestModules` Gradle
 * task at the start of the run rather than written down here, so a module that gains instrumented
 * tests is covered without an edit to this file.
 *
 * Two Jenkins jobs share it: the MR job, triggered by the "device_test" MR command, builds the MR
 * source branch; the nightly job builds develop on a schedule. The schedule lives in the nightly
 * job configuration, not here: a `triggers` directive would be registered on both jobs, and the MR
 * job checks out `origin/${gitlabSourceBranch}`, which a timer build cannot resolve.
 *
 * The result is posted to the MR when there is one, and to Slack: a passed run goes to the default
 * channel, a failed run to the default channel and the Android dev team channel. A failed or
 * aborted nightly run also starts NIGHTLY_TRIAGE_JOB, which replies in the thread of the dev team
 * message with an AI triage.
 */

BUILD_STEP = ''

/**
 * Modules whose instrumented tests this pipeline runs, in the order they run.
 *
 * Filled by the List Device Test Modules stage from the `printDeviceTestModules` Gradle task, so
 * a module that gains `src/androidTest` sources joins the run without an edit here. Each entry
 * carries the module's Gradle Managed Device test task, its accessibility check task when it has
 * one, and the folders the run writes into: the JUnit XML results, the HTML report, the
 * additional test output the accessibility checks write their findings to, and the progress
 * folder the build logic writes the stall summary and the emulator logcat to. Everything the
 * pipeline invokes, collects, publishes and reports is derived from this list.
 */
DEVICE_TEST_MODULES = []

/**
 * Modules that own `src/androidTest` sources but have no managed device to run them on, as
 * `printDeviceTestModules` reports them.
 *
 * Reported in the result message rather than ignored. Such a module's instrumented tests run
 * nowhere, which is the failure this pipeline exists to make visible; it is fixed by applying the
 * `mega.android.managed.device` convention plugin to that module.
 */
DEVICE_TEST_MODULES_WITHOUT_DEVICE = []

/**
 * System image used by the managed device. Must match the device definition
 * (apiLevel / systemImageSource / ABI) in
 * build-logic/convention/src/main/kotlin/mega/privacy/android/gradle/ManagedDevices.kt.
 */
DEVICE_TEST_SYSTEM_IMAGE = "system-images;android-36;google_apis;arm64-v8a"

/**
 * Folder the HTML reports and per-test logcat of every module are collected into, one sub folder
 * per module, before being zipped. Modules produce identically named files, so they can only
 * share one zip once each has its own folder.
 */
DEVICE_TEST_REPORT_FOLDER = "device_test_report"

/**
 * Zip of the HTML test reports and the per-test logcat, uploaded to Artifactory so it can be
 * downloaded from the MR or the Slack message.
 */
DEVICE_TEST_REPORT_ZIP = "device_test_report.zip"

/**
 * Download link of the uploaded test report zip; empty when no report was produced.
 */
DEVICE_TEST_REPORT_LINK = ""

/**
 * Artifactory folder of the uploaded console log and test report. MR runs get a MR-<n> sub folder,
 * the other runs a sub folder per job.
 */
ARTIFACTORY_FOLDER = "android_device_test"

/**
 * Job of android_device_test_triage.groovy, started by a failed or aborted nightly run.
 */
NIGHTLY_TRIAGE_JOB = "Android-Device-Test-Nightly-Triage"

/**
 * common.groovy file with common methods
 */
def common

pipeline {
    // Apple Silicon only: on Intel machines (labelled mac-intel) the emulator is too slow to
    // render the app and every UI test times out. cibuild-macmini6 is excluded until its emulator
    // is re-provisioned: there, system_server segfaults in its app-compaction path
    // (CachedAppOptimizer -> compactProcess) around 175 seconds after boot and takes the run with
    // it, which happened on all five runs that landed on that agent.
    agent { label '(mac-jenkins-slave-android || mac-jenkins-slave) && !mac-intel && !cibuild-macmini6' }
    options {
        // Stop the build early in case of compile or test failures
        skipStagesAfterUnstable()
        buildDiscarder(logRotator(numToKeepStr: '10', artifactNumToKeepStr: '1'))
        // The run covers every module that owns instrumented tests, and each module boots its own
        // managed device emulator. `:app` alone has taken close to an hour, and the weekly
        // accessibility job gives `:a11y-test` an hour of its own, so two hours no longer leaves
        // room for the rest. The timeout aborts rather than fails, which is the one outcome that
        // reports least, so it is set well above the expected run instead of close to it.
        timeout(time: 3, unit: 'HOURS')
        gitLabConnection('GitLabConnection')
    }
    environment {

        ARTIFACTORY_USER = credentials('ARTIFACTORY_USER')
        ARTIFACTORY_ACCESS_TOKEN = credentials('ARTIFACTORY_ACCESS_TOKEN')
        GRADLE_CACHE_USER = credentials('GRADLE_CACHE_USER')
        GRADLE_CACHE_TOKEN = credentials('GRADLE_CACHE_TOKEN')
        SLACK_CHANNEL_ANDROID_DEV_TEAM = credentials('SLACK_CHANNEL_ANDROID_DEV_TEAM')
        LC_ALL = 'en_US.UTF-8'
        LANG = 'en_US.UTF-8'

        NDK_ROOT = '/opt/buildtools/android-sdk/ndk/27.1.12297006'
        JAVA_HOME = '/opt/buildtools/zulu25.36.205-ca-jdk25.0.4.1-macosx/Contents/Home'
        ANDROID_HOME = '/opt/buildtools/android-sdk'

        PATH = "/opt/buildtools/android-sdk/cmake/3.22.1/bin:/Applications/MEGAcmd.app/Contents/MacOS:${JAVA_HOME}/bin:/opt/brew/bin:/opt/brew/opt/gnu-sed/libexec/gnubin:/opt/brew/opt/gnu-tar/libexec/gnubin:/opt/buildtools/android-sdk/platform-tools:/opt/buildtools/android-sdk/build-tools/30.0.3:/usr/sbin/:$PATH"

        CONSOLE_LOG_FILE = 'console.txt'
    }
    post {
        always {
            script {
                if (common != null) {
                    common.finishStages(currentBuild.currentResult)
                }
            }
        }
        failure {
            script {
                sendDeviceTestFailure("Failed")
            }
        }
        // The pipeline timeout aborts the build instead of failing it, and a run that stops at
        // the timeout is the one that most needs a report.
        aborted {
            script {
                sendDeviceTestFailure("Aborted")
            }
        }
        success {
            script {
                common = load('jenkinsfile/common.groovy')

                if (common.hasGitLabMergeRequest()) {
                    common.sendToMR(deviceTestSuccessMessage("<br/>", false))
                }
                slackSend color: 'good', message: deviceTestSuccessMessage("\n", true)
            }
        }
        cleanup {
            cleanWs(cleanWhenFailure: true)
        }
    }
    stages {
        stage('Load Common Script') {
            steps {
                script {
                    BUILD_STEP = 'Load Common Script'

                    // load the common library script
                    common = load('jenkinsfile/common.groovy')

                    // send command acknowledgement to MR (no-op when there is no MR)
                    common.sendToMR(":runner: Android device test pipeline has started!!!(BuildNumber: ${env.BUILD_NUMBER}))" +
                            "<br/><b>Command</b>: ${env.gitlabTriggerPhrase}"
                    )
                }
            }
        }

        stage('List Device Test Modules') {
            steps {
                script {
                    BUILD_STEP = 'List Device Test Modules'

                    String raw = sh(
                            script: "${common.gradleQueryCmd()} printDeviceTestModules -q",
                            returnStdout: true
                    )
                    Map discovered = common.parseDeviceTestModules(raw)

                    // A marker line this pipeline cannot read is a module it would run nothing
                    // for, and an empty listing is the whole sweep gone. Both fail the build
                    // here, where the cause is still on screen, rather than producing a green
                    // run that tested less than it says.
                    if (discovered.malformed) {
                        error("printDeviceTestModules wrote lines this pipeline cannot read: ${discovered.malformed}")
                    }
                    if (discovered.modules.isEmpty()) {
                        error("printDeviceTestModules listed no module with instrumented tests")
                    }

                    DEVICE_TEST_MODULES = discovered.modules
                    DEVICE_TEST_MODULES_WITHOUT_DEVICE = discovered.withoutDevice
                    println("Device test modules: ${deviceTestModuleNames()}")
                    if (DEVICE_TEST_MODULES_WITHOUT_DEVICE) {
                        println("[WARNING] Instrumented tests that no device runs, in: ${DEVICE_TEST_MODULES_WITHOUT_DEVICE.join(', ')}")
                    }
                }
            }
        }

        stage('Run Instrumented Tests on Managed Device') {
            steps {
                script {
                    BUILD_STEP = 'Run Instrumented Tests on Managed Device'
                    // GitLab commit statuses are named after the MR command; a timer or manual
                    // run has none, and would show up on the develop commit as a "push" status.
                    if (env.gitlabActionType) {
                        common.beginStage(BUILD_STEP)
                    }

                    sh("rm -fv ${CONSOLE_LOG_FILE}")

                    // The SDK dir is owned by the provisioning user and is read-only for the
                    // Jenkins user, so the pipeline must not try to install anything itself.
                    // Verify the managed-device prerequisites instead, and fail with an
                    // actionable provisioning message when this agent is missing them.
                    sh """
                        IMAGE_DIR="${ANDROID_HOME}/\$(echo "${DEVICE_TEST_SYSTEM_IMAGE}" | tr ';' '/')"
                        if [ ! -d "\$IMAGE_DIR" ] || [ ! -d "${ANDROID_HOME}/emulator" ]; then
                            echo "ERROR: agent \$(hostname) is missing the managed-device prerequisites."
                            echo "Ask the SDK owner (the user owning ${ANDROID_HOME}) to provision it:"
                            echo "  yes | ${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager --licenses"
                            echo "  ${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager emulator '${DEVICE_TEST_SYSTEM_IMAGE}'"
                            exit 1
                        fi
                    """

                    // --continue so that a failure in one module still runs and reports the rest
                    sh "./gradlew --no-daemon --continue ${deviceTestGradleTasks()}"
                }
            }
            // collect results even when tests fail, so Jenkins still shows the failure details
            post {
                always {
                    junit(testResults: deviceTestPaths("results", "/**/TEST-*.xml"), allowEmptyResults: true)
                    archiveArtifacts(artifacts: deviceTestPaths("report", "/**"), allowEmptyArchive: true)
                    archiveArtifacts(artifacts: deviceTestPaths("results", "/**/logcat-*.txt"), allowEmptyArchive: true)
                    archiveArtifacts(artifacts: deviceTestPaths("progress", "/stall*.txt"), allowEmptyArchive: true)
                    // The accessibility checks write their findings as JSON through Test Storage,
                    // which the managed device pulls into the additional test output folder.
                    archiveArtifacts(artifacts: deviceTestPaths("additionalOutput", "/**"), allowEmptyArchive: true)
                    script {
                        try {
                            stageDeviceTestReport()
                            if (fileExists(DEVICE_TEST_REPORT_FOLDER)) {
                                sh "cd ${WORKSPACE}/${DEVICE_TEST_REPORT_FOLDER} && zip -qr ${WORKSPACE}/${DEVICE_TEST_REPORT_ZIP} ."
                                DEVICE_TEST_REPORT_LINK = common.uploadFileToArtifactory(artifactoryFolder(common), DEVICE_TEST_REPORT_ZIP)
                            }
                        } catch (Exception e) {
                            println("[WARNING] Failed to upload the device test report: ${e.message}")
                        }
                    }
                }
            }
        }
    }
}

/**
 * The task arguments of the test run: every module's managed device task, each followed by its
 * own `--rerun` so that Gradle executes it instead of considering a previous run up to date,
 * then the accessibility check task of every module that has one.
 *
 * `accessibilityCheck` is a lifecycle task that depends on the module's managed device task, so
 * `--rerun` on it would force only the empty lifecycle task and leave the test task up to date.
 * It is therefore asked for in addition to that task rather than instead of it. It costs no extra
 * run time, because the test task it depends on is already in the graph.
 */
private String deviceTestGradleTasks() {
    String tasks = ""
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        tasks += " ${DEVICE_TEST_MODULES[i].task} --rerun"
    }
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        String a11yTask = DEVICE_TEST_MODULES[i].a11yTask
        if (a11yTask) {
            tasks += " ${a11yTask}"
        }
    }
    return tasks.trim()
}

/**
 * Names of the modules the run covers, for the console line of the listing stage.
 */
private String deviceTestModuleNames() {
    List<String> names = []
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        names.add(DEVICE_TEST_MODULES[i].name)
    }
    return names.join(", ")
}

/**
 * One comma separated Ant pattern per module, for the steps that take a single pattern string.
 *
 * @param folder the module entry key of the folder to build the patterns from ("results",
 *               "report", "additionalOutput" or "progress")
 * @param suffix appended to each module's folder to form that module's pattern
 */
private String deviceTestPaths(String folder, String suffix) {
    List<String> patterns = []
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        patterns.add("${DEVICE_TEST_MODULES[i][folder]}${suffix}")
    }
    return patterns.join(",")
}

/**
 * Artifactory folder for this build's uploads: a MR-<n> sub folder for MR-triggered builds, a
 * per-job sub folder for scheduled / manual runs, whose build numbers would otherwise collide
 * between the jobs sharing this script.
 *
 * @param common the loaded common.groovy script
 */
private String artifactoryFolder(common) {
    return common.hasGitLabMergeRequest()
            ? "${ARTIFACTORY_FOLDER}/MR-${common.getMrNumber()}"
            : "${ARTIFACTORY_FOLDER}/${env.JOB_BASE_NAME}"
}

/**
 * Who started the build: the MR commenter (prefixed with @ so that GitLab auto links it), or the
 * Jenkins build cause (e.g. "Started by timer") when there is no GitLab event.
 */
private String triggerAuthor() {
    if (env.gitlabCommentAuthor) {
        return "@${env.gitlabCommentAuthor}"
    }
    def causes = currentBuild.getBuildCauses()
    return causes ? causes[0].shortDescription : "Jenkins"
}

/**
 * Branch lines of the report: target and source branch for a MR build, the checked out branch
 * for a timer / manual run.
 *
 * @param lineBreak the line break used between the lines
 */
private String branchLines(String lineBreak) {
    if (env.gitlabSourceBranch) {
        return "${lineBreak}Target Branch:\t${env.gitlabTargetBranch}" +
                "${lineBreak}Source Branch:\t${env.gitlabSourceBranch}"
    }
    return "${lineBreak}Branch:\t${env.GIT_BRANCH}"
}

/**
 * Upload the console log, then send the failure message to the GitLab MR and to Slack.
 *
 * @param outcome the build result shown in the message title, e.g. "Failed" or "Aborted"
 */
private void sendDeviceTestFailure(String outcome) {
    common = load('jenkinsfile/common.groovy')

    common.downloadJenkinsConsoleLog(CONSOLE_LOG_FILE)
    String jenkinsLog = common.uploadFileToArtifactory(artifactoryFolder(common), CONSOLE_LOG_FILE)

    if (common.hasGitLabMergeRequest()) {
        common.sendToMR(deviceTestFailureMessage(outcome, "<br/>", jenkinsLog, false))
    }
    String slackMessage = deviceTestFailureMessage(outcome, "\n", jenkinsLog, true)
    slackSend color: 'danger', message: slackMessage
    def devTeamMessage = slackSend channel: env.SLACK_CHANNEL_ANDROID_DEV_TEAM, color: 'danger', message: slackMessage

    if (isNightlyRun(common)) {
        startNightlyTriage(devTeamMessage)
    }
}

/**
 * True for the nightly run: develop without a GitLab MR. The MR job always has a MR, so it never
 * starts the triage.
 *
 * @param common the loaded common.groovy script
 */
private boolean isNightlyRun(common) {
    return !common.hasGitLabMergeRequest() && (env.GIT_BRANCH == "develop" || env.GIT_BRANCH == "origin/develop")
}

/**
 * Start NIGHTLY_TRIAGE_JOB without waiting for it, so that the triage cannot change the result or
 * the duration of this build. A failure to start it is only logged, because the failure message
 * is already posted.
 *
 * @param slackResponse the response of the dev team `slackSend`. Its `threadId` lets the triage
 *                      reply in the thread of that message; it is null when the Slack plugin does
 *                      not use a bot user token, and the triage then posts to the channel.
 */
private void startNightlyTriage(slackResponse) {
    try {
        String thread = slackResponse?.threadId ?: ""
        if (!thread) {
            println("[WARNING] Slack returned no threadId, so the triage posts to the channel instead of the thread")
        }
        build(
                job: NIGHTLY_TRIAGE_JOB,
                wait: false,
                propagate: false,
                parameters: [
                        string(name: "NIGHTLY_BUILD", value: env.BUILD_NUMBER),
                        string(name: "SLACK_THREAD", value: thread),
                ],
        )
    } catch (Exception e) {
        println("[WARNING] Failed to start ${NIGHTLY_TRIAGE_JOB}: ${e.message}")
    }
}

/**
 * Compose the device test failure message to be sent to the GitLab MR or Slack.
 *
 * @param outcome the build result shown in the message title, e.g. "Failed" or "Aborted"
 * @param lineBreak the line break used between the lines. GitLab accepts HTML "<br/>", and Slack accepts "\n"
 * @param logFile the uploaded Jenkins console log URL
 * @param slackFormat true to format links for Slack, false for GitLab Markdown
 * @return failure message
 */
private String deviceTestFailureMessage(String outcome, String lineBreak, String logFile, boolean slackFormat) {
    return ":x: Android Device Test ${outcome}!(BuildNumber: ${env.BUILD_NUMBER}, Node: ${env.NODE_NAME})" +
            "${lineBreak}Test Summary:${deviceTestSummaryLines(lineBreak)}" +
            "${lineBreak}Total Time:\t${buildDuration()}" +
            branchLines(lineBreak) +
            "${lineBreak}Author:\t${triggerAuthor()}" +
            "${lineBreak}Commit:\t${env.GIT_COMMIT}" +
            deviceTestReportLine(lineBreak, slackFormat) +
            "${lineBreak}Build Log: ${formatLink(CONSOLE_LOG_FILE, logFile, slackFormat)}"
}

/**
 * Compose the device test success message to be sent to the GitLab MR or Slack.
 *
 * @param lineBreak the line break used between the lines. GitLab accepts HTML "<br/>", and Slack accepts "\n"
 * @param slackFormat true to format links for Slack, false for GitLab Markdown
 * @return success message
 */
private String deviceTestSuccessMessage(String lineBreak, boolean slackFormat) {
    return ":white_check_mark: Android Device Test Passed!(BuildNumber: ${env.BUILD_NUMBER}, Node: ${env.NODE_NAME})" +
            "${lineBreak}Test Summary:${deviceTestSummaryLines(lineBreak)}" +
            "${lineBreak}Total Time:\t${buildDuration()}" +
            branchLines(lineBreak) +
            "${lineBreak}Author:\t${triggerAuthor()}" +
            "${lineBreak}Commit:\t${env.GIT_COMMIT}" +
            deviceTestReportLine(lineBreak, slackFormat)
}

/**
 * Format a link for the target destination: Slack uses <url|label>, GitLab uses Markdown.
 */
private String formatLink(String label, String url, boolean slackFormat) {
    return slackFormat ? "<${url}|${label}>" : "[${label}](${url})"
}

/**
 * Total time of the pipeline so far, e.g. "12 min 34 sec". Called from the post section, so it
 * covers every stage from checkout to the test run; the build is still running there, hence the
 * "and counting" suffix to strip.
 */
private String buildDuration() {
    return currentBuild.durationString.replace(' and counting', '')
}

/**
 * Download link line for the uploaded test report zip, or empty when no report was uploaded
 * (e.g. the build failed before the tests produced one).
 */
private String deviceTestReportLine(String lineBreak, boolean slackFormat) {
    if (!DEVICE_TEST_REPORT_LINK) {
        return ""
    }
    return "${lineBreak}Test Report: ${formatLink(DEVICE_TEST_REPORT_ZIP, DEVICE_TEST_REPORT_LINK, slackFormat)}"
}

/**
 * One indented summary line per module, so that a failure is attributed to the module it came
 * from and a module whose run never produced results is visible rather than silently missing.
 *
 * A module whose run stalled gets a second line with the stall summary. The JUnit results count
 * only the tests that ran, so without it a stalled run shows as a run with no failures.
 *
 * @param lineBreak the line break used between the lines
 */
private String deviceTestSummaryLines(String lineBreak) {
    if (DEVICE_TEST_MODULES.isEmpty()) {
        return "${lineBreak}\t:warning: the run never listed the modules to test"
    }
    String lines = ""
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        def module = DEVICE_TEST_MODULES[i]
        String accessibility = module.a11yTask ? " (incl. accessibility checks)" : ""
        lines += "${lineBreak}\t${module.name}${accessibility}:\t${readDeviceTestSummary(module.results)}"
        String stallFile = "${module.progress}/stall.txt"
        if (fileExists(stallFile)) {
            lines += "${lineBreak}\t\t:warning: Run ${readFile(stallFile).trim()}"
        }
    }
    if (DEVICE_TEST_MODULES_WITHOUT_DEVICE) {
        lines += "${lineBreak}\t:warning: no managed device, so not run:\t" +
                DEVICE_TEST_MODULES_WITHOUT_DEVICE.join(", ")
    }
    return lines
}

/**
 * Read the executed/failed/skipped test counts from one module's managed device JUnit XML results.
 *
 * The files are searched for rather than globbed at a fixed depth: a module with product flavours
 * writes one level deeper than a module without, and the pipeline is given the folder both write
 * below.
 *
 * @param resultsFolder the module's results folder
 * @return summary line, e.g. "3 tests, 0 failures, 0 skipped", or "no test results found"
 */
private String readDeviceTestSummary(String resultsFolder) {
    return sh(
            script: """
                results=""
                if [ -d "${resultsFolder}" ]; then
                    results=\$(find "${resultsFolder}" -name 'TEST-*.xml')
                fi
                if [ -n "\$results" ]; then
                    grep -h '<testsuite ' \$results | \\
                        awk -F'"' '{ for (i = 1; i < NF; i++) {
                                if (\$i ~ /tests=\$/) t += \$(i+1);
                                if (\$i ~ / failures=\$/) f += \$(i+1);
                                if (\$i ~ / errors=\$/) f += \$(i+1);
                                if (\$i ~ /skipped=\$/) s += \$(i+1);
                        } } END { printf "%d tests, %d failures, %d skipped", t, f, s }'
                else
                    echo "no test results found"
                fi
            """,
            returnStdout: true
    ).trim()
}

/**
 * Collect every module's HTML report and per-test logcat into one folder to be zipped, each
 * module under its own sub folder.
 *
 * A crash that kills the instrumentation process explains itself only in logcat; the HTML report
 * records that the run died but not why. The logcat files are staged under the device folder they
 * were produced in, which is the same folder name the HTML of that run sits in, so each one ends
 * up beside its own report. A stalled run also leaves the logcat of the whole emulator, because the
 * stall happens between two tests, which no per-test logcat covers.
 *
 * The accessibility findings of a module that runs them are staged alongside, as the JSON the
 * checks wrote into the additional test output folder. jenkinsfile/a11y_report.py renders the
 * same files into the designer facing report of the weekly accessibility job.
 *
 * Module names carry path separators (`feature/chat/chat`), so each one becomes a folder tree
 * under the staging folder, which keeps the names unambiguous.
 */
private void stageDeviceTestReport() {
    sh("rm -rf ${WORKSPACE}/${DEVICE_TEST_REPORT_FOLDER} ${WORKSPACE}/${DEVICE_TEST_REPORT_ZIP}")
    for (int i = 0; i < DEVICE_TEST_MODULES.size(); i++) {
        def module = DEVICE_TEST_MODULES[i]
        String staged = "${WORKSPACE}/${DEVICE_TEST_REPORT_FOLDER}/${module.name}"
        sh """
            if [ -d "${module.report}" ]; then
                mkdir -p "${staged}"
                cp -R ${module.report}/. "${staged}/"
            else
                echo "No device test report for ${module.name}"
            fi
            if [ -d "${module.results}" ]; then
                find "${module.results}" -name 'logcat-*.txt' | while read -r logcat; do
                    device=\$(basename \$(dirname "\$logcat"))
                    mkdir -p "${staged}/\$device"
                    cp "\$logcat" "${staged}/\$device/"
                done
            fi
            if [ -d "${module.additionalOutput}" ]; then
                mkdir -p "${staged}/additional-output"
                cp -R ${module.additionalOutput}/. "${staged}/additional-output/"
            fi
            if [ -f "${module.progress}/stall-logcat.txt" ]; then
                mkdir -p "${staged}"
                cp "${module.progress}/stall-logcat.txt" "${staged}/"
            fi
        """
    }
}
