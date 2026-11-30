/**
 * This file is a common module that hosts methods that are called by different CI/CD scripts.
 */


import groovy.json.JsonOutput
import groovy.json.JsonSlurperClassic
import groovy.transform.Field

/**
 * Check if this build is triggered by a GitLab Merge Request.
 * @return true if this build is triggered by a GitLab MR. False if this build is triggerd
 * by a plain git push.
 * This method can be used for both CI and CD pipeline.
 */
private boolean hasGitLabMergeRequest() {
    def hasMergeRequestInCD = env.gitlabMergeRequestIid != null && !env.gitlabMergeRequestIid.isEmpty()
    def hasMergeRequestInCI = env.BRANCH_NAME != null && env.BRANCH_NAME.startsWith('MR-')

    return hasMergeRequestInCD || hasMergeRequestInCI
}

/**
 * Get the MergeRequest ID for CI
 * @return MR number if job is triggered in CI. Otherwise return null.
 */
def getMrNumberInCI() {
    def branchName = env.BRANCH_NAME
    if (branchName != null && branchName.startsWith('MR-')) {
        return branchName.replace('MR-', '')
    } else {
        return null
    }
}

/**
 * Get MergeRequest ID for CD
 *
 * @return MR Number if job is triggered in CD. Otherwise return null.
 */
def getMrNumberInCD() {
    return env.gitlabMergeRequestIid
}

/**
 * send message to GitLab MR comment
 *
 * Uses --form-string, not --form: curl reads ';' in a --form value as the start of ';type='
 * and a leading '@' as a file path, which silently truncates or corrupts the comment.
 *
 * @param message message to send
 */
void sendToMR(String message) {
    println("####### Entering common.sendToMR() #######")

    def mrNumber = getMrNumber()
    if (mrNumber != null && !mrNumber.isEmpty()) {
        withCredentials([usernamePassword(credentialsId: 'Gitlab-Access-Token', usernameVariable: 'USERNAME', passwordVariable: 'TOKEN')]) {
            env.MESSAGE_BODY = message
            env.MERGE_REQUEST_URL = "${env.GITLAB_BASE_URL}/api/v4/projects/199/merge_requests/${mrNumber}/notes"
            sh 'curl --request POST --header PRIVATE-TOKEN:$TOKEN --form-string body=\"${MESSAGE_BODY}\" ${MERGE_REQUEST_URL}'
        }
    }
}

/**
 * Send a large markdown file as a GitLab MR comment using a JSON payload.
 * Wraps the content in a collapsible <details> block and uses jq to safely
 * encode the file as JSON. Use this instead of sendToMR() for large content
 * such as code review reports.
 *
 * @param filePath absolute or workspace-relative path to the markdown file to send
 * @param summary the summary of the MR comment
 */
void sendFileToMRComment(String filePath, String summary) {
    println("####### Entering common.sendLargeTextToMR() #######")

    def mrNumber = getMrNumber()
    if (mrNumber != null && !mrNumber.isEmpty()) {
        withCredentials([usernamePassword(credentialsId: 'Gitlab-Access-Token', usernameVariable: 'USERNAME', passwordVariable: 'TOKEN')]) {
            def jsonPayloadFile = "${WORKSPACE}/.mr_comment_payload_${System.currentTimeMillis()}.json"
            env.MR_COMMENT_SOURCE_FILE = filePath
            env.MR_COMMENT_PAYLOAD_FILE = jsonPayloadFile
            env.COMMENT_SUMMARY = summary
            env.MERGE_REQUEST_URL = "${env.GITLAB_BASE_URL}/api/v4/projects/199/merge_requests/${mrNumber}/notes"
            sh '''
                jq -n --rawfile body ${MR_COMMENT_SOURCE_FILE} \
                    --arg summary "${COMMENT_SUMMARY}" \
                    '{"body": ("<details><summary>Code Review Report\n\n" + $summary + "\n\n</summary>" + $body + "</details>")}' \
                    > ${MR_COMMENT_PAYLOAD_FILE}
                curl --request POST \
                     --header "PRIVATE-TOKEN:$TOKEN" \
                     --header "Content-Type: application/json" \
                     --data @${MR_COMMENT_PAYLOAD_FILE} \
                     ${MERGE_REQUEST_URL}
                rm -f ${MR_COMMENT_PAYLOAD_FILE}
            '''
        }
    }
}

/**
 * Post a GitLab commit status for the commit this build checked out.
 *
 * The gitlab-plugin `gitlabCommitStatus` step is a silent no-op for builds without a GitLab
 * webhook cause (the multibranch MR job), because it cannot resolve the project from the build
 * alone. Going through the REST API with the same token as `sendToMR` works regardless of how
 * the job was triggered. A status update must never fail the build, so errors are only logged.
 *
 * The description names the Jenkins build, so when two builds report on the same commit the
 * GitLab job detail still shows which build each status came from.
 *
 * @param name status name; GitLab shows it as a job in the MR pipeline widget
 * @param state one of pending, running, success, failed, canceled
 */
void postCommitStatus(String name, String state) {
    if (env.GIT_COMMIT == null || env.GIT_COMMIT.isEmpty()) {
        println("[commit-status] skipped '${name}' -> ${state}: GIT_COMMIT is not set")
        return
    }
    try {
        withCredentials([usernamePassword(credentialsId: 'Gitlab-Access-Token', usernameVariable: 'USERNAME', passwordVariable: 'TOKEN')]) {
            // withEnv rather than env.X: parallel stages post concurrently and env is build-wide
            withEnv([
                    "COMMIT_STATUS_NAME=${name}",
                    "COMMIT_STATUS_STATE=${state}",
                    "COMMIT_STATUS_DESCRIPTION=Jenkins ${env.JOB_NAME} #${env.BUILD_NUMBER}",
                    "COMMIT_STATUS_URL=${env.GITLAB_BASE_URL}/api/v4/projects/199/statuses/${env.GIT_COMMIT}"
            ]) {
                sh '''
                    HTTP_CODE=$(curl -s -o /dev/null -w '%{http_code}' --request POST --header PRIVATE-TOKEN:$TOKEN \
                        --data-urlencode "name=${COMMIT_STATUS_NAME}" \
                        --data-urlencode "state=${COMMIT_STATUS_STATE}" \
                        --data-urlencode "description=${COMMIT_STATUS_DESCRIPTION}" \
                        --data-urlencode "target_url=${BUILD_URL}" \
                        "${COMMIT_STATUS_URL}")
                    echo "[commit-status] ${COMMIT_STATUS_NAME} -> ${COMMIT_STATUS_STATE}: HTTP ${HTTP_CODE}"
                '''
            }
        }
    } catch (Exception e) {
        println("[commit-status] failed '${name}' -> ${state}: ${e}")
    }
}

/**
 * Run [body] as a stage GitLab can follow: running first, then success, failed, or canceled
 * (build aborted, or a failFast sibling failed). For stages that run in parallel, where a shared
 * "current stage" would be ambiguous; sequential pipelines use [beginStage] instead.
 */
void withStageStatus(String name, Closure body) {
    postCommitStatus(name, 'running')
    try {
        body.call()
    } catch (org.jenkinsci.plugins.workflow.steps.FlowInterruptedException e) {
        postCommitStatus(name, 'canceled')
        throw e
    } catch (Exception e) {
        postCommitStatus(name, 'failed')
        throw e
    }
    postCommitStatus(name, 'success')
}

