Feature: A dropped feature file is discovered without registry edits
  Adding a .feature file under spec/ is the entire registration step.
  The runner scans spec/ recursively, picks up the new file, and runs it
  alongside the rest. No index, manifest, or list needs editing. A file
  in a new module directory is discovered the same way.

  @covered-by-test jolt.gherkin-test/new-file-is-discovered
  Scenario: A new feature file is discovered
    Given a spec tree with no file "spec/core/example.feature"
    When a valid feature file is written to "spec/core/example.feature"
    And the BDD runner runs the spec tree
    Then the run includes the scenarios from "spec/core/example.feature"

  @covered-by-test jolt.gherkin-test/new-module-dir-is-discovered
  Scenario: A new module directory is discovered
    Given a spec tree with no directory "spec/newness"
    When a valid feature file is written to "spec/newness/example.feature"
    And the BDD runner runs the spec tree
    Then the run includes the scenarios from "spec/newness/example.feature"

  @covered-by-test jolt.gherkin-test/removed-file-is-not-run
  Scenario: A removed feature file is no longer run
    Given a spec tree containing "spec/core/example.feature"
    When "spec/core/example.feature" is deleted
    And the BDD runner runs the spec tree
    Then the run does not include any scenarios from that file
