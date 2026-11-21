package fitai.backend.core.application.queries.progress

import java.math.BigDecimal
import java.util.UUID

data class ProgressRange(val fromMs: Long?, val toMs: Long)
data class MetricView(val type: String, val unit: String)
data class ProgressChange(val absolute: BigDecimal, val percent: BigDecimal)
data class ChartPoint(val workoutId: UUID, val atMs: Long, val value: BigDecimal)
data class VolumeBucket(val fromMs: Long, val toMs: Long, val valueKg: BigDecimal)
data class ExerciseCard(
    val exerciseId: UUID, val name: String, val imageUrl: String?, val metric: MetricView,
    val firstValue: BigDecimal?, val lastValue: BigDecimal?, val change: ProgressChange?, val chart: List<ChartPoint>,
)
data class ProgressSummary(
    val period: String, val range: ProgressRange, val totalLiftedKg: BigDecimal,
    val totalLiftedChangePercent: BigDecimal?, val totalLiftedChart: List<VolumeBucket>, val bestProgress: List<ExerciseCard>,
)
data class ProgressPage<T>(val period: String, val range: ProgressRange, val items: List<T>, val nextCursor: String?)
data class PersonalBest(
    val workoutId: UUID, val setId: UUID, val workoutStartedAtMs: Long, val setStartedAtMs: Long?,
    val metricValue: BigDecimal, val weightKg: BigDecimal?, val reps: Int?, val durationSec: Int?, val distanceM: BigDecimal?,
)
data class ExerciseProgressDetail(
    val period: String, val range: ProgressRange, val exerciseId: UUID, val name: String, val imageUrl: String?,
    val metric: MetricView, val firstValue: BigDecimal?, val lastValue: BigDecimal?, val change: ProgressChange?,
    val chart: List<ChartPoint>, val workoutCount: Long, val personalBest: PersonalBest?,
)
data class ExerciseSetView(
    val setId: UUID, val exerciseId: UUID, val workoutId: UUID, val workoutTitle: String,
    val workoutStartedAtMs: Long, val exercisePosition: Int, val setPosition: Int, val setKind: String,
    val setStartedAtMs: Long?, val weightKg: BigDecimal?, val reps: Int?, val durationSec: Int?, val distanceM: BigDecimal?,
)
data class ExercisePageKey(val lastAtMs: Long, val exerciseId: UUID)
data class SetPageKey(val atMs: Long, val workoutId: UUID, val exercisePosition: Int, val setPosition: Int, val setId: UUID)
data class ProgressCursor(val kind: String, val userHash: String, val period: String, val fromMs: Long?, val toMs: Long,
    val limit: Int, val exerciseId: UUID?, val exerciseKey: ExercisePageKey?, val setKey: SetPageKey?)
data class ExerciseRow(val exerciseId: UUID, val name: String, val imageUrl: String?, val metricType: String, val lastAtMs: Long)
data class MetricPoint(val exerciseId: UUID, val workoutId: UUID, val atMs: Long, val value: BigDecimal)