/**
 * Stage of a sequential pipeline currently reported to GitLab as running; see [beginStage].
 */
@Field String currentStage = null

/**
 * The MR command that triggered this CD build (e.g. `deliver_qa`, `deliver_appStore`), or
 * `push` for a plain push trigger. Parameters after the command are dropped.
 */
String triggerCommand() {
    String phrase = env.gitlabTriggerPhrase?.trim()
    return phrase ? phrase.tokenize().first() : 'push'
}

/**
 * Report [name] as running to GitLab, closing the previous [beginStage] stage as success first.
 * Sequential pipelines call this where they set BUILD_STEP; their `post` block then calls
 * [finishStages] to close the last stage with the build result.
 *
 * The status is named `<command>: <name>`. GitLab keys statuses by name within a commit, so the
 * prefix keeps concurrent CD commands on the same MR (e.g. `deliver_qa` and `device_test`) and
 * the CI stages apart; two runs of the *same* command on the same commit still share names, and
 * the later terminal state wins.
 *
 * @param name stage name, typically BUILD_STEP
 */
void beginStage(String name) {
    if (currentStage != null) {
        postCommitStatus(currentStage, 'success')
    }
    currentStage = "${triggerCommand()}: ${name}"
    postCommitStatus(currentStage, 'running')
}

/**
 * Close the stage left open by [beginStage] with the final build result.
 *
 * @param buildResult currentBuild.currentResult: SUCCESS, UNSTABLE, FAILURE, ABORTED or NOT_BUILT
 */
void finishStages(String buildResult) {
    if (currentStage == null) {
        return
    }
    String state
    switch (buildResult) {
        case 'SUCCESS':
            state = 'success'
            break
        case 'ABORTED':
        case 'NOT_BUILT':
            state = 'canceled'
            break
        default:
            state = 'failed'
    }
    postCommitStatus(currentStage, state)
    currentStage = null
}

/**
 * download jenkins build console log and save to file.
 */
void downloadJenkinsConsoleLog(String downloaded) {
    println("entering downloadJenkinsConsoleLog()")
    withCredentials([usernameColonPassword(credentialsId: 'Jenkins-Login', variable: 'CREDENTIALS')]) {
        withEnv([
                "DOWNLOADED=$downloaded"
        ]) {
            sh 'curl -u ${CREDENTIALS} ${BUILD_URL}consoleText -o ${DOWNLOADED}'
        }
    }
}

/**
 * checkout SDK by git tag
 * @param sdkTag the tag to checkout
 */
void checkoutSdkByTag(String sdkTag) {
    sh """
    echo checkoutSdkByTag
    cd $WORKSPACE
    cd sdk/src/main/jni/mega/sdk
    git checkout tags/$sdkTag
    cd $WORKSPACE
    """
}

/**
 * checkout MEGAchat SDK by git tag
 * @param megaChatTag the tag to checkout
 */
void checkoutMegaChatSdkByTag(String megaChatTag) {
    sh """
    echo checkoutMegaChatSdkByTag
    cd $WORKSPACE
    cd sdk/src/main/jni/megachat/sdk
    git checkout tags/$megaChatTag
    cd $WORKSPACE
    """
}

/**
 * Read the prebuilt SDK version from project build.gradle.kts
 * @return version of prebuilt SDK
 */
String readPrebuiltSdkVersion() {
    String version = sh(script: "./gradlew --no-daemon -q printPrebuildSdkVersion  | tail -n 1", returnStdout: true).trim()
    println("readPrebuiltSdkVersion version = $version")
    return version
}

/**
 * Query prebuit SDK properties from Artifactory Maven repo <p>
 *
 * @param property the property to query. possible value: 'sdk-commit', 'chat-commit'
 * @param version version of the pre-built SDK. It can be read at the value of megaSdkVersion in
 * project build.gradle.kts file.
 * @return property value
 */
def queryPrebuiltSdkProperty(String property, String version) {
    def commit = "N/A"
    def cmd = "curl ${env.ARTIFACTORY_BASE_URL}/artifactory/api/storage/mega-gradle/mega-sdk-android/nz/mega/sdk/sdk/${version}/sdk-${version}.aar?properties"
    def response = sh(script: cmd, returnStdout: true).trim()
    def properties = new JsonSlurperClassic().parseText(response).properties
    if (properties != null) {
        commit = properties[property][0]
    }
    println("$property = $commit")
    return commit
}

/**
 * checkout SDK by branch
 * @param sdkBranch the branch to checkout
 */
void checkoutSdkByBranch(String sdkBranch) {
    sh "echo checkoutSdkByBranch"
    sh "cd \"$WORKSPACE\""
    sh "git config --file=.gitmodules submodule.\"sdk/src/main/jni/mega/sdk\".url ${env.GITLAB_BASE_URL}/sdk/sdk.git"
    sh "git config --file=.gitmodules submodule.\"sdk/src/main/jni/mega/sdk\".branch \"$sdkBranch\""
    sh 'git submodule sync'
    sh 'git submodule update --init --recursive --remote'
}

/**
 * checkout MEGAchat SDK by branch
 * @param megaChatBranch the branch to checkout
 */
void checkoutMegaChatSdkByBranch(String megaChatBranch) {
    sh "echo checkoutMegaChatSdkByBranch"
    sh "cd \"$WORKSPACE\""
    sh "git config --file=.gitmodules submodule.\"sdk/src/main/jni/megachat/sdk\".url ${env.GITLAB_BASE_URL}/megachat/MEGAchat.git"
    sh "git config --file=.gitmodules submodule.\"sdk/src/main/jni/megachat/sdk\".branch \"${megaChatBranch}\""
    sh 'git submodule sync'
    sh 'git submodule update --init --recursive --remote'
}

/**
 * Upload file to GitLab and return the GitLab link
 * @param fileName the local file to be uploaded.
 * @return file link on GitLab
 */
String uploadFileToGitLab(String fileName) {
    String link = ""
    withCredentials([usernamePassword(credentialsId: 'Gitlab-Access-Token', usernameVariable: 'USERNAME', passwordVariable: 'TOKEN')]) {
        try {
            final String response = sh(script: "curl -s --request POST --header PRIVATE-TOKEN:$TOKEN --form file=@${fileName} ${env.GITLAB_BASE_URL}/api/v4/projects/199/uploads", returnStdout: true).trim()
            link = new groovy.json.JsonSlurperClassic().parseText(response).markdown
        } catch (Exception e) {
            link = "Failed to upload file ${fileName} to GitLab(${e.toString()})"
        }
    }
    return link
}

/**
 *  Check the feature flag json file and set the feature flag.
 *  If the feature_flag.json file already contains the flagName, set the flagValue.
 *  Otherwise add the flagName and set the flagValue.
 *  If featureFlagFile does not exist, a new file will be created.<p/>
 *
 * @param featureFlagFile relative path of the feature_flag.json file
 * @param flagName name of the feature flag
 * @param flagValue boolean value of the flag
 */
def setFeatureFlag(String featureFlagFile, String flagName, boolean flagValue) {
    def flagList
    if (fileExists(featureFlagFile)) {
        def fileContents = readFile(featureFlagFile)
        flagList = new JsonSlurperClassic().parseText(fileContents)
    } else {
        println("setFeatureFlag() $featureFlagFile not exist!")
        flagList = new ArrayList()
    }

    def exist = false
    for (feature in flagList) {
        def name = feature["name"]
        if (name == flagName) {
            feature["value"] = flagValue
            exist = true
            break
        }
    }

    if (!exist) {
        def newFeature = new HashMap<String, String>()
        newFeature["value"] = flagValue
        newFeature["name"] = flagName
        flagList.add(newFeature)
    }

    def result = JsonOutput.prettyPrint(JsonOutput.toJson(flagList))
    writeFile file: featureFlagFile, text: result.toString()
}

