JOLT ?= /home/jm/.local/bin/jolt

.PHONY: spec

# Run jolt-gherkin against its own spec (the self-test).
spec:
	$(JOLT) -M:test
