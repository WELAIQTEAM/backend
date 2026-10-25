package fitai.backend.shared.domain

/** Changes to an aggregate must pass through its root. */
abstract class AggregateRoot<ID : Any>(id: ID) : Entity<ID>(id) {
    private val pendingEvents = mutableListOf<DomainEvent>()

    val domainEvents: List<DomainEvent>
        get() = pendingEvents.toList()

    protected fun raise(event: DomainEvent) {
        pendingEvents += event
    }

    /** Call only when the application layer has safely handed off these events. */
    fun clearDomainEvents() {
        pendingEvents.clear()
    }
}
