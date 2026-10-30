package fitai.backend.core.ports.workout

import fitai.backend.core.domain.model.workout.Workout
import java.util.UUID

/** The caller owns the transaction around load, domain operation, and save. */
interface WorkoutRepository {
    fun findInProgress(userId: String): Workout?
    fun findForUpdate(userId: String, workoutId: UUID): Workout?
    fun save(workout: Workout)
    fun delete(workout: Workout)
}
