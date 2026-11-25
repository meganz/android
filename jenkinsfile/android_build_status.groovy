@Library('jenkins-android-shared-lib') _

BUILD_START_TIME = System.currentTimeMillis()


BUILD_STEP = ""

GMS_APK_BUILD_LOG = "gms_build.log"

LINT_REPORT_FOLDER = "lint_reports"
LINT_REPORT_ARCHIVE = "lint_reports.zip"
LINT_REPORT_SUMMARY_MAP = [:]
// What the lint table covers, so a narrowed run does not read as a clean full one.
LINT_SCOPE_NOTE = ""

// Per-stage timing for build-stats collection. STAGE_START_MS is the time when the stage started
// its work: after it acquired its agent and checked out the repository. Keyed by stage:
// 'build_apk', 'unit_test', 'lint', 'weblate_gate', 'code_review'.
// STAGE_DURATIONS_MS uses the same keys with an '_ms' suffix, e.g. 'build_apk_ms'.
STAGE_START_MS = [:]
STAGE_DURATIONS_MS = [:]

// Per-stage agent name, keyed like STAGE_START_MS.
STAGE_NODE_NAMES = [:]

// The commit that the stages checked out. The pipeline has no top-level agent, so env.GIT_COMMIT
// is set only inside a stage, and the pipeline post block reads this value instead.
BUILT_COMMIT = null

// Execution limit of one stage. Successful Unit Test runs took up to 51 min in Oct and Nov 2026.
// The pipeline timeout also covers the time that stages wait for agents, so it must be longer.
STAGE_TIMEOUT_MINUTES = 60

// Limit for the agent of the post block of an aborted build. disableConcurrentBuilds holds the
// newer build in the queue until the aborted build ends, so the aborted build must not wait long
// for an agent only to upload its stats.
ABORTED_POST_AGENT_TIMEOUT_MINUTES = 2

MERGE_REQUEST_FILE_CHANGES_MESSAGE = ""
COVERAGE_SUMMARY = ""

// Set on the Build APK agent: gms_build.log exists on no other workspace.
BUILD_WARNINGS = "None"

// key is module name, value is the link of the unit test html report uploaded to GitLab
UNIT_TEST_RESULT_LINK_MAP = [:]

JSON_LINT_REPORT_LINK = ""

NODE_LABELS = 'mac-jenkins-slave-android'

// Short, off-critical-path stages. The OR keeps them schedulable when the Intel agent is offline.
LIGHT_NODE_LABELS = 'mac-jenkins-slave-android || mac-intel'

JAVA_HOME_DIR = "/opt/buildtools/zulu25.36.205-ca-jdk25.0.4.1-macosx/Contents/Home"

// Tools that every stage needs on PATH. They are added with withEnv on the stage agent. The
// pipeline has no top-level agent, so a pipeline-level PATH would be set before any stage has an
// agent, and its "$PATH" part would not be the PATH of the agent.
CI_TOOLS_PATH = "/opt/buildtools/android-sdk/cmake/3.22.1/bin:/Applications/MEGAcmd.app/Contents/MacOS:${JAVA_HOME_DIR}/bin:/opt/brew/bin:/opt/brew/opt/gnu-sed/libexec/gnubin:/opt/brew/opt/gnu-tar/libexec/gnubin:/opt/buildtools/android-sdk/platform-tools:/opt/buildtools/android-sdk/build-tools/30.0.3"

// Daemon is reused across a stage's Gradle invocations and is stopped by the idle timeout below
// (180 s) after the stage ends. Each agent has one executor, so no other stage runs on the agent at the same time.
GRADLE_CI = "./gradlew --no-watch-fs -Dorg.gradle.daemon.idletimeout=180000"

/**
 * Folder to contain build outputs, including APK, AAG and symbol files
 */
ARCHIVE_FOLDER = "archive"

CODE_REVIEW_CMD = "code_review"
CODE_REVIEW_OUTPUT_FILE = "code_review_report.md"
CODE_REVIEW_SUMMARY_FILE = "code_review_summary.md"
CODE_REVIEW_ERROR_REPORT_FILE = "code_review_error_report.txt"

WEBLATE_GATE_REPORT_FILE = "weblate_gate_report.txt"
SUBMODULE_GUARD_LOG_FILE = "submodule_guard.log"

WEBLATE_CHECK_CMD = "weblate_check"
/**
 * Shadow-mode record of what affected-module detection would have selected for this build.
 * Observational only — see recordAffectedModuleShadowReport.
 */
AFFECTED_MODULES_SHADOW_REPORT_FILE = "affected_modules_shadow.json"

/**
 * common.groovy file with common methods. Each stage loads it on its own agent. It is a binding
 * variable, not a local one, so that the methods of this script can set and read it.
 */
common = null

