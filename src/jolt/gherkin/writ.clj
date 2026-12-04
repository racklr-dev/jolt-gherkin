;; jolt.gherkin.writ — run writ over the spec namespaces a .feature file names
;; with @covered-by-writ. Optional: this namespace requires writ, so it lives
;; off the hot path (the core jolt.gherkin never loads it).
(ns jolt.gherkin.writ
  (:require [jolt.gherkin :as g]
            [writ.spec :as spec]))

(defn check!
  "Run writ over every spec namespace named by @covered-by-writ tags under
  spec-dir. Returns {spec-ns -> report-map}; report :ok says whether it held."
  [spec-dir]
  (into {}
    (for [ns (g/covered-by-writ spec-dir)]
      [ns (spec/check (symbol ns) {:adequacy false})])))
