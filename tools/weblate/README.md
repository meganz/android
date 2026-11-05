# Weblate string gate

New or changed strings in
`resources/string-resources/src/main/res/values/strings_shared.xml` must be uploaded to the
branch's Weblate component (`strings_shared-<sanitized-branch>`) **with a description and a
mapped screenshot** before the branch is pushed / the MR is merged. The `/mega:weblate` Claude Code
skill performs the full upload flow.

`weblate_gate.sh` verifies this and is enforced in two places:

| Where | How | On violation |
|---|---|---|
| Claude Code | `.claude/hooks/pre-push-weblate-gate.sh` intercepts `git push` | Push is denied with the report |
| Jenkins MR pipeline | `jenkinsfile/android_build_status.groovy`, stage **Weblate Strings Check** | Pipeline fails, report posted as MR comment |

Each string is uploaded once, by the change that introduces it (see "Strings of another change"
below).

Exempt branches: `develop`, `master`, `main`, `release/*`, `task/pre-release/*` (release MRs).
Verification problems (network, missing token) never hard-block: the hook downgrades to a
confirmation prompt and the CI stage posts a warning comment instead of failing.

## Manual run

Locally:

```bash
WEBLATE_TOKEN=<token> bash tools/weblate/weblate_gate.sh "$(git branch --show-current)"
```

On an MR: comment **`weblate_check`** (like `jenkins rebuild` / `code_review`) to re-run only
the Weblate Strings Check stage; it replies with an explicit pass/fail comment.

Exit codes: `0` pass · `1` violation · `2` cannot verify · `3` strings found only in another
component (stacked MR parent / already-released string).

## Strings of another change

A stacked MR branch contains the strings of every MR below it, but each string must be in the
Weblate component of the MR that introduces it only. Otherwise translators translate the same
string twice, in two components. `/mega:weblate` diffs against the MR target branch (the parent
branch of a stacked MR), so it uploads only the strings that the MR adds or changes.

In CI the base is the MR target, which is the parent branch for a stacked MR. If the branch
component holds a string that the MR does not add or change compared with that base, the gate
reports `NOT IN THIS CHANGE` and fails. The pre-push hook always diffs against `origin/develop`,
so it cannot see the stack parent and this check is reliable only in CI. The check also fires
for a string that the branch removed or renamed after the upload.

To fix it, delete the listed strings from the branch component: in Weblate, open each string in
the branch component and delete it (this needs the "Manage strings" permission), or ask the
Weblate translators to do it. Before deleting, check whether the string has translations in that
component. Translators sometimes work on the copy, so the translations may need to be copied to
the owning component first.

## Developer setup

The Weblate tooling lives in a separate repository cloned **inside** this repo at `transifex/`
(the path is gitignored):

```bash
git clone git@code.developers.mega.co.nz:mobile/android/transifex.git transifex
cp transifex/weblate/translate.json.example transifex/weblate/translate.json
```

Then edit `transifex/weblate/translate.json` and set `SOURCE_TOKEN` to your personal Weblate
API token: in Weblate (https://translate.developers.mega.co.nz) go to **Your profile → API
access** and copy the token. Without a token the hook can only ask you to confirm instead of
verifying. The hook uses the first token it finds:

1. `WEBLATE_TOKEN` in the environment that Claude Code was started with.
2. `transifex/weblate/translate.json` in the worktree the push runs in, then in the session's
   project directory.
3. `transifex/weblate/translate.json` in the main worktree. `transifex/` is gitignored, so a
   linked worktree (`git worktree add`) has no copy, and the hook reads the main worktree's.

Claude Code will prompt you once to approve the project hooks when they first appear or change
— that approval is what activates the push gate in your sessions.

## CI setup (one-time, Jenkins admin)

The **Weblate Strings Check** stage needs a Jenkins *Secret text* credential with ID
`WEBLATE_TOKEN` containing a Weblate API token (a service/bot account token is preferable to a
personal one). Create it under **Manage Jenkins → Credentials → Global**, matching how
`ANTHROPIC_API_KEY` is provisioned for the Code Review stage. Until the credential exists, the
stage reports "cannot verify" as a warning comment on every string-changing MR rather than
failing the pipeline.
