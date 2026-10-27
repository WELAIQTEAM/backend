package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository
import java.time.LocalDate

data class ListWorkoutsFilter(
    val status: String? = null,
    val scheduledFrom: LocalDate? = null,
    val scheduledTo: LocalDate? = null,
    val limit: Int = 50,
    val offset: Int = 0,
)

class ListWorkoutsQuery(private val workouts: WorkoutReadRepository) {
    fun handle(userId: String, filter: ListWorkoutsFilter = ListWorkoutsFilter()): List<WorkoutSummary> {
        require(filter.status == null || filter.status in setOf("scheduled", "in_progress", "finished")) {
            "Invalid workout status"
        }
        require(filter.limit in 1..100) { "Limit must be between 1 and 100" }
        require(filter.offset >= 0) { "Offset must be non-negative" }
        return workouts.list(
            userId,
            filter.status,
            filter.scheduledFrom,
            filter.scheduledTo,
            filter.limit,
            filter.offset,
        )
    }
}
