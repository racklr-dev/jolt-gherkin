;; jolt.gherkin-test — clojure.test examples that pin down jolt.gherkin.pure's
;; functions. These are the vars @covered-by-test tags point at: the concrete
;; example, where @covered-by-writ names the law that holds for every input.
(ns jolt.gherkin-test
  (:require [clojure.test :refer [deftest is]]
            [jolt.gherkin.pure :as pure]))

(deftest subst-replaces
  (is (= "5" (pure/subst "<n>" {:n "5"})))
  (is (= "a 5 b" (pure/subst "a <n> b" {:n "5"}))))

(deftest table-row-splits
  (is (= ["a" "b"] (pure/table-row "| a | b |")))
  (is (= [] (pure/table-row "|   |   |"))))

(deftest examples-keyed
  (is (= [{:n "1"} {:n "2"}] (pure/examples->rows [["n"] ["1"] ["2"]]))))
