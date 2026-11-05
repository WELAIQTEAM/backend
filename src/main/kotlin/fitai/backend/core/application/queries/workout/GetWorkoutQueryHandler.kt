package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.core.ports.catalog.CatalogReadRepository

class GetWorkoutQueryHandler(
    private val workoutRepository: WorkoutReadRepository,
    private val catalog: CatalogReadRepository,
) {
    fun handle(query: GetWorkoutQuery): WorkoutDetail? {
        val workout = workoutRepository.findById(query.userId, query.workoutId) ?: return null
        val ids = (workout.plan.map { it.exerciseId } + workout.executions.mapNotNull { it.actualExerciseId }).distinct()
        return workout.copy(exercises = catalog.exercisesByIds(ids))
    }
}
