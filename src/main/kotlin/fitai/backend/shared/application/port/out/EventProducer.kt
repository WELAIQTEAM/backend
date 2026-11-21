package fitai.backend.shared.application.port.out

import java.time.Instant
import java.util.UUID

/** Stable envelope used for delivery and consumer-side deduplication. */
data class EventMessage(
    val eventId: UUID,
    val eventType: String,
    val occurredAt: Instant,
    val payload: String,
)

/**
 * Return only after the delivery destination has acknowledged acceptance.
 * Throw on failure. Delivery is at least once; consumers must handle duplicates.
 * A broker adapter must wait for broker acknowledgement, not enqueue locally.
 */
fun interface EventProducer {
    fun produce(message: EventMessage)
}
