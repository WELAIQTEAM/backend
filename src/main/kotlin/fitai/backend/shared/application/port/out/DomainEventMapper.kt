package fitai.backend.shared.application.port.out

import fitai.backend.shared.domain.DomainEvent
import kotlin.reflect.KClass

/** Converts one domain event to a stable integration message type and payload. */
interface DomainEventMapper {
    val eventClass: KClass<out DomainEvent>
    val eventType: String
    fun payload(event: DomainEvent): Any
}
