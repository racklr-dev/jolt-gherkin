;; jolt.gherkin.triangulate-test — pin the triangulation gate: a tag naming a
;; real var/ns resolves (not missing), a dangling tag is reported with
;; file+line, an orphan deftest var (in a tagged ns but untagged) is reported,
;; @helper exempts a file from coverage, and module-must-match-dir is opt-in.
;;
;; Runs under bare `jolt run` (deps.edn :paths is [src] only, so test-only
;; namespaces like jolt.gherkin-test are NOT on the classpath): every tag
;; target here names this test ns (loaded, so it resolves) or a src namespace.
(ns jolt.gherkin.triangulate-test
  (:require [clojure.test :refer [deftest is]]
            [jolt.gherkin.triangulate :as tri]
            [clojure.java.io :as io]))

(deftest resolves-a-real-var
  ;; this test ns is loaded, so its own vars resolve; jolt.gherkin is a src
  ;; namespace on :paths — both resolve under bare `jolt run`.
  (is (tri/resolve-target "covered-by-test" "jolt.gherkin.triangulate-test/does-not-resolve-a-missing-var"))
  (is (tri/resolve-target "covered-by-writ" "jolt.gherkin")))

(deftest does-not-resolve-a-missing-var
  (is (nil? (tri/resolve-target "covered-by-test" "no.such.ns/nope")))
  (is (nil? (tri/resolve-target "covered-by-writ" "no.such.ns"))))

(deftest missing-flags-dangling-tag
  (let [dir "/tmp/jolt-gherkin-tri-test"
        f (str dir "/x.feature")]
    (.mkdirs (io/file dir))
    (spit f "@covered-by-test jolt.gherkin.triangulate-test/helper-file-is-exempt\n@covered-by-test no.such.ns/nope\nFeature: x\n  Scenario: y\n    Given z\n")
    (let [m (tri/missing dir)]
      (is (= 1 (count m)))
      (is (= "no.such.ns/nope" (:target (first m))))
      (is (= 2 (:line (first m))))
      (is (= f (:file (first m)))))))

(deftest orphan-var-is-reported
  ;; this test ns has several deftests; tagging only one of them should report
  ;; the rest as orphans (they are in a tagged ns but untagged).
  (let [dir "/tmp/jolt-gherkin-orphan-test"
        f (str dir "/x.feature")]
    (.mkdirs (io/file dir))
    (spit f "@covered-by-test jolt.gherkin.triangulate-test/resolves-a-real-var\nFeature: x\n  Scenario: y\n    Given z\n")
    (let [orphans (set (tri/orphan-vars dir))]
      (is (contains? orphans "jolt.gherkin.triangulate-test/missing-flags-dangling-tag")))))

(deftest helper-file-is-exempt
  (let [dir "/tmp/jolt-gherkin-helper-test"
        f (str dir "/helper.feature")]
    (.mkdirs (io/file dir))
    (spit f "@helper\n@covered-by-test no.such.ns/nope\nFeature: h\n  Scenario: y\n    Given z\n")
    (is (empty? (tri/missing dir)))))

(deftest tag-module-must-match-directory
  (is (= "core" (tri/module-of-ns "faraday.core.cedar-test/foo")))
  (is (= "core" (tri/module-of-file "spec/core/x.feature" "spec")))
  (is (nil? (tri/module-of-file "spec/x.feature" "spec")))
  ;; a tag whose module disagrees with its directory is reported when opted in
  (let [dir "/tmp/jolt-gherkin-mm-test"
        f (io/file dir "harness" "x.feature")]
    (.mkdirs (.getParentFile f))
    (spit f "@covered-by-test jolt.gherkin-test/subst-replaces\nFeature: x\n  Scenario: y\n    Given z\n")
    (is (= 1 (count (tri/module-mismatches dir))))))

(deftest triangulation-does-not-execute-scenarios
  ;; check! only resolves tags; it never runs steps, so a feature whose steps
  ;; would fail still yields :ok true when its tags all resolve. Tag every
  ;; deftest var in THIS ns — generated from ns-publics, so a future deftest
  ;; cannot orphan — and the loaded ns makes them resolve under bare `jolt run`.
  (let [dir "/tmp/jolt-gherkin-noexec-test"
        f (str dir "/x.feature")
        defs (->> (ns-publics *ns*)
                  (keep (fn [[s v]] (when (:test (meta v)) s)))
                  (map (fn [s] (str "@covered-by-test jolt.gherkin.triangulate-test/" s)))
                  (interpose "\n")
                  (apply str))]
    (.mkdirs (io/file dir))
    (spit f (str defs "\nFeature: x\n  Scenario: y\n    Given a step that would fail if run\n"))
    (is (:ok (tri/check! dir)))))

(let [s (clojure.test/run-tests 'jolt.gherkin.triangulate-test)]
  (when-not (zero? (+ (:fail s) (:error s))) (System/exit 1)))
