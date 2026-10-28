package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository

class GetWorkoutQueryHandler(
    private val workoutRepository: WorkoutReadRepository
) {
    fun handle(query: GetWorkoutQuery): WorkoutDetail? =
        workoutRepository.findById(query.userId, query.workoutId)
}
