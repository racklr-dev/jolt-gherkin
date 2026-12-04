# jolt-gherkin

A Gherkin BDD runner for jolt. It reads `.feature` files and runs each step
against Clojure step definitions, then prints a pass / pending / fail report.

## Install

Add to `deps.edn`:

```clojure
jolt-lang/jolt-gherkin {:git/url "https://github.com/racklr-dev/jolt-gherkin"
                        :git/sha "..."}
```

## Usage

```clojure
(require '[jolt.gherkin :as g])

(def step-defs
  [[#"^I have (\\d+) warps$" (fn [n] (parse-long n))]
   [#"^the warp count is (\\d+)$" (fn [n] (= (parse-long n) 42))]])

(g/run! step-defs "spec")
```

A step definition returns truthy to pass, throws `(g/pending! msg)` to mark a
TDD stub, or throws otherwise to fail. A step's arguments are its regex capture
groups, as strings.

## Gherkin support

- Feature and Scenario, with a shared Background
- Scenario Outline with Examples and `<param>` substitution
- Given / When / Then / And
- `@tags`, for `@covered-by <ns/fn>`, `@covered-by-test <ns/fn>`, `@covered-by-writ <spec-ns>` and `@stub` markers

All three together (`@covered-by`, `@covered-by-test`, `@covered-by-writ`) is
triangulated coverage.

## Self-test

```sh
jolt -M:test
```

This runs jolt-gherkin against `spec/gherkin.feature`.

## Verification

writ checks the pure functions (`table-row`, `examples->rows`, `subst`) against
laws over generated inputs:

```sh
jolt -M:check
```

The spec lives in `test/jolt/gherkin_spec.clj`. A scenario can name that spec
with `@covered-by-writ`, and `(jolt.gherkin.writ/check! "spec")` runs writ over
every spec a scenario names.

## License

EPL-2.0.
