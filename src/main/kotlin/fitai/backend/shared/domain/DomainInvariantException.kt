package fitai.backend.shared.domain

class DomainInvariantException(val error: DomainError) : IllegalStateException(
    "Domain invariant violated: ${error.code}: ${error.message}",
)