/**
 * Compose the failure message of "deliver_appStore" command, which might be used for Slack or GitLab MR.
 * @param lineBreak Slack and MR comment use different line breaks. Slack uses "/n"
 * while GitLab MR uses "<br/>".
 * @return The failure message to be sent
 */
String releaseFailureMessage(String lineBreak) {
    return releaseFailureMessage(lineBreak, "")
}

/**
 * A variant of releaseFailureMessage method
 * @param lineBreak Slack and MR comment use different line breaks. Slack uses "/n"
 * @param postfix additional message to be appended to the end of the message
 * @return The failure message to be sent
 */
String releaseFailureMessage(String lineBreak, String postfix) {
    String message = ":x: Android Release Failed!" +
            "${lineBreak}Branch:\t${gitlabSourceBranch}" +
            "${lineBreak}Author:\t${gitlabUserName}" +
            "${lineBreak}Commit:\t${GIT_COMMIT}"
    if (env.gitlabActionType == "PUSH") {
        message += "${lineBreak}Trigger Reason: git PUSH"
    } else if (env.gitlabActionType == "NOTE") {
        message += "${lineBreak}Trigger Reason: MR comment (${gitlabTriggerPhrase})"
    }
    if (!postfix.isEmpty()) {
        message += "${lineBreak}${postfix}"
    }
    return message
}

/**
 * compose the success message of "upload_symbol" command, which might be used for Slack or GitLab MR.
 * @param lineBreak Slack and MR comment use different line breaks. Slack uses "/n"
 * while GitLab MR uses "<br/>".
 * @return The success message to be sent
 */
String uploadSymbolFailureMessage(String lineBreak) {
    return ":x: Android Firebase Crashlytics symbol upload Failed!" +
            "${lineBreak}Branch:\t${gitlabSourceBranch}" +
            "${lineBreak}Author:\t${gitlabUserName}" +
            "${lineBreak}Commit:\t${GIT_COMMIT}"
}

/**
 * compose the success message of "upload_symbol" command, which might be used for Slack or GitLab MR.
 * @param lineBreak Slack and MR comment use different line breaks. Slack uses "/n"
 * while GitLab MR uses "<br/>".
 * @return The success message to be sent
 */
String uploadSymbolSuccessMessage(String lineBreak) {
    return ":rocket: Firebase Crashlytics symbol uploaded successfully!" +
            "${lineBreak}Last Commit Msg:\t${lastCommitMessage()}" +
            "${lineBreak}Target Branch:\t${gitlabTargetBranch}" +
            "${lineBreak}Source Branch:\t${gitlabSourceBranch}" +
            "${lineBreak}Author:\t${gitlabUserName}" +
            "${lineBreak}Commit:\t${GIT_COMMIT}"
}

String sdkCommitId() {
    String commitId = sh(
            script: """
                cd ${WORKSPACE}/sdk/src/main/jni/mega/sdk
                git rev-parse HEAD
                """,
            returnStdout: true).trim()
    println("sdk commit id = ${commitId}")
    return commitId
}

String appCommitId() {
    String commitId = sh(
            script: """
                cd ${WORKSPACE}
                git rev-parse HEAD
                """,
            returnStdout: true).trim()
    println("Android commit id = ${commitId}")
    return commitId
}

String megaChatSdkCommitId() {
    String commitId = sh(
            script: """
                cd ${WORKSPACE}/sdk/src/main/jni/megachat/sdk
                git rev-parse HEAD
                """,
            returnStdout: true).trim()
    println("chat sdk commit id = ${commitId}")
    return commitId
}

/**
 * create a build info file with key version information of build.
 * This file will be uploaded to Artifactory repo.
 *
 */
def createBriefBuildInfoFile() {
    def content = """
Version: v${readAppVersion1()}
Upload Time: ${new Date().toString()}
Android: branch(${env.gitlabSourceBranch}) - commit(${appCommitId()})
SDK version: ${readPrebuiltSdkVersion()}
"""
    sh "rm -fv ${ARTIFACTORY_BUILD_INFO}"
    sh "echo \"${content}\" >> ${WORKSPACE}/${ARCHIVE_FOLDER}/${ARTIFACTORY_BUILD_INFO}"
}

/**
 * read the version name from source code(build.gradle.kts)
 * read the version code from environment variable
 *
 * @return a tuple of version code and version name
 */
def readAppVersion() {
    String versionCode = APK_VERSION_CODE_FOR_CD
    String versionName = sh(script: "./gradlew --no-daemon -q printAppVersionName  | tail -n 1", returnStdout: true).trim()
    String versionNameChannel = sh(script: "./gradlew --no-daemon -q printAppVersionNameChannel | tail -n 1", returnStdout: true).trim()
    String appGitHash = sh(script: "./gradlew --no-daemon -q printAppGitHash | tail -n 1", returnStdout: true).trim()
    return [versionName, versionNameChannel, versionCode, appGitHash]
}

/**
 * get app version in a format like "7.2(230111014)(5cf9df7410c)"
 * @return version string
 */
String readAppVersion1() {
    def (versionName, versionNameChannel, versionCode, appGitHash) = readAppVersion()
    return versionName + versionNameChannel + "(" + versionCode + ")" + "(" + appGitHash + ")"
}

/**
 * get app version in a format like "230111014_5cf9df7410c_7_2" (for 7.2(230111014)(5cf9df7410c))
 * @return version string
 */
String readAppVersion2() {
    def (versionName, versionNameChannel, versionCode, appGitHash) = readAppVersion()
    return "${versionCode}_${appGitHash}_${versionName.replaceAll("\\.", "_")}${versionNameChannel.replaceAll("-", "_")}"
}

/**
 * read the last git commit message
 * @return last git commit message
 */
String lastCommitMessage() {
    return sh(script: "git log --pretty=format:\"%x09%s\" -1", returnStdout: true).trim()
}

void deleteAllFilesExcept(String folder, String except) {
    println("Deleting all files except ${except} in folder ${folder}")
    sh """
        cd ${folder}
        mv -v ${except} /tmp/
        rm -fr *
        mv -v /tmp/${except} .
    """
}

/**
 * get relative path of artifactory folder
 * @return relative path.
 */
String artifactoryUploadPath() {
    def (versionName, versionNameChannel, versionCode, appGitHash) = readAppVersion()
    return "v${versionName}${versionNameChannel.replaceAll("-", "_")}/${versionCode}_${appGitHash}"
}

/**
 * clean SDK
 */
void cleanSdk() {
    println("clean SDK")
    sh """
        cd $WORKSPACE/sdk/src/main/jni
        bash build.sh clean
    """
}

/**
 * clean Android project
 */
void cleanAndroid() {
    println("clean Android code")
    sh """
        cd $WORKSPACE
        ./gradlew --no-daemon clean
    """
}

/**
 * print the size of workspace.
 * @param prompt a prompt message can be printed before the size value.
 */
void printWorkspaceSize(String prompt) {
    println(prompt)
    sh """
        cd ${WORKSPACE}
        du -sh
    """
}


