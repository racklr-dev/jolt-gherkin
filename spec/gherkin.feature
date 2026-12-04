@covered-by jolt.gherkin
Feature: jolt.gherkin runs its own spec

  @covered-by jolt.gherkin/run-step
  Scenario: a truthy step passes
    Given the engine is loaded
    Then a step returning truthy is reported covered

  @covered-by jolt.gherkin/pending!
  Scenario: a pending step is a stub
    Then a step throwing pending is reported stubbed

  @covered-by jolt.gherkin.pure/subst
  @covered-by-test jolt.gherkin-test/subst-replaces
  @covered-by-writ jolt.gherkin-spec
  Scenario Outline: example substitution
    Given I weave <n> warps
    Then the substituted value is <n>

    Examples:
      | n |
      | 1 |
      | 2 |
