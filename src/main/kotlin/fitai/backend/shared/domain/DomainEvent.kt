package fitai.backend.shared.domain

import java.time.Instant
import java.util.UUID

/** An internal business fact, not an external integration message. */
abstract class DomainEvent(
    val eventId: UUID = UUID.randomUUID(),
    val occurredAt: Instant = Instant.now(),
)
