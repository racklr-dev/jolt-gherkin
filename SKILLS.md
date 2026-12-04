# jolt-gherkin skills

How to write Gherkin BDD specs and wire their pure functions to writ.

## Install

Add to deps.edn:

```clojure
jolt-lang/jolt-gherkin {:git/url "https://github.com/racklr-dev/jolt-gherkin"
                        :git/sha "..."}
```

## Write a spec

A .feature file holds scenarios. Tags give traceability:

```gherkin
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
```

- `@covered-by` names the function that implements the scenario.
- `@covered-by-test` names the test var that proves the specific example.
- `@covered-by-writ` names the writ spec namespace whose laws verify the pure
  functions behind it.

Each tag is optional and additive. A scenario with no `@covered-by-test` and no
`@covered-by-writ` is one nobody verifies, which is itself worth reporting.

Step definitions map each step to a function:

```clojure
(def step-defs
  [[#"^Given (\\d+) warps are running$" (fn [n] (reset! warp-count (parse-long n)))]
   ...])

(g/run! step-defs "spec")
```

## Pure functions get writ, behavior gets Gherkin

Keep the pure functions (string and table handling and ordering) in a
namespace writ can check, and state laws over generated inputs:

```clojure
(law rows-sorted (forall [ws (List (Map Keyword String))]
                   (rows-sorted? ws)))
```

Then run the writ checks your scenarios name:

```clojure
(jolt.gherkin.writ/check! "spec")
```

## Good use cases

- Gherkin for behavior: what the UI or workflow does, in plain language.
- writ for laws: what the pure functions must hold for every input.

A scenario tagged with both links the example to the law that proves it. When
writ finds a counterexample, it is a bug the examples did not try.
