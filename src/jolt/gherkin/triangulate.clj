;; jolt.gherkin.triangulate — the triangulation gate. Bidirectional: every
;; @covered-by-test / @covered-by-writ tag must name a var (or ns) that resolves
;; (a dangling tag fails), AND every deftest var in a tagged namespace must be
;; tagged (an orphan var fails). Both are reported with file:line (missing) or
;; ns/var (orphan) and fail with exit code 3.
;;
;; A @helper feature file is exempt from coverage: its tags are not required to
;; resolve and it contributes no orphan requirement (it is still parsed; a parse
;; error still fails — see faraday_bdd.feature).
;;
;; module-must-match-dir is OPT-IN (opt-in via check!'s :module-match? true): it
;; reports a tag whose namespace module (the segment after jolt./faraday.)
;; disagrees with the feature file's first directory under spec-dir. It is off
;; by default because a consumer whose naming differs (or whose files are still
;; flat) would fail spuriously — flip it on after the flat->module migration.
(ns jolt.gherkin.triangulate
  (:require [clojure.string :as str]
            [clojure.java.io :as io]
            [jolt.gherkin :as g]))

(def kinds
  ["covered-by-test" "covered-by-writ"])

(defn resolve-target
  "Resolve a tag's target: a clojure.test var (covered-by-test) or a namespace
  (covered-by-writ). Returns the var/ns, or nil when it does not exist (the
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

(defn helper?
  "A feature whose feature-level tags include @helper."
  [feature]
  (boolean (some #(= "helper" %) (:tags feature))))

(defn missing
  "The tags whose target does not resolve, each {:file :line :kind :target}.
  @helper features are exempt (their tags are not checked)."
  [spec-dir]
  (->> (feature-files spec-dir)
       (mapcat
         (fn [path]
           (let [f (jolt.gherkin/parse-feature path)]
             (when-not (helper? f) (tag-lines path)))))
       (remove (fn [{:keys [kind target]}] (resolve-target kind target)))))

;; ---- bidirectional: orphan vars ---------------------------------------------
(defn test-vars-in
  "The deftest var names (ns/var) in namespace ns-sym, or nil if it is absent.
  A deftest var carries :test in its metadata."
  [ns-sym]
  (when-let [n (find-ns ns-sym)]
    (->> (ns-publics n)
         (keep (fn [[s v]]
                 (when (and (:test (meta v)) (fn? @v))
                   (str ns-sym "/" s)))))))

(defn tagged-test-namespaces
  "The distinct namespaces named by @covered-by-test tags under spec-dir
  (non-helper features)."
  [spec-dir]
  (->> (feature-files spec-dir)
       (mapcat (fn [path] (when-not (helper? (jolt.gherkin/parse-feature path))
                            (tag-lines path))))
       (filter #(= "covered-by-test" (:kind %)))
       (map (comp namespace symbol :target))
       distinct))

(defn orphan-vars
  "Deftest vars in a tagged namespace that no @covered-by-test tag names. Each
  entry is the string ns/var."
  [spec-dir]
  (let [tagged (->> (feature-files spec-dir)
                    (mapcat (fn [path] (when-not (helper? (jolt.gherkin/parse-feature path))
                                         (tag-lines path))))
                    (filter #(= "covered-by-test" (:kind %)))
                    (map :target)
                    set)]
    (->> (tagged-test-namespaces spec-dir)
         (keep #(test-vars-in (symbol %)))
         (apply concat)
         (remove tagged)
         (sort))))

;; ---- opt-in: module-must-match-dir ------------------------------------------
(defn module-of-ns
  "The module segment of a tag namespace: the segment after jolt./faraday.
  e.g. faraday.core.cedar-test -> core. nil when there is no such prefix."
  [ns-str]
  (let [seg (str/split ns-str #"\.")]
    (when (>= (count seg) 2)
      (when (contains? #{"faraday" "jolt"} (first seg))
        (second seg)))))

(defn module-of-file
  "The first directory under spec-dir for a feature file, or nil when the file
  sits directly under spec-dir (no module subdirectory)."
  [file spec-dir]
  (let [rel (str/replace-first file (re-pattern (str "^" (java.util.regex.Pattern/quote spec-dir) "/?")) "")]
    (let [seg (str/split rel #"/")]
      (when (> (count seg) 1) (first seg)))))

(defn module-mismatches
  "[{:file :target :expected :got}] for tags whose namespace module disagrees
  with the file's directory module. Only files in a module subdirectory and
  tags with a module prefix are compared."
  [spec-dir]
  (for [path (feature-files spec-dir)
        {:keys [file line kind target]} (tag-lines path)
        :let [got (module-of-ns target)
              expected (module-of-file path spec-dir)]
        :when (and got expected (not= got expected))]
    {:file file :line line :target target :expected expected :got got}))

(defn check!
  "Triangulation over spec-dir. Returns {:missing [...] :orphans [...]
  :mismatches [...] :ok bool}. :missing entries carry :file :line :kind :target;
  :orphans are ns/var strings; :mismatches (only when module-match? is true)
  carry :file :line :target :expected :got."
  [spec-dir & {:keys [module-match?] :or {module-match? false}}]
  (let [m (missing spec-dir)
        o (orphan-vars spec-dir)
        mm (when module-match? (module-mismatches spec-dir))]
    {:missing m :orphans o :mismatches (or mm [])
     :ok (and (empty? m) (empty? o) (empty? mm))}))

(defn -main [& args]
  (let [[dir] (remove #(str/starts-with? % "--") args)
        module-match? (some #(= % "--module-match") args)
        {:keys [missing orphans mismatches ok]} (check! (or dir "spec") :module-match? module-match?)]
    (if ok
      (println "triangulate: OK")
      (do
        (doseq [{:keys [file line kind target]} missing]
          (println (str "missing " kind " " target " (" file ":" line ")")))
        (doseq [v orphans]
          (println (str "orphan test var " v " (no @covered-by-test tag)")))
        (doseq [{:keys [file line target expected got]} mismatches]
          (println (str "module mismatch " target " (" file ":" line ") tag module " got
                        " != dir " expected)))))
    (when-not ok (System/exit 3))
    nil))