/**
 * Get the list of recent changes (release note) json string input
 * and return a formatted list following below example
 * [
 *  [language: 'en-GB', text: "Please test the changes from Jenkins build ${env.BUILD_NUMBER}."],
 *  [language: 'de-DE', text: "Bitte die Änderungen vom Jenkins Build ${env.BUILD_NUMBER} testen."]
 * ]
 *
 * @param input the json string to parse
 * @return the list of recent changes formatted
 */
def getRecentChangeList(input) {
    def map = []
    def languages = new groovy.json.JsonSlurperClassic().parseText(input)
    def keyList = languages.keySet()
    keyList.each { language ->
        def languageMap = [:]
        languageMap["language"] = "${language}"
        languageMap["text"] = "${languages[language]}"
        map.add(languageMap)
    }
    return map
}

/**
 * Get release notes content from releaseNoteFile
 * releaseNoteFile should be in json format
 *
 * @return a String with the content of releaseNoteFile
 */
String releaseNotes(releaseNoteFile) {
    String release_notes = sh(
            script: """
                cat ${WORKSPACE}/$releaseNoteFile
                """,
            returnStdout: true).trim()
    return release_notes
}

/**
 * check if a certain value is defined by checking the tag value
 * @param value value of tag
 * @return true if tag has a value. false if tag is null or zero length
 */
boolean isDefined(String value) {
    return value != null && !value.isEmpty()
}

void downloadAndExtractNativeSymbols() {
    String nativeSymbolLocation = "${env.ARTIFACTORY_BASE_URL}/artifactory/android-mega/cicd/native-symbol/${readPrebuiltSdkVersion()}.zip"
    String targetObjLocalLocation = "sdk/src/main/obj/local"
    sh """
        cd ${WORKSPACE}
        curl -u ${ARTIFACTORY_USER}:${ARTIFACTORY_ACCESS_TOKEN} -o ${ARCHIVE_FOLDER}/${NATIVE_SYMBOLS_FILE} ${nativeSymbolLocation}
        rm -frv ${targetObjLocalLocation}
        mkdir -p ${targetObjLocalLocation}
        unzip -o ${ARCHIVE_FOLDER}/${NATIVE_SYMBOLS_FILE} -d ${targetObjLocalLocation}
    """
}


/**
 * Enable Artifactory and call the closure function
 * @param closure
 */
void useArtifactory(Closure closure) {
    withCredentials([
            string(credentialsId: 'ARTIFACTORY_USER', variable: 'ARTIFACTORY_USER'),
            string(credentialsId: 'ARTIFACTORY_ACCESS_TOKEN', variable: 'ARTIFACTORY_ACCESS_TOKEN'),
    ]) {
        withEnv([
                "ARTIFACTORY_USER=${ARTIFACTORY_USER}",
                "ARTIFACTORY_ACCESS_TOKEN=${ARTIFACTORY_ACCESS_TOKEN}"
        ]) {
            closure.call()
        }
    }

}

/**
 * Download a file from remoteUrl and save it to localTarget
 * @param remoteUrl
 * @param localTarget
 */
void downloadFromArtifactory(String remoteUrl, String localTarget) {
    useArtifactory() {
        sh """
            cd ${WORKSPACE}
            rm -fv ${localTarget}
            curl -f -u ${env.ARTIFACTORY_USER}:${env.ARTIFACTORY_ACCESS_TOKEN} -o ${localTarget} ${remoteUrl}
            ls
        """
    }
}

String getMrNumber() {
    def mrNumber = getMrNumberInCD()
    if (mrNumber == null) {
        mrNumber = getMrNumberInCI()
    }
    return mrNumber
}

/**
 * Upload a localFile to a remoteTarget on Artifactory
 * @param remoteTarget
 * @param localFile
 */
void uploadToArtifactory(String localFile, String remoteTarget) {
    useArtifactory() {
        sh """
            cd ${WORKSPACE}
            curl -u ${ARTIFACTORY_USER}:${ARTIFACTORY_ACCESS_TOKEN} -T ${localFile} ${remoteTarget}
            ls   
        """
    }
}

/**
 * Upload a file to Artifactory.
 * The file will be uploaded to "android-mega/pipeline-uploads" folder in Artifactory.
 * The file will be uploaded to a folder and named "MR-<MR_NUMBER>/<BUILD_NUMBER>-<FILE_NAME>".
 * @param fileName the file to upload
 * @return the URL of the uploaded file.
 */
String uploadFileToArtifactory(String fileName) {
    def mrNumber = getMrNumber()
    if (mrNumber == null || mrNumber.isEmpty()) {
        return "NA"
    }
    String targetFolder = "artifactory/android-mega/pipeline-uploads"
    String targetFile = "MR-${mrNumber}/${env.BUILD_NUMBER}-${fileName}"

    useArtifactory() {
        String remoteTargetPath = "${env.ARTIFACTORY_BASE_URL}/${targetFolder}/${targetFile}"
        String uploadCmd = "curl -u ${env.ARTIFACTORY_USER}:${env.ARTIFACTORY_ACCESS_TOKEN} -T ${fileName} ${remoteTargetPath}"
        sh """
            cd ${WORKSPACE}
            ${uploadCmd}
            ls
        """
    }
    return "${env.ARTIFACTORY_BASE_URL}:443/${targetFolder}/${targetFile}"
}

/**
 * Upload a file to Artifactory.
 * The file will be uploaded to "android-mega/pipeline-uploads" folder in Artifactory.
 * The file will be uploaded to a folder and named "folder/<BUILD_NUMBER>-<FILE_NAME>".
 * @param fileName the file to upload
 * @return the URL of the uploaded file.
 */
String uploadFileToArtifactory(String folder, String fileName) {
    String targetFolder = "artifactory/android-mega/pipeline-uploads"
    String targetFile = "${folder}/${env.BUILD_NUMBER}-${fileName}"

    useArtifactory() {
        String remoteTargetPath = "${env.ARTIFACTORY_BASE_URL}/${targetFolder}/${targetFile}"
        String uploadCmd = "curl -u ${env.ARTIFACTORY_USER}:${env.ARTIFACTORY_ACCESS_TOKEN} -T ${fileName} ${remoteTargetPath}"
        sh """
            cd ${WORKSPACE}
            ${uploadCmd}
            ls
        """
    }
    return "${env.ARTIFACTORY_BASE_URL}:443/${targetFolder}/${targetFile}"
}

/**
 * Fetch slack channel->thread IDs by release version from Artifactory
 * @param version the release version
 * @return a list of slack channel IDs. The first element is the Slack #android channel->release thread ID for release version, the second element is the #qa > release thread ID.
 */
def fetchSlackChannelIdsByReleaseVersion(String version) {
    // Ignore hotfix version so that the same channel/thread is used if the version has hotfix
    def formattedVersionName = version.split("\\.")[0..1].join(".")
    def slackInfoFileName = "slack_info.txt"

    // Fetch slack channel->thread id from Artifactory if exists
    String slackInfoPath = "${env.ARTIFACTORY_BASE_URL}/artifactory/android-mega/release/v${formattedVersionName}/${slackInfoFileName}"
    try {
        downloadFromArtifactory(slackInfoPath, slackInfoFileName)
    } catch (Exception ignored) {
        println("slack_info.txt not found in Artifactory.")
    }

    def androidChannelThreadId = ""
    def qaChannelThreadId = ""
    if (fileExists(WORKSPACE + "/" + slackInfoFileName)) {
        def content = readFile(WORKSPACE + "/" + slackInfoFileName).trim()
        def slackInfo = content.split(",")
        if (slackInfo.size() > 0) {
            androidChannelThreadId = slackInfo[0]
        }
        if (slackInfo.size() > 1) {
            qaChannelThreadId = slackInfo[1]
        }
    }

    return [androidChannelThreadId, qaChannelThreadId]
}


