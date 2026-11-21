package fitai.backend.core.application.queries.progress

import fitai.backend.core.ports.progress.ProgressReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class ListExerciseProgressQuery(val userId: String, val period: String, val limit: Int, val cursor: String?)

@Service
class ListExerciseProgressQueryHandler(private val repository: ProgressReadRepository, private val support: ProgressQuerySupport) {
    @Transactional(readOnly = true)
    fun handle(query: ListExerciseProgressQuery): DomainResult<ProgressPage<ExerciseCard>> {
        if (query.limit !in 1..100) return support.invalid()
        val current = support.range(query.userId, query.period) ?: return support.invalid()
        val cursor = if (query.cursor != null) support.decode(query.cursor, "exercises", query.userId, query.period, query.limit, null) ?: return support.invalid() else null
        val range = cursor?.let { ProgressRange(it.fromMs, it.toMs) } ?: current
        val rows = repository.exercisePage(query.userId, range, cursor?.exerciseKey, query.limit + 1)
        val page = rows.take(query.limit)
        val points = repository.points(query.userId, range, page.map { it.exerciseId })
        val next = if (rows.size > query.limit) page.last().let { row ->
            support.encode(ProgressCursor("exercises", support.userHash(query.userId), query.period, range.fromMs, range.toMs, query.limit, null, ExercisePageKey(row.lastAtMs, row.exerciseId), null))
        } else null
        return DomainResult.success(ProgressPage(query.period, range, page.map { support.card(it, points[it.exerciseId].orEmpty()) }, next))
    }
}
