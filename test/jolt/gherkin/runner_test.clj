;; jolt.gherkin.runner-test — pin the runner's exit-code contract and selection:
;; an undefined step exits 4, a failing step exits 1, a green run exits 0,
;; pending is not a failure, and per-file/per-dir selection runs only that set.
(ns jolt.gherkin.runner-test
  (:require [clojure.test :refer [deftest is]]
            [jolt.gherkin.runner :as runner]
            [jolt.gherkin :as g]
            [clojure.java.io :as io]))

(defn- write! [dir rel content]
  (let [f (io/file dir rel)]
    (.mkdirs (.getParentFile f))
    (spit f content)
    (.getPath f)))

(deftest undefined-step-exits-4
  (let [dir "/tmp/runner-undef"
        f (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given a step nobody defines\n")]
    (let [r (runner/run! [] dir nil)]
      (is (= 4 (:exit r)))
      (is (= 1 (count (filter #(= :undefined (:status %)) (:results r))))))))

(deftest failing-step-exits-1-and-names-scenario-line
  (let [dir "/tmp/runner-fail"
        f (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given boom\n")]
    (let [r (runner/run! [[#"^Given boom$" (fn [] (g/assert! false "bang"))]] dir nil)]
      (is (= 1 (:exit r)))
      (is (= "y" (:scenario (first (:results r)))))
      (is (= 3 (:line (first (:results r))))))))

(deftest green-run-exits-0
  (let [dir "/tmp/runner-green"
        f (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given ok\n")]
    (let [r (runner/run! [[#"^Given ok$" (fn [] true)]] dir nil)]
      (is (= 0 (:exit r))))))

(deftest pending-is-not-a-failure
  (let [dir "/tmp/runner-pending"
        f (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given stub me\n")]
    (let [r (runner/run! [[#"^Given stub me$" (fn [] (g/pending! "later"))]] dir nil)]
      (is (= 0 (:exit r)))
      (is (= 1 (get (:counts r) :pending 0))))))

(deftest per-file-selection-runs-only-that-file
  (let [dir "/tmp/runner-sel"
        a (write! dir "a.feature" "Feature: a\n  Scenario: a1\n    Given ok\n")
        b (write! dir "b.feature" "Feature: b\n  Scenario: b1\n    Given an undefined thing\n")]
    ;; running just a.feature is green even though b.feature has an undefined step
    (let [r (runner/run! [[#"^Given ok$" (fn [] true)]] dir a)]
      (is (= 0 (:exit r)))
      (is (= 1 (count (:results r)))))
    ;; running the whole dir hits b's undefined step -> exit 4
    (let [r (runner/run! [[#"^Given ok$" (fn [] true)]] dir nil)]
      (is (= 4 (:exit r))))))

(let [s (clojure.test/run-tests 'jolt.gherkin.runner-test)]
  (when-not (zero? (+ (:fail s) (:error s))) (System/exit 1)))