/**
 * Gradle command prefix for the module-list queries below.
 *
 * Both run at the very start of a pipeline stage. In the MR pipeline that stage goes on
 * to run more Gradle, so keeping the daemon alive lets the query pay the cold
 * configuration once and the task that follows reuse it. The flags must stay identical
 * to GRADLE_CI in android_build_status.groovy - Gradle only reuses a daemon whose
 * parameters match. Every other pipeline keeps --no-daemon, so CD behaviour is unchanged.
 */
String gradleQueryCmd() {
    return env.IS_CI_BUILD == 'true' ? "./gradlew --no-watch-fs -Dorg.gradle.daemon.idletimeout=180000" : "./gradlew --no-daemon"
}

/**
 * Gets list of all module paths in the project by parsing output from printSubprojectPaths task.
 * @return List of module paths like ["app", "domain", "feature/chat"]
 */
ArrayList<String> getModuleList() {
    def moduleListRaw = sh(
        script: "${gradleQueryCmd()} printSubprojectPaths -q",
        returnStdout: true
    ).trim()

    List<String> candidatePaths = moduleListRaw.readLines()
        .findAll { it.startsWith("SUBPROJECT_PATH:") }
        .collect { it.replace("SUBPROJECT_PATH:", "").trim() }

    if (candidatePaths.isEmpty()) {
        return new ArrayList<String>()
    }

    // Probe every module's directory in one `sh` call instead of one per module. Each `sh`
    // step pays ~300ms of Jenkins overhead, so per-module probes cost ~22s across 70 modules.
    // `find` lists every *.gradle.kts file under the workspace once (skipping build outputs);
    // we then keep candidate paths whose parent directory appeared in that listing.
    def gradleFilesRaw = sh(
            script: "cd ${WORKSPACE} && find . -type d -name build -prune -o -type f -name '*.gradle.kts' -print",
            returnStdout: true
    ).trim()

    Set<String> dirsWithGradleFile = new HashSet<String>()
    for (String line : gradleFilesRaw.readLines()) {
        String rel = line.trim()
        if (rel.startsWith("./")) rel = rel.substring(2)
        int slash = rel.lastIndexOf('/')
        if (slash >= 0) dirsWithGradleFile.add(rel.substring(0, slash))
    }

    List<String> moduleList = candidatePaths.findAll { dirsWithGradleFile.contains(it) }
    print("MODULE_LIST: ${moduleList}")
    return new ArrayList<String>(moduleList)
}

/**
 * Works out what the detector's selection would have meant for the unit-test stage.
 *
 * Returns `selected` (modules with unit tests that the detector picked), `skipped` (those it did
 * not) and `missed` — modules whose tests failed but which would not have been selected. `missed`
 * is the figure the whole shadow phase exists to produce, and it must be empty over a meaningful
 * sample before anything acts on the detector.
 *
 * Written with `findAll`/`contains` rather than `intersect` and list subtraction: the Jenkins script
 * security sandbox rejects those Groovy collection methods outright, and the rejection surfaces at
 * runtime on a real agent, where it cannot be caught by any local check.
 */
Map compareAffectedModules(
        List<String> unitTestModules,
        List<String> detectedModules,
        List<String> failedModules
) {
    List<String> selected = unitTestModules.findAll { detectedModules.contains(it) }.sort()
    List<String> skipped = unitTestModules.findAll { !selected.contains(it) }.sort()
    List<String> missed = failedModules.findAll { skipped.contains(it) }.sort()
    return [selected: selected, skipped: skipped, missed: missed]
}

/**
 * The modules a stage must run, with a detector result that agrees with them.
 *
 * Both are returned together so the stage executes and reports from the same pair, because a report
 * built from a second, independent reading can describe a build that did not happen.
 *
 * Choosing the modules is the last thing to happen before tests start, and a fault here is a fault
 * in deciding *what* to test, never evidence that something failed. Any fault therefore degrades to
 * the full list with an unavailable result that says why, exactly as an unusable detector does.
 * Without that, the stage fails with no failing test and no report left behind to explain itself.
 *
 * An aborted build is not a fault, so it is rethrown, as withStageStatus does.
 */
Map affectedSelection(List<String> candidateModules, Map detection) {
    if (detection == null || !detection.available) {
        return [detection: detection ?: unavailableAffectedModules("no detector result"),
                modules   : candidateModules]
    }
    try {
        return [detection: detection,
                modules   : compareAffectedModules(candidateModules, detection.modules, []).selected]
    } catch (org.jenkinsci.plugins.workflow.steps.FlowInterruptedException e) {
        throw e
    } catch (Exception e) {
        String reason = "selection failed: ${firstLineOf(e.message)}".toString()
        println("AFFECTED-MODULES: ${reason} - running the full suite")
        return [detection: unavailableAffectedModules(reason), modules: candidateModules]
    }
}

/**
 * Renders the affected-module report as JSON, so a sample of builds can be aggregated later without
 * re-parsing console logs.
 *
 * `enforcing` says whether the stage acted on the detector for this build. When it did, `missed` is
 * empty because an unselected module did not run, not because nothing was missed — the two readings
 * are indistinguishable from the numbers alone, so the flag records which one this is.
 */
String affectedModuleShadowJson(
        String buildNumber,
        String mrNumber,
        Map detection,
        List<String> unitTestModules,
        List<String> selected,
        List<String> skipped,
        List<String> failedModules,
        List<String> missed
) {
    return """{
  "build": "${buildNumber}",
  "mrNumber": "${mrNumber}",
  "detectorAvailable": ${detection.available},
  "enforcing": ${detection.available},
  "unavailableReason": "${jsonEscape(detection.reason)}",
  "mode": "${detection.mode}",
  "unitTestModuleCount": ${unitTestModules.size()},
  "wouldRunCount": ${selected.size()},
  "wouldSkipCount": ${skipped.size()},
  "wouldRun": ${jsonStringArray(selected)},
  "wouldSkip": ${jsonStringArray(skipped)},
  "failed": ${jsonStringArray(failedModules)},
  "missed": ${jsonStringArray(missed)}
}
"""
}

/** Escapes the one free-text field in the report; module paths need nothing. */
String jsonEscape(String value) {
    return (value ?: "").replace("\\", "\\\\").replace('"', '\\"').replace("\n", " ").replace("\r", " ")
}

/** Minimal JSON string array. Module paths and branch names carry nothing needing escaping. */
String jsonStringArray(List<String> values) {
    return "[" + values.collect { "\"${it}\"" }.join(", ") + "]"
}

