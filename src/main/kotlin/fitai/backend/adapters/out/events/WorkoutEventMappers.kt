package fitai.backend.adapters.out.events

import fitai.backend.core.domain.model.workout.events.WorkoutCompleted
import fitai.backend.core.domain.model.workout.events.WorkoutResultsChanged
import fitai.backend.shared.application.port.out.DomainEventMapper
import fitai.backend.shared.domain.DomainEvent
import fitai.backend.adapters.events.WorkoutEventTypes
import org.springframework.stereotype.Component

@Component
class WorkoutCompletedMapper : DomainEventMapper {
    override val eventClass = WorkoutCompleted::class
    override val eventType = WorkoutEventTypes.COMPLETED
    override fun payload(event: DomainEvent): Any {
        val workoutEvent = event as WorkoutCompleted
        return mapOf("user_id" to workoutEvent.userId, "workout_id" to workoutEvent.workoutId.toString())
    }
}

@Component
class WorkoutResultsChangedMapper : DomainEventMapper {
    override val eventClass = WorkoutResultsChanged::class
    override val eventType = WorkoutEventTypes.RESULTS_CHANGED
    override fun payload(event: DomainEvent): Any {
        val workoutEvent = event as WorkoutResultsChanged
        return mapOf("user_id" to workoutEvent.userId, "workout_id" to workoutEvent.workoutId.toString())
    }
}
