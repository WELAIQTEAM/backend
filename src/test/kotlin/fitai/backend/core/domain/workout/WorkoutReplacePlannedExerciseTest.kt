package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.*
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class WorkoutReplacePlannedExerciseTest {
    private val start = Instant.parse("2025-01-01T10:00:00Z")
    private val original = UUID.randomUUID()
    private val replacement = UUID.randomUUID()

    private fun workout(count: Int = 1): Workout = startedWorkout(
        List(count) { PlannedExerciseDraft(original, MeasurementType.REPS, sets = listOf(PlannedSetDraft(reps = 10))) }, at = start,
        groups = if (count >= 2) listOf(0..minOf(2, count - 1)) else emptyList(),
    )

    @Test
    fun `replacement preserves plan identity and superset but resets targets without history`() {
        val workout = workout(2)
        val planned = workout.plannedExercises.first()
        val group = workout.workoutPlan.supersets.single().id
        workout.replacePlannedExercise(planned.id, replacement, MeasurementType.REPS).getOrThrow()
        val updated = workout.plannedExercises.first()
        assertEquals(0, updated.sets.single().targets.reps)
        assertTrue(workout.exerciseExecutions.isEmpty())
        assertEquals(planned.id, updated.id)
        assertEquals(replacement, updated.exerciseId)
        assertEquals(planned.sets.single().id, updated.sets.single().id)
        assertEquals(group, workout.workoutPlan.supersets.single().id)
        assertEquals(replacement, workout.workoutPlan.supersets.single().exercises.first().exerciseId)
    }

    @Test
    fun `replacement uses only applicable zero metrics and retains actual values for each type`() {
        val types = mapOf(
            MeasurementType.REPS to PlannedSetDraft(reps = 12),
            MeasurementType.REPS_WEIGHT to PlannedSetDraft(reps = 10, targetWeightKg = 42.toBigDecimal()),
            MeasurementType.DURATION to PlannedSetDraft(targetDurationSec = 30),
            MeasurementType.DISTANCE_DURATION to PlannedSetDraft(targetDurationSec = 60, targetDistanceM = 250.toBigDecimal()),
        )
        for ((type, draft) in types) {
            val workout = startedWorkout(listOf(PlannedExerciseDraft(original, type, sets = listOf(draft))), at = start)
            val row = workout.plannedExercises.single()
            workout.replacePlannedExercise(row.id, replacement, type).getOrThrow()
            val zero = workout.plannedExercises.single().sets.single().targets
            assertEquals(draft.reps?.let { 0 }, zero.reps)
            assertEquals(draft.targetWeightKg?.let { 0.toBigDecimal() }, zero.weightKg)
            assertEquals(draft.targetDurationSec?.let { 0 }, zero.durationSec)
            assertEquals(draft.targetDistanceM?.let { 0.toBigDecimal() }, zero.distanceM)
            val history = PerformedSetValues.restore(
                draft.reps, draft.targetWeightKg, draft.targetDurationSec, draft.targetDistanceM,
            ).getOrThrow()
            workout.replacePlannedExercise(row.id, original, type, listOf(history)).getOrThrow()
            assertEquals(row.sets.single().targets, workout.plannedExercises.single().sets.single().targets)
            assertTrue(workout.exerciseExecutions.isEmpty())
        }
    }

    @Test
    fun `incompatible targets reject replacement and preserve superset`() {
        val workout = workout(2)
        val id = workout.plannedExercises.first().id
        val group = workout.workoutPlan.supersets.single().id
        val result = workout.replacePlannedExercise(id, replacement, MeasurementType.DURATION) as DomainResult.Failure
        assertEquals("workout.target.measurement_type", result.error.code)
        assertEquals(original, workout.plannedExercises.first().exerciseId)
        assertEquals(1, workout.plannedExercises.first().sets.size)
        assertEquals(1, workout.plannedExercises.last().sets.size)
        assertEquals(group, workout.workoutPlan.supersets.single().id)
    }

    @Test
    fun `active selected and skipped exercises can be replaced`() {
        val workout = workout(2)
        val ids = workout.plannedExercises.map { it.id }
        val executionId = workout.selectExercise(original, ids[0], "notes").getOrThrow()
        workout.skipExercise(ids[1]).getOrThrow()
        workout.replacePlannedExercise(ids[0], replacement, MeasurementType.REPS).getOrThrow()
        workout.replacePlannedExercise(ids[1], replacement, MeasurementType.REPS).getOrThrow()
        assertEquals(executionId, workout.exerciseExecutions.single().id)
        assertEquals(replacement, workout.exerciseExecutions.single().actualExerciseId)
        assertEquals("notes", workout.exerciseExecutions.single().notes)
    }

    @Test
    fun `performed and skipped set records prevent replacement without mutation`() {
        for (outcome in SetOutcome.entries) {
            val workout = workout()
            val planned = workout.plannedExercises.single()
            workout.recordPlannedExerciseSet(planned.id, null, SetValues(outcome, planned.sets.single().id, reps = if (outcome == SetOutcome.PERFORMED) 10 else null), MeasurementType.REPS).getOrThrow()
            val result = workout.replacePlannedExercise(planned.id, replacement, MeasurementType.REPS) as DomainResult.Failure
            assertEquals("workout.planned_exercise.has_sets", result.error.code)
            assertEquals(original, workout.plannedExercises.single().exerciseId)
        }
    }

    @Test
    fun `finished workout and missing exercise cannot be changed`() {
        val workout = workout()
        val id = workout.plannedExercises.single().id
        assertEquals("workout.planned_exercise.not_found", (workout.replacePlannedExercise(UUID.randomUUID(), replacement, MeasurementType.REPS) as DomainResult.Failure).error.code)
        workout.skipExercise(id).getOrThrow()
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        assertEquals("workout.planned_exercise.finished", (workout.replacePlannedExercise(id, replacement, MeasurementType.REPS) as DomainResult.Failure).error.code)
    }
}
