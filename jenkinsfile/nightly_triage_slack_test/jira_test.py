'''
Checks that nightly_triage_jira.py finds or creates the Jira ticket of a cause that repeats, with
a fake Jira, so that the test never calls the real server.

Run from the repository root:

    python3 jenkinsfile/nightly_triage_slack_test/jira_test.py
'''

import contextlib
import http.client
import io
import json
import os
import pathlib
import sys
import tempfile
import unittest
import urllib.error
import urllib.parse
from unittest import mock

JENKINSFILE = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(JENKINSFILE))

import nightly_triage_jira as tracker  # noqa: E402

API_URL = "https://jira.example/rest/api/2"
NIGHTLY_JOB_URL = "https://jenkins.example/job/Nightly/"
TRIAGE_JOB_URL = "https://jenkins.example/job/Nightly-Triage/9/"
SUSPECT_SHA = "0123abcdef0123abcdef0123abcdef0123abcdef"
RELATED_SHA = "fedcba9876fedcba9876fedcba9876fedcba9876"
BUILD_SHA = "abcdef0123abcdef0123abcdef0123abcdef0123"
SUSPECT_EMAIL = "jane.doe@mega.example"
RELATED_EMAIL = "john.roe@mega.example"
EMAILS = {SUSPECT_SHA: SUSPECT_EMAIL, RELATED_SHA: RELATED_EMAIL}
FALLBACK = "fallback.user"
CONFIG = tracker.Config("TEST", FALLBACK, "Task", {"customfield_00000": {"value": "Placeholder"}})
CONFIG_JSON = json.dumps({"project": "TEST", "issue_type": "Task",
                          "fields": {"customfield_00000": {"value": "Placeholder"}},
                          "fallback_assignee": FALLBACK})
TEST_CLASS = "mega.privacy.android.example.SampleTest"


def user(name, email):
    return {"name": name, "emailAddress": email}


class FakeJira:
    '''
    A fake transport. `issues` is the search result, `users` the user search result by email,
    `fail` the paths that raise JiraError with HTTP 500, and `reject_assignees` the assignees that
    the create request rejects with `reject_status`.
    '''

    def __init__(self, issues=None, users=None, fail=(), created_key="TEST-900", reject_assignees=(),
                 reject_status=400):
        self.issues = issues or []
        self.users = users or {}
        self.fail = fail
        self.created_key = created_key
        self.reject_assignees = reject_assignees
        self.reject_status = reject_status
        self.calls = []

    def __call__(self, method, url, token, body=None):
        parsed = urllib.parse.urlparse(url)
        path = parsed.path[len("/rest/api/2"):]
        params = dict(urllib.parse.parse_qsl(parsed.query))
        self.calls.append((method, path, params, body))
        if path in self.fail:
            raise tracker.JiraError(f"{method} {path} failed with HTTP 500", status=500)
        if method == "GET" and path == "/search":
            return {"issues": self.issues}
        if method == "GET" and path == "/user/search":
            return self.users.get(params["username"], [])
        if method == "POST" and path == "/issue":
            if body["fields"]["assignee"]["name"] in self.reject_assignees:
                raise tracker.JiraError(f"POST /issue failed with HTTP {self.reject_status}",
                                        status=self.reject_status)
            return {"key": self.created_key}
        raise AssertionError(f"unexpected call {method} {url}")

    def calls_to(self, method, path):
        return [call for call in self.calls if call[0] == method and call[1] == path]


def failure(method, first_fail_build=68, suspect=True, related=(), suspect_commit=SUSPECT_SHA):
    return {
        "test": f"{TEST_CLASS}#{method}",
        "cause_id": "sheet",
        "category": "regression",
        "confidence": "high",
        "first_fail_build": first_fail_build,
        "evidence": ["Check failed on [1,2][3,4]", "git bisect: first bad commit 0123abc"],
        "suspect": {"commit": suspect_commit, "author": "Jane Doe", "subject": "TEST-1 Update the library",
                    "jira": "TEST-1"} if suspect else None,
        "related": [{"commit": sha} for sha in related],
        "fix": {"kind": "fix_code", "location": "Sheet.kt:10", "summary": "Pass null as the slot"},
    }


def triage(*failures, build=71, commit=BUILD_SHA):
    return {
        "build": build,
        "commit": commit,
        "causes": [{"id": "sheet", "category": "regression", "summary": "The library lays out the slot wider"}],
        "failures": list(failures) or [failure("test_list"), failure("test_page", first_fail_build=71)],
    }


