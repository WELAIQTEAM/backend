package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository

class GetCompletionPreviewQueryHandler(
    private val workoutRepository: WorkoutReadRepository
) {
    fun handle(query: GetCompletionPreviewQuery): CompletionPreviewDetail? =
        workoutRepository.completionPreview(query.userId, query.workoutId)
}