pipeline {
    // Each stage acquires its own agent and releases it when the stage ends. A build never holds
    // an executor while it waits for another one, so builds cannot block each other.
    agent none
    options {
        // Stop the build early in case of compile or test failures
        skipStagesAfterUnstable()
        buildDiscarder(logRotator(numToKeepStr: '3', artifactNumToKeepStr: '1'))
        // Includes the time that stages and the post block wait for agents. Each stage also has
        // STAGE_TIMEOUT_MINUTES.
        timeout(time: 3, unit: 'HOURS')
        gitLabConnection('GitLabConnection')
        // A newer push makes the running build's result irrelevant; free its agents.
        disableConcurrentBuilds(abortPrevious: true)
    }
    environment {

        LC_ALL = "en_US.UTF-8"
        LANG = "en_US.UTF-8"

        GRADLE_CACHE_USER = credentials('GRADLE_CACHE_USER')
        GRADLE_CACHE_TOKEN = credentials('GRADLE_CACHE_TOKEN')

        NDK_ROOT = "/opt/buildtools/android-sdk/ndk/27.1.12297006"
        JAVA_HOME = "${JAVA_HOME_DIR}"
        ANDROID_HOME = "/opt/buildtools/android-sdk"

        // Jenkins build log will be saved in this file.
        CONSOLE_LOG_FILE = "console.txt"

        IS_CI_BUILD = 'true'
    }
    post {
        // Declarative runs `always` for every completion status, including the NOT_BUILT of a
        // build superseded by `abortPrevious` and the UNSTABLE of a build with failing tests.
        always {
            script {
                // No stage ran and the build is not a skipped Draft build: the build was stopped
                // before its first stage acquired an agent. There is nothing to report.
                if (common == null && !shouldSkipBuild()) {
                    println("[build-stats] skipped: no stage ran")
                    return
                }
                String result = currentBuild.currentResult
                if (result == 'ABORTED' || result == 'NOT_BUILT') {
                    // An aborted build only uploads its stats, so it waits for an agent for a short
                    // time only. The timeout also covers the wait in the queue.
                    try {
                        timeout(time: ABORTED_POST_AGENT_TIMEOUT_MINUTES, unit: 'MINUTES') {
                            reportOnLightAgent(result)
                        }
                    } catch (Exception e) {
                        println("[build-stats] skipped: ${e}")
                    }
                } else {
                    reportOnLightAgent(result)
                }
            }
        }
    }
    stages {
        // This pipeline runs no instrumented tests, by decision: every one of them boots a
        // managed device emulator, which no merge request push can afford. The nightly job of
        // android_device_test.groovy runs every module's instrumented tests and accessibility
        // checks instead, and the `device_test` merge request comment runs them on demand.
        // jenkinsfile/device_test_modules_test/parser_test.groovy pins the stage list below.
        stage("Build, Test, Lint and Code Review") {
            when {
                expression { !shouldSkipBuild() }
            }
            failFast true
            parallel {
                stage('Build APK (GMS+QA)') {
                    agent { label NODE_LABELS }
                    when {
                        beforeAgent true
                        expression { !shouldSkipBuild() && !isCodeReviewOnly() && !isWeblateCheckOnly() }
                    }
                    steps {

                        script {
                            runStage('build_apk', 'CI: Build APK (GMS+QA)') {
                                util.useArtifactory() {
                                    sh "set -o pipefail && ${GRADLE_CI} app:assembleGmsDebug app:assembleGmsQa 2>&1 | tee ${GMS_APK_BUILD_LOG}"
                                }

                                util.useGitLab() {
                                    // The GITLAB_OA_* values only arrive with a webhook build; a
                                    // branch-indexing build has none, and interpolating them
                                    // would hand the checks the literal branch 'null'.
                                    String targetBranch = env.GITLAB_OA_TARGET_BRANCH ?: env.CHANGE_TARGET ?: env.gitlabTargetBranch ?: 'develop'
                                    String mrTitle = env.GITLAB_OA_TITLE ?: env.CHANGE_TITLE ?: ''
                                    String htmlOutput = "mr-file-changes.html"
                                    try {
                                        sh "${GRADLE_CI} checkMergeRequestFileChanges --html-output $htmlOutput --current-branch=\"${env.GIT_BRANCH}\" --target-branch=\"${targetBranch}\""
                                    } finally {
                                        MERGE_REQUEST_FILE_CHANGES_MESSAGE = getHtmlReport(htmlOutput, "")
                                    }

                                    // Unlike the check above, this one fails the build: an SDK
                                    // submodule pointer moving outside the release flow rolls the
                                    // SDK backwards for everyone, and a warning is what let it
                                    // through last time. It posts its own comment because the
                                    // generic failure message only names this stage, and an APK
                                    // that built fine looks nothing like a pointer move.
                                    int guardStatus = sh(
                                            script: "set -o pipefail && ${GRADLE_CI} checkSubmoduleChanges --current-branch=\"${env.GIT_BRANCH}\" --target-branch=\"${targetBranch}\" --mr-title=\"${mrTitle}\" 2>&1 | tee ${SUBMODULE_GUARD_LOG_FILE}",
                                            returnStatus: true
                                    )
                                    if (guardStatus != 0) {
                                        String guardLog = fileExists(SUBMODULE_GUARD_LOG_FILE) ? readFile(SUBMODULE_GUARD_LOG_FILE) : ""
                                        String reason = common.gradleFailureReason(guardLog)
                                                ?: "The check did not reach a verdict, so the pointers could not be verified. See the build log."
                                        common.sendToMR(":x: **SDK submodule pointer check failed**\n\n```\n${reason}\n```")
                                        util.failPipeline("SDK submodule pointer check failed:\n${reason}")
                                    }
                                }
                            }
                        }
                    }
                    post {
                        always {
                            script {
                                recordStageDuration('build_apk')
                                try {
                                    BUILD_WARNINGS = getBuildWarnings()
                                } catch (Exception e) {
                                    println("[build-warnings] skipped: ${e}")
                                }
                            }
                        }
                        failure {
                            script {
                                BUILD_STEP = "Build APK (GMS+QA)"
                            }
                        }
                        cleanup {
                            cleanWs(cleanWhenFailure: true)
                        }
                    }
                } //stage('Build APK (GMS+QA)')

                stage('Unit Test and Code Coverage') {
                    agent { label NODE_LABELS }
                    when {
                        beforeAgent true
                        expression { !shouldSkipBuild() && !isCodeReviewOnly() && !isWeblateCheckOnly() }
                    }
                    steps {
                        script {
                            runStage('unit_test', 'CI: Unit Test and Code Coverage') {
                                util.useArtifactory() {
                                    def moduleList = common.getUnitTestModuleList()
                                    def failedModules = []

                                    // Detected once, before anything runs: the same result decides
                                    // what the stage executes and what the report records, so the
                                    // two can never disagree about which build this was. Neither
                                    // call throws, so no fault in choosing the modules can reach
                                    // this stage as a test failure.
                                    Map selection = common.affectedSelection(moduleList, common.getAffectedModules(
                                            env.CHANGE_BRANCH ?: env.gitlabSourceBranch ?: env.GIT_BRANCH,
                                            env.GITLAB_OA_TARGET_BRANCH ?: env.CHANGE_TARGET ?: env.gitlabTargetBranch ?: 'develop',
                                            env.GIT_COMMIT
                                    ))
                                    Map detection = selection.detection
                                    List<String> modulesToRun = selection.modules

                                    try {
                                        if (detection.available) {
                                            sh "${GRADLE_CI} runAffectedUnitTestsWithCoverage -PaffectedModules=\"${modulesToRun.join(",")}\""
                                        } else {
                                            // No usable detector result means the blast radius is
                                            // unknown, which can only ever mean everything.
                                            println("AFFECTED-MODULES: ${detection.reason} - running the full suite")
                                            sh "${GRADLE_CI} runAllUnitTestsWithCoverage"
                                        }
                                    } finally {

                                        failedModules = detectFailedTestModules(modulesToRun)

                                        recordAffectedModuleShadowReport(moduleList, modulesToRun, failedModules, detection)

                                        if (!failedModules.isEmpty()) {
                                            for (int i = 0; i < failedModules.size(); i++) {
                                                String module = failedModules[i]
                                                UNIT_TEST_RESULT_LINK_MAP.put(
                                                        module,
                                                        unitTestArchiveLink("${module}/build/unittest/html", "unit_test_result_${module.replace('/', '_')}.zip")
                                                )
                                            }
                                        }
                                    }

                                    // collectCoverage rejects an empty --modules value, so an MR
                                    // that affects no module with coverage must skip the task.
                                    List<String> coverageModules = common.getCoverageModuleList(modulesToRun)
                                    if (coverageModules.isEmpty()) {
                                        COVERAGE_SUMMARY = "No affected module has coverage, so coverage was not collected."
                                    } else {
                                        String htmlOutput = "coverage.html"
                                        sh "${GRADLE_CI} collectCoverage --modules \"${coverageModules.join(",")}\" --html-output ${htmlOutput}"
                                        COVERAGE_SUMMARY = getHtmlReport(htmlOutput, "No coverage report found")
                                    }
                                }
                            }
                        }
                    }
                    post {
                        always {
                            script {
                                recordStageDuration('unit_test')
                            }
                        }
                        failure {
                            script {
                                BUILD_STEP = "Unit Test and Code Coverage"
                            }
                        }
                        cleanup {
                            cleanWs(cleanWhenFailure: true)
                        }
                    }
                } //stage('Unit Test and Code Coverage')

                stage('Lint Check') {
                    agent { label NODE_LABELS }
                    when {
                        beforeAgent true
                        expression { !shouldSkipBuild() && !isCodeReviewOnly() && !isWeblateCheckOnly() }
                    }
                    steps {
                        script {
                            runStage('lint', 'CI: Lint Check') {
                                def lintModules = common.getLintModuleList()
                                Map lintSelection = common.affectedSelection(
                                        lintModules, common.getAffectedModules(
                                        env.CHANGE_BRANCH ?: env.gitlabSourceBranch ?: env.GIT_BRANCH,
                                        env.GITLAB_OA_TARGET_BRANCH ?: env.CHANGE_TARGET ?: env.gitlabTargetBranch ?: 'develop',
                                        env.GIT_COMMIT
                                ))
                                List<String> modulesToLint = lintSelection.modules

                                // generateLintReport rejects an empty --modules value and zip
                                // fails on an empty folder, so an MR that affects no module must
                                // skip lint and its report. The selection can only be empty when
                                // the detector result is available.
                                if (modulesToLint.isEmpty()) {
                                    println("AFFECTED-MODULES: no module affected - lint skipped")
                                    reportLintScope(lintModules, modulesToLint, lintSelection.detection)
                                    return
                                }

                                util.useArtifactory() {
                                    sh "mv custom_lint.xml lint.xml"
                                    if (lintSelection.detection.available) {
                                        sh "${GRADLE_CI} runAffectedLint -PaffectedModules=\"${modulesToLint.join(",")}\""
                                    } else {
                                        // No usable detector result means the blast radius is
                                        // unknown, which can only ever mean every module.
                                        println("AFFECTED-MODULES: ${lintSelection.detection.reason} - linting everything")
                                        sh "${GRADLE_CI} lint"
                                    }
                                }

                                reportLintScope(lintModules, modulesToLint, lintSelection.detection)

                                // Only modules that ran may be summarised. generateLintSummary
                                // records a module with no results as zero fatal errors, so passing
                                // a module that never ran would report it as clean.
                                def totalFatalLintErrors = generateLintSummary(modulesToLint)
                                archiveLintReports(modulesToLint)

                                this.JSON_LINT_REPORT_LINK = common.uploadFileToArtifactory(LINT_REPORT_ARCHIVE)

                                if (totalFatalLintErrors > 0) {
                                    util.failPipeline("!!!!!!!! There are ${totalFatalLintErrors} fatal lint errors. Build is failing.")
                                }
                            }
                        }
                    }
                    post {
                        always {
                            script {
                                recordStageDuration('lint')
                            }
                        }
                        failure {
                            script {
                                BUILD_STEP = "Lint Check"
                            }
                        }
                        cleanup {
                            cleanWs(cleanWhenFailure: true)
                        }
                    }
                }  //stage('Lint Check')

                stage('Weblate Strings Check') {
                    agent { label LIGHT_NODE_LABELS }
                    when {
                        beforeAgent true
                        expression { isWeblateCheckOnly() || (!shouldSkipBuild() && !isCodeReviewOnly()) }
                    }
                    steps {
                        script {
                            runStage('weblate_gate', 'CI: Weblate Strings Check') {
                                def sourceBranch = env.CHANGE_BRANCH ?: env.gitlabSourceBranch ?: env.GIT_BRANCH
                                def targetBranch = env.GITLAB_OA_TARGET_BRANCH ?: env.CHANGE_TARGET ?: env.gitlabTargetBranch ?: 'develop'
                                util.useGitLab() {
                                    withCredentials([string(credentialsId: 'WEBLATE_TOKEN', variable: 'WEBLATE_TOKEN')]) {
                                        def gateStatus = sh(
                                                script: "WEBLATE_GATE_FETCH=1 bash tools/weblate/weblate_gate.sh '${sourceBranch}' 'origin/${targetBranch}' > ${WEBLATE_GATE_REPORT_FILE} 2>&1",
                                                returnStatus: true
                                        )
                                        String gateReport = fileExists(WEBLATE_GATE_REPORT_FILE) ? readFile(WEBLATE_GATE_REPORT_FILE).trim() : 'no report produced'
                                        echo "Weblate gate exit ${gateStatus}:\n${gateReport}"
                                        String htmlReport = gateReport.replaceAll('\n', '<br/>')
                                        if (gateStatus == 1) {
                                            common.sendToMR(":x: **Weblate Strings Check failed**<br/>${htmlReport}")
                                            util.failPipeline("Weblate strings check failed:\n${gateReport}")
                                        } else if (gateStatus == 3) {
                                            common.sendToMR(":information_source: **Weblate Strings Check**<br/>${htmlReport}")
                                        } else if (gateStatus != 0) {
                                            // fail-open: verification problems must not block unrelated MRs
                                            common.sendToMR(":warning: **Weblate Strings Check could not verify this MR** — please check manually.<br/>${htmlReport}")
                                        } else if (isWeblateCheckOnly()) {
                                            // manually triggered runs always get explicit feedback
                                            common.sendToMR(":white_check_mark: **Weblate Strings Check passed**<br/>${htmlReport}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    post {
                        always {
                            script {
                                recordStageDuration('weblate_gate')
                            }
                        }
                        failure {
                            script {
                                BUILD_STEP = "Weblate Strings Check"
                            }
                        }
                        cleanup {
                            cleanWs(cleanWhenFailure: true)
                        }
                    }
                } //stage('Weblate Strings Check')

                stage('Code Review') {
                    agent { label LIGHT_NODE_LABELS }
                    when {
                        beforeAgent true
                        expression { shouldRunCodeReview() }
                    }
                    steps {
                        script {
                            // The review is advisory: its errors are reported to the MR and shown as a
                            // failed GitLab stage, but they must never fail the build itself.
                            try {
                                runStage('code_review', 'CI: Code Review') {
                                    def skillFile = common.checkoutProcessSkill('android-code-review')
                                    def targetBranch = env.GITLAB_OA_TARGET_BRANCH ?: 'develop'

                                    util.useGitLab() {
                                        withCredentials([string(credentialsId: 'ANTHROPIC_API_KEY', variable: 'ANTHROPIC_API_KEY')]) {
                                            sh "${GRADLE_CI} codeReview --skill '${skillFile}' --output '${CODE_REVIEW_OUTPUT_FILE}' --target-branch '${targetBranch}' --summary '${CODE_REVIEW_SUMMARY_FILE}' --error-report '${CODE_REVIEW_ERROR_REPORT_FILE}'"
                                            def summary = "Code Review Report"
                                            if (fileExists(CODE_REVIEW_SUMMARY_FILE)) {
                                                summary = readFile(CODE_REVIEW_SUMMARY_FILE).trim()
                                            }
                                            common.sendFileToMRComment(CODE_REVIEW_OUTPUT_FILE, summary)
                                        }
                                    }
                                }
                            } catch (Exception e) {
                                String errorMessage = e.message ?: 'Unknown error'
                                try {
                                    if (fileExists(CODE_REVIEW_ERROR_REPORT_FILE)) {
                                        errorMessage = readFile(CODE_REVIEW_ERROR_REPORT_FILE).trim()
                                    }
                                } catch (ignored) {
                                }

                                common.downloadJenkinsConsoleLog(CONSOLE_LOG_FILE)
                                String mrNumber = common.getMrNumber()
                                String folder = "android-build/MR-${mrNumber}"
                                String jenkinsLog = common.uploadFileToArtifactory(folder, CONSOLE_LOG_FILE)

                                String failMsg = ":x: **Code Review Failed** (Build: ${env.BUILD_NUMBER})<br/>" +
                                        "Error: ${errorMessage}<br/>" +
                                        "Please check the [build log](${jenkinsLog}) for details."

                                common.sendToMR(failMsg)
                            }
                        }
                    }
                    post {
                        always {
                            script {
                                recordStageDuration('code_review')
                            }
                            archiveArtifacts artifacts: "${CODE_REVIEW_OUTPUT_FILE},${CODE_REVIEW_SUMMARY_FILE},${CODE_REVIEW_ERROR_REPORT_FILE}", allowEmptyArchive: true
                        }
                        cleanup {
                            cleanWs(cleanWhenFailure: true)
                        }
                    }
                } //stage('Code Review')
            }
        }
    }
}

/**
 * Runs [body] on the agent of the current stage and reports it to GitLab as the status [statusName].
 *
 * The pipeline has no top-level agent, so each stage loads common.groovy on its own agent and adds
 * CI_TOOLS_PATH to the PATH of that agent. The timeout starts after the stage acquired its agent,
 * so it limits only the work of the stage.
 *
 * @param key stage key in STAGE_START_MS and STAGE_NODE_NAMES, e.g. 'build_apk'
 * @param statusName name of the GitLab commit status, e.g. 'CI: Lint Check'
 */
void runStage(String key, String statusName, Closure body) {
    STAGE_START_MS[key] = System.currentTimeMillis()
    STAGE_NODE_NAMES[key] = env.NODE_NAME
    if (BUILT_COMMIT == null) {
        BUILT_COMMIT = env.GIT_COMMIT
    }
    common = load('jenkinsfile/common.groovy')
    withEnv(["PATH+CI_TOOLS=${CI_TOOLS_PATH}"]) {
        timeout(time: STAGE_TIMEOUT_MINUTES, unit: 'MINUTES') {
            common.withStageStatus(statusName, body)
        }
    }
}

/**
 * Records how long the stage [key] ran on its agent. Does nothing if the stage did not start.
 */
void recordStageDuration(String key) {
    def start = STAGE_START_MS[key]
    if (start != null) {
        STAGE_DURATIONS_MS[key + '_ms'] = System.currentTimeMillis() - start
    }
}

/**
 * Runs [reportBuildResult] on a light agent. The pipeline post block calls it after all stages
 * have released their agents, so the build holds no executor while it waits for this one, and the
 * request cannot block other builds.
 */
void reportOnLightAgent(String result) {
    node(LIGHT_NODE_LABELS) {
        withEnv(["PATH+CI_TOOLS=${CI_TOOLS_PATH}"]) {
            try {
                reportBuildResult(result)
            } finally {
                deleteDir()
            }
        }
    }
}

/**
 * Records the build stats and posts the result comment to the merge request. Runs in the pipeline
 * post block, on an agent that it acquired after all stages released their agents.
 *
 * In a skipped Draft build no stage ran, so this method checks out the repository to load
 * common.groovy.
 *
 * @param result currentBuild.currentResult
 */
void reportBuildResult(String result) {
    if (common == null) {
        BUILT_COMMIT = checkout(scm).GIT_COMMIT
        common = load('jenkinsfile/common.groovy')
    }
    if (BUILT_COMMIT != null) {
        env.GIT_COMMIT = BUILT_COMMIT
    }

    // Losing the stats must not change the build result.
    try {
        common.recordBuildStats(
                common.collectBuildStats(
                        firstStageStartMs(),
                        STAGE_DURATIONS_MS,
                        STAGE_NODE_NAMES,
                        result,
                        shouldSkipBuild(),
                        isCodeReviewOnly(),
                        stageQueueWaitsMs()
                )
        )
    } catch (Exception e) {
        println("[build-stats] skipped: ${e}")
    }

    if (result == 'FAILURE') {
        postFailureMessage()
    } else if (result == 'SUCCESS') {
        postSuccessMessage()
    }
}

/**
 * @return the time when the first stage started its work, or BUILD_START_TIME if no stage ran
 */
long firstStageStartMs() {
    Long first = null
    for (def key in STAGE_START_MS.keySet()) {
        long start = STAGE_START_MS[key]
        if (first == null || start < first) {
            first = start
        }
    }
    return first ?: BUILD_START_TIME
}

/**
 * @return per stage, the time in ms from the build start until the stage started its work. This
 * is the wait for the agent plus the checkout of the repository.
 */
Map stageQueueWaitsMs() {
    Map waits = [:]
    for (def key in STAGE_START_MS.keySet()) {
        waits[key] = STAGE_START_MS[key] - BUILD_START_TIME
    }
    return waits
}

void postFailureMessage() {
    // download Jenkins console log
    common.downloadJenkinsConsoleLog(CONSOLE_LOG_FILE)

    // upload Jenkins console log
    String mrNumber = common.getMrNumber()
    String folder = "android-build/MR-${mrNumber}"
    String jenkinsLog = common.uploadFileToArtifactory(folder, CONSOLE_LOG_FILE)

    // upload unit test reports for failed modules only, wrapped in a collapsible details tag
    String unitTestResult = ""
    if (!UNIT_TEST_RESULT_LINK_MAP.isEmpty()) {
        unitTestResult += "<details><summary><b>Failed Unit Test Results</b></summary>"

        boolean first = true
        for (def module in UNIT_TEST_RESULT_LINK_MAP.keySet()) {
            String result = UNIT_TEST_RESULT_LINK_MAP[module]
            if (first) {
                unitTestResult += "$module Unit Test: [$module test report](${result})"
                first = false
            } else {
                unitTestResult += "<br>$module Unit Test: [$module test report](${result})"
            }
        }

        unitTestResult += "</details>"
    }

    // Calculate build duration
    String duration = getBuildDurationStr()

    String lintSummaryMessage = ""
    if (BUILD_STEP == "Lint Check" && !LINT_REPORT_SUMMARY_MAP.isEmpty()) {
        lintSummaryMessage = "\n\n" + buildLintSummaryTable(JSON_LINT_REPORT_LINK, LINT_REPORT_SUMMARY_MAP)
    }

    def failureMessage = ":x: Build Failed(Build: ${env.BUILD_NUMBER}) (Duration: ${duration})" +
            "<br/>Failure Stage: ${BUILD_STEP}" +
            "<br/>Last Commit Message: ${getLastCommitMessage()}" +
            "Last Commit ID: ${env.GIT_COMMIT}" +
            "<br/>Build Log: [${env.CONSOLE_LOG_FILE}](${jenkinsLog})" +
            unitTestResult +
            lintSummaryMessage
    common.sendToMR(failureMessage)
}

void postSuccessMessage() {
    // Weblate-only runs skip the generic message: the stage posts its own result comment
    if (!common.hasGitLabMergeRequest() || isWeblateCheckOnly()) {
        return
    }
    // If CI build is skipped due to Draft status, send a comment to MR
    if (shouldSkipBuild()) {
        def skipMessage = ":raising_hand: Android CI Pipeline Build Skipped! <BR/> " +
                "Newly triggered builds will resume after you have removed <b>Draft:</b> or " +
                "<b>WIP:</b> from the beginning of MR title."
        common.sendToMR(skipMessage)
        return
    }

    String coverageMessage = buildLintSummaryTable(JSON_LINT_REPORT_LINK, LINT_REPORT_SUMMARY_MAP) + "\n\n" +
            COVERAGE_SUMMARY

    String duration = getBuildDurationStr()
    String buildMessage = ":white_check_mark: Build Succeeded!(Build: ${env.BUILD_NUMBER}) (Duration: ${duration})\n\n" +
            "**Last Commit:** (${env.GIT_COMMIT})" + getLastCommitMessage() +
            "\n\n**Build Warnings:**\n" + BUILD_WARNINGS + "\n\n"

    // Create the String to be posted as a comment in Gitlab
    String mergeRequestMessage
    if (!MERGE_REQUEST_FILE_CHANGES_MESSAGE.isBlank()) {
        mergeRequestMessage = buildMessage + MERGE_REQUEST_FILE_CHANGES_MESSAGE + "\n\n" + coverageMessage
    } else {
        mergeRequestMessage = buildMessage + coverageMessage
    }

    common.sendToMR(mergeRequestMessage)
}

/**
 * Returns a Markdown table-formatted String that holds all the Lint Results for available modules
 *
 * @param jsonLintReportLink A String that contains a link to all Lint Results
 * @param lintReportSummaryMap a Map of all Modules with their corresponding Lint Results
 *
 * @return a Markdown table-formatted String
 */
String buildLintSummaryTable(String jsonLintReportLink, Map lintReportSummaryMap) {
    println("Entering buildLintSummaryTable()")

    // Declare the initial value for the Table String
    String tableStr = "| Module | Fatal | Error | Warning | Information | Error Message |\n" +
            "| :---: | :---: | :---: | :---: | :---: | :---: |\n"

    int fatalCount = 0
    int errorCount = 0
    int warningCount = 0
    // Iterate through all the values in LINT_REPORT_SUMMARY_MAP and add a row per module
    // The standard method of iterating a map returns an error when used with a Jenkins pipeline,
    // which is why the map iteration is set up in this manner
    for (def key in lintReportSummaryMap.keySet()) {
        def lintJsonContent = lintReportSummaryMap[key]

        // Add a new row to the table
        tableStr += "| **$key** " +
                "| $lintJsonContent.fatalCount " +
                "| $lintJsonContent.errorCount " +
                "| $lintJsonContent.warningCount " +
                "| $lintJsonContent.informationCount " +
                "| $lintJsonContent.errorMessage |\n"
        fatalCount += lintJsonContent.fatalCount as int
        errorCount += lintJsonContent.errorCount as int
        warningCount += lintJsonContent.warningCount as int
    }

    // Create Summary to be returned after iterating through all modules
    String scopeLine = LINT_SCOPE_NOTE ? "\n_${LINT_SCOPE_NOTE}_\n" : ""
    // A build that linted no module has no report to link and no rows to show.
    String reportLine = jsonLintReportLink ? "\n [lint_report](${jsonLintReportLink}) \n" : ""
    String table = lintReportSummaryMap.isEmpty() ? "" : "\n" + tableStr
    String lintSummary = "<details><summary><b>Lint Summary:</b> Fatal(${fatalCount}) Error(${errorCount}) Warning(${warningCount})</summary>" + reportLine + scopeLine + table + "</details>"

    // Return the final result
    lintSummary
}

String getHtmlReport(String reportPath, String messageOnMissingFile) {
    String htmlReport
    if (fileExists(reportPath)) {
        htmlReport = readFile(reportPath)
    } else {
        htmlReport = messageOnMissingFile
    }
    return htmlReport
}

/**
 * Combines the GMS and QA Build Warnings into one String
 *
 * @return A String that contains some or all Build Warnings combined together.
 * If there are no Build Warnings, return "None".
 */
String getBuildWarnings() {
    println("Entering getBuildWarnings()")
    String result = ""
    if (fileExists(GMS_APK_BUILD_LOG)) {
        String gmsBuildWarnings = sh(script: "grep -a '^w:' ${GMS_APK_BUILD_LOG} | sort -u || true", returnStdout: true).trim()
        println("gmsBuildWarnings = $gmsBuildWarnings")
        if (!gmsBuildWarnings.isEmpty()) {
            result = "<details><summary>:warning: GMS Build Warnings :warning:</summary>" + wrapBuildWarnings(gmsBuildWarnings) + "</details>"
        }
    }

    if (result == "") result = "None"
    println("readBuildWarnings() = ${result}")
    return result
}

static String wrapBuildWarnings(String rawWarning) {
    if (rawWarning == null || rawWarning.isEmpty()) {
        return ""
    } else {
        return rawWarning.split('\n').join("<br/>")
    }
}

/**
 * Executes the `generateLintReport` Gradle task once for all modules and populates
 * LINT_REPORT_SUMMARY_MAP with per-module severity counts parsed from the aggregated JSON.
 *
 * @param moduleList List of module paths (e.g. ["app", "domain", "core:ui"]).
 * @return The total number of fatal lint errors across all modules.
 */
def generateLintSummary(List<String> moduleList) {
    String aggregatedJson = "lint_summary.json"
    sh "${GRADLE_CI} generateLintReport " +
            "--modules \"${moduleList.join(",")}\" " +
            "--target-file ${aggregatedJson}"

    String aggregatedJsonText = readFile(aggregatedJson)
    def rawModules = new groovy.json.JsonSlurperClassic().parseText(aggregatedJsonText).modules
    int totalFatal = 0
    for (int i = 0; i < moduleList.size(); i++) {
        String module = moduleList[i]
        def raw = rawModules[module]
        def perModule = [
                "fatalCount"      : (raw?.fatalCount ?: 0) as int,
                "errorCount"      : (raw?.errorCount ?: 0) as int,
                "warningCount"    : (raw?.warningCount ?: 0) as int,
                "informationCount": (raw?.informationCount ?: 0) as int,
                "errorMessage"    : (raw == null ? "No lint results found" : (raw.errorMessage ?: "None")).toString()
        ]
        totalFatal += perModule.fatalCount
        print("lintSummary($module) = ${perModule}")
        LINT_REPORT_SUMMARY_MAP.put(module, perModule)
    }

    if (totalFatal > 0) {
        println("Detected ${totalFatal} fatal lint error(s) across all modules.")
    }
    return totalFatal
}

/**
 * Archive all HTML lint reports into a zip file.
 */
def archiveLintReports(List<String> moduleList) {
    sh """
        cd ${WORKSPACE}
        rm -frv ${LINT_REPORT_FOLDER}
        mkdir -pv ${LINT_REPORT_FOLDER}
        rm -fv ${LINT_REPORT_ARCHIVE}
    """

    for (int i = 0; i < moduleList.size(); i++) {
        String module = moduleList[i]
        sh("cp -fv ${module}/build/reports/lint*.html ${WORKSPACE}/${LINT_REPORT_FOLDER}/${module.replace('/', '_')}_lint_report.html 2>/dev/null || true")
    }

    sh """
        cd ${WORKSPACE}
        zip -r ${LINT_REPORT_ARCHIVE} ${LINT_REPORT_FOLDER}/*.html
    """
}

/**
 *
 * @param reportPath relative path of the test report folder,
 *                  for example: "app/build/reports" or "domain/build/reports"
 *
 * @param targetFileName target archive file name
 * @return true if test report files are available. Otherwise return false.
 */
def archiveUnitTestReport(String reportPath, String targetFileName) {
    sh("rm -f ${WORKSPACE}/${targetFileName}")
    if (fileExists(WORKSPACE + "/" + reportPath)) {
        sh """
            cd ${WORKSPACE}
            cd ${reportPath}
            zip -r ${targetFileName} * 
            cd ${WORKSPACE}
            cp ${reportPath}/${targetFileName} ${targetFileName}
        """
        return true
    } else {
        return false
    }
}

/**
 * Get the link of the HTML test report.
 *
 * @param reportPath relative path to the HTML format test report
 * @param archiveTargetName file name of the test report zip file
 */
def unitTestArchiveLink(String reportPath, String archiveTargetName) {
    String result
    if (archiveUnitTestReport(reportPath, archiveTargetName)) {
        common = load('jenkinsfile/common.groovy')
        unitTestFileLink = common.uploadFileToArtifactory(archiveTargetName)
        result = "${unitTestFileLink}"
    } else {
        result = "Unit Test report not available, perhaps test code has compilation error. Please check full build log."
    }
    return result
}

/**
 * Says which modules this build linted and how many it left out.
 *
 * The lint table in the merge request lists one row per module that ran. Without this line a
 * narrowed run is indistinguishable from a full one that found nothing in the missing modules,
 * which is the same confusion the unit-test report exists to prevent.
 */
void reportLintScope(List<String> lintModules, List<String> modulesLinted, Map detection) {
    println("========== AFFECTED-MODULE LINT SCOPE ==========")
    if (!detection.available) {
        println("AFFECTED-MODULES: every module linted - ${detection.reason}")
    } else {
        println("AFFECTED-MODULES: mode ${detection.mode}")
        println("AFFECTED-MODULES: linted ${modulesLinted.size()} of ${lintModules.size()} modules")
        LINT_SCOPE_NOTE = "Linted ${modulesLinted.size()} of ${lintModules.size()} modules; " +
                "${lintModules.size() - modulesLinted.size()} not affected by this merge request."
        println("AFFECTED-MODULES: a module that was not selected was not linted, so a fatal error")
        println("AFFECTED-MODULES: in one cannot be seen here. develop lints everything on push.")
    }
    println("===============================================")
}

/**
 * Records what this build verified and what it left out.
 *
 * While the stage ran everything, this compared the detector against reality and the miss list was
 * the point. Now that the stage acts on the detector, a module it did not select does not run, so a
 * failure there cannot be observed here and the miss list is empty by construction rather than by
 * evidence. The net moved rather than disappeared: every push to develop runs the full suite in
 * android_upload.groovy and alerts the team, so a miss surfaces one merge later instead of never.
 *
 * The report still publishes on every build, because what was skipped is exactly what someone will
 * want to know when a develop build breaks.
 *
 * Any failure here is swallowed: it must never fail a build, and it runs inside the unit-test
 * stage's finally block where a throw would mask a real test failure.
 */
def recordAffectedModuleShadowReport(
        List<String> unitTestModules,
        List<String> modulesRun,
        List<String> failedModules,
        Map detection
) {
    List<String> skipped = []
    try {
        common = load('jenkinsfile/common.groovy')
        skipped = common.compareAffectedModules(unitTestModules, modulesRun, []).skipped
    } catch (Exception e) {
        println("AFFECTED-MODULES: could not work out what was skipped: ${e}")
    }

    println("========== AFFECTED-MODULE REPORT ==========")
    if (!detection.available) {
        println("AFFECTED-MODULES: full suite ran - ${detection.reason}")
    } else {
        println("AFFECTED-MODULES: mode ${detection.mode}")
        println("AFFECTED-MODULES: ran ${modulesRun.size()} of ${unitTestModules.size()} unit-test modules")
        println("AFFECTED-MODULES: skipped ${skipped.size()}")
        println("AFFECTED-MODULES: modules that failed: ${failedModules}")
        println("AFFECTED-MODULES: a module that was not selected did not run, so a failure in one")
        println("AFFECTED-MODULES: cannot be seen here. develop runs the full suite on every push.")
    }
    println("============================================")

    try {
        writeFile(
            file: AFFECTED_MODULES_SHADOW_REPORT_FILE,
            text: common.affectedModuleShadowJson(
                env.BUILD_NUMBER, common.getMrNumber(), detection,
                unitTestModules, modulesRun, skipped, failedModules, []
            )
        )
        println("AFFECTED-MODULES: report uploaded to ${common.uploadFileToArtifactory(AFFECTED_MODULES_SHADOW_REPORT_FILE)}")

        if (!detection.available && fileExists(common.AFFECTED_MODULES_DETECTOR_LOG)) {
            println("AFFECTED-MODULES: detector output uploaded to " +
                    "${common.uploadFileToArtifactory(common.AFFECTED_MODULES_DETECTOR_LOG)}")
        }
    } catch (Exception e) {
        println("AFFECTED-MODULES: could not publish the report: ${e}")
    }
}

/**
 * Detects which modules have failed unit tests by checking their test result files.
 *
 * @param moduleList List of all modules that were tested
 * @return List of module names that have failed tests
 */
def detectFailedTestModules(List<String> moduleList) {
    def failedModules = []

    for (int i = 0; i < moduleList.size(); i++) {
        String module = moduleList[i]
        // Check if failure can be found in XML test reports under "build/unittest/junit"
        if (fileExists("${module}/build/unittest/junit")) {
            String failures = sh(
                    script: "grep -irE \"failures=\\\"[1-9][0-9]*\\\"\" ${module}/build/unittest/junit/* 2>/dev/null || true",
                    returnStdout: true
            ).trim()

            if (failures) {
                failedModules.add(module)
                println("Detected failed tests in module: ${module}")
            }
        } else {
            println("No test result files found for module: ${module}")
        }
    }

    println("Failed modules detected: ${failedModules}")
    return new ArrayList<>(failedModules)
}

/**
 * Get the build duration in minutes and seconds.
 *
 * @return A String that contains the build duration in minutes and seconds.
 */
String getBuildDurationStr() {
    long BUILD_END_TIME = System.currentTimeMillis()
    long durationMillis = BUILD_END_TIME - BUILD_START_TIME
    int minutes = (int) (durationMillis / 1000 / 60)
    int seconds = (int) ((int) (durationMillis / 1000) % 60)
    return String.format("%dm %02ds", minutes, seconds)
}

/**
 * Decide whether we should skip the current build. If MR title starts with "Draft:"
 * or "WIP:", then CI pipeline skips all stages in a build. After these 2 tags have
 * been removed from MR title, newly triggered builds will resume to normal.
 *
 * @return true if current stage should be skipped. Otherwise return false.
 */
def shouldSkipBuild() {
    String mrTitle = env.GITLAB_OA_TITLE
    if (mrTitle != null && !mrTitle.isEmpty()) {
        return mrTitle.toLowerCase().startsWith("draft:") ||
                mrTitle.toLowerCase().startsWith("wip:")
    }
    // If title is null, this build is probably triggered by 'jenkins rebuild' comment.
    // In such case, build should not be skipped.
    return false
}

/**
 * Fetch the message of the last commit from environment variable.
 *
 * @return The commit message text if GitLab plugin has sent a valid commit message, which is
 * denoted as a Code Block in Gitlab.
 *
 * Otherwise, return a Bold "N/A" normally when CI build is triggered by MR comment "jenkins rebuild".
 */
String getLastCommitMessage() {
    println("entering getLastCommitMessage()")
    def lastCommitMessage = env.GITLAB_OA_LAST_COMMIT_MESSAGE
    if (lastCommitMessage == null) {
        return '**N/A**'
    } else {
        // use markdown backticks to format commit message into a code block
        return "\n```\n$lastCommitMessage\n```\n".stripIndent().stripMargin()
    }
}

/**
 * Decide whether the Code Review stage should run.
 * - On MR OPEN (initial creation) if not a Draft/WIP.
 * - On-demand via "code_review" comment (NOTE action).
 * Note: does NOT run automatically on subsequent pushes (PUSH action) to keep CI cost low.
 *
 * @return true if code review should run, false otherwise.
 */
def shouldRunCodeReview() {
    // 1. Determine if this is a "Newly Created MR"
    // Condition: It is an MR context (CHANGE_ID exists) and it's the very first build for this MR job.
    // This is the most reliable method because the first build of a Multibranch Pipeline MR job
    // always corresponds to the MR creation event.
    boolean isNewMr = (env.CHANGE_ID != null) && (env.BUILD_NUMBER == "1")

    // 2. Determine if triggered by a "Specific MR Comment"
    // Note: When triggered by a comment, GITLAB_OBJECT_KIND usually changes to "note".
    boolean isCommentTrigger = isCodeReviewOnly()

    // 3. Fallback logic: Use GITLAB_OA_ACTION for auxiliary validation if it exists
    boolean isExplicitOpen = (env.GITLAB_OA_ACTION == "open")

    return isNewMr || isCommentTrigger || isExplicitOpen
}


/**
 * Returns true when the build was triggered solely by the "code_review" comment,
 * meaning all other stages should be skipped.
 */
def isCodeReviewOnly() {
    return env.GITLAB_OBJECT_KIND == "note" &&
            env.GITLAB_COMMENT_TRIGGER != null &&
            env.GITLAB_COMMENT_TRIGGER.trim() == CODE_REVIEW_CMD
}

/**
 * Returns true when the build was triggered solely by the "weblate_check" comment,
 * meaning only the Weblate Strings Check stage should run. Accepts both the
 * GitLab Branch Source (GITLAB_OBJECT_KIND/GITLAB_COMMENT_TRIGGER) and the GitLab
 * plugin webhook (gitlabActionType/gitlabTriggerPhrase) conventions.
 */
def isWeblateCheckOnly() {
    boolean isNote = env.gitlabActionType == "NOTE" || env.GITLAB_OBJECT_KIND == "note"
    String phrase = env.gitlabTriggerPhrase ?: env.GITLAB_COMMENT_TRIGGER
    return isNote && phrase != null && phrase.trim() == WEBLATE_CHECK_CMD
}
