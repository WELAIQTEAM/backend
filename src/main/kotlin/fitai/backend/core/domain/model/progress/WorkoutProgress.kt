package fitai.backend.core.domain.model.progress

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.ExerciseOutcome
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.Workout
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

enum class ProgressMetric(val wireValue: String) {
    WEIGHT("weight"), DISTANCE("distance"), DURATION("duration"), REPS("reps");

    companion object {
        fun forMeasurement(type: MeasurementType): ProgressMetric = when (type) {
            MeasurementType.REPS_WEIGHT -> WEIGHT
            MeasurementType.DISTANCE_DURATION -> DISTANCE
            MeasurementType.DURATION -> DURATION
            MeasurementType.REPS -> REPS
        }
    }
}

data class ExerciseSetProgress(
    val setId: UUID,
    val exerciseId: UUID,
    val exercisePosition: Int,
    val setPosition: Int,
    val setKind: String,
    val weightKg: BigDecimal?,
    val reps: Int?,
    val distanceM: BigDecimal?,
    val durationSec: Int?,
    val startedAt: Instant?,
    val metric: ProgressMetric,
    val metricValue: BigDecimal?,
)

data class ExerciseWorkoutProgress(
    val exerciseId: UUID,
    val metric: ProgressMetric,
    val metricValue: BigDecimal?,
    val liftedVolumeKg: BigDecimal,
)

data class WorkoutProgress(
    val userId: String,
    val workoutId: UUID,
    val workoutTitle: String,
    val workoutStartedAt: Instant,
    val exercises: List<ExerciseWorkoutProgress>,
    val sets: List<ExerciseSetProgress>,
)

/** Compute projections from a finished workout, without accessing storage. */
object WorkoutProgressCalculator {
    fun calculate(workout: Workout, measurementTypes: Map<UUID, MeasurementType>): WorkoutProgress {
        requireNotNull(workout.finishedAt) { "Progress requires a completed workout" }
        val startedAt = requireNotNull(workout.startedAt) { "Completed workout has no start time" }
        val sets = workout.exerciseExecutions
            .filter { it.outcome == ExerciseOutcome.PERFORMED }
            .flatMap { execution ->
                val exerciseId = requireNotNull(execution.actualExerciseId)
                val metric = ProgressMetric.forMeasurement(requireNotNull(measurementTypes[exerciseId]) {
                    "Missing measurement type for exercise $exerciseId"
                })
                execution.sets.filter { it.outcome == SetOutcome.PERFORMED }.map { set ->
                    val values = requireNotNull(set.actualValues)
                    val value = when (metric) {
                        ProgressMetric.WEIGHT -> values.weightKg
                        ProgressMetric.DISTANCE -> values.distanceM
                        ProgressMetric.DURATION -> values.durationSec?.toBigDecimal()
                        ProgressMetric.REPS -> values.reps?.toBigDecimal()
                    }?.takeIf { it.signum() > 0 }
                    ExerciseSetProgress(
                        setId = set.id, exerciseId = exerciseId,
                        exercisePosition = requireNotNull(execution.position), setPosition = requireNotNull(set.position),
                        setKind = requireNotNull(set.kind).name.lowercase(), weightKg = values.weightKg,
                        reps = values.reps, distanceM = values.distanceM, durationSec = values.durationSec,
                        startedAt = set.startedAt, metric = metric, metricValue = value,
                    )
                }
            }
        val exercises = sets.groupBy { it.exerciseId }.map { (exerciseId, exerciseSets) ->
            ExerciseWorkoutProgress(
                exerciseId = exerciseId,
                metric = exerciseSets.first().metric,
                metricValue = exerciseSets.mapNotNull { it.metricValue }.maxOrNull(),
                liftedVolumeKg = exerciseSets.fold(BigDecimal.ZERO) { total, set ->
                    total + (set.weightKg ?: BigDecimal.ZERO) * (set.reps ?: 0).toBigDecimal()
                },
            )
        }
        return WorkoutProgress(workout.userId, workout.id, workout.title, startedAt, exercises, sets)
    }
}
