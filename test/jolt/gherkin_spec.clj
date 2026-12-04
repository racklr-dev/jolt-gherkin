;; jolt.gherkin-spec — the writ spec. States what the pure functions mean and
;; lets writ test the laws over generated inputs.
(ns jolt.gherkin-spec
  (:require [writ.spec :refer [spec ann law graph]]))

(spec jolt.gherkin.pure {:require :tested})

(ann subst          [String (Map Keyword String) -> String])
(ann table-row      [String -> (Vec String)])
(ann examples->rows [(Vec (Vec String)) -> (Vec (Map Keyword String))])

(graph gherkin
  {:states {:line String, :cells (Vec String), :table (Vec (Vec String)), :bindings (Vec (Map Keyword String))}
   :edges  {:line  {[table-row] #{:cells}}
            :table {[examples->rows] #{:bindings}}}})

;; subst replaces every <k> placeholder with the binding's value, for an
;; identifier k (a Nat here; arbitrary strings don't round-trip through keyword)
(law subst-replaces (forall [k Nat, v String]
  (= v (subst (str "<" k ">") {(keyword (str k)) v}))))

;; table-row trims and drops the blank cells around a row's pipes
(law table-row-splits (forall [a Nat, b Nat]
  (= [(str a) (str b)] (table-row (str "| " a " | " b " |")))))

;; examples->rows keys one binding per data row by the header
(law examples-keyed (forall [h Nat, d String]
  (= [{(keyword (str h)) d}] (examples->rows [[(str h)] [d]]))))
