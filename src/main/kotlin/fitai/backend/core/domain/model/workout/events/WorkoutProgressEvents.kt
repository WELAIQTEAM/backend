package fitai.backend.core.domain.model.workout.events

import fitai.backend.shared.domain.DomainEvent
import java.util.UUID

class WorkoutCompleted(val userId: String, val workoutId: UUID) : DomainEvent()
class WorkoutResultsChanged(val userId: String, val workoutId: UUID) : DomainEvent()
