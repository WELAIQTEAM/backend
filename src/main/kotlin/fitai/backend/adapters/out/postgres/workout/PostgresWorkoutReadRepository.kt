package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.PendingSetDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import fitai.backend.core.ports.workout.WorkoutReadRepository
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.util.UUID

@Repository
class PostgresWorkoutReadRepository(private val em: EntityManager) : WorkoutReadRepository {
    @Transactional(readOnly = true)
    override fun list(
        userId: String,
        status: List<String>?,
        scheduledFrom: LocalDate?,
        scheduledTo: LocalDate?,
        limit: Int,
        offset: Int,
    ): List<WorkoutSummary> {
        val where = mutableListOf("w.userId = :userId")
        if (status != null) {
            val predicates = status.distinct().map { value ->
                when (value) {
                    "scheduled" -> "w.startedAt is null"
                    "in_progress" -> "w.startedAt is not null and w.finishedAt is null"
                    "finished" -> "w.finishedAt is not null"
                    else -> error("Invalid workout status: $value")
                }
            }
            where += predicates.joinToString(" or ", "(", ")")
        }
        if (scheduledFrom != null) where += "w.scheduledDate >= :scheduledFrom"
        if (scheduledTo != null) where += "w.scheduledDate <= :scheduledTo"
        val query = em.createQuery(
            "select w from WorkoutJpaEntity w where ${where.joinToString(" and ")} " +
                "order by case when w.scheduledDate is null then 1 else 0 end, " +
                "w.scheduledDate desc, case when w.startedAt is null then 1 else 0 end, " +
                "w.startedAt desc, w.id",
            WorkoutJpaEntity::class.java,
        ).setParameter("userId", userId)
        if (scheduledFrom != null) query.setParameter("scheduledFrom", scheduledFrom)
        if (scheduledTo != null) query.setParameter("scheduledTo", scheduledTo)
        return query.setFirstResult(offset).setMaxResults(limit).resultList.map { it.toSummary() }
    }

    @Transactional(readOnly = true)
    override fun findById(userId: String, workoutId: UUID): WorkoutDetail? {
        val row = em.createQuery(
            "select w from WorkoutJpaEntity w where w.id = :id and w.userId = :userId",
            WorkoutJpaEntity::class.java,
        ).setParameter("id", workoutId).setParameter("userId", userId).resultList.firstOrNull()
            ?: return null
        return row.toDetail()
    }

    @Transactional(readOnly = true)
    override fun completionPreview(userId: String, workoutId: UUID): CompletionPreviewDetail? {
        val detail = findById(userId, workoutId) ?: return null
        val byPlan = detail.executions.mapNotNull { execution ->
            execution.plannedExerciseId?.let { it to execution }
        }.toMap()
        val pendingExercises = mutableListOf<UUID>()
        val pendingSets = mutableListOf<PendingSetDetail>()
        for (planned in detail.plan) {
            val execution = byPlan[planned.id]
            if (execution == null || execution.outcome == "pending") {
                pendingExercises += planned.id
            } else if (execution.outcome == "performed" && execution.actualExerciseId == planned.exerciseId) {
                val resolved = execution.sets.mapNotNull { it.plannedSetId }.toSet()
                pendingSets += planned.sets.filterNot { it.id in resolved }
                    .map { PendingSetDetail(execution.id, it.id) }
            }
        }
        return CompletionPreviewDetail(
            pendingExercises,
            pendingSets,
            detail.executions.filter { it.plannedExerciseId == null && it.outcome == "pending" }.map { it.id },
        )
    }
}
