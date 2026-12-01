'''
Checks the Slack reply that nightly_triage_slack.py builds from a triage.json.

The fixture has a regression whose `fix.summary` wrongly says "Update the test". The reply must
still tell the reader to fix the code, because a test change hides the defect that the test found.

Run from the repository root:

    python3 jenkinsfile/nightly_triage_slack_test/formatter_test.py
'''

import contextlib
import io
import json
import pathlib
import sys
import tempfile
import unittest

JENKINSFILE = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(JENKINSFILE))

import nightly_triage_slack as formatter  # noqa: E402

FIXTURE = JENKINSFILE / "nightly_triage_slack_test" / "fixtures" / "triage.json"
JOB_URL = "https://jenkins.example/job/Android-Device-Test-Nightly-Triage/7/"
COMMIT_URL = formatter.COMMIT_URL
JIRA_URL = formatter.JIRA_BROWSE_URL


def no_commits(sha):
    return False


def group_line(group, triage=None, mentions=None, is_commit=no_commits):
    return formatter.Formatter(triage or {}, JOB_URL, mentions, is_commit).group_line(group)


def load_fixture():
    return json.loads(FIXTURE.read_text(encoding="utf-8"))


class FormatterTest(unittest.TestCase):

    def setUp(self):
        self.reply = formatter.format_reply(load_fixture(), JOB_URL, is_commit=no_commits)
        self.lines = self.reply.splitlines()

    def test_that_the_title_names_the_build_commit_node_and_counts(self):
        self.assertEqual(self.lines[0], ":robot_face: AI triage of nightly build 52 "
                                        f"(<{COMMIT_URL}ca7d42a9b1e04f6d8c2a7b3e5f9d1c0a8b6e4d2f|ca7d42a9b1>, cibuild-macmini2): "
                                        "4 failed tests in 3 groups")

    def test_that_failures_with_the_same_suspect_share_one_line(self):
        group_lines = [line for line in self.lines if line.startswith("• ")]
        self.assertEqual(len(group_lines), 3)
        self.assertIn("HomeScreenTest.offlineSectionShowsSavedFiles, HomeScreenTest.offlineFileOpensFromHome", group_lines[0])

    def test_that_groups_are_ordered_by_who_must_act(self):
        group_lines = [line for line in self.lines if line.startswith("• ")]
        self.assertTrue(group_lines[0].startswith("• *regression* (medium)"))
        self.assertTrue(group_lines[1].startswith("• *intentional* (high)"))
        self.assertTrue(group_lines[2].startswith("• *flaky* (high)"))

    def test_that_a_regression_says_fix_the_code_even_when_the_fix_summary_says_update_the_test(self):
        regression = next(line for line in self.lines if line.startswith("• *regression*"))
        self.assertIn(f"Suspect: <{COMMIT_URL}b41d9e7c2a5f8e0d1b3c6a9f4e2d7c8b5a1f0e3d|b41d9e7c2a> "
                      f"<{JIRA_URL}AND-26001|AND-26001> Hide Home items that need the network by Jane Doe.", regression)
        self.assertIn("Fix the code; do not change the test.", regression)
        self.assertNotIn("update the test", regression.lower())

    def test_that_a_regression_without_a_suspect_says_fix_the_code(self):
        failure = {"test": "a.B#c", "category": "regression", "evidence": ["app_crash in app code"],
                   "suspect": None, "fix": {"kind": "update_test", "summary": "Update the test"}}
        line = group_line([failure])
        self.assertTrue(line.endswith("Fix the code; do not change the test."), line)
        self.assertNotIn("update the test", line.lower())

    def test_that_an_intentional_change_gives_the_test_fix_and_the_commit(self):
        line = next(line for line in self.lines if line.startswith("• *intentional*"))
        self.assertIn(f"Changed on purpose by <{COMMIT_URL}4c80e3432e42a67203c68054c0c4096ec1b32323|4c80e3432e> "
                      f"<{JIRA_URL}AND-22486|AND-22486> Enable cloud explorer revamp by HM Tamim.", line)
        self.assertIn("Proposed fix (test only): Pick the target folder in the Compose Cloud explorer", line)

    def test_that_the_cause_is_the_last_evidence_entry(self):
        line = next(line for line in self.lines if line.startswith("• *flaky*"))
        self.assertIn("StaleObjectException in click() (HomeScreenTest.kt:355)", line)

    def test_that_an_explicit_cause_wins_over_the_evidence(self):
        failure = {"test": "a.B#c", "category": "unknown", "cause": "The Home item hides offline",
                   "evidence": ["other"], "fix": {"kind": "none", "summary": "Ask the author whether it must stay"}}
        self.assertEqual(group_line([failure]),
                         "• *unknown*: B.c. The Home item hides offline. Open question: Ask the author whether it must stay")

    def test_that_the_stalled_run_and_the_infrastructure_signature_are_reported(self):
        self.assertIn(":warning: The data run stopped after ChatDaoTest.insertMessagesKeepsOrder: 41 tests did not run. "
                      "Re-run the nightly to cover them.", self.lines)
        self.assertIn(":warning: Infrastructure signature `instrumentation_start_stall` in data.", self.lines)

    def test_that_the_reply_ends_with_the_human_check_note_and_the_job_link(self):
        self.assertEqual(self.lines[-1], "_This is an AI triage. A person must check it before acting on it._ "
                                         f"Details: <{JOB_URL}|triage job>")

    def test_that_long_test_lists_are_cut(self):
        failures = [{"test": f"a.B#t{i}", "category": "flaky", "evidence": ["race"], "fix": {"summary": "same"}}
                    for i in range(12)]
        self.assertIn("B.t7, B.t8, B.t9 and 2 more.", group_line(failures))

    def test_that_slack_control_characters_are_escaped(self):
        failure = {"test": "a.B#c", "category": "flaky", "evidence": ["expected <Home> & got <Login>"], "fix": {}}
        self.assertIn("expected &lt;Home&gt; &amp; got &lt;Login&gt;", group_line([failure]))

    def test_that_a_run_without_failures_says_so(self):
        triage = {"build": 9, "commit": "abc", "node": "n", "run": {"stalled": [], "infrastructure": []}, "failures": []}
        lines = formatter.format_reply(triage, JOB_URL, is_commit=no_commits).splitlines()
        self.assertEqual(lines[0], f":robot_face: AI triage of nightly build 9 (<{COMMIT_URL}abc|abc>, n): 0 failed tests")
        self.assertEqual(lines[1], "The triage found no failed test and no stalled run.")

    def test_that_failures_with_the_same_cause_id_share_one_line_with_the_cause_summary(self):
        triage = {"causes": [{"id": "load", "category": "unknown", "summary": "The Cloud drive list stays loading"}]}
        failures = [{"test": f"a.T#m{i}", "cause_id": "load", "category": "unknown", "evidence": [f"other {i}"],
                     "fix": {"summary": f"Re-run {i}"}} for i in range(2)]
        groups = formatter.group_failures(failures)
        self.assertEqual(len(groups), 1)
        self.assertIn("T.m0, T.m1. The Cloud drive list stays loading.", group_line(groups[0], triage))

    def test_that_long_text_is_not_cut_to_a_short_limit(self):
        summary = "word " * 150
        failure = {"test": "a.B#c", "category": "flaky", "evidence": ["race"], "fix": {"summary": summary}}
        self.assertIn(summary.strip(), group_line([failure]))

    def test_that_jira_keys_become_links_but_other_dashed_words_do_not(self):
        text = formatter.linkify("See AND-26190 and MEET-225, not UTF-8 or API-33", no_commits)
        self.assertEqual(text, f"See <{JIRA_URL}AND-26190|AND-26190> and <{JIRA_URL}MEET-225|MEET-225>, "
                               "not UTF-8 or API-33")

    def test_that_only_known_commit_hashes_become_links(self):
        text = formatter.linkify("0027f48e23 and deadbeef1 and 1795537944", lambda sha: sha == "0027f48e23")
        self.assertEqual(text, f"<{COMMIT_URL}0027f48e23|0027f48e23> and deadbeef1 and 1795537944")

    def test_that_links_and_code_are_not_changed(self):
        text = formatter.linkify("`AND-1 0027f48e23` <https://x/AND-2|AND-2>", lambda sha: True)
        self.assertEqual(text, "`AND-1 0027f48e23` <https://x/AND-2|AND-2>")

    def test_that_the_suspect_author_is_a_mention_when_the_commit_has_a_slack_user(self):
        failure = load_fixture()["failures"][2]
        line = group_line([failure], mentions={failure["suspect"]["commit"]: "U0123"})
        self.assertIn("Enable cloud explorer revamp by <@U0123>.", line)
        self.assertNotIn("HM Tamim", line)

    def test_that_mentions_map_author_emails_to_slack_users_ignoring_case(self):
        triage = load_fixture()
        emails = {"b41d9e7c2a5f8e0d1b3c6a9f4e2d7c8b5a1f0e3d": "Jane.Doe@mega.co.nz",
                  "4c80e3432e42a67203c68054c0c4096ec1b32323": "nobody@mega.co.nz"}
        mentions = formatter.mentions_by_commit(triage, {"jane.doe@mega.co.nz": "U9"}, emails.get)
        self.assertEqual(mentions, {"b41d9e7c2a5f8e0d1b3c6a9f4e2d7c8b5a1f0e3d": "U9"})

    def test_that_a_tracked_cause_links_its_ticket(self):
        triage = {"causes": [{"id": "load", "summary": "The list stays loading"}]}
        failure = {"test": "a.T#m", "cause_id": "load", "category": "flaky", "evidence": ["race"],
                   "fix": {"summary": "Wait for the list."}}
        line = formatter.Formatter(triage, JOB_URL, is_commit=no_commits, tickets={"load": "TEST-123"}).group_line([failure])
        self.assertTrue(line.endswith(f"Wait for the list. Tracked in <{JIRA_URL}TEST-123|TEST-123>."), line)

    def test_that_a_cause_without_a_ticket_has_no_ticket_link(self):
        failure = {"test": "a.T#m", "cause_id": "other", "category": "flaky", "evidence": ["race"], "fix": {}}
        line = formatter.Formatter({}, JOB_URL, is_commit=no_commits, tickets={"load": "TEST-123"}).group_line([failure])
        self.assertNotIn("Tracked in", line)

    def test_that_ticket_arguments_that_are_not_jira_keys_are_ignored(self):
        self.assertEqual(formatter.parse_tickets(["load=TEST-123", "bad=x'; rm", "=TEST-1", "noequals"]),
                         {"load": "TEST-123"})


