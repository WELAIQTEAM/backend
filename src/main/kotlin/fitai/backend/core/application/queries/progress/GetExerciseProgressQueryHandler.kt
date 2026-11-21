package fitai.backend.core.application.queries.progress

import fitai.backend.core.ports.progress.ProgressReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class GetExerciseProgressQuery(val userId: String, val period: String, val exerciseId: UUID)

@Service
class GetExerciseProgressQueryHandler(private val repository: ProgressReadRepository, private val support: ProgressQuerySupport) {
    @Transactional(readOnly = true)
    fun handle(query: GetExerciseProgressQuery): DomainResult<ExerciseProgressDetail> {
        val range = support.range(query.userId, query.period) ?: return support.invalid()
        val row = repository.exercise(query.userId, range, query.exerciseId) ?: return support.missing()
        val points = repository.points(query.userId, range, listOf(query.exerciseId))[query.exerciseId].orEmpty()
        val card = support.card(row, points)
        return DomainResult.success(ExerciseProgressDetail(query.period, range, card.exerciseId, card.name, card.imageUrl, card.metric,
            card.firstValue, card.lastValue, card.change, card.chart, repository.workoutCount(query.userId, range, query.exerciseId),
            repository.personalBest(query.userId, query.exerciseId)))
    }
}
