package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.workout.PlannedExerciseDraft
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.domain.model.workout.WorkoutPlan
import fitai.backend.shared.domain.getOrThrow
import java.time.Instant
import java.util.UUID

internal fun startedWorkout(
    exercises: List<PlannedExerciseDraft> = emptyList(),
    at: Instant = Instant.parse("2025-01-01T10:00:00Z"),
    groups: List<IntRange> = emptyList(),
    user: String = "user",
    program: UUID = UUID.randomUUID(),
    template: UUID = UUID.randomUUID(),
): Workout {
    var plan = WorkoutPlan.fromDrafts(exercises).getOrThrow()
    for (group in groups) {
        val ids = group.map { plan.exercises[it].id }
        plan = plan.addSuperset(UUID.randomUUID(), ids).getOrThrow()
    }
    return Workout.startFromTemplate(user, program, template, "Workout", plan, at)
}
