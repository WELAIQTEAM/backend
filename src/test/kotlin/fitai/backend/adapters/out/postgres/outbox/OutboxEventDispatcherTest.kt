package fitai.backend.adapters.out.postgres.outbox

import fitai.backend.adapters.out.events.WorkoutCompletedMapper
import fitai.backend.core.domain.model.workout.events.WorkoutCompleted
import fitai.backend.core.domain.model.workout.events.WorkoutResultsChanged
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.jdbc.core.JdbcTemplate
import tools.jackson.databind.json.JsonMapper
import java.sql.Timestamp
import java.util.UUID

class OutboxEventDispatcherTest {
    @Test
    fun `stores the original event id type timestamp and mapped payload`() {
        val jdbc = Mockito.mock(JdbcTemplate::class.java)
        val mapper = JsonMapper.builder().build()
        val eventMapper = WorkoutCompletedMapper()
        val dispatcher = OutboxEventDispatcher(jdbc, mapper, listOf(eventMapper))
        val event = WorkoutCompleted("user", UUID.randomUUID())
        dispatcher.dispatch(listOf(event))
        Mockito.verify(jdbc).update(
            "insert into outbox_messages(id, event_type, occurred_at, payload) values (?, ?, ?, cast(? as jsonb))",
            event.eventId, eventMapper.eventType, Timestamp.from(event.occurredAt),
            mapper.writeValueAsString(eventMapper.payload(event)),
        )
    }

    @Test
    fun `unknown and duplicate event mappers fail rather than dropping events`() {
        val jdbc = Mockito.mock(JdbcTemplate::class.java)
        val mapper = JsonMapper.builder().build()
        val eventMapper = WorkoutCompletedMapper()
        assertThrows(IllegalArgumentException::class.java) {
            OutboxEventDispatcher(jdbc, mapper, listOf(eventMapper, WorkoutCompletedMapper()))
        }
        val dispatcher = OutboxEventDispatcher(jdbc, mapper, listOf(eventMapper))
        assertThrows(IllegalArgumentException::class.java) {
            dispatcher.dispatch(listOf(WorkoutResultsChanged("user", UUID.randomUUID())))
        }
        Mockito.verifyNoInteractions(jdbc)
    }
}
