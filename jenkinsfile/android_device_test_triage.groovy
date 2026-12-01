/**
 * This script runs an AI triage of a failed nightly device test run and replies with the result
 * in the Slack thread of the failure message.
 *
 * android_device_test.groovy starts this job when the nightly run (Android-Device-Test-Nightly)
 * fails or aborts. This job runs Claude Code headless with the `/mega:triage-nightly-failure`
 * skill from the `android-process-skills` repository. The skill reads the uploaded report and
 * console log of the nightly build and the develop history, and writes
 * `build/nightly-triage/<build>/triage.json`. jenkinsfile/nightly_triage_slack.py turns that file
 * into the Slack reply. The job only triages: Claude Code gets read-only tools, plus write access
 * to the output folder, so it cannot change code, push, or create a merge request.
 *
 * The job always replies. If the triage fails, times out or writes no result, the reply says that
 * the triage could not run and links this build, because silence in the thread reads as "nothing
 * found".
 *
 * A cause that also failed in an earlier nightly build gets an open Jira ticket, because a Slack
 * reply alone does not give the failure an owner. jenkinsfile/nightly_triage_jira.py finds the
 * open ticket of the cause or creates one, assigned to the author of the related change, and the
 * reply links the ticket. A Jira error only removes the link from the reply.
 *
 * Jenkins setup (an admin must do these steps once):
 *
 *   1. Create the pipeline job Android-Device-Test-Nightly-Triage (`NIGHTLY_TRIAGE_JOB` in
 *      android_device_test.groovy) in the same folder as Android-Device-Test-Nightly, with "Pipeline script from SCM" on the android
 *      repository, branch develop, script path jenkinsfile/android_device_test_triage.groovy.
 *      The checkout must not be shallow, because the skill reads the develop history between two
 *      nightly builds. The job has no trigger of its own.
 *   2. Give the job the credentials that it reads: ANTHROPIC_API_KEY (the same secret text that
 *      the Ask AI job uses), Gitlab-Access-Token (to clone android-process-skills) and
 *      SLACK_CHANNEL_ANDROID_DEV_TEAM.
 *   3. The agents with the label NODE_LABELS must have Node.js 18 or newer with `npx` on the
 *      PATH below, network access to registry.npmjs.org and api.anthropic.com, and python3 3.9 or
 *      newer (the triage script uses `zoneinfo`).
 *   4. The Slack plugin must use a bot user token. With a webhook token, `slackSend` returns no
 *      `threadId`, and the reply goes to the dev team channel as a new message instead of a
 *      thread reply.
 *   5. Optional: give the Slack bot the `users:read.email` scope, so that the reply mentions the
 *      authors of the suspect commits. Without it, the reply shows their names.
 *   6. Give the job the Jira credentials of the shared Jira account that android_release.groovy
 *      uses: JIRA_TOKEN (personal access token) and JIRA_API_URL (the REST API root, which ends
 *      with /rest/api/2). Also create the secret text credential NIGHTLY_TRIAGE_JIRA_CONFIG. Its
 *      value is a JSON object, which is not in this file because the repository is public:
 *        {"project": "<project key>", "issue_type": "<issue type name>",
 *         "fields": {"<custom field ID>": {"value": "<option>"}},
 *         "fallback_assignee": "<Jira user name>"}
 *      "project" and "fallback_assignee" are required. "issue_type" is Story when it is not set.
 *      "fields" holds the other fields that the create screen of the project requires, and is
 *      empty when it is not set. The fallback assignee gets the tickets that have no clear owner
 *      and assigns them by hand. The account must be able to create and assign tickets in the
 *      project. If the credential is missing or not valid, the console log shows an error and the
 *      reply has no ticket links.
 *   7. Set the global environment variable NIGHTLY_TRIAGE_JIRA_MODE (Manage Jenkins > System >
 *      Global properties) to one of:
 *        off     no Jira calls.
 *        shadow  search for open tickets and link the ones found; log the tickets that the job
 *                would create, but create none. This is the value when the variable is not set.
 *        on      also create the missing tickets.
 *      Another value is the same as off, with a warning in the console log.
 */

