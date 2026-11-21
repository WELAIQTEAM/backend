package fitai.backend.adapters.`in`.http.progress

import fitai.backend.core.application.queries.progress.*
import java.math.BigDecimal
import java.util.UUID

data class ProgressRangeResponse(val fromMs: Long?, val toMs: Long)
data class MetricResponse(val type: String, val unit: String)
data class ProgressChangeResponse(val absolute: BigDecimal, val percent: BigDecimal)
data class ProgressChartPointResponse(val workoutId: UUID, val atMs: Long, val value: BigDecimal)
data class VolumeBucketResponse(val fromMs: Long, val toMs: Long, val valueKg: BigDecimal)
data class ExerciseCardResponse(val exerciseId: UUID, val name: String, val imageUrl: String?, val metric: MetricResponse,
    val firstValue: BigDecimal?, val lastValue: BigDecimal?, val change: ProgressChangeResponse?, val chart: List<ProgressChartPointResponse>)
data class ProgressSummaryResponse(val period: String, val range: ProgressRangeResponse, val totalLiftedKg: BigDecimal,
    val totalLiftedChangePercent: BigDecimal?, val totalLiftedChart: List<VolumeBucketResponse>, val bestProgress: List<ExerciseCardResponse>)
data class ExerciseProgressPageResponse(val period: String, val range: ProgressRangeResponse, val items: List<ExerciseCardResponse>, val nextCursor: String?)
data class PersonalBestResponse(val workoutId: UUID, val setId: UUID, val workoutStartedAtMs: Long, val setStartedAtMs: Long?,
    val metricValue: BigDecimal, val weightKg: BigDecimal?, val reps: Int?, val durationSec: Int?, val distanceM: BigDecimal?)
data class ExerciseProgressResponse(val period: String, val range: ProgressRangeResponse, val exerciseId: UUID, val name: String,
    val imageUrl: String?, val metric: MetricResponse, val firstValue: BigDecimal?, val lastValue: BigDecimal?,
    val change: ProgressChangeResponse?, val chart: List<ProgressChartPointResponse>, val workoutCount: Long, val personalBest: PersonalBestResponse?)
data class ExerciseSetResponse(val setId: UUID, val exerciseId: UUID, val workoutId: UUID, val workoutTitle: String,
    val workoutStartedAtMs: Long, val exercisePosition: Int, val setPosition: Int, val setKind: String, val setStartedAtMs: Long?,
    val weightKg: BigDecimal?, val reps: Int?, val durationSec: Int?, val distanceM: BigDecimal?)
data class ExerciseSetPageResponse(val period: String, val range: ProgressRangeResponse, val items: List<ExerciseSetResponse>, val nextCursor: String?)

private fun ProgressRange.http() = ProgressRangeResponse(fromMs, toMs)
private fun MetricView.http() = MetricResponse(type, unit)
private fun ProgressChange.http() = ProgressChangeResponse(absolute, percent)
private fun ChartPoint.http() = ProgressChartPointResponse(workoutId, atMs, value)
private fun ExerciseCard.http() = ExerciseCardResponse(exerciseId, name, imageUrl, metric.http(), firstValue, lastValue, change?.http(), chart.map { it.http() })
fun ProgressSummary.http() = ProgressSummaryResponse(period, range.http(), totalLiftedKg, totalLiftedChangePercent,
    totalLiftedChart.map { VolumeBucketResponse(it.fromMs, it.toMs, it.valueKg) }, bestProgress.map { it.http() })
fun ProgressPage<ExerciseCard>.exercisePageHttp() = ExerciseProgressPageResponse(period, range.http(), items.map { it.http() }, nextCursor)
fun ProgressPage<ExerciseSetView>.setPageHttp() = ExerciseSetPageResponse(period, range.http(), items.map {
    ExerciseSetResponse(it.setId, it.exerciseId, it.workoutId, it.workoutTitle, it.workoutStartedAtMs, it.exercisePosition,
        it.setPosition, it.setKind, it.setStartedAtMs, it.weightKg, it.reps, it.durationSec, it.distanceM)
}, nextCursor)
fun ExerciseProgressDetail.http() = ExerciseProgressResponse(period, range.http(), exerciseId, name, imageUrl, metric.http(), firstValue,
    lastValue, change?.http(), chart.map { it.http() }, workoutCount, personalBest?.let {
        PersonalBestResponse(it.workoutId, it.setId, it.workoutStartedAtMs, it.setStartedAtMs, it.metricValue, it.weightKg, it.reps, it.durationSec, it.distanceM)
    })
