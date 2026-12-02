package fitai.backend.core.domain.model.workout.events

import fitai.backend.core.domain.model.workout.WorkoutStatus
import fitai.backend.shared.domain.DomainEvent
import java.time.Instant
import java.util.UUID

class WorkoutStatusChanged(val userId: String, val programId: UUID, val workoutId: UUID,
    val from: WorkoutStatus, val to: WorkoutStatus, at: Instant) : DomainEvent(occurredAt = at)
