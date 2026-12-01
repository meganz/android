'''
Turns the triage.json that the /mega:triage-nightly-failure skill writes into the Slack reply
that android_device_test_triage.groovy posts in the thread of the nightly failure message.

The reply has one line per group of failures with the same cause, so that the people who read the
thread see first who must act. A regression always tells the reader to fix the code, never to
change the test, because a test change hides the defect that the test found. The reply always
says that a person must check the AI triage before acting on it.

Jira keys and commit hashes become links. The author of a suspect commit becomes a Slack mention
when the pipeline gives the Slack user of the author's email with --slack-user. A cause that an
open Jira ticket tracks links that ticket when the pipeline gives its key with --ticket.

Usage:
    python3 jenkinsfile/nightly_triage_slack.py <triage.json> --author-emails
    python3 jenkinsfile/nightly_triage_slack.py <triage.json> --job-url <url> [--blocks]
            [--slack-user <email>=<user id> ...] [--ticket <cause id>=<Jira key> ...]

--author-emails prints the email of each suspect and related commit author, one per line. Run it
in the repository, because it reads the emails with `git log`.

Without --blocks, prints the Slack message (Slack mrkdwn). With --blocks, prints a JSON object
{"text", "blocks"} for `slackSend(blocks: ...)`: one section block per line, because a section
holds at most 3000 characters, and the text of a legacy attachment is cut at about 1000.

Exits with 1 when the file is missing or is not a triage result, so that the pipeline posts its
"triage could not run" message instead.

Tests: python3 jenkinsfile/nightly_triage_slack_test/formatter_test.py
'''

import argparse
import json
import re
import subprocess
import sys

# Most important first, because the category decides who must act.
CATEGORY_ORDER = ["regression", "intentional", "flaky", "infrastructure", "unknown"]

# The report has the complete list, so a very long list is cut to keep the reply readable.
MAX_TESTS_PER_GROUP = 10
# A limit for text from the triage, so that one wrong value cannot fill the thread.
MAX_TEXT_LENGTH = 1000
# The Slack limit for the text of a section block.
MAX_SECTION_LENGTH = 3000

JIRA_BROWSE_URL = "https://jira.developers.mega.co.nz/browse/"
COMMIT_URL = "https://code.developers.mega.co.nz/mobile/android/android/-/commit/"

# Only the projects that android commits use, so that text such as "UTF-8" is not a link.
JIRA_KEY = re.compile(r"\b(?:AND|MEET|ATT|SDK|CC|TRAN)-\d+\b")
# A hash has at least one digit and one letter, so that words and numbers are not links.
COMMIT_HASH = re.compile(r"\b(?=[0-9a-f]*[0-9])(?=[0-9a-f]*[a-f])[0-9a-f]{7,40}\b")
TICKET_KEY = re.compile(r"^[A-Z][A-Z0-9]*-\d+$")
# Text that already is a link, a mention or code, which must not change.
PROTECTED = re.compile(r"(`[^`]*`|<[^>]*>)")


