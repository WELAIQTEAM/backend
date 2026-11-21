package fitai.backend.adapters.`in`.events

import fitai.backend.adapters.events.WorkoutEventTypes
import fitai.backend.core.application.commands.progress.RebuildWorkoutProgressCommand
import fitai.backend.core.application.commands.progress.RebuildWorkoutProgressHandler
import fitai.backend.shared.application.port.out.EventMessage
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.util.UUID

@Component
class WorkoutProgressMessageHandler(
    private val handler: RebuildWorkoutProgressHandler,
    private val objectMapper: ObjectMapper,
) : LocalEventHandler {
    override val eventTypes = setOf(WorkoutEventTypes.COMPLETED, WorkoutEventTypes.RESULTS_CHANGED)

    override fun handle(message: EventMessage) {
        val payload = objectMapper.readTree(message.payload)
        val userNode = requireNotNull(payload.get("user_id"))
        val workoutNode = requireNotNull(payload.get("workout_id"))
        require(userNode.isString && workoutNode.isString) { "Invalid workout event payload" }
        val userId = userNode.stringValue().also { require(it.isNotBlank()) }
        val workoutId = UUID.fromString(workoutNode.stringValue())
        handler.handle(RebuildWorkoutProgressCommand(userId = userId, workoutId = workoutId))
    }
}
