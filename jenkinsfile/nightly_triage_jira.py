'''
Makes sure that an open Jira ticket tracks each cause of the nightly device test triage that also
failed in an earlier nightly build. android_device_test_triage.groovy runs it before it formats
the Slack reply, and gives the ticket keys to nightly_triage_slack.py with --ticket.

A cause that fails on more than one night needs an owner, because a Slack reply alone was read and
forgotten night after night. The script does not track a cause that fails for the first time,
because a single failure can be flaky and the Slack reply is enough for it.

For each cause that repeats:
  1. It searches the project for an open ticket with the label nightly-device-test and the label
     of one of the failed tests (see test_label). If it finds one, it uses that ticket and does
     not change it.
  2. Otherwise it creates a ticket with these labels. The assignee is the author of the related
     change: the suspect commit, else the first related commit. If there is no related commit or
     Jira has no unique user with the author's email, the assignee is the fallback assignee of the
     configuration, who assigns the ticket by hand.

Modes:
  shadow  searches, and logs the ticket that it would create, but creates nothing.
  on      also creates the tickets.
  off     does nothing.

Usage:
    python3 jenkinsfile/nightly_triage_jira.py <triage.json> --mode shadow|on
            [--nightly-job-url <url of the nightly job>] [--triage-job-url <url of this build>]

Environment: JIRA_API_URL (the REST API root, which ends with /rest/api/2), JIRA_TOKEN (a
personal access token, sent as a Bearer token) and NIGHTLY_TRIAGE_JIRA_CONFIG. Run it in the
repository, because it reads the author emails with `git log`.

NIGHTLY_TRIAGE_JIRA_CONFIG is a JSON object. Its values are not in the repository, because the
repository is public:
    {"project": "<project key>", "issue_type": "<issue type name>",
     "fields": {<other fields that the create screen requires>},
     "fallback_assignee": "<Jira user name>"}
"project" and "fallback_assignee" are required. "issue_type" is "Story" when it is not set, and
"fields" is {} when it is not set. If the configuration is missing or not valid, the script logs
an error, makes no Jira call and prints {}, so that the Slack reply is posted without links.

Prints a JSON object {cause_id: {"key", "action", "assignee"}} with "action" one of "found",
"created" and "would_create" ("key" is null for "would_create"). The log goes to stderr. A Jira
error for a cause only removes that cause from the result, so that the Slack reply is still posted.

Tests: python3 jenkinsfile/nightly_triage_slack_test/jira_test.py
'''

import argparse
import http.client
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

import nightly_triage_slack as slack

CONFIG_ENV = "NIGHTLY_TRIAGE_JIRA_CONFIG"
DEFAULT_ISSUE_TYPE = "Story"
LABEL = "nightly-device-test"
TEST_LABEL_PREFIX = "ndt-"
# Jira rejects a label that is longer than 255 characters.
MAX_LABEL_LENGTH = 255

SUMMARY_PREFIX = "Nightly device test: "
MAX_SUMMARY_LENGTH = 120
# A cause can have many failed tests. The first ones are enough to find its ticket, and a short
# query stays below the URL length limit of the server. The ticket gets the labels of the same
# tests, so that a later search finds it.
MAX_TEST_LABELS = 10
HTTP_TIMEOUT_SECONDS = 30

# Characters that Jira wiki markup reads as links, macros, tables, bold, italics, superscript,
# subscript or images in free text. "-" stays, so that Jira still links the Jira keys in the text.
WIKI_MARKUP = re.compile(r"([\\\[\]{}|*_^~!])")
# A Jira label cannot contain spaces. Only these characters are kept, so that the label of a test
# is the same in every run and is safe in JQL.
LABEL_UNSAFE = re.compile(r"[^A-Za-z0-9_.$-]")
# A commit SHA from the triage result goes into a link and into a `git log` argument, so only a
# hex hash is accepted.
COMMIT_SHA = re.compile(r"^[0-9a-f]{7,40}$", re.IGNORECASE)
NOFORMAT = re.compile(r"\{noformat\}", re.IGNORECASE)


class JiraError(Exception):

    def __init__(self, message, status=None):
        '''
        :param status: the HTTP status of the response, or None when the request got no HTTP
            response.
        '''
        super().__init__(message)
        self.status = status


class ConfigError(Exception):
    pass


class Config:

    def __init__(self, project, fallback_assignee, issue_type=DEFAULT_ISSUE_TYPE, fields=None):
        self.project = project
        self.fallback_assignee = fallback_assignee
        self.issue_type = issue_type
        self.fields = fields or {}


