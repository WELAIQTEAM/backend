package fitai.backend.adapters.out.postgres.outbox

import fitai.backend.shared.application.port.out.EventMessage
import fitai.backend.shared.application.port.out.EventProducer
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class OutboxProcessor(private val jdbc: JdbcTemplate, private val producer: EventProducer) {
    @Transactional
    fun process(id: UUID) {
        val message = jdbc.queryForObject(
            "select id, event_type, occurred_at, payload from outbox_messages where id = ? and processed_at is null",
            { rs, _ -> EventMessage(
                eventId = rs.getObject("id", UUID::class.java),
                eventType = rs.getString("event_type"),
                occurredAt = rs.getTimestamp("occurred_at").toInstant(),
                payload = rs.getString("payload"),
            ) }, id,
        )
        producer.produce(message)
        jdbc.update("update outbox_messages set processed_at = now(), attempts = attempts + 1, last_error = null where id = ?", id)
    }
}

@Component
@EnableScheduling
class OutboxJob(private val jdbc: JdbcTemplate, private val processor: OutboxProcessor) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${fitai.outbox.delay-ms:1000}")
    fun run() {
        val ids = jdbc.queryForList("select id from outbox_messages where processed_at is null order by attempts, occurred_at, id limit 100", UUID::class.java).filterNotNull()
        ids.forEach { id ->
            try {
                processor.process(id)
            } catch (exception: Exception) {
                log.error("Failed to process outbox message {}", id, exception)
                jdbc.update("update outbox_messages set attempts = attempts + 1, last_error = ? where id = ?", exception.javaClass.simpleName, id)
            }
        }
    }
}
