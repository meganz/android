'''
Checks the Slack reply that nightly_triage_slack.py builds from a triage.json.

The fixture has a regression whose `fix.summary` wrongly says "Update the test". The reply must
still tell the reader to fix the code, because a test change hides the defect that the test found.

Run from the repository root:

    python3 jenkinsfile/nightly_triage_slack_test/formatter_test.py
'''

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


def load_fixture():
    return json.loads(FIXTURE.read_text(encoding="utf-8"))


class FormatterTest(unittest.TestCase):

    def setUp(self):
        self.reply = formatter.format_reply(load_fixture(), JOB_URL)
        self.lines = self.reply.splitlines()

    def test_that_the_title_names_the_build_commit_node_and_counts(self):
        self.assertEqual(self.lines[0], ":robot_face: AI triage of nightly build 52 (ca7d42a9b1, cibuild-macmini2): "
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
        self.assertIn("Suspect: b41d9e7c2a AND-26001 Hide Home items that need the network by Jane Doe.", regression)
        self.assertIn("Fix the code; do not change the test.", regression)
        self.assertNotIn("update the test", regression.lower())

    def test_that_a_regression_without_a_suspect_says_fix_the_code(self):
        failure = {"test": "a.B#c", "category": "regression", "evidence": ["app_crash in app code"],
                   "suspect": None, "fix": {"kind": "update_test", "summary": "Update the test"}}
        line = formatter.group_line([failure])
        self.assertTrue(line.endswith("Fix the code; do not change the test."), line)
        self.assertNotIn("update the test", line.lower())

    def test_that_an_intentional_change_gives_the_test_fix_and_the_commit(self):
        line = next(line for line in self.lines if line.startswith("• *intentional*"))
        self.assertIn("Changed on purpose by 4c80e3432e AND-22486 Enable cloud explorer revamp by HM Tamim.", line)
        self.assertIn("Proposed fix (test only): Pick the target folder in the Compose Cloud explorer", line)

    def test_that_the_cause_is_the_last_evidence_entry(self):
        line = next(line for line in self.lines if line.startswith("• *flaky*"))
        self.assertIn("StaleObjectException in click() (HomeScreenTest.kt:355)", line)

    def test_that_an_explicit_cause_wins_over_the_evidence(self):
        failure = {"test": "a.B#c", "category": "unknown", "cause": "The Home item hides offline",
                   "evidence": ["other"], "fix": {"kind": "none", "summary": "Ask the author whether it must stay"}}
        self.assertEqual(formatter.group_line([failure]),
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
                    for i in range(5)]
        self.assertIn("B.t0, B.t1, B.t2 and 2 more.", formatter.group_line(failures))

    def test_that_slack_control_characters_are_escaped(self):
        failure = {"test": "a.B#c", "category": "flaky", "evidence": ["expected <Home> & got <Login>"], "fix": {}}
        self.assertIn("expected &lt;Home&gt; &amp; got &lt;Login&gt;", formatter.group_line([failure]))

    def test_that_a_run_without_failures_says_so(self):
        triage = {"build": 9, "commit": "abc", "node": "n", "run": {"stalled": [], "infrastructure": []}, "failures": []}
        lines = formatter.format_reply(triage, JOB_URL).splitlines()
        self.assertEqual(lines[0], ":robot_face: AI triage of nightly build 9 (abc, n): 0 failed tests")
        self.assertEqual(lines[1], "The triage found no failed test and no stalled run.")


class MainTest(unittest.TestCase):

    def test_that_main_fails_when_the_file_is_missing(self):
        self.assertEqual(formatter.main(["/nonexistent/triage.json", "--job-url", JOB_URL]), 1)

    def test_that_main_fails_when_the_file_is_not_a_triage_result(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as file:
            file.write('{"result": "I could not finish"}')
        self.assertEqual(formatter.main([file.name, "--job-url", JOB_URL]), 1)
        pathlib.Path(file.name).unlink()

    def test_that_main_fails_when_the_file_is_not_json(self):
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as file:
            file.write("not json")
        self.assertEqual(formatter.main([file.name, "--job-url", JOB_URL]), 1)
        pathlib.Path(file.name).unlink()


if __name__ == "__main__":
    unittest.main()
