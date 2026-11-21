package fitai.backend.adapters.out.postgres.outbox

import fitai.backend.shared.application.port.out.DomainEventDispatcher
import fitai.backend.shared.application.port.out.DomainEventMapper
import fitai.backend.shared.domain.DomainEvent
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp

@Repository
class OutboxEventDispatcher(
    private val jdbc: JdbcTemplate,
    private val objectMapper: ObjectMapper,
    mappers: List<DomainEventMapper>,
) : DomainEventDispatcher {
    private val mappersByClass = mappers.associateBy { it.eventClass }.also {
        require(it.size == mappers.size) { "Duplicate domain event mapper" }
        require(mappers.map { mapper -> mapper.eventType }.distinct().size == mappers.size) { "Duplicate event type" }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    override fun dispatch(events: List<DomainEvent>) {
        events.forEach { event ->
            val mapper = requireNotNull(mappersByClass[event::class]) {
                "No outbox mapper registered for ${event.javaClass.name}"
            }
            val payload = objectMapper.writeValueAsString(mapper.payload(event))
            jdbc.update(
                "insert into outbox_messages(id, event_type, occurred_at, payload) values (?, ?, ?, cast(? as jsonb))",
                event.eventId, mapper.eventType, Timestamp.from(event.occurredAt), payload,
            )
        }
    }
}