class BlocksTest(unittest.TestCase):

    def test_that_each_line_is_one_section_and_the_text_is_the_title(self):
        payload = formatter.blocks_payload(["title", "• group", "footer"])
        self.assertEqual(payload["text"], "title")
        self.assertEqual([block["text"]["text"] for block in payload["blocks"]], ["title", "• group", "footer"])
        self.assertTrue(all(block["type"] == "section" and block["text"]["type"] == "mrkdwn"
                            for block in payload["blocks"]))

    def test_that_a_line_longer_than_a_section_is_split_without_losing_text(self):
        line = " ".join(f"word{i}" for i in range(1200))
        chunks = [block["text"]["text"] for block in formatter.blocks_payload([line])["blocks"]]
        self.assertGreater(len(chunks), 1)
        self.assertTrue(all(len(chunk) <= formatter.MAX_SECTION_LENGTH for chunk in chunks))
        self.assertEqual(" ".join(chunks), line)

    def test_that_a_split_does_not_cut_a_link(self):
        link = f"<{COMMIT_URL}0027f48e23|0027f48e23>"
        line = "x" * 2990 + " " + link + " end"
        chunks = formatter.split_section(line)
        self.assertEqual(chunks, ["x" * 2990, link + " end"])

    def test_that_the_fixture_reply_has_no_attachment_length_cut(self):
        lines = formatter.Formatter(load_fixture(), JOB_URL, is_commit=no_commits).lines()
        payload = formatter.blocks_payload(lines)
        self.assertEqual("\n".join(block["text"]["text"] for block in payload["blocks"]), "\n".join(lines))


class MainTest(unittest.TestCase):

    def test_that_main_fails_when_the_file_is_missing(self):
        self.assertEqual(formatter.main(["/nonexistent/triage.json", "--job-url", JOB_URL]), 1)

    def test_that_main_fails_when_the_file_is_not_a_triage_result(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as file:
            file.write('{"result": "I could not finish"}')
        self.assertEqual(formatter.main([file.name, "--job-url", JOB_URL]), 1)
        pathlib.Path(file.name).unlink()

    def test_that_main_prints_blocks_json(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as file:
            file.write(FIXTURE.read_text(encoding="utf-8"))
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            self.assertEqual(formatter.main([file.name, "--job-url", JOB_URL, "--blocks"]), 0)
        payload = json.loads(output.getvalue())
        self.assertTrue(payload["text"].startswith(":robot_face: AI triage of nightly build 52"))
        self.assertEqual(len(payload["blocks"]), 7)
        pathlib.Path(file.name).unlink()

    def test_that_main_fails_when_the_file_is_not_json(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as file:
            file.write("not json")
        self.assertEqual(formatter.main([file.name, "--job-url", JOB_URL]), 1)
        pathlib.Path(file.name).unlink()


if __name__ == "__main__":
    unittest.main()
