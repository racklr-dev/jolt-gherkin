;; jolt.gherkin.triangulate — the triangulation gate. Every @covered-by-test
;; and @covered-by-writ tag must name a var (or ns) that resolves; a dangling
;; tag is reported with file:line and the check fails with exit code 3
;; (missing-var), so a pre-triangulated feature file fails loudly instead of
;; its tags being silently skipped by check!.
;;
;; This namespace is dependency-light (clojure.test only for resolve), so it
;; can run as its own -m (jolt.gherkin.triangulate) ahead of the heavier
;; writ + test execution, exactly the "check triangulation first" workflow
;; the runner.edn contract describes.
(ns jolt.gherkin.triangulate
  (:require [clojure.string :as str]
            [clojure.java.io :as io]))

;; The two coverage-tag kinds whose targets this check resolves. (The
;; @covered-by <ns/fn> "impl" tag is the third leg; it is checked by the same
;; resolve here, but is opt-in via :kinds in runner.edn because requiring impl
;; namespaces is heavier and not every consumer wants it on this gate.)
(def kinds
  ["covered-by-test" "covered-by-writ"])

(defn resolve-target
  "Resolve a tag's target: a clojure.test var (covered-by-test) or a namespace
  (covered-by-writ). Returns the var/ns, or nil when it does not exist (and the
  require itself does not throw)."
  [kind target]
  (try
    (case kind
      "covered-by-test"
      (let [sym (symbol target)
            ns-sym (symbol (namespace sym))
            var-sym (symbol (name sym))]
        (when ns-sym
          (require ns-sym)
          (ns-resolve ns-sym var-sym)))
      "covered-by-writ"
      (let [ns-sym (symbol target)]
        (require ns-sym)
        (find-ns ns-sym))
      nil)
    (catch Throwable _ nil)))

(defn feature-files
  "The .feature files under spec-dir, sorted."
  [spec-dir]
  (->> (file-seq (io/file spec-dir))
       (filter #(str/ends-with? (.getName ^java.io.File %) ".feature"))
       (map #(.getPath ^java.io.File %))
       (sort-by str)))

(defn tag-lines
  "Each @covered-by-test / @covered-by-writ tag in `path`, with its 1-based line.
  Returns a seq of {:file :line :kind :target}."
  [path]
  (keep-indexed
    (fn [i line]
      (let [tl (str/triml line)]
        (when (str/starts-with? tl "@")
          (let [tag (str/trim (subs tl 1))
                [kind target] (str/split tag #" " 2)]
            (when (and target (some #(= kind %) kinds))
              {:file path :line (inc i) :kind kind :target target})))))
    (str/split-lines (slurp path))))

(defn missing
  "The tags whose target does not resolve, each {:file :line :kind :target}."
  [spec-dir]
  (->> (feature-files spec-dir)
       (mapcat tag-lines)
       (remove (fn [{:keys [kind target]}] (resolve-target kind target)))))

(defn check!
  "Triangulation check over spec-dir. Returns {:missing [...] :ok bool}; :missing
  entries carry :file :line :kind :target for a dangling tag."
  [spec-dir]
  (let [m (missing spec-dir)]
    {:missing m :ok (empty? m)}))

(defn -main [& [dir]]
  (let [{:keys [missing ok]} (check! (or dir "spec"))]
    (if ok
      (println "triangulate: OK")
      (do
        (doseq [{:keys [file line kind target]} missing]
          (println (str "missing " kind " " target " (" file ":" line ")")))
        (println (str "triangulate: " (count missing) " missing var(s)"))))
    (when-not ok (System/exit 3))
    nil))