def parse_config(text):
    '''Reads the JSON value of NIGHTLY_TRIAGE_JIRA_CONFIG. Raises ConfigError if it is not valid.'''
    if not text or not text.strip():
        raise ConfigError(f"{CONFIG_ENV} is not set")
    try:
        value = json.loads(text)
    except ValueError as error:
        raise ConfigError(f"{CONFIG_ENV} is not valid JSON: {error}") from error
    if not isinstance(value, dict):
        raise ConfigError(f"{CONFIG_ENV} must be a JSON object")
    for key in ("project", "fallback_assignee"):
        if not isinstance(value.get(key), str) or not value[key].strip():
            raise ConfigError(f'{CONFIG_ENV} must have a non-empty string "{key}"')
    issue_type = value.get("issue_type", DEFAULT_ISSUE_TYPE)
    if not isinstance(issue_type, str) or not issue_type.strip():
        raise ConfigError(f'{CONFIG_ENV} "issue_type" must be a non-empty string')
    fields = value.get("fields", {})
    if not isinstance(fields, dict):
        raise ConfigError(f'{CONFIG_ENV} "fields" must be a JSON object')
    return Config(value["project"].strip(), value["fallback_assignee"].strip(), issue_type.strip(), fields)


def urllib_transport(method, url, token, body=None):
    '''Sends one Jira REST request and returns the parsed JSON response.'''
    data = json.dumps(body).encode("utf-8") if body is not None else None
    request = urllib.request.Request(url, data=data, method=method, headers={
        "Authorization": f"Bearer {token}",
        "Accept": "application/json",
        "Content-Type": "application/json",
    })
    try:
        with urllib.request.urlopen(request, timeout=HTTP_TIMEOUT_SECONDS) as response:
            text = response.read().decode("utf-8")
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:500]
        raise JiraError(f"{method} {url.split('?')[0]} failed with HTTP {error.code}: {detail}",
                        status=error.code) from error
    except (urllib.error.URLError, http.client.HTTPException, OSError) as error:
        raise JiraError(f"{method} {url.split('?')[0]} failed: {error}") from error
    try:
        return json.loads(text) if text else {}
    except ValueError as error:
        raise JiraError(f"{method} {url.split('?')[0]} returned no JSON") from error


class Jira:

    def __init__(self, api_url, token, transport=urllib_transport):
        '''
        :param transport: function (method, url, token, body) that returns the parsed response or
            raises JiraError. The tests give a fake.
        '''
        self.api_url = api_url.rstrip("/")
        self.token = token
        self.transport = transport

    def call(self, method, path, params=None, body=None):
        url = f"{self.api_url}{path}"
        if params:
            url += "?" + urllib.parse.urlencode(params)
        return self.transport(method, url, self.token, body)

    def search(self, jql):
        response = self.call("GET", "/search", {"jql": jql, "maxResults": 1, "fields": "assignee"})
        if not isinstance(response, dict):
            return []
        return response.get("issues") or []

    def users_by_email(self, email):
        response = self.call("GET", "/user/search", {"username": email})
        return response if isinstance(response, list) else []

    def create(self, fields):
        response = self.call("POST", "/issue", body={"fields": fields})
        key = response.get("key") if isinstance(response, dict) else None
        if not key:
            raise JiraError("POST /issue returned no key")
        return key


def as_int(value):
    try:
        return int(value)
    except (TypeError, ValueError):
        return None


def causes_that_repeat(triage):
    '''
    The failures of each cause that also failed in an earlier nightly build, by cause ID, in the
    order of the causes. A failure without a cause ID is not tracked, because the reply has no
    cause line to link the ticket from.
    '''
    build = as_int(triage.get("build"))
    groups = {}
    for failure in triage.get("failures") or []:
        if isinstance(failure, dict) and failure.get("cause_id"):
            groups.setdefault(failure["cause_id"], []).append(failure)
    if build is None:
        return {}
    repeating = {}
    for cause_id, failures in groups.items():
        first_builds = [as_int(failure.get("first_fail_build")) for failure in failures]
        if any(first is not None and first < build for first in first_builds):
            repeating[cause_id] = failures
    return repeating


def jql_string(text):
    return text.replace("\\", "\\\\").replace('"', '\\"')


def test_label(test):
    '''
    The label of a failed test: TEST_LABEL_PREFIX and "Class.method". The search uses labels,
    because a label is an exact match, but a text search also matches other tests whose names
    contain the same words.
    '''
    short = slack.short_test_name(test or "")
    if not short:
        return None
    return (TEST_LABEL_PREFIX + LABEL_UNSAFE.sub("-", short))[:MAX_LABEL_LENGTH]


