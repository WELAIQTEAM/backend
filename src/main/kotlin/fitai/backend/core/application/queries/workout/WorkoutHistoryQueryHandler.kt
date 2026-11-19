package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import java.time.Instant

data class WorkoutHistoryQuery(
    val userId: String,
    val from: Instant,
    val to: Instant,
    val limit: Int,
    val offset: Int,
)

@Service
class WorkoutHistoryQueryHandler(
    private val workoutRepository: WorkoutReadRepository,
    private val catalogRepository: CatalogReadRepository,
) {
    fun handle(query: WorkoutHistoryQuery): DomainResult<List<WorkoutDetail>> {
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
