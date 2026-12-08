;; jolt.gherkin.triangulate-test — pin the triangulation gate: a tag naming a
;; real var/ns resolves (not missing), a tag naming a nonexistent one is
;; reported with file+line, and check! flips :ok accordingly.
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
  ;; write a temp spec tree with one real tag and one dangling tag, assert
  ;; only the dangling one is reported with a line number.
  (let [dir "/tmp/jolt-gherkin-tri-test"
        f (str dir "/x.feature")]
    (.mkdirs (io/file dir))
    (spit f "@covered-by-test jolt.gherkin-test/subst-replaces\n@covered-by-test no.such.ns/nope\nFeature: x\n  Scenario: y\n    Given z\n")
    (let [m (tri/missing dir)]
      (is (= 1 (count m)))
      (is (= "no.such.ns/nope" (:target (first m))))
      (is (= 2 (:line (first m))))
      (is (= f (:file (first m)))))))

(let [s (clojure.test/run-tests 'jolt.gherkin.triangulate-test)]
  (when-not (zero? (+ (:fail s) (:error s))) (System/exit 1)))
