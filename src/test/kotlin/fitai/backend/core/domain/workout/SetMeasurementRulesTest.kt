package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.*
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import kotlin.test.assertIs
import kotlin.test.assertEquals

class SetMeasurementRulesTest {
    @Test
    fun `planned targets enforce required and optional measurements`() {
        val reps = PlannedSetDraft(minReps = 8, maxReps = 10)
        val duration = PlannedSetDraft(targetDurationSec = 60)
        val cases = listOf(
            Triple(MeasurementType.REPS, reps, true),
            Triple(MeasurementType.REPS, reps.copy(targetWeightKg = BigDecimal.TEN), true),
            Triple(MeasurementType.REPS_WEIGHT, reps, false),
            Triple(MeasurementType.REPS_WEIGHT, reps.copy(targetWeightKg = BigDecimal.ZERO), true),
            Triple(MeasurementType.REPS, reps.copy(maxReps = null), false),
            Triple(MeasurementType.REPS, reps.copy(targetDurationSec = 60), false),
            Triple(MeasurementType.DURATION, duration, true),
            Triple(MeasurementType.DURATION, duration.copy(targetDistanceM = BigDecimal.TEN), true),
            Triple(MeasurementType.DISTANCE_DURATION, duration, false),
            Triple(MeasurementType.DISTANCE_DURATION, duration.copy(targetDistanceM = BigDecimal.ZERO), true),
            Triple(MeasurementType.DISTANCE_DURATION, PlannedSetDraft(targetDistanceM = BigDecimal.TEN), false),
            Triple(MeasurementType.DURATION, duration.copy(minReps = 1), false),
        )
        cases.forEach { (type, draft, valid) ->
            assertEquals(valid, PlannedSetTargets.create(draft, type) is DomainResult.Success, "$type: $draft")
        }
    }

    @Test
    fun `performed sets enforce required and optional measurements`() {
        val reps = SetValues(SetOutcome.PERFORMED, reps = 10)
        val duration = SetValues(SetOutcome.PERFORMED, durationSec = 60)
        val cases = listOf(
            Triple(MeasurementType.REPS, reps, true),
            Triple(MeasurementType.REPS, reps.copy(weightKg = BigDecimal.TEN), true),
            Triple(MeasurementType.REPS_WEIGHT, reps, false),
            Triple(MeasurementType.REPS_WEIGHT, reps.copy(weightKg = BigDecimal.ZERO), true),
            Triple(MeasurementType.REPS_WEIGHT, reps.copy(reps = null, weightKg = BigDecimal.TEN), false),
            Triple(MeasurementType.REPS, reps.copy(durationSec = 60), false),
            Triple(MeasurementType.DURATION, duration, true),
            Triple(MeasurementType.DURATION, duration.copy(distanceM = BigDecimal.TEN), true),
            Triple(MeasurementType.DISTANCE_DURATION, duration, false),
            Triple(MeasurementType.DISTANCE_DURATION, duration.copy(distanceM = BigDecimal.ZERO), true),
            Triple(MeasurementType.DISTANCE_DURATION, duration.copy(durationSec = null, distanceM = BigDecimal.TEN), false),
            Triple(MeasurementType.DURATION, duration.copy(reps = 1), false),
        )
        cases.forEach { (type, values, valid) ->
            assertEquals(valid, PerformedSetValues.create(values, type) is DomainResult.Success, "$type: $values")
        }
    }
    @Test
    fun `recording and correcting sets validate against the actual exercise type`() {
        val workout = (Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", Instant.EPOCH) as DomainResult.Success).value
        val executionId = (workout.selectExercise(UUID.randomUUID()) as DomainResult.Success).value
        val reps = SetValues(SetOutcome.PERFORMED, reps = 10)
        assertIs<DomainResult.Failure>(workout.recordSet(executionId, reps, MeasurementType.REPS_WEIGHT))
        val setId = (workout.recordSet(executionId, reps, MeasurementType.REPS) as DomainResult.Success).value
        assertIs<DomainResult.Failure>(workout.updateSet(setId, reps, MeasurementType.REPS_WEIGHT))
        assertIs<DomainResult.Success<Unit>>(
            workout.updateSet(setId, reps.copy(weightKg = BigDecimal.ZERO), MeasurementType.REPS_WEIGHT)
        )
    }

    @Test
    fun `set times are independently optional and finish cannot precede start`() {
        val workout = (Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", Instant.EPOCH) as DomainResult.Success).value
        val executionId = (workout.selectExercise(UUID.randomUUID()) as DomainResult.Success).value
        val start = Instant.ofEpochMilli(1000)
        val values = SetValues(SetOutcome.PERFORMED, reps = 1)
        for ((begin, end) in listOf(null to null, start to null, null to start, start to start, start to start.plusSeconds(1))) {
            assertIs<DomainResult.Success<UUID>>(workout.recordSet(executionId, values.copy(startedAt = begin, finishedAt = end), MeasurementType.REPS))
        }
        val invalid = values.copy(startedAt = start, finishedAt = start.minusMillis(1))
        assertIs<DomainResult.Failure>(workout.recordSet(executionId, invalid, MeasurementType.REPS))
        val setId = (workout.recordSet(executionId, values, MeasurementType.REPS) as DomainResult.Success).value
        assertIs<DomainResult.Failure>(workout.updateSet(setId, invalid, MeasurementType.REPS))
        assertIs<DomainResult.Success<Unit>>(workout.updateSet(setId, values.copy(finishedAt = start), MeasurementType.REPS))
    }

}
