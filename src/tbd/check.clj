;; tbd.check — run everything the .feature files name: writ laws
;; (@covered-by-writ) and clojure.test vars (@covered-by-test). The one command
;; that answers "does every scenario still hold?". Optional; requires writ + the
;; test namespaces, so it sits behind the :check alias (which adds test/).
;;
;; Triangulation runs FIRST: a tag naming a non-existent var/ns fails the check
;; with exit code 3 (missing-var) before any writ law or test runs, so a
;; pre-triangulated file can never go green by its tags being silently skipped.
(ns tbd.check
  (:require [tbd :as g]
            [tbd.writ :as w]
            [tbd.triangulate :as tri]
            [clojure.string :as str]
            [clojure.test :as test]))

(defn- resolve-var [v]
  (let [sym (symbol v)
        ns-sym (symbol (namespace sym))
        var-sym (symbol (name sym))]
    (when ns-sym
      (require ns-sym)
      (ns-resolve ns-sym var-sym))))

(defn check!
  "Run triangulation, then writ laws (@covered-by-writ) and clojure.test vars
  (@covered-by-test) named by the .feature files under spec-dir. Returns
  {:missing [...] :orphans [...] :writ {ns report} :test {var summary}}; a
  non-empty :missing or :orphans means triangulation failed (nothing ran)."
  [spec-dir]
  (let [tr (tri/check! spec-dir)]
    (if-not (:ok tr)
      (assoc tr :writ {} :test {})
      {:missing [] :orphans []
       :writ (w/check! spec-dir)
       ;; run-test-var, not test-vars: jolt's test-vars is a doseq and returns
       ;; nil, so a summary built from it reports "pass, 0 fail" for a test
       ;; that failed and test-ok? below could never be false. run-test-var runs
       ;; the var inside its fixtures and returns the counters as a summary map.
       :test (into {} (keep (fn [v] (when-let [tv (resolve-var v)]
                                      [v (test/run-test-var tv)])))
                   (g/covered-by-test spec-dir))})))

(defn -main [& args]
  (let [[dir] (remove #(str/starts-with? % "--") args)
        _ (when (some #(= % "--check-triangulation") args)
            (let [{:keys [missing ok]} (tri/check! (or dir "spec"))]
              (when-not ok
                (doseq [{:keys [file line kind target]} missing]
                  (println (str "missing " kind " " target " (" file ":" line ")")))
                (System/exit 3))))
        r (check! (or dir "spec"))
        writ-ok? (every? (fn [[_ rep]] (:ok rep)) (:writ r))
        ;; Fail closed: a var with no summary is not a pass. A nil summary is
        ;; exactly what jolt's test-vars produced here before this fix.
        test-ok? (every? (fn [[_ s]] (and s (zero? (+ (or (:fail s) 0) (or (:error s) 0))))) (:test r))]
    (when (or (seq (:missing r)) (seq (:orphans r)))
      (doseq [{:keys [file line kind target]} (:missing r)]
        (println (str "missing " kind " " target " (" file ":" line ")")))
      (doseq [v (:orphans r)]
        (println (str "orphan test var " v " (no @covered-by-test tag)")))
      (System/exit 3))
    (doseq [[ns rep] (:writ r)]
      (println (str "writ " ns ": " (if (:ok rep) "OK" "FAIL")))
      (when-not (:ok rep) (println (:message rep))))
    (doseq [[v s] (:test r)]
      (println (str "test " v ": " (or (:pass s) "?") " pass, "
                    (+ (or (:fail s) 0) (or (:error s) 0)) " fail"
                    (when-not s " — no summary, the gate could not measure it"))))
    (println (str "check: " (if (and writ-ok? test-ok?) "OK" "FAIL")))
    (when-not (and writ-ok? test-ok?) (System/exit 1)))
  nil)
