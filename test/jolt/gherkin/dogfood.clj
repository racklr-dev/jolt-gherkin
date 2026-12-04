;; jolt.gherkin.dogfood — the self-test. The Gherkin runner runs its own spec
;; (spec/gherkin.feature), exercising a passing step, a pending stub, and
;; Scenario Outline example substitution. Run: jolt -M:test (or `make spec`).
(ns jolt.gherkin.dogfood
  (:require [jolt.gherkin :as g]))

(def ^:private seen (atom nil))

(def defs
  [[#"^Given the engine is loaded$" (fn [] true)]
   [#"^Then a step returning truthy is reported covered$" (fn [] true)]
   [#"^Then a step throwing pending is reported stubbed$" (fn [] (g/pending! "demonstrating a stub"))]
   [#"^Given I weave (\d+) warps$" (fn [n] (reset! seen n) true)]
   [#"^Then the substituted value is (\d+)$" (fn [n] (g/assert! (= n @seen) (str "got " n " expected " @seen)))]])

(defn -main [& _]
  (g/run! defs "spec")
  nil)
