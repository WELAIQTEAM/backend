package fitai.backend.shared.application.port.out

import fitai.backend.shared.domain.DomainEvent

/** Internal event delivery after successful commit. Delivery guarantees belong to the adapter. */
fun interface DomainEventDispatcher {
    fun dispatch(events: List<DomainEvent>)
}
