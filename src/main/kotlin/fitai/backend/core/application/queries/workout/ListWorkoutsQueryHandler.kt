package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult

class ListWorkoutsQueryHandler(
    private val workoutRepository: WorkoutReadRepository
) {
    fun handle(query: ListWorkoutsQuery): DomainResult<List<WorkoutSummary>> {
        if (query.status != null && (query.status.isEmpty() || query.status.any { it !in setOf("scheduled", "in_progress", "finished") })) {
            return DomainResult.failure("workout.status.invalid", "Invalid workout status")
        }
        if (query.limit !in 1..100) {
            return DomainResult.failure("workout.limit.invalid", "Limit must be between 1 and 100")
        }
        if (query.offset < 0) {
            return DomainResult.failure("workout.offset.invalid", "Offset must be non-negative")
        }
        return DomainResult.success(workoutRepository.list(
            query.userId,
            query.status,
            query.scheduledFrom,
            query.scheduledTo,
            query.limit,
            query.offset,
        ))
    }
}