def track(triage_result, jira, mode="on", email_of=EMAILS.get, config=CONFIG):
    with contextlib.redirect_stderr(io.StringIO()):
        return tracker.track(triage_result, tracker.Jira(API_URL, "token", jira), config, mode,
                             NIGHTLY_JOB_URL, TRIAGE_JOB_URL, email_of)


def created_fields(jira, index=0):
    return jira.calls_to("POST", "/issue")[index][3]["fields"]


class TrackTest(unittest.TestCase):

    def test_that_a_cause_that_fails_for_the_first_time_gets_no_ticket(self):
        jira = FakeJira()
        result = track(triage(failure("test_list", first_fail_build=71)), jira)
        self.assertEqual(result, {})
        self.assertEqual(jira.calls, [])

    def test_that_a_repeat_with_an_open_ticket_uses_that_ticket(self):
        jira = FakeJira(issues=[{"key": "TEST-500", "fields": {"assignee": {"name": "someone"}}}])
        result = track(triage(), jira)
        self.assertEqual(result, {"sheet": {"key": "TEST-500", "action": "found", "assignee": "someone"}})
        self.assertEqual(jira.calls_to("POST", "/issue"), [])
        self.assertEqual(jira.calls_to("GET", "/user/search"), [])

    def test_that_the_search_is_one_label_query_for_all_tests_of_the_cause(self):
        jira = FakeJira(issues=[{"key": "TEST-500"}])
        track(triage(), jira)
        searches = jira.calls_to("GET", "/search")
        self.assertEqual(len(searches), 1)
        self.assertEqual(
            searches[0][2]["jql"],
            'project = "TEST" AND labels = "nightly-device-test" AND statusCategory != Done AND '
            'labels in ("ndt-SampleTest.test_list", "ndt-SampleTest.test_page") ORDER BY created DESC')

    def test_that_the_search_uses_the_labels_of_the_first_ten_tests_only(self):
        failures = [failure(f"test_{index}") for index in range(12)]
        jql = tracker.search_jql("TEST", failures)
        self.assertIn('"ndt-SampleTest.test_9"', jql)
        self.assertNotIn("test_10", jql)

    def test_that_quotes_and_special_characters_cannot_break_the_query(self):
        jql = tracker.search_jql('T"E\\ST', [{"test": 'a.B#test "x" (y) \\ z'}])
        self.assertIn('project = "T\\"E\\\\ST"', jql)
        self.assertIn('labels in ("ndt-B.test--x---y----z")', jql)

    def test_that_a_test_label_has_no_character_that_jira_rejects(self):
        label = tracker.test_label("pkg.Class#method with spaces, commas and ümlauts$1")
        self.assertRegex(label, r"^ndt-[A-Za-z0-9_.$-]+$")

    def test_that_a_long_test_label_is_cut_to_the_jira_limit(self):
        label = tracker.test_label("pkg.Class#" + "m" * 400)
        self.assertEqual(len(label), 255)
        self.assertTrue(label.startswith("ndt-Class.mmm"))

    def test_that_a_failure_without_a_test_name_gives_no_search(self):
        jira = FakeJira()
        no_test = dict(failure("test_list"), test="")
        track(triage(no_test), jira)
        self.assertEqual(jira.calls_to("GET", "/search"), [])

    def test_that_a_repeat_without_a_ticket_creates_one_assigned_to_the_suspect_author(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]})
        result = track(triage(), jira)
        self.assertEqual(result, {"sheet": {"key": "TEST-900", "action": "created", "assignee": "jdoe"}})
        fields = created_fields(jira)
        self.assertEqual(fields["project"], {"key": "TEST"})
        self.assertEqual(fields["issuetype"], {"name": "Task"})
        self.assertEqual(fields["customfield_00000"], {"value": "Placeholder"})
        self.assertEqual(fields["assignee"], {"name": "jdoe"})
        self.assertEqual(fields["summary"], "Nightly device test: The library lays out the slot wider")

    def test_that_the_created_ticket_has_the_label_of_each_failed_test(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]})
        track(triage(), jira)
        self.assertEqual(created_fields(jira)["labels"],
                         ["nightly-device-test", "ndt-SampleTest.test_list", "ndt-SampleTest.test_page"])

    def test_that_the_configured_fields_cannot_replace_the_fields_of_the_script(self):
        config = tracker.Config("TEST", FALLBACK, fields={"project": {"key": "OTHER"}, "labels": []})
        jira = FakeJira()
        track(triage(failure("test_list", suspect=False)), jira, config=config)
        fields = created_fields(jira)
        self.assertEqual(fields["project"], {"key": "TEST"})
        self.assertEqual(fields["issuetype"], {"name": "Story"})
        self.assertIn("nightly-device-test", fields["labels"])

    def test_that_the_description_has_the_triage_details(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]})
        track(triage(), jira)
        description = created_fields(jira)["description"]
        self.assertIn("A person must check it before acting on it.", description)
        self.assertIn("*Category:* regression (confidence: high)", description)
        self.assertIn(f"h3. Failed tests\n{{noformat}}\n{TEST_CLASS}#test_list\n{TEST_CLASS}#test_page\n{{noformat}}",
                      description)
        self.assertIn(f"* First failing build: [#68|{NIGHTLY_JOB_URL}68/]", description)
        self.assertIn(f"* Current build: [#71|{NIGHTLY_JOB_URL}71/] at commit [abcdef0123|"
                      f"https://code.developers.mega.co.nz/mobile/android/android/-/commit/{BUILD_SHA}]", description)
        self.assertIn(f"* AI triage: [triage job|{TRIAGE_JOB_URL}]", description)
        self.assertIn("* Check failed on \\[1,2\\]\\[3,4\\]", description)
        self.assertIn(f"[0123abcdef|https://code.developers.mega.co.nz/mobile/android/android/-/commit/{SUSPECT_SHA}] "
                      "TEST-1 Update the library by Jane Doe (Jira: TEST-1)", description)
        self.assertIn("Pass null as the slot\nLocation: Sheet.kt:10", description)

    def test_that_a_test_name_cannot_end_the_noformat_block(self):
        self.assertEqual(tracker.noformat("a.B#x{noformat}y\nz"), "a.B#xy z")

    def test_that_without_a_suspect_the_assignee_is_the_related_author(self):
        jira = FakeJira(users={RELATED_EMAIL: [user("jroe", RELATED_EMAIL)]})
        result = track(triage(failure("test_list", suspect=False, related=[RELATED_SHA])), jira)
        self.assertEqual(result["sheet"]["assignee"], "jroe")

    def test_that_without_a_related_commit_the_assignee_is_the_fallback(self):
        jira = FakeJira()
        result = track(triage(failure("test_list", suspect=False)), jira)
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)
        self.assertEqual(jira.calls_to("GET", "/user/search"), [])

    def test_that_no_jira_user_for_the_email_gives_the_fallback(self):
        result = track(triage(), FakeJira(users={}))
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)

    def test_that_two_jira_users_for_the_email_give_the_fallback(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL), user("jdoe2", SUSPECT_EMAIL)]})
        result = track(triage(), jira)
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)

    def test_that_a_user_with_another_email_is_not_the_author(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", "jane.doe.other@mega.example")]})
        result = track(triage(), jira)
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)

    def test_that_only_the_user_with_the_same_email_is_the_author(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("other", "jane.doe.other@mega.example"),
                                               user("jdoe", "Jane.Doe@MEGA.example")]})
        result = track(triage(), jira)
        self.assertEqual(result["sheet"]["assignee"], "jdoe")

    def test_that_an_unknown_author_email_gives_the_fallback(self):
        result = track(triage(), FakeJira(), email_of=lambda sha: None)
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)

    def test_that_a_suspect_commit_that_is_not_a_sha_is_not_used(self):
        looked_up = []
        jira = FakeJira()
        result = track(triage(failure("test_list", suspect_commit="HEAD; rm -rf x")), jira,
                       email_of=lambda sha: looked_up.append(sha))
        self.assertEqual(looked_up, [])
        self.assertEqual(result["sheet"]["assignee"], FALLBACK)
        self.assertNotIn("h3. Suspect change", created_fields(jira)["description"])

    def test_that_a_related_commit_that_is_not_a_sha_is_skipped(self):
        jira = FakeJira(users={RELATED_EMAIL: [user("jroe", RELATED_EMAIL)]})
        result = track(triage(failure("test_list", suspect=False, related=["--all", RELATED_SHA])), jira)
        self.assertEqual(result["sheet"]["assignee"], "jroe")

    def test_that_a_build_commit_that_is_not_a_sha_gets_no_link(self):
        jira = FakeJira()
        track(triage(failure("test_list", suspect=False), commit="not a sha"), jira)
        self.assertIn(f"* Current build: [#71|{NIGHTLY_JOB_URL}71/]\n", created_fields(jira)["description"])

    def test_that_a_short_upper_case_sha_is_valid(self):
        self.assertEqual(tracker.valid_sha("ABC1234"), "ABC1234")
        self.assertIsNone(tracker.valid_sha("abc123"))
        self.assertIsNone(tracker.valid_sha("g" * 40))

    def test_that_an_assignee_rejected_with_http_400_is_replaced_by_the_fallback(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]}, reject_assignees=("jdoe",))
        result = track(triage(), jira)
        self.assertEqual(result["sheet"], {"key": "TEST-900", "action": "created", "assignee": FALLBACK})
        self.assertEqual(created_fields(jira, 1)["assignee"], {"name": FALLBACK})

    def test_that_an_http_500_on_create_is_not_retried_with_the_fallback(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]}, reject_assignees=("jdoe",),
                        reject_status=500)
        self.assertEqual(track(triage(), jira), {})
        self.assertEqual(len(jira.calls_to("POST", "/issue")), 1)

    def test_that_a_rejected_fallback_assignee_is_not_retried(self):
        jira = FakeJira(reject_assignees=(FALLBACK,))
        self.assertEqual(track(triage(failure("test_list", suspect=False)), jira), {})
        self.assertEqual(len(jira.calls_to("POST", "/issue")), 1)

    def test_that_shadow_mode_creates_nothing(self):
        jira = FakeJira(users={SUSPECT_EMAIL: [user("jdoe", SUSPECT_EMAIL)]})
        result = track(triage(), jira, mode="shadow")
        self.assertEqual(result, {"sheet": {"key": None, "action": "would_create", "assignee": "jdoe"}})
        self.assertEqual(jira.calls_to("POST", "/issue"), [])

    def test_that_shadow_mode_reports_an_existing_ticket(self):
        result = track(triage(), FakeJira(issues=[{"key": "TEST-500"}]), mode="shadow")
        self.assertEqual(result["sheet"]["key"], "TEST-500")
        self.assertEqual(result["sheet"]["action"], "found")

    def test_that_off_mode_calls_nothing(self):
        jira = FakeJira()
        self.assertEqual(track(triage(), jira, mode="off"), {})
        self.assertEqual(jira.calls, [])

    def test_that_a_jira_error_omits_the_cause_without_a_crash(self):
        self.assertEqual(track(triage(), FakeJira(fail=("/search",))), {})
        self.assertEqual(track(triage(), FakeJira(fail=("/issue",))), {})

    def test_that_an_error_for_one_cause_does_not_stop_the_other_causes(self):
        other = dict(failure("test_other"), cause_id="other")
        jira = FakeJira()
        calls = {"count": 0}

        def flaky_transport(method, url, token, body=None):
            calls["count"] += 1
            if calls["count"] == 1:
                raise tracker.JiraError("HTTP 503", status=503)
            return jira(method, url, token, body)

        self.assertEqual(list(track(triage(failure("test_list"), other), flaky_transport)), ["other"])

    def test_that_a_failure_without_a_cause_id_is_not_tracked(self):
        no_cause = dict(failure("test_list"))
        del no_cause["cause_id"]
        jira = FakeJira()
        self.assertEqual(track(triage(no_cause), jira), {})
        self.assertEqual(jira.calls, [])


