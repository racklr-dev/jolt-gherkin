Feature: Coverage tags triangulate against real vars
  Every @covered-by* tag names a var that must exist. The runner checks
  this bidirectionally: a tag with no var fails the check, and a var with
  no tag fails the check. The check runs in a mode of its own so a
  pre-triangulated file (tags written, vars not yet) produces actionable
  "missing var" diagnostics rather than a run failure.

  @covered-by-test jolt.gherkin.triangulate-test/missing-flags-dangling-tag
  Scenario: A tag with no matching var is reported
    Given a feature tagged "@covered-by-test jolt.gherkin-test/nope"
    And no var "jolt.gherkin-test/nope" exists
    When the runner checks triangulation
    Then the check fails with exit code 3
    And the message names "jolt.gherkin-test/nope"
    And the message names the feature file and line

  @covered-by-test jolt.gherkin.triangulate-test/orphan-var-is-reported
  Scenario: A var with no matching tag is reported
    Given a var "jolt.gherkin-test/orphan" exists
    And no feature tags "@covered-by-test jolt.gherkin-test/orphan"
    When the runner checks triangulation
    Then the check fails
    And the message names "jolt.gherkin-test/orphan"

  @covered-by-test jolt.gherkin.triangulate-test/tag-module-must-match-directory
  Scenario: A tag whose module disagrees with its directory is reported
    Given "spec/harness/x.feature" tags "@covered-by-test jolt.gherkin-test/foo"
    When the runner checks triangulation
    Then the check fails
    And the message explains that the tag's module does not match the directory

  @covered-by-test jolt.gherkin.triangulate-test/helper-file-is-exempt
  Scenario: Helper features do not require coverage tags
    Given a "@helper" feature with no @covered-by* tags
    When the runner checks triangulation
    Then the check passes

  @covered-by-test jolt.gherkin.triangulate-test/triangulation-does-not-execute-scenarios
  Scenario: The check mode does not run scenarios
    Given a feature whose scenarios would fail if executed
    When the runner checks triangulation
    Then no scenario from that feature is executed
