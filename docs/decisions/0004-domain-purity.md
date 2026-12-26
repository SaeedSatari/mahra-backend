# ADR 0004: Domain purity rule
Status: accepted
Decision: domain packages may not depend on Spring or Hibernate. jakarta.persistence annotations are allowed in domain classes (pragmatic DDD) to avoid duplicating every entity.
Trade-off: slightly less pure than separate persistence models; much less mapping code. Revisit if it causes leakage.
