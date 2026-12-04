;; jolt.gherkin.check — run writ over jolt-gherkin's spec. `jolt -M:check`.
(ns jolt.gherkin.check
  (:require [writ.spec :as spec]))

(defn -main [& _]
  (let [r (spec/check 'jolt.gherkin-spec)]
    (println (if (:ok r) "jolt.gherkin spec: OK" (str "jolt.gherkin spec FAIL: " (:message r))))
    (when-not (:ok r) (System/exit 1)))
  nil)