/**
 * Agents that run the triage. The triage needs no emulator, so any Android Mac agent is enough.
 */
NODE_LABELS = 'mac-jenkins-slave-android'

/**
 * The nightly device test job, in the same folder as this job. The Jira ticket links its builds.
 */
NIGHTLY_JOB = 'Android-Device-Test-Nightly'

/**
 * The values of the global environment variable NIGHTLY_TRIAGE_JIRA_MODE, and the value when it is
 * not set. Shadow is the default, so that a new installation creates no ticket before a person
 * checks what the job would create.
 */
JIRA_MODES = ['off', 'shadow', 'on']
DEFAULT_JIRA_MODE = 'shadow'

/**
 * Claude Code version run with `npx`. The version is pinned so that a new release cannot change
 * the CLI flags or the tool permissions of a nightly run without a review.
 */
CLAUDE_CODE_VERSION = '2.1.326'

/**
 * Upper limits of one triage. The skill needs about 20 to 40 turns for a run with a few failures;
 * the limits stop a run that loops, so that it cannot hold the agent or spend without limit.
 */
CLAUDE_MAX_TURNS = 80
CLAUDE_TIMEOUT_MINUTES = 40
CLAUDE_MAX_BUDGET_USD = '15'

/**
 * Folder of the android-process-skills clone. The folder must be inside the workspace, because
 * Claude Code reads the skill and runs the triage script from it.
 */
SKILLS_DIR = '.process-skills'

/**
 * The JSON result of the headless Claude Code run, and the short report of the skill taken from it.
 */
CLAUDE_OUTPUT_FILE = 'claude_output.json'
TRIAGE_REPORT_FILE = 'triage_report.txt'

/**
 * Appended to the system prompt (`--append-system-prompt`). The rules are not in the prompt itself,
 * because Claude Code passes all text after the skill name to the skill as its arguments.
 */
TRIAGE_RULES = '''You run headless in a Jenkins job. Nobody can answer a question, so do not ask one.
Rules for this run:
- Triage only. Do not use --verify. Do not change source files, create branches, push, or create merge requests or Jira tickets.
- Run the triage script only as: python3 {script} <subcommand> ... Do not define the nt function, because only this exact command is allowed.
- origin/develop is already fetched. Do not run git fetch.
- Slack, Jira and GitLab tools are not available. Skip the search for open merge requests and Jira tickets, and say so in the report.
- Run each Bash command on its own, with paths relative to the workspace. Do not use cd, ";", "&&", redirection or heredocs, because the permission rules deny them.
- Write build/nightly-triage/{build}/triage.json with the Write tool, exactly as Step 8 of the skill says. It is the only file that you write.
- End with the short report of Step 8.'''

def common

