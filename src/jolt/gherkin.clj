;; jolt.gherkin — a dependency-free Gherkin BDD runner for jolt (Clojure on Chez
;; Scheme). It reads .feature files and runs each step against a vector of
;; [regex fn] step definitions.
;;
;;   (require '[jolt.gherkin :as g])
;;   (g/run! step-defs "spec")
;;
;; Supported Gherkin: Feature, Background, Scenario, Scenario Outline + Examples
;; (with <param> substitution), Given/When/Then/And, and @tags (e.g.
;; @covered-by <ns/fn>, @stub).
;;
;; Step-def conventions: a step fn returns truthy (pass), throws (g/pending! msg)
;; to mark a TDD stub (pending), or throws otherwise (fail). The fn's args are
;; the regex capture groups (strings), after <param> substitution.
(ns jolt.gherkin
  (:refer-clojure :exclude [run!])
  (:require [clojure.string :as str]
            [clojure.java.io :as io]
            [jolt.gherkin.pure :as pure]))

;; ---- the step-def conventions ----
(defn pending!
  "Mark a step as a TDD stub (not implemented yet). Reported as 'stubbed'."
  [msg]
  (throw (ex-info "pending" {:pending true :msg msg})))

(defn assert!
  "Assert `ok`; throw `msg` when false. Returns truthy on success."
  [ok msg]
  (when-not ok (throw (ex-info msg {:fail true})))
  true)

;; ---- table rows (Examples) ----
;; table + param handling live in jolt.gherkin.pure so writ (which checks pure
;; code only) can verify them; these re-export them under the same names.
(def table-row pure/table-row)
(def examples->rows pure/examples->rows)
(def subst pure/subst)

;; ---- parser ----
(defn- step? [l] (re-matches #"\s+(Given|When|Then|And) .+" l))
(defn- step->map [l]
  (let [[_ kw text] (re-matches #"\s+(Given|When|Then|And) (.+)" l)]
    {:kw (keyword (str/lower-case kw)) :text (str kw " " text)}))

(defn parse-feature [path]
  (let [lines (map-indexed (fn [i s] [(inc i) s]) (str/split-lines (slurp path)))]
    (loop [ls lines feature nil ftags [] background [] scenarios [] tags [] cur nil]
      (if (empty? ls)
        {:file path :feature feature :tags ftags :background background :scenarios scenarios}
        (let [[n l] (first ls)
              tl (str/triml l)]
          (cond
            ;; tags: allow leading whitespace
            (str/starts-with? tl "@")
            (recur (rest ls) feature ftags background scenarios (conj tags (str/trim (subs tl 1))) cur)

            (str/starts-with? tl "Feature:")
            (recur (rest ls) (str/trim (subs tl 8)) tags background scenarios [] cur)

            (str/starts-with? tl "Background:")
            (recur (rest ls) feature ftags background scenarios tags :background)

            (str/starts-with? tl "Scenario Outline:")
            (recur (rest ls) feature ftags background
                   (conj scenarios {:name (str/trim (subs tl 17)) :line n :tags tags :steps [] :examples []})
                   [] (count scenarios))

            (str/starts-with? tl "Scenario:")
            (recur (rest ls) feature ftags background
                   (conj scenarios {:name (str/trim (subs tl 9)) :line n :tags tags :steps [] :examples []})
                   [] (count scenarios))

            ;; table row (Examples data for the current scenario)
            (and cur (number? cur) (str/starts-with? (str/trim l) "|"))
            (recur (rest ls) feature ftags background
                   (update scenarios cur update :examples conj (table-row l))
                   tags cur)

            (step? l)
            (let [s (assoc (step->map l) :line n)]
              (if (= cur :background)
                (recur (rest ls) feature ftags (conj background s) scenarios tags cur)
                (recur (rest ls) feature ftags background
                       (update scenarios cur update :steps conj s) tags cur)))

            :else (recur (rest ls) feature ftags background scenarios tags cur)))))))

;; ---- running ----
(defn run-step [step-defs text]
  (let [m (some (fn [[pat f]] (when-let [m (re-matches pat text)] [m f])) step-defs)]
    (cond
      (nil? m) {:status :undefined :text text}
      :else (let [[match f] m groups (if (vector? match) (rest match) [])]
              (try (if (apply f groups) {:status :pass} {:status :fail :error "returned falsey"})
                   (catch clojure.lang.ExceptionInfo e
                     (if (:pending (ex-data e))
                       {:status :pending :error (:msg (ex-data e))}
                       {:status :fail :error (ex-message e)}))
                   (catch Throwable e {:status :fail :error (str e)}))))))

(defn run!
  "Run the .feature files under `spec-dir` against `step-defs`. Prints a report
  and returns a summary map of counts (keys :pass :pending :fail :undefined)."
  [step-defs spec-dir]
  (let [features (->> (file-seq (io/file spec-dir))
                      (filter #(str/ends-with? (.getName ^java.io.File %) ".feature"))
                      (sort-by str)
                      (map parse-feature))
        marks {:pass "  ✓" :pending "  -" :fail "  ✗" :undefined "  ?"}
        results (atom [])]
    (doseq [f features]
      (println (str "Feature: " (:feature f) "  [" (str/join " " (map #(str "@" %) (:tags f))) "]"))
      (doseq [s (:scenarios f)]
        (let [instances (if (seq (:examples s)) (examples->rows (:examples s)) [{}])]
          (doseq [bindings instances]
            (let [label (if (seq bindings)
                          (str "  Scenario: " (:name s) "  <" (str/join ", " (map (comp str val) bindings)) ">")
                          (str "  Scenario: " (:name s)))]
              (println (str label "  [" (str/join " " (map #(str "@" %) (:tags s))) "]"))
              (doseq [st (concat (:background f) (:steps s))]
                (let [text (subst (:text st) bindings)
                      r (run-step step-defs text)]
                  (swap! results conj r)
                  (println (str "    " (marks (:status r)) " " text))
                  (when (= :fail (:status r)) (println (str "      FAIL: " (:error r))))
                  (when (= :pending (:status r)) (println (str "      stub: " (:error r))))))))))
      (println))
    (let [counts (frequencies (map :status @results))]
      (println (str "TOTAL: " (:pass counts 0) " covered, " (:pending counts 0) " stubbed, "
                    (:fail counts 0) " fail, " (:undefined counts 0) " undefined"))
      counts)))

(defn- tag-values
  "The distinct values of `tag` tags (strings like \"covered-by-writ X\") across
  the .feature files under spec-dir. Pure: a tag is a string, so this carries no
  writ or clojure.test dependency."
  [spec-dir tag]
  (->> (file-seq (io/file spec-dir))
       (filter #(str/ends-with? (.getName ^java.io.File %) ".feature"))
       ;; a @helper feature is exempt from coverage: its tags name nothing that
       ;; must resolve (same rule triangulate applies), so check! does not try
       ;; to require a namespace a helper references spec-first.
       (remove (fn [f] (some #(= "helper" %) (:tags (parse-feature (.getPath ^java.io.File f))))))
       (mapcat (fn [f] (let [p (parse-feature (.getPath ^java.io.File f))]
                         (concat (:tags p) (mapcat :tags (:scenarios p))))))
       (filter #(str/starts-with? % (str tag " ")))
       (map #(subs % (count (str tag " "))))
       distinct))

(defn covered-by-writ
  "The distinct writ spec namespaces named by @covered-by-writ tags."
  [spec-dir]
  (tag-values spec-dir "covered-by-writ"))

(defn covered-by-test
  "The distinct test vars named by @covered-by-test tags (ns/var symbols)."
  [spec-dir]
  (tag-values spec-dir "covered-by-test"))
