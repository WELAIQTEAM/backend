package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.ScheduledDateOrder
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import java.time.LocalDate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ListWorkoutsQuery(
    val userId: String,
    val status: List<String>? = null,
    val limit: Int = 50,
    val offset: Int = 0,
    val programId: java.util.UUID? = null,
    val sort: String = "scheduledAt:asc",
    val scheduledFrom: LocalDate? = null,
    val scheduledTo: LocalDate? = null,
)

@Service
class ListWorkoutsQueryHandler(
    private val workoutRepository: WorkoutReadRepository,
    private val catalogRepository: CatalogReadRepository,
) {
    @Transactional(readOnly = true)
    fun handle(query: ListWorkoutsQuery): DomainResult<List<WorkoutDetail>> {
        if (query.status != null && (query.status.isEmpty() || query.status.any { it !in setOf("scheduled", "in_progress", "finished", "skipped") })) {
            return DomainResult.failure("workout.status.invalid", "Invalid workout status")
        }
        if (query.limit !in 1..100) {
            return DomainResult.failure("workout.limit.invalid", "Limit must be between 1 and 100")
        }
        if (query.offset < 0) {
            return DomainResult.failure("workout.offset.invalid", "Offset must be non-negative")
        }
        val scheduledDateOrder = when (query.sort) {
            "scheduledAt:asc" -> ScheduledDateOrder.ASC
            "scheduledAt:desc" -> ScheduledDateOrder.DESC
            else -> return DomainResult.failure("workout.sort.invalid", "Sort must be scheduledAt:asc or scheduledAt:desc")
        }
        val workouts = workoutRepository.list(
            query.userId,
            query.status,
            query.limit,
            query.offset,
            query.programId,
            scheduledDateOrder,
            scheduledFrom = query.scheduledFrom,
            scheduledTo = query.scheduledTo,
        )
        val idsByWorkout = workouts.map { workout ->
            (workout.plan.map { it.exerciseId } + workout.executions.mapNotNull { it.actualExerciseId }).distinct()
        }
        val exercises = catalogRepository.exercisesByIds(idsByWorkout.flatten().distinct()).associateBy { it.id }
        return DomainResult.success(workouts.mapIndexed { index, workout ->
            workout.copy(exercises = idsByWorkout[index].mapNotNull { exercises[it] })
        })
    }
}
