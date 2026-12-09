package fitai.backend.core.ports.progress

import fitai.backend.core.domain.model.progress.WorkoutProgress

interface ProgressProjectionRepository {
    fun delete(userId: String, workoutId: java.util.UUID)

    /** Replace both projections for the workout in the caller's transaction. */
    fun replace(progress: WorkoutProgress)
}
