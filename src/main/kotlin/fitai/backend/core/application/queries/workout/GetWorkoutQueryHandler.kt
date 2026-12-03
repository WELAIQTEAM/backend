package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class GetWorkoutQuery(val userId: String, val workoutId: UUID)

@Service
class GetWorkoutQueryHandler(
    private val workoutRepository: WorkoutReadRepository,
    private val catalogRepository: CatalogReadRepository,
) {
    @Transactional(readOnly = true)
    fun handle(query: GetWorkoutQuery): DomainResult<WorkoutDetail> {
        val workout = workoutRepository.findById(query.userId, query.workoutId)
            ?: return DomainResult.failure("workout.not_found", "Workout not found")
        val ids = (workout.plan.map { it.exerciseId } + workout.executions.mapNotNull { it.actualExerciseId }).distinct()
        return DomainResult.success(workout.copy(exercises = catalogRepository.exercisesByIds(ids)))
    }
}
