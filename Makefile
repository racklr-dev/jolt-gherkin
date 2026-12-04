JOLT ?= /home/jm/.local/bin/jolt

.PHONY: spec check

# Run jolt-gherkin against its own spec (the self-test).
spec:
	$(JOLT) -M:test

# Run writ laws + clojure.test vars named by @covered-by-writ / @covered-by-test.
check:
	$(JOLT) -M:check
