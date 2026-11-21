package fitai.backend.core.application.queries.progress

import fitai.backend.core.ports.progress.ProgressReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

data class ListExerciseSetsQuery(
    val userId: String,
    val period: String,
    val exerciseId: UUID,
    val limit: Int,
    val cursor: String?
)

@Service
class ListExerciseSetsQueryHandler(
    private val repository: ProgressReadRepository,
    private val support: ProgressQuerySupport
) {
    @Transactional(readOnly = true)
    fun handle(query: ListExerciseSetsQuery): DomainResult<ProgressPage<ExerciseSetView>> {
        if (query.limit !in 1..100) return support.invalid()
        val current = support.range(query.userId, query.period) ?: return support.invalid()
        val cursor = if (query.cursor != null) {
            support.decode(
                query.cursor,
                "sets",
                query.userId,
                query.period,
                query.limit,
                query.exerciseId
            ) ?: return support.invalid()
        } else null

        val range = cursor?.let { ProgressRange(it.fromMs, it.toMs) } ?: current

        if (repository.exercise(query.userId, range, query.exerciseId) == null) {
            return support.missing()
        }

        val rows = repository.sets(query.userId, range, query.exerciseId, cursor?.setKey, query.limit + 1)
        val page = rows.take(query.limit)
        val next = if (rows.size > query.limit) page.last().let { row ->
            support.encode(
                ProgressCursor(
                    "sets",
                    support.userHash(query.userId),
                    query.period,
                    range.fromMs,
                    range.toMs,
                    query.limit,
                    query.exerciseId,
                    null,
                    SetPageKey(row.workoutStartedAtMs, row.workoutId, row.exercisePosition, row.setPosition, row.setId)
                )
            )
        } else null

        return DomainResult.success(ProgressPage(query.period, range, page, next))
    }
}
