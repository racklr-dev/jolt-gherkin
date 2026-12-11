# TBD — triangulated behaviours development

Four disciplines, triangulated against one behaviour graph, so that no claim
about the code rests on a single kind of evidence. The package was renamed
from jolt-gherkin to tbd: the repo is racklr-dev/tbd and every namespace is
tbd.*.

| Approach | What it is | The question it answers |
|---|---|---|
| **TDD** | a failing test first, then the code that passes it | did I build it |
| **BDD** | scenarios in the domain's own words, walked by examples | does it do what we agreed |
| **PBT** | laws ranged over generated inputs, not samples | does it hold beyond the inputs I thought of |
| **Formal verification** | proof over every input, rechecked by a kernel | could it be wrong at all |
| **TBD** | all four against one graph | does the code refine the behaviour I specified |

Each discipline misses what the others catch. A test passes while the behaviour
is wrong. A scenario reads well and covers one input. A law holds on a thousand
samples and fails on the thousand-and-first. A proof can be right and about the
wrong thing. Triangulated, they cover each other's blind spots, and a claim all
four agree on is worth more than any one of them.

The last row is the one that needs the others. A behaviour graph says what the
program does; TDD, BDD and PBT each test a slice of it; the proof says it holds
for every input, not the ones a test happened to try. writ checks the graph
against the code by both routes, and a scenario names which slice it covers.

## The runner

A Gherkin BDD runner for jolt. It reads `.feature` files and runs each step
against Clojure step definitions, then prints a pass / pending / fail report.

## Install

Add to `deps.edn`:

```clojure
jolt-lang/tbd {:git/url "https://github.com/racklr-dev/tbd"
              :git/sha "..."}
```

## Usage

```clojure
(require '[tbd :as g])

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

The tags are the disciplines, and `@stub` is the state TBD adds:

| Tag | What it names | Discipline |
|---|---|---|
| `@covered-by <ns/fn>` | the implementation | TDD |
| `@covered-by-test <ns/var>` | the concrete example | BDD |
| `@covered-by-writ <spec-ns>` | the law over every input | formal verification |
| `@stub <phase>` | a scenario whose code is not written yet | TBD: checked before the code exists |

## Self-test

```sh
jolt -M:test
```

This runs TBD against `spec/tbd.feature`.

## Verification

writ checks the pure functions (`table-row`, `examples->rows`, `subst`) against
laws over generated inputs:

```sh
jolt -M:check
```

The spec lives in `test/tbd_spec.clj`. A scenario can name that spec
with `@covered-by-writ`, and `(tbd.writ/check! "spec")` runs writ over
every spec a scenario names.

## License

EPL-2.0.