def test_labels(failures):
    '''The labels of the first MAX_TEST_LABELS failed tests of a cause, without duplicates.'''
    labels = []
    for failure in failures[:MAX_TEST_LABELS]:
        label = test_label(failure.get("test"))
        if label and label not in labels:
            labels.append(label)
    return labels


def search_jql(project, failures):
    '''One query for all tests of a cause.'''
    labels = test_labels(failures)
    if not labels:
        return None
    quoted = ", ".join(f'"{jql_string(label)}"' for label in labels)
    return (f'project = "{jql_string(project)}" AND labels = "{LABEL}" AND statusCategory != Done '
            f'AND labels in ({quoted}) ORDER BY created DESC')


def valid_sha(value):
    '''The value if it is a commit SHA, else None.'''
    return value if isinstance(value, str) and COMMIT_SHA.match(value) else None


def related_commit(failures):
    '''The suspect commit of the cause, else its first related commit.'''
    for failure in failures:
        suspect = failure.get("suspect")
        if isinstance(suspect, dict) and valid_sha(suspect.get("commit")):
            return suspect["commit"]
    for failure in failures:
        for related in failure.get("related") or []:
            sha = related.get("commit") if isinstance(related, dict) else related
            if valid_sha(sha):
                return sha
    return None


def wiki(text):
    return WIKI_MARKUP.sub(r"\\\1", slack.shorten(text))


def noformat(text):
    '''One line of a {noformat} block. A "{noformat}" in the text is removed, because it ends the block.'''
    return NOFORMAT.sub("", " ".join(str(text or "").split()))


def build_link(nightly_job_url, build):
    if nightly_job_url and as_int(build) is not None:
        return f"[#{build}|{nightly_job_url.rstrip('/')}/{build}/]"
    return f"#{wiki(build)}"


class TicketWriter:

    def __init__(self, triage, config, nightly_job_url=None, triage_job_url=None):
        self.triage = triage
        self.config = config
        self.nightly_job_url = nightly_job_url
        self.triage_job_url = triage_job_url
        self.causes = {cause.get("id"): cause for cause in triage.get("causes") or [] if isinstance(cause, dict)}

    def cause_summary(self, failures):
        return slack.cause_of(failures[0], self.causes)

    def summary(self, failures):
        return slack.shorten(SUMMARY_PREFIX + slack.shorten(self.cause_summary(failures)), MAX_SUMMARY_LENGTH)

    def description(self, failures):
        first = failures[0]
        build = self.triage.get("build")
        first_builds = [as_int(failure.get("first_fail_build")) for failure in failures]
        first_build = min((value for value in first_builds if value is not None), default=None)
        confidence = f" (confidence: {wiki(first['confidence'])})" if first.get("confidence") else ""
        lines = [
            "_An AI triage of the nightly device tests created this ticket, because the same cause failed "
            "in more than one nightly build. A person must check it before acting on it._",
            "",
            f"*Cause:* {wiki(self.cause_summary(failures))}",
            f"*Category:* {wiki(first.get('category') or 'unknown')}{confidence}",
            "",
            "h3. Failed tests",
            # Jira shows a noformat block as it is, so a person can copy the test names exactly.
            "{noformat}",
        ]
        lines += [noformat(failure.get("test")) for failure in failures]
        lines += ["{noformat}", "", "h3. Nightly builds",
                  f"* First failing build: {build_link(self.nightly_job_url, first_build)}"]
        commit = valid_sha(self.triage.get("commit"))
        at_commit = f" at commit [{commit[:10]}|{slack.COMMIT_URL}{commit}]" if commit else ""
        lines.append(f"* Current build: {build_link(self.nightly_job_url, build)}{at_commit}")
        if self.triage_job_url:
            lines.append(f"* AI triage: [triage job|{self.triage_job_url}]")
        evidence = first.get("evidence") or []
        if evidence:
            lines += ["", "h3. Evidence"] + [f"* {wiki(entry)}" for entry in evidence]
        suspect = first.get("suspect")
        if isinstance(suspect, dict) and valid_sha(suspect.get("commit")):
            sha = suspect["commit"]
            text = f"[{sha[:10]}|{slack.COMMIT_URL}{sha}]"
            if suspect.get("subject"):
                text += f" {wiki(suspect['subject'])}"
            if suspect.get("author"):
                text += f" by {wiki(suspect['author'])}"
            if suspect.get("jira"):
                text += f" (Jira: {wiki(suspect['jira'])})"
            lines += ["", "h3. Suspect change", text]
        fix = first.get("fix") or {}
        if fix.get("summary") or fix.get("location"):
            lines += ["", "h3. Proposed fix"]
            if fix.get("summary"):
                lines.append(wiki(fix["summary"]))
            if fix.get("location"):
                lines.append(f"Location: {wiki(fix['location'])}")
        return "\n".join(lines)

    def fields(self, failures, assignee):
        return {
            **self.config.fields,
            "project": {"key": self.config.project},
            "issuetype": {"name": self.config.issue_type},
            "summary": self.summary(failures),
            "description": self.description(failures),
            "labels": [LABEL] + test_labels(failures),
            "assignee": {"name": assignee},
        }


