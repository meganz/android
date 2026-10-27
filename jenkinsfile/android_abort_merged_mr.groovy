/**
 * Stops the MR build of a merge request when the merge request is merged.
 *
 * "Rebase without pipeline" in GitLab still sends a webhook, so the MR build starts a full build
 * that nobody reads after the merge. The GitLab trigger of this job is set in the job
 * configuration, like the triggers of the other GitLab jobs: "Accepted Merge Request Events" only.
 * On a merge in the android project, the job aborts the running builds and cancels the queued
 * builds of the `MR-<iid>` branch job. The MR build pipeline does not change: an aborted build
 * skips its `failure` post section, so no "Build Failed" comment goes to the merge request.
 *
 * The job uses no agent. The pipeline runs on a flyweight executor of the controller, so it starts
 * also when all agents are busy. This needs "Lightweight checkout" in the job configuration.
 *
 * The "Branch Specifier" of the job must be the fixed branch `refs/heads/develop`, not
 * `origin/${gitlabSourceBranch}` like in the other GitLab jobs. The job reads this script at the
 * moment the merge request is merged, and the source branch of the merge request is usually
 * deleted by the merge, so a checkout of the source branch fails before the script runs.
 *
 * The Jenkins API calls in the @NonCPS methods need script approval.
 */

/**
 * When true, the job only logs the builds that it would stop. Set it to true again to check a
 * change to the job without stopping any build.
 */
DRY_RUN = false

ANDROID_PROJECT_ID = "199"

/**
 * The multibranch job that runs android_build_status.groovy for each merge request.
 */
MR_BUILD_JOB = "Android-MR-Status"

pipeline {
    agent none
    options {
        buildDiscarder(logRotator(numToKeepStr: '200'))
        timeout(time: 5, unit: 'MINUTES')
    }
    stages {
        stage('Stop MR build') {
            steps {
                script {
                    if (!isMergeOfAndroidProject(env.gitlabActionType, env.gitlabMergeRequestState, env.gitlabMergeRequestTargetProjectId)) {
                        println("Not a merge in the android project: ${env.gitlabActionType} ${env.gitlabMergeRequestState} ${env.gitlabMergeRequestTargetProjectId}")
                        return
                    }
                    String branchJobName = mergeRequestBranchJobName(env.gitlabMergeRequestIid)
                    if (branchJobName == null) {
                        println("Merge request iid is not a number: ${env.gitlabMergeRequestIid}")
                        return
                    }
                    println("Merge request !${env.gitlabMergeRequestIid} merged at ${env.gitlabMergeRequestLastCommit}, dry run: ${DRY_RUN}")
                    println(stopBuilds(MR_BUILD_JOB, branchJobName, DRY_RUN).join("\n"))
                }
            }
        }
    }
}

/**
 * The GitLab plugin sets the action type MERGE for every merge request event, so only the state
 * tells a merge from other events. The check is necessary because a wrong trigger setting or a
 * manual run can start the job for an event that is not a merge.
 */
boolean isMergeOfAndroidProject(String actionType, String mergeRequestState, String projectId) {
    return actionType == "MERGE" && mergeRequestState == "merged" && projectId == ANDROID_PROJECT_ID
}

/**
 * @return The name of the branch job that the multibranch job creates for the merge request, or
 * null when the iid is not a number. A value from the payload must not change the job path.
 */
String mergeRequestBranchJobName(String iid) {
    return iid ==~ /\d+/ ? "MR-${iid}" : null
}

/**
 * Cancels the queued builds and aborts the running builds of one branch job.
 *
 * @return One line for each build that was stopped, or that would be stopped in a dry run.
 */
@NonCPS
List<String> stopBuilds(String multibranchJobPath, String branchJobName, boolean dryRun) {
    String verb = dryRun ? "Would stop" : "Stopped"
    def jenkinsInstance = jenkins.model.Jenkins.get()
    def job = jenkinsInstance.getItemByFullName("${multibranchJobPath}/${branchJobName}", hudson.model.Job)
    if (job == null) {
        return ["${branchJobName} not found"]
    }

    List<String> report = []
    def queue = jenkinsInstance.getQueue()
    queue.getItems().findAll { it.task == job }.each { item ->
        if (!dryRun) {
            queue.cancel(item)
        }
        report << "${verb} queued ${branchJobName} (queue item ${item.getId()})"
    }
    job.getBuilds().findAll { it.isBuilding() }.each { run ->
        def executor = run.getExecutor()
        if (executor == null) {
            report << "${branchJobName} #${run.getNumber()} is running but has no executor"
            return
        }
        if (!dryRun) {
            executor.interrupt(hudson.model.Result.ABORTED)
        }
        report << "${verb} running ${branchJobName} #${run.getNumber()}"
    }
    if (report.isEmpty()) {
        report << "${branchJobName} has no queued or running build"
    }
    return report
}