Map getAffectedModules(String currentBranch, String targetBranch, String currentCommit = null) {
    String current = bareBranchName(currentBranch)
    String target = bareBranchName(targetBranch)

    if (!isSafeBranchName(current) || !isSafeBranchName(target)) {
        return unavailableAffectedModules(
            "unusable branch names (current='${currentBranch}', target='${targetBranch}')"
        )
    }

    // The commit Jenkins checked out is in the workspace whether or not the branch still exists on
    // the remote, so it is diffed against directly. A merge request that merges while its build is
    // running takes its branch with it, and every report lost so far has been that case.
    String commit = currentCommit?.trim()
    String currentRef = isSafeBranchName(commit) ? commit : "origin/${current}"
    boolean needsSourceFetch = currentRef != commit

    println("AFFECTED-MODULES: comparing ${currentRef} against origin/${target}")
    if (needsSourceFetch) {
        println("AFFECTED-MODULES: no usable commit supplied, falling back to the source branch")
    }

    try {
        // Everything runs as one captured script: the fetch and the ref checks are as much a part
        // of diagnosing a failure as the task itself, and splitting them across `sh` steps sends
        // half the story to the console, where a passing build never keeps it.
        //
        // Credentials have to be supplied explicitly. Jenkins injects them for its own checkout
        // step only, so a plain `git fetch` from a shell step fails with "could not read Username",
        // which leaves the detector diffing against refs that were never created. They go through a
        // credential helper rather than an authenticated remote URL so the token never reaches a
        // command line or a remote definition.
        //
        // Only the target is fetched by name. Jenkins clones a merge request narrowly enough that
        // `origin/<branch>` need not exist, and the target is the one side that must be a branch.
        String sourceFetch = needsSourceFetch
            ? "git -c credential.helper=\"\$HELPER\" fetch --no-tags origin '+refs/heads/${current}:refs/remotes/origin/${current}' || echo 'DIAG: fetch of ${current} failed'"
            : "true"
        withCredentials([usernamePassword(
            credentialsId: 'Gitlab-Access-Token',
            usernameVariable: 'GIT_USERNAME',
            passwordVariable: 'GIT_TOKEN'
        )]) {
            sh(
                script: """
                    HELPER='!f() { echo username=\$GIT_USERNAME; echo password=\$GIT_TOKEN; }; f'
                    {
                      git -c credential.helper="\$HELPER" fetch --no-tags origin '+refs/heads/${target}:refs/remotes/origin/${target}' || echo 'DIAG: fetch of ${target} failed'
                      ${sourceFetch}
                      git rev-parse --verify --quiet 'origin/${target}' || echo 'DIAG: origin/${target} still missing'
                      git rev-parse --verify --quiet '${currentRef}' || echo 'DIAG: ${currentRef} still missing'
                      ${gradleQueryCmd()} printAffectedModules --current-branch="${current}" --target-branch="${target}" --current-ref="${currentRef}" -q
                    } > ${AFFECTED_MODULES_DETECTOR_LOG} 2>&1 || true
                """,
                returnStatus: true
            )
        }

        // Availability is read out of the captured log rather than the shell exit code. Nothing is
        // returned out of withCredentials, which does not pass a value through, and the log is the
        // better witness anyway: it distinguishes a task that failed from one that printed nothing.
        String raw = fileExists(AFFECTED_MODULES_DETECTOR_LOG) ? readFile(AFFECTED_MODULES_DETECTOR_LOG) : ""
        Map parsed = parseAffectedModulesOutput(raw)
        if (!parsed.available) {
            println("AFFECTED-MODULES: detector output was:\n${raw}")
            return unavailableAffectedModules("detector produced no result: ${tailOf(raw, 4)}")
        }
        return parsed
    } catch (Exception e) {
        String reason = "detector threw: ${firstLineOf(e.message)}"
        println("AFFECTED-MODULES: ${reason}")
        return unavailableAffectedModules(reason)
    }
}

/** Where the detector's combined output is captured, so a failing run can be read back. */
AFFECTED_MODULES_DETECTOR_LOG = "affected_modules_detector.log"

/**
 * The last [count] non-blank lines, capped for a report field.
 *
 * Gradle prints its "What went wrong" block at the end, so the tail is the part that names the
 * cause; the head is banner noise.
 */
String tailOf(String text, int count) {
    String joined = (text ?: "")
        .readLines()
        .findAll { it.trim() }
        .takeRight(count)
        .collect { it.trim() }
        .join(" | ")
    return joined.length() > 400 ? joined.substring(joined.length() - 400) : joined
}

/**
 * Strips the remote prefix Jenkins often carries on `GIT_BRANCH`.
 *
 * The detector builds `origin/<branch>` itself, so passing `origin/feature-x` through produces
 * `origin/origin/feature-x`, which git rejects. That failure is indistinguishable from any other
 * once it has been caught, so it is removed at the source rather than diagnosed later.
 */
