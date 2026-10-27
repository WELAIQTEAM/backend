package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository
import java.util.UUID

class GetCompletionPreviewQuery(private val workouts: WorkoutReadRepository) {
    fun handle(userId: String, workoutId: UUID): CompletionPreviewDetail? =
        workouts.completionPreview(userId, workoutId)
}