pipeline {
    agent { label NODE_LABELS }
    parameters {
        string(name: 'NIGHTLY_BUILD', defaultValue: '', description: 'Build number of the failed Android-Device-Test-Nightly run')
        string(name: 'SLACK_THREAD', defaultValue: '', description: 'threadId of the Slack failure message. Empty: post to the dev team channel')
    }
    options {
        buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '30'))
        timeout(time: 60, unit: 'MINUTES')
    }
    environment {
        SLACK_CHANNEL_ANDROID_DEV_TEAM = credentials('SLACK_CHANNEL_ANDROID_DEV_TEAM')
        LC_ALL = 'en_US.UTF-8'
        LANG = 'en_US.UTF-8'
        PATH = "/opt/brew/bin:$PATH"
        // Claude Code reads its user settings and session files from here instead of the home
        // folder of the agent user, so that settings on the agent cannot add permissions.
        CLAUDE_CONFIG_DIR = "${WORKSPACE}/.claude-ci"
    }
    post {
        success {
            script {
                replyWithTriage()
            }
        }
        unsuccessful {
            script {
                replyInThread(triageNotRunMessage())
            }
        }
        cleanup {
            cleanWs(cleanWhenFailure: true)
        }
    }
    stages {
        stage('Prepare') {
            steps {
                script {
                    if (!(params.NIGHTLY_BUILD ==~ /\d+/)) {
                        error("NIGHTLY_BUILD must be a build number, got '${params.NIGHTLY_BUILD}'")
                    }
                    currentBuild.description = "Nightly #${params.NIGHTLY_BUILD}"
                    common = load('jenkinsfile/common.groovy')

                    // The empty credential.helper turns off the macOS keychain helper of the
                    // agent. It cannot open the locked keychain of the Jenkins user and prints
                    // "failed to get: -25308". The token comes from GIT_ASKPASS.
                    withCredentials([gitUsernamePassword(credentialsId: 'Gitlab-Access-Token', gitToolName: 'Default')]) {
                        sh """
                            if [ "\$(git rev-parse --is-shallow-repository)" = "true" ]; then
                                git -c credential.helper= fetch -q --unshallow origin
                            fi
                            git -c credential.helper= fetch -q origin +refs/heads/develop:refs/remotes/origin/develop
                        """
                    }
                    common.checkoutProcessSkill('triage-nightly-failure')
                }
            }
        }

        stage('Triage') {
            steps {
                script {
                    String triageScript = "${WORKSPACE}/${SKILLS_DIR}/plugins/mega/scripts/nightly_triage.py"
                    String rules = TRIAGE_RULES.replace('{script}', triageScript).replace('{build}', params.NIGHTLY_BUILD)
                    timeout(time: CLAUDE_TIMEOUT_MINUTES, unit: 'MINUTES') {
                        withCredentials([string(credentialsId: 'ANTHROPIC_API_KEY', variable: 'ANTHROPIC_API_KEY')]) {
                            // The prompt and the rules go through the environment, so that the
                            // shell does not read their quotes and dashes.
                            withEnv(["TRIAGE_PROMPT=/mega:triage-nightly-failure ${params.NIGHTLY_BUILD}", "TRIAGE_RULES=${rules}"]) {
                                sh claudeCommand(triageScript)
                            }
                        }
                    }

                    Map result = parseJson(readFile(CLAUDE_OUTPUT_FILE))
                    writeFile(file: TRIAGE_REPORT_FILE, text: (result.result ?: '') as String)
                    println("Claude Code: ${result.num_turns} turns, ${result.total_cost_usd} USD, subtype ${result.subtype}")
                    if (result.is_error) {
                        error("Claude Code ended with an error: ${result.subtype}")
                    }
                    if (!fileExists(triageJsonPath())) {
                        error("Claude Code ended without writing ${triageJsonPath()}")
                    }
                }
            }
            post {
                always {
                    archiveArtifacts(
                            artifacts: "${CLAUDE_OUTPUT_FILE},${TRIAGE_REPORT_FILE},build/nightly-triage/${params.NIGHTLY_BUILD}/*.json",
                            allowEmptyArchive: true,
                    )
                }
            }
        }
    }
}

/**
 * The headless Claude Code command line.
 *
 * `--bare` stops the hooks and the CLAUDE.md of the android repository, which are written for a
 * developer machine, and makes Claude Code read only `ANTHROPIC_API_KEY`. `--tools` limits the
 * available tools, `--allowedTools` approves the read-only ones and the triage script, and
 * `--permission-mode dontAsk` denies every other call instead of waiting for an answer.
 * Write access is only for the output folder of the skill.
 *
 * @param triageScript absolute path of nightly_triage.py
 */