class TransportTest(unittest.TestCase):

    def test_that_an_http_error_keeps_its_status(self):
        error = urllib.error.HTTPError(API_URL, 400, "Bad Request", {}, io.BytesIO(b'{"errors": {}}'))
        with mock.patch("urllib.request.urlopen", side_effect=error):
            with self.assertRaises(tracker.JiraError) as raised:
                tracker.urllib_transport("POST", f"{API_URL}/issue", "token", {})
        self.assertEqual(raised.exception.status, 400)

    def test_that_an_http_client_exception_becomes_a_jira_error_without_a_status(self):
        with mock.patch("urllib.request.urlopen", side_effect=http.client.RemoteDisconnected("closed")):
            with self.assertRaises(tracker.JiraError) as raised:
                tracker.urllib_transport("GET", f"{API_URL}/search", "token")
        self.assertIsNone(raised.exception.status)

    def test_that_an_incomplete_read_becomes_a_jira_error(self):
        response = mock.MagicMock()
        response.__enter__.return_value.read.side_effect = http.client.IncompleteRead(b"")
        with mock.patch("urllib.request.urlopen", return_value=response):
            with self.assertRaises(tracker.JiraError):
                tracker.urllib_transport("GET", f"{API_URL}/search", "token")


class ConfigTest(unittest.TestCase):

    def test_that_the_defaults_apply_when_optional_keys_are_missing(self):
        config = tracker.parse_config('{"project": "TEST", "fallback_assignee": "fallback.user"}')
        self.assertEqual((config.project, config.fallback_assignee, config.issue_type, config.fields),
                         ("TEST", FALLBACK, "Story", {}))

    def test_that_all_keys_are_read(self):
        config = tracker.parse_config(CONFIG_JSON)
        self.assertEqual((config.project, config.issue_type, config.fields, config.fallback_assignee),
                         ("TEST", "Task", {"customfield_00000": {"value": "Placeholder"}}, FALLBACK))

    def test_that_a_config_that_is_not_valid_is_rejected(self):
        for text in (None, "", "  ", "not json", "[]",
                     '{"fallback_assignee": "fallback.user"}',
                     '{"project": "TEST"}',
                     '{"project": " ", "fallback_assignee": "fallback.user"}',
                     '{"project": "TEST", "fallback_assignee": 5}',
                     '{"project": "TEST", "fallback_assignee": "fallback.user", "issue_type": ""}',
                     '{"project": "TEST", "fallback_assignee": "fallback.user", "fields": []}'):
            with self.subTest(text=text):
                with self.assertRaises(tracker.ConfigError):
                    tracker.parse_config(text)


