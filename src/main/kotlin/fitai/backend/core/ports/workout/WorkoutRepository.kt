package fitai.backend.core.ports.workout

import fitai.backend.core.domain.model.workout.PerformedSetValues
import fitai.backend.core.domain.model.workout.Workout
import java.util.UUID

data class RecordedWorkoutStart(val workoutId: UUID?, val signature: String)

/** The caller owns the transaction around load, domain operation, and save. */
interface WorkoutRepository {
    fun lastPerformedSets(userId: String, exerciseId: UUID): List<PerformedSetValues>
    fun findStart(userId: String, key: UUID): RecordedWorkoutStart?
    fun recordStart(workoutId: UUID, key: UUID, signature: String)
    fun findInProgress(userId: String): Workout?
    fun findForUpdate(userId: String, workoutId: UUID): Workout?
    fun save(workout: Workout)
    fun delete(workout: Workout)
}