private String claudeCommand(String triageScript) {
    List<String> allowedTools = [
            'Read',
            'Grep',
            'Glob',
            'Skill',
            "Bash(python3 ${triageScript}:*)",
            'Bash(git log:*)',
            'Bash(git show:*)',
            'Bash(git diff:*)',
            'Bash(git blame:*)',
            'Bash(git rev-parse:*)',
            'Bash(git merge-base:*)',
            'Bash(git ls-files:*)',
            'Bash(git grep:*)',
            'Bash(grep:*)',
            'Bash(head:*)',
            'Bash(tail:*)',
            'Bash(wc:*)',
            'Bash(ls:*)',
            "Edit(/${WORKSPACE}/build/nightly-triage/**)",
    ]
    return "npx --yes @anthropic-ai/claude-code@${CLAUDE_CODE_VERSION} --print --bare" +
            " --plugin-dir '${WORKSPACE}/${SKILLS_DIR}/plugins/mega'" +
            " --tools 'Read,Grep,Glob,Bash,Write,Edit,Skill'" +
            " --allowedTools ${quoteAll(allowedTools)}" +
            " --permission-mode dontAsk" +
            " --strict-mcp-config" +
            " --no-session-persistence" +
            " --max-turns ${CLAUDE_MAX_TURNS}" +
            " --max-budget-usd ${CLAUDE_MAX_BUDGET_USD}" +
            " --output-format json" +
            " --append-system-prompt \"\$TRIAGE_RULES\"" +
            " \"\$TRIAGE_PROMPT\"" +
            " > ${CLAUDE_OUTPUT_FILE}"
}

/**
 * Single-quote each value for the shell and join them with spaces.
 */
private String quoteAll(List<String> values) {
    List<String> quoted = []
    for (int i = 0; i < values.size(); i++) {
        quoted.add("'${values[i]}'")
    }
    return quoted.join(' ')
}

/**
 * Parse a JSON object.
 *
 * The method is `@NonCPS` because Jenkins saves the pipeline state at each step, and
 * JsonSlurperClassic is not serializable. If the parser exists while a step such as `readFile`
 * runs, the build fails with NotSerializableException. The returned HashMap is serializable.
 *
 * @param text JSON text of an object
 */
@NonCPS
private Map parseJson(String text) {
    return new groovy.json.JsonSlurperClassic().parseText(text) as Map
}

/**
 * Path of the triage result that the skill writes, relative to the workspace.
 */
private String triageJsonPath() {
    return "build/nightly-triage/${params.NIGHTLY_BUILD}/triage.json"
}

/**
 * Format the triage result and reply with it. If the result cannot be formatted, reply with the
 * "could not run" message instead, so that the thread always gets a reply.
 *
 * The reply uses section blocks, because Slack cuts the text of a legacy attachment (the
 * `color` message) at about 1000 characters. If Slack does not accept the blocks, the reply is
 * posted again as plain text.
 */
private void replyWithTriage() {
    Map reply = null
    try {
        String output = sh(
                script: "python3 jenkinsfile/nightly_triage_slack.py '${triageJsonPath()}' --job-url '${env.BUILD_URL}' --blocks" +
                        slackUserArguments() + ticketArguments(),
                returnStdout: true,
        ).trim()
        reply = parseJson(output)
    } catch (Exception e) {
        println("[WARNING] Failed to format the triage result: ${e.message}")
    }
    if (reply == null) {
        replyInThread(triageNotRunMessage())
        return
    }
    def response = slackSend(channel: replyChannel(), message: reply.text as String, blocks: reply.blocks)
    if (response == null) {
        println("[WARNING] Slack did not accept the reply blocks, so the reply is posted as text")
        replyInThread(textOfBlocks(reply.blocks as List))
    }
}

/**
 * The `--slack-user` arguments that let the formatter mention the authors of the suspect
 * commits. `slackUserIdFromEmail` needs the `users:read.email` scope of the Slack bot. Without
 * it, or for an author without a Slack user, the reply shows the author's name.
 */
private String slackUserArguments() {
    String arguments = ""
    try {
        String emails = sh(
                script: "python3 jenkinsfile/nightly_triage_slack.py '${triageJsonPath()}' --author-emails",
                returnStdout: true,
        ).trim()
        for (String email : emails.split("\n")) {
            if (!(email ==~ /[^'\s]+@[^'\s]+/)) {
                continue
            }
            String user = slackUserIdFromEmail(email)
            if (user) {
                arguments += " --slack-user '${email}=${user}'"
            }
        }
    } catch (Exception e) {
        println("[WARNING] Failed to find the Slack users of the suspect authors: ${e.message}")
    }
    return arguments
}

