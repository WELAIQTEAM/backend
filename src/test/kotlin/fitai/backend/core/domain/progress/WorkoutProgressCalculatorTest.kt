package fitai.backend.core.domain.progress

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.progress.ProgressMetric
import fitai.backend.core.domain.model.progress.WorkoutProgressCalculator
import fitai.backend.core.domain.model.workout.SetKind
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.SetValues
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class WorkoutProgressCalculatorTest {
    private val startedAt = Instant.parse("2025-01-01T10:00:00Z")

    @Test
    fun `groups repeated exercise executions, includes warmups and excludes zero metrics`() {
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", startedAt).getOrThrow()
        val exercise = UUID.randomUUID()
        val first = workout.selectExercise(exercise).getOrThrow()
        workout.recordSet(first, SetValues(SetOutcome.PERFORMED, kind = SetKind.WARMUP,
            reps = 10, weightKg = BigDecimal("40")), MeasurementType.REPS_WEIGHT).getOrThrow()
        workout.recordSet(first, SetValues(SetOutcome.PERFORMED,
            reps = 8, weightKg = BigDecimal("50")), MeasurementType.REPS_WEIGHT).getOrThrow()
        val second = workout.selectExercise(exercise).getOrThrow()
        workout.recordSet(second, SetValues(SetOutcome.PERFORMED,
            reps = 8, weightKg = BigDecimal("45")), MeasurementType.REPS_WEIGHT).getOrThrow()
        workout.recordSet(second, SetValues(SetOutcome.PERFORMED,
            reps = 5, weightKg = BigDecimal.ZERO), MeasurementType.REPS_WEIGHT).getOrThrow()
        workout.finishWithSkips(startedAt.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()

        val result = WorkoutProgressCalculator.calculate(workout, mapOf(exercise to MeasurementType.REPS_WEIGHT))
        assertEquals(4, result.sets.size)
        assertNull(result.sets.last().metricValue)
        assertEquals("warmup", result.sets.first().setKind)
        assertEquals(1, result.exercises.size)
        val summary = result.exercises.single()
        assertEquals(ProgressMetric.WEIGHT, summary.metric)
        assertEquals(0, BigDecimal("50").compareTo(summary.metricValue))
        assertEquals(0, BigDecimal("1160").compareTo(summary.liftedVolumeKg))
    }

    @Test
    fun `selects appropriate metrics for duration distance and reps`() {
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", startedAt).getOrThrow()
        val duration = UUID.randomUUID()
        val distance = UUID.randomUUID()
        val reps = UUID.randomUUID()
        val durationId = workout.selectExercise(duration).getOrThrow()
        workout.recordSet(durationId, SetValues(SetOutcome.PERFORMED, durationSec = 60), MeasurementType.DURATION).getOrThrow()
        val distanceId = workout.selectExercise(distance).getOrThrow()
        workout.recordSet(distanceId, SetValues(SetOutcome.PERFORMED, durationSec = 100, distanceM = BigDecimal("300")), MeasurementType.DISTANCE_DURATION).getOrThrow()
        val repsId = workout.selectExercise(reps).getOrThrow()
        workout.recordSet(repsId, SetValues(SetOutcome.PERFORMED, reps = 0), MeasurementType.REPS).getOrThrow()
        workout.finishWithSkips(startedAt.plusSeconds(120), false, emptyList(), emptyList()).getOrThrow()

        val result = WorkoutProgressCalculator.calculate(workout, mapOf(
            duration to MeasurementType.DURATION, distance to MeasurementType.DISTANCE_DURATION, reps to MeasurementType.REPS,
        )).exercises.associateBy { it.exerciseId }
        assertEquals(ProgressMetric.DURATION, result.getValue(duration).metric)
        assertEquals(BigDecimal("60"), result.getValue(duration).metricValue)
        assertEquals(ProgressMetric.DISTANCE, result.getValue(distance).metric)
        assertEquals(BigDecimal("300"), result.getValue(distance).metricValue)
        assertEquals(ProgressMetric.REPS, result.getValue(reps).metric)
        assertNull(result.getValue(reps).metricValue)
        assertTrue(result.values.all { it.liftedVolumeKg.compareTo(BigDecimal.ZERO) == 0 })
    }

    @Test
    fun `rejects unfinished workout and missing exercise type`() {
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", startedAt).getOrThrow()
        val exercise = UUID.randomUUID()
        val execution = workout.selectExercise(exercise).getOrThrow()
        workout.recordSet(execution, SetValues(SetOutcome.PERFORMED, reps = 1), MeasurementType.REPS).getOrThrow()
        assertThrows(IllegalArgumentException::class.java) { WorkoutProgressCalculator.calculate(workout, emptyMap()) }
        workout.finishWithSkips(startedAt.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        assertThrows(IllegalArgumentException::class.java) { WorkoutProgressCalculator.calculate(workout, emptyMap()) }
    }
}
