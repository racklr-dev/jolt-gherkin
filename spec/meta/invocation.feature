Feature: The runner supports per-file and per-module invocation
  Fast iteration is the point. The runner can run the whole tree, one
  module directory, or one feature file, and can combine run with the
  triangulation check. Each invocation reports what it ran and what it
  skipped.

  @covered-by-test jolt.gherkin-test/runs-one-file
  Scenario: A single file can be run
    Given a spec tree with several features
    When the runner runs "spec/core/cedar-authorization.feature"
    Then only scenarios from that file are executed
    And the run reports which file was run

  @covered-by-test jolt.gherkin-test/runs-one-module
  Scenario: A module directory can be run
    Given a spec tree with several modules
    When the runner runs "spec/core"
    Then only scenarios from files under "spec/core" are executed

  @covered-by-test jolt.gherkin-test/check-and-run-combines-modes
  Scenario: Triangulation and execution can be combined
    Given a spec tree with one missing var and one green feature
    When the runner runs with "--check-triangulation --run"
    Then triangulation failures are reported first
    And execution does not begin until triangulation passes

  @covered-by-test jolt.gherkin-test/idempotent-rerun
  Scenario: Re-running a green tree is a no-op
    Given a spec tree that runs green
    When the runner runs the tree twice
    Then both runs exit 0
    And the second run's output matches the first