/**
 * The `--ticket` arguments that let the formatter link the Jira ticket of each cause that also
 * failed in an earlier nightly build. nightly_triage_jira.py finds or creates the tickets. A
 * ticket that the shadow mode would create has no key, so it gets no link. A Jira error gives no
 * arguments, so that the reply is posted without the links.
 */
private String ticketArguments() {
    String mode = jiraMode()
    if (mode == 'off') {
        return ""
    }
    String arguments = ""
    try {
        String output
        withCredentials([
                string(credentialsId: 'JIRA_TOKEN', variable: 'JIRA_TOKEN'),
                string(credentialsId: 'JIRA_API_URL', variable: 'JIRA_API_URL'),
                string(credentialsId: 'NIGHTLY_TRIAGE_JIRA_CONFIG', variable: 'NIGHTLY_TRIAGE_JIRA_CONFIG'),
        ]) {
            output = sh(
                    script: "python3 jenkinsfile/nightly_triage_jira.py '${triageJsonPath()}' --mode ${mode}" +
                            " --nightly-job-url '${nightlyJobUrl()}' --triage-job-url '${env.BUILD_URL}'",
                    returnStdout: true,
            ).trim()
        }
        Map tickets = parseJson(output)
        for (String causeId : tickets.keySet()) {
            Map ticket = tickets[causeId] as Map
            String key = ticket.key as String
            boolean linked = ticket.action == 'found' || ticket.action == 'created'
            if (!linked || !key) {
                continue
            }
            // The values go into a shell command, so only plain IDs and Jira keys are used.
            if (causeId ==~ /[A-Za-z0-9._-]+/ && key ==~ /[A-Z][A-Z0-9]*-\d+/) {
                arguments += " --ticket '${causeId}=${key}'"
            } else {
                println("[WARNING] The reply does not link ticket '${key}' of cause '${causeId}', because the cause ID or the key has unsafe characters")
            }
        }
    } catch (Exception e) {
        println("[WARNING] Failed to find or create the Jira tickets of the repeated causes: ${e.message}")
    }
    return arguments
}

/**
 * The value of the global environment variable NIGHTLY_TRIAGE_JIRA_MODE. An unknown value turns
 * the Jira calls off, because a typing error must not create tickets.
 */
private String jiraMode() {
    String mode = (env.NIGHTLY_TRIAGE_JIRA_MODE ?: '').trim().toLowerCase()
    if (!mode) {
        return DEFAULT_JIRA_MODE
    }
    if (!JIRA_MODES.contains(mode)) {
        println("[WARNING] Unknown NIGHTLY_TRIAGE_JIRA_MODE '${mode}', so the Jira tickets are off. Use one of ${JIRA_MODES}")
        return 'off'
    }
    return mode
}

/**
 * URL of NIGHTLY_JOB, from the URL of this job, because both jobs are in the same folder.
 */
private String nightlyJobUrl() {
    return (env.JOB_URL as String).replaceFirst(/[^\/]+\/?$/, "${NIGHTLY_JOB}/")
}

/**
 * The text of the section blocks, one block per line.
 */
@NonCPS
private String textOfBlocks(List blocks) {
    return blocks.collect { it.text.text }.join("\n")
}

/**
 * The thread of the nightly failure message. Without a thread, the dev team channel, where the
 * failure message is.
 */
private String replyChannel() {
    return params.SLACK_THREAD ?: env.SLACK_CHANNEL_ANDROID_DEV_TEAM
}

/**
 * Reply in the thread with plain text. The message has no `color`, because Slack posts a colored
 * message as a legacy attachment and cuts its text.
 *
 * @param message the Slack message
 */
private void replyInThread(String message) {
    slackSend(channel: replyChannel(), message: message)
}

/**
 * The reply when the triage did not produce a result.
 */
private String triageNotRunMessage() {
    return ":robot_face: The AI triage of nightly build ${params.NIGHTLY_BUILD} could not run. " +
            "See <${env.BUILD_URL}|the triage job>."
}
