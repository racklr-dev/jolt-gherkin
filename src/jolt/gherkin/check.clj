;; jolt.gherkin.check — run everything the .feature files name: writ laws
;; (@covered-by-writ) and clojure.test vars (@covered-by-test). The one command
;; that answers "does every scenario still hold?". Optional; requires writ + the
;; test namespaces.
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
