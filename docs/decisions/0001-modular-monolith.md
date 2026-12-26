# ADR 0001: Modular monolith with Spring Modulith
Status: accepted
Decision: one deployable, strict module boundaries verified in CI. Microservices rejected for the first release (operational cost, no scale evidence).
Consequence: modules communicate through public APIs and events so high-load modules can be extracted later.
