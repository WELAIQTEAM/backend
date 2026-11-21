package fitai.backend.core.application.queries.progress

import fitai.backend.core.ports.progress.ProgressReadRepository
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.*

@Service
class ProgressQuerySupport(
    private val repository: ProgressReadRepository,
    private val clock: Clock,
    private val mapper: ObjectMapper
) {
    fun range(userId: String, period: String): ProgressRange? {
        val now = clock.instant()
        val today = now.atZone(ZoneOffset.UTC).toLocalDate()
        val from = when (period) {
            "week" -> today.minusDays(6).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            "month" -> today.minusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            "three_months" -> today.minusMonths(3).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            "all_time" -> repository.firstWorkoutAt(userId)
            else -> return null
        }
        return ProgressRange(from, now.toEpochMilli())
    }

    fun userHash(userId: String): String =
        MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun encode(cursor: ProgressCursor): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(mapper.writeValueAsBytes(cursor))

    fun decode(
        value: String,
        kind: String,
        userId: String,
        period: String,
        limit: Int,
        exerciseId: UUID?
    ): ProgressCursor? {
        if (value.length > 2048) return null
        val cursor = try {
            mapper.readValue(Base64.getUrlDecoder().decode(value), ProgressCursor::class.java)
        } catch (_: RuntimeException) {
            return null
        }
        if (cursor.kind != kind || cursor.userHash != userHash(userId) || cursor.period != period || cursor.limit != limit || cursor.exerciseId != exerciseId) return null
        if (cursor.toMs < 0 || cursor.toMs > clock.instant()
                .toEpochMilli() || cursor.fromMs == null || cursor.fromMs < 0 || cursor.fromMs > cursor.toMs
        ) return null
        val date = Instant.ofEpochMilli(cursor.toMs).atZone(ZoneOffset.UTC).toLocalDate()
        val expectedFrom = when (period) {
            "week" -> date.minusDays(6)
            "month" -> date.minusMonths(1)
            "three_months" -> date.minusMonths(3)
            "all_time" -> null
            else -> return null
        }?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        if (expectedFrom != null && cursor.fromMs != expectedFrom) return null
        if (kind == "exercises" && (cursor.exerciseKey == null || cursor.setKey != null)) return null
        if (kind == "sets" && (cursor.setKey == null || cursor.exerciseKey != null)) return null
        return cursor
    }

    fun metric(type: String): MetricView = MetricView(
        type, when (type) {
            "weight" -> "kg"; "distance" -> "m"; "duration" -> "s"; "reps" -> "reps"
            else -> error("Unknown progress metric: $type")
        }
    )

    fun change(points: List<MetricPoint>): ProgressChange? {
        if (points.size < 2) return null
        val first = points.first().value
        val diff = points.last().value.subtract(first)
        return ProgressChange(diff, diff.multiply(BigDecimal(100)).divide(first, 2, RoundingMode.HALF_UP))
    }

    fun card(row: ExerciseRow, points: List<MetricPoint>): ExerciseCard = ExerciseCard(
        row.exerciseId,
        row.name,
        row.imageUrl,
        metric(row.metricType),
        points.firstOrNull()?.value,
        points.lastOrNull()?.value,
        change(points),
        points.map { ChartPoint(it.workoutId, it.atMs, it.value) },
    )

    fun invalid(): DomainResult.Failure =
        DomainResult.Failure(DomainError("progress.request.invalid", "Invalid period, limit or cursor"))

    fun missing(): DomainResult.Failure =
        DomainResult.Failure(DomainError("progress.exercise.not_found", "Exercise was not found"))
}
