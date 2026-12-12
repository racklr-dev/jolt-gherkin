;; tbd-test — clojure.test examples that pin down tbd.pure's functions and the
;; runner's observable behaviour. These are the vars @covered-by-test tags point
;; at: the concrete example, where @covered-by-writ names the law that holds for
;; every input.
;;
;; The runner examples back spec/meta/{diagnostics,discovery,invocation}.feature:
;; exit codes, what a failure names, JSON output, discovery without a registry,
;; selection, and a rerun that is a no-op.
(ns tbd-test
  (:require [clojure.test :refer [deftest is]]
            [clojure.string :as str]
            [clojure.java.io :as io]
            [clojure.data.json :as json]
            [tbd.pure :as pure]
            [tbd :as g]
            [tbd.runner :as runner]
            [tbd.triangulate :as tri]))

(defn- write! [dir rel content]
  (let [f (io/file dir rel)]
    (.mkdirs (.getParentFile f))
    (spit f content)
    (.getPath f)))

(defn- rm! [dir rel]
  (let [f (io/file dir rel)]
    (when (.exists f) (.delete f))))

(defn- fresh! [dir]
  "An empty dir, so a test never sees what an earlier run left behind."
  (let [d (io/file dir)]
    (when (.exists d)
      (doseq [f (reverse (file-seq d))] (.delete f)))
    (.mkdirs d))
  dir)

(def green [[#"^Given ok$" (fn [] true)]])

;; ── tbd.pure ─────────────────────────────────────────────────────────

(deftest subst-replaces
  (is (= "5" (pure/subst "<n>" {:n "5"})))
  (is (= "a 5 b" (pure/subst "a <n> b" {:n "5"}))))

(deftest table-row-splits
  (is (= ["a" "b"] (pure/table-row "| a | b |")))
  (is (= [] (pure/table-row "|   |   |"))))

(deftest examples-keyed
  (is (= [{:n "1"} {:n "2"}] (pure/examples->rows [["n"] ["1"] ["2"]]))))

;; ── spec/meta/diagnostics.feature ────────────────────────────────────

(deftest missing-step-def-names-the-step
  (let [dir "/tmp/tbd-meta-undef"]
    (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given the flux capacitor is charged\n")
    (let [r (runner/run! [] dir nil)
          u (first (filter #(= :undefined (:status %)) (:results r)))]
      (is (= 4 (:exit r)))
      (is (str/includes? (str (:step u)) "the flux capacitor is charged"))
      (is (str/ends-with? (str (:file u)) "a.feature"))
      (is (pos? (:line u))))))

(deftest assertion-failure-names-scenario-and-line
  (let [dir "/tmp/tbd-meta-fail"]
    (write! dir "a.feature" "Feature: x\n  Scenario: the ledger\n    Given the ledger has 3 entries\n")
    (let [defs [[#"^Given the ledger has 3 entries$" (fn [] (g/assert! false "only 2"))]]
          r (runner/run! defs dir nil)
          f (first (filter #(= :fail (:status %)) (:results r)))]
      (is (= 1 (:exit r)))
      (is (= "the ledger" (:scenario f)))
      (is (pos? (:line f)))
      (is (str/includes? (str (:error f)) "only 2")))))

(deftest json-output-is-machine-readable
  (let [dir "/tmp/tbd-meta-json"]
    (write! dir "a.feature" "Feature: x\n  Scenario: y\n    Given a step nobody defines\n")
    (let [r (runner/run! [] dir nil)
          m (json/read-str (with-out-str (runner/json-report r)))]
      (is (= 4 (get m "exit")))
      (is (= 1 (count (get m "failures"))))
      (let [f (first (get m "failures"))]
        (is (= "undefined" (get f "kind")))
        (is (str/ends-with? (str (get f "file")) "a.feature"))
        (is (pos? (get f "line")))))))

;; ── spec/meta/discovery.feature ──────────────────────────────────────

(deftest new-file-is-discovered
  (let [dir "/tmp/tbd-meta-disc"]
    (fresh! dir)
    (is (empty? (:results (runner/run! green dir nil)))
        "nothing is discovered before the file exists")
    (write! dir "example.feature" "Feature: x\n  Scenario: s\n    Given an undefined thing\n")
    (is (= 1 (count (:results (runner/run! green dir nil))))
        "a new feature file is discovered with no registry edit")))

(deftest new-module-dir-is-discovered
  (let [dir "/tmp/tbd-meta-moddir"]
    (fresh! dir)
    (write! dir "newness/example.feature" "Feature: n\n  Scenario: s\n    Given an undefined thing\n")
    (is (= 1 (count (:results (runner/run! green dir nil))))
        "a feature in a new module directory is discovered")))

(deftest removed-file-is-not-run
  (let [dir "/tmp/tbd-meta-rm"]
    (write! dir "core/example.feature" "Feature: x\n  Scenario: s\n    Given an undefined thing\n")
    (is (= 4 (:exit (runner/run! green dir nil))) "the file runs while it exists")
    (rm! dir "core/example.feature")
    (is (= 0 (:exit (runner/run! green dir nil))) "a removed file is no longer run")))

;; ── spec/meta/invocation.feature ─────────────────────────────────────

(deftest runs-one-file
  (let [dir "/tmp/tbd-meta-onefile"
        a (write! dir "a.feature" "Feature: a\n  Scenario: a1\n    Given ok\n")]
    (write! dir "b.feature" "Feature: b\n  Scenario: b1\n    Given an undefined thing\n")
    (let [r (runner/run! green dir a)]
      (is (= 0 (:exit r)) "just a.feature is green even though b.feature is not")
      (is (= 1 (count (:results r))) "only that file's scenarios run"))))

(deftest runs-one-module
  (let [dir "/tmp/tbd-meta-onemod"]
    (write! dir "core/a.feature" "Feature: a\n  Scenario: a1\n    Given ok\n")
    (write! dir "other/b.feature" "Feature: b\n  Scenario: b1\n    Given an undefined thing\n")
    (let [r (runner/run! green dir (str dir "/core"))]
      (is (= 0 (:exit r)) "running one module directory runs only that directory")
      (is (= 1 (count (:results r)))))))

(deftest check-and-run-combines-modes
  (let [dir "/tmp/tbd-meta-combo"]
    (write! dir "green.feature" "Feature: g\n  Scenario: s\n    Given ok\n")
    (write! dir "meta.feature" "Feature: m\n  @covered-by-test tbd-test/no-such-var\n  Scenario: s2\n    Given ok\n")
    (let [tr (tri/check! dir)]
      (is (false? (:ok tr)) "triangulation reports the dangling tag")
      (is (seq (:missing tr)) "and names it")
      (is (every? #(= "covered-by-test" (:kind %)) (:missing tr))))))

(deftest idempotent-rerun
  (let [dir "/tmp/tbd-meta-idem"]
    (write! dir "a.feature" "Feature: x\n  Scenario: s\n    Given ok\n")
    (let [r1 (runner/run! green dir nil)
          r2 (runner/run! green dir nil)]
      (is (= 0 (:exit r1)))
      (is (= 0 (:exit r2)))
      (is (= (:counts r1) (:counts r2)) "a second run reports the same counts"))))
