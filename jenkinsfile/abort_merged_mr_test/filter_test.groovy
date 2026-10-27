/**
 * Checks which events android_abort_merged_mr.groovy acts on and which branch job name it builds.
 *
 * These checks keep the job from stopping a build that it must not stop: an event that is not a
 * merge in the android project must do nothing, and a value from the webhook must not change the
 * job path.
 *
 * Run from the repository root:
 *
 *     groovy -cp jenkinsfile/abort_merged_mr_test/stubs \\
 *         jenkinsfile/abort_merged_mr_test/filter_test.groovy
 *
 * The `pipeline` block is replaced with a closure that does nothing, so the script runs outside
 * Jenkins and only defines its methods. The stubs supply the Jenkins classes that the script names.
 */
def repoRoot = new File(".").absoluteFile.parentFile

def binding = new Binding([pipeline: { Closure body -> }])
def job = new GroovyShell(binding).parse(new File(repoRoot, "jenkinsfile/android_abort_merged_mr.groovy"))
job.run()

int failed = 0
def check = { String name, boolean ok, Object detail = null ->
    if (ok) { println "PASS  ${name}" } else { failed++; println "FAIL  ${name}  ${detail}" }
}

check("merge in the android project is handled", job.isMergeOfAndroidProject("MERGE", "merged", "199"))
check("closed merge request is not handled", !job.isMergeOfAndroidProject("MERGE", "closed", "199"))
check("open merge request is not handled", !job.isMergeOfAndroidProject("MERGE", "opened", "199"))
check("merge in another project is not handled", !job.isMergeOfAndroidProject("MERGE", "merged", "1990"))
check("push event is not handled", !job.isMergeOfAndroidProject("PUSH", "merged", "199"))
check("note event is not handled", !job.isMergeOfAndroidProject("NOTE", "merged", "199"))
check("missing values are not handled", !job.isMergeOfAndroidProject(null, null, null))

check("iid gives the branch job name", job.mergeRequestBranchJobName("17929") == "MR-17929", job.mergeRequestBranchJobName("17929"))
check("path in iid is rejected", job.mergeRequestBranchJobName("1/../develop") == null)
check("suffix in iid is rejected", job.mergeRequestBranchJobName("12 ") == null)
check("empty iid is rejected", job.mergeRequestBranchJobName("") == null)
check("missing iid is rejected", job.mergeRequestBranchJobName(null) == null)

if (failed > 0) {
    println "${failed} check(s) failed"
    System.exit(1)
}
println "all checks passed"
