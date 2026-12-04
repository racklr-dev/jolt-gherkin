;; jolt.gherkin.check — run everything the .feature files name: writ laws
;; (@covered-by-writ) and clojure.test vars (@covered-by-test). The one command
;; that answers "does every scenario still hold?". Optional; requires writ + the
;; test namespaces, so it sits behind the :check alias (which adds test/).
(ns jolt.gherkin.check
  (:require [jolt.gherkin :as g]
            [jolt.gherkin.writ :as w]
            [clojure.test :as test]))

(defn- resolve-var [v]
  (let [sym (symbol v)
        ns-sym (symbol (namespace sym))
        var-sym (symbol (name sym))]
    (when ns-sym
      (require ns-sym)
      (ns-resolve ns-sym var-sym))))

(defn check!
  "Run writ laws (@covered-by-writ) and clojure.test vars (@covered-by-test)
  named by the .feature files under spec-dir. Returns {:writ {ns report} :test
  {var summary}}."
  [spec-dir]
  {:writ (w/check! spec-dir)
   :test (into {} (keep (fn [v] (when-let [tv (resolve-var v)]
                                  [v (test/test-vars [tv])])))
               (g/covered-by-test spec-dir))})

(defn -main [& [dir]]
  (let [r (check! (or dir "spec"))
        writ-ok? (every? (fn [[_ rep]] (:ok rep)) (:writ r))
        test-ok? (every? (fn [[_ s]] (zero? (+ (or (:fail s) 0) (or (:error s) 0)))) (:test r))]
    (doseq [[ns rep] (:writ r)]
      (println (str "writ " ns ": " (if (:ok rep) "OK" "FAIL")))
      (when-not (:ok rep) (println (:message rep))))
    (doseq [[v s] (:test r)] (println (str "test " v ": " (:pass s) " pass, " (+ (or (:fail s) 0) (or (:error s) 0)) " fail")))
    (println (str "check: " (if (and writ-ok? test-ok?) "OK" "FAIL")))
    (when-not (and writ-ok? test-ok?) (System/exit 1)))
  nil)