def escape(text):
    '''Escapes the three characters that Slack mrkdwn reads as control characters.'''
    return str(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def shorten(text, limit=MAX_TEXT_LENGTH):
    text = " ".join(str(text).split())
    return text if len(text) <= limit else text[:limit - 1].rstrip() + "…"


def git_output(*args):
    '''The output of a git command, or None when git fails (for example, an unknown commit).'''
    try:
        result = subprocess.run(["git", *args], capture_output=True, text=True, timeout=30)
    except (OSError, subprocess.SubprocessError):
        return None
    return result.stdout.strip() if result.returncode == 0 else None


def commit_exists(sha):
    return git_output("cat-file", "-e", f"{sha}^{{commit}}") is not None


def author_email(sha):
    return git_output("log", "-1", "--format=%ae", sha) or None


def commit_link(sha, label=None):
    return f"<{COMMIT_URL}{sha}|{label or sha[:10]}>"


def linkify(text, is_commit=commit_exists):
    '''
    Makes Jira keys and commit hashes in escaped text into Slack links. A hash becomes a link only
    when the repository has that commit, because a hex word can also be an ID or a color.
    '''
    def link_hash(match):
        sha = match.group(0)
        return commit_link(sha, sha) if is_commit(sha) else sha

    parts = PROTECTED.split(text)
    for index in range(0, len(parts), 2):
        part = JIRA_KEY.sub(lambda match: f"<{JIRA_BROWSE_URL}{match.group(0)}|{match.group(0)}>", parts[index])
        parts[index] = COMMIT_HASH.sub(link_hash, part)
    return "".join(parts)


def short_test_name(test):
    '''Maps "pkg.Class#method" to "Class.method", because the package adds no information here.'''
    cls, _, method = str(test).partition("#")
    cls = cls.rsplit(".", 1)[-1]
    return f"{cls}.{method}" if method else cls


def cause_of(failure, causes):
    '''
    The cause is the explicit `cause` when the skill gives one, then the summary of the shared
    cause, otherwise the last `evidence` entry: the skill lists the evidence from the observation
    to the conclusion.
    '''
    if failure.get("cause"):
        return failure["cause"]
    shared = causes.get(failure.get("cause_id")) or {}
    if shared.get("summary"):
        return shared["summary"]
    evidence = failure.get("evidence") or []
    return evidence[-1] if evidence else "no evidence given"


def group_key(failure):
    if failure.get("cause_id"):
        return ("cause", failure["cause_id"])
    suspect = failure.get("suspect") or {}
    fix = failure.get("fix") or {}
    return (failure.get("category") or "unknown", suspect.get("commit") or fix.get("summary") or str(failure.get("evidence")))


def group_failures(failures):
    groups = {}
    for failure in failures:
        groups.setdefault(group_key(failure), []).append(failure)
    order = {category: index for index, category in enumerate(CATEGORY_ORDER)}
    return sorted(groups.values(), key=lambda group: order.get(group[0].get("category"), len(order)))


class Formatter:

    def __init__(self, triage, job_url, mentions=None, is_commit=commit_exists, tickets=None):
        '''
        :param mentions: Slack user ID by full commit SHA, for the authors to mention.
        :param tickets: Jira key of the ticket that tracks a cause, by cause ID.
        :param is_commit: tells whether a hash in free text is a commit of the repository.
        '''
        self.triage = triage
        self.job_url = job_url
        self.mentions = mentions or {}
        self.is_commit = is_commit
        self.tickets = tickets or {}
        self.causes = {cause.get("id"): cause for cause in triage.get("causes") or [] if isinstance(cause, dict)}

    def text(self, value):
        return linkify(escape(shorten(value)), self.is_commit)

    def describe_suspect(self, suspect):
        sha = suspect.get("commit") or ""
        parts = [commit_link(sha)] if sha else []
        if suspect.get("subject"):
            parts.append(self.text(suspect["subject"]))
        text = " ".join(parts)
        if sha in self.mentions:
            text += f" by <@{self.mentions[sha]}>"
        elif suspect.get("author"):
            text += f" by {escape(suspect['author'])}"
        return text

    def action_of(self, failure):
        '''
        The action ignores `fix.kind` for a regression, so that a wrong `fix.kind` in the result
        can never make the reply ask for a test change.
        '''
        category = failure.get("category")
        suspect = failure.get("suspect")
        fix = failure.get("fix") or {}
        summary = self.text(fix.get("summary") or "")
        if category == "regression":
            if suspect:
                return f"Suspect: {self.describe_suspect(suspect)}. Fix the code; do not change the test."
            return "Fix the code; do not change the test."
        if category == "intentional":
            prefix = f"Changed on purpose by {self.describe_suspect(suspect)}. " if suspect else ""
            return f"{prefix}Proposed fix (test only): {summary or 'update the expectation of the test'}"
        if category == "flaky":
            return f"Proposed fix (test only): {summary or 'remove the race in the test'}"
        if category == "infrastructure":
            return "No code change: re-run, or report the node to the CI owner."
        return f"Open question: {summary}" if summary else "No code change until the open question is answered."

    def group_line(self, group):
        first = group[0]
        names = [short_test_name(failure.get("test")) for failure in group]
        shown = ", ".join(escape(name) for name in names[:MAX_TESTS_PER_GROUP])
        if len(names) > MAX_TESTS_PER_GROUP:
            shown += f" and {len(names) - MAX_TESTS_PER_GROUP} more"
        category = first.get("category") or "unknown"
        confidence = f" ({first['confidence']})" if first.get("confidence") else ""
        cause = self.text(cause_of(first, self.causes)).rstrip(".")
        line = f"• *{category}*{confidence}: {shown}. {cause}. {self.action_of(first)}"
        key = self.tickets.get(first.get("cause_id"))
        if key:
            line = line.rstrip(".") + f". Tracked in <{JIRA_BROWSE_URL}{key}|{key}>."
        return line

    def run_lines(self):
        run = self.triage.get("run") or {}
        lines = []
        for stall in run.get("stalled") or []:
            lines.append(f":warning: The {escape(stall.get('module'))} run stopped after "
                         f"{escape(stall.get('after'))}: {stall.get('not_started')} tests did not run. "
                         "Re-run the nightly to cover them.")
        for infra in run.get("infrastructure") or []:
            lines.append(f":warning: Infrastructure signature `{escape(infra.get('signature'))}` "
                         f"in {escape(infra.get('module'))}.")
        return lines

    def title(self, failures, groups):
        sha = self.triage.get("commit") or ""
        commit = commit_link(sha) if sha else "unknown commit"
        node = self.triage.get("node") or "unknown node"
        return (f":robot_face: AI triage of nightly build {self.triage.get('build')} ({commit}, {escape(node)}): "
                f"{len(failures)} failed test{'s' if len(failures) != 1 else ''}"
                f"{f' in {len(groups)} groups' if len(groups) > 1 else ''}")

    def lines(self):
        failures = self.triage.get("failures") or []
        groups = group_failures(failures)
        lines = [self.title(failures, groups)]
        lines += self.run_lines()
        lines += [self.group_line(group) for group in groups]
        if not failures and len(lines) == 1:
            lines.append("The triage found no failed test and no stalled run.")
        lines.append(f"_This is an AI triage. A person must check it before acting on it._ "
                     f"Details: <{self.job_url}|triage job>")
        return lines


def format_reply(triage, job_url, mentions=None, is_commit=commit_exists):
    return "\n".join(Formatter(triage, job_url, mentions, is_commit).lines())


def split_section(line, limit=MAX_SECTION_LENGTH):
    '''Splits a line that is longer than a section block at spaces outside links.'''
    chunks = []
    while len(line) > limit:
        cut = limit
        for match in PROTECTED.finditer(line):
            if match.start() < limit < match.end():
                cut = match.start()
                break
        space = line.rfind(" ", 0, cut)
        cut = space if space > 0 else cut
        chunks.append(line[:cut])
        line = line[cut:].lstrip()
    return chunks + [line] if line else chunks


def blocks_payload(lines):
    '''
    The `slackSend` blocks for the reply: one section per line, so that the reply is never cut.
    `text` is the notification text, which Slack shows when it cannot show the blocks.
    '''
    blocks = []
    for line in lines:
        for chunk in split_section(line):
            blocks.append({"type": "section", "text": {"type": "mrkdwn", "text": chunk}})
    return {"text": lines[0], "blocks": blocks}


def commits_to_mention(triage):
    '''The full SHA of each suspect and related commit, in order and without duplicates.'''
    shas = []
    for failure in triage.get("failures") or []:
        commits = [failure.get("suspect") or {}] + list(failure.get("related") or [])
        for commit in commits:
            sha = commit.get("commit") if isinstance(commit, dict) else None
            if sha and sha not in shas:
                shas.append(sha)
    return shas


def mentions_by_commit(triage, slack_users, email_of=author_email):
    '''Maps each suspect commit whose author email has a Slack user to that user ID.'''
    users = {email.lower(): user for email, user in slack_users.items()}
    mentions = {}
    for sha in commits_to_mention(triage):
        email = email_of(sha)
        if email and email.lower() in users:
            mentions[sha] = users[email.lower()]
    return mentions


def load_triage(path):
    with open(path, encoding="utf-8") as file:
        triage = json.load(file)
    if not isinstance(triage, dict) or "failures" not in triage or not isinstance(triage["failures"], list):
        raise ValueError(f"{path} is not a triage result: it has no failures list")
    return triage


def parse_tickets(values):
    '''Maps each cause ID to its Jira key. A value that is not a Jira key is ignored.'''
    tickets = {}
    for value in values or []:
        cause_id, _, key = value.partition("=")
        if cause_id and TICKET_KEY.match(key):
            tickets[cause_id] = key
    return tickets


def parse_slack_users(values):
    users = {}
    for value in values or []:
        email, _, user = value.partition("=")
        if email and user:
            users[email] = user
    return users


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("triage_json")
    parser.add_argument("--job-url")
    parser.add_argument("--blocks", action="store_true")
    parser.add_argument("--author-emails", action="store_true")
    parser.add_argument("--slack-user", action="append", metavar="EMAIL=USER_ID")
    parser.add_argument("--ticket", action="append", metavar="CAUSE_ID=JIRA_KEY")
    args = parser.parse_args(argv)
    try:
        triage = load_triage(args.triage_json)
    except (OSError, ValueError) as error:
        print(f"Cannot read the triage result: {error}", file=sys.stderr)
        return 1
    if args.author_emails:
        emails = []
        for sha in commits_to_mention(triage):
            email = author_email(sha)
            if email and email not in emails:
                emails.append(email)
        print("\n".join(emails))
        return 0
    if not args.job_url:
        parser.error("--job-url is required")
    mentions = mentions_by_commit(triage, parse_slack_users(args.slack_user))
    lines = Formatter(triage, args.job_url, mentions, tickets=parse_tickets(args.ticket)).lines()
    print(json.dumps(blocks_payload(lines)) if args.blocks else "\n".join(lines))
    return 0


if __name__ == "__main__":
    sys.exit(main())