String bareBranchName(String name) {
    return name?.trim()?.replaceFirst(/^origin\//, "")
}

/** First line only: a Gradle failure message runs to dozens of lines and has to fit in a report. */
String firstLineOf(String message) {
    return (message ?: "unknown error").readLines().find { it.trim() }?.trim() ?: "unknown error"
}

/**
 * The explanation Gradle prints under "What went wrong", without Gradle's own framing: the
 * "Execution failed for task" line and the "> " quoting. A task that fails with a message written
 * for people can then be quoted to them as it was written.
 *
 * Empty when the output has no such block, so a caller can tell a failure Gradle explained from
 * one it did not, and say so instead of posting nothing.
 */
String gradleFailureReason(String output) {
    List<String> lines = (output ?: "").readLines()
    int start = -1
    for (int i = 0; i < lines.size(); i++) {
        if (lines[i].trim() == "* What went wrong:") {
            start = i
            break
        }
    }
    if (start < 0) {
        return ""
    }
    List<String> reason = []
    for (int i = start + 1; i < lines.size(); i++) {
        String line = lines[i]
        if (line.startsWith("* ")) {
            break
        }
        if (line.startsWith("Execution failed for task")) {
            continue
        }
        reason.add(line.replaceFirst(/^(> |  )/, ""))
    }
    return reason.join("\n").trim()
}

/**
 * Parses the marker lines printAffectedModules writes to stdout. Kept free of any Jenkins step so
 * the part most likely to break silently — recognising the markers — can be tested directly.
 *
 * Output with no mode line is treated as unavailable rather than as an empty selection: a task that
 * printed nothing and a task that selected nothing must not look alike.
 */
Map parseAffectedModulesOutput(String raw) {
    List<String> lines = (raw ?: "").readLines()

    String mode = lines
        .find { it.trim().startsWith("AFFECTED-MODULES-MODE:") }
        ?.trim()
        ?.substring("AFFECTED-MODULES-MODE:".length())
        ?.trim()
    if (!mode) {
        return unavailableAffectedModules("task printed no AFFECTED-MODULES-MODE line")
    }

    List<String> modules = lines
        .collect { it.trim() }
        .findAll { it.startsWith("AFFECTED-MODULE:") }
        .collect { it.substring("AFFECTED-MODULE:".length()).trim() }
        .findAll { it }

    return [available: true, mode: mode, modules: new ArrayList<String>(modules), reason: ""]
}

/**
 * No usable detector result, and why.
 *
 * Distinct from a result that selected no modules. Recording the reason is what makes a shadow run
 * that produced nothing tell you whether the detector is broken or simply had nothing to select —
 * without it, a permanently broken detector reads exactly like a quiet one.
 */
Map unavailableAffectedModules(String reason) {
    return [available: false, mode: "", modules: new ArrayList<String>(), reason: reason]
}

/** Marker of a module the device test pipeline runs, as printDeviceTestModules writes it. */
DEVICE_TEST_MODULE_MARKER = "DEVICE-TEST-MODULE:"

/** Marker of a module that owns instrumented tests no device can run, as that task writes it. */
DEVICE_TEST_MODULE_WITHOUT_DEVICE_MARKER = "DEVICE-TEST-MODULE-WITHOUT-DEVICE:"

/** Fields of a DEVICE_TEST_MODULE_MARKER line, in the order the Gradle task writes them. */
DEVICE_TEST_MODULE_FIELDS = [
    "name", "task", "a11yTask", "results", "report", "additionalOutput", "progress",
]

/**
 * Parses the marker lines printDeviceTestModules writes to stdout. Kept free of any Jenkins step
 * so the part most likely to break silently — recognising the markers — can be tested directly.
 *
 * The device test pipeline derives everything from the result: the tasks it runs, the results it
 * publishes, the reports it zips and the summary it posts. A line it cannot read is therefore
 * reported as malformed rather than dropped, because a dropped line is a module whose tests
 * quietly stop being run, which is the failure the discovery replaced a hand written list to end.
 *
 * @return [modules: one map per runnable module, keyed by DEVICE_TEST_MODULE_FIELDS;
 *          withoutDevice: module paths that own instrumented tests but have no managed device;
 *          malformed: marker lines whose field count does not match]
 */
Map parseDeviceTestModules(String raw) {
    List<Map> modules = []
    List<String> withoutDevice = []
    List<String> malformed = []

    for (String line : (raw ?: "").readLines()) {
        String trimmed = line.trim()
        if (trimmed.startsWith(DEVICE_TEST_MODULE_WITHOUT_DEVICE_MARKER)) {
            String name = trimmed.substring(DEVICE_TEST_MODULE_WITHOUT_DEVICE_MARKER.length()).trim()
            if (name) {
                withoutDevice.add(name)
            } else {
                malformed.add(trimmed)
            }
            continue
        }
        if (!trimmed.startsWith(DEVICE_TEST_MODULE_MARKER)) {
            continue
        }
        // -1 keeps the trailing empty fields, so a module without an accessibility check is read
        // as such instead of shifting every field after it.
        String[] fields = trimmed
            .substring(DEVICE_TEST_MODULE_MARKER.length())
            .trim()
            .split("\\|", -1)
        if (fields.length != DEVICE_TEST_MODULE_FIELDS.size() ||
                !fields[0].trim() || !fields[1].trim()) {
            malformed.add(trimmed)
            continue
        }
        Map module = [:]
        for (int i = 0; i < DEVICE_TEST_MODULE_FIELDS.size(); i++) {
            module[DEVICE_TEST_MODULE_FIELDS[i]] = fields[i].trim()
        }
        modules.add(module)
    }

    return [modules: modules, withoutDevice: withoutDevice, malformed: malformed]
}

/**
 * Branch names reach the shell as part of the gradle command line, so anything outside the
 * characters git itself allows in a ref is rejected rather than quoted around.
 */
boolean isSafeBranchName(String name) {
    return name != null && name.trim() ==~ /[A-Za-z0-9._\-\/]+/
}

/**
 * Modules with a lint task, as printModulesWithLint reports them.
 *
 * Read from the build rather than assumed from the subproject list: container projects created for
 * intermediate path segments have no lint task, and counting them would make a narrowed run look
 * like it had skipped real modules.
 */
ArrayList<String> getLintModuleList() {
    String raw = sh(
        script: "${gradleQueryCmd()} printModulesWithLint -q",
        returnStdout: true
    ).trim()
    return new ArrayList<String>(raw.readLines()
        .findAll { it.startsWith("LINT-MODULE:") }
        .collect { it.substring("LINT-MODULE:".length()).trim() }
        .findAll { !it.isEmpty() })
}

ArrayList<String> getUnitTestModuleList() {
    def unitTestModuleListRaw = sh(
        script: "${gradleQueryCmd()} printModulesWithUnitTest -q",
        returnStdout: true
    ).trim()

    def moduleList = unitTestModuleListRaw.readLines()
        .findAll { it.startsWith("UNIT-TEST-MODULE:") }
        .collect { it.replace("UNIT-TEST-MODULE:", "").trim() }

    print("UNIT_TEST_MODULE_LIST: ${moduleList}")
    return new ArrayList<String>(moduleList)
}

/**
 * Gets the list of modules whose coverage should be collected and compared.
 *
 * Test-support modules (ending in "-test", e.g. data-test, core-test) contain test harness
 * code in src/main, so measuring their coverage produces false positives in the MR coverage
 * comparison. They are excluded here while their own unit tests still run and report failures.
 *
 * @param unitTestModules module list as returned by getUnitTestModuleList()
 * @return List of module paths to pass to the collectCoverage task
 */
ArrayList<String> getCoverageModuleList(List<String> unitTestModules) {
    def moduleList = unitTestModules.findAll { !it.endsWith("-test") }
    print("COVERAGE_MODULE_LIST: ${moduleList}")
    return new ArrayList<String>(moduleList)
}


/**
 * Build a Map of build statistics for the current Jenkins build.
 * Reads env vars + currentBuild + params, returns a Map. No I/O, safe to call from any post block.
 *
 * @param agentAcquiredMs   When the first stage of the build started its work, after it acquired
 *                          its agent and checked out the repository (the build start time if no
 *                          stage ran).
 * @param stageDurationsMs  map keyed by 'build_apk_ms', 'unit_test_ms', 'lint_ms'.
 *                          Missing keys are emitted as null (stage never ran or was skipped).
 * @param stageNodeNames    map keyed by 'build_apk', 'unit_test', 'lint' — agent name that ran
 *                          each parallel stage. Missing keys emit null.
 * @param status            currentBuild.currentResult (SUCCESS / FAILURE / UNSTABLE / ABORTED).
 * @param skipped           true if the build was skipped (Draft/WIP MR).
 * @param codeReviewOnly    true if only the Code Review stage ran.
 * @param stageQueueWaitsMs map keyed like stageNodeNames — time in ms from the build start until
 *                          the stage started its work: the wait for the agent plus the checkout.
 *                          Missing keys emit null.
 */
Map collectBuildStats(long agentAcquiredMs, Map stageDurationsMs, Map stageNodeNames,
                      String status, boolean skipped, boolean codeReviewOnly, Map stageQueueWaitsMs) {
    long endMs = System.currentTimeMillis()
    long scheduledMs = (currentBuild.timeInMillis ?: agentAcquiredMs) as long
    long queueWaitMs = Math.max(0L, agentAcquiredMs - scheduledMs)

    String mrNumber = getMrNumber()
    String mrUrl = env.CHANGE_URL
    if ((mrUrl == null || mrUrl.isEmpty()) && mrNumber != null && !mrNumber.isEmpty()) {
        String homepage = env.gitlabSourceRepoHomepage
        if (homepage != null && !homepage.isEmpty()) {
            mrUrl = "${homepage}/-/merge_requests/${mrNumber}"
        }
    }

    Map stages = [
            build_apk_ms   : stageDurationsMs['build_apk_ms'],
            unit_test_ms   : stageDurationsMs['unit_test_ms'],
            lint_ms        : stageDurationsMs['lint_ms'],
            weblate_gate_ms: stageDurationsMs['weblate_gate_ms'],
            code_review_ms : stageDurationsMs['code_review_ms'],
    ]

    Map nodes = [
            build_apk   : stageNodeNames['build_apk'],
            unit_test   : stageNodeNames['unit_test'],
            lint        : stageNodeNames['lint'],
            weblate_gate: stageNodeNames['weblate_gate'],
            code_review : stageNodeNames['code_review'],
    ]

    Map stageQueueWaits = [
            build_apk   : stageQueueWaitsMs['build_apk'],
            unit_test   : stageQueueWaitsMs['unit_test'],
            lint        : stageQueueWaitsMs['lint'],
            weblate_gate: stageQueueWaitsMs['weblate_gate'],
            code_review : stageQueueWaitsMs['code_review'],
    ]

    return [
            schema_version  : 3,
            status          : status?.toLowerCase(),
            skipped         : skipped,
            code_review_only: codeReviewOnly,
            build_number    : env.BUILD_NUMBER,
            build_url       : env.BUILD_URL,
            commit_id       : env.GIT_COMMIT,
            mr_number       : mrNumber,
            mr_url          : mrUrl,
            source_branch   : env.CHANGE_BRANCH ?: env.gitlabSourceBranch,
            target_branch   : env.GITLAB_OA_TARGET_BRANCH ?: env.CHANGE_TARGET,
            author          : env.CHANGE_AUTHOR_DISPLAY_NAME ?: env.CHANGE_AUTHOR ?: env.gitlabUserName,
            trigger_kind    : env.gitlabActionType ?: env.GITLAB_OBJECT_KIND,
            scheduled_ts    : formatBuildStatsTimestamp(scheduledMs),
            build_start_ts  : formatBuildStatsTimestamp(agentAcquiredMs),
            build_end_ts    : formatBuildStatsTimestamp(endMs),
            queue_wait_ms   : queueWaitMs,
            duration_ms     : endMs - agentAcquiredMs,
            total_ms        : endMs - scheduledMs,
            stages          : stages,
            nodes           : nodes,
            stage_queue_wait_ms: stageQueueWaits,
    ]
}

/**
 * Upload per-build stats as a JSON file to Artifactory for offline CI performance analysis.
 * Path: android-mega/cicd/build-stats/<YYYY>/<MM>/<UTC_TS>-<BUILD>-<MR>.json
 * One file per build — no shared state, no race conditions.
 *
 * Wrapped in try/catch so a stats upload failure NEVER fails the pipeline.
 */
void recordBuildStats(Map stats) {
    try {
        Date now = new Date()
        TimeZone utc = TimeZone.getTimeZone("UTC")
        String utcTs = now.format("yyyyMMdd'T'HHmmss'Z'", utc)
        String monthPath = now.format("yyyy/MM", utc)
        String mrPart = (stats.mr_number ?: 'no-mr').toString()
        String fileName = "${utcTs}-${env.BUILD_NUMBER}-${mrPart}.json"
        String remoteUrl = "${env.ARTIFACTORY_BASE_URL}/artifactory/android-mega/cicd/build-stats/${monthPath}/${fileName}"

        String jsonText = JsonOutput.prettyPrint(JsonOutput.toJson(stats))
        writeFile file: fileName, text: jsonText

        useArtifactory() {
            sh """
                cd ${WORKSPACE}
                curl -f -u ${ARTIFACTORY_USER}:${ARTIFACTORY_ACCESS_TOKEN} -T ${fileName} ${remoteUrl}
            """
        }
        println("[build-stats] uploaded ${remoteUrl}")
    } catch (Exception e) {
        println("[build-stats] upload failed: ${e}")
    }
}

private String formatBuildStatsTimestamp(long ms) {
    return new Date(ms).format("yyyy-MM-dd'T'HH:mm:ss'Z'", TimeZone.getTimeZone("UTC"))
}

/**
 * Clone the Android process-skills repo into the workspace and return the path of one skill file.
 *
 * The Code Review and Ask AI stages feed a SKILL.md to the Claude API through Gradle. Those skills
 * live in mobile/android/android-process-skills, not in this repository, so they are fetched per
 * build. `main` is tracked on purpose: a skill fix reaches CI on the next build with no change
 * needed here.
 *
 * @param skillName directory name under plugins/mega/skills, e.g. 'android-code-review'
 * @return path of that skill's SKILL.md
 */
String checkoutProcessSkill(String skillName) {
    String dir = "${WORKSPACE}/.process-skills"
    // The empty credential.helper turns off the macOS keychain helper, which cannot open the
    // locked keychain of the Jenkins user. The token comes from GIT_ASKPASS.
    withCredentials([gitUsernamePassword(credentialsId: 'Gitlab-Access-Token', gitToolName: 'Default')]) {
        sh """
            rm -rf ${dir}
            git -c credential.helper= clone --depth 1 --branch main ${env.GITLAB_BASE_URL}/mobile/android/android-process-skills.git ${dir}
        """
    }
    String skillFile = "${dir}/plugins/mega/skills/${skillName}/SKILL.md"
    if (!fileExists(skillFile)) {
        error("Process skill not found after clone: ${skillFile}")
    }
    println("[process-skills] ${skillName} -> ${skillFile}")
    return skillFile
}

/**
 * Reads a failed build log. Returns:
 * - `summary`: the failed tasks and the first [maxErrors] Kotlin errors (`e: ` lines). When the log
 *   has no Kotlin error, the lines come from Gradle's "What went wrong" block.
 * - `files`: the source files that the Kotlin errors name, relative to the repository root.
 *
 * The workspace prefix is removed from the paths, because the paths are passed to `git log`.
 */
Map parseBuildFailure(String log, int maxErrors) {
    List<String> lines = (log ?: "").readLines()
    List<String> summary = lines.collect { it.trim() }
        .findAll { it ==~ /^> Task \S+ FAILED$/ }
        .unique()
        .collect { "Failed task: ${it.split(' ')[2]}".toString() }
    List<String> errors = lines.findAll { it.startsWith("e: ") }
        .collect { it.replaceFirst(/^e: file:\/\/\S*?\/workspace\/[^\/]+\//, "e: ") }
    List<String> files = errors
        .collect { it.substring("e: ".length()).split(" ")[0].replaceFirst(/(:\d+)+$/, "") }
        .findAll { it ==~ /^[A-Za-z0-9_.\/-]+\.(kt|java)$/ }
        .unique()
    if (errors) {
        summary.addAll(errors.take(maxErrors))
        if (errors.size() > maxErrors) {
            summary.add("... and ${errors.size() - maxErrors} more errors".toString())
        }
    } else {
        summary.addAll(gradleFailureReason(log).readLines().findAll { it.trim() }.take(maxErrors))
    }
    return [summary: summary, files: files]
}

/**
 * Slack text that says what failed in the console log [logFile] and which commits last changed
 * the failing files. The commits are not proof of the cause: when two merge requests conflict,
 * the cause can be in a file that has no error.
 *
 * Returns an empty string when the details cannot be read, so that the failure message is still
 * sent.
 */
String buildFailureDetails(String logFile) {
    try {
        Map failure = parseBuildFailure(readFile(logFile), 5)
        String text = failure.summary ? "\n*What failed:*\n```\n${slackEscape(failure.summary.join("\n"))}\n```" : ""
        if (failure.files) {
            String paths = failure.files.collect { "'${it}'" }.join(" ")
            String commits = sh(
                script: "git log -n 3 --format='• `%h` %an: %s' -- ${paths} || true",
                returnStdout: true
            ).trim()
            if (commits) {
                text += "\n*Last commits that changed the failing files:*\n${slackEscape(commits)}"
            }
        }
        return text
    } catch (Exception e) {
        println("buildFailureDetails failed: ${firstLineOf(e.message)}")
        return ""
    }
}

/**
 * Escapes the characters that Slack reads as control characters, so that a compiler message such
 * as `List<String>` is shown as written and is not read as a link.
 */
String slackEscape(String text) {
    return (text ?: "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

return this


