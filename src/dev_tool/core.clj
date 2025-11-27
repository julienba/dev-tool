(ns dev-tool.core
  (:require [clojure.pprint]
            [clojure.repl :refer [demunge]]
            [clojure.repl.deps :refer [add-libs]]
            [clojure.string :as string]
            [clojure.test]))

(defn run-test [ns]
  (let [report (atom [])]
    (tap> report)
    (with-redefs [clojure.test/do-report #(swap! report conj %)]
      (clojure.test/run-tests ns))))

(defn redirect-log-to-tap!
  "Source: https://github.com/seancorfield/dot-clojure/blob/4431e13ed66aa9eabb424b6b89a10639b5f3f71d/src/org/corfield/dev/repl.clj#L87"
  []
  ;; if Portal and clojure.tools.logging are both present,
  ;; cause all (successful) logging to also be tap>'d:
  (try
    ;; if we have Portal on the classpath...
    (require 'portal.console)
    ;; ...then install a tap> ahead of tools.logging:
    (let [log-star (requiring-resolve 'clojure.tools.logging/log*)
          log*-fn  (deref log-star)]
      (alter-var-root
       log-star
       (constantly
        (fn [logger level throwable message]
          (try
            (let [^StackTraceElement frame (nth (.getStackTrace (Throwable. "")) 2)
                  class-name (symbol (demunge (.getClassName frame)))]
              ;; only called for enabled log levels:
              (tap>
               (with-meta
                 {:form     '()
                  :level    level
                  :result   (or throwable message)
                  :ns       (symbol (or (namespace class-name)
                                        ;; fully-qualified classname - strip class:
                                        (string/replace (name class-name) #"\.[^\.]*$" "")))
                  :file     (.getFileName frame)
                  :line     (.getLineNumber frame)
                  :column   0
                  :time     (java.util.Date.)
                  :runtime  :clj}
                 {:dev.repl/logging true})))
            (catch Throwable _))
          (log*-fn logger level throwable message)))))
    (println "Logging will be tap>'d...")
    (catch Throwable _)))

(defn md-tap> [md-string]
  (tap>
   (with-meta
     [:portal.viewer/markdown md-string]
     {:portal.viewer/default :portal.viewer/hiccup})))

(defn load-snitch! []
  (add-libs '{org.clojars.abhinav/snitch {:mvn/version "0.1.16"}})
  (require '[snitch.core :refer [defn* defmethod* *fn *let]]))

(prn "dev-tool Loaded!")
