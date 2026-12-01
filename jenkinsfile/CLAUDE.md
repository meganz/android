# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

This directory contains Jenkins CI/CD pipeline scripts (Groovy) for the MEGA Android app. These scripts run on Jenkins and are not executed locally. All pipelines are designed to run on Mac Jenkins agents with a specific toolchain at `/opt/buildtools/`.

## File Roles

| File | Purpose |
|------|---------|
| `common.groovy` | Shared utility library loaded by all other pipelines via `load('jenkinsfile/common.groovy')` |
| `android_build_status.groovy` | CI pipeline — runs on every MR push; builds GMS+QA APKs, unit tests with coverage, and lint in parallel. It uses `agent none`: each stage acquires its own agent and the post block acquires one at the end. Every Mac agent has one executor, so a top-level agent held while stages wait for theirs lets builds deadlock — do not add one back |
| `android_upload.groovy` | CD pipeline — triggered by MR comments (`deliver_qa`, `upload_coverage`) or push to develop |
| `android_device_test.groovy` | Device test pipeline — runs the instrumented tests and the accessibility checks of **every** module that owns `src/androidTest` sources, on a Gradle Managed Device. The modules are listed by `./gradlew printDeviceTestModules`, not written down in the script. Shared by two jobs: the MR job (`device_test` MR comment, builds the MR source branch) and the nightly job (builds develop, its 4am schedule configured in the job, not in the script). Test: `device_test_modules_test/parser_test.groovy` |
| `android_device_test_triage.groovy` | AI triage job (Android-Device-Test-Nightly-Triage) — started by a failed or aborted nightly device test run; runs Claude Code headless with the `/mega:triage-nightly-failure` skill and replies in the Slack thread of the failure message. `nightly_triage_slack.py` formats the reply. `nightly_triage_jira.py` finds or creates the Jira ticket of each cause that also failed in an earlier nightly build (global env `NIGHTLY_TRIAGE_JIRA_MODE`: off, shadow (default) or on), and the reply links it. The Jira project, issue type, extra create fields and fallback assignee come from the secret text credential `NIGHTLY_TRIAGE_JIRA_CONFIG`, a JSON object `{"project": "<project key>", "issue_type": "<issue type name>", "fields": {<other required create fields>}, "fallback_assignee": "<Jira user name>"}` (`issue_type` defaults to Story, `fields` to {}). Keep these values out of the repository, because it is public. A missing or invalid config logs an error and gives no ticket links. The script de-duplicates by the label `ndt-<Class.method>` of each failed test Tests: `python3 jenkinsfile/nightly_triage_slack_test/formatter_test.py` and `python3 jenkinsfile/nightly_triage_slack_test/jira_test.py` |
| `android_release.groovy` | CD release pipeline — triggered by MR comments on `release/*` branches (`deliver_appStore`, `upload_symbol`, etc.) |
| `android_release_internal.groovy` | Scheduled daily CD — builds and uploads to Google Play Internal + Firebase |
| `android_release_internal_app_sharing.groovy` | CD pipeline — triggered by `deliver_internalAppSharing` MR comment |
| `android_promote.groovy` | Manual promotion pipeline — promotes builds between Play Store tracks (Alpha→Beta→Production) |
| `android_abort_merged_mr.groovy` | Webhook job without an agent — when a merge request is merged, stops the queued and running builds of its `MR-<iid>` branch job. Test: `abort_merged_mr_test/filter_test.groovy` |
| `android_lint_and_warning.groovy` | Weekly lint + build warnings report pipeline, posts to Slack |
| `default_release_notes.json` | Default release notes for internal builds |

## Architecture

### Pipeline trigger pattern

All pipelines check trigger conditions using `env.gitlabTriggerPhrase` and `env.gitlabActionType`. Stages are guarded by `when { expression { ... } }` blocks that call `triggered*()` helper functions. This allows a single pipeline script to handle multiple commands.

### common.groovy usage

Every pipeline loads `common.groovy` as a shared library:
```groovy
common = load('jenkinsfile/common.groovy')
```
`common.groovy` must end with `return this` so it can be loaded as an object.

### Claude skills (`android-process-skills`)

The Code Review and Ask AI stages prompt Claude with a `SKILL.md` that lives in
`mobile/android/android-process-skills`, not in this repository. `common.checkoutProcessSkill(name)`
shallow-clones that repo's `main` into `$WORKSPACE/.process-skills` and returns the path of
`plugins/mega/skills/<name>/SKILL.md`. Editing a prompt therefore means a push to that repo, not an
MR here.

### Shared library (`jenkins-android-shared-lib`)

Some pipelines also use `@Library('jenkins-android-shared-lib') _` which provides a `util` global object with methods like `util.useArtifactory()`, `util.useGitLab()`, `util.useGpg()`, `util.failPipeline()`.

### Version code scheme

`APK_VERSION_CODE_FOR_CD` is generated as `new Date().format('yyDDDHHmm', TimeZone.getTimeZone("GMT"))`. Version names come from Gradle tasks (`printAppVersionName`, `printAppVersionNameChannel`, `printAppGitHash`).

### Key Gradle tasks invoked by pipelines

- `./gradlew app:assembleGmsDebug` — debug APK
- `./gradlew app:assembleGmsRelease` — release APK
- `./gradlew app:assembleGmsQa` — QA APK
- `./gradlew app:bundleGmsRelease` — release AAB
- `./gradlew lint` — lint all modules (uses `lint.xml` renamed from `custom_lint.xml`)
- `./gradlew runAllUnitTestsWithCoverage` — all unit tests with coverage
- `./gradlew collectCoverage --modules "..." --html-output coverage.html` — coverage report
- `./gradlew generateLintReport --lint-results <file> --target-file <file>` — parse lint XML to JSON
- `./gradlew printSubprojectPaths` — list all module paths
- `./gradlew printModulesWithUnitTest` — list modules with unit tests
- `./gradlew printDeviceTestModules` — list the modules with instrumented tests, with the managed device task, the accessibility check task and the output folders of each

### SDK submodules

The SDK lives at `sdk/src/main/jni/mega/sdk` and MEGAchat at `sdk/src/main/jni/megachat/sdk`. Both are git submodules. Prebuilt-SDK publishing is handled by the separate `build sdk-aar` command (SDK repo / its own Jenkins job), not by these pipelines.

### Artifact storage

All build artifacts are uploaded to an internal Artifactory instance (`env.ARTIFACTORY_BASE_URL`). Pipeline logs, lint reports, unit test results, APKs, and AABs all go to different paths under `android-mega/`.

### MR communication

Results are posted back to GitLab MR comments via `common.sendToMR()` which calls the GitLab API (`/api/v4/projects/199/merge_requests/{mrNumber}/notes`). Slack notifications use the `slackSend` Jenkins plugin.

### Build environment (Mac agents)

```
NDK_ROOT = /opt/buildtools/android-sdk/ndk/27.1.12297006
JAVA_HOME = /opt/buildtools/zulu25.36.205-ca-jdk25.0.4.1-macosx/Contents/Home
ANDROID_HOME = /opt/buildtools/android-sdk
```