def log(message):
    print(message, file=sys.stderr)


def find_assignee(jira, config, failures, email_of):
    '''The Jira user name of the author of the related change, else the fallback assignee.'''
    sha = related_commit(failures)
    if not sha:
        log("No related commit, so the assignee is the fallback")
        return config.fallback_assignee
    email = email_of(sha)
    if not email:
        log(f"No author email for {sha[:10]}, so the assignee is the fallback")
        return config.fallback_assignee
    # The user search also matches user names and display names, so only a user with the same
    # email is the author.
    users = [user for user in jira.users_by_email(email)
             if isinstance(user, dict) and user.get("name")
             and str(user.get("emailAddress") or "").lower() == email.lower()]
    if len(users) != 1:
        log(f"Jira has {len(users)} users with the email {email}, so the assignee is the fallback")
        return config.fallback_assignee
    return users[0]["name"]


def track_cause(jira, writer, cause_id, failures, mode, email_of):
    config = writer.config
    jql = search_jql(config.project, failures)
    if jql:
        issues = jira.search(jql)
        if issues:
            issue = issues[0]
            assignee = ((issue.get("fields") or {}).get("assignee") or {}).get("name")
            log(f"{cause_id}: open ticket {issue.get('key')} already tracks it")
            return {"key": issue.get("key"), "action": "found", "assignee": assignee}
    assignee = find_assignee(jira, config, failures, email_of)
    fields = writer.fields(failures, assignee)
    if mode != "on":
        log(f"{cause_id}: shadow mode, would create '{fields['summary']}' assigned to {assignee}")
        return {"key": None, "action": "would_create", "assignee": assignee}
    try:
        key = jira.create(fields)
    except JiraError as error:
        # Jira rejects the whole issue with HTTP 400 when the assignee cannot be assigned in the
        # project, and an unassigned ticket is the same as no ticket. Another status is not caused
        # by the assignee, so a second request with the fallback assignee does not help.
        if error.status != 400 or assignee == config.fallback_assignee:
            raise
        log(f"{cause_id}: create with assignee {assignee} failed ({error}), trying {config.fallback_assignee}")
        assignee = config.fallback_assignee
        key = jira.create(writer.fields(failures, assignee))
    log(f"{cause_id}: created {key} assigned to {assignee}")
    return {"key": key, "action": "created", "assignee": assignee}


def track(triage, jira, config, mode, nightly_job_url=None, triage_job_url=None, email_of=slack.author_email):
    if mode not in ("shadow", "on"):
        return {}
    writer = TicketWriter(triage, config, nightly_job_url, triage_job_url)
    tickets = {}
    for cause_id, failures in causes_that_repeat(triage).items():
        try:
            tickets[cause_id] = track_cause(jira, writer, cause_id, failures, mode, email_of)
        except (JiraError, ValueError, KeyError, TypeError, AttributeError) as error:
            log(f"[WARNING] {cause_id}: no ticket, because the Jira request failed: {error}")
    return tickets


def main(argv=None, transport=urllib_transport, environ=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("triage_json")
    parser.add_argument("--mode", required=True, choices=["off", "shadow", "on"])
    parser.add_argument("--nightly-job-url")
    parser.add_argument("--triage-job-url")
    args = parser.parse_args(argv)
    environ = os.environ if environ is None else environ
    try:
        triage = slack.load_triage(args.triage_json)
    except (OSError, ValueError) as error:
        log(f"Cannot read the triage result: {error}")
        return 1
    if args.mode == "off":
        print(json.dumps({}))
        return 0
    api_url = environ.get("JIRA_API_URL") or ""
    token = environ.get("JIRA_TOKEN") or ""
    if not (api_url and token):
        log("JIRA_API_URL or JIRA_TOKEN is not set")
        return 1
    try:
        config = parse_config(environ.get(CONFIG_ENV))
    except ConfigError as error:
        log(f"[ERROR] No Jira tickets, because the Jira configuration is not valid: {error}")
        print(json.dumps({}))
        return 0
    jira = Jira(api_url, token, transport)
    print(json.dumps(track(triage, jira, config, args.mode, args.nightly_job_url, args.triage_job_url)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
