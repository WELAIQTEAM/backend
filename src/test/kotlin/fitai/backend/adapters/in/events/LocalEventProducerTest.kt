package fitai.backend.adapters.`in`.events

import fitai.backend.core.application.commands.progress.RebuildWorkoutProgressCommand
import fitai.backend.adapters.events.WorkoutEventTypes
import fitai.backend.adapters.out.events.WorkoutCompletedMapper
import fitai.backend.adapters.out.events.WorkoutResultsChangedMapper
import fitai.backend.core.application.commands.progress.RebuildWorkoutProgressHandler
import fitai.backend.core.domain.model.workout.events.WorkoutCompleted
import fitai.backend.core.domain.model.workout.events.WorkoutResultsChanged
import fitai.backend.shared.application.port.out.EventMessage
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.UUID

class LocalEventProducerTest {
    private val message = EventMessage(UUID.randomUUID(), "test.event", Instant.parse("2025-01-01T00:00:00Z"), "{}")

    @Test
    fun `delivers the same envelope to every subscriber of the event type`() {
        val received = mutableListOf<EventMessage>()
        fun subscriber(type: String) = object : LocalEventHandler {
            override val eventTypes = setOf(type)
            override fun handle(message: EventMessage) { received.add(message) }
        }
        val producer = LocalEventProducer(listOf(subscriber("test.event"), subscriber("test.event"), subscriber("other.event")))
        producer.produce(message)
        assertEquals(listOf(message, message), received)
    }

    @Test
    fun `fails when no subscriber exists or a subscriber fails`() {
        assertThrows(IllegalStateException::class.java) { LocalEventProducer(emptyList()).produce(message) }
        val failing = object : LocalEventHandler {
            override val eventTypes = setOf("test.event")
            override fun handle(message: EventMessage) { error("delivery failed") }
        }
        assertThrows(IllegalStateException::class.java) { LocalEventProducer(listOf(failing)).produce(message) }
    }

    @Test
    fun `workout event mappers and progress consumer agree on both payloads`() {
        val workoutId = UUID.randomUUID()
        val objectMapper = JsonMapper.builder().build()
        val handler = Mockito.mock(RebuildWorkoutProgressHandler::class.java)
        val consumer = WorkoutProgressMessageHandler(handler, objectMapper)
        val events = listOf(WorkoutCompleted("user", workoutId), WorkoutResultsChanged("user", workoutId))
        val mappers = listOf(WorkoutCompletedMapper(), WorkoutResultsChangedMapper())
        events.zip(mappers).forEach { (event, mapper) ->
            assertTrue(mapper.eventType in consumer.eventTypes)
            consumer.handle(EventMessage(event.eventId, mapper.eventType, event.occurredAt,
                objectMapper.writeValueAsString(mapper.payload(event))))
        }
        Mockito.verify(handler, Mockito.times(2)).handle(RebuildWorkoutProgressCommand("user", workoutId))
    }

    @Test
    fun `malformed workout payload is rejected`() {
        val handler = Mockito.mock(RebuildWorkoutProgressHandler::class.java)
        val consumer = WorkoutProgressMessageHandler(handler, JsonMapper.builder().build())
        val invalid = message.copy(eventType = WorkoutEventTypes.COMPLETED, payload = """{"user_id":null,"workout_id":"${UUID.randomUUID()}"}""")
        assertThrows(IllegalArgumentException::class.java) { consumer.handle(invalid) }
        Mockito.verifyNoInteractions(handler)
    }
}
