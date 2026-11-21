package fitai.backend.core.application.queries.progress

import fitai.backend.core.ports.progress.ProgressReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

data class GetProgressSummaryQuery(val userId: String, val period: String)

@Service
class GetProgressSummaryQueryHandler(private val repository: ProgressReadRepository, private val support: ProgressQuerySupport) {
    @Transactional(readOnly = true)
    fun handle(query: GetProgressSummaryQuery): DomainResult<ProgressSummary> {
        val range = support.range(query.userId, query.period) ?: return support.invalid()
        val values = repository.volumeBuckets(query.userId, range)
        val total = values?.fold(BigDecimal.ZERO, BigDecimal::add) ?: BigDecimal.ZERO
        val buckets = if (values == null || range.fromMs == null) emptyList() else if (range.fromMs == range.toMs) {
            listOf(VolumeBucket(range.fromMs, range.toMs, total))
        } else values.mapIndexed { index, value ->
            val length = range.toMs - range.fromMs
            VolumeBucket(range.fromMs + (length * index + 4) / 5, range.fromMs + (length * (index + 1) + 4) / 5, value)
        }
        val percent = if (values == null || buckets.size < 2 || values.first().signum() == 0) null else
            values.last().subtract(values.first()).multiply(BigDecimal(100)).divide(values.first(), 2, RoundingMode.HALF_UP)
        val best = repository.bestExercises(query.userId, range, 2)
        val points = repository.points(query.userId, range, best.map { it.exerciseId })
        return DomainResult.success(ProgressSummary(query.period, range, total, percent, buckets,
            best.map { support.card(it, points[it.exerciseId].orEmpty()) }))
    }
}
