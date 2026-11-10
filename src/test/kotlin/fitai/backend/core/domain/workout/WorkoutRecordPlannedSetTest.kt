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
        val workout = Workout.schedule("user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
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
        val workout = Workout.startUnplanned("user", "Workout", Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        val exerciseId = UUID.randomUUID()
        val first = workout.addExercise(exerciseId).getOrThrow()
        val second = workout.addExercise(exerciseId).getOrThrow()
        assertNotEquals(first, second)
        assertTrue(workout.recordPlannedExerciseSet(first, null, SetValues(SetOutcome.PERFORMED), MeasurementType.REPS) is DomainResult.Failure)
        assertTrue(workout.exerciseExecutions.isEmpty())
        workout.recordPlannedExerciseSet(first, null, SetValues(SetOutcome.PERFORMED, reps = 10), MeasurementType.REPS).getOrThrow()
        assertEquals(first, workout.exerciseExecutions.single().plannedExerciseId)
    }
}
