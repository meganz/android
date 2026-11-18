'''
Turns the triage.json that the /mega:triage-nightly-failure skill writes into the Slack reply
that android_device_test_triage.groovy posts in the thread of the nightly failure message.

The reply has one line per group of failures with the same cause, so that the people who read the
thread see first who must act. A regression always tells the reader to fix the code, never to
change the test, because a test change hides the defect that the test found. The reply always
says that a person must check the AI triage before acting on it.

Usage:
    python3 jenkinsfile/nightly_triage_slack.py <triage.json> --job-url <url>

Prints the Slack message (Slack mrkdwn) on stdout. Exits with 1 when the file is missing or is
not a triage result, so that the pipeline posts its "triage could not run" message instead.

Tests: python3 jenkinsfile/nightly_triage_slack_test/formatter_test.py
'''

import argparse
import json
import sys

# Most important first, because the category decides who must act.
CATEGORY_ORDER = ["regression", "intentional", "flaky", "infrastructure", "unknown"]

# Slack shows a long list of test names as a wall of text; the report has the complete list.
MAX_TESTS_PER_GROUP = 3
MAX_TEXT_LENGTH = 220


def escape(text):
    '''Escapes the three characters that Slack mrkdwn reads as control characters.'''
    return str(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def shorten(text, limit=MAX_TEXT_LENGTH):
    text = " ".join(str(text).split())
    return text if len(text) <= limit else text[:limit - 1].rstrip() + "…"


def short_test_name(test):
    '''Maps "pkg.Class#method" to "Class.method", because the package adds no information here.'''
    cls, _, method = str(test).partition("#")
    cls = cls.rsplit(".", 1)[-1]
    return f"{cls}.{method}" if method else cls


def cause_of(failure):
    '''
    The cause is the explicit `cause` when the skill gives one, otherwise the last `evidence`
    entry: the skill lists the evidence from the observation to the conclusion.
    '''
    if failure.get("cause"):
        return failure["cause"]
    evidence = failure.get("evidence") or []
    return evidence[-1] if evidence else "no evidence given"


def group_key(failure):
    suspect = failure.get("suspect") or {}
    fix = failure.get("fix") or {}
    return (failure.get("category") or "unknown", suspect.get("commit") or fix.get("summary") or cause_of(failure))


def group_failures(failures):
    groups = {}
    for failure in failures:
        groups.setdefault(group_key(failure), []).append(failure)
    order = {category: index for index, category in enumerate(CATEGORY_ORDER)}
    return sorted(groups.values(), key=lambda group: order.get(group[0].get("category"), len(order)))


def describe_suspect(suspect):
    commit = (suspect.get("commit") or "")[:10]
    subject = suspect.get("subject") or ""
    author = suspect.get("author")
    text = " ".join(part for part in [commit, subject] if part)
    if author:
        text += f" by {author}"
    return escape(shorten(text))


def action_of(failure):
    '''
    The action ignores `fix.kind` for a regression, so that a wrong `fix.kind` in the result can
    never make the reply ask for a test change.
    '''
    category = failure.get("category")
    suspect = failure.get("suspect")
    fix = failure.get("fix") or {}
    summary = escape(shorten(fix.get("summary") or ""))
    if category == "regression":
        if suspect:
            return f"Suspect: {describe_suspect(suspect)}. Fix the code; do not change the test."
        return "Fix the code; do not change the test."
    if category == "intentional":
        prefix = f"Changed on purpose by {describe_suspect(suspect)}. " if suspect else ""
        return f"{prefix}Proposed fix (test only): {summary or 'update the expectation of the test'}"
    if category == "flaky":
        return f"Proposed fix (test only): {summary or 'remove the race in the test'}"
    if category == "infrastructure":
        return "No code change: re-run, or report the node to the CI owner."
    return f"Open question: {summary}" if summary else "No code change until the open question is answered."


def group_line(group):
    first = group[0]
    names = [short_test_name(failure.get("test")) for failure in group]
    shown = ", ".join(escape(name) for name in names[:MAX_TESTS_PER_GROUP])
    if len(names) > MAX_TESTS_PER_GROUP:
        shown += f" and {len(names) - MAX_TESTS_PER_GROUP} more"
    category = first.get("category") or "unknown"
    confidence = f" ({first['confidence']})" if first.get("confidence") else ""
    cause = escape(shorten(cause_of(first)).rstrip("."))
    return f"• *{category}*{confidence}: {shown}. {cause}. {action_of(first)}"


def run_lines(run):
    lines = []
    for stall in run.get("stalled") or []:
        lines.append(f":warning: The {escape(stall.get('module'))} run stopped after "
                     f"{escape(stall.get('after'))}: {stall.get('not_started')} tests did not run. "
                     "Re-run the nightly to cover them.")
    for infra in run.get("infrastructure") or []:
        lines.append(f":warning: Infrastructure signature `{escape(infra.get('signature'))}` "
                     f"in {escape(infra.get('module'))}.")
    return lines


def format_reply(triage, job_url):
    failures = triage.get("failures") or []
    groups = group_failures(failures)
    commit = (triage.get("commit") or "unknown commit")[:10]
    node = triage.get("node") or "unknown node"
    title = (f":robot_face: AI triage of nightly build {triage.get('build')} ({commit}, {escape(node)}): "
             f"{len(failures)} failed test{'s' if len(failures) != 1 else ''}"
             f"{f' in {len(groups)} groups' if len(groups) > 1 else ''}")
    lines = [title]
    lines += run_lines(triage.get("run") or {})
    lines += [group_line(group) for group in groups]
    if not failures and len(lines) == 1:
        lines.append("The triage found no failed test and no stalled run.")
    lines.append(f"_This is an AI triage. A person must check it before acting on it._ "
                 f"Details: <{job_url}|triage job>")
    return "\n".join(lines)


def load_triage(path):
    with open(path, encoding="utf-8") as file:
        triage = json.load(file)
    if not isinstance(triage, dict) or "failures" not in triage or not isinstance(triage["failures"], list):
        raise ValueError(f"{path} is not a triage result: it has no failures list")
    return triage


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("triage_json")
    parser.add_argument("--job-url", required=True)
    args = parser.parse_args(argv)
    try:
        triage = load_triage(args.triage_json)
    except (OSError, ValueError) as error:
        print(f"Cannot read the triage result: {error}", file=sys.stderr)
        return 1
    print(format_reply(triage, args.job_url))
    return 0


if __name__ == "__main__":
    sys.exit(main())
