package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ListWorkoutHistoryQuery(
    val userId: String,
    val from: Instant,
    val to: Instant,
    val limit: Int,
    val offset: Int,
)

@Service
class ListWorkoutHistoryQueryHandler(
    private val workoutRepository: WorkoutReadRepository,
    private val catalogRepository: CatalogReadRepository,
) {
    @Transactional(readOnly = true)
    fun handle(query: ListWorkoutHistoryQuery): DomainResult<List<WorkoutDetail>> {
        if (query.from > query.to) {
            return DomainResult.failure("workout.history.range.invalid", "Start must not be after end")
        }
        if (query.limit !in 1..100) {
            return DomainResult.failure("workout.limit.invalid", "Limit must be between 1 and 100")
        }
        if (query.offset < 0) {
            return DomainResult.failure("workout.offset.invalid", "Offset must be non-negative")
        }
        val workouts = workoutRepository.history(query.userId, query.from, query.to, query.limit, query.offset)
        val ids = workouts.flatMap { workout ->
            workout.executions.mapNotNull { execution ->
                execution.actualExerciseId ?: workout.plan.firstOrNull { it.id == execution.plannedExerciseId }?.exerciseId
            }
        }.distinct()
        val exercises = catalogRepository.exercisesByIds(ids).associateBy { it.id }
        return DomainResult.success(workouts.map { workout ->
            val workoutIds = workout.executions.mapNotNull { execution ->
                execution.actualExerciseId ?: workout.plan.firstOrNull { it.id == execution.plannedExerciseId }?.exerciseId
            }.distinct()
            workout.copy(exercises = workoutIds.mapNotNull(exercises::get))
        })
    }
}
