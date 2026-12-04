(ns jolt.gherkin.pure
  "The pure functions of jolt.gherkin: table-row, examples->rows and subst.
  Kept in their own namespace because writ checks pure code only; the parent
  jolt.gherkin does IO and throws, which writ rejects."
  (:require [clojure.string :as str]))

(defn table-row [l]
  (->> (str/split l #"\|")
       (map str/trim)
       (remove str/blank?)
       vec))

(defn examples->rows [rows]
  (let [header (first rows)]
    (vec (map (fn [cells] (zipmap (map keyword header) cells)) (rest rows)))))

(defn subst [text bindings]
  (reduce (fn [t [k v]] (str/replace t (str "<" (name k) ">") v)) text bindings))
