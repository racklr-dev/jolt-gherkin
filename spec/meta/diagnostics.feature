Feature: Failures tell the agent what to do next
  A failing run must be actionable without reading runner source. Every
  failure names the file, the line, the scenario, and — for missing
  triangulation or step definitions — the exact var or step text to write.
  Machine-readable output is available so an agent can branch on exit
  codes without parsing prose.

  @covered-by-test jolt.gherkin-test/missing-step-def-names-the-step
  Scenario: An undefined step names the step text and the file to edit
    Given a feature using a step "the flux capacitor is charged"
    And no step definition matches that step
    When the runner runs the feature
    Then the run fails with exit code 4
    And the message quotes "the flux capacitor is charged"
    And the message names the step-def file where it belongs
    And the message includes the feature file and line

  @covered-by-test jolt.gherkin-test/assertion-failure-names-scenario-and-line
  Scenario: A failed assertion names the scenario and line
    Given a feature whose step "the ledger has 3 entries" fails
    When the runner runs the feature
    Then the run fails with exit code 1
    And the message names the scenario
    And the message includes the feature file and line of the failing step

  @covered-by-test jolt.gherkin-test/json-output-is-machine-readable
  Scenario: JSON output lists every failure with file, line, and kind
    Given a spec tree with one missing-var and one failing scenario
    When the runner runs with "--json"
    Then stdout is valid JSON
    And the JSON contains a "missing-var" entry naming the var
    And the JSON contains a "scenario-failure" entry naming the file and line
