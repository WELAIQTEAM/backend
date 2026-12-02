package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.*
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class WorkoutRecordPlannedSetTest {
    @Test
    fun `recording sets creates and reuses execution for each plan entry`() {
        val exerciseId = UUID.randomUUID()
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        workout.replacePlan(List(2) { PlannedExerciseDraft(exerciseId, MeasurementType.REPS, sets = List(2) { PlannedSetDraft(minReps = 10, maxReps = 10) }) }).getOrThrow()
        workout.start(Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        val first = workout.plannedExercises[0]
        val second = workout.plannedExercises[1]
        fun record(exercise: PlannedExercise, index: Int) = workout.recordPlannedExerciseSet(exercise.id, null, SetValues(SetOutcome.PERFORMED, plannedSetId = exercise.sets[index].id, reps = 10), MeasurementType.REPS).getOrThrow()
        record(first, 0)
        record(first, 1)
        record(second, 0)
        assertEquals(2, workout.exerciseExecutions.size)
        assertEquals(2, workout.exerciseExecutions.first { it.plannedExerciseId == first.id }.sets.size)
        assertEquals(1, workout.exerciseExecutions.first { it.plannedExerciseId == second.id }.sets.size)
    }

    @Test
    fun `invalid first set does not create execution and added exercises have separate identity`() {
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        val exerciseId = UUID.randomUUID()
        val first = workout.addExercise(exerciseId).getOrThrow()
        val second = workout.addExercise(exerciseId).getOrThrow()
        assertNotEquals(first, second)
        assertTrue(workout.recordPlannedExerciseSet(first, null, SetValues(SetOutcome.PERFORMED), MeasurementType.REPS) is DomainResult.Failure)
        assertTrue(workout.exerciseExecutions.isEmpty())
        workout.recordPlannedExerciseSet(first, null, SetValues(SetOutcome.PERFORMED, reps = 10), MeasurementType.REPS).getOrThrow()
        assertEquals(first, workout.exerciseExecutions.single().plannedExerciseId)
    }

    @Test
    fun `planned and extra sets use selected replacement and reject unrelated ids`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        val original = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        workout.replacePlan(List(2) {
            PlannedExerciseDraft(original, MeasurementType.REPS, sets = listOf(PlannedSetDraft(minReps = 10, maxReps = 10)))
        }).getOrThrow()
        val planned = workout.plannedExercises[0]
        val other = workout.plannedExercises[1]
        workout.start(start).getOrThrow()
        val executionId = workout.selectExercise(original, planned.id).getOrThrow()
        workout.changeSelectedExercise(executionId, replacement, null).getOrThrow()

        val duration = SetValues(SetOutcome.PERFORMED, planned.sets.single().id, durationSec = 30)
        assertTrue(workout.recordPlannedExerciseSet(planned.id, UUID.randomUUID(), duration, MeasurementType.DURATION) is DomainResult.Failure)
        assertTrue(workout.recordPlannedExerciseSet(planned.id, null, duration.copy(plannedSetId = other.sets.single().id), MeasurementType.DURATION) is DomainResult.Failure)
        assertTrue(workout.recordPlannedExerciseSet(planned.id, null, duration.copy(durationSec = null, reps = 10), MeasurementType.DURATION) is DomainResult.Failure)
        assertTrue(workout.exerciseExecutions.single().sets.isEmpty())

        val id = workout.recordPlannedExerciseSet(planned.id, null, duration, MeasurementType.DURATION).getOrThrow()
        assertTrue(workout.recordPlannedExerciseSet(planned.id, replacement, duration, MeasurementType.DURATION) is DomainResult.Failure)
        val extraId = workout.recordPlannedExerciseSet(planned.id, replacement, duration.copy(plannedSetId = null), MeasurementType.DURATION).getOrThrow()
        val execution = workout.exerciseExecutions.single()
        assertEquals(replacement, execution.actualExerciseId)
        assertEquals(planned.sets.single().id, execution.sets.single { it.id == id }.plannedSetId)
        assertNull(execution.sets.single { it.id == extraId }.plannedSetId)
        assertTrue(workout.changeSelectedExercise(executionId, original, null) is DomainResult.Failure)
    }
}