class MainTest(unittest.TestCase):

    def triage_file(self):
        handle, path = tempfile.mkstemp(suffix=".json")
        self.addCleanup(os.remove, path)
        with os.fdopen(handle, "w") as file:
            json.dump(triage(), file)
        return path

    def run_main(self, argv, environ, transport):
        output, errors = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(output), contextlib.redirect_stderr(errors):
            code = tracker.main(argv, transport=transport, environ=environ)
        return code, output.getvalue(), errors.getvalue()

    def environ(self, config=CONFIG_JSON):
        environ = {"JIRA_API_URL": API_URL, "JIRA_TOKEN": "t"}
        if config is not None:
            environ[tracker.CONFIG_ENV] = config
        return environ

    def test_that_main_prints_the_tickets_as_json(self):
        jira = FakeJira(issues=[{"key": "TEST-500"}])
        code, output, _ = self.run_main([self.triage_file(), "--mode", "on"], self.environ(), jira)
        self.assertEqual(code, 0)
        self.assertEqual(json.loads(output), {"sheet": {"key": "TEST-500", "action": "found", "assignee": None}})

    def test_that_main_without_a_config_prints_no_tickets_and_calls_nothing(self):
        jira = FakeJira()
        code, output, errors = self.run_main([self.triage_file(), "--mode", "on"], self.environ(config=None), jira)
        self.assertEqual((code, json.loads(output)), (0, {}))
        self.assertEqual(jira.calls, [])
        self.assertIn("NIGHTLY_TRIAGE_JIRA_CONFIG is not set", errors)

    def test_that_main_with_a_config_that_is_not_valid_prints_no_tickets_and_calls_nothing(self):
        jira = FakeJira()
        code, output, errors = self.run_main([self.triage_file(), "--mode", "shadow"],
                                             self.environ(config='{"project": "TEST"}'), jira)
        self.assertEqual((code, json.loads(output)), (0, {}))
        self.assertEqual(jira.calls, [])
        self.assertIn("fallback_assignee", errors)

    def test_that_main_in_off_mode_needs_no_config_or_credentials(self):
        jira = FakeJira()
        code, output, _ = self.run_main([self.triage_file(), "--mode", "off"], {}, jira)
        self.assertEqual((code, json.loads(output)), (0, {}))
        self.assertEqual(jira.calls, [])

    def test_that_main_fails_without_credentials(self):
        code, _, _ = self.run_main([self.triage_file(), "--mode", "on"], {tracker.CONFIG_ENV: CONFIG_JSON}, FakeJira())
        self.assertEqual(code, 1)

    def test_that_main_fails_when_the_file_is_missing(self):
        code, _, _ = self.run_main(["/nonexistent/triage.json", "--mode", "on"], self.environ(), FakeJira())
        self.assertEqual(code, 1)


if __name__ == "__main__":
    unittest.main()
