package fitai.backend.shared.application.port.out

import fitai.backend.shared.domain.DomainEvent

/** Persist pending events in the caller's transaction alongside the aggregate. */
fun interface DomainEventDispatcher {
    fun dispatch(events: List<DomainEvent>)
}
