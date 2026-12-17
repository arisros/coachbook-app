MODULES := backend,mockpay,frontend

.PHONY: format format-check

# The aggregator pom has no Spotless plugin, so run the goal on the modules only.
format:
	mvn -q -pl $(MODULES) spotless:apply

format-check:
	mvn -q -pl $(MODULES) spotless:check
