;; jolt.gherkin.triangulate-test — pin the triangulation gate: a tag naming a
;; real var/ns resolves (not missing), a dangling tag is reported with
;; file+line, an orphan deftest var (in a tagged ns but untagged) is reported,
;; @helper exempts a file from coverage, and module-must-match-dir is opt-in.
(ns jolt.gherkin.triangulate-test
  (:require [clojure.test :refer [deftest is]]
            [jolt.gherkin.triangulate :as tri]
            [clojure.java.io :as io]))

(deftest resolves-a-real-var
  (is (tri/resolve-target "covered-by-test" "jolt.gherkin-test/subst-replaces"))
  (is (tri/resolve-target "covered-by-writ" "jolt.gherkin-spec")))

(deftest does-not-resolve-a-missing-var
  (is (nil? (tri/resolve-target "covered-by-test" "no.such.ns/nope")))
  (is (nil? (tri/resolve-target "covered-by-writ" "no.such.ns"))))

(deftest missing-flags-dangling-tag
  (let [dir "/tmp/jolt-gherkin-tri-test"
        f (str dir "/x.feature")]
    (.mkdirs (io/file dir))
    (spit f "@covered-by-test jolt.gherkin-test/subst-replaces\n@covered-by-test no.such.ns/nope\nFeature: x\n  Scenario: y\n    Given z\n")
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
  ;; would fail still yields :ok true when its tags all resolve.
  (let [dir "/tmp/jolt-gherkin-noexec-test"
        f (str dir "/x.feature")]
    (.mkdirs (io/file dir))
    ;; tag all three jolt.gherkin-test deftests so there are no orphans
    (spit f "@covered-by-test jolt.gherkin-test/subst-replaces\n@covered-by-test jolt.gherkin-test/table-row-splits\n@covered-by-test jolt.gherkin-test/examples-keyed\nFeature: x\n  Scenario: y\n    Given a step that would fail if run\n")
    (is (:ok (tri/check! dir)))))

(let [s (clojure.test/run-tests 'jolt.gherkin.triangulate-test)]
  (when-not (zero? (+ (:fail s) (:error s))) (System/exit 1)))
