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

class WorkoutSupersetTest {
    private fun workout(vararg counts: Int): Workout {
        val workout = Workout.schedule("user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        workout.replacePlan(counts.map { count ->
            PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS, sets = List(count) { PlannedSetDraft(minReps = 10, maxReps = 10) })
        }).getOrThrow()
        return workout
    }

    @Test fun `superset preserves identity when adding an exercise and dissolves without deleting exercises`() {
        val workout = workout(2, 2, 2)
        val ids = workout.plannedExercises.map { it.id }
        val id = workout.createSuperset(ids.take(2)).getOrThrow()
        workout.updateSuperset(id, ids).getOrThrow()
        assertEquals(id, workout.workoutPlan.supersets.single().id)
        assertEquals(ids, workout.workoutPlan.supersets.single().exercises.map { it.id })
        workout.removeSuperset(id).getOrThrow()
        assertTrue(workout.workoutPlan.supersets.isEmpty())
        assertEquals(ids, workout.plannedExercises.map { it.id })
    }

    @Test fun `invalid groups leave the plan unchanged`() {
        val workout = workout(2, 2, 3)
        val ids = workout.plannedExercises.map { it.id }
        assertTrue(workout.createSuperset(ids.take(1)) is DomainResult.Failure)
        val id = workout.createSuperset(ids.take(2)).getOrThrow()
        assertTrue(workout.updateSuperset(id, ids) is DomainResult.Failure)
        assertEquals(ids.take(2), workout.workoutPlan.supersets.single().exercises.map { it.id })
        assertTrue(workout.createSuperset(ids.take(2)) is DomainResult.Failure)
        workout.start(Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        assertTrue(workout.removeSuperset(id) is DomainResult.Failure)
    }

    @Test fun `reordering preserves ids sets supersets and execution during workout`() {
        val workout = workout(2, 2, 2)
        val before = workout.plannedExercises.toList()
        val ids = before.map { it.id }
        val groupId = workout.createSuperset(ids.take(2)).getOrThrow()
        workout.start(Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        val executionId = workout.selectExercise(before[0].exerciseId, ids[0], null).getOrThrow()
        workout.reorderExercises(listOf(ids[2], ids[0], ids[1])).getOrThrow()
        assertEquals(listOf(ids[2], ids[0], ids[1]), workout.plannedExercises.map { it.id })
        assertEquals(listOf(0, 1, 2), workout.plannedExercises.map { it.position })
        before.forEach { original ->
            val after = workout.plannedExercises.single { it.id == original.id }
            assertEquals(original.sets.map { it.id }, after.sets.map { it.id })
            assertEquals(original.exerciseId, after.exerciseId)
        }
        assertEquals(groupId, workout.workoutPlan.supersets.single().id)
        assertEquals(listOf(1, 2), workout.workoutPlan.supersets.single().exercises.map { it.position })
        assertEquals(executionId, workout.exerciseExecutions.single().id)
        assertEquals(ids[0], workout.exerciseExecutions.single().plannedExerciseId)
    }

    @Test fun `invalid exercise orders and split supersets do not mutate plan`() {
        val workout = workout(1, 1, 1)
        val ids = workout.plannedExercises.map { it.id }
        workout.createSuperset(ids.take(2)).getOrThrow()
        for (invalid in listOf(ids.drop(1), listOf(ids[0], ids[0], ids[2]), listOf(ids[0], ids[1], UUID.randomUUID()), listOf(ids[0], ids[2], ids[1]), listOf(ids[1], ids[0], ids[2]))) {
            assertTrue(workout.reorderExercises(invalid) is DomainResult.Failure)
            assertEquals(ids, workout.plannedExercises.map { it.id })
        }
    }
}
